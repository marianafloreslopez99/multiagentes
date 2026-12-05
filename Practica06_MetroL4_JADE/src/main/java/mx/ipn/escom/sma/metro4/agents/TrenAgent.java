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

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Agente Tren (10 instancias: Tren-01 .. Tren-10).
 * Conserva su identidad, posición (km), sentido (SUR/NORTE) y estado operativo;
 * ejecuta su recorrido entre estaciones, realiza paradas programadas, solicita
 * inversión de sentido en terminales y reporta periódicamente al Puesto de Control.
 */
public class TrenAgent extends Agent {

    private int numeroTren = 1;
    private double posicionKm = 0.0;
    private Sentido sentido = Sentido.SUR;
    private EstadoTren estado = EstadoTren.EN_DEPOSITO;
    private double velocidadActualKmh = 0.0;

    private int estacionActualIdx = 0;
    private int estacionSiguienteIdx = 1;

    // Banderas independientes de restricción (Sección 5.2 y 5.3)
    private boolean bloqueadoPorSeguridad = false;
    private boolean bloqueadoPorIncidente = false;
    private boolean marchaLentaLluvia = false;
    private boolean marchaPreventivaProximidad = false;

    // Temporizadores internos en segundos de simulación
    private double tiempoParadaRestanteSeg = 0.0;
    private double tiempoCambioSentidoRestanteSeg = 0.0;
    private boolean esperandoAutorizacionCambioSentido = false;
    private boolean cambioSentidoAutorizado = false;
    private double timerReintentoSolicitudCambioSeg = 0.0;

    // Métricas y control de secuencia FIPA-ACL
    private int recorridosCompletados = 0;
    private double tiempoRetrasoAcumuladoSeg = 0.0;
    private String motivoRetencion = "En cola de depósito Martín Carrera";
    private String trenPrecedenteId = "Ninguno";
    private double distanciaPrecedenteKm = 99.9;
    private final Map<String, Long> ultimoSeqRecibidoPorTipo = new HashMap<>();

    @Override
    protected void setup() {
        Object[] args = getArguments();
        if (args != null && args.length > 0) {
            this.numeroTren = ProtocoloFIPA.parseIntSafe(String.valueOf(args[0]), 1);
        } else {
            String local = getLocalName();
            int dash = local.lastIndexOf('-');
            if (dash > 0) {
                this.numeroTren = ProtocoloFIPA.parseIntSafe(local.substring(dash + 1), 1);
            }
        }

        registrarEnDF();
        publicarTelemetria();

        // 1. Comportamiento cíclico para recepción de órdenes FIPA-ACL del Puesto de Control
        addBehaviour(new ReceptorOrdenesPCBehaviour(this));

        // 2. Comportamiento temporizado para cinemática, paradas y reporte periódico al PC
        addBehaviour(new CicloOperativoTrenBehaviour(this, SimConfig.getTickPeriodMillis()));
    }

    private void registrarEnDF() {
        try {
            DFAgentDescription dfd = new DFAgentDescription();
            dfd.setName(getAID());
            ServiceDescription sd = new ServiceDescription();
            sd.setType("agente-tren-linea4");
            sd.setName(getLocalName());
            dfd.addServices(sd);
            DFService.register(this, dfd);
        } catch (Exception ignored) {
        }
    }

    private void resetearAlDeposito(boolean lluviaGlobalActiva) {
        this.posicionKm = 0.0;
        this.sentido = Sentido.SUR;
        this.estado = EstadoTren.EN_DEPOSITO;
        this.velocidadActualKmh = 0.0;
        this.estacionActualIdx = 0;
        this.estacionSiguienteIdx = 1;
        this.bloqueadoPorSeguridad = false;
        this.bloqueadoPorIncidente = false;
        this.marchaLentaLluvia = lluviaGlobalActiva;
        this.marchaPreventivaProximidad = false;
        this.tiempoParadaRestanteSeg = 0.0;
        this.tiempoCambioSentidoRestanteSeg = 0.0;
        this.esperandoAutorizacionCambioSentido = false;
        this.cambioSentidoAutorizado = false;
        this.motivoRetencion = "En cola de depósito Martín Carrera";
        this.trenPrecedenteId = "Ninguno";
        this.distanciaPrecedenteKm = 99.9;
        publicarTelemetria();
    }

