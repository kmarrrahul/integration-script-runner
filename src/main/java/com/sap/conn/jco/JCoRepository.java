package com.sap.conn.jco;

/** Stub for SAP JCo JCoRepository — holds RFC function module metadata. */
public interface JCoRepository {
    JCoFunction getFunction(String functionName) throws JCoException;
    String getName();
}
