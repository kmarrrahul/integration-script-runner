package com.sap.gateway.ip.core.customdev.util;

import javax.activation.DataHandler;
import java.util.Map;

/**
 * Minimal stub of the SAP CPI Message interface.
 * Provides the API that Groovy scripts running on SAP CPI use to read/write
 * the message body, headers, and exchange properties.
 */
public interface Message {

    /** Returns the message body as-is (typically a String or InputStream). */
    Object getBody();

    /** Casts the message body to the requested type. */
    <T> T getBody(Class<T> type);

    /** Replaces the message body. */
    void setBody(Object body);

    /** Returns a live view of all message headers. */
    Map<String, Object> getHeaders();

    /** Replaces the entire headers map. */
    void setHeaders(Map<String, Object> headers);

    /** Returns the value of a single header, or {@code null} if absent. */
    Object getHeader(String name);

    <T> T getHeader(String name, Class<T> type);

    /** Sets (or replaces) a single header value. */
    void setHeader(String name, Object value);

    /** Returns a live view of all exchange properties. */
    Map<String, Object> getProperties();

    /** Replaces the entire properties map. */
    void setProperties(Map<String, Object> properties);

    /** Returns the value of a single exchange property, or {@code null} if absent. */
    Object getProperty(String name);

    /** Sets (or replaces) a single exchange property. */
    void setProperty(String name, Object value);

    Map<String, DataHandler> getAttachments();

    void setAttachments(Map<String, DataHandler> attachments);

    Map<String, AttachmentWrapper> getAttachmentWrapperObjects();

    void setAttachmentWrapperObjects(Map<String, AttachmentWrapper> attachments);

    void addAttachmentObject(String id, AttachmentWrapper attachment);

    long getAttachmentsSize();

    default void addAttachmentHeader(String name, String value, AttachmentWrapper attachment) {
        attachment.addHeader(name, value);
    }

    default void setAttachmentHeader(String name, String value, AttachmentWrapper attachment) {
        attachment.setHeader(name, value);
    }

    default String getAttachmentHeader(String name, AttachmentWrapper attachment) {
        return attachment.getHeader(name);
    }

    default void removeAttachmentHeader(String name, AttachmentWrapper attachment) {
        attachment.removeHeader(name);
    }
}
