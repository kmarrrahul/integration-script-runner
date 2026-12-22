package com.sap.it.api.mapping;

import java.util.ArrayList;
import java.util.List;

/**
 * Stub for SAP CPI mapping Output — collects result values in a value mapping UDF.
 */
public class Output {

    private final List<String> values = new ArrayList<>();

    public void addValue(String value) { values.add(value); }

    public List<String> getValues() { return values; }

    public void addContextChange(String value) { values.add(value); }
}
