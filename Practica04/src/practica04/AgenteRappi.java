package practica04;

import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.core.behaviours.WakerBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.domain.FIPANames;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * =============================================================================
 * CLASE: AgenteRappi
 * =============================================================================
 * Representa a un motociclista repartidor de la plataforma Rappi (RF-09 a RF-13).
 *
 * RESPONSABILIDADES:
 * 1. Iniciar en el Kiosco central (15, 16) y no desplazarse sin tarea asignada (RF-09).
 * 2. Administrar de manera autónoma y exclusiva su estado binario:
 *    DISPONIBLE u OCUPADO (RF-10).
 * 3. Actuar como Participant en el protocolo FIPA Contract Net:
 *    - Ante CFP, si está DISPONIBLE, calcula rutas y propone tiempo estimado (PROPOSE),
 *      reservando su disponibilidad (pasa a OCUPADO). Si ya está OCUPADO, responde REFUSE (RF-11).
 *    - Si su propuesta es rechazada (REJECT_PROPOSAL) o caduca, libera la reserva y
 *      regresa a DISPONIBLE (RF-12).
 *    - Si es aceptada (ACCEPT_PROPOSAL), permanece OCUPADO durante las fases de
 *      recogida, entrega y retorno al Kiosco (RF-12, RF-13).
 * 4. Desplazarse celda a celda en el tablero siguiendo las rutas óptimas del experto (RF-17).
 * 5. Reportar INFORM de entrega completada a APP al concluir en el Kiosco (RF-13).
 * =============================================================================
 */
public class AgenteRappi extends Agent {

    /**
     * Estado interno binario solicitado en el requerimiento RF-10:
     * Administrado exclusivamente por el propio agente.
     */
    public enum EstadoInterno {
        DISPONIBLE, // En el Kiosco sin compromiso pendiente. Puede participar en Contract Net.
        OCUPADO     // Desde que reserva una propuesta hasta que concluye el servicio en el Kiosco.
    }

    /**
     * Fases operativas complementarias para organización de comportamientos
     * y animación gráfica en el tablero (Sección 6 del PDF):
     */
    public enum FaseOperativa {
        EN_KIOSCO,  // En reposo en la base del Kiosco (15, 16).
        OFERTANDO,  // Evaluando rutas ante un CFP y esperando adjudicación.
        RECOGIENDO, // Desplazándose hacia la pizzería a recoger la orden.
        ENTREGANDO, // Transportando el pedido desde la pizzería al domicilio del cliente.
        REGRESANDO  // De regreso desde el cliente hacia la base del Kiosco.
    }

    private EstadoInterno estado = EstadoInterno.DISPONIBLE;
    private FaseOperativa fase = FaseOperativa.EN_KIOSCO;

    /** Coordenadas fijas del Kiosco central (RF-02) */
    private int kioscoX = 15, kioscoY = 16;

    /** Posición actual en el tablero (X, Y) */
    private int posX = 15, posY = 16;

    /** Velocidad individual del motociclista en celdas por tick (Sección 5) */
    private double velocidad = 1.0;

    /** Período base en milisegundos para el desplazamiento de animación */
    private long tickBaseMs = 250;

    // Datos de la orden en proceso o reserva temporal
    private String idPedidoReservado = null;
    private String conversationIdReservado = null;
    private int tiendaX, tiendaY, clienteX, clienteY;
    private List<int[]> rutaKioscoTienda = null;
    private List<int[]> rutaTiendaCliente = null;
    private int costoKioscoTienda = 0;
    private int costoTiendaCliente = 0;
    private WakerBehaviour temporizadorReserva = null;

    // Indicadores acumulados de rendimiento del agente (RF-21)
    private int entregasCompletadas = 0;
    private int distanciaTotalRecorrida = 0;

    /** Identificador del Agente Experto en Rutas en el DF */
    private AID aidExpertoRutas = null;

    /** Listener para emitir actualizaciones a la interfaz gráfica */
    private SimulacionListener listener = null;

