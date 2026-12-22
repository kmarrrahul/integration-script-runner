package com.sap.it.api.exception;

public class ITApiException extends Exception {
    public  ITApiException() {
    }

    public ITApiException(String message) {
        super(message);
    }

    public ITApiException(String message, Throwable cause) {
        super(message, cause);
    }

    public ITApiException(Throwable cause) {
        super(cause);
    }

    public ITApiException(String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
        super(message, cause, enableSuppression, writableStackTrace);
    }
}
