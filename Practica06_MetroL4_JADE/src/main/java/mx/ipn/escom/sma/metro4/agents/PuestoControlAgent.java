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
 * Agente Puesto de Control (PC).
 * Administra la cola inicial de despacho en Martín Carrera, supervisa periódicamente
 * la separación entre trenes (umbral estricto de 0.50 km + umbral preventivo de 0.65 km),
 * coordina el régimen de marcha lenta por lluvia, suspende y reanuda la circulación ante
 * incidentes puntuales (gestionando múltiples eventos simultáneos sin que el cierre de uno
 * elimine indebidamente las restricciones de otro) y autoriza los cambios de vía/sentido.
 */
public class PuestoControlAgent extends Agent {

    private static class RegistroTrenPC {
        final String trenId;
        final int numero;
        long ultimoSeqReporte = -1L;
        double ultimoSimTime = 0.0;
        double posicionKm = 0.0;
        Sentido sentido = Sentido.SUR;
        EstadoTren estado = EstadoTren.EN_DEPOSITO;
        double velocidadKmh = 0.0;
        int estacionActualIdx = 0;
        int estacionSiguienteIdx = 1;
        boolean detenidoPorSeguridadEnviado = false;
        boolean velocidadPreventivaEnviada = false;
        boolean detenidoPorIncidenteEnviado = false;
        String claveAmbitoIncidenteRetenido = null;

        RegistroTrenPC(String trenId, int numero) {
            this.trenId = trenId;
            this.numero = numero;
        }
    }

    private static class OrdenPendienteAck {
        final ACLMessage mensaje;
        double tiempoEnvioSim;
        int reintentos;

        OrdenPendienteAck(ACLMessage mensaje, double tiempoEnvioSim) {
            this.mensaje = mensaje;
            this.tiempoEnvioSim = tiempoEnvioSim;
            this.reintentos = 0;
        }
    }

    private final Deque<String> colaDespacho = new ArrayDeque<>();
    private String ultimoTrenDespachadoId = null;
    private final Map<String, RegistroTrenPC> tablaTrenes = new LinkedHashMap<>();

    private boolean lluviaActiva = false;
    private final Map<String, Set<String>> incidentesActivosPorAmbito = new HashMap<>();
    private final Map<String, String> descripcionIncidentePorId = new HashMap<>();
    private final Map<String, Double> inicioIncidentePorId = new HashMap<>();

    private String trenCambiandoSentidoSantaAnita = null;
    private double expiraReservaSantaAnitaSim = 0.0;
    private String trenCambiandoSentidoMartinCarrera = null;
    private double expiraReservaMartinCarreraSim = 0.0;

    private final Map<String, OrdenPendienteAck> ordenesPendientesAck = new HashMap<>();

    @Override
    protected void setup() {
        registrarEnDF();
        inicializarEstadoPC();

        addBehaviour(new ReceptorCentralFIPABehaviour(this));
        addBehaviour(new CicloSupervisionOperativaBehaviour(this, SimConfig.getTickPeriodMillis()));
    }

    private void registrarEnDF() {
        try {
            DFAgentDescription dfd = new DFAgentDescription();
            dfd.setName(getAID());
            ServiceDescription sd = new ServiceDescription();
            sd.setType("puesto-control-linea4");
            sd.setName(getLocalName());
            dfd.addServices(sd);
            DFService.register(this, dfd);
        } catch (Exception ignored) {
        }
    }

    private void inicializarEstadoPC() {
        colaDespacho.clear();
        tablaTrenes.clear();
        incidentesActivosPorAmbito.clear();
        descripcionIncidentePorId.clear();
        inicioIncidentePorId.clear();
        ordenesPendientesAck.clear();
        ultimoTrenDespachadoId = null;
        lluviaActiva = false;

        for (int i = 1; i <= SimConfig.NUM_TRENES; i++) {
            String id = SimConfig.getNombreAgenteTren(i);
            colaDespacho.addLast(id);
            tablaTrenes.put(id, new RegistroTrenPC(id, i));
        }
        MetricasDesempeno.getInstance().actualizarColaDeposito(colaDespacho);
        MetricasDesempeno.getInstance().registrarEventoOperativo(
            "INICIO",
            "Puesto de Control (PC) en línea. 10 trenes en depósito de Martín Carrera listos para despacho progresivo."
        );
    }

