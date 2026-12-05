package practica04;

import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.WakerBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.domain.FIPANames;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.proto.ContractNetInitiator;

import java.awt.Point;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * =============================================================================
 * CLASE: AgenteAPP
 * =============================================================================
 * Agente central de coordinación y gestión de pedidos (RF-05 a RF-08, RF-21, RF-22).
 *
 * RESPONSABILIDADES:
 * 1. Generar pedidos periódicos con ID único, destino en celda transitable, tienda
 *    aleatoria (Pizza Hut o Little Caesars) y marca de tiempo (RF-05).
 * 2. Notificar cada pedido al Shop correspondiente mediante FIPA REQUEST (RF-06).
 * 3. Mantener los pedidos listos y sin asignación en una cola FIFO; los pedidos
 *    en preparación no participan en las convocatorias (RF-07).
 * 4. Actuar como Initiator en el protocolo FIPA Contract Net para convocar a los
 *    motociclistas Rappi y adjudicar la entrega al de menor tiempo estimado (RF-08).
 * 5. Si no recibe propuestas válidas (todos ocupados), conservar el pedido en la cola
 *    FIFO y reintentar con backoff sin bloquear la simulación (RF-08).
 * 6. Registrar indicadores globales de rendimiento: generados, entregados, pendientes,
 *    distancia total, tiempo promedio y convocatorias sin adjudicación (RF-21).
 * 7. Al concluir la duración configurada, detener la creación de pedidos y continuar
 *    hasta entregar la totalidad de órdenes pendientes (RF-22).
 * =============================================================================
 */
public class AgenteAPP extends Agent {

    private ConfiguracionSimulacion config = new ConfiguracionSimulacion();
    private Mapa mapa = new Mapa();
    private SimulacionListener listener = null;

    /** Diccionario de todos los pedidos creados en la simulación */
    private final Map<String, Pedido> todosLosPedidos = new ConcurrentHashMap<>();

    /** Cola FIFO estricta para pedidos preparados en espera de convocatoria Contract Net (RF-07) */
    private final Queue<Pedido> colaListosFIFO = new ConcurrentLinkedQueue<>();

    // Contadores e Indicadores (RF-21)
    private int contadorPedidos = 1;
    private int pedidosGenerados = 0;
    private int pedidosEntregados = 0;
    private int distanciaTotalRecorrida = 0;
    private long sumaTiemposEntregaSeg = 0;
    private int convocatoriasSinAdjudicar = 0;

    /** Bandera de control de generación periódica de pedidos */
    private boolean generacionActiva = true;

    /** Bandera de exclusión para no solapar convocatorias Contract Net */
    private boolean negociando = false;

    private final Random rnd = new Random();

    @Override
    protected void setup() {
        // 1. Obtener parámetros de simulación y referencias
        Object[] args = getArguments();
        if (args != null && args.length > 0 && args[0] instanceof ConfiguracionSimulacion) {
            this.config = (ConfiguracionSimulacion) args[0];
        }
        if (args != null && args.length > 1 && args[1] instanceof Mapa) {
            this.mapa = (Mapa) args[1];
        }
        if (args != null && args.length > 2 && args[2] instanceof SimulacionListener) {
            this.listener = (SimulacionListener) args[2];
        }

        log("Agente APP iniciado. Configuración: N=" + config.getNumMotociclistas() + 
            ", Duración: " + config.getDuracionSimulacionSeg() + "s, Intervalo: [" +
            config.getIntervaloMinGeneracionSeg() + "-" + config.getIntervaloMaxGeneracionSeg() + "]s");

        // 2. Transmitir el mapa de obstáculos al Agente Experto en Rutas (RF-01)
        notificarTableroExpertoRutas();

        // 3. RF-22: Temporizador para detener la creación de pedidos tras la duración configurada
        long duracionMs = config.getDuracionSimulacionSeg() * 1000L;
        addBehaviour(new WakerBehaviour(this, duracionMs) {
            @Override
            protected void onWake() {
                generacionActiva = false;
                log("RF-22: Fin del período de generación (" + config.getDuracionSimulacionSeg() + 
                    "s). No se crearán más pedidos. Concluyendo pedidos en proceso...");
                actualizarEstadisticas();
                verificarFinSimulacion();
            }
        });

        // 4. Programar la primera generación de pedido (RF-05)
        programarSiguienteGeneracion(1500);

        // 5. Escuchar confirmaciones de pedidos listos de los Shops (RF-06, RF-07)
        addBehaviour(new ReceptorShopBehaviour());

        // 6. Escuchar confirmaciones de entregas concluidas de los Rappis (RF-13, RF-21)
        addBehaviour(new ReceptorEntregasRappiBehaviour());

        // 7. Despachador de negociaciones FIFO para Contract Net (RF-07, RF-08)
        addBehaviour(new DespachadorNegociacionesBehaviour());
    }

