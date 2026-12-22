package com.sap.gateway.ip.core.customdev.util;

import javax.xml.namespace.QName;

/**
 * Stub for SAP CPI SoapHeader.
 *
 * <p>Common construction patterns in CPI scripts:</p>
 * <pre>
 *   new SoapHeader(new QName(ns, local), xmlString, mustUnderstand, actor)
 *   new SoapHeader(namespaceURI, localPart, content)
 * </pre>
 */
public class SoapHeader {

    private String localPart;
    private String namespaceURI;
    private Object content;
    private boolean mustUnderstand;
    private String actor;

    public SoapHeader() {}

    /** SAP CPI 3-arg constructor: (namespaceURI, localPart, content). */
    public SoapHeader(String namespaceURI, String localPart, Object content) {
        this.namespaceURI  = namespaceURI;
        this.localPart     = localPart;
        this.content       = content;
    }

    /**
     * SAP CPI 4-arg constructor: (QName, content, mustUnderstand, actor).
     * Used as: {@code new SoapHeader(new QName(ns, local), xmlString, false, "")}
     */
    public SoapHeader(QName name, Object content, boolean mustUnderstand, String actor) {
        this.namespaceURI   = name != null ? name.getNamespaceURI() : "";
        this.localPart      = name != null ? name.getLocalPart()    : "";
        this.content        = content;
        this.mustUnderstand = mustUnderstand;
        this.actor          = actor;
    }

    public String  getLocalPart()   { return localPart     != null ? localPart     : ""; }
    public String  getNamespaceURI(){ return namespaceURI  != null ? namespaceURI  : ""; }
    public Object  getContent()     { return content; }
    public boolean isMustUnderstand(){ return mustUnderstand; }
    public String  getActor()       { return actor != null ? actor : ""; }

    public void setLocalPart(String localPart)      { this.localPart = localPart; }
    public void setNamespaceURI(String namespaceURI){ this.namespaceURI = namespaceURI; }
    public void setContent(Object content)          { this.content = content; }
}
