package com.sap.it.api.mapping;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Compatibility implementation of SAP CPI {@code com.sap.it.api.mapping.Output}
 * for message mapping Groovy UDFs.
 */
public class Output {

    public static final String SUPPRESS = "SUPPRESS";
    public static final String CONTEXT_CHANGE = "CONTEXT_CHANGE";
    public static final String XSI_NIL = "XSI_NIL";

    private final List<Object> values = new ArrayList<>();

    public void addValue(Object value) {
        values.add(value);
    }

    public void addSuppress() {
        values.add(SUPPRESS);
    }

    public void addContextChange() {
        values.add(CONTEXT_CHANGE);
    }

    /** Legacy 1-arg variant retained for backward compatibility. */
    public void addContextChange(String value) {
        values.add(value);
    }

    public void addXSINIL() {
        values.add(XSI_NIL);
    }

    public void clear() {
        values.clear();
    }

    public boolean isSuppress(Object value) {
        return value != null && SUPPRESS.equals(value.toString());
    }

    public boolean isContextChange(Object value) {
        return value != null && CONTEXT_CHANGE.equals(value.toString());
    }

    public boolean isXSINIL(Object value) {
        return value != null && XSI_NIL.equals(value.toString());
    }

    public List<Object> getValues() {
        return Collections.unmodifiableList(values);
    }
}