    /**
     * RF-01: Proporciona el tablero de obstáculos al agente experto antes de la simulación.
     */
    private void notificarTableroExpertoRutas() {
        addBehaviour(new WakerBehaviour(this, 1000) {
            @Override
            protected void onWake() {
                DFAgentDescription template = new DFAgentDescription();
                ServiceDescription sd = new ServiceDescription();
                sd.setType("experto-rutas");
                template.addServices(sd);
                try {
                    DFAgentDescription[] results = DFService.search(myAgent, template);
                    if (results.length > 0) {
                        ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
                        req.addReceiver(results[0].getName());
                        req.setContent("CARGAR_OBSTACULOS|" + mapa.generarCadenaObstaculos());
                        send(req);
                        log("Tablero 30x30 enviado al Experto en Rutas.");
                    }
                } catch (FIPAException fe) {
                    fe.printStackTrace();
                }
            }
        });
    }

    /**
     * RF-03, RF-05: Programa la creación del siguiente pedido en un intervalo aleatorio
     * entre intervaloMinGeneracionSeg e intervaloMaxGeneracionSeg.
     */
    private void programarSiguienteGeneracion(long delayMs) {
        if (!generacionActiva) return;

        addBehaviour(new WakerBehaviour(this, delayMs) {
            @Override
            protected void onWake() {
                if (!generacionActiva) return;
                generarPedido();

                int minSec = config.getIntervaloMinGeneracionSeg();
                int maxSec = config.getIntervaloMaxGeneracionSeg();
                int rango = Math.max(1, maxSec - minSec + 1);
                long proxDelayMs = (minSec + rnd.nextInt(rango)) * 1000L;
                programarSiguienteGeneracion(proxDelayMs);
            }
        });
    }

    /**
     * RF-05: Genera un nuevo pedido con identificador único, destino transitable
     * y tienda aleatoria.
     */
    private void generarPedido() {
        String id = String.format("PED-%03d", contadorPedidos++);
        String tienda = rnd.nextBoolean() ? "Pizza Hut" : "Little Caesars";
        Point posTienda = "Pizza Hut".equals(tienda) ? Mapa.POS_PIZZA_HUT : Mapa.POS_LITTLE_CAESARS;
        Point posCliente = mapa.generarDestinoClienteAleatorio(rnd); // Destino transitable (RF-04)

        Pedido p = new Pedido(id, tienda, posTienda.x, posTienda.y, posCliente.x, posCliente.y);
        p.setEstado(Pedido.EstadoPedido.EN_PREPARACION);

        todosLosPedidos.put(id, p);
        pedidosGenerados++;

        log("Nuevo pedido generado: " + id + " para " + tienda + " -> Cliente (" + posCliente.x + "," + posCliente.y + ")");

        if (listener != null) {
            listener.onPedidoNuevo(p);
        }
        actualizarEstadisticas();

        // Enviar pedido al Shop para preparación (RF-06)
        enviarPedidoAShop(p);
    }

