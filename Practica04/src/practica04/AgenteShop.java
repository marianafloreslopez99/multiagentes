package practica04;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.WakerBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;

/**
 * =============================================================================
 * CLASE: AgenteShop
 * =============================================================================
 * Representa los establecimientos de pizza de la ciudad (RF-02):
 * - Instancia 1: "Pizza Hut" ubicada en (4, 6).
 * - Instancia 2: "Little Caesars" ubicada en (27, 18).
 *
 * RESPONSABILIDADES (RF-06):
 * 1. Recibir solicitudes de preparación de pedidos del agente APP (REQUEST).
 * 2. Simular el tiempo de cocción/preparación configurable mediante un WakerBehaviour.
 * 3. Enviar una confirmación FIPA-ACL (INFORM "PEDIDO_LISTO|<idPedido>") cuando
 *    la pizza esté terminada para que APP pueda convocar a los motociclistas.
 * =============================================================================
 */
public class AgenteShop extends Agent {

    /** Nombre comercial del establecimiento ("Pizza Hut" o "Little Caesars") */
    private String nombreTienda = "Pizza Hut";

    /** Coordenada X fija del establecimiento en el tablero (RF-02) */
    private int posX = 4;

    /** Coordenada Y fija del establecimiento en el tablero (RF-02) */
    private int posY = 6;

    /** Tiempo de preparación simulado en milisegundos (RF-03) */
    private long tiempoPreparacionMs = 3000;

    /** Referencia al listener para notificaciones a la interfaz gráfica */
    private SimulacionListener listener = null;

    @Override
    protected void setup() {
        // 1. Extracción de argumentos de inicialización
        Object[] args = getArguments();
        if (args != null && args.length >= 3) {
            this.nombreTienda = args[0].toString();
            this.posX = Integer.parseInt(args[1].toString());
            this.posY = Integer.parseInt(args[2].toString());
        }
        if (args != null && args.length >= 4 && args[3] instanceof Number) {
            this.tiempoPreparacionMs = ((Number) args[3]).longValue() * 1000L;
        }
        if (args != null && args.length >= 5 && args[4] instanceof SimulacionListener) {
            this.listener = (SimulacionListener) args[4];
        }

        // 2. Registro en el DF bajo el tipo "tienda-pizza"
        registrarEnDF();

        log("Iniciado en (" + posX + "," + posY + ") | Tiempo preparación: " + (tiempoPreparacionMs / 1000.0) + "s");

        // 3. Comportamiento cíclico para escuchar órdenes de preparación de APP
        addBehaviour(new CyclicBehaviour(this) {
            @Override
            public void action() {
                ACLMessage msg = receive();
                if (msg == null) {
                    block();
                    return;
                }

                if (msg.getPerformative() == ACLMessage.REQUEST && msg.getContent() != null) {
                    procesarSolicitudPreparacion(msg);
                }
            }
        });
    }

    /**
     * Procesa la solicitud REQUEST proveniente de APP:
     * Contenido: "PREPARAR_PEDIDO|<idPedido>|<clienteX>,<clienteY>"
     */
    private void procesarSolicitudPreparacion(ACLMessage msg) {
        String contenido = msg.getContent();
        if (listener != null) {
            listener.onMensajeFIPA(msg.getSender().getLocalName(), getLocalName(),
                    "REQUEST", "Preparacion-Pedido", contenido);
        }

        try {
            String[] partes = contenido.split("\\|");
            String idPedido = partes.length > 1 ? partes[1] : partes[0];

            log("Recibido pedido " + idPedido + ". Iniciando preparación (" + (tiempoPreparacionMs / 1000.0) + "s)...");

            // Simulación del tiempo de preparación mediante WakerBehaviour (RF-06)
            addBehaviour(new WakerBehaviour(this, tiempoPreparacionMs) {
                @Override
                protected void onWake() {
                    log("Pedido " + idPedido + " preparado y LISTO.");

                    // Enviar confirmación INFORM al agente APP
                    ACLMessage inform = msg.createReply();
                    inform.setPerformative(ACLMessage.INFORM);
                    inform.setContent("PEDIDO_LISTO|" + idPedido);
                    send(inform);

                    if (listener != null) {
                        listener.onMensajeFIPA(getLocalName(), msg.getSender().getLocalName(),
                                "INFORM", "Preparacion-Pedido", "PEDIDO_LISTO|" + idPedido);
                    }
                }
            });

        } catch (Exception e) {
            log("Error al procesar solicitud: " + e.getMessage());
        }
    }

    /**
     * Registra el agente en el Directorio Facilitador (DF) para su descubrimiento.
     */
    private void registrarEnDF() {
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());
        ServiceDescription sd = new ServiceDescription();
        sd.setType("tienda-pizza");
        sd.setName(nombreTienda);
        dfd.addServices(sd);
        try {
            DFService.register(this, dfd);
        } catch (FIPAException fe) {
            fe.printStackTrace();
        }
    }

    private void log(String texto) {
        System.out.println("[" + nombreTienda + "] " + texto);
        if (listener != null) {
            listener.onLogSistema("[" + nombreTienda + "] " + texto);
        }
    }

    public String getNombreTienda() {
        return nombreTienda;
    }

    public int getPosX() {
        return posX;
    }

    public int getPosY() {
        return posY;
    }

    @Override
    protected void takeDown() {
        try {
            DFService.deregister(this);
        } catch (FIPAException ignored) {}
    }
}
