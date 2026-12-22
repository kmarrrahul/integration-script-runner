package cpi.playground.runner;

/**
 * Minimal mock for the Apache Camel {@code Exchange} object.
 *
 * <p>Some SAP CPI Groovy scripts access the message via the Camel Exchange
 * pattern rather than (or in addition to) the standard SAP Message API:</p>
 *
 * <pre>
 *   def body = exchange.getIn().getBody(String)
 *   exchange.getIn().setBody("result")
 *   exchange.getIn().setHeader("key", value)
 * </pre>
 *
 * <p>This mock delegates all In-message operations to the same
 * {@link SimpleMessage} instance that {@code inputMessage} refers to,
 * so both access paths see the same data.</p>
 */
public class CamelExchangeMock {

    private final SimpleMessage inMessage;

    public CamelExchangeMock(SimpleMessage message) {
        this.inMessage = message;
    }

    /** Returns the "in" message (the SAP CPI inputMessage). */
    public SimpleMessage getIn() {
        return inMessage;
    }

    /** Returns the "out" message — delegates to the same in-message for simplicity. */
    public SimpleMessage getOut() {
        return inMessage;
    }

    /** Returns the "message" (Camel sometimes uses this instead of getIn()). */
    public SimpleMessage getMessage() {
        return inMessage;
    }

    /**
     * Returns a no-op property — scripts occasionally read exchange properties
     * like {@code exchange.getProperty("CamelExceptionCaught")}.
     */
    public Object getProperty(String name) {
        return null;
    }

    public void setProperty(String name, Object value) {
        // no-op in mock context
    }
}
