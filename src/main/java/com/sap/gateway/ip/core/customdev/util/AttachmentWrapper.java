package com.sap.gateway.ip.core.customdev.util;

import javax.activation.DataHandler;
import javax.activation.DataSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class AttachmentWrapper {
    private final DataHandler dataHandler;
    private final Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    public AttachmentWrapper(DataHandler dataHandler) {
        this.dataHandler = dataHandler;
    }

    public AttachmentWrapper(DataSource dataSource) {
        this(new DataHandler(dataSource));
    }

    public DataHandler getDataHandler() {
        return dataHandler;
    }

    public String getHeader(String name) {
        List<String> values = getHeaderAsList(name);
        return values.isEmpty() ? null : values.get(0);
    }

    public List<String> getHeaderAsList(String name) {
        return List.copyOf(headers.getOrDefault(name, List.of()));
    }

    public void addHeader(String name, String value) {
        headers.computeIfAbsent(name, key -> new ArrayList<>()).add(value);
    }

    public void setHeader(String name, String value) {
        removeHeader(name);
        addHeader(name, value);
    }

    public void removeHeader(String name) {
        headers.remove(name);
    }

    public Collection<String> getHeaderNames() {
        return List.copyOf(headers.keySet());
    }
}
