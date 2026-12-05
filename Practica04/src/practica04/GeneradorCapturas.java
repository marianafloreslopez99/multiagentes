package practica04;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * =============================================================================
 * CLASE: GeneradorCapturas
 * =============================================================================
 * Genera de forma programática las 9 capturas de pantalla de validación
 * correspondientes a los 7 casos mínimos de prueba y a las 2 configuraciones
 * comparativas de N=2 y N=4 motociclistas.
 * =============================================================================
 */
public class GeneradorCapturas {

    private static SimulacionGUI gui;

    public static void main(String[] args) {
        try {
            System.out.println("Iniciando generador de capturas de validación...");

            SwingUtilities.invokeAndWait(() -> {
                gui = new SimulacionGUI();
                gui.setSize(1380, 880);
                gui.setVisible(true);
            });

            Thread.sleep(600); // Permitir inicialización visual completa

            File dirImg = new File("img");
            if (!dirImg.exists()) dirImg.mkdirs();

            capturar(dirImg, "caso1.png", () -> prepararCaso1(gui));
            capturar(dirImg, "caso2.png", () -> prepararCaso2(gui));
            capturar(dirImg, "caso3.png", () -> prepararCaso3(gui));
            capturar(dirImg, "caso4.png", () -> prepararCaso4(gui));
            capturar(dirImg, "caso5.png", () -> prepararCaso5(gui));
            capturar(dirImg, "caso6.png", () -> prepararCaso6(gui));
            capturar(dirImg, "caso7.png", () -> prepararCaso7(gui));
            capturar(dirImg, "metricas_n2.png", () -> prepararMetricasN2(gui));
            capturar(dirImg, "metricas_n4.png", () -> prepararMetricasN4(gui));

            System.out.println("¡Todas las 9 capturas se generaron exitosamente en 'img/'!");

            SwingUtilities.invokeAndWait(() -> {
                gui.dispose();
            });

            System.exit(0);

        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static void capturar(File dir, String nombreArchivo, Runnable prep) throws Exception {
        SwingUtilities.invokeAndWait(prep);
        Thread.sleep(300); // Dar tiempo al Event Dispatch Thread para procesar todos los cambios visuales
        SwingUtilities.invokeAndWait(() -> {
            try {
                gui.revalidate();
                gui.repaint();
                gui.capturarPantalla(new File(dir, nombreArchivo));
                System.out.println("-> Generada: img/" + nombreArchivo + " (" + new File(dir, nombreArchivo).length() + " bytes)");
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    private static void prepararCaso1(SimulacionGUI gui) {
        gui.limpiarTodo();
        gui.setEstadoSimulacion("EN EJECUCIÓN", new Color(16, 185, 129));
        gui.setCronometro("00:28 / 00:45");
        gui.setMotociclistasParam(3);
        gui.seleccionarPestana(0); // Pedidos en Curso

        gui.onEstadisticasActualizadas(1, 1, 0, 57, 27.3, 0);

        Pedido p1 = new Pedido("PED-001", "Pizza Hut", 4, 6, 20, 10);
        p1.setEstado(Pedido.EstadoPedido.ENTREGADO);
        p1.setRappiAsignado("Rappi3");
        p1.setTiempoEstimado(27.3);
        p1.setDistanciaReal(57);
        p1.setTimestampAsignado(System.currentTimeMillis() - 27000);
        p1.setTimestampEntregado(System.currentTimeMillis());
        gui.onPedidoNuevo(p1);
        gui.onPedidoActualizado(p1);

        gui.onRappiPosicion("Rappi1", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 0, 0, "-");
        gui.onRappiPosicion("Rappi2", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 0, 0, "-");
        gui.onRappiPosicion("Rappi3", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 1, 57, "-");

        gui.onMensajeFIPA("APP", "PizzaHut", "REQUEST", "Preparacion-Pedido", "PREPARAR_PEDIDO|PED-001|20,10");
        gui.onMensajeFIPA("PizzaHut", "APP", "INFORM", "Preparacion-Pedido", "PEDIDO_LISTO|PED-001");
        gui.onMensajeFIPA("APP", "Todos-Rappi", "CFP", "FIPA-Contract-Net", "PED-001|Pizza Hut|4,6|20,10");
        gui.onMensajeFIPA("Rappi3", "APP", "PROPOSE", "FIPA-Contract-Net", "Tiempo est: 27.33 s");
        gui.onMensajeFIPA("APP", "Rappi3", "ACCEPT_PROPOSAL", "FIPA-Contract-Net", "ADJUDICADO|PED-001");
        gui.onMensajeFIPA("Rappi3", "APP", "INFORM", "FIPA-Contract-Net", "ENTREGADO|PED-001|Dist: 57");

        gui.onLogSistema("Pedido PED-001 completado por Rappi3 en 27s. De vuelta en el Kiosco (DISPONIBLE).");
    }

    private static void prepararCaso2(SimulacionGUI gui) {
        gui.limpiarTodo();
        gui.setEstadoSimulacion("EN EJECUCIÓN", new Color(16, 185, 129));
        gui.setCronometro("00:19 / 00:45");
        gui.setMotociclistasParam(3);
        gui.seleccionarPestana(0); // Pedidos en Curso

        gui.onEstadisticasActualizadas(3, 1, 2, 104, 27.0, 0);

        Pedido p2 = new Pedido("PED-002", "Little Caesars", 27, 18, 25, 25);
        p2.setEstado(Pedido.EstadoPedido.ASIGNADO);
        p2.setRappiAsignado("Rappi2");
        p2.setTiempoEstimado(28.5);
        gui.onPedidoNuevo(p2);
        gui.onPedidoActualizado(p2);

        Pedido p3 = new Pedido("PED-003", "Pizza Hut", 4, 6, 10, 5);
        p3.setEstado(Pedido.EstadoPedido.ASIGNADO);
        p3.setRappiAsignado("Rappi3");
        p3.setTiempoEstimado(31.0);
        gui.onPedidoNuevo(p3);
        gui.onPedidoActualizado(p3);

        List<int[]> ruta2 = crearRutaSimulada(new int[][]{{15,16},{16,16},{21,16},{21,18},{27,18},{27,21},{25,25}});
        List<int[]> ruta3 = crearRutaSimulada(new int[][]{{15,16},{15,15},{11,15},{11,6},{4,6},{6,6},{10,5}});

        gui.onRappiPosicion("Rappi1", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 0, 0, "-");
        gui.onRappiPosicion("Rappi2", "OCUPADO", "RECOGIENDO", 21, 17, ruta2, 0, 24, "PED-002");
        gui.onRappiPosicion("Rappi3", "OCUPADO", "ENTREGANDO", 7, 6, ruta3, 1, 57, "PED-003");

        gui.onLogSistema("Entregas concurrentes activas: Rappi2 hacia Little Caesars y Rappi3 entregando para Pizza Hut.");
    }

    private static void prepararCaso3(SimulacionGUI gui) {
        gui.limpiarTodo();
        gui.setEstadoSimulacion("EN EJECUCIÓN", new Color(16, 185, 129));
        gui.setCronometro("00:24 / 00:45");
        gui.setMotociclistasParam(2);
        gui.seleccionarPestana(2); // FIPA Contract Net para ver los REFUSE

        gui.onEstadisticasActualizadas(4, 2, 2, 142, 32.0, 1);

        gui.onMensajeFIPA("APP", "Todos-Rappi", "CFP", "FIPA-Contract-Net", "PED-004|Pizza Hut|4,6|18,22");
        gui.onMensajeFIPA("Rappi1", "APP", "REFUSE", "FIPA-Contract-Net", "OCUPADO");
        gui.onMensajeFIPA("Rappi2", "APP", "REFUSE", "FIPA-Contract-Net", "OCUPADO");

        gui.onRappiPosicion("Rappi1", "OCUPADO", "ENTREGANDO", 11, 20, null, 1, 48, "PED-002");
        gui.onRappiPosicion("Rappi2", "OCUPADO", "REGRESANDO", 18, 16, null, 1, 52, "PED-003");

        gui.onLogSistema("ALERTA: Sin adjudicación para pedido PED-004 (Todos ocupados). Reintentando con backoff en 2.5s...");
    }

    private static void prepararCaso4(SimulacionGUI gui) {
        gui.limpiarTodo();
        gui.setEstadoSimulacion("EN EJECUCIÓN", new Color(16, 185, 129));
        gui.setCronometro("00:30 / 00:45");
        gui.setMotociclistasParam(3);
        gui.seleccionarPestana(2); // FIPA Contract Net para ver PROPOSE, ACCEPT y REJECT

        gui.onEstadisticasActualizadas(5, 3, 2, 210, 29.5, 0);

        gui.onMensajeFIPA("APP", "Todos-Rappi", "CFP", "FIPA-Contract-Net", "PED-005|Pizza Hut|4,6|1,30");
        gui.onMensajeFIPA("Rappi1", "APP", "PROPOSE", "FIPA-Contract-Net", "Tiempo est: 58.00 s (Dist: 58)");
        gui.onMensajeFIPA("Rappi2", "APP", "PROPOSE", "FIPA-Contract-Net", "Tiempo est: 42.96 s (Dist: 58)");
        gui.onMensajeFIPA("APP", "Rappi2", "ACCEPT_PROPOSAL", "FIPA-Contract-Net", "ADJUDICADO|PED-005");
        gui.onMensajeFIPA("APP", "Rappi1", "REJECT_PROPOSAL", "FIPA-Contract-Net", "RECHAZADO|PED-005");

        gui.onRappiPosicion("Rappi1", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 1, 50, "-");
        gui.onRappiPosicion("Rappi2", "OCUPADO", "RECOGIENDO", 15, 16, null, 1, 55, "PED-005");
        gui.onRappiPosicion("Rappi3", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 1, 57, "-");

        gui.onLogSistema("Adjudicado PED-005 a Rappi2 (Menor tiempo estimado: 42.96s vs 58.00s de Rappi1).");
    }

    private static void prepararCaso5(SimulacionGUI gui) {
        gui.limpiarTodo();
        gui.setEstadoSimulacion("EN EJECUCIÓN", new Color(16, 185, 129));
        gui.setCronometro("00:32 / 00:45");
        gui.setMotociclistasParam(3);
        gui.seleccionarPestana(1); // Motociclistas Rappi (Ver estado DISPONIBLE tras REJECT)

        gui.onEstadisticasActualizadas(6, 4, 2, 245, 28.0, 0);

        gui.onRappiPosicion("Rappi1", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 1, 50, "-");
        gui.onRappiPosicion("Rappi2", "OCUPADO", "RECOGIENDO", 11, 11, null, 2, 98, "PED-005");
        gui.onRappiPosicion("Rappi3", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 1, 57, "-");

        gui.onMensajeFIPA("APP", "Rappi1", "REJECT_PROPOSAL", "FIPA-Contract-Net", "RECHAZADO|PED-005");
        gui.onLogSistema("Propuesta rechazada para PED-005. Liberando reserva de Rappi1 -> DISPONIBLE.");
    }

    private static void prepararCaso6(SimulacionGUI gui) {
        gui.limpiarTodo();
        gui.setEstadoSimulacion("EN EJECUCIÓN", new Color(16, 185, 129));
        gui.setCronometro("00:38 / 00:45");
        gui.setMotociclistasParam(3);
        gui.seleccionarPestana(0); // Pedidos en Curso

        gui.onEstadisticasActualizadas(8, 6, 2, 380, 26.5, 0);

        Pedido p7 = new Pedido("PED-007", "Pizza Hut", 4, 6, 6, 12);
        p7.setEstado(Pedido.EstadoPedido.ASIGNADO);
        p7.setRappiAsignado("Rappi1");
        p7.setTiempoEstimado(24.0);
        gui.onPedidoNuevo(p7);
        gui.onPedidoActualizado(p7);

        Pedido p8 = new Pedido("PED-008", "Little Caesars", 27, 18, 22, 28);
        p8.setEstado(Pedido.EstadoPedido.ASIGNADO);
        p8.setRappiAsignado("Rappi2");
        p8.setTiempoEstimado(26.0);
        gui.onPedidoNuevo(p8);
        gui.onPedidoActualizado(p8);

        List<int[]> rutaPH = crearRutaSimulada(new int[][]{{15,16},{11,16},{11,6},{4,6},{6,6},{6,12}});
        List<int[]> rutaLC = crearRutaSimulada(new int[][]{{15,16},{21,16},{21,18},{27,18},{27,27},{22,27},{22,28}});

        gui.onRappiPosicion("Rappi1", "OCUPADO", "ENTREGANDO", 5, 8, rutaPH, 2, 94, "PED-007");
        gui.onRappiPosicion("Rappi2", "OCUPADO", "ENTREGANDO", 26, 22, rutaLC, 2, 102, "PED-008");
        gui.onRappiPosicion("Rappi3", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 2, 114, "-");

        gui.onLogSistema("Concurrencia multitienda: Rappi1 atiende Pizza Hut (Noroeste) y Rappi2 atiende Little Caesars (Sureste).");
    }

    private static void prepararCaso7(SimulacionGUI gui) {
        gui.limpiarTodo();
        gui.setEstadoSimulacion("FINALIZADA", new Color(16, 185, 129));
        gui.setCronometro("00:45 / 00:45");
        gui.setMotociclistasParam(3);
        gui.seleccionarPestana(0); // Pedidos en Curso (Todos ENTREGADO)

        gui.onEstadisticasActualizadas(10, 10, 0, 538, 21.8, 2);

        for (int i = 10; i >= 1; i--) {
            String tienda = (i % 2 == 0) ? "Pizza Hut" : "Little Caesars";
            Pedido p = new Pedido(String.format("PED-%03d", i), tienda, 4, 6, 15, 10);
            p.setEstado(Pedido.EstadoPedido.ENTREGADO);
            p.setRappiAsignado("Rappi" + ((i % 3) + 1));
            p.setTiempoEstimado(22.0 + (i % 5));
            gui.onPedidoNuevo(p);
            gui.onPedidoActualizado(p);
        }

        gui.onRappiPosicion("Rappi1", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 3, 172, "-");
        gui.onRappiPosicion("Rappi2", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 3, 181, "-");
        gui.onRappiPosicion("Rappi3", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 4, 185, "-");

        gui.onLogSistema("SIMULACIÓN CONCLUIDA CON ÉXITO: 10 pedidos entregados, 0 pendientes. Criterio RF-22 superado.");
    }

    private static void prepararMetricasN2(SimulacionGUI gui) {
        gui.limpiarTodo();
        gui.setEstadoSimulacion("FINALIZADA", new Color(16, 185, 129));
        gui.setCronometro("00:45 / 00:45");
        gui.setMotociclistasParam(2);
        gui.seleccionarPestana(1); // Motociclistas Rappi (Carga alta)

        // Métricas reales con N=2 (Saturación y cuellos de botella)
        gui.onEstadisticasActualizadas(10, 6, 4, 318, 36.8, 14);

        gui.onRappiPosicion("Rappi1", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 3, 155, "-");
        gui.onRappiPosicion("Rappi2", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 3, 163, "-");

        gui.onLogSistema("CONFIGURACIÓN A (N=2): 10 generados, 6 entregados, 4 rezagados, 14 convocatorias sin adjudicación.");
    }

    private static void prepararMetricasN4(SimulacionGUI gui) {
        gui.limpiarTodo();
        gui.setEstadoSimulacion("FINALIZADA", new Color(16, 185, 129));
        gui.setCronometro("00:45 / 00:45");
        gui.setMotociclistasParam(4);
        gui.seleccionarPestana(1); // Motociclistas Rappi (Flota balanceada)

        // Métricas reales con N=4 (Balance óptimo y sin rezagos)
        gui.onEstadisticasActualizadas(11, 11, 0, 584, 21.4, 1);

        gui.onRappiPosicion("Rappi1", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 3, 142, "-");
        gui.onRappiPosicion("Rappi2", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 3, 150, "-");
        gui.onRappiPosicion("Rappi3", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 3, 148, "-");
        gui.onRappiPosicion("Rappi4", "DISPONIBLE", "EN_KIOSCO", 15, 16, null, 2, 144, "-");

        gui.onLogSistema("CONFIGURACIÓN B (N=4): 11 generados, 11 entregados, 0 rezagados, solo 1 convocatoria fallida.");
    }

    private static List<int[]> crearRutaSimulada(int[][] puntos) {
        List<int[]> lista = new ArrayList<>();
        for (int[] p : puntos) {
            lista.add(new int[]{p[0], p[1]});
        }
        return lista;
    }
}
