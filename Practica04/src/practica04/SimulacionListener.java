package practica04;

import java.util.List;

/**
 * =============================================================================
 * INTERFAZ: SimulacionListener
 * =============================================================================
 * Mecanismo de desacoplamiento y notificación de eventos asíncronos entre
 * los agentes JADE y la interfaz gráfica Swing (SimulacionGUI):
 * - Registro de mensajes del protocolo FIPA-ACL (RF-20).
 * - Notificaciones de ciclo de vida de pedidos (RF-19).
 * - Actualización de posición, estado y ruta de motociclistas en tiempo real (RF-18, RF-20).
 * - Actualización de estadísticas e indicadores de desempeño (RF-21).
 * =============================================================================
 */
public interface SimulacionListener {

    /**
     * Notifica el intercambio de un mensaje FIPA-ACL para el registro visual.
     * @param de Nombre del agente emisor
     * @param para Nombre del agente receptor
     * @param performativa Performative ACL (CFP, PROPOSE, REFUSE, ACCEPT_PROPOSAL, REJECT_PROPOSAL, INFORM)
     * @param protocolo Nombre del protocolo (ej. "FIPA-Contract-Net")
     * @param contenido Contenido descriptivo del mensaje
     */
    void onMensajeFIPA(String de, String para, String performativa, String protocolo, String contenido);

    /**
     * Notifica la creación de un nuevo pedido por parte del agente APP.
     */
    void onPedidoNuevo(Pedido p);

    /**
     * Notifica un cambio de estado en un pedido (PREPARANDO, LISTO, ASIGNADO, ENTREGADO).
     */
    void onPedidoActualizado(Pedido p);

    /**
     * Notifica la posición, fase y trayectoria de un motociclista para renderizar en el tablero.
     */
    void onRappiPosicion(String nombreRappi, String estado, String fase, int x, int y,
                         List<int[]> rutaActiva, int entregas, int distancia, String idPedido);

    /**
     * Notifica los valores actualizados de las métricas clave del sistema (RF-21).
     */
    void onEstadisticasActualizadas(int generados, int entregados, int pendientes,
                                   int distanciaTotal, double tiempoPromedio,
                                   int convocatoriasSinAdjudicar);

    /**
     * Envía un mensaje de texto general a la consola de eventos de la GUI.
     */
    void onLogSistema(String mensaje);

    /**
     * Notifica la finalización total de la simulación tras concluir todos los pedidos (RF-22).
     */
    void onSimulacionFinalizada();
}
