package com.sap.it.api.msg;

/**
 * Publicly documented superinterface of {@code com.sap.it.api.mapping.MappingContext}
 * for reading and writing exchange properties during message mapping.
 */
public interface ExchangePropertyProvider {

    Object getProperty(String name);

    void setProperty(String name, Object value);
}
