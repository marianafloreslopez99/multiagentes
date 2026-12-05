package mx.ipn.escom.sma.metro4.agents;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.lang.acl.ACLMessage;
import mx.ipn.escom.sma.metro4.config.SimConfig;
import mx.ipn.escom.sma.metro4.metrics.MetricasDesempeno;
import mx.ipn.escom.sma.metro4.model.*;
import mx.ipn.escom.sma.metro4.protocol.ProtocoloFIPA;

import java.util.*;

/**
 * Agente Estación (10 instancias: Estacion-01 a Estacion-10).
 * Representa las condiciones locales de su estación en ambos sentidos (SUR y NORTE),
 * recibe notificaciones de incidentes puntuales (caída de persona u objeto) desde Ghost,
 * gestiona la atención y resolución local de múltiples incidentes concurrentes sin que
 * el cierre de uno elimine prematuramente otro activo, y notifica al Puesto de Control.
 */
public class EstacionAgent extends Agent {

    private int indiceEstacion = 0;
    private EstacionInfo infoEstacion;

    private final Map<String, IncidenteActivo> incidentesActivosSur = new LinkedHashMap<>();
    private final Map<String, IncidenteActivo> incidentesActivosNorte = new LinkedHashMap<>();
    private int totalIncidentesResueltos = 0;

    private static class NotificacionResolucionPendiente {
        final IncidenteActivo incidente;
        final String replyWithId;
        double tiempoEnvioSim;
        int reintentos;

        NotificacionResolucionPendiente(IncidenteActivo inc, String replyWithId, double tiempoEnvioSim) {
            this.incidente = inc;
            this.replyWithId = replyWithId;
            this.tiempoEnvioSim = tiempoEnvioSim;
            this.reintentos = 0;
        }
    }

    private final Map<String, NotificacionResolucionPendiente> resolucionesPendientesAck = new HashMap<>();

    @Override
    protected void setup() {
        Object[] args = getArguments();
        if (args != null && args.length > 0) {
            this.indiceEstacion = ProtocoloFIPA.parseIntSafe(String.valueOf(args[0]), 0);
        } else {
            String local = getLocalName();
            int dash = local.lastIndexOf('-');
            if (dash > 0) {
                this.indiceEstacion = Math.max(0, ProtocoloFIPA.parseIntSafe(local.substring(dash + 1), 1) - 1);
            }
        }
        this.infoEstacion = Linea4Mapa.getEstacion(indiceEstacion);

        registrarEnDF();
        sincronizarSnapshot();

        addBehaviour(new ReceptorMensajesEstacionBehaviour(this));
        addBehaviour(new AtencionIncidentesLocalesBehaviour(this, SimConfig.getTickPeriodMillis()));
    }

    private void registrarEnDF() {
        try {
            DFAgentDescription dfd = new DFAgentDescription();
            dfd.setName(getAID());
            ServiceDescription sd = new ServiceDescription();
            sd.setType("agente-estacion-linea4");
            sd.setName(getLocalName());
            dfd.addServices(sd);
            DFService.register(this, dfd);
        } catch (Exception ignored) {
        }
    }

    private class ReceptorMensajesEstacionBehaviour extends CyclicBehaviour {
        public ReceptorMensajesEstacionBehaviour(Agent a) {
            super(a);
        }

