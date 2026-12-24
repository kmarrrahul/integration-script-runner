package cpi.playground.runner;

import com.sap.it.api.mapping.MappingContext;
import com.sap.it.api.mapping.Output;
import groovy.lang.Binding;
import groovy.lang.GroovyShell;
import groovy.lang.Script;

import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Shared helper for invoking SAP Integration Suite Message Mapping Groovy UDFs.
 * Supports single-value UDFs returning a value and context/queue UDFs writing to
 * one or more {@link Output} queues (in any parameter position).
 */
public final class UdfSupport {

    private static final Pattern BARE_PACKAGE_IMPORT = Pattern.compile(
            "(?m)^(import(?:\\s+static)?\\s+[\\w]+(\\.[\\w]+)*\\.[a-z][a-z0-9_]*)(\\s*;?\\s*)$");

    private UdfSupport() {}

    public static String preprocessScript(String script) {
        if (script == null) {
            return "";
        }
        return BARE_PACKAGE_IMPORT.matcher(script).replaceAll("$1.*$3");
    }

    public static final class UdfExecutionResult {
        public final String functionName;
        public final boolean hasOutput;
        public final int outputCount;
        public final List<Object> outputValues;
        public final Map<String, List<Object>> outputs;
        public final Object returnValue;
        public final Map<String, Object> headers;
        public final Map<String, Object> properties;

        UdfExecutionResult(
                String functionName,
                Map<String, List<Object>> outputs,
                Object returnValue,
                Map<String, Object> headers,
                Map<String, Object> properties) {
            this.functionName = functionName;
            this.outputs = Collections.unmodifiableMap(new LinkedHashMap<>(outputs));
            this.outputCount = this.outputs.size();
            this.hasOutput = this.outputCount > 0;
            this.outputValues = this.hasOutput
                    ? this.outputs.values().iterator().next()
                    : List.of();
            this.returnValue = returnValue;
            this.headers = headers;
            this.properties = properties;
        }
    }

    public static UdfExecutionResult invokeUdf(
            String scriptSource,
            String functionName,
            List<?> rawArgs,
            Map<String, Object> headers,
            Map<String, Object> properties,
            PrintStream logStream) throws Exception {
        return invokeUdf(scriptSource, functionName, rawArgs, List.of(), headers, properties, logStream);
    }

    public static UdfExecutionResult invokeUdf(
            String scriptSource,
            String functionName,
            List<?> rawArgs,
            List<String> outputNames,
            Map<String, Object> headers,
            Map<String, Object> properties,
            PrintStream logStream) throws Exception {

        Map<String, Object> mutableHeaders = new LinkedHashMap<>();
        if (headers != null) {
            mutableHeaders.putAll(headers);
        }
        Map<String, Object> mutableProperties = new LinkedHashMap<>();
        if (properties != null) {
            mutableProperties.putAll(properties);
        }

        Binding binding = new Binding();
        binding.setVariable("messageLogFactory", new MockMessageLogFactory());
        if (logStream != null) {
            binding.setVariable("out", logStream);
        }

        String processedScript = preprocessScript(scriptSource);
        GroovyShell shell = new GroovyShell(UdfSupport.class.getClassLoader(), binding);
        Script compiled = shell.parse(processedScript, "UdfScript.groovy");

        Method target = resolveUdfMethod(compiled.getClass(), functionName, rawArgs);
        Class<?>[] paramTypes = target.getParameterTypes();
        Object[] callArgs = new Object[paramTypes.length];

        Map<String, Output> outputBindings = new LinkedHashMap<>();
        MappingContext context = new MappingContext(mutableHeaders, mutableProperties);
        int argIndex = 0;
        int outputIndex = 0;

        for (int i = 0; i < paramTypes.length; i++) {
            Class<?> type = paramTypes[i];
            if (Output.class.isAssignableFrom(type)) {
                Output output = new Output();
                String requestedName = (outputNames != null && outputIndex < outputNames.size())
                        ? outputNames.get(outputIndex)
                        : null;
                String key = uniqueOutputKey(outputBindings, requestedName, outputIndex + 1);
                outputBindings.put(key, output);
                callArgs[i] = output;
                outputIndex++;
            } else if (MappingContext.class.isAssignableFrom(type)) {
                callArgs[i] = context;
            } else {
                Object raw = (rawArgs != null && argIndex < rawArgs.size()) ? rawArgs.get(argIndex) : null;
                callArgs[i] = convertArgument(raw, type, target.getName(), argIndex);
                argIndex++;
            }
        }

        target.setAccessible(true);
        Object returned;
        try {
            returned = target.invoke(compiled, callArgs);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception ex) {
                throw ex;
            }
            if (cause instanceof Error err) {
                throw err;
            }
            throw e;
        }

