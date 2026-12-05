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
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Agente Ghost (1 instancia).
 * Genera eventos exógenos de manera probabilística (con semilla reproducible) o bajo demanda
 * experimental desde la interfaz gráfica, sin controlar directamente el movimiento de los trenes:
 * 1. Lluvia (inicio y fin probabilístico -> notifica al PC).
 * 2. Caída de persona a las vías (localizada por estación y sentido -> notifica a Estación y PC).
 * 3. Caída de objeto a las vías (localizada por estación y sentido -> notifica a Estación y PC).
 */
public class GhostAgent extends Agent {

    private Random random;
    private long ultimaSemillaUsada;
    private boolean lluviaActiva = false;
    private double tiempoRestanteLluviaSeg = 0.0;
    private double acumuladorCicloEstocasticoSeg = 0.0;
    private final AtomicInteger contadorIncidentes = new AtomicInteger(1);

    @Override
    protected void setup() {
        this.ultimaSemillaUsada = SimConfig.getSemillaGhost();
        this.random = new Random(this.ultimaSemillaUsada);

        registrarEnDF();

        addBehaviour(new ReceptorConfirmacionesGhostBehaviour(this));
        addBehaviour(new GeneradorPerturbacionesBehaviour(this, SimConfig.getTickPeriodMillis()));
    }

    private void registrarEnDF() {
        try {
            DFAgentDescription dfd = new DFAgentDescription();
            dfd.setName(getAID());
            ServiceDescription sd = new ServiceDescription();
            sd.setType("agente-ghost-linea4");
            sd.setName(getLocalName());
            dfd.addServices(sd);
            DFService.register(this, dfd);
        } catch (Exception ignored) {
        }
    }

    private class ReceptorConfirmacionesGhostBehaviour extends CyclicBehaviour {
        public ReceptorConfirmacionesGhostBehaviour(Agent a) {
            super(a);
        }

        @Override
        public void action() {
            ACLMessage msg = myAgent.receive();
            if (msg == null) {
                block();
                return;
            }
            if (msg.getPerformative() == ACLMessage.CONFIRM) {
                MetricasDesempeno.getInstance().incConfirmacionesRecibidas();
            }
        }
    }

    private class GeneradorPerturbacionesBehaviour extends TickerBehaviour {
        public GeneradorPerturbacionesBehaviour(Agent a, long period) {
            super(a, period);
        }

        @Override
        protected void onTick() {
            long desiredPeriod = SimConfig.getTickPeriodMillis();
            if (Math.abs(getPeriod() - desiredPeriod) > 5L) {
                reset(desiredPeriod);
            }

            if (SimConfig.getSemillaGhost() != ultimaSemillaUsada) {
                ultimaSemillaUsada = SimConfig.getSemillaGhost();
                random = new Random(ultimaSemillaUsada);
            }

            procesarComandosPruebaManuales();

            if (SimConfig.isSimulacionPausada()) {
                return;
            }

            double dt = SimConfig.PASO_SIMULACION_SEG;

            if (lluviaActiva) {
                tiempoRestanteLluviaSeg -= dt;
                MetricasDesempeno.getInstance().setTiempoRestanteLluviaSeg(tiempoRestanteLluviaSeg);
                if (tiempoRestanteLluviaSeg <= 0.0) {
                    finalizarLluvia();
                }
            }

            if (!SimConfig.isGhostActivo()) {
                return;
            }

            double reloj = MetricasDesempeno.getInstance().getRelojSimulacionSeg();
            if (reloj < 25.0) {
                return;
            }

            acumuladorCicloEstocasticoSeg += dt;
            if (acumuladorCicloEstocasticoSeg < 12.0) {
                return;
            }
            acumuladorCicloEstocasticoSeg = 0.0;

            if (!lluviaActiva && random.nextDouble() < SimConfig.getProbInicioLluviaPorCiclo()) {
                double duracion = SimConfig.DURACION_MIN_LLUVIA_SEG
                        + random.nextDouble() * (SimConfig.DURACION_MAX_LLUVIA_SEG - SimConfig.DURACION_MIN_LLUVIA_SEG);
                iniciarLluvia(duracion);
            }

            if (contarIncidentesPuntualesActivos() < SimConfig.MAX_INCIDENTES_ESTACION_SIMULTANEOS
                    && random.nextDouble() < SimConfig.getProbCaidaObjetoPorCiclo()) {
                int estIdx = elegirEstacionElegible();
                Sentido sentido = random.nextBoolean() ? Sentido.SUR : Sentido.NORTE;
                double dur = SimConfig.DURACION_MIN_OBJETO_SEG
                        + random.nextDouble() * (SimConfig.DURACION_MAX_OBJETO_SEG - SimConfig.DURACION_MIN_OBJETO_SEG);
                generarIncidentePuntual(TipoIncidente.CAIDA_OBJETO, estIdx, sentido, dur);
            }

            if (contarIncidentesPuntualesActivos() < SimConfig.MAX_INCIDENTES_ESTACION_SIMULTANEOS
                    && random.nextDouble() < SimConfig.getProbCaidaPersonaPorCiclo()) {
                int estIdx = elegirEstacionElegible();
                Sentido sentido = random.nextBoolean() ? Sentido.SUR : Sentido.NORTE;
                double dur = SimConfig.DURACION_MIN_PERSONA_SEG
                        + random.nextDouble() * (SimConfig.DURACION_MAX_PERSONA_SEG - SimConfig.DURACION_MIN_PERSONA_SEG);
                generarIncidentePuntual(TipoIncidente.CAIDA_PERSONA, estIdx, sentido, dur);
            }
        }
    }

