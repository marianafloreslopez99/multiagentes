package mx.ipn.escom.sma.metro4.metrics;

import mx.ipn.escom.sma.metro4.config.SimConfig;
import mx.ipn.escom.sma.metro4.model.*;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Colector central de estado de observación, bitácoras y métricas de desempeño
 * (Sección 5.4 y 6.7 de la Actividad 3.2).
 */
public class MetricasDesempeno {
    private static final MetricasDesempeno INSTANCE = new MetricasDesempeno();

    private volatile double relojSimulacionSeg = 0.0;
    private volatile boolean lluviaActiva = false;
    private volatile double tiempoRestanteLluviaSeg = 0.0;

    private final Map<String, TelemetriaTren> telemetriaTrenes = new ConcurrentHashMap<>();
    private final Map<Integer, EstadoEstacionSnapshot> estadoEstaciones = new ConcurrentHashMap<>();
    private final List<String> colaDepositoMartinCarrera = Collections.synchronizedList(new ArrayList<>());

    private final Deque<RegistroMensajeACL> historialMensajesACL = new ConcurrentLinkedDeque<>();
    private final Deque<String> bitacoraEventosOperativos = new ConcurrentLinkedDeque<>();

    // Indicadores cuantitativos de desempeño
    private final AtomicInteger trenesDespachadosTotal = new AtomicInteger(0);
    private final AtomicInteger detencionesPorSeguridad = new AtomicInteger(0);
    private final AtomicInteger reduccionesPreventivasVelocidad = new AtomicInteger(0);
    private final AtomicInteger detencionesPorIncidente = new AtomicInteger(0);
    private final AtomicInteger eventosLluviaGenerados = new AtomicInteger(0);
    private final AtomicInteger incidentesCaidaPersona = new AtomicInteger(0);
    private final AtomicInteger incidentesCaidaObjeto = new AtomicInteger(0);
    private final AtomicInteger incidentesResueltos = new AtomicInteger(0);
    private final AtomicInteger inversionesSentidoCompletadas = new AtomicInteger(0);

    // Métricas FIPA-ACL
    private final AtomicLong mensajesEnviadosTotal = new AtomicLong(0);
    private final AtomicLong confirmacionesRecibidas = new AtomicLong(0);
    private final AtomicLong mensajesRetransmitidos = new AtomicLong(0);
    private final AtomicLong mensajesTardiosDescartados = new AtomicLong(0);
    private final AtomicLong mensajesPerdidosSimulados = new AtomicLong(0);

    private volatile double separacionMinimaObservadaKm = 9.3;
    private volatile double sumaTiemposDespachoSeg = 0.0;
    private volatile double ultimoTiempoDespachoSeg = 0.0;
    private volatile double sumaTiemposRecuperacionServicioSeg = 0.0;
    private final AtomicInteger conteoRecuperacionesServicio = new AtomicInteger(0);

    // Comandos manuales solicitados desde la GUI para pruebas (procesados por Ghost o PC)
    private final Queue<String> colaComandosPrueba = new ConcurrentLinkedDeque<>();

    private MetricasDesempeno() {
        reiniciar();
    }

    public static MetricasDesempeno getInstance() {
        return INSTANCE;
    }

    public synchronized void reiniciar() {
        relojSimulacionSeg = 0.0;
        lluviaActiva = false;
        tiempoRestanteLluviaSeg = 0.0;
        telemetriaTrenes.clear();
        estadoEstaciones.clear();
        colaDepositoMartinCarrera.clear();
        historialMensajesACL.clear();
        bitacoraEventosOperativos.clear();

        for (int i = 1; i <= SimConfig.NUM_TRENES; i++) {
            String nombre = SimConfig.getNombreAgenteTren(i);
            telemetriaTrenes.put(nombre, new TelemetriaTren(nombre, i));
            colaDepositoMartinCarrera.add(nombre);
        }
        for (EstacionInfo est : Linea4Mapa.ESTACIONES) {
            estadoEstaciones.put(est.getIndice(), new EstadoEstacionSnapshot(est));
        }

        trenesDespachadosTotal.set(0);
        detencionesPorSeguridad.set(0);
        reduccionesPreventivasVelocidad.set(0);
        detencionesPorIncidente.set(0);
        eventosLluviaGenerados.set(0);
        incidentesCaidaPersona.set(0);
        incidentesCaidaObjeto.set(0);
        incidentesResueltos.set(0);
        inversionesSentidoCompletadas.set(0);

        mensajesEnviadosTotal.set(0);
        confirmacionesRecibidas.set(0);
        mensajesRetransmitidos.set(0);
        mensajesTardiosDescartados.set(0);
        mensajesPerdidosSimulados.set(0);

        separacionMinimaObservadaKm = 9.3;
        sumaTiemposDespachoSeg = 0.0;
        ultimoTiempoDespachoSeg = 0.0;
        sumaTiemposRecuperacionServicioSeg = 0.0;
        conteoRecuperacionesServicio.set(0);
    }

