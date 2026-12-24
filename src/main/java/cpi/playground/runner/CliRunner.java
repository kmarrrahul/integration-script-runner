package cpi.playground.runner;

import com.sap.gateway.ip.core.customdev.util.Message;
import groovy.lang.Binding;
import groovy.lang.GroovyShell;
import groovy.lang.Script;
import net.sf.saxon.s9api.*;
import org.json.simple.JSONObject;
import org.json.simple.JSONValue;

import javax.xml.transform.stream.StreamSource;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * CLI entry-point for the CPI Playground.
 *
 * <p>Usage:</p>
 * <pre>
 *   java -jar groovy-runner.jar \
 *       --mode      groovy|xslt|udf \
 *       --script    /tmp/script.groovy   (or stylesheet.xsl) \
 *       --body      /tmp/body.txt \
 *       --headers   /tmp/headers.json \
 *       --properties /tmp/properties.json \
 *       --function  customFunc           (optional, for --mode udf) \
 *       --args      /tmp/args.json       (JSON array, for --mode udf) \
 *       --output    /tmp/result.json
 * </pre>
 *
 * <p>The result JSON has the shape:</p>
 * <pre>
 *   { "success": true,  "body": "...", "headers": {...}, "properties": {...} }
 *   { "success": false, "error": "...", "body": "", "headers": {}, "properties": {} }
 * </pre>
 *
 * <p>Groovy execution mirrors AbstractGroovyProcessor.java from the cpi-groovy-ide desktop
 * IDE: a {@link SimpleMessage} is bound as {@code inputMessage} and the script's
 * {@code processData(inputMessage)} return value is expected to be a {@link Message}.</p>
 *
 * <p>XSLT execution uses Saxon-HE 10.x (supports XSLT 1.0 / 2.0 / 3.0).  Headers and
 * properties are passed as stylesheet parameters (matching saxonche behaviour).</p>
 */
public class CliRunner {

