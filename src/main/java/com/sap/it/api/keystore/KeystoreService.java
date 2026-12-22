package com.sap.it.api.keystore;

import com.sap.it.api.ITApi;
import java.security.KeyStore;

/** Stub for SAP CPI KeystoreService — provides keystore/certificate access. */
public interface KeystoreService extends ITApi {
    KeyStore getKeyStore() throws Exception;
    java.security.cert.Certificate getCertificate(String alias) throws Exception;
    java.security.PrivateKey getPrivateKey(String alias, char[] password) throws Exception;
}
