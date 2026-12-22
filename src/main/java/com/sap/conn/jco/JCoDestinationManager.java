package com.sap.conn.jco;

/**
 * Stub for SAP JCo JCoDestinationManager.
 * All operations throw JCoException to indicate JCo is unavailable in playground mode.
 */
public class JCoDestinationManager {

    public static JCoDestination getDestination(String destName) throws JCoException {
        throw new JCoException("JCo RFC destinations are not available in playground mode. "
                + "Destination requested: " + destName);
    }
}
