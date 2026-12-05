package practica04;

import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentController;
import jade.wrapper.ContainerController;
import jade.wrapper.StaleProxyException;

import javax.swing.SwingUtilities;
import java.util.ArrayList;
import java.util.List;

/**
 * =============================================================================
 * CLASE: MainClass
 * =============================================================================
 * Clase principal que arranca la aplicación de escritorio y gestiona el ciclo
 * de vida del contenedor JADE y de los agentes del sistema multiagente:
 *
 * FLUJO DE INICIALIZACIÓN:
 * 1. Lanza la interfaz gráfica SimulacionGUI en el hilo de eventos de Swing (EDT).
 * 2. Al pulsar "Iniciar Simulación", inicializa el Runtime y el contenedor principal de JADE.
 * 3. Crea y arranca al Agente Experto en Rutas (AgenteExpertoRutas).
 * 4. Crea y arranca las dos pizzerías (Pizza Hut y Little Caesars).
 * 5. Crea y arranca N agentes motociclistas Rappi (N >= 2) con velocidades diferenciadas.
 * 6. Crea y arranca al agente coordinador APP (AgenteAPP).
 * 7. Administra la detención segura de los agentes al cerrar o reiniciar la simulación.
 * =============================================================================
 */
public class MainClass implements SimulacionGUI.ControladorSimulacion {

    /** Controlador del contenedor principal de JADE */
    private ContainerController mainContainer = null;

    /** Lista de agentes activos creados dinámicamente en el contenedor */
    private final List<AgentController> agentesActivos = new ArrayList<>();

    /** Instancia del mapa de la ciudad de 30x30 celdas */
    private final Mapa mapa = new Mapa();

    /**
     * Método de entrada principal de la aplicación.
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            SimulacionGUI gui = new SimulacionGUI();
            MainClass controlador = new MainClass();
            gui.setControlador(controlador);
            gui.setVisible(true);
        });
    }

    /**
     * Inicializa JADE y arranca los N + 4 agentes del sistema multiagente.
     * @param conf Parámetros de configuración fijados en la GUI (RF-02, RF-03)
     * @param listener Listener para transmitir eventos asíncronos a la GUI
     */
    @Override
    public void iniciar(ConfiguracionSimulacion conf, SimulacionListener listener) {
        detener(); // Detener cualquier contenedor previo para evitar puertos ocupados

        // 1. Configuración del perfil de JADE
        Runtime rt = Runtime.instance();
        Profile profile = new ProfileImpl();
        profile.setParameter(Profile.MAIN, "true");
        profile.setParameter(Profile.GUI, "false"); // No abrir la ventana RMA de JADE para usar nuestra GUI personalizada

        try {
            mainContainer = rt.createMainContainer(profile);

            // 2. Agente Experto en Rutas (búsqueda A* en Prolog via JPL) (RF-14 a RF-16)
            AgentController experto = mainContainer.createNewAgent(
                    "ExpertoRutas",
                    AgenteExpertoRutas.class.getName(),
                    new Object[]{"rutas.pl", listener}
            );
            experto.start();
            agentesActivos.add(experto);

            // Breve pausa para permitir que el experto registre su servicio en el DF
            Thread.sleep(500);

            // 3. Agentes Shop: Pizza Hut en (4,6) y Little Caesars en (27,18) (RF-02, RF-06)
            AgentController shopPH = mainContainer.createNewAgent(
                    "PizzaHut",
                    AgenteShop.class.getName(),
                    new Object[]{"Pizza Hut", Mapa.POS_PIZZA_HUT.x, Mapa.POS_PIZZA_HUT.y, conf.getTiempoPreparacionSeg(), listener}
            );
            shopPH.start();
            agentesActivos.add(shopPH);

            AgentController shopLC = mainContainer.createNewAgent(
                    "LittleCaesars",
                    AgenteShop.class.getName(),
                    new Object[]{"Little Caesars", Mapa.POS_LITTLE_CAESARS.x, Mapa.POS_LITTLE_CAESARS.y, conf.getTiempoPreparacionSeg(), listener}
            );
            shopLC.start();
            agentesActivos.add(shopLC);

            // 4. Agentes Motociclistas Rappi (N >= 2) (RF-02, RF-09)
            int n = conf.getNumMotociclistas();
            // Diferenciación de velocidades para generar competencia realista en Contract Net
            double[] velocidades = {1.0, 1.25, 1.5, 1.1, 1.35, 1.6, 1.2, 1.4};

            for (int i = 1; i <= n; i++) {
                String nombreRappi = "Rappi" + i;
                double vel = velocidades[(i - 1) % velocidades.length];

                AgentController rappi = mainContainer.createNewAgent(
                        nombreRappi,
                        AgenteRappi.class.getName(),
                        new Object[]{Mapa.POS_KIOSCO.x, Mapa.POS_KIOSCO.y, vel, listener}
                );
                rappi.start();
                agentesActivos.add(rappi);
            }

            // Breve espera para que todos los Rappis queden registrados en el DF
            Thread.sleep(500);

            // 5. Agente APP: Coordinador y negociador Initiator de Contract Net (RF-05 a RF-08)
            AgentController app = mainContainer.createNewAgent(
                    "APP",
                    AgenteAPP.class.getName(),
                    new Object[]{conf, mapa, listener}
            );
            app.start();
            agentesActivos.add(app);

        } catch (StaleProxyException | InterruptedException e) {
            if (listener != null) {
                listener.onLogSistema("Error al iniciar agentes en JADE: " + e.getMessage());
            }
            e.printStackTrace();
        }
    }

    /**
     * Detiene de forma ordenada todos los agentes y destruye el contenedor JADE.
     */
    @Override
    public void detener() {
        if (mainContainer != null) {
            try {
                for (AgentController ac : agentesActivos) {
                    try {
                        ac.kill();
                    } catch (Exception ignored) {}
                }
                agentesActivos.clear();
                mainContainer.kill();
            } catch (Exception ignored) {}
            mainContainer = null;
        }
    }
}