    public void avanzarRelojSimulacion(double deltaSeg) {
        relojSimulacionSeg += deltaSeg;
    }

    public double getRelojSimulacionSeg() {
        return relojSimulacionSeg;
    }

    public String getRelojFormateado() {
        int totalSec = (int) Math.round(relojSimulacionSeg);
        int hrs = totalSec / 3600;
        int min = (totalSec % 3600) / 60;
        int sec = totalSec % 60;
        return String.format("%02d:%02d:%02d (%.0f s)", hrs + 6, min, sec, relojSimulacionSeg);
    }

    public void actualizarTelemetriaTren(TelemetriaTren t) {
        if (t != null) {
            telemetriaTrenes.put(t.getNombreAgente(), t.copiar());
        }
    }

    public TelemetriaTren getTelemetriaTren(String nombreAgente) {
        return telemetriaTrenes.get(nombreAgente);
    }

    public List<TelemetriaTren> getListaTelemetriaTrenesOrdenada() {
        List<TelemetriaTren> lista = new ArrayList<>(telemetriaTrenes.values());
        lista.sort(Comparator.comparingInt(TelemetriaTren::getNumeroTren));
        return lista;
    }

    public EstadoEstacionSnapshot getEstadoEstacion(int idx) {
        return estadoEstaciones.get(idx);
    }

    public List<EstadoEstacionSnapshot> getListaEstadosEstaciones() {
        List<EstadoEstacionSnapshot> lista = new ArrayList<>(estadoEstaciones.values());
        lista.sort(Comparator.comparingInt(EstadoEstacionSnapshot::getIndice));
        return lista;
    }

    public void actualizarColaDeposito(Collection<String> nuevaCola) {
        synchronized (colaDepositoMartinCarrera) {
            colaDepositoMartinCarrera.clear();
            colaDepositoMartinCarrera.addAll(nuevaCola);
        }
    }

    public List<String> getColaDepositoMartinCarrera() {
        synchronized (colaDepositoMartinCarrera) {
            return new ArrayList<>(colaDepositoMartinCarrera);
        }
    }

    public void registrarMensajeACL(RegistroMensajeACL reg) {
        mensajesEnviadosTotal.incrementAndGet();
        historialMensajesACL.addFirst(reg);
        while (historialMensajesACL.size() > 400) {
            historialMensajesACL.removeLast();
        }
    }

    public List<RegistroMensajeACL> getHistorialMensajesACL() {
        return new ArrayList<>(historialMensajesACL);
    }

    public void registrarEventoOperativo(String categoria, String detalle) {
        String linea = String.format("[t=%6.1fs] [%s] %s", relojSimulacionSeg, categoria, detalle);
        bitacoraEventosOperativos.addFirst(linea);
        while (bitacoraEventosOperativos.size() > 300) {
            bitacoraEventosOperativos.removeLast();
        }
    }

    public List<String> getBitacoraEventosOperativos() {
        return new ArrayList<>(bitacoraEventosOperativos);
    }

    public synchronized void registrarDespachoTren(String trenId) {
        int n = trenesDespachadosTotal.incrementAndGet();
        if (n > 1) {
            sumaTiemposDespachoSeg += (relojSimulacionSeg - ultimoTiempoDespachoSeg);
        }
        ultimoTiempoDespachoSeg = relojSimulacionSeg;
        registrarEventoOperativo("DESPACHO", "PC autorizó incorporación de " + trenId + " en Martín Carrera (Sentido SUR).");
    }

    public double getIntervaloPromedioDespachoSeg() {
        int n = trenesDespachadosTotal.get();
        if (n <= 1) return 0.0;
        return sumaTiemposDespachoSeg / (n - 1);
    }