    private class ReceptorCentralFIPABehaviour extends CyclicBehaviour {
        public ReceptorCentralFIPABehaviour(Agent a) {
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
                if (ordenesPendientesAck.remove(ackId) != null) {
                    MetricasDesempeno.getInstance().incConfirmacionesRecibidas();
                }
                return;
            }

            switch (tipo) {
                case ProtocoloFIPA.TIPO_REPORTE_POSICION:
                    procesarReportePosicionTren(kv);
                    break;

                case ProtocoloFIPA.TIPO_SOLICITUD_CAMBIO_SENTIDO:
                    procesarSolicitudCambioSentido(msg, kv);
                    break;

                case ProtocoloFIPA.TIPO_NOTIF_REINGRESO_DEPOSITO:
                    procesarReingresoDeposito(kv);
                    break;

                case ProtocoloFIPA.TIPO_INICIO_LLUVIA:
                    procesarInicioLluvia(msg, kv);
                    break;

                case ProtocoloFIPA.TIPO_FIN_LLUVIA:
                    procesarFinLluvia(msg, kv);
                    break;

                case ProtocoloFIPA.TIPO_EVENTO_INCIDENTE_PUNTUAL:
                case ProtocoloFIPA.TIPO_REPORTE_INCIDENTE_ACTIVO:
                    procesarRegistroIncidentePuntual(msg, kv);
                    break;

                case ProtocoloFIPA.TIPO_INCIDENTE_RESUELTO:
                    procesarResolucionIncidentePuntual(msg, kv);
                    break;

                default:
                    break;
            }
        }
    }

    private class CicloSupervisionOperativaBehaviour extends TickerBehaviour {
        public CicloSupervisionOperativaBehaviour(Agent a, long period) {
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
            MetricasDesempeno.getInstance().avanzarRelojSimulacion(dt);
            double ahoraSim = MetricasDesempeno.getInstance().getRelojSimulacionSeg();

            evaluarDespachoProgresivo(ahoraSim);
            supervisarSeparacionPorSentido(Sentido.SUR);
            supervisarSeparacionPorSentido(Sentido.NORTE);
            supervisarRestriccionesPorIncidentes();
            verificarRetransmisionesACL(ahoraSim);
        }
    }

    private void procesarReportePosicionTren(Map<String, String> kv) {
        String trenId = kv.get("tren");
        if (trenId == null) return;
        RegistroTrenPC reg = tablaTrenes.get(trenId);
        if (reg == null) return;

        long seq = ProtocoloFIPA.parseLongSafe(kv.get("seq"), 0L);
        if (seq > 0 && seq <= reg.ultimoSeqReporte) {
            MetricasDesempeno.getInstance().incMensajesTardiosDescartados();
            return;
        }
        reg.ultimoSeqReporte = seq;
        reg.ultimoSimTime = ProtocoloFIPA.parseDoubleSafe(kv.get("ts"), 0.0);
        reg.posicionKm = ProtocoloFIPA.parseDoubleSafe(kv.get("km"), reg.posicionKm);
        reg.sentido = Sentido.valueOf(kv.getOrDefault("sentido", Sentido.SUR.name()));
        reg.estado = EstadoTren.valueOf(kv.getOrDefault("estado", EstadoTren.EN_CIRCULACION_NORMAL.name()));
        reg.velocidadKmh = ProtocoloFIPA.parseDoubleSafe(kv.get("vel"), 0.0);
        reg.estacionActualIdx = ProtocoloFIPA.parseIntSafe(kv.get("estActual"), 0);
        reg.estacionSiguienteIdx = ProtocoloFIPA.parseIntSafe(kv.get("estSig"), 1);

        if (trenId.equals(trenCambiandoSentidoSantaAnita) && reg.sentido == Sentido.NORTE && reg.estado != EstadoTren.CAMBIANDO_SENTIDO) {
            trenCambiandoSentidoSantaAnita = null;
        }
        if (trenId.equals(trenCambiandoSentidoMartinCarrera) && reg.sentido == Sentido.SUR && reg.estado != EstadoTren.CAMBIANDO_SENTIDO) {
            trenCambiandoSentidoMartinCarrera = null;
        }
    }

    private void evaluarDespachoProgresivo(double ahoraSim) {
        if (colaDespacho.isEmpty()) return;

        if (tieneIncidenteActivo(0, Sentido.SUR)) {
            return;
        }

        if (trenCambiandoSentidoMartinCarrera != null && ahoraSim < expiraReservaMartinCarreraSim) {
            return;
        }

        for (RegistroTrenPC reg : tablaTrenes.values()) {
            if (reg.estado != EstadoTren.EN_DEPOSITO && reg.sentido == Sentido.SUR) {
                if (reg.posicionKm < SimConfig.KM_HABILITACION_DESPACHO_SIGUIENTE) {
                    return;
                }
            }
        }

        if (ultimoTrenDespachadoId != null) {
            RegistroTrenPC precedente = tablaTrenes.get(ultimoTrenDespachadoId);
            if (precedente != null && precedente.estado != EstadoTren.EN_DEPOSITO) {
                boolean alcanzoSiguienteEstacion = (precedente.sentido == Sentido.SUR
                        && precedente.posicionKm >= SimConfig.KM_HABILITACION_DESPACHO_SIGUIENTE)
                        || (precedente.sentido == Sentido.NORTE);
                if (!alcanzoSiguienteEstacion) {
                    return;
                }
            }
        }

        String siguienteTrenId = colaDespacho.pollFirst();
        if (siguienteTrenId == null) return;

        ultimoTrenDespachadoId = siguienteTrenId;
        RegistroTrenPC reg = tablaTrenes.get(siguienteTrenId);
        if (reg != null) {
            reg.posicionKm = 0.0;
            reg.sentido = Sentido.SUR;
            reg.estado = EstadoTren.DETENIDO_EN_ESTACION;
        }

        MetricasDesempeno.getInstance().actualizarColaDeposito(colaDespacho);
        MetricasDesempeno.getInstance().registrarDespachoTren(siguienteTrenId);

        Map<String, String> campos = new HashMap<>();
        campos.put("estacionOrigen", "Martin_Carrera");
        campos.put("sentido", Sentido.SUR.name());
        campos.put("lluvia", String.valueOf(lluviaActiva));

        ACLMessage orden = ProtocoloFIPA.crearMensaje(
            ACLMessage.REQUEST,
            siguienteTrenId,
            ProtocoloFIPA.PROTO_DESPACHO,
            "CONV-DESPACHO-" + siguienteTrenId + "-" + Math.round(ahoraSim),
            ProtocoloFIPA.TIPO_ORDEN_DESPACHO,
            campos,
            true
        );
        enviarConSeguimientoAck(orden, ahoraSim);
    }

    private void supervisarSeparacionPorSentido(Sentido sentido) {
        List<RegistroTrenPC> activosEnSentido = new ArrayList<>();
        for (RegistroTrenPC r : tablaTrenes.values()) {
            if (r.estado != EstadoTren.EN_DEPOSITO && r.sentido == sentido) {
                activosEnSentido.add(r);
            }
        }

        if (sentido == Sentido.SUR) {
            activosEnSentido.sort((a, b) -> Double.compare(b.posicionKm, a.posicionKm));
        } else {
            activosEnSentido.sort((a, b) -> Double.compare(a.posicionKm, b.posicionKm));
        }

        double ahoraSim = MetricasDesempeno.getInstance().getRelojSimulacionSeg();

        for (int i = 0; i < activosEnSentido.size(); i++) {
            RegistroTrenPC actual = activosEnSentido.get(i);
            if (i == 0) {
                if (actual.detenidoPorSeguridadEnviado) {
                    actual.detenidoPorSeguridadEnviado = false;
                    actual.velocidadPreventivaEnviada = false;
                    enviarOrdenSeguridadTren(actual.trenId, ProtocoloFIPA.TIPO_ORDEN_REANUDAR_SEGURIDAD, "Ninguno", 99.9, ahoraSim);
                } else if (actual.velocidadPreventivaEnviada) {
                    actual.velocidadPreventivaEnviada = false;
                    enviarOrdenSeguridadTren(actual.trenId, ProtocoloFIPA.TIPO_ORDEN_VELOCIDAD_NORMAL, "Ninguno", 99.9, ahoraSim);
                }
                continue;
            }

            RegistroTrenPC lider = activosEnSentido.get(i - 1);
            double distKm = Linea4Mapa.calcularSeparacionMismoSentido(lider.posicionKm, actual.posicionKm, sentido);
            MetricasDesempeno.getInstance().registrarSeparacionObservada(distKm);

            double velRelativaKmh = Math.max(0.0, actual.velocidadKmh - lider.velocidadKmh);
            double margenLatenciaKm = SimConfig.kmhToKmPerSec(velRelativaKmh) * 1.5;
            double distEfectivaKm = distKm - margenLatenciaKm;

            if (distKm <= SimConfig.SEPARACION_MINIMA_KM || distEfectivaKm <= SimConfig.SEPARACION_MINIMA_KM) {
                if (!actual.detenidoPorSeguridadEnviado) {
                    actual.detenidoPorSeguridadEnviado = true;
                    actual.velocidadPreventivaEnviada = false;
                    MetricasDesempeno.getInstance().incDetencionesPorSeguridad();
                    MetricasDesempeno.getInstance().registrarEventoOperativo(
                        "SEGURIDAD",
                        String.format(Locale.US, "PC detuvo a %s detrás de %s en vía %s (separación %.2f km <= 0.50 km).",
                                actual.trenId, lider.trenId, sentido.name(), distKm)
                    );
                    enviarOrdenSeguridadTren(actual.trenId, ProtocoloFIPA.TIPO_ORDEN_ALTO_SEGURIDAD, lider.trenId, distKm, ahoraSim);
                }
            } else if (actual.detenidoPorSeguridadEnviado) {
                if (distKm >= SimConfig.SEPARACION_REANUDACION_KM) {
                    actual.detenidoPorSeguridadEnviado = false;
                    MetricasDesempeno.getInstance().registrarEventoOperativo(
                        "SEGURIDAD",
                        String.format(Locale.US, "PC autorizó reanudación de %s (separación recuperada: %.2f km con %s).",
                                actual.trenId, distKm, lider.trenId)
                    );
                    enviarOrdenSeguridadTren(actual.trenId, ProtocoloFIPA.TIPO_ORDEN_REANUDAR_SEGURIDAD, lider.trenId, distKm, ahoraSim);
                }
            } else if (distKm <= SimConfig.SEPARACION_PREVENTIVA_KM) {
                if (!actual.velocidadPreventivaEnviada) {
                    actual.velocidadPreventivaEnviada = true;
                    MetricasDesempeno.getInstance().incReduccionesPreventivasVelocidad();
                    enviarOrdenSeguridadTren(actual.trenId, ProtocoloFIPA.TIPO_ORDEN_VELOCIDAD_PREVENTIVA, lider.trenId, distKm, ahoraSim);
                }
            } else if (actual.velocidadPreventivaEnviada && distKm > SimConfig.SEPARACION_PREVENTIVA_KM + 0.05) {
                actual.velocidadPreventivaEnviada = false;
                enviarOrdenSeguridadTren(actual.trenId, ProtocoloFIPA.TIPO_ORDEN_VELOCIDAD_NORMAL, lider.trenId, distKm, ahoraSim);
            }
        }
    }

    private void enviarOrdenSeguridadTren(String trenId, String tipoOrden, String liderId, double distKm, double ahoraSim) {
        Map<String, String> campos = new HashMap<>();
        campos.put("lider", liderId);
        campos.put("distKm", String.format(Locale.US, "%.3f", distKm));
        ACLMessage msg = ProtocoloFIPA.crearMensaje(
            ACLMessage.REQUEST,
            trenId,
            ProtocoloFIPA.PROTO_SEGURIDAD,
            "CONV-SEG-" + trenId + "-" + ProtocoloFIPA.siguienteSeqId(),
            tipoOrden,
            campos,
            true
        );
        enviarConSeguimientoAck(msg, ahoraSim);
    }

    private void procesarSolicitudCambioSentido(ACLMessage solicitud, Map<String, String> kv) {
        String trenId = kv.getOrDefault("tren", solicitud.getSender().getLocalName());
        int estIdx = ProtocoloFIPA.parseIntSafe(kv.get("estacionIdx"), 9);
        Sentido nuevoSentido = Sentido.valueOf(kv.getOrDefault("nuevoSentido", Sentido.NORTE.name()));
        double ahoraSim = MetricasDesempeno.getInstance().getRelojSimulacionSeg();

        boolean autorizado = true;
        String motivoRechazo = "";

        if (tieneIncidenteActivo(estIdx, nuevoSentido)) {
            autorizado = false;
            motivoRechazo = "Incidente activo en terminal " + Linea4Mapa.getEstacion(estIdx).getNombre();
        }

        if (autorizado) {
            if (estIdx == SimConfig.NUM_ESTACIONES - 1) {
                if (trenCambiandoSentidoSantaAnita != null
                        && !trenCambiandoSentidoSantaAnita.equals(trenId)
                        && ahoraSim < expiraReservaSantaAnitaSim) {
                    autorizado = false;
                    motivoRechazo = "Vía de maniobra en Santa Anita ocupada por " + trenCambiandoSentidoSantaAnita;
                }
            } else if (estIdx == 0) {
                if (trenCambiandoSentidoMartinCarrera != null
                        && !trenCambiandoSentidoMartinCarrera.equals(trenId)
                        && ahoraSim < expiraReservaMartinCarreraSim) {
                    autorizado = false;
                    motivoRechazo = "Vía de maniobra en Martín Carrera ocupada por " + trenCambiandoSentidoMartinCarrera;
                }
            }
        }

        if (autorizado) {
            double kmTerminal = Linea4Mapa.getEstacion(estIdx).getKmAcumulado();
            for (RegistroTrenPC otro : tablaTrenes.values()) {
                if (!otro.trenId.equals(trenId) && otro.estado != EstadoTren.EN_DEPOSITO && otro.sentido == nuevoSentido) {
                    if (Math.abs(otro.posicionKm - kmTerminal) < 0.60) {
                        autorizado = false;
                        motivoRechazo = "Proximidad con " + otro.trenId + " en vía de salida " + nuevoSentido.name();
                        break;
                    }
                }
            }
        }

        if (autorizado) {
            if (estIdx == SimConfig.NUM_ESTACIONES - 1) {
                trenCambiandoSentidoSantaAnita = trenId;
                expiraReservaSantaAnitaSim = ahoraSim + SimConfig.TIEMPO_CAMBIO_SENTIDO_SEG + 10.0;
            } else if (estIdx == 0) {
                trenCambiandoSentidoMartinCarrera = trenId;
                expiraReservaMartinCarreraSim = ahoraSim + SimConfig.TIEMPO_CAMBIO_SENTIDO_SEG + 10.0;
            }
        }

        Map<String, String> campos = new HashMap<>();
        campos.put("tren", trenId);
        campos.put("estacionIdx", String.valueOf(estIdx));
        campos.put("nuevoSentido", nuevoSentido.name());
        campos.put("detalle", autorizado ? "AUTORIZADO" : motivoRechazo);

        ACLMessage resp = ProtocoloFIPA.crearMensaje(
            autorizado ? ACLMessage.AGREE : ACLMessage.REFUSE,
            trenId,
            ProtocoloFIPA.PROTO_CAMBIO_VIA,
            solicitud.getConversationId() != null ? solicitud.getConversationId() : ("CONV-CAMBIO-" + trenId),
            ProtocoloFIPA.TIPO_RESPUESTA_CAMBIO_SENTIDO,
            campos,
            false
        );
        ProtocoloFIPA.enviarMensaje(this, resp);
    }

    private void procesarReingresoDeposito(Map<String, String> kv) {
        String trenId = kv.get("tren");
        if (trenId == null) return;
        RegistroTrenPC reg = tablaTrenes.get(trenId);
        if (reg != null) {
            reg.estado = EstadoTren.EN_DEPOSITO;
            reg.posicionKm = 0.0;
            reg.sentido = Sentido.SUR;
        }
        if (!colaDespacho.contains(trenId)) {
            colaDespacho.addLast(trenId);
            MetricasDesempeno.getInstance().actualizarColaDeposito(colaDespacho);
            MetricasDesempeno.getInstance().registrarEventoOperativo(
                "DEPÓSITO",
                trenId + " se reintegró a la cola del depósito en Martín Carrera tras completar su recorrido."
            );
        }
    }

    private void procesarInicioLluvia(ACLMessage msg, Map<String, String> kv) {
        lluviaActiva = true;
        double duracion = ProtocoloFIPA.parseDoubleSafe(kv.get("duracion"), 80.0);
        MetricasDesempeno.getInstance().setLluviaActiva(true);
        MetricasDesempeno.getInstance().setTiempoRestanteLluviaSeg(duracion);
        MetricasDesempeno.getInstance().registrarEventoOperativo(
            "LLUVIA",
            String.format(Locale.US, "PC recibió alerta de LLUVIA desde Ghost (duración est. %.0fs). Ordenando MARCHA LENTA (18 km/h).", duracion)
        );
        ProtocoloFIPA.enviarConfirmacion(this, msg, "LLUVIA_REGISTRADA_EN_PC");

        double ahoraSim = MetricasDesempeno.getInstance().getRelojSimulacionSeg();
        for (RegistroTrenPC r : tablaTrenes.values()) {
            Map<String, String> campos = new HashMap<>();
            campos.put("velMaxKmh", String.valueOf(SimConfig.VELOCIDAD_MARCHA_LENTA_KMH));
            ACLMessage orden = ProtocoloFIPA.crearMensaje(
                ACLMessage.REQUEST,
                r.trenId,
                ProtocoloFIPA.PROTO_INCIDENTES,
                "CONV-LLUVIA-ON-" + r.trenId,
                ProtocoloFIPA.TIPO_ORDEN_MARCHA_LENTA_ON,
                campos,
                true
            );
            enviarConSeguimientoAck(orden, ahoraSim);
        }
    }

    private void procesarFinLluvia(ACLMessage msg, Map<String, String> kv) {
        lluviaActiva = false;
        MetricasDesempeno.getInstance().setLluviaActiva(false);
        MetricasDesempeno.getInstance().setTiempoRestanteLluviaSeg(0.0);
        MetricasDesempeno.getInstance().registrarEventoOperativo(
            "LLUVIA",
            "PC recibió notificación de FIN DE LLUVIA. Desactivando régimen de marcha lenta."
        );
        ProtocoloFIPA.enviarConfirmacion(this, msg, "FIN_LLUVIA_REGISTRADO_EN_PC");

        double ahoraSim = MetricasDesempeno.getInstance().getRelojSimulacionSeg();
        for (RegistroTrenPC r : tablaTrenes.values()) {
            Map<String, String> campos = new HashMap<>();
            campos.put("velMaxKmh", String.valueOf(SimConfig.VELOCIDAD_NORMAL_KMH));
            ACLMessage orden = ProtocoloFIPA.crearMensaje(
                ACLMessage.REQUEST,
                r.trenId,
                ProtocoloFIPA.PROTO_INCIDENTES,
                "CONV-LLUVIA-OFF-" + r.trenId,
                ProtocoloFIPA.TIPO_ORDEN_MARCHA_LENTA_OFF,
                campos,
                true
            );
            enviarConSeguimientoAck(orden, ahoraSim);
        }
    }

    private void procesarRegistroIncidentePuntual(ACLMessage msg, Map<String, String> kv) {
        String idInc = kv.getOrDefault("incidenteId", "INC-0");
        int estIdx = ProtocoloFIPA.parseIntSafe(kv.get("estacionIdx"), 0);
        Sentido sentido = Sentido.valueOf(kv.getOrDefault("sentido", Sentido.SUR.name()));
        String tipoInc = kv.getOrDefault("tipoIncidente", TipoIncidente.CAIDA_OBJETO.name());
        String estNombre = Linea4Mapa.getEstacion(estIdx).getNombre();

        String claveAmbito = construirClaveAmbito(estIdx, sentido);
        Set<String> conjunto = incidentesActivosPorAmbito.computeIfAbsent(claveAmbito, k -> new LinkedHashSet<>());
        boolean esNuevoEnPC = conjunto.add(idInc);
        descripcionIncidentePorId.put(idInc, tipoInc + " en " + estNombre + " (" + sentido.name() + ")");

        double ahoraSim = MetricasDesempeno.getInstance().getRelojSimulacionSeg();
        inicioIncidentePorId.putIfAbsent(idInc, ahoraSim);

        ProtocoloFIPA.enviarConfirmacion(this, msg, "INCIDENTE_REGISTRADO_PC");

        if (esNuevoEnPC) {
            MetricasDesempeno.getInstance().registrarEventoOperativo(
                "INCIDENTE",
                String.format("PC activó suspensión en %s [Sentido %s] por %s (ID=%s, incidentes activos en ese ámbito=%d).",
                        estNombre, sentido.name(), tipoInc, idInc, conjunto.size())
            );
        }
        supervisarRestriccionesPorIncidentes();
    }

    private void procesarResolucionIncidentePuntual(ACLMessage msg, Map<String, String> kv) {
        String idInc = kv.getOrDefault("incidenteId", "");
        int estIdx = ProtocoloFIPA.parseIntSafe(kv.get("estacionIdx"), 0);
        Sentido sentido = Sentido.valueOf(kv.getOrDefault("sentido", Sentido.SUR.name()));
        String estNombre = Linea4Mapa.getEstacion(estIdx).getNombre();

        ProtocoloFIPA.enviarConfirmacion(this, msg, "RESOLUCION_CONFIRMADA_PC");

        String claveAmbito = construirClaveAmbito(estIdx, sentido);
        Set<String> conjunto = incidentesActivosPorAmbito.get(claveAmbito);
        boolean eliminado = (conjunto != null && conjunto.remove(idInc));
        descripcionIncidentePorId.remove(idInc);

        Double tInicio = inicioIncidentePorId.remove(idInc);
        double ahoraSim = MetricasDesempeno.getInstance().getRelojSimulacionSeg();
        if (tInicio != null) {
            MetricasDesempeno.getInstance().registrarTiempoRecuperacion(ahoraSim - tInicio);
        }

        if (eliminado) {
            MetricasDesempeno.getInstance().incIncidentesResueltos();
        }

        int restantesEnAmbito = (conjunto == null) ? 0 : conjunto.size();
        if (restantesEnAmbito > 0) {
            MetricasDesempeno.getInstance().registrarEventoOperativo(
                "CONCURRENCIA",
                String.format("Se cerró %s en %s [%s], pero se MANTIENE la suspensión porque quedan %d incidente(s) activo(s) en ese ámbito.",
                        idInc, estNombre, sentido.name(), restantesEnAmbito)
            );
        } else {
            MetricasDesempeno.getInstance().registrarEventoOperativo(
                "RECUPERACIÓN",
                String.format("Incidente %s resuelto en %s [%s]. Sin otros incidentes en el ámbito: PC coordina reanudación del servicio.",
                        idInc, estNombre, sentido.name())
            );
            for (RegistroTrenPC r : tablaTrenes.values()) {
                if (r.detenidoPorIncidenteEnviado && claveAmbito.equals(r.claveAmbitoIncidenteRetenido)) {
                    r.detenidoPorIncidenteEnviado = false;
                    r.claveAmbitoIncidenteRetenido = null;
                    Map<String, String> campos = new HashMap<>();
                    campos.put("estacion", estNombre);
                    campos.put("sentido", sentido.name());
                    ACLMessage orden = ProtocoloFIPA.crearMensaje(
                        ACLMessage.REQUEST,
                        r.trenId,
                        ProtocoloFIPA.PROTO_INCIDENTES,
                        "CONV-INC-REANUDAR-" + r.trenId,
                        ProtocoloFIPA.TIPO_ORDEN_REANUDAR_INCIDENTE,
                        campos,
                        true
                    );
                    enviarConSeguimientoAck(orden, ahoraSim);
                }
            }
        }
    }

    private void supervisarRestriccionesPorIncidentes() {
        double ahoraSim = MetricasDesempeno.getInstance().getRelojSimulacionSeg();

        for (RegistroTrenPC r : tablaTrenes.values()) {
            if (r.estado == EstadoTren.EN_DEPOSITO) continue;

            String ambitoBloqueante = null;
            int estBloqueanteIdx = -1;

            if (tieneIncidenteActivo(r.estacionActualIdx, r.sentido)) {
                double kmEst = Linea4Mapa.getEstacion(r.estacionActualIdx).getKmAcumulado();
                if (Math.abs(r.posicionKm - kmEst) <= 0.35) {
                    ambitoBloqueante = construirClaveAmbito(r.estacionActualIdx, r.sentido);
                    estBloqueanteIdx = r.estacionActualIdx;
                }
            }
            if (ambitoBloqueante == null && tieneIncidenteActivo(r.estacionSiguienteIdx, r.sentido)) {
                double kmEstSig = Linea4Mapa.getEstacion(r.estacionSiguienteIdx).getKmAcumulado();
                double distAEstacion = Math.abs(kmEstSig - r.posicionKm);
                if (distAEstacion <= 0.85) {
                    ambitoBloqueante = construirClaveAmbito(r.estacionSiguienteIdx, r.sentido);
                    estBloqueanteIdx = r.estacionSiguienteIdx;
                }
            }

            if (ambitoBloqueante != null) {
                if (!r.detenidoPorIncidenteEnviado) {
                    r.detenidoPorIncidenteEnviado = true;
                    r.claveAmbitoIncidenteRetenido = ambitoBloqueante;
                    MetricasDesempeno.getInstance().incDetencionesPorIncidente();
                    String nomEst = Linea4Mapa.getEstacion(estBloqueanteIdx).getNombre();
                    Map<String, String> campos = new HashMap<>();
                    campos.put("estacion", nomEst);
                    campos.put("sentido", r.sentido.name());
                    campos.put("detalle", "Suspensión en " + nomEst);

                    ACLMessage orden = ProtocoloFIPA.crearMensaje(
                        ACLMessage.REQUEST,
                        r.trenId,
                        ProtocoloFIPA.PROTO_INCIDENTES,
                        "CONV-INC-STOP-" + r.trenId,
                        ProtocoloFIPA.TIPO_ORDEN_SUSPENSION_INCIDENTE,
                        campos,
                        true
                    );
                    enviarConSeguimientoAck(orden, ahoraSim);
                }
            } else if (r.detenidoPorIncidenteEnviado) {
                Set<String> activos = incidentesActivosPorAmbito.get(r.claveAmbitoIncidenteRetenido);
                if (activos == null || activos.isEmpty()) {
                    r.detenidoPorIncidenteEnviado = false;
                    r.claveAmbitoIncidenteRetenido = null;
                    Map<String, String> campos = new HashMap<>();
                    campos.put("detalle", "Vía despejada");
                    ACLMessage orden = ProtocoloFIPA.crearMensaje(
                        ACLMessage.REQUEST,
                        r.trenId,
                        ProtocoloFIPA.PROTO_INCIDENTES,
                        "CONV-INC-RESUME-" + r.trenId,
                        ProtocoloFIPA.TIPO_ORDEN_REANUDAR_INCIDENTE,
                        campos,
                        true
                    );
                    enviarConSeguimientoAck(orden, ahoraSim);
                }
            }
        }
    }

    private boolean tieneIncidenteActivo(int estacionIdx, Sentido sentido) {
        Set<String> s = incidentesActivosPorAmbito.get(construirClaveAmbito(estacionIdx, sentido));
        return s != null && !s.isEmpty();
    }

    private String construirClaveAmbito(int estacionIdx, Sentido sentido) {
        return "EST_" + estacionIdx + "_" + sentido.name();
    }

    private void enviarConSeguimientoAck(ACLMessage msg, double ahoraSim) {
        if (msg.getReplyWith() != null) {
            ordenesPendientesAck.put(msg.getReplyWith(), new OrdenPendienteAck(msg, ahoraSim));
        }
        ProtocoloFIPA.enviarMensaje(this, msg);
    }

    private void verificarRetransmisionesACL(double ahoraSim) {
        if (ordenesPendientesAck.isEmpty()) return;
        Iterator<Map.Entry<String, OrdenPendienteAck>> it = ordenesPendientesAck.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, OrdenPendienteAck> entry = it.next();
            OrdenPendienteAck pend = entry.getValue();
            if (ahoraSim - pend.tiempoEnvioSim >= SimConfig.TIMEOUT_ACK_SEG) {
                if (pend.reintentos < SimConfig.MAX_REINTENTOS_ACL) {
                    pend.reintentos++;
                    pend.tiempoEnvioSim = ahoraSim;
                    MetricasDesempeno.getInstance().incMensajesRetransmitidos();
                    ProtocoloFIPA.enviarMensaje(this, pend.mensaje);
                } else {
                    it.remove();
                }
            }
        }
    }
}