    @Override
    protected void setup() {
        // 1. Extracción de argumentos de creación
        Object[] args = getArguments();
        if (args != null && args.length >= 3) {
            this.kioscoX = Integer.parseInt(args[0].toString());
            this.kioscoY = Integer.parseInt(args[1].toString());
            this.velocidad = Double.parseDouble(args[2].toString());
        }
        if (args != null && args.length >= 4 && args[3] instanceof SimulacionListener) {
            this.listener = (SimulacionListener) args[3];
        }

        this.posX = this.kioscoX;
        this.posY = this.kioscoY;

        // 2. Registrar el agente en las Páginas Amarillas de JADE (DF)
        registrarEnDF();

        notificarGUI("Iniciado en Kiosco (" + posX + "," + posY + 
                     ") | Estado: " + estado + " | Velocidad: " + velocidad + " celdas/tick");
        actualizarGUI();

        // 3. Comportamiento para gestionar el protocolo Contract Net (CFP, ACCEPT, REJECT)
        addBehaviour(new GestorContractNetBehaviour());
    }

    /**
     * Comportamiento cíclico que filtra y procesa mensajes pertenecientes
     * al protocolo FIPA Contract Net.
     */
    private class GestorContractNetBehaviour extends CyclicBehaviour {

        private final MessageTemplate mtContractNet = MessageTemplate.and(
                MessageTemplate.MatchProtocol(FIPANames.InteractionProtocol.FIPA_CONTRACT_NET),
                MessageTemplate.or(
                        MessageTemplate.MatchPerformative(ACLMessage.CFP),
                        MessageTemplate.or(
                                MessageTemplate.MatchPerformative(ACLMessage.ACCEPT_PROPOSAL),
                                MessageTemplate.MatchPerformative(ACLMessage.REJECT_PROPOSAL)
                        )
                )
        );

        @Override
        public void action() {
            ACLMessage msg = myAgent.receive(mtContractNet);
            if (msg == null) {
                block();
                return;
            }

            switch (msg.getPerformative()) {
                case ACLMessage.CFP:
                    manejarCFP(msg);
                    break;
                case ACLMessage.REJECT_PROPOSAL:
                    manejarRejectProposal(msg);
                    break;
                case ACLMessage.ACCEPT_PROPOSAL:
                    manejarAcceptProposal(msg);
                    break;
            }
        }
    }

    /**
     * RF-11: Ante un CFP, evalúa la disponibilidad y consulta rutas al Experto.
     */
    private void manejarCFP(ACLMessage cfp) {
        if (listener != null) {
            listener.onMensajeFIPA(cfp.getSender().getLocalName(), getLocalName(),
                    "CFP", "FIPA-Contract-Net", cfp.getContent());
        }

        ACLMessage reply = cfp.createReply();

        // Si el agente ya se encuentra OCUPADO, rechaza la participación (RF-11)
        if (estado == EstadoInterno.OCUPADO) {
            reply.setPerformative(ACLMessage.REFUSE);
            reply.setContent("OCUPADO");
            send(reply);
            if (listener != null) {
                listener.onMensajeFIPA(getLocalName(), cfp.getSender().getLocalName(),
                        "REFUSE", "FIPA-Contract-Net", "OCUPADO");
            }
            return;
        }

        try {
            // Contenido: "<idPedido>|<nombreTienda>|<tiendaX>,<tiendaY>|<clienteX>,<clienteY>"
            String[] partes = cfp.getContent().split("\\|");
            String idPedido = partes[0];
            String[] coordsTienda = partes[2].split(",");
            String[] coordsCliente = partes[3].split(",");

            int tX = Integer.parseInt(coordsTienda[0]);
            int tY = Integer.parseInt(coordsTienda[1]);
            int cX = Integer.parseInt(coordsCliente[0]);
            int cY = Integer.parseInt(coordsCliente[1]);

            // Consultar trayectos al Agente Experto en Rutas (RF-17)
            ResultadoRuta r1 = consultarRutaExperto(posX, posY, tX, tY); // Kiosco -> Tienda
            ResultadoRuta r2 = consultarRutaExperto(tX, tY, cX, cY);     // Tienda -> Cliente

            // Si algún destino es inaccesible, rechazar propuesta
            if (!r1.exito || !r2.exito) {
                reply.setPerformative(ACLMessage.REFUSE);
                reply.setContent("SIN_RUTA_VALIDA");
                send(reply);
                if (listener != null) {
                    listener.onMensajeFIPA(getLocalName(), cfp.getSender().getLocalName(),
                            "REFUSE", "FIPA-Contract-Net", "SIN_RUTA_VALIDA");
                }
                return;
            }

            // Reserva interna de disponibilidad (RF-11)
            this.estado = EstadoInterno.OCUPADO;
            this.fase = FaseOperativa.OFERTANDO;
            this.idPedidoReservado = idPedido;
            this.conversationIdReservado = cfp.getConversationId();
            this.tiendaX = tX;
            this.tiendaY = tY;
            this.clienteX = cX;
            this.clienteY = cY;
            this.rutaKioscoTienda = r1.celdas;
            this.rutaTiendaCliente = r2.celdas;
            this.costoKioscoTienda = r1.costo;
            this.costoTiendaCliente = r2.costo;

            // Fórmula de oferta (Sección 5): t = (distancia1 + distancia2) / velocidad
            double distanciaServicio = costoKioscoTienda + costoTiendaCliente;
            double tiempoEstimado = distanciaServicio / velocidad;

            reply.setPerformative(ACLMessage.PROPOSE);
            reply.setContent(String.format(java.util.Locale.US, "%.2f", tiempoEstimado));
            send(reply);

            if (listener != null) {
                listener.onMensajeFIPA(getLocalName(), cfp.getSender().getLocalName(),
                        "PROPOSE", "FIPA-Contract-Net", "Tiempo est: " + String.format(java.util.Locale.US, "%.2f", tiempoEstimado) + " s (Dist: " + (int)distanciaServicio + ")");
            }

            notificarGUI("PROPOSE enviado para " + idPedido + " (Tiempo est: " + String.format(java.util.Locale.US, "%.2f", tiempoEstimado) + " s)");
            actualizarGUI();

            // Temporizador de seguridad: si no recibe respuesta en 6s, libera la reserva (RF-12)
            iniciarTemporizadorCaducidad(6000);

        } catch (Exception e) {
            liberarReserva();
            reply.setPerformative(ACLMessage.REFUSE);
            reply.setContent("ERROR_PARSE_CFP");
            send(reply);
        }
    }

