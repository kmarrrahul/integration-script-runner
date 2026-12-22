package com.sap.it.api.message;

/** Stub for SAP CPI MessageAccessor — provides access to the in/out message pair. */
public interface MessageAccessor {
    Message getMessage(MessageDirection direction) throws Exception;
    Message getIn() throws Exception;
    Message getOut() throws Exception;
}