    public static void main(String[] args) {
        Map<String, String> opts = parseArgs(args);

        String mode       = opts.getOrDefault("--mode",       "groovy");
        String scriptPath = opts.get("--script");
        String bodyPath   = opts.get("--body");
        String headersPath= opts.get("--headers");
        String propsPath  = opts.get("--properties");
        String functionName = opts.get("--function");
        String argsPath   = opts.get("--args");
        String outputPath = opts.get("--output");

        boolean udfMode = "udf".equalsIgnoreCase(mode);
        if (scriptPath == null || outputPath == null || (!udfMode && bodyPath == null)) {
            writeError(outputPath, "Missing required arguments: --script, --output" + (udfMode ? "" : ", --body"));
            System.exit(1);
        }

        try {
            String script     = readFile(scriptPath);
            String body       = bodyPath != null ? readFile(bodyPath) : "";
            Map<String, String> headers    = headersPath  != null ? readJsonMap(headersPath)  : Collections.emptyMap();
            Map<String, String> properties = propsPath    != null ? readJsonMap(propsPath)    : Collections.emptyMap();

            Map<String, Object> result;
            if ("xslt".equalsIgnoreCase(mode)) {
                result = runXslt(script, body, headers, properties);
            } else if (udfMode) {
                List<?> udfArgs = argsPath != null ? readJsonList(argsPath) : Collections.emptyList();
                result = runUdf(script, functionName, udfArgs, headers, properties);
            } else {
                result = runGroovy(script, body, headers, properties);
            }

            writeResult(outputPath, result);

        } catch (Exception e) {
            writeError(outputPath, stackTraceString(e));
            System.exit(2);
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // Groovy execution — mirrors AbstractGroovyProcessor.transform()
    // ─────────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private static Map<String, Object> runGroovy(
            String script,
            String body,
            Map<String, String> headers,
            Map<String, String> properties) {

        // Build a SimpleMessage (SAP CPI Message API without Apache Camel)
        SimpleMessage message = new SimpleMessage();
        message.setBody(body);
        headers.forEach(message::setHeader);
        properties.forEach(message::setProperty);

        // messageLogFactory mock — SAP CPI injects this into every Groovy script.
        // Scripts call messageLogFactory.getMessageLog(message) to log attachments.
        MockMessageLogFactory mockLogFactory = new MockMessageLogFactory();

        // Minimal Camel Exchange mock — some scripts use exchange.getIn().getBody()
        // instead of (or in addition to) the Message API.  We also attach the mock
        // to the message so that message.exchange (Groovy property access) works too.
        CamelExchangeMock exchangeMock = new CamelExchangeMock(message);
        message.setExchange(exchangeMock);

        // Bind inputMessage and messageLogFactory exactly as the SAP CPI runtime does
        Binding binding = new Binding();
        binding.setVariable("inputMessage",      message);
        binding.setVariable("messageLogFactory", mockLogFactory);
        binding.setVariable("exchange",          exchangeMock);

        GroovyShell shell = new GroovyShell(CliRunner.class.getClassLoader(), binding);

        // Pre-process: convert bare package imports like "import groovy.xml" → "import groovy.xml.*"
        String processedScript = preprocessScript(script);

        // ── Class-based scripts (UDF classes, etc.) ──────────────────────
        // Some SAP scripts define a top-level class instead of a def processData().
        // We compile them (to detect import/syntax errors) but cannot execute them
        // here — they need a UDF framework context.
        if (isClassBasedScript(processedScript)) {
            try {
                shell.parse(processedScript);   // compile-only
            } catch (Exception e) {
                return errorResult("[CLASS_BASED] Compile error: " + firstLine(e.getMessage()));
            }
            Map<String, Object> outResult = new LinkedHashMap<>();
            outResult.put("success",    true);
            outResult.put("body",       "[CLASS_BASED] Script compiled successfully. Class-based UDF scripts are not executed in CPI Playground.");
            outResult.put("headers",    Collections.emptyMap());
            outResult.put("properties", Collections.emptyMap());
            outResult.put("error",      "");
            outResult.put("logs",       Collections.emptyList());
            return outResult;
        }

        // ── UDF / mapping function scripts ────────────────────────────────
        // Scripts like onedayafter.groovy, getStreet.groovy define a custom
        // UDF function (customFunc, getStreet, etc.) for use in Graphical Mapping
        // but have NO processData entry point.  Compile them only.
        if (!hasProcessDataMethod(processedScript)) {
            try {
                shell.parse(processedScript);   // compile-only
            } catch (Exception e) {
                return errorResult("[UDF_FUNCTION] Compile error: " + firstLine(e.getMessage()));
            }
            Map<String, Object> outResult = new LinkedHashMap<>();
            outResult.put("success",    true);
            outResult.put("body",       "[UDF_FUNCTION] Script compiled successfully. UDF mapping functions are not executed in CPI Playground.");
            outResult.put("headers",    Collections.emptyMap());
            outResult.put("properties", Collections.emptyMap());
            outResult.put("error",      "");
            outResult.put("logs",       Collections.emptyList());
            return outResult;
        }

        // ── Standard processData script ──────────────────────────────────
        // Append the processData call — same pattern as AbstractGroovyProcessor
        String fullScript = processedScript + "\n\nreturn processData(inputMessage)";

        Script groovyScript = shell.parse(fullScript);
        Object result = groovyScript.run();

        // Collect messageLog attachments
        List<String> logs = mockLogFactory.getLog().getEntries().stream()
                .map(Object::toString)
                .collect(Collectors.toList());

        if (result instanceof Message) {
            Message out = (Message) result;
            Map<String, Object> outResult = new LinkedHashMap<>();
            outResult.put("success",    true);
            outResult.put("body",       out.getBody() != null ? out.getBody().toString() : "");
            outResult.put("headers",    mapToStringValues(out.getHeaders()));
            outResult.put("properties", mapToStringValues(out.getProperties()));
            outResult.put("error",      "");
            outResult.put("logs",       logs);
            return outResult;
        }

        // Script returned something other than Message
        Map<String, Object> outResult = new LinkedHashMap<>();
        outResult.put("success",    true);
        outResult.put("body",       result != null ? result.toString() : "");
        outResult.put("headers",    Collections.emptyMap());
        outResult.put("properties", Collections.emptyMap());
        outResult.put("error",      "Script did not return a Message object");
        outResult.put("logs",       logs);
        return outResult;
    }

    private static Map<String, Object> runUdf(
            String script,
            String functionName,
            List<?> udfArgs,
            Map<String, String> headers,
            Map<String, String> properties) throws Exception {
        Map<String, Object> headerObjs = new LinkedHashMap<>(headers);
        Map<String, Object> propObjs = new LinkedHashMap<>(properties);
        UdfSupport.UdfExecutionResult exec = UdfSupport.invokeUdf(
                script, functionName, udfArgs, headerObjs, propObjs, System.err);

        Map<String, Object> outResult = new LinkedHashMap<>();
        outResult.put("success", true);
        outResult.put("function", exec.functionName);
        if (exec.outputCount > 1) {
            JSONObject outputsObj = new JSONObject();
            for (Map.Entry<String, List<Object>> entry : exec.outputs.entrySet()) {
                org.json.simple.JSONArray arr = new org.json.simple.JSONArray();
                arr.addAll(entry.getValue());
                outputsObj.put(entry.getKey(), arr);
            }
            outResult.put("body", outputsObj.toJSONString());
            outResult.put("outputs", exec.outputs);
        } else if (exec.hasOutput) {
            org.json.simple.JSONArray arr = new org.json.simple.JSONArray();
            arr.addAll(exec.outputValues);
            outResult.put("body", arr.toJSONString());
            outResult.put("values", exec.outputValues);
        } else {
            outResult.put("body", exec.returnValue != null ? exec.returnValue.toString() : "");
        }
        outResult.put("headers", mapToStringValues(exec.headers));
        outResult.put("properties", mapToStringValues(exec.properties));
        outResult.put("error", "");
        outResult.put("logs", Collections.emptyList());
        return outResult;
    }

    /** Build a standard error-result map. */
    private static Map<String, Object> errorResult(String message) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("success",    false);
        r.put("body",       "");
        r.put("headers",    Collections.emptyMap());
        r.put("properties", Collections.emptyMap());
        r.put("error",      message);
        r.put("logs",       Collections.emptyList());
        return r;
    }

