package com.sap.conn.jco;

/** Stub for SAP JCo JCoFunction — represents an RFC/BAPI function module. */
public interface JCoFunction {
    String getName();
    JCoParameterList getImportParameterList();
    JCoParameterList getExportParameterList();
    JCoParameterList getChangingParameterList();
    JCoParameterList getTableParameterList();
}
