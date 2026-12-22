package com.sap.it.api.securestore.exception;

import com.sap.it.api.exception.ITApiException;

public class SecureStoreException extends ITApiException {

    private static final long serialVersionUID = 1L;

    public SecureStoreException() {
            super();

    }

    public SecureStoreException(String message) {
        super(message);
    }

    public SecureStoreException(String message, Throwable cause) {
        super(message, cause);
    }

    public SecureStoreException(Throwable cause) {
        super(cause);
    }

    public SecureStoreException(String message, Throwable cause, boolean enableSuppression,
            boolean writableStackTrace) {
        super(message, cause, enableSuppression, writableStackTrace);
    }
}
