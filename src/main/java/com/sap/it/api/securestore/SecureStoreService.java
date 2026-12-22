package com.sap.it.api.securestore;

import com.sap.it.api.ITApi;
import com.sap.it.api.securestore.exception.SecureStoreException;

public interface SecureStoreService extends ITApi {
    public UserCredential getUserCredential(String alias)
            throws SecureStoreException;
    public AccessTokenAndUser getAccesTokenForOauth2AuthorizationCodeCredential(String credentialName)
            throws SecureStoreException;
}
