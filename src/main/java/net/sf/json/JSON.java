package net.sf.json;

/**
 * Minimal stub for net.sf.json.JSON (json-lib).
 * Provides just enough to allow scripts that import the library to compile.
 */
public interface JSON {
    boolean isEmpty();
    int size();
    String toString();
    String toString(int indentFactor);
}
