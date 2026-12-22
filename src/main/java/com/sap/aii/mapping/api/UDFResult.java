package com.sap.aii.mapping.api;

/** Stub for SAP PI/PO UDFResult — collects output values of a UDF. */
public interface UDFResult {
    void addValue(String value);
    void addContextChange(String value);
}
