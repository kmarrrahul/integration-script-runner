package com.sap.aii.mapping.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Stub annotation for SAP PI/PO UDF parameter metadata. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface UDFParameter {
    String value() default "";
    String name()  default "";
}
