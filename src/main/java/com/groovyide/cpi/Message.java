package com.groovyide.cpi;

/**
 * Stub alias used by some CPI scripts imported from legacy iFlow projects.
 * Extends the canonical SAP CPI Message interface so SimpleMessage satisfies
 * both types and CliRunner's instanceof check still passes.
 */
public interface Message extends com.sap.gateway.ip.core.customdev.util.Message {
}
