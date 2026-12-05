package mx.ipn.escom.sma.metro4.model;

/**
 * Representa los dos sentidos de circulación de la Línea 4 del Metro CDMX.
 */
public enum Sentido {
    SUR("SUR (Martín Carrera -> Santa Anita)", 1),
    NORTE("NORTE (Santa Anita -> Martín Carrera)", -1);

    private final String descripcion;
    private final int signoAvance;

    Sentido(String descripcion, int signoAvance) {
        this.descripcion = descripcion;
        this.signoAvance = signoAvance;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public int getSignoAvance() {
        return signoAvance;
    }

    public Sentido invertir() {
        return this == SUR ? NORTE : SUR;
    }
}