    private void procesarComandosPruebaManuales() {
        String cmd;
        while ((cmd = MetricasDesempeno.getInstance().pollComandoPrueba()) != null) {
            String[] partes = cmd.split(":");
            String accion = partes[0];
            switch (accion) {
                case "LLUVIA_ON":
                    iniciarLluvia(85.0);
                    break;
                case "LLUVIA_OFF":
                    if (lluviaActiva) {
                        finalizarLluvia();
                    }
                    break;
                case "INCIDENTE": {
                    TipoIncidente tipo = TipoIncidente.valueOf(partes[1]);
                    int estIdx = Integer.parseInt(partes[2]);
                    Sentido sentido = Sentido.valueOf(partes[3]);
                    double dur = Double.parseDouble(partes[4]);
                    generarIncidentePuntual(tipo, estIdx, sentido, dur);
                    break;
                }
                case "SIMULTANEOS_PRUEBA": {
                    int estIdx = partes.length > 1 ? Integer.parseInt(partes[1]) : 4;
                    Sentido s = partes.length > 2 ? Sentido.valueOf(partes[2]) : Sentido.SUR;
                    generarIncidentePuntual(TipoIncidente.CAIDA_OBJETO, estIdx, s, 35.0);
                    generarIncidentePuntual(TipoIncidente.CAIDA_PERSONA, estIdx, s, 75.0);
                    if (!lluviaActiva) {
                        iniciarLluvia(60.0);
                    }
                    break;
                }
                default:
                    break;
            }
        }
    }

    private int elegirEstacionElegible() {
        if (random.nextDouble() < 0.85) {
            return 1 + random.nextInt(SimConfig.NUM_ESTACIONES - 2);
        }
        return random.nextInt(SimConfig.NUM_ESTACIONES);
    }

    private int contarIncidentesPuntualesActivos() {
        int total = 0;
        for (EstadoEstacionSnapshot snap : MetricasDesempeno.getInstance().getListaEstadosEstaciones()) {
            total += snap.getIncidentesSur().size() + snap.getIncidentesNorte().size();
        }
        return total;
    }

