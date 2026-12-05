package mx.ipn.escom.sma.metro4.model;

/**
 * Tipos de perturbaciones e incidentes exógenos generados por el agente Ghost (Sección 5.3).
 */
public enum TipoIncidente {
    LLUVIA("Lluvia en la Línea (Marcha Lenta)", true),
    CAIDA_PERSONA("Caída de Persona a las Vías", false),
    CAIDA_OBJETO("Caída de Objeto a las Vías", false);

    private final String descripcion;
    private final boolean global;

    TipoIncidente(String descripcion, boolean global) {
        this.descripcion = descripcion;
        this.global = global;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public boolean isGlobal() {
        return global;
    }
}