    /**
     * RF-12: Ante un rechazo, cancela el temporizador y libera la disponibilidad.
     */
    private void manejarRejectProposal(ACLMessage reject) {
        if (listener != null) {
            listener.onMensajeFIPA(reject.getSender().getLocalName(), getLocalName(),
                    "REJECT_PROPOSAL", "FIPA-Contract-Net", reject.getContent());
        }

        if (conversationIdReservado != null && conversationIdReservado.equals(reject.getConversationId())) {
            cancelarTemporizadorCaducidad();
            notificarGUI("Propuesta rechazada para pedido " + idPedidoReservado + ". Liberando reserva.");
            liberarReserva();
            actualizarGUI();
        }
    }

    /**
     * RF-12, RF-13: Ante adjudicación aceptada, consulta la ruta de retorno y comienza la entrega.
     */
    private void manejarAcceptProposal(ACLMessage accept) {
        if (listener != null) {
            listener.onMensajeFIPA(accept.getSender().getLocalName(), getLocalName(),
                    "ACCEPT_PROPOSAL", "FIPA-Contract-Net", accept.getContent());
        }

        if (conversationIdReservado == null || !conversationIdReservado.equals(accept.getConversationId())) {
            ACLMessage failure = accept.createReply();
            failure.setPerformative(ACLMessage.FAILURE);
            failure.setContent("RESERVA_EXPIRADA_O_INVALIDA");
            send(failure);
            return;
        }

        cancelarTemporizadorCaducidad();

        // Consultar ruta de retorno desde el Cliente hacia el Kiosco (RF-17)
        ResultadoRuta r3 = consultarRutaExperto(clienteX, clienteY, kioscoX, kioscoY);
        if (!r3.exito) {
            ACLMessage failure = accept.createReply();
            failure.setPerformative(ACLMessage.FAILURE);
            failure.setContent("FALLO_RUTA_RETORNO_KIOSCO");
            send(failure);
            liberarReserva();
            actualizarGUI();
            return;
        }

        // Intervalo de movimiento calculado inversamente proporcional a la velocidad
        long intervaloMovimientoMs = Math.max(50L, Math.round(tickBaseMs / velocidad));
        addBehaviour(new EjecutarEntregaBehaviour(this, intervaloMovimientoMs, accept, r3.celdas, r3.costo));
    }

    /**
     * Comportamiento Ticker que ejecuta el avance celda a celda en el mapa.
     */
    private class EjecutarEntregaBehaviour extends TickerBehaviour {

