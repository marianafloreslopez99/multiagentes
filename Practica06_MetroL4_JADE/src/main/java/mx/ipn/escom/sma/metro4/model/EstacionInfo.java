package mx.ipn.escom.sma.metro4.model;

/**
 * Información inmutable de cada estación del entorno de referencia (Sección 3).
 */
public class EstacionInfo {
    private final int orden;              // 1..10
    private final int indice;             // 0..9
    private final String nombre;
    private final int distanciaAnteriorM; // metros desde la estación anterior
    private final double kmAcumulado;     // posición en km desde Martín Carrera (0.0 a 9.3 km)
    private final String agentLocalName;

    public EstacionInfo(int orden, String nombre, int distanciaAnteriorM, double kmAcumulado, String agentLocalName) {
        this.orden = orden;
        this.indice = orden - 1;
        this.nombre = nombre;
        this.distanciaAnteriorM = distanciaAnteriorM;
        this.kmAcumulado = kmAcumulado;
        this.agentLocalName = agentLocalName;
    }

    public int getOrden() {
        return orden;
    }

    public int getIndice() {
        return indice;
    }

    public String getNombre() {
        return nombre;
    }

    public int getDistanciaAnteriorM() {
        return distanciaAnteriorM;
    }

    public double getKmAcumulado() {
        return kmAcumulado;
    }

    public String getAgentLocalName() {
        return agentLocalName;
    }

    public boolean esTerminal() {
        return indice == 0 || indice == 9;
    }

    @Override
    public String toString() {
        return String.format("%d. %s (%.1f km)", orden, nombre, kmAcumulado);
    }
}