        @Override
        public void action() {
            ACLMessage msg = myAgent.receive();
            if (msg == null) {
                block();
                return;
            }

            Map<String, String> kv = ProtocoloFIPA.parsearContenido(msg.getContent());
            String tipo = kv.getOrDefault("tipo", "");

            if (msg.getPerformative() == ACLMessage.CONFIRM || ProtocoloFIPA.TIPO_ACK_CONFIRMACION.equals(tipo)) {
                String ackId = msg.getInReplyTo() != null ? msg.getInReplyTo() : kv.getOrDefault("ackId", "");
                if (resolucionesPendientesAck.remove(ackId) != null) {
                    MetricasDesempeno.getInstance().incConfirmacionesRecibidas();
                }
                return;
            }

            if (ProtocoloFIPA.TIPO_EVENTO_INCIDENTE_PUNTUAL.equals(tipo)) {
                String idInc = kv.getOrDefault("incidenteId", "INC-" + System.nanoTime());
                String tipoIncStr = kv.getOrDefault("tipoIncidente", TipoIncidente.CAIDA_OBJETO.name());
                String sentidoStr = kv.getOrDefault("sentido", Sentido.SUR.name());
                double duracion = ProtocoloFIPA.parseDoubleSafe(kv.get("duracion"), 50.0);

                TipoIncidente tipoInc = TipoIncidente.valueOf(tipoIncStr);
                Sentido sentido = Sentido.valueOf(sentidoStr);
                double ahoraSim = MetricasDesempeno.getInstance().getRelojSimulacionSeg();

                IncidenteActivo nuevo = new IncidenteActivo(idInc, tipoInc, indiceEstacion, sentido, ahoraSim, duracion);
                if (sentido == Sentido.SUR) {
                    incidentesActivosSur.put(idInc, nuevo);
                } else {
                    incidentesActivosNorte.put(idInc, nuevo);
                }

                ProtocoloFIPA.enviarConfirmacion(myAgent, msg, "INCIDENTE_REGISTRADO_EN_ESTACION");
                notificarIncidenteActivoAlPC(nuevo);
                sincronizarSnapshot();
            }
        }
    }

    private class AtencionIncidentesLocalesBehaviour extends TickerBehaviour {
        public AtencionIncidentesLocalesBehaviour(Agent a, long period) {
            super(a, period);
        }

        @Override
        protected void onTick() {
            long desiredPeriod = SimConfig.getTickPeriodMillis();
            if (Math.abs(getPeriod() - desiredPeriod) > 5L) {
                reset(desiredPeriod);
            }
            if (SimConfig.isSimulacionPausada()) {
                return;
            }

            double dt = SimConfig.PASO_SIMULACION_SEG;
            double ahoraSim = MetricasDesempeno.getInstance().getRelojSimulacionSeg();

            procesarMapaIncidentes(incidentesActivosSur, dt);
            procesarMapaIncidentes(incidentesActivosNorte, dt);
            verificarReintentosResolucion(ahoraSim);
            sincronizarSnapshot();
        }

        private void procesarMapaIncidentes(Map<String, IncidenteActivo> mapa, double dt) {
            if (mapa.isEmpty()) return;
            Iterator<Map.Entry<String, IncidenteActivo>> it = mapa.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<String, IncidenteActivo> entry = it.next();
                IncidenteActivo inc = entry.getValue();
                inc.setTiempoRestanteSim(inc.getTiempoRestanteSim() - dt);
                if (inc.getTiempoRestanteSim() <= 0.0) {
                    inc.setResuelto(true);
                    it.remove();
                    totalIncidentesResueltos++;
                    boolean quedanOtrosEnMismoSentido = !mapa.isEmpty();
                    enviarNotificacionResolucionAlPC(inc, quedanOtrosEnMismoSentido);
                }
            }
        }

