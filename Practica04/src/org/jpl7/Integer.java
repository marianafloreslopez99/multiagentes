package org.jpl7;

/**
 * =============================================================================
 * CLASE: Integer (Capa JPL org.jpl7)
 * =============================================================================
 * Representa un número entero de Prolog (ej. costos, distancias, coordenadas).
 * =============================================================================
 */
public class Integer extends Term {
    private final long value;

    public Integer(long value) {
        this.value = value;
    }

    @Override
    public int intValue() {
        return (int) value;
    }

    @Override
    public long longValue() {
        return value;
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
