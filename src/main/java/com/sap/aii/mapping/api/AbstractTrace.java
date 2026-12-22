package com.sap.aii.mapping.api;

/**
 * Stub for SAP PI/PO AbstractTrace — used in UDF Groovy mapping functions.
 */
public abstract class AbstractTrace {

    public abstract boolean isTraceActive(int level);
    public abstract void addWarning(String message);
    public abstract void addInfo(String message);

    // Convenience no-op implementations so scripts that don't override them compile
    public void addDebugMessage(String message) {}
    public void addInfo(int id) {}
    public void addWarning(int id) {}
}