        private void verificarReintentosResolucion(double ahoraSim) {
            if (resolucionesPendientesAck.isEmpty()) return;
            Iterator<Map.Entry<String, NotificacionResolucionPendiente>> it = resolucionesPendientesAck.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<String, NotificacionResolucionPendiente> entry = it.next();
                NotificacionResolucionPendiente pend = entry.getValue();
                if (ahoraSim - pend.tiempoEnvioSim >= SimConfig.TIMEOUT_ACK_SEG) {
                    if (pend.reintentos < SimConfig.MAX_REINTENTOS_ACL) {
                        pend.reintentos++;
                        pend.tiempoEnvioSim = ahoraSim;
                        MetricasDesempeno.getInstance().incMensajesRetransmitidos();
                        Map<String, IncidenteActivo> mapaSentido =
                                (pend.incidente.getSentido() == Sentido.SUR) ? incidentesActivosSur : incidentesActivosNorte;
                        reenviarResolucionAlPC(pend.incidente, !mapaSentido.isEmpty(), pend.replyWithId);
                    } else {
                        it.remove();
                    }
                }
            }
        }
    }

    private void notificarIncidenteActivoAlPC(IncidenteActivo inc) {
        Map<String, String> campos = new HashMap<>();
        campos.put("incidenteId", inc.getIdIncidente());
        campos.put("estacionIdx", String.valueOf(indiceEstacion));
        campos.put("estacionNombre", infoEstacion.getNombre());
        campos.put("sentido", inc.getSentido().name());
        campos.put("tipoIncidente", inc.getTipo().name());
        campos.put("duracion", String.format(Locale.US, "%.1f", inc.getDuracionTotalSim()));

        ACLMessage inform = ProtocoloFIPA.crearMensaje(
            ACLMessage.INFORM,
            SimConfig.AID_PUESTO_CONTROL,
            ProtocoloFIPA.PROTO_INCIDENTES,
            "CONV-INC-" + inc.getIdIncidente(),
            ProtocoloFIPA.TIPO_REPORTE_INCIDENTE_ACTIVO,
            campos,
            true
        );
        ProtocoloFIPA.enviarMensaje(this, inform);
    }

    private void enviarNotificacionResolucionAlPC(IncidenteActivo inc, boolean quedanOtrosEnMismoSentido) {
        Map<String, String> campos = new HashMap<>();
        campos.put("incidenteId", inc.getIdIncidente());
        campos.put("estacionIdx", String.valueOf(indiceEstacion));
        campos.put("estacionNombre", infoEstacion.getNombre());
        campos.put("sentido", inc.getSentido().name());
        campos.put("tipoIncidente", inc.getTipo().name());
        campos.put("viaLibreEnSentido", String.valueOf(!quedanOtrosEnMismoSentido));
        campos.put("duracionAtencion", String.format(Locale.US, "%.1f", inc.getDuracionTotalSim()));

        ACLMessage msg = ProtocoloFIPA.crearMensaje(
            ACLMessage.INFORM,
            SimConfig.AID_PUESTO_CONTROL,
            ProtocoloFIPA.PROTO_INCIDENTES,
            "CONV-INC-RES-" + inc.getIdIncidente(),
            ProtocoloFIPA.TIPO_INCIDENTE_RESUELTO,
            campos,
            true
        );

        double ahoraSim = MetricasDesempeno.getInstance().getRelojSimulacionSeg();
        if (msg.getReplyWith() != null) {
            resolucionesPendientesAck.put(
                msg.getReplyWith(),
                new NotificacionResolucionPendiente(inc, msg.getReplyWith(), ahoraSim)
            );
        }
        ProtocoloFIPA.enviarMensaje(this, msg);
    }

    private void reenviarResolucionAlPC(IncidenteActivo inc, boolean quedanOtros, String replyWithId) {
        Map<String, String> campos = new HashMap<>();
        campos.put("incidenteId", inc.getIdIncidente());
        campos.put("estacionIdx", String.valueOf(indiceEstacion));
        campos.put("estacionNombre", infoEstacion.getNombre());
        campos.put("sentido", inc.getSentido().name());
        campos.put("tipoIncidente", inc.getTipo().name());
        campos.put("viaLibreEnSentido", String.valueOf(!quedanOtros));
        campos.put("reintento", "true");

        ACLMessage msg = ProtocoloFIPA.crearMensaje(
            ACLMessage.INFORM,
            SimConfig.AID_PUESTO_CONTROL,
            ProtocoloFIPA.PROTO_INCIDENTES,
            "CONV-INC-RES-" + inc.getIdIncidente(),
            ProtocoloFIPA.TIPO_INCIDENTE_RESUELTO,
            campos,
            false
        );
        msg.setReplyWith(replyWithId);
        ProtocoloFIPA.enviarMensaje(this, msg);
    }

    private void sincronizarSnapshot() {
        EstadoEstacionSnapshot snap = MetricasDesempeno.getInstance().getEstadoEstacion(indiceEstacion);
        if (snap == null) return;
        synchronized (snap) {
            snap.setViaSurSuspendida(!incidentesActivosSur.isEmpty());
            snap.setViaNorteSuspendida(!incidentesActivosNorte.isEmpty());
            snap.getIncidentesSur().clear();
            snap.getIncidentesSur().addAll(incidentesActivosSur.values());
            snap.getIncidentesNorte().clear();
            snap.getIncidentesNorte().addAll(incidentesActivosNorte.values());
            snap.setTotalIncidentesResueltos(totalIncidentesResueltos);
        }
    }
}