    private class ReceptorOrdenesPCBehaviour extends CyclicBehaviour {
        public ReceptorOrdenesPCBehaviour(Agent a) {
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
            long seq = ProtocoloFIPA.parseLongSafe(kv.get("seq"), 0L);

            String categoriaSeq = obtenerCategoriaSecuencia(tipo);
            long ultimoSeq = ultimoSeqRecibidoPorTipo.getOrDefault(categoriaSeq, -1L);
            if (seq > 0 && seq < ultimoSeq) {
                MetricasDesempeno.getInstance().incMensajesTardiosDescartados();
                return;
            }
            if (seq > 0) {
                ultimoSeqRecibidoPorTipo.put(categoriaSeq, seq);
            }

            switch (tipo) {
                case ProtocoloFIPA.TIPO_ORDEN_DESPACHO: {
                    boolean lluvia = Boolean.parseBoolean(kv.getOrDefault("lluvia", "false"));
                    posicionKm = 0.0;
                    sentido = Sentido.SUR;
                    estacionActualIdx = 0;
                    estacionSiguienteIdx = 1;
                    bloqueadoPorSeguridad = false;
                    bloqueadoPorIncidente = false;
                    marchaLentaLluvia = lluvia;
                    marchaPreventivaProximidad = false;
                    esperandoAutorizacionCambioSentido = false;
                    cambioSentidoAutorizado = false;
                    tiempoParadaRestanteSeg = 6.0;
                    estado = EstadoTren.DETENIDO_EN_ESTACION;
                    velocidadActualKmh = 0.0;
                    motivoRetencion = "Abordaje inicial en Martín Carrera";
                    ProtocoloFIPA.enviarConfirmacion(myAgent, msg, "DESPACHADO_EN_MARTIN_CARRERA");
                    enviarReportePosicionAlPC();
                    publicarTelemetria();
                    break;
                }

                case ProtocoloFIPA.TIPO_ORDEN_ALTO_SEGURIDAD: {
                    if (estado != EstadoTren.EN_DEPOSITO) {
                        bloqueadoPorSeguridad = true;
                        trenPrecedenteId = kv.getOrDefault("lider", trenPrecedenteId);
                        distanciaPrecedenteKm = ProtocoloFIPA.parseDoubleSafe(kv.get("distKm"), distanciaPrecedenteKm);
                        velocidadActualKmh = 0.0;
                        estado = EstadoTren.DETENIDO_POR_SEGURIDAD;
                        motivoRetencion = String.format(Locale.US, "Alto por separación (%.2f km con %s)",
                                distanciaPrecedenteKm, trenPrecedenteId);
                    }
                    ProtocoloFIPA.enviarConfirmacion(myAgent, msg, "ALTO_SEGURIDAD_APLICADO");
                    publicarTelemetria();
                    break;
                }

                case ProtocoloFIPA.TIPO_ORDEN_REANUDAR_SEGURIDAD: {
                    bloqueadoPorSeguridad = false;
                    marchaPreventivaProximidad = false;
                    distanciaPrecedenteKm = ProtocoloFIPA.parseDoubleSafe(kv.get("distKm"), 99.9);
                    actualizarEstadoSegunCondiciones();
                    ProtocoloFIPA.enviarConfirmacion(myAgent, msg, "REANUDACION_SEGURIDAD_OK");
                    publicarTelemetria();
                    break;
                }

                case ProtocoloFIPA.TIPO_ORDEN_VELOCIDAD_PREVENTIVA: {
                    if (estado != EstadoTren.EN_DEPOSITO) {
                        marchaPreventivaProximidad = true;
                        trenPrecedenteId = kv.getOrDefault("lider", trenPrecedenteId);
                        distanciaPrecedenteKm = ProtocoloFIPA.parseDoubleSafe(kv.get("distKm"), distanciaPrecedenteKm);
                        actualizarEstadoSegunCondiciones();
                    }
                    ProtocoloFIPA.enviarConfirmacion(myAgent, msg, "VELOCIDAD_PREVENTIVA_ACTIVA");
                    publicarTelemetria();
                    break;
                }

                case ProtocoloFIPA.TIPO_ORDEN_VELOCIDAD_NORMAL: {
                    marchaPreventivaProximidad = false;
                    distanciaPrecedenteKm = ProtocoloFIPA.parseDoubleSafe(kv.get("distKm"), 99.9);
                    actualizarEstadoSegunCondiciones();
                    ProtocoloFIPA.enviarConfirmacion(myAgent, msg, "VELOCIDAD_NORMAL_RESTAURADA");
                    publicarTelemetria();
                    break;
                }

                case ProtocoloFIPA.TIPO_ORDEN_MARCHA_LENTA_ON: {
                    marchaLentaLluvia = true;
                    actualizarEstadoSegunCondiciones();
                    ProtocoloFIPA.enviarConfirmacion(myAgent, msg, "MARCHA_LENTA_LLUVIA_ON");
                    publicarTelemetria();
                    break;
                }

                case ProtocoloFIPA.TIPO_ORDEN_MARCHA_LENTA_OFF: {
                    marchaLentaLluvia = false;
                    actualizarEstadoSegunCondiciones();
                    ProtocoloFIPA.enviarConfirmacion(myAgent, msg, "MARCHA_LENTA_LLUVIA_OFF");
                    publicarTelemetria();
                    break;
                }

                case ProtocoloFIPA.TIPO_ORDEN_SUSPENSION_INCIDENTE: {
                    if (estado != EstadoTren.EN_DEPOSITO) {
                        bloqueadoPorIncidente = true;
                        String estNom = kv.getOrDefault("estacion", "Estación");
                        String det = kv.getOrDefault("detalle", "Incidente en vía");
                        velocidadActualKmh = 0.0;
                        estado = EstadoTren.DETENIDO_POR_INCIDENTE;
                        motivoRetencion = "Suspendido por incidente en " + estNom + " (" + det + ")";
                    }
                    ProtocoloFIPA.enviarConfirmacion(myAgent, msg, "SUSPENSION_INCIDENTE_APLICADA");
                    publicarTelemetria();
                    break;
                }

                case ProtocoloFIPA.TIPO_ORDEN_REANUDAR_INCIDENTE: {
                    bloqueadoPorIncidente = false;
                    actualizarEstadoSegunCondiciones();
                    ProtocoloFIPA.enviarConfirmacion(myAgent, msg, "REANUDACION_INCIDENTE_OK");
                    publicarTelemetria();
                    break;
                }

                case ProtocoloFIPA.TIPO_RESPUESTA_CAMBIO_SENTIDO: {
                    if (msg.getPerformative() == ACLMessage.AGREE) {
                        cambioSentidoAutorizado = true;
                        esperandoAutorizacionCambioSentido = false;
                        tiempoCambioSentidoRestanteSeg = SimConfig.TIEMPO_CAMBIO_SENTIDO_SEG;
                        estado = EstadoTren.CAMBIANDO_SENTIDO;
                        velocidadActualKmh = 0.0;
                        motivoRetencion = "Ejecutando cambio de vía y sentido en terminal";
                        ProtocoloFIPA.enviarConfirmacion(myAgent, msg, "INICIANDO_MANIOBRA_CAMBIO_SENTIDO");
                    } else {
                        cambioSentidoAutorizado = false;
                        esperandoAutorizacionCambioSentido = true;
                        timerReintentoSolicitudCambioSeg = 4.0;
                        motivoRetencion = "Esperando liberación de vía de retorno en terminal";
                    }
                    publicarTelemetria();
                    break;
                }

                default:
                    break;
            }
        }

