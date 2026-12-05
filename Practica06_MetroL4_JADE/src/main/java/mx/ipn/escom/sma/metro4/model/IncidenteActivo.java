package mx.ipn.escom.sma.metro4.model;

/**
 * Representa un incidente o perturbación activa en el sistema (Lluvia global o
 * incidente puntual en una estación y sentido específico).
 */
public class IncidenteActivo {
    private final String idIncidente;
    private final TipoIncidente tipo;
    private final int estacionIdx; // -1 si es global (Lluvia), 0..9 si es en estación
    private final Sentido sentido; // null si es global (Lluvia)
    private final double tiempoInicioSim;
    private final double duracionTotalSim;
    private double tiempoRestanteSim;
    private boolean resuelto;

    public IncidenteActivo(String idIncidente, TipoIncidente tipo, int estacionIdx,
                           Sentido sentido, double tiempoInicioSim, double duracionTotalSim) {
        this.idIncidente = idIncidente;
        this.tipo = tipo;
        this.estacionIdx = estacionIdx;
        this.sentido = sentido;
        this.tiempoInicioSim = tiempoInicioSim;
        this.duracionTotalSim = duracionTotalSim;
        this.tiempoRestanteSim = duracionTotalSim;
        this.resuelto = false;
    }

    public String getIdIncidente() {
        return idIncidente;
    }

    public TipoIncidente getTipo() {
        return tipo;
    }

    public int getEstacionIdx() {
        return estacionIdx;
    }

    public Sentido getSentido() {
        return sentido;
    }

    public double getTiempoInicioSim() {
        return tiempoInicioSim;
    }

    public double getDuracionTotalSim() {
        return duracionTotalSim;
    }

    public double getTiempoRestanteSim() {
        return tiempoRestanteSim;
    }

    public void setTiempoRestanteSim(double tiempoRestanteSim) {
        this.tiempoRestanteSim = Math.max(0.0, tiempoRestanteSim);
    }

    public boolean isResuelto() {
        return resuelto;
    }

    public void setResuelto(boolean resuelto) {
        this.resuelto = resuelto;
    }

    public String getClaveAmbito() {
        if (tipo.isGlobal()) {
            return "GLOBAL_LLUVIA";
        }
        return "EST_" + estacionIdx + "_" + (sentido != null ? sentido.name() : "AMBOS");
    }

    @Override
    public String toString() {
        if (tipo.isGlobal()) {
            return String.format("[%s] %s (Restante: %.0fs)", idIncidente, tipo.getDescripcion(), tiempoRestanteSim);
        }
        String nomEst = (estacionIdx >= 0 && estacionIdx < Linea4Mapa.ESTACIONES.size())
                ? Linea4Mapa.getEstacion(estacionIdx).getNombre()
                : ("Est-" + estacionIdx);
        return String.format("[%s] %s en %s [%s] (Restante: %.0fs)",
                idIncidente, tipo.getDescripcion(), nomEst, sentido, tiempoRestanteSim);
    }
}