    public synchronized void registrarSeparacionObservada(double distKm) {
        if (distKm > 0.01 && distKm < separacionMinimaObservadaKm) {
            separacionMinimaObservadaKm = distKm;
        }
    }

    public double getSeparacionMinimaObservadaKm() {
        return separacionMinimaObservadaKm;
    }

    public synchronized void registrarTiempoRecuperacion(double duracionSeg) {
        sumaTiemposRecuperacionServicioSeg += duracionSeg;
        conteoRecuperacionesServicio.incrementAndGet();
    }

    public double getTiempoPromedioRecuperacionSeg() {
        int c = conteoRecuperacionesServicio.get();
        return c == 0 ? 0.0 : (sumaTiemposRecuperacionServicioSeg / c);
    }

    public boolean isLluviaActiva() { return lluviaActiva; }
    public void setLluviaActiva(boolean lluviaActiva) { this.lluviaActiva = lluviaActiva; }
    public double getTiempoRestanteLluviaSeg() { return tiempoRestanteLluviaSeg; }
    public void setTiempoRestanteLluviaSeg(double t) { this.tiempoRestanteLluviaSeg = Math.max(0.0, t); }

    public int getTrenesDespachadosTotal() { return trenesDespachadosTotal.get(); }
    public void incDetencionesPorSeguridad() { detencionesPorSeguridad.incrementAndGet(); }
    public int getDetencionesPorSeguridad() { return detencionesPorSeguridad.get(); }
    public void incReduccionesPreventivasVelocidad() { reduccionesPreventivasVelocidad.incrementAndGet(); }
    public int getReduccionesPreventivasVelocidad() { return reduccionesPreventivasVelocidad.get(); }
    public void incDetencionesPorIncidente() { detencionesPorIncidente.incrementAndGet(); }
    public int getDetencionesPorIncidente() { return detencionesPorIncidente.get(); }
    public void incEventosLluviaGenerados() { eventosLluviaGenerados.incrementAndGet(); }
    public int getEventosLluviaGenerados() { return eventosLluviaGenerados.get(); }
    public void incIncidentesCaidaPersona() { incidentesCaidaPersona.incrementAndGet(); }
    public int getIncidentesCaidaPersona() { return incidentesCaidaPersona.get(); }
    public void incIncidentesCaidaObjeto() { incidentesCaidaObjeto.incrementAndGet(); }
    public int getIncidentesCaidaObjeto() { return incidentesCaidaObjeto.get(); }
    public void incIncidentesResueltos() { incidentesResueltos.incrementAndGet(); }
    public int getIncidentesResueltos() { return incidentesResueltos.get(); }
    public void incInversionesSentidoCompletadas() { inversionesSentidoCompletadas.incrementAndGet(); }
    public int getInversionesSentidoCompletadas() { return inversionesSentidoCompletadas.get(); }

    public long getMensajesEnviadosTotal() { return mensajesEnviadosTotal.get(); }
    public void incConfirmacionesRecibidas() { confirmacionesRecibidas.incrementAndGet(); }
    public long getConfirmacionesRecibidas() { return confirmacionesRecibidas.get(); }
    public void incMensajesRetransmitidos() { mensajesRetransmitidos.incrementAndGet(); }
    public long getMensajesRetransmitidos() { return mensajesRetransmitidos.get(); }
    public void incMensajesTardiosDescartados() { mensajesTardiosDescartados.incrementAndGet(); }
    public long getMensajesTardiosDescartados() { return mensajesTardiosDescartados.get(); }
    public void incMensajesPerdidosSimulados() { mensajesPerdidosSimulados.incrementAndGet(); }
    public long getMensajesPerdidosSimulados() { return mensajesPerdidosSimulados.get(); }

    public double getRetrasoTotalSistemaSeg() {
        double sum = 0.0;
        for (TelemetriaTren t : telemetriaTrenes.values()) {
            sum += t.getTiempoRetrasoAcumuladoSeg();
        }
        return sum;
    }

    public void encolarComandoPrueba(String cmd) {
        if (cmd != null && !cmd.isBlank()) {
            colaComandosPrueba.add(cmd);
        }
    }

    public String pollComandoPrueba() {
        return colaComandosPrueba.poll();
    }
}