        private String obtenerCategoriaSecuencia(String tipo) {
            if (tipo.contains("SEGURIDAD") || tipo.contains("VELOCIDAD")) return "CAT_SEGURIDAD";
            if (tipo.contains("LLUVIA") || tipo.contains("MARCHA_LENTA")) return "CAT_LLUVIA";
            if (tipo.contains("INCIDENTE")) return "CAT_INCIDENTE";
            return tipo;
        }
    }

    private class CicloOperativoTrenBehaviour extends TickerBehaviour {
        public CicloOperativoTrenBehaviour(Agent a, long period) {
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

            if (estado == EstadoTren.EN_DEPOSITO) {
                publicarTelemetria();
                return;
            }

            double dt = SimConfig.PASO_SIMULACION_SEG;

            if (bloqueadoPorIncidente) {
                estado = EstadoTren.DETENIDO_POR_INCIDENTE;
                velocidadActualKmh = 0.0;
                tiempoRetrasoAcumuladoSeg += dt;
                enviarReportePosicionAlPC();
                publicarTelemetria();
                return;
            }

            if (bloqueadoPorSeguridad) {
                estado = EstadoTren.DETENIDO_POR_SEGURIDAD;
                velocidadActualKmh = 0.0;
                tiempoRetrasoAcumuladoSeg += dt;
                enviarReportePosicionAlPC();
                publicarTelemetria();
                return;
            }

            if (estado == EstadoTren.CAMBIANDO_SENTIDO || esperandoAutorizacionCambioSentido) {
                velocidadActualKmh = 0.0;
                if (!cambioSentidoAutorizado) {
                    timerReintentoSolicitudCambioSeg -= dt;
                    if (timerReintentoSolicitudCambioSeg <= 0.0) {
                        solicitarCambioSentidoAlPC();
                        timerReintentoSolicitudCambioSeg = 4.0;
                    }
                } else {
                    tiempoCambioSentidoRestanteSeg -= dt;
                    if (tiempoCambioSentidoRestanteSeg <= 0.0) {
                        completarManiobraCambioSentido();
                    }
                }
                enviarReportePosicionAlPC();
                publicarTelemetria();
                return;
            }

            if (estado == EstadoTren.DETENIDO_EN_ESTACION) {
                velocidadActualKmh = 0.0;
                tiempoParadaRestanteSeg -= dt;
                if (tiempoParadaRestanteSeg <= 0.0) {
                    tiempoParadaRestanteSeg = 0.0;
                    if (sentido == Sentido.SUR && estacionActualIdx == SimConfig.NUM_ESTACIONES - 1) {
                        iniciarSolicitudCambioSentido();
                    } else if (sentido == Sentido.NORTE && estacionActualIdx == 0) {
                        recorridosCompletados++;
                        if (SimConfig.isReintegrarAlDepositoEnMartinCarrera()) {
                            notificarReingresoDepositoAlPC();
                            resetearAlDeposito(marchaLentaLluvia);
                            return;
                        } else {
                            iniciarSolicitudCambioSentido();
                        }
                    } else {
                        actualizarEstadoSegunCondiciones();
                    }
                }
                enviarReportePosicionAlPC();
                publicarTelemetria();
                return;
            }

            actualizarEstadoSegunCondiciones();
            if (marchaLentaLluvia || marchaPreventivaProximidad) {
                tiempoRetrasoAcumuladoSeg += (0.5 * dt);
            }

            double avanceKm = SimConfig.kmhToKmPerSec(velocidadActualKmh) * dt * sentido.getSignoAvance();
            double nuevaPosKm = posicionKm + avanceKm;

            EstacionInfo estDestino = Linea4Mapa.getEstacion(estacionSiguienteIdx);
            double kmDestino = estDestino.getKmAcumulado();

            boolean llegoAEstacion = (sentido == Sentido.SUR && nuevaPosKm >= kmDestino)
                    || (sentido == Sentido.NORTE && nuevaPosKm <= kmDestino);

            if (llegoAEstacion) {
                posicionKm = kmDestino;
                estacionActualIdx = estacionSiguienteIdx;
                if (sentido == Sentido.SUR) {
                    estacionSiguienteIdx = Math.min(SimConfig.NUM_ESTACIONES - 1, estacionActualIdx + 1);
                } else {
                    estacionSiguienteIdx = Math.max(0, estacionActualIdx - 1);
                }
                estado = EstadoTren.DETENIDO_EN_ESTACION;
                velocidadActualKmh = 0.0;
                tiempoParadaRestanteSeg = SimConfig.TIEMPO_PARADA_ESTACION_SEG;
                motivoRetencion = "Parada comercial en " + estDestino.getNombre();
            } else {
                posicionKm = Math.max(0.0, Math.min(SimConfig.LONGITUD_TOTAL_KM, nuevaPosKm));
            }

            enviarReportePosicionAlPC();
            publicarTelemetria();
        }
    }

