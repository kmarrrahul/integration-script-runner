package com.sap.aii.mapping.api;

/** Stub for SAP PI/PO UDFParameterContainer — holds UDF input values. */
public interface UDFParameterContainer {
    String[] getParameter(String name);
    int size();
}
