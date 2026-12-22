package com.sap.it.api;

public interface ITApi {

    /**
     * Inner interface alias — some scripts import this as
     * {@code com.sap.it.api.ITApi.ValueMappingApi}.
     * The canonical interface is {@code com.sap.it.api.mapping.ValueMappingApi}.
     */
    interface ValueMappingApi extends ITApi {
        String getMappedValue(String sourceAgency, String sourceScheme, String sourceValue,
                              String targetAgency, String targetScheme) throws Exception;
    }
}