    /**
     * RF-06: Notifica al Shop correspondiente para iniciar la simulación de preparación.
     */
    private void enviarPedidoAShop(Pedido p) {
        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription sd = new ServiceDescription();
        sd.setType("tienda-pizza");
        sd.setName(p.getTienda());
        template.addServices(sd);

        try {
            DFAgentDescription[] results = DFService.search(this, template);
            if (results.length > 0) {
                ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
                req.addReceiver(results[0].getName());
                req.setContent("PREPARAR_PEDIDO|" + p.getId() + "|" + p.getClienteX() + "," + p.getClienteY());
                req.setConversationId("PREP-" + p.getId());
                send(req);

                if (listener != null) {
                    listener.onMensajeFIPA(getLocalName(), results[0].getName().getLocalName(),
                            "REQUEST", "Preparacion-Pedido", req.getContent());
                }
            } else {
                log("ADVERTENCIA: No se encontró el agente Shop para " + p.getTienda());
            }
        } catch (FIPAException fe) {
            fe.printStackTrace();
        }
    }

    /**
     * RF-06, RF-07: Recibe confirmación INFORM del Shop cuando la pizza está lista.
     * Inserta la orden en la cola FIFO de pedidos preparados.
     */
    private class ReceptorShopBehaviour extends CyclicBehaviour {
        @Override
        public void action() {
            MessageTemplate mt = MessageTemplate.MatchPerformative(ACLMessage.INFORM);
            ACLMessage msg = myAgent.receive(mt);
            if (msg == null) {
                block();
                return;
            }

            String cont = msg.getContent();
            if (cont != null && cont.startsWith("PEDIDO_LISTO|")) {
                String idPedido = cont.substring("PEDIDO_LISTO|".length()).trim();
                Pedido p = todosLosPedidos.get(idPedido);
                if (p != null) {
                    p.setEstado(Pedido.EstadoPedido.LISTO);
                    p.setTimestampListo(System.currentTimeMillis());
                    colaListosFIFO.offer(p); // RF-07: Inserción en cola FIFO

                    log("Pedido " + idPedido + " preparado por " + p.getTienda() + ". Agregado a cola FIFO para Contract Net.");
                    if (listener != null) {
                        listener.onPedidoActualizado(p);
                    }
                    actualizarEstadisticas();
                }
            }
        }
    }

    /**
     * RF-07, RF-08: Despachador que extrae pedidos listos de la cola FIFO e inicia
     * la convocatoria Contract Net correspondiente.
     */
    private class DespachadorNegociacionesBehaviour extends CyclicBehaviour {
        @Override
        public void action() {
            if (!negociando && !colaListosFIFO.isEmpty()) {
                Pedido siguiente = colaListosFIFO.poll();
                if (siguiente != null) {
                    negociando = true;
                    iniciarContractNet(siguiente);
                }
            } else {
                block(500);
            }
        }
    }

    /**
     * RF-08, Sección 5: Inicia el protocolo FIPA Contract Net para un pedido listo.
     */
    private void iniciarContractNet(Pedido pedido) {
        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription sd = new ServiceDescription();
        sd.setType("motociclista-rappi");
        template.addServices(sd);

        try {
            DFAgentDescription[] rappis = DFService.search(this, template);
            if (rappis.length == 0) {
                log("No hay agentes Rappi disponibles en DF para " + pedido.getId());
                colaListosFIFO.offer(pedido);
                negociando = false;
                convocatoriasSinAdjudicar++;
                actualizarEstadisticas();
                return;
            }

            // Construir mensaje CFP (Call For Proposal)
            ACLMessage cfp = new ACLMessage(ACLMessage.CFP);
            for (DFAgentDescription r : rappis) {
                cfp.addReceiver(r.getName());
            }

            String convId = "CNET-" + pedido.getId() + "-" + System.currentTimeMillis();
            cfp.setConversationId(convId);
            cfp.setProtocol(FIPANames.InteractionProtocol.FIPA_CONTRACT_NET);
            cfp.setReplyByDate(new Date(System.currentTimeMillis() + 4000));
            cfp.setContent(pedido.getId() + "|" + pedido.getTienda() + "|" + 
                            pedido.getTiendaX() + "," + pedido.getTiendaY() + "|" + 
                            pedido.getClienteX() + "," + pedido.getClienteY());

            log("FIPA Contract Net Iniciado: Convocando a " + rappis.length + " Rappis para " + pedido.getId());
            if (listener != null) {
                listener.onMensajeFIPA(getLocalName(), "Todos-Rappi", "CFP", "FIPA-Contract-Net", cfp.getContent());
            }

            // ContractNetInitiator envía automáticamente el CFP a los destinatarios
            addBehaviour(new ContractNetInitiator(this, cfp) {
                @Override
                protected void handleAllResponses(Vector responses, Vector acceptances) {
                    evaluarPropuestasContractNet(pedido, responses, acceptances);
                }
            });

        } catch (FIPAException fe) {
            colaListosFIFO.offer(pedido);
            negociando = false;
        }
    }