    private void iniciarSolicitudCambioSentido() {
        estado = EstadoTren.CAMBIANDO_SENTIDO;
        velocidadActualKmh = 0.0;
        esperandoAutorizacionCambioSentido = true;
        cambioSentidoAutorizado = false;
        timerReintentoSolicitudCambioSeg = 0.0;
        motivoRetencion = "Solicitando cambio de vía/sentido en " + Linea4Mapa.getEstacion(estacionActualIdx).getNombre();
        solicitarCambioSentidoAlPC();
    }

    private void solicitarCambioSentidoAlPC() {
        Sentido nuevoSentido = sentido.invertir();
        Map<String, String> campos = new HashMap<>();
        campos.put("tren", getLocalName());
        campos.put("estacionIdx", String.valueOf(estacionActualIdx));
        campos.put("sentidoActual", sentido.name());
        campos.put("nuevoSentido", nuevoSentido.name());
        campos.put("km", String.format(Locale.US, "%.3f", posicionKm));

        ACLMessage req = ProtocoloFIPA.crearMensaje(
            ACLMessage.REQUEST,
            SimConfig.AID_PUESTO_CONTROL,
            ProtocoloFIPA.PROTO_CAMBIO_VIA,
            "CONV-CAMBIO-" + getLocalName(),
            ProtocoloFIPA.TIPO_SOLICITUD_CAMBIO_SENTIDO,
            campos,
            false
        );
        ProtocoloFIPA.enviarMensaje(this, req);
    }

