package cpi.playground.runner;

import org.json.simple.JSONValue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class CliRunnerTest {
    @Test
    void runsEchoScriptWithSapMessageImport(@TempDir Path temp) throws Exception {
        String text = "Hello CPI";
        Path payload = Files.writeString(temp.resolve("payload.txt"), text);
        Path headers = Files.writeString(temp.resolve("headers.json"), "{\"sample\":\"test\"}");
        Path result = temp.resolve("result.json");

        CliRunner.main(new String[]{
                "--script", Path.of("examples", "echo.groovy").toString(),
                "--body", payload.toString(),
                "--headers", headers.toString(),
                "--output", result.toString()
        });

        Map<?, ?> output = assertInstanceOf(Map.class, JSONValue.parse(Files.readString(result)));
        assertEquals(true, output.get("success"), () -> output.toString());
        assertEquals(text, output.get("body"));
        assertEquals(Map.of("sample", "test"), output.get("headers"));
    }

    @Test
    void runsSingleValueUdfWithMappingContext(@TempDir Path temp) throws Exception {
        String scriptSource = """
                import com.sap.it.api.mapping.*

                def String enrich(String input, int count, MappingContext context) {
                    def prefix = context.getHeader('X-Prefix') ?: ''
                    def suffix = context.getProperty('Suffix') ?: ''
                    context.setProperty('Seen', input)
                    return "${prefix}:${input}:${count}:${suffix}"
                }
                """;
        Path script = Files.writeString(temp.resolve("udf.groovy"), scriptSource);
        Path args = Files.writeString(temp.resolve("args.json"), "[\"widget\", 3]");
        Path headers = Files.writeString(temp.resolve("headers.json"), "{\"X-Prefix\":\"H\"}");
        Path props = Files.writeString(temp.resolve("props.json"), "{\"Suffix\":\"P\"}");
        Path result = temp.resolve("result.json");

        CliRunner.main(new String[]{
                "--mode", "udf",
                "--script", script.toString(),
                "--function", "enrich",
                "--args", args.toString(),
                "--headers", headers.toString(),
                "--properties", props.toString(),
                "--output", result.toString()
        });

        Map<?, ?> output = assertInstanceOf(Map.class, JSONValue.parse(Files.readString(result)));
        assertEquals(true, output.get("success"), () -> output.toString());
        assertEquals("enrich", output.get("function"));
        assertEquals("H:widget:3:P", output.get("body"));
        assertEquals("widget", ((Map<?, ?>) output.get("properties")).get("Seen"));
    }

    @Test
    void runsQueueUdfWithOutputSuppressAndContextChange(@TempDir Path temp) throws Exception {
        String scriptSource = """
                import com.sap.it.api.mapping.Output

                public void filterQueue(String[] values, int[] flags, Output output) {
                    for (int i = 0; i < values.length; i++) {
                        if (flags[i] == 0 || output.isSuppress(values[i])) {
                            output.addSuppress()
                        } else {
                            output.addValue(values[i].toUpperCase())
                        }
                    }
                    output.addContextChange()
                    output.addValue(true)
                }
                """;
        Path script = Files.writeString(temp.resolve("queue.groovy"), scriptSource);
        Path args = Files.writeString(temp.resolve("args.json"), "[[\"a\", \"SUPPRESS\", \"b\"], [1, 1, 0]]");
        Path result = temp.resolve("result.json");

        CliRunner.main(new String[]{
                "--mode", "udf",
                "--script", script.toString(),
                "--args", args.toString(),
                "--output", result.toString()
        });

        Map<?, ?> output = assertInstanceOf(Map.class, JSONValue.parse(Files.readString(result)));
        assertEquals(true, output.get("success"), () -> output.toString());
        assertEquals(List.of("A", "SUPPRESS", "SUPPRESS", "CONTEXT_CHANGE", true), output.get("values"));
    }

    @Test
    void runsMultiOutputAndMiddlePositionOutputAndNumericEdgeTypes(@TempDir Path temp) throws Exception {
        String scriptSource = """
                import com.sap.it.api.mapping.*

                public void splitAndFlag(String[] items, Output outFirst, Output outSecond, String sep, float factor, MappingContext context) {
                    def tag = context.getProperty('Tag') ?: 'T'
                    context.setHeader('ProcessedCount', items.length)
                    context.setProperty('LastFactor', factor)
                    for (String item : items) {
                        def parts = item.split(sep, 2)
                        outFirst.addValue(parts[0] + ':' + tag)
                        outSecond.addValue(parts.length > 1 ? parts[1] : '')
                    }
                    outSecond.addContextChange()
                    outSecond.addValue(outSecond.isContextChange('CONTEXT_CHANGE'))
                }
                """;
        Path script = Files.writeString(temp.resolve("multi.groovy"), scriptSource);
        Path args = Files.writeString(temp.resolve("args.json"), "[[\"a-1\", \"b-2\"], \"-\", 1.5]");
        Path props = Files.writeString(temp.resolve("props.json"), "{\"Tag\":\"X\"}");
        Path result = temp.resolve("result.json");

        CliRunner.main(new String[]{
                "--mode", "udf",
                "--script", script.toString(),
                "--function", "splitAndFlag",
                "--args", args.toString(),
                "--properties", props.toString(),
                "--output", result.toString()
        });

        Map<?, ?> output = assertInstanceOf(Map.class, JSONValue.parse(Files.readString(result)));
        assertEquals(true, output.get("success"), () -> output.toString());
        Map<?, ?> outputs = assertInstanceOf(Map.class, output.get("outputs"));
        assertEquals(List.of("a:X", "b:X"), outputs.get("output1"));
        assertEquals(List.of("1", "2", "CONTEXT_CHANGE", true), outputs.get("output2"));
        assertEquals("2", ((Map<?, ?>) output.get("headers")).get("ProcessedCount"));
        assertEquals("1.5", ((Map<?, ?>) output.get("properties")).get("LastFactor"));
    }

    @Test
    void runsZeroDataArgUdfWithMappingContextAndPreprocessesBareImports(@TempDir Path temp) throws Exception {
        String scriptSource = """
                import com.sap.it.api.mapping.*
                import java.math

                def String getMode(MappingContext context) {
                    return context.getHeader('X-Mode') ?: 'UNKNOWN'
                }
                """;
        Path script = Files.writeString(temp.resolve("zero.groovy"), scriptSource);
        Path headers = Files.writeString(temp.resolve("headers.json"), "{\"X-Mode\":\"DEMO\"}");
        Path result = temp.resolve("result.json");

        CliRunner.main(new String[]{
                "--mode", "udf",
                "--script", script.toString(),
                "--headers", headers.toString(),
                "--output", result.toString()
        });

        Map<?, ?> output = assertInstanceOf(Map.class, JSONValue.parse(Files.readString(result)));
        assertEquals(true, output.get("success"), () -> output.toString());
        assertEquals("DEMO", output.get("body"));
    }

    @Test
    void resolvesOverloadedUdfByArrayVsScalarCompatibility(@TempDir Path temp) throws Exception {
        String scriptSource = """
                import com.sap.it.api.mapping.*

                def String format(String val, MappingContext context) {
                    return 'SCALAR:' + val
                }

                def String format(String[] vals, MappingContext context) {
                    return 'ARRAY:' + vals.join(',')
                }
                """;
        Path script = Files.writeString(temp.resolve("overload.groovy"), scriptSource);
        Path scalarArgs = Files.writeString(temp.resolve("scalar.json"), "[\"hi\"]");
        Path arrayArgs = Files.writeString(temp.resolve("array.json"), "[[\"x\", \"y\"]]");
        Path scalarOut = temp.resolve("scalar_out.json");
        Path arrayOut = temp.resolve("array_out.json");

        CliRunner.main(new String[]{
                "--mode", "udf", "--script", script.toString(), "--function", "format",
                "--args", scalarArgs.toString(), "--output", scalarOut.toString()
        });
        CliRunner.main(new String[]{
                "--mode", "udf", "--script", script.toString(), "--function", "format",
                "--args", arrayArgs.toString(), "--output", arrayOut.toString()
        });

        Map<?, ?> sRes = assertInstanceOf(Map.class, JSONValue.parse(Files.readString(scalarOut)));
        Map<?, ?> aRes = assertInstanceOf(Map.class, JSONValue.parse(Files.readString(arrayOut)));
        assertEquals("SCALAR:hi", sRes.get("body"));
        assertEquals("ARRAY:x,y", aRes.get("body"));
    }
}