    /**
     * Sección 5: Evalúa las propuestas recibidas y adjudica la orden al menor tiempo estimado.
     */
    private void evaluarPropuestasContractNet(Pedido pedido, Vector responses, Vector acceptances) {
        ACLMessage mejorPropuesta = null;
        double mejorTiempo = Double.MAX_VALUE;

        // Iterar las respuestas PROPOSE y REFUSE de los participantes
        for (Object obj : responses) {
            ACLMessage resp = (ACLMessage) obj;
            if (resp.getPerformative() == ACLMessage.PROPOSE) {
                try {
                    double tiempo = Double.parseDouble(resp.getContent());
                    if (tiempo < mejorTiempo) {
                        mejorTiempo = tiempo;
                        mejorPropuesta = resp;
                    }
                } catch (NumberFormatException ignored) {}
            }
        }

        if (mejorPropuesta != null) {
            // Caso 1: Se encontró al ganador con menor tiempo estimado
            ACLMessage accept = mejorPropuesta.createReply();
            accept.setPerformative(ACLMessage.ACCEPT_PROPOSAL);
            accept.setContent("ADJUDICADO|" + pedido.getId());
            acceptances.addElement(accept);

            pedido.setEstado(Pedido.EstadoPedido.ASIGNADO);
            pedido.setTimestampAsignado(System.currentTimeMillis());
            pedido.setRappiAsignado(mejorPropuesta.getSender().getLocalName());
            pedido.setTiempoEstimado(mejorTiempo);

            log("Adjudicado " + pedido.getId() + " a " + pedido.getRappiAsignado() + 
                " (Menor tiempo estimado: " + String.format(Locale.US, "%.2f", mejorTiempo) + "s)");

            if (listener != null) {
                listener.onPedidoActualizado(pedido);
                listener.onMensajeFIPA(getLocalName(), pedido.getRappiAsignado(),
                        "ACCEPT_PROPOSAL", "FIPA-Contract-Net", accept.getContent());
            }

            // Rechazar a los demás participantes mediante REJECT_PROPOSAL
            for (Object obj : responses) {
                ACLMessage resp = (ACLMessage) obj;
                if (resp.getPerformative() == ACLMessage.PROPOSE && resp != mejorPropuesta) {
                    ACLMessage reject = resp.createReply();
                    reject.setPerformative(ACLMessage.REJECT_PROPOSAL);
                    reject.setContent("RECHAZADO|" + pedido.getId());
                    acceptances.addElement(reject);

                    if (listener != null) {
                        listener.onMensajeFIPA(getLocalName(), resp.getSender().getLocalName(),
                                "REJECT_PROPOSAL", "FIPA-Contract-Net", reject.getContent());
                    }
                }
            }

        } else {
            // Caso 2: Todos los motociclistas respondieron REFUSE o caducó la espera (RF-08)
            convocatoriasSinAdjudicar++;
            log("Sin adjudicación para pedido " + pedido.getId() + " (Todos ocupados o sin ruta). Reintentando en 2.5s...");
            addBehaviour(new WakerBehaviour(this, 2500) {
                @Override
                protected void onWake() {
                    colaListosFIFO.offer(pedido); // Reincorporar en cola FIFO
                    negociando = false;
                    actualizarEstadisticas();
                }
            });
            return;
        }

        negociando = false;
        actualizarEstadisticas();
    }