    private void completarManiobraCambioSentido() {
        sentido = sentido.invertir();
        esperandoAutorizacionCambioSentido = false;
        cambioSentidoAutorizado = false;
        tiempoCambioSentidoRestanteSeg = 0.0;

        if (sentido == Sentido.NORTE) {
            posicionKm = SimConfig.LONGITUD_TOTAL_KM;
            estacionActualIdx = SimConfig.NUM_ESTACIONES - 1;
            estacionSiguienteIdx = SimConfig.NUM_ESTACIONES - 2;
        } else {
            posicionKm = 0.0;
            estacionActualIdx = 0;
            estacionSiguienteIdx = 1;
        }

        MetricasDesempeno.getInstance().incInversionesSentidoCompletadas();
        tiempoParadaRestanteSeg = 8.0;
        estado = EstadoTren.DETENIDO_EN_ESTACION;
        velocidadActualKmh = 0.0;
        motivoRetencion = "Listo en vía " + sentido.name() + " (" + Linea4Mapa.getEstacion(estacionActualIdx).getNombre() + ")";
    }

    private void notificarReingresoDepositoAlPC() {
        Map<String, String> campos = new HashMap<>();
        campos.put("tren", getLocalName());
        campos.put("recorridos", String.valueOf(recorridosCompletados));
        ACLMessage msg = ProtocoloFIPA.crearMensaje(
            ACLMessage.INFORM,
            SimConfig.AID_PUESTO_CONTROL,
            ProtocoloFIPA.PROTO_DESPACHO,
            "CONV-REINGRESO-" + getLocalName(),
            ProtocoloFIPA.TIPO_NOTIF_REINGRESO_DEPOSITO,
            campos,
            false
        );
        ProtocoloFIPA.enviarMensaje(this, msg);
    }

