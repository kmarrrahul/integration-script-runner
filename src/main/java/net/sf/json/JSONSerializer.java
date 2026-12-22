package net.sf.json;

/**
 * Minimal stub for net.sf.json.JSONSerializer (json-lib).
 * In playground mode, JSON/XML conversions via json-lib are not executed, but
 * scripts must compile when they import this class.
 */
public class JSONSerializer {

    public static JSON toJSON(Object object) {
        throw new UnsupportedOperationException(
                "net.sf.json.JSONSerializer is not available in playground mode. "
                + "Use groovy.json.JsonSlurper / JsonBuilder instead.");
    }

    public static Object toJava(JSON json) {
        throw new UnsupportedOperationException(
                "net.sf.json.JSONSerializer is not available in playground mode.");
    }

    public static Object toJava(JSON json, JsonConfig config) {
        throw new UnsupportedOperationException(
                "net.sf.json.JSONSerializer is not available in playground mode.");
    }

    /** Minimal JsonConfig stub to satisfy overload signatures. */
    public static class JsonConfig {}
}
