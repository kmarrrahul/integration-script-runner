package com.sap.conn.jco;

/** Stub for SAP JCo JCoDestination — represents an RFC destination. */
public interface JCoDestination {
    JCoRepository getRepository() throws JCoException;
    void execute(JCoFunction function) throws JCoException;
    String getDestinationName();
}