    private void iniciarLluvia(double duracionSeg) {
        lluviaActiva = true;
        tiempoRestanteLluviaSeg = duracionSeg;
        MetricasDesempeno.getInstance().incEventosLluviaGenerados();
        MetricasDesempeno.getInstance().setLluviaActiva(true);
        MetricasDesempeno.getInstance().setTiempoRestanteLluviaSeg(duracionSeg);

        Map<String, String> campos = new HashMap<>();
        campos.put("duracion", String.format(Locale.US, "%.1f", duracionSeg));
        ACLMessage msg = ProtocoloFIPA.crearMensaje(
            ACLMessage.INFORM,
            SimConfig.AID_PUESTO_CONTROL,
            ProtocoloFIPA.PROTO_INCIDENTES,
            "CONV-GHOST-LLUVIA-" + contadorIncidentes.getAndIncrement(),
            ProtocoloFIPA.TIPO_INICIO_LLUVIA,
            campos,
            true
        );
        ProtocoloFIPA.enviarMensaje(this, msg);
    }

    private void finalizarLluvia() {
        lluviaActiva = false;
        tiempoRestanteLluviaSeg = 0.0;
        MetricasDesempeno.getInstance().setLluviaActiva(false);
        MetricasDesempeno.getInstance().setTiempoRestanteLluviaSeg(0.0);

        Map<String, String> campos = new HashMap<>();
        campos.put("estado", "DESPEJADO");
        ACLMessage msg = ProtocoloFIPA.crearMensaje(
            ACLMessage.INFORM,
            SimConfig.AID_PUESTO_CONTROL,
            ProtocoloFIPA.PROTO_INCIDENTES,
            "CONV-GHOST-FIN-LLUVIA-" + contadorIncidentes.getAndIncrement(),
            ProtocoloFIPA.TIPO_FIN_LLUVIA,
            campos,
            true
        );
        ProtocoloFIPA.enviarMensaje(this, msg);
    }

    private void generarIncidentePuntual(TipoIncidente tipo, int estacionIdx, Sentido sentido, double duracionSeg) {
        String idInc = String.format("INC-%03d", contadorIncidentes.getAndIncrement());
        EstacionInfo infoEst = Linea4Mapa.getEstacion(estacionIdx);

        if (tipo == TipoIncidente.CAIDA_PERSONA) {
            MetricasDesempeno.getInstance().incIncidentesCaidaPersona();
        } else if (tipo == TipoIncidente.CAIDA_OBJETO) {
            MetricasDesempeno.getInstance().incIncidentesCaidaObjeto();
        }

        MetricasDesempeno.getInstance().registrarEventoOperativo(
            "GHOST",
            String.format(Locale.US, "Ghost generó %s (%s) en %s [Sentido %s], duración estimada %.0fs.",
                    tipo.getDescripcion(), idInc, infoEst.getNombre(), sentido.name(), duracionSeg)
        );

        Map<String, String> campos = new HashMap<>();
        campos.put("incidenteId", idInc);
        campos.put("tipoIncidente", tipo.name());
        campos.put("estacionIdx", String.valueOf(estacionIdx));
        campos.put("estacionNombre", infoEst.getNombre());
        campos.put("sentido", sentido.name());
        campos.put("duracion", String.format(Locale.US, "%.1f", duracionSeg));

        ACLMessage msgEstacion = ProtocoloFIPA.crearMensaje(
            ACLMessage.INFORM,
            infoEst.getAgentLocalName(),
            ProtocoloFIPA.PROTO_INCIDENTES,
            "CONV-GHOST-" + idInc + "-EST",
            ProtocoloFIPA.TIPO_EVENTO_INCIDENTE_PUNTUAL,
            campos,
            true
        );
        ProtocoloFIPA.enviarMensaje(this, msgEstacion);

        ACLMessage msgPC = ProtocoloFIPA.crearMensaje(
            ACLMessage.INFORM,
            SimConfig.AID_PUESTO_CONTROL,
            ProtocoloFIPA.PROTO_INCIDENTES,
            "CONV-GHOST-" + idInc + "-PC",
            ProtocoloFIPA.TIPO_EVENTO_INCIDENTE_PUNTUAL,
            campos,
            true
        );
        ProtocoloFIPA.enviarMensaje(this, msgPC);
    }
}