        private final ACLMessage msgAcceptOriginal;
        private final List<int[]> rutaClienteKiosco;
        private final int costoClienteKiosco;

        private List<int[]> rutaActiva;
        private int indicePaso = 0;

        public EjecutarEntregaBehaviour(Agent a, long period, ACLMessage accept,
                                        List<int[]> rutaRetorno, int costoRetorno) {
            super(a, period);
            this.msgAcceptOriginal = accept;
            this.rutaClienteKiosco = rutaRetorno;
            this.costoClienteKiosco = costoRetorno;

            // Inicia en fase RECOGIENDO con destino a la pizzería
            fase = FaseOperativa.RECOGIENDO;
            rutaActiva = rutaKioscoTienda;
            indicePaso = 0;
            notificarGUI("Iniciando recogida de " + idPedidoReservado + " hacia pizzería.");
            actualizarGUI();
        }

        @Override
        protected void onTick() {
            // Avance celda a celda dentro de la ruta activa
            if (rutaActiva != null && indicePaso < rutaActiva.size()) {
                int[] celda = rutaActiva.get(indicePaso);
                if (celda[0] != posX || celda[1] != posY) {
                    posX = celda[0];
                    posY = celda[1];
                    distanciaTotalRecorrida++;
                }
                indicePaso++;
                actualizarGUI();
                return;
            }

            // Transición 1: De RECOGIENDO a ENTREGANDO (recogió la pizza en la tienda)
            if (fase == FaseOperativa.RECOGIENDO) {
                fase = FaseOperativa.ENTREGANDO;
                rutaActiva = rutaTiendaCliente;
                indicePaso = 0;
                notificarGUI("Pedido " + idPedidoReservado + " recogido. En camino al cliente (" + clienteX + "," + clienteY + ").");
                actualizarGUI();

            // Transición 2: De ENTREGANDO a REGRESANDO (entregó la pizza al cliente)
            } else if (fase == FaseOperativa.ENTREGANDO) {
                fase = FaseOperativa.REGRESANDO;
                rutaActiva = rutaClienteKiosco;
                indicePaso = 0;
                notificarGUI("Pedido " + idPedidoReservado + " entregado al cliente. Regresando al kiosco.");
                actualizarGUI();

            // Transición 3: De REGRESANDO a DISPONIBLE (arribó de vuelta al Kiosco) (RF-13)
            } else if (fase == FaseOperativa.REGRESANDO) {
                posX = kioscoX;
                posY = kioscoY;
                entregasCompletadas++;

                int distanciaCiclo = costoKioscoTienda + costoTiendaCliente + costoClienteKiosco;
                String pedidoCompletado = idPedidoReservado;

                // Notificar finalización del servicio al agente APP mediante INFORM
                ACLMessage inform = msgAcceptOriginal.createReply();
                inform.setPerformative(ACLMessage.INFORM);
                inform.setContent("ENTREGADO|" + pedidoCompletado + "|" + distanciaCiclo + "|" + entregasCompletadas);
                send(inform);

                if (listener != null) {
                    listener.onMensajeFIPA(getLocalName(), msgAcceptOriginal.getSender().getLocalName(),
                            "INFORM", "FIPA-Contract-Net", "ENTREGADO|" + pedidoCompletado + "|Dist: " + distanciaCiclo);
                }

                liberarReserva(); // Vuelve a estado DISPONIBLE únicamente al estar en el Kiosco
                notificarGUI("De vuelta en el kiosco. Estado actualizado a DISPONIBLE.");
                actualizarGUI();
                stop();
            }
        }
    }

    /**
     * Consulta síncrona de ruta A* al Agente Experto en Rutas vía FIPA-ACL (RF-17).
     */
    private ResultadoRuta consultarRutaExperto(int x1, int y1, int x2, int y2) {
        if (aidExpertoRutas == null) {
            aidExpertoRutas = buscarExpertoEnDF();
            if (aidExpertoRutas == null) {
                System.err.println("[" + getLocalName() + "] No se encontró al Experto en Rutas en el DF.");
                return new ResultadoRuta(false, 0, null);
            }
        }

        String convId = "RUTA-" + getLocalName() + "-" + UUID.randomUUID();
        ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
        req.addReceiver(aidExpertoRutas);
        req.setConversationId(convId);
        req.setContent(x1 + "," + y1 + "," + x2 + "," + y2);
        send(req);

        MessageTemplate mtRespuestaExperto = MessageTemplate.MatchConversationId(convId);
        ACLMessage resp = blockingReceive(mtRespuestaExperto, 3000);

        if (resp != null && resp.getPerformative() == ACLMessage.INFORM) {
            try {
                String[] partes = resp.getContent().split("\\|");
                int costo = Integer.parseInt(partes[0]);
                List<int[]> celdas = new ArrayList<>();
                for (String par : partes[1].split(";")) {
                    String[] xy = par.split(",");
                    celdas.add(new int[]{Integer.parseInt(xy[0]), Integer.parseInt(xy[1])});
                }
                return new ResultadoRuta(true, costo, celdas);
            } catch (Exception e) {
                return new ResultadoRuta(false, 0, null);
            }
        }
        return new ResultadoRuta(false, 0, null);
    }