    /**
     * RF-13, RF-21: Recibe confirmación INFORM del motociclista cuando finaliza la entrega
     * y arriba de vuelta al Kiosco central.
     */
    private class ReceptorEntregasRappiBehaviour extends CyclicBehaviour {
        @Override
        public void action() {
            MessageTemplate mt = MessageTemplate.MatchPerformative(ACLMessage.INFORM);
            ACLMessage msg = myAgent.receive(mt);
            if (msg == null) {
                block();
                return;
            }

            String cont = msg.getContent();
            if (cont != null && cont.startsWith("ENTREGADO|")) {
                try {
                    String[] partes = cont.split("\\|");
                    String idPedido = partes[1];
                    int distanciaCiclo = Integer.parseInt(partes[2]);

                    Pedido p = todosLosPedidos.get(idPedido);
                    if (p != null && p.getEstado() != Pedido.EstadoPedido.ENTREGADO) {
                        p.setEstado(Pedido.EstadoPedido.ENTREGADO);
                        p.setTimestampEntregado(System.currentTimeMillis());
                        p.setDistanciaReal(distanciaCiclo);

                        pedidosEntregados++;
                        distanciaTotalRecorrida += distanciaCiclo;
                        sumaTiemposEntregaSeg += p.getTiempoTotalSegundos();

                        log("¡Entrega confirmada! " + idPedido + " completada por " + msg.getSender().getLocalName() + 
                            " en " + p.getTiempoTotalSegundos() + "s (Distancia: " + distanciaCiclo + " celdas)");

                        if (listener != null) {
                            listener.onPedidoActualizado(p);
                        }
                        actualizarEstadisticas();
                        verificarFinSimulacion();
                    }
                } catch (Exception e) {
                    log("Error al procesar INFORM de entrega: " + e.getMessage());
                }
            }
        }
    }

    /**
     * RF-21: Notifica a la interfaz gráfica las métricas globales calculadas.
     */
    private void actualizarEstadisticas() {
        int pendientes = pedidosGenerados - pedidosEntregados;
        double tiempoPromedio = pedidosEntregados > 0 ? (double) sumaTiemposEntregaSeg / pedidosEntregados : 0.0;

        if (listener != null) {
            listener.onEstadisticasActualizadas(
                    pedidosGenerados,
                    pedidosEntregados,
                    pendientes,
                    distanciaTotalRecorrida,
                    tiempoPromedio,
                    convocatoriasSinAdjudicar
            );
        }
    }

    /**
     * RF-22: Verifica si el período de generación finalizó y si todas las órdenes pendientes
     * concluyeron su ciclo de entrega.
     */
    private void verificarFinSimulacion() {
        if (!generacionActiva) {
            int pendientes = pedidosGenerados - pedidosEntregados;
            if (pendientes <= 0 && colaListosFIFO.isEmpty() && !negociando) {
                log("==================================================");
                log("SIMULACIÓN CONCLUIDA CON ÉXITO");
                log("Pedidos Generados: " + pedidosGenerados);
                log("Pedidos Entregados: " + pedidosEntregados);
                log("Distancia Total Recorrida: " + distanciaTotalRecorrida + " celdas");
                log("Tiempo Promedio de Entrega: " + String.format(Locale.US, "%.2f", (pedidosEntregados > 0 ? (double)sumaTiemposEntregaSeg/pedidosEntregados : 0.0)) + " s");
                log("Convocatorias sin Adjudicación: " + convocatoriasSinAdjudicar);
                log("==================================================");
                if (listener != null) {
                    listener.onSimulacionFinalizada();
                }
            }
        }
    }

    private void log(String texto) {
        System.out.println("[APP] " + texto);
        if (listener != null) {
            listener.onLogSistema("[APP] " + texto);
        }
    }

    public List<Pedido> getListaPedidos() {
        return new ArrayList<>(todosLosPedidos.values());
    }

    @Override
    protected void takeDown() {
        log("Finalizando Agente APP.");
    }
}
