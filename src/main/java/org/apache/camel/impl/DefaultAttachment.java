package org.apache.camel.impl;

import javax.activation.DataHandler;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Minimal stub for org.apache.camel.impl.DefaultAttachment.
 * Allows scripts that add attachments to a CPI message to compile in playground mode.
 */
public class DefaultAttachment {

    private DataHandler dataHandler;
    private final Map<String, String> headers = new LinkedHashMap<>();

    public DefaultAttachment() {}

    public DefaultAttachment(DataHandler dataHandler) {
        this.dataHandler = dataHandler;
    }

    public DataHandler getDataHandler() { return dataHandler; }
    public void setDataHandler(DataHandler dataHandler) { this.dataHandler = dataHandler; }

    public String getHeader(String name) { return headers.get(name); }
    public void setHeader(String name, String value) { headers.put(name, value); }
    public Map<String, String> getHeaders() { return headers; }
}
