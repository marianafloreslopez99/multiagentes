package practica04;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import org.jpl7.Atom;
import org.jpl7.Query;
import org.jpl7.Term;
import org.jpl7.Variable;
import org.jpl7.Integer;

import java.util.Map;

/**
 * =============================================================================
 * CLASE: AgenteExpertoRutas
 * =============================================================================
 * Agente JADE encargado de proporcionar el servicio de búsqueda informada A*
 * mediante la conexión Java - SWI-Prolog usando JPL (RF-14, RF-15, RF-16).
 *
 * RESPONSABILIDADES:
 * 1. Cargar la base de conocimiento Prolog ("rutas.pl") al inicializarse.
 * 2. Registrar el servicio "experto-rutas" en las Páginas Amarillas de JADE (DF).
 * 3. Recibir la configuración de obstáculos del tablero 30x30 mediante el
 *    mensaje "CARGAR_OBSTACULOS|x1,y1;x2,y2;..." (RF-01).
 * 4. Atender consultas de rutas con formato "x1,y1,x2,y2" mediante mensajes REQUEST.
 * 5. Ejecutar la consulta "a_estrella" en Prolog y responder con INFORM (costo|ruta)
 *    o FAILURE (SIN_RUTA).
 * =============================================================================
 */
public class AgenteExpertoRutas extends Agent {

    /** Ruta del archivo de la base de conocimiento Prolog */
    private String rutaArchivoProlog = "rutas.pl";

    /** Referencia opcional al listener para emitir logs hacia la interfaz gráfica */
    private SimulacionListener listener = null;

    @Override
    protected void setup() {
        // 1. Obtener argumentos pasados al agente (ruta de Prolog y listener)
        Object[] args = getArguments();
        if (args != null && args.length > 0) {
            if (args[0] instanceof String) {
                rutaArchivoProlog = (String) args[0];
            }
            if (args.length > 1 && args[1] instanceof SimulacionListener) {
                listener = (SimulacionListener) args[1];
            }
        }

        // 2. Inicializar la base de conocimiento Prolog mediante JPL (RF-14, RF-15)
        try {
            Query qConsult = new Query("consult", new Term[]{new Atom(rutaArchivoProlog)});
            if (!qConsult.hasSolution()) {
                System.err.println("[" + getLocalName() + "] Advertencia: No se pudo consultar " + rutaArchivoProlog);
            }
            new Query("inicializar_mapa_maqueta").hasSolution();
            log("Base Prolog cargada y mapa inicializado correctamente via JPL.");
        } catch (Exception e) {
            System.err.println("[" + getLocalName() + "] Excepción al inicializar JPL: " + e.getMessage());
        }

        // 3. Registrar el servicio en el DF para que los agentes Rappi puedan localizarlo
        registrarServicioDF();

        // 4. Comportamiento cíclico para procesar mensajes REQUEST entrantes
        addBehaviour(new CyclicBehaviour(this) {
            @Override
            public void action() {
                ACLMessage msg = receive();
                if (msg != null) {
                    procesarMensaje(msg);
                } else {
                    block(); // Bloquea el agente hasta la llegada de un nuevo mensaje para ahorrar CPU
                }
            }
        });
    }

    /**
     * Procesa los mensajes FIPA-ACL recibidos por el agente experto.
     */
    private void procesarMensaje(ACLMessage msg) {
        ACLMessage reply = msg.createReply();
        String contenido = msg.getContent();

        if (msg.getPerformative() == ACLMessage.REQUEST && contenido != null) {

            // Caso A: Solicitud de carga y actualización de obstáculos desde la GUI (RF-01)
            if (contenido.startsWith("CARGAR_OBSTACULOS|")) {
                cargarObstaculosDesdeGUI(contenido.substring("CARGAR_OBSTACULOS|".length()));
                reply.setPerformative(ACLMessage.INFORM);
                reply.setContent("TABLERO_ACTUALIZADO");
                send(reply);
                log("Tablero de obstáculos actualizado con datos del entorno 30x30.");
                return;
            }

            // Caso B: Consulta de ruta A* con formato "X1,Y1,X2,Y2" (RF-16)
            try {
                String[] coords = contenido.trim().split(",");
                int x1 = java.lang.Integer.parseInt(coords[0]);
                int y1 = java.lang.Integer.parseInt(coords[1]);
                int x2 = java.lang.Integer.parseInt(coords[2]);
                int y2 = java.lang.Integer.parseInt(coords[3]);

                // Variables de salida de Prolog para recibir la ruta y el costo
                Variable varRuta = new Variable("RutaTexto");
                Variable varCosto = new Variable("Costo");

                // Ejecución de la consulta a_estrella(+X1, +Y1, +X2, +Y2, -RutaTexto, -Costo)
                Query qAStar = new Query(
                        "a_estrella",
                        new Term[]{
                                new Integer(x1),
                                new Integer(y1),
                                new Integer(x2),
                                new Integer(y2),
                                varRuta,
                                varCosto
                        }
                );

                if (qAStar.hasSolution()) {
                    Map<String, Term> sol = qAStar.oneSolution();
                    int costo = sol.get("Costo").intValue();
                    String secuenciaCeldas = sol.get("RutaTexto").name();

                    // Responder con INFORM: "costo|x1,y1;x2,y2;...;xn,yn"
                    reply.setPerformative(ACLMessage.INFORM);
                    reply.setContent(costo + "|" + secuenciaCeldas);
                } else {
                    // Si el destino es inaccesible o no existe camino
                    reply.setPerformative(ACLMessage.FAILURE);
                    reply.setContent("SIN_RUTA");
                }
                qAStar.close();

            } catch (Exception e) {
                reply.setPerformative(ACLMessage.FAILURE);
                reply.setContent("ERROR_FORMATO:" + e.getMessage());
            }
        } else {
            reply.setPerformative(ACLMessage.NOT_UNDERSTOOD);
            reply.setContent("Se esperaba REQUEST con formato X1,Y1,X2,Y2");
        }

        send(reply);
    }

    /**
     * Limpia los obstáculos dinámicos en Prolog e inserta cada celda recibida
     * en lote mediante Query.cargarObstaculosLote (RF-01).
     */
    private void cargarObstaculosDesdeGUI(String listaObstaculos) {
        org.jpl7.Query.cargarObstaculosLote(listaObstaculos);
        int total = (listaObstaculos == null || listaObstaculos.isEmpty()) ? 0 : listaObstaculos.split(";").length;
        log("Tablero de obstáculos cargado con éxito: " + total + " celdas inaccesibles registradas.");
    }

    /**
     * Registra el agente en el Directorio Facilitador (DF) bajo el tipo "experto-rutas".
     */
    private void registrarServicioDF() {
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());
        ServiceDescription sd = new ServiceDescription();
        sd.setType("experto-rutas");
        sd.setName("Servicio-A-Estrella-Prolog");
        dfd.addServices(sd);
        try {
            DFService.register(this, dfd);
        } catch (FIPAException fe) {
            fe.printStackTrace();
        }
    }

    private void log(String texto) {
        System.out.println("[" + getLocalName() + "] " + texto);
        if (listener != null) {
            listener.onLogSistema("[" + getLocalName() + "] " + texto);
        }
    }

    @Override
    protected void takeDown() {
        try {
            DFService.deregister(this);
        } catch (FIPAException ignored) {}
        System.out.println("[" + getLocalName() + "] Finalizando Experto en Rutas.");
    }
}
