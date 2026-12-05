package org.jpl7;

/**
 * =============================================================================
 * CLASE: Term (Capa JPL org.jpl7)
 * =============================================================================
 * Clase base abstracta para todos los términos de Prolog en JPL.
 * =============================================================================
 */
public abstract class Term {

    /** Retorna la representación nominal del término */
    public String name() {
        return toString();
    }

    /** Retorna el valor entero si corresponde */
    public int intValue() {
        throw new UnsupportedOperationException("El término no es de tipo entero");
    }

    /** Retorna el valor en formato long */
    public long longValue() {
        return intValue();
    }
}
