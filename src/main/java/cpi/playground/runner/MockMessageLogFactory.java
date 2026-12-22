package cpi.playground.runner;

import com.sap.gateway.ip.core.customdev.util.MessageLog;

/**
 * Mock for the SAP CPI {@code messageLogFactory} binding.
 *
 * <p>In SAP CPI, every Groovy script receives a {@code messageLogFactory} variable
 * injected by the runtime.  Scripts call {@code messageLogFactory.getMessageLog(message)}
 * to obtain a {@link MessageLog} on which they add attachments / log entries.
 *
 * <p>This factory creates a single {@link MessageLog} instance per execution that
 * captures all entries so they can be included in the playground result JSON.
 */
public class MockMessageLogFactory {

    private final MessageLog messageLog = new MessageLog();

    /**
     * Returns the shared {@link MessageLog} for this execution.
     * Accepts {@code Object} so Groovy scripts that pass the message (any type) work.
     */
    public MessageLog getMessageLog(Object message) {
        return messageLog;
    }

    /** Convenience getter for the runner to retrieve accumulated log entries. */
    public MessageLog getLog() {
        return messageLog;
    }
}