    /** Returns the first non-blank line of a (possibly multi-line) string. */
    private static String firstLine(String s) {
        if (s == null) return "";
        for (String line : s.split("\n")) {
            if (!line.trim().isEmpty()) return line.trim();
        }
        return s;
    }

    /**
     * Returns {@code true} if the (pre-processed) script defines a top-level class,
     * interface, or enum rather than a script-style {@code processData} function.
     * The heuristic is: a line at the start of the script (after imports/blank lines)
     * matches {@code [public|private|abstract] class|interface|enum \w+}.
     */
    private static final Pattern CLASS_DECL = Pattern.compile(
            "(?m)^\\s*(public\\s+|private\\s+|protected\\s+|abstract\\s+|final\\s+)*(class|interface|enum)\\s+\\w+");

    private static boolean isClassBasedScript(String script) {
        return CLASS_DECL.matcher(script).find();
    }

    /**
     * Returns {@code true} if the script contains a {@code processData} method
     * definition — i.e., it is a standard SAP CPI iFlow Groovy script that can
     * be executed via {@code processData(inputMessage)}.
     *
     * <p>Scripts that lack {@code processData} are SAP Graphical Mapping UDF
     * functions (e.g., {@code def Date customFunc(String arg)}) and should be
     * compiled-only.</p>
     */
    private static final Pattern PROCESS_DATA_DEF = Pattern.compile(
            "(?m)\\bprocessData\\s*\\(");

    private static boolean hasProcessDataMethod(String script) {
        return PROCESS_DATA_DEF.matcher(script).find();
    }

    // ─────────────────────────────────────────────────────────────────────
    // XSLT execution — Saxon-HE (supports XSLT 1.0 / 2.0 / 3.0)
    // ─────────────────────────────────────────────────────────────────────