    private void actualizarEstadoSegunCondiciones() {
        if (estado == EstadoTren.EN_DEPOSITO) {
            velocidadActualKmh = 0.0;
            return;
        }
        if (bloqueadoPorIncidente) {
            estado = EstadoTren.DETENIDO_POR_INCIDENTE;
            velocidadActualKmh = 0.0;
            return;
        }
        if (bloqueadoPorSeguridad) {
            estado = EstadoTren.DETENIDO_POR_SEGURIDAD;
            velocidadActualKmh = 0.0;
            return;
        }
        if (esperandoAutorizacionCambioSentido || cambioSentidoAutorizado) {
            estado = EstadoTren.CAMBIANDO_SENTIDO;
            velocidadActualKmh = 0.0;
            return;
        }
        if (tiempoParadaRestanteSeg > 0.0) {
            estado = EstadoTren.DETENIDO_EN_ESTACION;
            velocidadActualKmh = 0.0;
            return;
        }
        if (marchaLentaLluvia) {
            estado = EstadoTren.EN_MARCHA_LENTA_LLUVIA;
            velocidadActualKmh = SimConfig.VELOCIDAD_MARCHA_LENTA_KMH;
            motivoRetencion = "Régimen de marcha lenta por lluvia (18 km/h)";
        } else if (marchaPreventivaProximidad) {
            estado = EstadoTren.EN_MARCHA_PREVENTIVA;
            velocidadActualKmh = SimConfig.VELOCIDAD_PREVENTIVA_KMH;
            motivoRetencion = String.format(Locale.US, "Marcha preventiva con %s (%.2f km)",
                    trenPrecedenteId, distanciaPrecedenteKm);
        } else {
            estado = EstadoTren.EN_CIRCULACION_NORMAL;
            velocidadActualKmh = SimConfig.VELOCIDAD_NORMAL_KMH;
            motivoRetencion = "Vía libre -> " + Linea4Mapa.getEstacion(estacionSiguienteIdx).getNombre();
        }
    }

    private void enviarReportePosicionAlPC() {
        Map<String, String> campos = new HashMap<>();
        campos.put("tren", getLocalName());
        campos.put("num", String.valueOf(numeroTren));
        campos.put("km", String.format(Locale.US, "%.4f", posicionKm));
        campos.put("sentido", sentido.name());
        campos.put("estado", estado.name());
        campos.put("vel", String.format(Locale.US, "%.1f", velocidadActualKmh));
        campos.put("estActual", String.valueOf(estacionActualIdx));
        campos.put("estSig", String.valueOf(estacionSiguienteIdx));

        ACLMessage inform = ProtocoloFIPA.crearMensaje(
            ACLMessage.INFORM,
            SimConfig.AID_PUESTO_CONTROL,
            ProtocoloFIPA.PROTO_TELEMETRIA,
            "CONV-TELEM-" + getLocalName(),
            ProtocoloFIPA.TIPO_REPORTE_POSICION,
            campos,
            false
        );
        ProtocoloFIPA.enviarMensaje(this, inform);
    }

    private void publicarTelemetria() {
        TelemetriaTren t = new TelemetriaTren(getLocalName(), numeroTren);
        t.setUltimoReporteSimTime(MetricasDesempeno.getInstance().getRelojSimulacionSeg());
        t.setPosicionKm(posicionKm);
        t.setSentido(sentido);
        t.setEstado(estado);
        t.setVelocidadActualKmh(velocidadActualKmh);
        t.setEstacionActualIdx(estacionActualIdx);
        t.setEstacionSiguienteIdx(estacionSiguienteIdx);
        t.setTrenPrecedenteId(trenPrecedenteId);
        t.setDistanciaPrecedenteKm(distanciaPrecedenteKm);
        t.setBloqueadoPorSeguridad(bloqueadoPorSeguridad);
        t.setBloqueadoPorIncidente(bloqueadoPorIncidente);
        t.setMarchaLentaLluvia(marchaLentaLluvia);
        t.setMarchaPreventivaProximidad(marchaPreventivaProximidad);
        t.setTiempoParadaRestanteSeg(
            estado == EstadoTren.CAMBIANDO_SENTIDO ? tiempoCambioSentidoRestanteSeg : tiempoParadaRestanteSeg
        );
        t.setRecorridosCompletados(recorridosCompletados);
        t.setTiempoRetrasoAcumuladoSeg(tiempoRetrasoAcumuladoSeg);
        t.setMotivoRetencion(motivoRetencion);
        MetricasDesempeno.getInstance().actualizarTelemetriaTren(t);
    }
}
