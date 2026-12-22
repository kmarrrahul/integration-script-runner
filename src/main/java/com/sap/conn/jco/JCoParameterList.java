package com.sap.conn.jco;

/** Stub for SAP JCo JCoParameterList — holds import/export/table parameters of an RFC. */
public interface JCoParameterList {
    String getString(String name);
    int    getInt(String name);
    long   getLong(String name);
    double getDouble(String name);
    boolean getBoolean(String name);
    void setValue(String name, Object value);
    void setValue(String name, String value);
    void setValue(String name, int value);
    boolean isEmpty();
}
