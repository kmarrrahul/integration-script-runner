package com.sap.it.api.securestore;

import com.sap.it.api.securestore.exception.SecureStoreException;

import java.util.HashMap;
import java.util.Map;

public class SecureStoreClassImpl implements SecureStoreService{
    private static final String MOCK_USER = "playground-user";
    private static final String MOCK_PASSWORD = "playground-mock-password";
    private static final String MOCK_TOKEN = "playground-mock-token";

    @Override
    public UserCredential getUserCredential(String alias) throws SecureStoreException {
        return new UserCredential() {
            @Override
            public String getUsername() {
                return MOCK_USER;
            }

            @Override
            public char[] getPassword() {
                return MOCK_PASSWORD.toCharArray();
            }

            @Override
            public Map<String, String> getCredentialProperties() {
                return new HashMap<>();
            }
        };
    }

    @Override
    public AccessTokenAndUser getAccesTokenForOauth2AuthorizationCodeCredential(String credentialName) throws SecureStoreException {
        return new AccessTokenAndUser() {
            @Override
            public String getAccessToken() {
                return MOCK_TOKEN;
            }

            @Override
            public String getUser() {
                return MOCK_USER;
            }
        };
    }
}
