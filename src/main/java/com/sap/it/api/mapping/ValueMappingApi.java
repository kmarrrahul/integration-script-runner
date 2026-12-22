package com.sap.it.api.mapping;

import com.sap.it.api.ITApi;

/**
 * Stub for SAP CPI ValueMappingApi — performs value-mapping lookups.
 * In playground mode all lookups return an empty string.
 */
public interface ValueMappingApi extends ITApi {

    /**
     * Looks up a mapped value.
     *
     * @return the mapped target value, or empty string if not found
     */
    String getMappedValue(String sourceAgency, String sourceScheme, String sourceValue,
                          String targetAgency, String targetScheme) throws Exception;
}