    private void iniciarTemporizadorCaducidad(long timeoutMs) {
        cancelarTemporizadorCaducidad();
        temporizadorReserva = new WakerBehaviour(this, timeoutMs) {
            @Override
            protected void onWake() {
                if (estado == EstadoInterno.OCUPADO && fase == FaseOperativa.OFERTANDO) {
                    notificarGUI("Caducó espera de adjudicación para " + idPedidoReservado + ". Liberando reserva.");
                    liberarReserva();
                    actualizarGUI();
                }
            }
        };
        addBehaviour(temporizadorReserva);
    }

    private void cancelarTemporizadorCaducidad() {
        if (temporizadorReserva != null) {
            removeBehaviour(temporizadorReserva);
            temporizadorReserva = null;
        }
    }

    private void liberarReserva() {
        this.estado = EstadoInterno.DISPONIBLE;
        this.fase = FaseOperativa.EN_KIOSCO;
        this.idPedidoReservado = null;
        this.conversationIdReservado = null;
        this.rutaKioscoTienda = null;
        this.rutaTiendaCliente = null;
        this.costoKioscoTienda = 0;
        this.costoTiendaCliente = 0;
    }

    private AID buscarExpertoEnDF() {
        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription sd = new ServiceDescription();
        sd.setType("experto-rutas");
        template.addServices(sd);
        try {
            DFAgentDescription[] result = DFService.search(this, template);
            if (result.length > 0) {
                return result[0].getName();
            }
        } catch (FIPAException fe) {
            fe.printStackTrace();
        }
        return null;
    }

    private void registrarEnDF() {
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());
        ServiceDescription sd = new ServiceDescription();
        sd.setType("motociclista-rappi");
        sd.setName(getLocalName());
        dfd.addServices(sd);
        try {
            DFService.register(this, dfd);
        } catch (FIPAException fe) {
            fe.printStackTrace();
        }
    }

    private void notificarGUI(String evento) {
        System.out.println("[" + getLocalName() + " | " + estado + " | " + fase + " | (" + posX + "," + posY + ")] " + evento);
        if (listener != null) {
            listener.onLogSistema("[" + getLocalName() + "] " + evento);
        }
    }

    private void actualizarGUI() {
        if (listener != null) {
            List<int[]> rutaVisible = null;
            if (fase == FaseOperativa.RECOGIENDO) rutaVisible = rutaKioscoTienda;
            else if (fase == FaseOperativa.ENTREGANDO) rutaVisible = rutaTiendaCliente;

            listener.onRappiPosicion(getLocalName(), estado.name(), fase.name(),
                    posX, posY, rutaVisible, entregasCompletadas, distanciaTotalRecorrida, idPedidoReservado);
        }
    }

    public EstadoInterno getEstado() {
        return estado;
    }

    public FaseOperativa getFase() {
        return fase;
    }

    public int getPosX() {
        return posX;
    }

    public int getPosY() {
        return posY;
    }

    public double getVelocidad() {
        return velocidad;
    }

    public int getEntregasCompletadas() {
        return entregasCompletadas;
    }

    public int getDistanciaTotalRecorrida() {
        return distanciaTotalRecorrida;
    }

    private static class ResultadoRuta {
        final boolean exito;
        final int costo;
        final List<int[]> celdas;

        ResultadoRuta(boolean exito, int costo, List<int[]> celdas) {
            this.exito = exito;
            this.costo = costo;
            this.celdas = celdas;
        }
    }

    @Override
    protected void takeDown() {
        try {
            DFService.deregister(this);
        } catch (FIPAException ignored) {}
    }
}
