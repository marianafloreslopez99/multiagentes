package mx.ipn.escom.sma.metro4.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Snapshot del estado operativo local de un Agente Estación.
 */
public class EstadoEstacionSnapshot {
    private final int indice;
    private final String nombreEstacion;
    private final String nombreAgente;
    private final double km;
    private boolean viaSurSuspendida;
    private boolean viaNorteSuspendida;
    private final List<IncidenteActivo> incidentesSur = new ArrayList<>();
    private final List<IncidenteActivo> incidentesNorte = new ArrayList<>();
    private int totalIncidentesResueltos;

    public EstadoEstacionSnapshot(EstacionInfo info) {
        this.indice = info.getIndice();
        this.nombreEstacion = info.getNombre();
        this.nombreAgente = info.getAgentLocalName();
        this.km = info.getKmAcumulado();
        this.viaSurSuspendida = false;
        this.viaNorteSuspendida = false;
        this.totalIncidentesResueltos = 0;
    }

    public int getIndice() { return indice; }
    public String getNombreEstacion() { return nombreEstacion; }
    public String getNombreAgente() { return nombreAgente; }
    public double getKm() { return km; }
    public boolean isViaSurSuspendida() { return viaSurSuspendida; }
    public void setViaSurSuspendida(boolean viaSurSuspendida) { this.viaSurSuspendida = viaSurSuspendida; }
    public boolean isViaNorteSuspendida() { return viaNorteSuspendida; }
    public void setViaNorteSuspendida(boolean viaNorteSuspendida) { this.viaNorteSuspendida = viaNorteSuspendida; }
    public List<IncidenteActivo> getIncidentesSur() { return incidentesSur; }
    public List<IncidenteActivo> getIncidentesNorte() { return incidentesNorte; }
    public int getTotalIncidentesResueltos() { return totalIncidentesResueltos; }
    public void setTotalIncidentesResueltos(int totalIncidentesResueltos) { this.totalIncidentesResueltos = totalIncidentesResueltos; }

    public String getEstadoTexto() {
        if (viaSurSuspendida && viaNorteSuspendida) return "SUSPENDIDA AMBAS VÍAS";
        if (viaSurSuspendida) return "INCIDENTE VÍA SUR";
        if (viaNorteSuspendida) return "INCIDENTE VÍA NORTE";
        return "OPERATIVA NORMAL";
    }
}