    private static Map<String, Object> runXslt(
            String stylesheet,
            String body,
            Map<String, String> headers,
            Map<String, String> properties) throws SaxonApiException {

        Processor processor = new Processor(false);
        XsltCompiler compiler = processor.newXsltCompiler();

        // Compile stylesheet from string
        XsltExecutable executable = compiler.compile(
                new StreamSource(new StringReader(stylesheet)));

        Xslt30Transformer transformer = executable.load30();

        // Pass headers + properties as stylesheet parameters (same key-set as saxonche path)
        Map<QName, XdmValue> params = new LinkedHashMap<>();
        Map<String, String> allParams = new LinkedHashMap<>(headers);
        allParams.putAll(properties);
        for (Map.Entry<String, String> entry : allParams.entrySet()) {
            params.put(new QName(entry.getKey()),
                    new XdmAtomicValue(entry.getValue()));
        }
        transformer.setStylesheetParameters(params);

        // Transform body string, collect output
        StringWriter sw = new StringWriter();
        Serializer dest = processor.newSerializer(sw);
        transformer.transform(
                new StreamSource(new StringReader(body)),
                dest);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success",    true);
        result.put("body",       sw.toString());
        result.put("headers",    Collections.emptyMap());
        result.put("properties", Collections.emptyMap());
        result.put("error",      "");
        return result;
    }

    // ─────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────

    private static Map<String, String> parseArgs(String[] args) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < args.length - 1; i += 2) {
            if (args[i].startsWith("--")) {
                map.put(args[i], args[i + 1]);
            }
        }
        return map;
    }

    private static String readFile(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> readJsonMap(String path) throws IOException {
        String json = readFile(path);
        Object parsed = JSONValue.parse(json);
        if (parsed instanceof Map) {
            Map<?, ?> raw = (Map<?, ?>) parsed;
            Map<String, String> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : raw.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    out.put(e.getKey().toString(), e.getValue().toString());
                }
            }
            return out;
        }
        return Collections.emptyMap();
    }

    private static List<?> readJsonList(String path) throws IOException {
        String json = readFile(path);
        Object parsed = JSONValue.parse(json);
        if (parsed instanceof List<?> list) {
            return list;
        }
        throw new IllegalArgumentException("UDF --args file must contain a JSON array.");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> mapToStringValues(Map<String, Object> src) {
        if (src == null) return Collections.emptyMap();
        Map<String, String> out = new LinkedHashMap<>();
        src.forEach((k, v) -> out.put(k, v != null ? v.toString() : ""));
        return out;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void writeResult(String path, Map<String, Object> result) {
        JSONObject obj = new JSONObject();
        for (Map.Entry<String, Object> entry : result.entrySet()) {
            String key = entry.getKey();
            Object val = entry.getValue();
            if (val instanceof Map) {
                obj.put(key, new JSONObject((Map) val));
            } else if (val instanceof List) {
                org.json.simple.JSONArray arr = new org.json.simple.JSONArray();
                arr.addAll((List) val);
                obj.put(key, arr);
            } else {
                obj.put(key, val);
            }
        }
        writeString(path, obj.toJSONString());
    }

    private static void writeError(String path, String message) {
        JSONObject obj = new JSONObject();
        obj.put("success", false);
        obj.put("error",   message);
        obj.put("body",    "");
        obj.put("headers",     new JSONObject());
        obj.put("properties",  new JSONObject());
        if (path != null) {
            writeString(path, obj.toJSONString());
        } else {
            System.err.println(obj.toJSONString());
        }
    }

    private static void writeString(String path, String content) {
        try (Writer w = new OutputStreamWriter(
                new FileOutputStream(path), StandardCharsets.UTF_8)) {
            w.write(content);
        } catch (IOException e) {
            System.err.println("Could not write output: " + e.getMessage());
        }
    }

    private static String stackTraceString(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }

    // ─────────────────────────────────────────────────────────────────────
    // Script pre-processing
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Fix bare package imports that appear in some SAP CPI scripts.
     *
     * <p>Some scripts write {@code import groovy.xml} instead of
     * {@code import groovy.xml.*}. The Groovy compiler treats the former as a
     * request to import a <em>class</em> named {@code xml} in package {@code groovy},
     * which doesn't exist, causing a compilation error.  We detect bare package
     * imports by checking whether the last identifier segment is all-lowercase
     * (by convention, class names start with an uppercase letter) and convert them
     * to wildcard imports automatically.</p>
     *
     * <p>Examples transformed:
     * <pre>
     *   import groovy.xml          →  import groovy.xml.*
     *   import groovy.json         →  import groovy.json.*
     *   import java.util           →  import java.util.*
     *   import java.lang           →  import java.lang.*
     *   import groovy.xml.MarkupBuilder  →  (unchanged — starts with uppercase)
     * </pre>
     * </p>
     */
    private static String preprocessScript(String script) {
        return UdfSupport.preprocessScript(script);
    }
}