        Map<String, List<Object>> collectedOutputs = new LinkedHashMap<>();
        for (Map.Entry<String, Output> entry : outputBindings.entrySet()) {
            collectedOutputs.put(entry.getKey(), new ArrayList<>(entry.getValue().getValues()));
        }

        return new UdfExecutionResult(
                target.getName(),
                collectedOutputs,
                returned,
                mutableHeaders,
                mutableProperties);
    }

    private static String uniqueOutputKey(Map<String, Output> existing, String requested, int oneBasedIndex) {
        String base = (requested != null && !requested.isBlank()) ? requested.trim() : ("output" + oneBasedIndex);
        if (!existing.containsKey(base)) {
            return base;
        }
        int suffix = 2;
        while (existing.containsKey(base + "_" + suffix)) {
            suffix++;
        }
        return base + "_" + suffix;
    }

    private static Method resolveUdfMethod(Class<?> scriptClass, String functionName, List<?> rawArgs) {
        int providedDataArgs = rawArgs != null ? rawArgs.size() : 0;
        List<Method> candidates = new ArrayList<>();
        for (Method method : scriptClass.getDeclaredMethods()) {
            if (method.isSynthetic() || Modifier.isStatic(method.getModifiers())) {
                continue;
            }
            String name = method.getName();
            if ("run".equals(name) || "main".equals(name) || name.startsWith("$")) {
                continue;
            }
            if (functionName != null && !functionName.isBlank()) {
                if (name.equals(functionName)) {
                    candidates.add(method);
                }
            } else if (hasUdfMarkerParam(method)) {
                candidates.add(method);
            }
        }

        if (candidates.isEmpty()) {
            String target = (functionName != null && !functionName.isBlank()) ? functionName : "<auto>";
            throw new IllegalArgumentException("UDF function not found: " + target);
        }

        List<Method> arityMatches = new ArrayList<>();
        for (Method candidate : candidates) {
            if (countDataParams(candidate) == providedDataArgs) {
                arityMatches.add(candidate);
            }
        }

        if (!arityMatches.isEmpty()) {
            Method best = arityMatches.get(0);
            int bestScore = compatibilityScore(best, rawArgs);
            for (int i = 1; i < arityMatches.size(); i++) {
                Method candidate = arityMatches.get(i);
                int score = compatibilityScore(candidate, rawArgs);
                if (score > bestScore) {
                    best = candidate;
                    bestScore = score;
                }
            }
            return best;
        }

        if (candidates.size() == 1) {
            Method only = candidates.get(0);
            throw new IllegalArgumentException(
                    "Function '" + only.getName() + "' expects " + countDataParams(only)
                            + " argument(s), but " + providedDataArgs + " provided.");
        }

        throw new IllegalArgumentException(
                "No overload of UDF function '" + (functionName != null ? functionName : "")
                        + "' matches " + providedDataArgs + " argument(s).");
    }

    private static int compatibilityScore(Method method, List<?> rawArgs) {
        if (rawArgs == null || rawArgs.isEmpty()) {
            return 0;
        }
        int score = 0;
        int argIndex = 0;
        for (Class<?> type : method.getParameterTypes()) {
            if (Output.class.isAssignableFrom(type) || MappingContext.class.isAssignableFrom(type)) {
                continue;
            }
            if (argIndex >= rawArgs.size()) {
                break;
            }
            Object raw = rawArgs.get(argIndex++);
            if (type.isArray() && (raw instanceof List<?> || (raw != null && raw.getClass().isArray()))) {
                score += 2;
            } else if (!type.isArray() && !(raw instanceof List<?>)) {
                score += 2;
            } else if (type == Object.class) {
                score += 1;
            }
        }
        return score;
    }

    private static boolean hasUdfMarkerParam(Method method) {
        for (Class<?> type : method.getParameterTypes()) {
            if (Output.class.isAssignableFrom(type) || MappingContext.class.isAssignableFrom(type)) {
                return true;
            }
        }
        return false;
    }

    private static int countDataParams(Method method) {
        int count = 0;
        for (Class<?> type : method.getParameterTypes()) {
            if (!Output.class.isAssignableFrom(type) && !MappingContext.class.isAssignableFrom(type)) {
                count++;
            }
        }
        return count;
    }

    private static Object convertArgument(Object raw, Class<?> type, String fn, int index) {
        if (type == String.class) {
            return raw == null ? null : raw.toString();
        }
        if (type == String[].class) {
            List<?> list = toList(raw, fn, index);
            String[] out = new String[list.size()];
            for (int i = 0; i < list.size(); i++) {
                Object item = list.get(i);
                out[i] = item == null ? null : item.toString();
            }
            return out;
        }
        if (type == int[].class || type == Integer[].class) {
            List<?> list = toList(raw, fn, index);
            if (type == int[].class) {
                int[] out = new int[list.size()];
                for (int i = 0; i < list.size(); i++) {
                    out[i] = toInt(list.get(i), fn, index);
                }
                return out;
            }
            Integer[] out = new Integer[list.size()];
            for (int i = 0; i < list.size(); i++) {
                out[i] = list.get(i) == null ? null : toInt(list.get(i), fn, index);
            }
            return out;
        }
        if (type == short[].class || type == Short[].class) {
            List<?> list = toList(raw, fn, index);
            if (type == short[].class) {
                short[] out = new short[list.size()];
                for (int i = 0; i < list.size(); i++) {
                    out[i] = (short) toInt(list.get(i), fn, index);
                }
                return out;
            }
            Short[] out = new Short[list.size()];
            for (int i = 0; i < list.size(); i++) {
                out[i] = list.get(i) == null ? null : (short) toInt(list.get(i), fn, index);
            }
            return out;
        }
        if (type == byte[].class || type == Byte[].class) {
            List<?> list = toList(raw, fn, index);
            if (type == byte[].class) {
                byte[] out = new byte[list.size()];
                for (int i = 0; i < list.size(); i++) {
                    out[i] = (byte) toInt(list.get(i), fn, index);
                }
                return out;
            }
            Byte[] out = new Byte[list.size()];
            for (int i = 0; i < list.size(); i++) {
                out[i] = list.get(i) == null ? null : (byte) toInt(list.get(i), fn, index);
            }
            return out;
        }
        if (type == long[].class || type == Long[].class) {
            List<?> list = toList(raw, fn, index);
            if (type == long[].class) {
                long[] out = new long[list.size()];
                for (int i = 0; i < list.size(); i++) {
                    out[i] = toLong(list.get(i), fn, index);
                }
                return out;
            }
            Long[] out = new Long[list.size()];
            for (int i = 0; i < list.size(); i++) {
                out[i] = list.get(i) == null ? null : toLong(list.get(i), fn, index);
            }
            return out;
        }
        if (type == float[].class || type == Float[].class) {
            List<?> list = toList(raw, fn, index);
            if (type == float[].class) {
                float[] out = new float[list.size()];
                for (int i = 0; i < list.size(); i++) {
                    out[i] = (float) toDouble(list.get(i), fn, index);
                }
                return out;
            }
            Float[] out = new Float[list.size()];
            for (int i = 0; i < list.size(); i++) {
                out[i] = list.get(i) == null ? null : (float) toDouble(list.get(i), fn, index);
            }
            return out;
        }
        if (type == double[].class || type == Double[].class) {
            List<?> list = toList(raw, fn, index);
            if (type == double[].class) {
                double[] out = new double[list.size()];
                for (int i = 0; i < list.size(); i++) {
                    out[i] = toDouble(list.get(i), fn, index);
                }
                return out;
            }
            Double[] out = new Double[list.size()];
            for (int i = 0; i < list.size(); i++) {
                out[i] = list.get(i) == null ? null : toDouble(list.get(i), fn, index);
            }
            return out;
        }
        if (type == boolean[].class || type == Boolean[].class) {
            List<?> list = toList(raw, fn, index);
            if (type == boolean[].class) {
                boolean[] out = new boolean[list.size()];
                for (int i = 0; i < list.size(); i++) {
                    out[i] = toBoolean(list.get(i));
                }
                return out;
            }
            Boolean[] out = new Boolean[list.size()];
            for (int i = 0; i < list.size(); i++) {
                out[i] = list.get(i) == null ? null : toBoolean(list.get(i));
            }
            return out;
        }
        if (type == BigDecimal[].class) {
            List<?> list = toList(raw, fn, index);
            BigDecimal[] out = new BigDecimal[list.size()];
            for (int i = 0; i < list.size(); i++) {
                Object item = list.get(i);
                out[i] = item == null ? null : toBigDecimal(item);
            }
            return out;
        }
        if (type == Object[].class) {
            return toList(raw, fn, index).toArray();
        }
        if (type == int.class) {
            return toInt(raw, fn, index);
        }
        if (type == Integer.class) {
            return raw == null ? null : toInt(raw, fn, index);
        }
        if (type == short.class) {
            return (short) toInt(raw, fn, index);
        }
        if (type == Short.class) {
            return raw == null ? null : (short) toInt(raw, fn, index);
        }
        if (type == byte.class) {
            return (byte) toInt(raw, fn, index);
        }
        if (type == Byte.class) {
            return raw == null ? null : (byte) toInt(raw, fn, index);
        }
        if (type == long.class) {
            return toLong(raw, fn, index);
        }
        if (type == Long.class) {
            return raw == null ? null : toLong(raw, fn, index);
        }
        if (type == float.class) {
            return (float) toDouble(raw, fn, index);
        }
        if (type == Float.class) {
            return raw == null ? null : (float) toDouble(raw, fn, index);
        }
        if (type == double.class) {
            return toDouble(raw, fn, index);
        }
        if (type == Double.class) {
            return raw == null ? null : toDouble(raw, fn, index);
        }
        if (type == boolean.class) {
            return toBoolean(raw);
        }
        if (type == Boolean.class) {
            return raw == null ? null : toBoolean(raw);
        }
        if (type == BigDecimal.class) {
            return raw == null ? null : toBigDecimal(raw);
        }
        return raw;
    }

    private static BigDecimal toBigDecimal(Object raw) {
        if (raw instanceof BigDecimal bd) {
            return bd;
        }
        return new BigDecimal(raw.toString().trim());
    }

    private static List<?> toList(Object raw, String fn, int index) {
        if (raw == null) {
            return List.of();
        }
        if (raw instanceof List<?> list) {
            return list;
        }
        if (raw instanceof Object[] arr) {
            return List.of(arr);
        }
        if (raw instanceof String || raw instanceof Number || raw instanceof Boolean) {
            return List.of(raw);
        }
        throw new IllegalArgumentException(
                "Argument #" + (index + 1) + " of '" + fn + "' must be an array.");
    }

    private static int toInt(Object raw, String fn, int index) {
        if (raw instanceof Number n) {
            return n.intValue();
        }
        if (raw instanceof String s && !s.trim().isEmpty()) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Argument #" + (index + 1) + " of '" + fn + "' must be an integer: " + s);
            }
        }
        throw new IllegalArgumentException(
                "Argument #" + (index + 1) + " of '" + fn + "' must be an integer.");
    }

    private static long toLong(Object raw, String fn, int index) {
        if (raw instanceof Number n) {
            return n.longValue();
        }
        if (raw instanceof String s && !s.trim().isEmpty()) {
            try {
                return Long.parseLong(s.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Argument #" + (index + 1) + " of '" + fn + "' must be a long integer: " + s);
            }
        }
        throw new IllegalArgumentException(
                "Argument #" + (index + 1) + " of '" + fn + "' must be a long integer.");
    }

    private static double toDouble(Object raw, String fn, int index) {
        if (raw instanceof Number n) {
            return n.doubleValue();
        }
        if (raw instanceof String s && !s.trim().isEmpty()) {
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Argument #" + (index + 1) + " of '" + fn + "' must be a number: " + s);
            }
        }
        throw new IllegalArgumentException(
                "Argument #" + (index + 1) + " of '" + fn + "' must be a number.");
    }

    private static boolean toBoolean(Object raw) {
        if (raw instanceof Boolean b) {
            return b;
        }
        if (raw == null) {
            return false;
        }
        return Boolean.parseBoolean(raw.toString().trim());
    }
}
