package cpi.playground.runner;

import com.sap.gateway.ip.core.customdev.util.AttachmentWrapper;
import com.sap.gateway.ip.core.customdev.util.Message;
import org.apache.camel.impl.DefaultAttachment;

import javax.activation.DataHandler;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight, in-memory implementation of the SAP CPI {@link Message} interface.
 *
 * <p>Also implements the various Message aliases used in older/alternative CPI script
 * imports so that {@code instanceof} checks in CliRunner pass regardless of which
 * import the script uses:
 * <ul>
 *   <li>{@code com.sap.gateway.ip.core.customdev.util.Message} (canonical)</li>
 *   <li>{@code com.groovyide.cpi.Message} (legacy iFlow IDE alias)</li>
 *   <li>{@code com.sap.it.api.message.Message} (SAP IT API)</li>
 *   <li>{@code com.sap.it.script.v2.api.Message} (SAP Script v2 API)</li>
 * </ul>
 */
public class SimpleMessage implements
        Message,                                   // com.sap.gateway.ip.core.customdev.util.Message
        com.groovyide.cpi.Message,                 // legacy alias
        com.sap.it.api.message.Message,            // SAP IT API
        com.sap.it.script.v2.api.Message {         // SAP Script v2 API

    private Object body;
    private final Map<String, Object> headers = new LinkedHashMap<>();
    private final Map<String, Object> properties = new LinkedHashMap<>();
    private List<Object> soapHeaders = new ArrayList<>();
    private final Map<String, AttachmentWrapper> attachments = new LinkedHashMap<>();
    private CamelExchangeMock exchange;

    // ── Body ──────────────────────────────────────────────────────────────

    @Override
    public Object getBody() {
        return body;
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T getBody(Class<T> type) {
        if (body == null) return null;
        if (type.isInstance(body)) return type.cast(body);
        // String (most common)
        if (type == String.class) return type.cast(body.toString());
        // Byte array
        if (type == byte[].class) {
            byte[] bytes = body instanceof byte[] ? (byte[]) body
                    : body.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            return type.cast(bytes);
        }
        // Reader — many scripts use: def reader = message.getBody(java.io.Reader)
        if (type == BufferedReader.class) {
            return type.cast(new BufferedReader(new java.io.StringReader(body.toString())));
        }
        if (type == java.io.Reader.class || type == java.io.StringReader.class) {
            return type.cast(new java.io.StringReader(body.toString()));
        }
        // InputStream — e.g. message.getBody(java.io.InputStream)
        if (type == java.io.InputStream.class || type == java.io.ByteArrayInputStream.class) {
            return type.cast(new java.io.ByteArrayInputStream(
                    body.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        }
        // Fallback: raw cast, caller will see a meaningful ClassCastException if incompatible
        return (T) body;
    }

    @Override
    public void setBody(Object body) {
        this.body = body;
    }

    // ── Headers ───────────────────────────────────────────────────────────

    @Override
    public Map<String, Object> getHeaders() {
        return headers;
    }

    @Override
    public void setHeaders(Map<String, Object> newHeaders) {
        headers.clear();
        if (newHeaders != null) headers.putAll(newHeaders);
    }

    @Override
    public Object getHeader(String name) {
        return headers.get(name);
    }

    /**
     * Typed getHeader — returns the header cast/converted to the requested type.
     * Many CPI scripts call {@code message.getHeader("name", String.class)}.
     */
    @SuppressWarnings("unchecked")
    @Override
    public <T> T getHeader(String name, Class<T> type) {
        Object val = headers.get(name);
        if (val == null) return null;
        if (type.isInstance(val)) return type.cast(val);
        if (type == String.class) return type.cast(val.toString());
        return (T) val;
    }

    /**
     * getHeader with default — returns defaultValue when header is absent.
     * Matches the Camel / SAP CPI {@code message.getHeader(name, default)} overload.
     */
    @SuppressWarnings("unchecked")
    public <T> T getHeader(String name, T defaultValue) {
        Object val = headers.get(name);
        if (val == null) return defaultValue;
        if (defaultValue != null && defaultValue.getClass().isInstance(val))
            return (T) val;
        return (T) val.toString();
    }

    @Override
    public void setHeader(String name, Object value) {
        headers.put(name, value);
    }

    // ── Properties ────────────────────────────────────────────────────────

    @Override
    public Map<String, Object> getProperties() {
        return properties;
    }

    @Override
    public void setProperties(Map<String, Object> newProperties) {
        properties.clear();
        if (newProperties != null) properties.putAll(newProperties);
    }

    @Override
    public Object getProperty(String name) {
        return properties.get(name);
    }

    @Override
    public void setProperty(String name, Object value) {
        properties.put(name, value);
    }

    // ── SOAP Headers ───────────────────────────────────────────────────────

    /**
     * Sets the SOAP headers list.
     * Used by scripts that build CPI SOAP header attachments:
     * {@code message.setSoapHeaders(new ArrayList([new SoapHeader(...)]))}
     */
    public void setSoapHeaders(List<Object> soapHeaders) {
        this.soapHeaders = soapHeaders != null ? soapHeaders : new ArrayList<>();
    }

    public List<Object> getSoapHeaders() {
        return soapHeaders;
    }

    // ── Attachments ───────────────────────────────────────────────────────

    @Override
    public Map<String, DataHandler> getAttachments() {
        Map<String, DataHandler> handlers = new LinkedHashMap<>();
        attachments.forEach((id, attachment) -> handlers.put(id, attachment.getDataHandler()));
        return handlers;
    }

    @Override
    public void setAttachments(Map<String, DataHandler> handlers) {
        Map<String, AttachmentWrapper> wrappers = new LinkedHashMap<>();
        if (handlers != null) {
            handlers.forEach((id, handler) -> {
                AttachmentWrapper existing = attachments.get(id);
                wrappers.put(id, existing != null && existing.getDataHandler() == handler
                        ? existing : new AttachmentWrapper(handler));
            });
        }
        setAttachmentWrapperObjects(wrappers);
    }

    @Override
    public Map<String, AttachmentWrapper> getAttachmentWrapperObjects() {
        return attachments;
    }

    @Override
    public void setAttachmentWrapperObjects(Map<String, AttachmentWrapper> newAttachments) {
        if (newAttachments == attachments) return;
        Map<String, AttachmentWrapper> copy = newAttachments == null ? Map.of() : new LinkedHashMap<>(newAttachments);
        attachments.clear();
        attachments.putAll(copy);
    }

    @Override
    public void addAttachmentObject(String id, AttachmentWrapper attachment) {
        attachments.put(id, attachment);
    }

    public Map<String, DefaultAttachment> getAttachmentObjects() {
        Map<String, DefaultAttachment> legacy = new LinkedHashMap<>();
        attachments.forEach((id, wrapper) -> {
            DefaultAttachment attachment = new DefaultAttachment(wrapper.getDataHandler());
            wrapper.getHeaderNames().forEach(name -> attachment.setHeader(name, wrapper.getHeader(name)));
            legacy.put(id, attachment);
        });
        return legacy;
    }

    public void setAttachmentObjects(Map<String, ?> newAttachments) {
        Map<String, AttachmentWrapper> wrappers = new LinkedHashMap<>();
        if (newAttachments != null) {
            newAttachments.forEach((id, value) -> {
                if (value instanceof DefaultAttachment legacy) {
                    AttachmentWrapper wrapper = new AttachmentWrapper(legacy.getDataHandler());
                    legacy.getHeaders().forEach(wrapper::setHeader);
                    wrappers.put(id, wrapper);
                } else if (value instanceof DataHandler handler) {
                    wrappers.put(id, new AttachmentWrapper(handler));
                } else {
                    wrappers.put(id, (AttachmentWrapper) value);
                }
            });
        }
        setAttachmentWrapperObjects(wrappers);
    }

    @Override
    public long getAttachmentsSize() {
        long size = 0;
        for (AttachmentWrapper attachment : attachments.values()) {
            try (var stream = attachment.getDataHandler().getInputStream()) {
                byte[] buffer = new byte[8192];
                for (int count; (count = stream.read(buffer)) != -1; ) size += count;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return size;
    }

    // ── Camel Exchange reference ───────────────────────────────────────────

    /**
     * Returns the Camel Exchange mock.
     * Some scripts access the exchange as a property of the message:
     * {@code message.exchange.getIn().getBody()} (Groovy property→getExchange()).
     */
    public CamelExchangeMock getExchange() {
        return exchange;
    }

    public void setExchange(CamelExchangeMock exchange) {
        this.exchange = exchange;
    }
}
