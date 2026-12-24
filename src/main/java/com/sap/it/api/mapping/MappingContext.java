package com.sap.it.api.mapping;

import com.sap.it.api.ITApiFactory;
import com.sap.it.api.msg.ExchangePropertyProvider;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Compatibility implementation of SAP CPI {@code MappingContext} backed by
 * in-memory header and exchange-property maps.
 */
public class MappingContext implements ExchangePropertyProvider {

    private final Map<String, Object> headers;
    private final Map<String, Object> properties;

    public MappingContext() {
        this(new LinkedHashMap<>(), new LinkedHashMap<>());
    }

    public MappingContext(Map<String, Object> headers, Map<String, Object> properties) {
        this.headers = headers != null ? headers : new LinkedHashMap<>();
        this.properties = properties != null ? properties : new LinkedHashMap<>();
    }

    public ValueMappingApi getValueMappingApi() {
        try {
            return ITApiFactory.getService(ValueMappingApi.class, this);
        } catch (Exception e) {
            return null;
        }
    }

    public String getHeader(String name) {
        Object value = headers.get(name);
        return value != null ? value.toString() : null;
    }

    public void setHeader(String name, Object value) {
        if (name != null) {
            headers.put(name, value);
        }
    }

    @Override
    public Object getProperty(String name) {
        return properties.get(name);
    }

    @Override
    public void setProperty(String name, Object value) {
        if (name != null) {
            properties.put(name, value);
        }
    }

    public Map<String, Object> getHeaders() {
        return Collections.unmodifiableMap(headers);
    }

    public Map<String, Object> getProperties() {
        return Collections.unmodifiableMap(properties);
    }
}
