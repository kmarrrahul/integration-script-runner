package com.sap.gateway.ip.core.customdev.util;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Mock for SAP CPI MessageLog — captures attachments and log entries so they
 * are visible in the playground output (logged to stderr and returned in the
 * result JSON {@code logs} field).
 */
public class MessageLog {

    public static class Entry {
        public final String name;
        public final String content;
        public final String contentType;
        public Entry(String name, String content, String contentType) {
            this.name = name;
            this.content = content;
            this.contentType = contentType;
        }
        @Override public String toString() {
            return "[" + name + "|" + contentType + "]: " + content;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public void addAttachmentAsString(String name, String text, String contentType) {
        entries.add(new Entry(name, text != null ? text : "", contentType != null ? contentType : "text/plain"));
        System.err.println("[MessageLog] " + name + ": " + text);
    }

    public void addAttachmentAsStream(String name, InputStream stream, String contentType) {
        String text;
        try {
            byte[] bytes = stream.readAllBytes();
            text = new String(bytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            text = "[stream-error: " + e.getMessage() + "]";
        }
        addAttachmentAsString(name, text, contentType);
    }

    public void addAttachmentAsVoid(String name, String text, String contentType) {
        addAttachmentAsString(name, text, contentType);
    }

    public void setStringProperty(String name, String value) {
        System.err.println("[MessageLog.prop] " + name + "=" + value);
    }

    /** SAP CPI MessageLog.addCustomHeaderAsString (used in some scripts). */
    public void addCustomHeaderAsString(String name, String text, String contentType) {
        addAttachmentAsString(name, text, contentType);
    }

    /** SAP CPI MessageLog.addCustomHeaderAsStream (used in some scripts). */
    public void addCustomHeaderAsStream(String name, InputStream stream, String contentType) {
        addAttachmentAsStream(name, stream, contentType);
    }

    /** SAP CPI MessageLog.addCustomHeaderProperty (short 2-arg variant). */
    public void addCustomHeaderProperty(String name, Object value) {
        String text = value != null ? value.toString() : "";
        addAttachmentAsString(name, text, "text/plain");
    }

    public void setLevel(Object level) { /* no-op in playground */ }

    public List<Entry> getEntries() {
        return Collections.unmodifiableList(entries);
    }
}
