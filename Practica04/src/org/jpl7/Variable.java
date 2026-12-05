package org.jpl7;

/**
 * =============================================================================
 * CLASE: Variable (Capa JPL org.jpl7)
 * =============================================================================
 * Representa una variable de Prolog susceptible a unificación (ej. RutaTexto, Costo).
 * =============================================================================
 */
public class Variable extends Term {
    private final String name;

    public Variable(String name) {
        this.name = name;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public String toString() {
        return name;
    }
}
