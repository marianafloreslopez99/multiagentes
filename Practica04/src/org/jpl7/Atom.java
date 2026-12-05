package org.jpl7;

/**
 * =============================================================================
 * CLASE: Atom (Capa JPL org.jpl7)
 * =============================================================================
 * Representa un átomo de Prolog (identificador o constante de texto).
 * =============================================================================
 */
public class Atom extends Term {
    private final String value;

    public Atom(String value) {
        this.value = value != null ? value : "";
    }

    @Override
    public String name() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
