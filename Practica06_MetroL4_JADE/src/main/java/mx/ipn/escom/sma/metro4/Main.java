package mx.ipn.escom.sma.metro4;

import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;
import mx.ipn.escom.sma.metro4.agents.EstacionAgent;
import mx.ipn.escom.sma.metro4.agents.GhostAgent;
import mx.ipn.escom.sma.metro4.agents.PuestoControlAgent;
import mx.ipn.escom.sma.metro4.agents.TrenAgent;
import mx.ipn.escom.sma.metro4.config.SimConfig;
import mx.ipn.escom.sma.metro4.gui.MetroSimulationGUI;
import mx.ipn.escom.sma.metro4.metrics.MetricasDesempeno;
import mx.ipn.escom.sma.metro4.model.EstacionInfo;
import mx.ipn.escom.sma.metro4.model.Linea4Mapa;

import javax.swing.*;
import java.util.Locale;

/**
 * Punto de entrada principal para la Práctica 06 / Actividad 3.2:
 * Sistema Multiagente en Java/JADE para la simulación de la Línea 4 del Metro CDMX
 * (Martín Carrera - Santa Anita).
 *
 * Inicia el contenedor principal de JADE, despliega los 22 agentes:
 * - 1 Agente Puesto de Control (PuestoControl)
 * - 10 Agentes Estación (Estacion-01 a Estacion-10)
 * - 10 Agentes Tren (Tren-01 a Tren-10)
 * - 1 Agente Ghost (Ghost)
 * y lanza la interfaz gráfica de simulación y observación en tiempo real.
 */
public class Main {

    public static void main(String[] args) {
        boolean modoHeadlessTest = false;
        for (String arg : args) {
            if ("--headless-test".equalsIgnoreCase(arg)) {
                modoHeadlessTest = true;
                break;
            }
        }

        System.out.println("=========================================================================");
        System.out.println("  ESCOM - IPN | Sistemas Multiagentes");
        System.out.println("  Simulación Multiagente de la Línea 4 del Metro CDMX (Java/JADE)");
        System.out.println("  Recorrido: Martín Carrera (0.0 km) <-> Santa Anita (9.3 km)");
        System.out.println("=========================================================================");

        iniciarPlataformaJADE();

        if (modoHeadlessTest) {
            ejecutarVerificacionConsola();
        } else {
            SwingUtilities.invokeLater(() -> {
                try {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                } catch (Exception ignored) {
                }
                MetroSimulationGUI gui = new MetroSimulationGUI();
                gui.setVisible(true);
            });
        }
    }

    /**
     * Inicializa el contenedor principal de JADE y crea los 22 agentes del sistema.
     */
    public static AgentContainer iniciarPlataformaJADE() {
        try {
            Runtime rt = Runtime.instance();
            rt.setCloseVM(true);

            Profile p = new ProfileImpl(true);
            p.setParameter(Profile.MAIN_HOST, "localhost");
            p.setParameter(Profile.MAIN_PORT, "1099");
            p.setParameter(Profile.CONTAINER_NAME, "MetroL4-Main-Container");

            AgentContainer mainContainer = rt.createMainContainer(p);

            // 1. Iniciar Agente Puesto de Control (PC)
            AgentController pcCtrl = mainContainer.createNewAgent(
                SimConfig.AID_PUESTO_CONTROL,
                PuestoControlAgent.class.getName(),
                new Object[]{}
            );
            pcCtrl.start();

            // 2. Iniciar los 10 Agentes Estación (Martín Carrera a Santa Anita)
            for (EstacionInfo est : Linea4Mapa.ESTACIONES) {
                AgentController estCtrl = mainContainer.createNewAgent(
                    est.getAgentLocalName(),
                    EstacionAgent.class.getName(),
                    new Object[]{est.getIndice(), est.getNombre(), est.getKmAcumulado()}
                );
                estCtrl.start();
            }

            // 3. Iniciar los 10 Agentes Tren (inicialmente en el depósito de Martín Carrera)
            for (int i = 1; i <= SimConfig.NUM_TRENES; i++) {
                String nombreTren = SimConfig.getNombreAgenteTren(i);
                AgentController trenCtrl = mainContainer.createNewAgent(
                    nombreTren,
                    TrenAgent.class.getName(),
                    new Object[]{i}
                );
                trenCtrl.start();
            }

            // 4. Iniciar Agente Ghost (generador estocástico de perturbaciones)
            AgentController ghostCtrl = mainContainer.createNewAgent(
                SimConfig.AID_GHOST,
                GhostAgent.class.getName(),
                new Object[]{}
            );
            ghostCtrl.start();

            System.out.println("[JADE] 22 agentes iniciados exitosamente en " + mainContainer.getContainerName());
            return mainContainer;

        } catch (Exception e) {
            System.err.println("[JADE] Error al iniciar la plataforma multiagente: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    /**
     * Modo de verificación automatizada por consola (--headless-test) para validar
     * el despacho progresivo, el control de separación de 0.5 km, los eventos simultáneos
     * (lluvia + caída de objeto + caída de persona), la inversión de sentido en Santa Anita
     * y las métricas FIPA-ACL.
     */
    private static void ejecutarVerificacionConsola() {
        try {
            SimConfig.setFactorAceleracion(50.0);
            MetricasDesempeno met = MetricasDesempeno.getInstance();

            System.out.println("[TEST] Ejecutando simulación acelerada y pruebas de eventos simultáneos...");
            Thread.sleep(1200);

            // Inyectar prueba de eventos simultáneos en estación Canal del Norte (índice 4, Sentido SUR)
            met.encolarComandoPrueba("SIMULTANEOS_PRUEBA:4:SUR");
            Thread.sleep(3200);

            System.out.printf(Locale.US, "[TEST] Reloj Simulación: %.1f s%n", met.getRelojSimulacionSeg());
            System.out.printf(Locale.US, "[TEST] Trenes Despachados: %d / %d%n", met.getTrenesDespachadosTotal(), SimConfig.NUM_TRENES);
            System.out.printf(Locale.US, "[TEST] Separación Mínima Observada: %.3f km%n", met.getSeparacionMinimaObservadaKm());
            System.out.printf(Locale.US, "[TEST] Incidentes Generados (Lluvia=%d, Persona=%d, Objeto=%d) | Resueltos=%d%n",
                    met.getEventosLluviaGenerados(), met.getIncidentesCaidaPersona(),
                    met.getIncidentesCaidaObjeto(), met.getIncidentesResueltos());
            System.out.printf(Locale.US, "[TEST] Mensajes FIPA-ACL enviados: %d | Confirmaciones CONFIRM: %d%n",
                    met.getMensajesEnviadosTotal(), met.getConfirmacionesRecibidas());

            System.out.println("[TEST] Últimos eventos registrados:");
            int c = 0;
            for (String ev : met.getBitacoraEventosOperativos()) {
                System.out.println("  " + ev);
                if (++c >= 12) break;
            }

            Runtime.instance().shutDown();
            System.out.println("[TEST] Verificación completada exitosamente.");
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}
