package com.sap.it.api;

import com.sap.it.api.exception.InvalidContextException;
import com.sap.it.api.securestore.SecureStoreClassImpl;
import com.sap.it.api.securestore.SecureStoreService;

import java.lang.reflect.Proxy;

public class ITApiFactory {

    /**
     * {@code ITApiFactory.getApi()} — older CPI API used in some scripts.
     * Delegates to {@link #getService(Class, Object)}.
     */
    public static <T extends ITApi> T getApi(Class<? extends ITApi> apiType,
                                             Object context)
            throws InvalidContextException {
        return getService(apiType, context);
    }

    @SuppressWarnings("unchecked")
    public static <T extends ITApi> T getService(Class<? extends ITApi> apiType,
                                                 Object context)
            throws InvalidContextException {

        // Return the real SecureStore stub for credential lookups
        if (SecureStoreService.class.isAssignableFrom(apiType)) {
            return (T) new SecureStoreClassImpl();
        }

        // For all other SAP ITApi subtypes (KeystoreService, ValueMappingApi, IFlow …)
        // return a no-op JDK dynamic proxy so scripts compile and run past the
        // getService() call without NullPointerExceptions on method returns.
        return (T) Proxy.newProxyInstance(
                apiType.getClassLoader(),
                new Class[]{ apiType },
                (proxy, method, args) -> {
                    Class<?> ret = method.getReturnType();
                    if (ret == void.class   || ret == Void.class)    return null;
                    if (ret == boolean.class || ret == Boolean.class) return false;
                    if (ret == int.class     || ret == Integer.class) return 0;
                    if (ret == long.class    || ret == Long.class)    return 0L;
                    if (ret == double.class  || ret == Double.class)  return 0.0;
                    if (ret == String.class)                          return "";
                    return null;
                });
    }
}
