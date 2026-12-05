package practica04;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * =============================================================================
 * CLASE: SimulacionGUI
 * =============================================================================
 * Interfaz Gráfica de Usuario desarrollada en Java Swing para NetBeans IDE.
 *
 * CUMPLIMIENTO DE REQUERIMIENTOS:
 * - RF-01 y RF-18: Representa visualmente el tablero de 30x30 celdas cargando
 *   la imagen oficial "mapa.png", mostrando ubicaciones fijas de Pizza Hut,
 *   Little Caesars, el Kiosco central, los clientes activos y los motociclistas en movimiento.
 * - RF-19: Diferencia gráficamente en una tabla dedicada los pedidos en estado:
 *   PENDIENTE, EN PREPARACIÓN, LISTO, ASIGNADO y ENTREGADO con insignias de color.
 * - RF-20: Muestra la ruta vigente (trayectoria de celdas) de cada motociclista
 *   con líneas translúcidas de color y registra los mensajes principales FIPA-ACL
 *   (CFP, PROPOSE, REFUSE, ACCEPT_PROPOSAL, REJECT_PROPOSAL, INFORM).
 * - RF-21: Registra y actualiza en tiempo real 6 tarjetas KPI con métricas:
 *   pedidos generados, entregados, pendientes, distancia total recorrida, tiempo
 *   promedio de entrega y convocatorias sin adjudicación.
 * - RF-02 y RF-03: Controles interactivos para parametrizar N motociclistas,
 *   intervalos mín/máx de pedidos, tiempo de cocción y duración de simulación.
 * =============================================================================
 */
public class SimulacionGUI extends JFrame implements SimulacionListener {

    private final Mapa mapa = new Mapa();
    private ConfiguracionSimulacion config = new ConfiguracionSimulacion();

    // Modelos de datos para tablas Swing
    private DefaultTableModel modeloPedidos;
    private DefaultTableModel modeloRappis;
    private DefaultTableModel modeloMensajesFIPA;

    private JTable tablaPedidos;
    private JTable tablaRappis;
    private JTable tablaMensajesFIPA;
    private JTextArea areaLogs;

    // Componente del tablero gráfico 30x30
    private TableroPanel panelTablero;

    // Controles de configuración (RF-02, RF-03)
    private JSpinner spNumRappis;
    private JSpinner spMinGeneracion;
    private JSpinner spMaxGeneracion;
    private JSpinner spTiempoPrep;
    private JSpinner spDuracion;
    private JButton btnIniciar;
    private JButton btnDetener;
    private JLabel lblEstadoSimulacion;
    private JLabel lblTiempoCronometro;

    // Tarjetas de Métricas en Tiempo Real (RF-21)
    private JLabel lblKpiGenerados;
    private JLabel lblKpiEntregados;
    private JLabel lblKpiPendientes;
    private JLabel lblKpiDistancia;
    private JLabel lblKpiTiempoProm;
    private JLabel lblKpiSinAdjudicar;

    private JTabbedPane tabs;

    /**
     * Estructura interna para almacenar el estado gráfico de cada motociclista.
     */
    public static class InfoRappiVisual {
        public String nombre;
        public String estado;
        public String fase;
        public int x = 15;
        public int y = 16;
        public List<int[]> rutaActiva = null;
        public int entregas = 0;
        public int distancia = 0;
        public String idPedido = "-";
        public Color color;
    }

    private final Map<String, InfoRappiVisual> infoRappis = new ConcurrentHashMap<>();
    private final Map<String, Pedido> pedidosActivos = new ConcurrentHashMap<>();

    private javax.swing.Timer cronometroTimer;
    private int segundosTranscurridos = 0;
    private boolean enEjecucion = false;

    private ControladorSimulacion controlador = null;

    /**
     * Interfaz para desacoplar el arranque y detención de JADE desde la GUI.
     */
    public interface ControladorSimulacion {
        void iniciar(ConfiguracionSimulacion conf, SimulacionListener listener);
        void detener();
    }

    public SimulacionGUI() {
        super("Práctica 04: Sistemas Multiagentes - Contract Net & Búsqueda A*");
        inicializarTema();
        configurarVentana();
        construirInterfaz();
    }

    public void setControlador(ControladorSimulacion ctrl) {
        this.controlador = ctrl;
    }

    private void inicializarTema() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ignored) {}
    }

    private void configurarVentana() {
        setSize(1380, 880);
        setMinimumSize(new Dimension(1200, 750));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (controlador != null && enEjecucion) {
                    controlador.detener();
                }
                dispose();
                System.exit(0);
            }
        });
        getContentPane().setBackground(new Color(241, 245, 249));
    }

    /**
     * Ensambla todos los paneles principales de la interfaz.
     */
    private void construirInterfaz() {
        setLayout(new BorderLayout(10, 10));

        // 1. Barra Superior con parámetros y botones de ejecución
        add(crearBarraSuperior(), BorderLayout.NORTH);

        // 2. Contenedor Central: Tablero 30x30 a la izquierda y pestañas de datos a la derecha
        JPanel panelContenido = new JPanel(new BorderLayout(12, 12));
        panelContenido.setOpaque(false);
        panelContenido.setBorder(new EmptyBorder(0, 12, 10, 12));

        panelTablero = new TableroPanel();
        panelContenido.add(panelTablero, BorderLayout.WEST);

        panelContenido.add(crearPanelDerecho(), BorderLayout.CENTER);

        add(panelContenido, BorderLayout.CENTER);
    }

    /**
     * Crea la barra superior de configuración con spinners y botones de control.
     */
    private JPanel crearBarraSuperior() {
        JPanel bar = new JPanel(new BorderLayout(10, 10));
        bar.setBackground(new Color(30, 41, 59));
        bar.setBorder(new EmptyBorder(12, 16, 12, 16));

        // Título e indicador de estado de la simulación
        JPanel pnlTitulo = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        pnlTitulo.setOpaque(false);
        JLabel lblTitulo = new JLabel("RAPPI DELIVERY SYSTEM (FIPA CONTRACT NET)");
        lblTitulo.setFont(new Font("Segoe UI", Font.BOLD, 17));
        lblTitulo.setForeground(Color.WHITE);

        lblEstadoSimulacion = new JLabel("DETENIDO");
        lblEstadoSimulacion.setOpaque(true);
        lblEstadoSimulacion.setBackground(new Color(239, 68, 68));
        lblEstadoSimulacion.setForeground(Color.WHITE);
        lblEstadoSimulacion.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblEstadoSimulacion.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(185, 28, 28), 1, true),
                new EmptyBorder(3, 8, 3, 8)
        ));

        lblTiempoCronometro = new JLabel("00:00 / 00:45");
        lblTiempoCronometro.setFont(new Font("Consolas", Font.BOLD, 14));
        lblTiempoCronometro.setForeground(new Color(148, 163, 184));

        pnlTitulo.add(lblTitulo);
        pnlTitulo.add(lblEstadoSimulacion);
        pnlTitulo.add(lblTiempoCronometro);
        bar.add(pnlTitulo, BorderLayout.WEST);

        // Controles de parámetros editables (RF-02, RF-03)
        JPanel pnlParams = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        pnlParams.setOpaque(false);

        spNumRappis = new JSpinner(new SpinnerNumberModel(3, 2, 8, 1));
        spMinGeneracion = new JSpinner(new SpinnerNumberModel(3, 1, 30, 1));
        spMaxGeneracion = new JSpinner(new SpinnerNumberModel(7, 2, 60, 1));
        spTiempoPrep = new JSpinner(new SpinnerNumberModel(3, 1, 20, 1));
        spDuracion = new JSpinner(new SpinnerNumberModel(45, 10, 300, 5));

        pnlParams.add(crearItemParam("Motociclistas (N≥2):", spNumRappis));
        pnlParams.add(crearItemParam("Intervalo Pedidos (s):", spMinGeneracion));
        pnlParams.add(new JLabel("-") {{ setForeground(Color.LIGHT_GRAY); }});
        pnlParams.add(spMaxGeneracion);
        pnlParams.add(crearItemParam("Prep. Shop (s):", spTiempoPrep));
        pnlParams.add(crearItemParam("Duración (s):", spDuracion));

        btnIniciar = new JButton("Iniciar Simulación");
        btnIniciar.setBackground(new Color(16, 185, 129));
        btnIniciar.setForeground(Color.WHITE);
        btnIniciar.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btnIniciar.setFocusPainted(false);
        btnIniciar.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnIniciar.addActionListener(e -> accionarIniciar());

        btnDetener = new JButton("Detener");
        btnDetener.setBackground(new Color(239, 68, 68));
        btnDetener.setForeground(Color.WHITE);
        btnDetener.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btnDetener.setFocusPainted(false);
        btnDetener.setEnabled(false);
        btnDetener.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnDetener.addActionListener(e -> accionarDetener());

        pnlParams.add(btnIniciar);
        pnlParams.add(btnDetener);

        bar.add(pnlParams, BorderLayout.EAST);
        return bar;
    }

    private JPanel crearItemParam(String etiqueta, JComponent comp) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        p.setOpaque(false);
        JLabel l = new JLabel(etiqueta);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        l.setForeground(new Color(226, 232, 240));
        p.add(l);
        p.add(comp);
        return p;
    }

    /**
     * Construye el panel derecho: Métricas superiores + Pestañas de detalle.
     */
    private JPanel crearPanelDerecho() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setOpaque(false);

        // Tarjetas de Métricas en Tiempo Real (RF-21)
        panel.add(crearPanelMetricas(), BorderLayout.NORTH);

        // Pestañas de tablas y consola
        tabs = new JTabbedPane();
        tabs.setFont(new Font("Segoe UI", Font.BOLD, 12));

        tabs.addTab("Pedidos en Curso (RF-19)", crearTabPedidos());
        tabs.addTab("Motociclistas Rappi (RF-21)", crearTabRappis());
        tabs.addTab("Protocolo FIPA Contract Net (RF-20)", crearTabMensajesFIPA());
        tabs.addTab("Consola de Eventos", crearTabLogs());

        panel.add(tabs, BorderLayout.CENTER);
        return panel;
    }

    /**
     * Crea las 6 tarjetas de métricas en tiempo real (RF-21).
     */
    private JPanel crearPanelMetricas() {
        JPanel grid = new JPanel(new GridLayout(1, 6, 8, 8));
        grid.setOpaque(false);

        lblKpiGenerados = new JLabel("0", SwingConstants.CENTER);
        lblKpiEntregados = new JLabel("0", SwingConstants.CENTER);
        lblKpiPendientes = new JLabel("0", SwingConstants.CENTER);
        lblKpiDistancia = new JLabel("0", SwingConstants.CENTER);
        lblKpiTiempoProm = new JLabel("0.0s", SwingConstants.CENTER);
        lblKpiSinAdjudicar = new JLabel("0", SwingConstants.CENTER);

        grid.add(crearCardKpi("Generados", lblKpiGenerados, new Color(59, 130, 246)));
        grid.add(crearCardKpi("Entregados", lblKpiEntregados, new Color(16, 185, 129)));
        grid.add(crearCardKpi("Pendientes", lblKpiPendientes, new Color(245, 158, 11)));
        grid.add(crearCardKpi("Distancia Total", lblKpiDistancia, new Color(139, 92, 246)));
        grid.add(crearCardKpi("T. Promedio", lblKpiTiempoProm, new Color(14, 165, 233)));
        grid.add(crearCardKpi("Sin Adjudicar", lblKpiSinAdjudicar, new Color(239, 68, 68)));

        return grid;
    }

    private JPanel crearCardKpi(String titulo, JLabel valorLbl, Color colorBorde) {
        JPanel c = new JPanel(new BorderLayout(2, 2));
        c.setBackground(Color.WHITE);
        c.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, colorBorde),
                new EmptyBorder(8, 10, 8, 10)
        ));

        JLabel lTit = new JLabel(titulo, SwingConstants.CENTER);
        lTit.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lTit.setForeground(new Color(100, 116, 139));

        valorLbl.setFont(new Font("Segoe UI", Font.BOLD, 20));
        valorLbl.setForeground(new Color(15, 23, 42));

        c.add(lTit, BorderLayout.NORTH);
        c.add(valorLbl, BorderLayout.CENTER);
        return c;
    }

    /**
     * Pestaña 1: Tabla de pedidos y estados (RF-19).
     */
    private JComponent crearTabPedidos() {
        String[] cols = {"ID", "Tienda", "Destino (X,Y)", "Estado (RF-19)", "Rappi", "T. Est. (s)", "T. Total"};
        modeloPedidos = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        tablaPedidos = new JTable(modeloPedidos);
        tablaPedidos.setRowHeight(26);
        tablaPedidos.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        tablaPedidos.setDefaultRenderer(Object.class, new RenderizadorEstadoPedidos());

        return new JScrollPane(tablaPedidos);
    }

    /**
     * Pestaña 2: Tabla de motociclistas Rappi (RF-21).
     */
    private JComponent crearTabRappis() {
        String[] cols = {"Motociclista", "Estado Interno", "Fase Operativa", "Pos (X,Y)", "Velocidad", "Pedido", "Entregas", "Distancia"};
        modeloRappis = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        tablaRappis = new JTable(modeloRappis);
        tablaRappis.setRowHeight(26);
        tablaRappis.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        tablaRappis.setDefaultRenderer(Object.class, new RenderizadorEstadoRappis());

        return new JScrollPane(tablaRappis);
    }

    /**
     * Pestaña 3: Registro de mensajes del protocolo FIPA Contract Net (RF-20).
     */
    private JComponent crearTabMensajesFIPA() {
        String[] cols = {"Hora", "De", "Para", "Performativa", "Protocolo", "Contenido"};
        modeloMensajesFIPA = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        tablaMensajesFIPA = new JTable(modeloMensajesFIPA);
        tablaMensajesFIPA.setRowHeight(24);
        tablaMensajesFIPA.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        tablaMensajesFIPA.setDefaultRenderer(Object.class, new RenderizadorFIPAMensajes());

        return new JScrollPane(tablaMensajesFIPA);
    }

    /**
     * Pestaña 4: Consola de texto de eventos del sistema.
     */
    private JComponent crearTabLogs() {
        areaLogs = new JTextArea();
        areaLogs.setEditable(false);
        areaLogs.setFont(new Font("Consolas", Font.PLAIN, 12));
        areaLogs.setBackground(new Color(15, 23, 42));
        areaLogs.setForeground(new Color(241, 245, 249));
        areaLogs.setMargin(new Insets(8, 8, 8, 8));
        return new JScrollPane(areaLogs);
    }

    /**
     * Inicia la simulación bloqueando controles y arrancando el contenedor JADE.
     */
    private void accionarIniciar() {
        config.setNumMotociclistas((Integer) spNumRappis.getValue());
        config.setIntervaloMinGeneracionSeg((Integer) spMinGeneracion.getValue());
        config.setIntervaloMaxGeneracionSeg((Integer) spMaxGeneracion.getValue());
        config.setTiempoPreparacionSeg((Integer) spTiempoPrep.getValue());
        config.setDuracionSimulacionSeg((Integer) spDuracion.getValue());

        btnIniciar.setEnabled(false);
        spNumRappis.setEnabled(false);
        spMinGeneracion.setEnabled(false);
        spMaxGeneracion.setEnabled(false);
        spTiempoPrep.setEnabled(false);
        spDuracion.setEnabled(false);
        btnDetener.setEnabled(true);

        lblEstadoSimulacion.setText("EN EJECUCIÓN");
        lblEstadoSimulacion.setBackground(new Color(16, 185, 129));

        enEjecucion = true;
        segundosTranscurridos = 0;
        iniciarCronometro();

        // Asignar colores distintivos a los motociclistas
        Color[] paleta = {
                new Color(37, 99, 235),  // Azul
                new Color(234, 88, 12),  // Naranja
                new Color(147, 51, 234), // Púrpura
                new Color(225, 29, 72),  // Rojo frambuesa
                new Color(13, 148, 136), // Turquesa
                new Color(202, 138, 4),  // Dorado
                new Color(79, 70, 229),  // Índigo
                new Color(190, 24, 93)   // Rosa oscuro
        };
        infoRappis.clear();
        for (int i = 1; i <= config.getNumMotociclistas(); i++) {
            InfoRappiVisual info = new InfoRappiVisual();
            info.nombre = "Rappi" + i;
            info.estado = "DISPONIBLE";
            info.fase = "EN_KIOSCO";
            info.color = paleta[(i - 1) % paleta.length];
            infoRappis.put(info.nombre, info);
        }

        if (controlador != null) {
            new Thread(() -> controlador.iniciar(config, this)).start();
        }
    }

    /**
     * Detiene la simulación y apaga los agentes JADE.
     */
    private void accionarDetener() {
        enEjecucion = false;
        if (cronometroTimer != null) cronometroTimer.stop();

        if (controlador != null) {
            controlador.detener();
        }

        lblEstadoSimulacion.setText("DETENIDO");
        lblEstadoSimulacion.setBackground(new Color(239, 68, 68));
        btnIniciar.setEnabled(true);
        spNumRappis.setEnabled(true);
        spMinGeneracion.setEnabled(true);
        spMaxGeneracion.setEnabled(true);
        spTiempoPrep.setEnabled(true);
        spDuracion.setEnabled(true);
        btnDetener.setEnabled(false);
    }

    private void iniciarCronometro() {
        if (cronometroTimer != null) cronometroTimer.stop();
        cronometroTimer = new javax.swing.Timer(1000, e -> {
            segundosTranscurridos++;
            int dur = config.getDuracionSimulacionSeg();
            int minTrans = segundosTranscurridos / 60;
            int segTrans = segundosTranscurridos % 60;
            int minDur = dur / 60;
            int segDur = dur % 60;

            lblTiempoCronometro.setText(String.format("%02d:%02d / %02d:%02d",
                    minTrans, segTrans, minDur, segDur));

            if (segundosTranscurridos >= dur) {
                lblEstadoSimulacion.setText("CONCLUYENDO");
                lblEstadoSimulacion.setBackground(new Color(245, 158, 11));
            }
        });
        cronometroTimer.start();
    }

    // --- MÉTODOS DE LA INTERFAZ SimulacionListener ---

    @Override
    public void onMensajeFIPA(String de, String para, String performativa, String protocolo, String contenido) {
        SwingUtilities.invokeLater(() -> {
            String hora = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            modeloMensajesFIPA.insertRow(0, new Object[]{hora, de, para, performativa, protocolo, contenido});
            if (modeloMensajesFIPA.getRowCount() > 250) {
                modeloMensajesFIPA.removeRow(modeloMensajesFIPA.getRowCount() - 1);
            }
        });
    }

    @Override
    public void onPedidoNuevo(Pedido p) {
        SwingUtilities.invokeLater(() -> {
            pedidosActivos.put(p.getId(), p);
            modeloPedidos.insertRow(0, new Object[]{
                    p.getId(),
                    p.getTienda(),
                    "(" + p.getClienteX() + "," + p.getClienteY() + ")",
                    p.getEstado().name(),
                    p.getRappiAsignado(),
                    "-",
                    "-"
            });
            panelTablero.repaint();
        });
    }

    @Override
    public void onPedidoActualizado(Pedido p) {
        SwingUtilities.invokeLater(() -> {
            pedidosActivos.put(p.getId(), p);
            for (int r = 0; r < modeloPedidos.getRowCount(); r++) {
                if (p.getId().equals(modeloPedidos.getValueAt(r, 0))) {
                    modeloPedidos.setValueAt(p.getEstado().name(), r, 3);
                    modeloPedidos.setValueAt(p.getRappiAsignado(), r, 4);
                    modeloPedidos.setValueAt(p.getTiempoEstimado() > 0 ? String.format(Locale.US, "%.1f", p.getTiempoEstimado()) : "-", r, 5);
                    modeloPedidos.setValueAt(p.getTiempoTotalSegundos() + "s", r, 6);
                    break;
                }
            }
            panelTablero.repaint();
        });
    }

    @Override
    public void onRappiPosicion(String nombreRappi, String estado, String fase, int x, int y,
                                List<int[]> rutaActiva, int entregas, int distancia, String idPedido) {
        SwingUtilities.invokeLater(() -> {
            InfoRappiVisual info = infoRappis.get(nombreRappi);
            if (info == null) {
                info = new InfoRappiVisual();
                info.nombre = nombreRappi;
                info.color = new Color(37, 99, 235);
                infoRappis.put(nombreRappi, info);
            }
            info.estado = estado;
            info.fase = fase;
            info.x = x;
            info.y = y;
            info.rutaActiva = rutaActiva;
            info.entregas = entregas;
            info.distancia = distancia;
            info.idPedido = idPedido != null ? idPedido : "-";

            // Actualizar fila del motociclista en la tabla
            boolean encontrado = false;
            for (int r = 0; r < modeloRappis.getRowCount(); r++) {
                if (nombreRappi.equals(modeloRappis.getValueAt(r, 0))) {
                    modeloRappis.setValueAt(estado, r, 1);
                    modeloRappis.setValueAt(fase, r, 2);
                    modeloRappis.setValueAt("(" + x + "," + y + ")", r, 3);
                    modeloRappis.setValueAt(info.idPedido, r, 5);
                    modeloRappis.setValueAt(entregas, r, 6);
                    modeloRappis.setValueAt(distancia, r, 7);
                    encontrado = true;
                    break;
                }
            }
            if (!encontrado) {
                modeloRappis.addRow(new Object[]{
                        nombreRappi, estado, fase, "(" + x + "," + y + ")", "1.0-1.5", info.idPedido, entregas, distancia
                });
            }

            panelTablero.repaint();
        });
    }

    @Override
    public void onEstadisticasActualizadas(int generados, int entregados, int pendientes,
                                          int distanciaTotal, double tiempoPromedio,
                                          int convocatoriasSinAdjudicar) {
        SwingUtilities.invokeLater(() -> {
            lblKpiGenerados.setText(String.valueOf(generados));
            lblKpiEntregados.setText(String.valueOf(entregados));
            lblKpiPendientes.setText(String.valueOf(pendientes));
            lblKpiDistancia.setText(String.valueOf(distanciaTotal));
            lblKpiTiempoProm.setText(String.format(Locale.US, "%.1fs", tiempoPromedio));
            lblKpiSinAdjudicar.setText(String.valueOf(convocatoriasSinAdjudicar));
        });
    }

    @Override
    public void onLogSistema(String mensaje) {
        SwingUtilities.invokeLater(() -> {
            String hora = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            areaLogs.append("[" + hora + "] " + mensaje + "\n");
            areaLogs.setCaretPosition(areaLogs.getDocument().getLength());
        });
    }

    @Override
    public void onSimulacionFinalizada() {
        SwingUtilities.invokeLater(() -> {
            if (cronometroTimer != null) cronometroTimer.stop();
            lblEstadoSimulacion.setText("FINALIZADA");
            lblEstadoSimulacion.setBackground(new Color(16, 185, 129));
            btnIniciar.setEnabled(true);
            spNumRappis.setEnabled(true);
            spMinGeneracion.setEnabled(true);
            spMaxGeneracion.setEnabled(true);
            spTiempoPrep.setEnabled(true);
            spDuracion.setEnabled(true);
            btnDetener.setEnabled(false);

            JOptionPane.showMessageDialog(this,
                    "¡Simulación concluida con éxito!\n" +
                    "Todos los pedidos pendientes han sido entregados según RF-22.\n" +
                    "Revise las métricas finales y los registros FIPA en las pestañas.",
                    "Simulación Finalizada", JOptionPane.INFORMATION_MESSAGE);
        });
    }

    /**
     * =========================================================================
     * PANEL TABLERO 30x30 (RF-01, RF-18, RF-20)
     * =========================================================================
     * Dibuja el mapa de fondo, las trayectorias coloreadas de A*, los pines de clientes
     * y los motociclistas con sus identificadores.
     */
    private class TableroPanel extends JPanel {
        private BufferedImage mapaImg = null;

        public TableroPanel() {
            setPreferredSize(new Dimension(640, 640));
            setBackground(new Color(15, 23, 42));
            setBorder(BorderFactory.createLineBorder(new Color(51, 65, 85), 2, true));
            cargarImagenMapa();
        }

        private void cargarImagenMapa() {
            File[] posiblesRutas = {
                    new File("img/mapa.png"),
                    new File("mapa.png"),
                    new File("Practica04/img/mapa.png"),
                    new File("Practica04/mapa.png")
            };
            for (File f : posiblesRutas) {
                if (f.exists()) {
                    try {
                        mapaImg = ImageIO.read(f);
                        break;
                    } catch (IOException ignored) {}
                }
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

            int w = getWidth();
            int h = getHeight();

            // Dibujar fondo de imagen mapa.png
            if (mapaImg != null) {
                g2.drawImage(mapaImg, 0, 0, w, h, null);
            } else {
                g2.setColor(new Color(241, 245, 249));
                g2.fillRect(0, 0, w, h);
            }

            // =================================================================
            // ALINEACIÓN EXACTA DE COORDENADAS CON mapa.png (RF-01, RF-18):
            // La imagen mapa.png (994x1042 px) posee un marco exterior con números 1..30.
            // El tablero urbano real donde se ubican las celdas (1,1) a (30,30)
            // está acotado por:
            //   X0 = 43.0 px, X1 = 984.0 px (ancho interno = 941.0 px)
            //   Y0 = 34.0 px, Y1 = 1034.0 px (alto interno = 1000.0 px)
            // Calculamos la escala proporcional para que las rutas, clientes y
            // motociclistas se alineen exactamente sobre el asfalto de las calles.
            // =================================================================
            double scaleX = (double) w / Mapa.IMG_ORIG_W;
            double scaleY = (double) h / Mapa.IMG_ORIG_H;
            double boardX0 = Mapa.BOARD_X0 * scaleX;
            double boardY0 = Mapa.BOARD_Y0 * scaleY;
            double boardW = (Mapa.BOARD_X1 - Mapa.BOARD_X0) * scaleX;
            double boardH = (Mapa.BOARD_Y1 - Mapa.BOARD_Y0) * scaleY;
            double cellW = boardW / Mapa.TAMANIO;
            double cellH = boardH / Mapa.TAMANIO;

            // 1. Dibujar rutas activas calculadas por el Experto en Rutas (RF-20)
            for (InfoRappiVisual rappi : infoRappis.values()) {
                if (rappi.rutaActiva != null && !rappi.rutaActiva.isEmpty()) {
                    g2.setColor(new Color(rappi.color.getRed(), rappi.color.getGreen(), rappi.color.getBlue(), 180));
                    g2.setStroke(new BasicStroke(4.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    for (int i = 0; i < rappi.rutaActiva.size() - 1; i++) {
                        int[] p1 = rappi.rutaActiva.get(i);
                        int[] p2 = rappi.rutaActiva.get(i + 1);
                        int x1 = (int) (boardX0 + (p1[0] - 0.5) * cellW);
                        int y1 = (int) (boardY0 + (p1[1] - 0.5) * cellH);
                        int x2 = (int) (boardX0 + (p2[0] - 0.5) * cellW);
                        int y2 = (int) (boardY0 + (p2[1] - 0.5) * cellH);
                        g2.drawLine(x1, y1, x2, y2);
                    }
                }
            }

            // 2. Dibujar pines de Clientes con pedidos activos (RF-18, RF-19)
            for (Pedido ped : pedidosActivos.values()) {
                if (ped.getEstado() != Pedido.EstadoPedido.ENTREGADO && ped.getEstado() != Pedido.EstadoPedido.FALLIDO) {
                    int cx = (int) (boardX0 + (ped.getClienteX() - 0.5) * cellW);
                    int cy = (int) (boardY0 + (ped.getClienteY() - 0.5) * cellH);

                    // Color de pin diferenciado por estado (RF-19)
                    Color colorPin = switch (ped.getEstado()) {
                        case PENDIENTE -> new Color(148, 163, 184);
                        case EN_PREPARACION -> new Color(245, 158, 11);
                        case LISTO -> new Color(234, 179, 8);
                        case ASIGNADO -> new Color(59, 130, 246);
                        default -> Color.GRAY;
                    };

                    g2.setColor(colorPin);
                    g2.fillOval(cx - 7, cy - 7, 14, 14);
                    g2.setColor(Color.WHITE);
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.drawOval(cx - 7, cy - 7, 14, 14);

                    // Etiqueta del identificador del pedido
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
                    FontMetrics fm = g2.getFontMetrics();
                    int tw = fm.stringWidth(ped.getId());
                    g2.setColor(new Color(15, 23, 42, 200));
                    g2.fillRoundRect(cx - tw / 2 - 2, cy - 18, tw + 4, 11, 4, 4);
                    g2.setColor(Color.WHITE);
                    g2.drawString(ped.getId(), cx - tw / 2, cy - 9);
                }
            }

            // 3. Dibujar POIs fijos destacados (Pizza Hut, Little Caesars y Kiosco)
            dibujarPuntoInteres(g2, Mapa.POS_PIZZA_HUT.x, Mapa.POS_PIZZA_HUT.y, boardX0, boardY0, cellW, cellH,
                    new Color(220, 38, 38), "PIZZA HUT");
            dibujarPuntoInteres(g2, Mapa.POS_LITTLE_CAESARS.x, Mapa.POS_LITTLE_CAESARS.y, boardX0, boardY0, cellW, cellH,
                    new Color(234, 88, 12), "L. CAESARS");
            dibujarPuntoInteres(g2, Mapa.POS_KIOSCO.x, Mapa.POS_KIOSCO.y, boardX0, boardY0, cellW, cellH,
                    new Color(37, 99, 235), "KIOSCO");

            // 4. Dibujar Motociclistas en movimiento celda a celda (RF-18)
            int index = 0;
            for (InfoRappiVisual rappi : infoRappis.values()) {
                double rx = boardX0 + (rappi.x - 0.5) * cellW;
                double ry = boardY0 + (rappi.y - 0.5) * cellH;

                // Desplazamiento radial leve si varios coinciden en el Kiosco
                if (rappi.x == Mapa.POS_KIOSCO.x && rappi.y == Mapa.POS_KIOSCO.y) {
                    double offsetAngle = (index * 2 * Math.PI) / Math.max(1, infoRappis.size());
                    rx += Math.cos(offsetAngle) * (cellW * 0.35);
                    ry += Math.sin(offsetAngle) * (cellH * 0.35);
                }

                // Círculo del motociclista
                int radio = 10;
                g2.setColor(rappi.color);
                g2.fill(new Ellipse2D.Double(rx - radio, ry - radio, radio * 2, radio * 2));
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2.0f));
                g2.draw(new Ellipse2D.Double(rx - radio, ry - radio, radio * 2, radio * 2));

                // Inicial abreviada (R1, R2, etc.)
                String inicial = rappi.nombre.replace("Rappi", "R");
                g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(inicial, (int)(rx - fm.stringWidth(inicial) / 2), (int)(ry + fm.getAscent() / 2 - 2));

                // Indicador de estado: Verde si DISPONIBLE, Rojo si OCUPADO
                Color stColor = "DISPONIBLE".equals(rappi.estado) ? new Color(16, 185, 129) : new Color(239, 68, 68);
                g2.setColor(stColor);
                g2.fillOval((int)(rx + radio - 5), (int)(ry - radio), 6, 6);

                index++;
            }

            g2.dispose();
        }

        private void dibujarPuntoInteres(Graphics2D g2, int gridX, int gridY, double bx0, double by0, double cw, double ch, Color c, String tag) {
            int cx = (int) (bx0 + (gridX - 0.5) * cw);
            int cy = (int) (by0 + (gridY - 0.5) * ch);

            // Halo suave
            g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 80));
            g2.fillOval(cx - 11, cy - 11, 22, 22);

            // Círculo central
            g2.setColor(c);
            g2.fillOval(cx - 6, cy - 6, 12, 12);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawOval(cx - 6, cy - 6, 12, 12);

            // Etiqueta de texto
            g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
            FontMetrics fm = g2.getFontMetrics();
            int tw = fm.stringWidth(tag);
            g2.setColor(new Color(15, 23, 42, 220));
            g2.fillRoundRect(cx - tw / 2 - 3, cy + 9, tw + 6, 12, 4, 4);
            g2.setColor(Color.WHITE);
            g2.drawString(tag, cx - tw / 2, cy + 18);
        }
    }

    // --- RENDERIZADORES DE TABLAS ---

    /**
     * Renderizador con insignias de color para los estados de los pedidos (RF-19).
     */
    private static class RenderizadorEstadoPedidos extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected && column == 3 && value != null) {
                String st = value.toString();
                setHorizontalAlignment(SwingConstants.CENTER);
                setFont(new Font("Segoe UI", Font.BOLD, 11));
                switch (st) {
                    case "PENDIENTE" -> { setBackground(new Color(226, 232, 240)); setForeground(new Color(71, 85, 105)); }
                    case "EN_PREPARACION" -> { setBackground(new Color(254, 243, 199)); setForeground(new Color(180, 83, 9)); }
                    case "LISTO" -> { setBackground(new Color(254, 240, 138)); setForeground(new Color(161, 98, 7)); }
                    case "ASIGNADO" -> { setBackground(new Color(219, 234, 254)); setForeground(new Color(29, 78, 216)); }
                    case "ENTREGADO" -> { setBackground(new Color(209, 250, 229)); setForeground(new Color(4, 120, 87)); }
                    default -> { setBackground(Color.WHITE); setForeground(Color.BLACK); }
                }
            } else if (!isSelected) {
                setBackground(row % 2 == 0 ? Color.WHITE : new Color(248, 250, 252));
                setForeground(Color.BLACK);
                setHorizontalAlignment(SwingConstants.LEFT);
            }
            return c;
        }
    }

    /**
     * Renderizador con colores de estado binario para los motociclistas (RF-10).
     */
    private static class RenderizadorEstadoRappis extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected && column == 1 && value != null) {
                String st = value.toString();
                setHorizontalAlignment(SwingConstants.CENTER);
                setFont(new Font("Segoe UI", Font.BOLD, 11));
                if ("DISPONIBLE".equals(st)) {
                    setBackground(new Color(209, 250, 229));
                    setForeground(new Color(4, 120, 87));
                } else {
                    setBackground(new Color(254, 226, 226));
                    setForeground(new Color(185, 28, 28));
                }
            } else if (!isSelected) {
                setBackground(row % 2 == 0 ? Color.WHITE : new Color(248, 250, 252));
                setForeground(Color.BLACK);
                setHorizontalAlignment(SwingConstants.LEFT);
            }
            return c;
        }
    }

    /**
     * Renderizador por colores para mensajes del protocolo FIPA Contract Net (RF-20).
     */
    private static class RenderizadorFIPAMensajes extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected && column == 3 && value != null) {
                String perf = value.toString();
                setHorizontalAlignment(SwingConstants.CENTER);
                setFont(new Font("Segoe UI", Font.BOLD, 11));
                switch (perf) {
                    case "CFP" -> { setBackground(new Color(219, 234, 254)); setForeground(new Color(29, 78, 216)); }
                    case "PROPOSE" -> { setBackground(new Color(204, 251, 241)); setForeground(new Color(15, 118, 110)); }
                    case "REFUSE" -> { setBackground(new Color(254, 243, 199)); setForeground(new Color(180, 83, 9)); }
                    case "ACCEPT_PROPOSAL" -> { setBackground(new Color(209, 250, 229)); setForeground(new Color(4, 120, 87)); }
                    case "REJECT_PROPOSAL" -> { setBackground(new Color(254, 226, 226)); setForeground(new Color(185, 28, 28)); }
                    case "INFORM" -> { setBackground(new Color(243, 232, 255)); setForeground(new Color(126, 34, 206)); }
                    default -> { setBackground(Color.WHITE); setForeground(Color.BLACK); }
                }
            } else if (!isSelected) {
                setBackground(row % 2 == 0 ? Color.WHITE : new Color(248, 250, 252));
                setForeground(Color.BLACK);
                setHorizontalAlignment(SwingConstants.LEFT);
            }
            return c;
        }
    }

    // =========================================================================
    // MÉTODOS DE APOYO PARA CAPTURAS Y DEMOSTRACIÓN PROGRAMÁTICA
    // =========================================================================

    public void seleccionarPestana(int idx) {
        if (tabs != null && idx >= 0 && idx < tabs.getTabCount()) {
            tabs.setSelectedIndex(idx);
        }
    }

    public void setEstadoSimulacion(String texto, Color bg) {
        lblEstadoSimulacion.setText(texto);
        lblEstadoSimulacion.setBackground(bg);
    }

    public void setCronometro(String texto) {
        lblTiempoCronometro.setText(texto);
    }

    public void setMotociclistasParam(int n) {
        spNumRappis.setValue(n);
    }

    public void limpiarTodo() {
        modeloPedidos.setRowCount(0);
        modeloRappis.setRowCount(0);
        modeloMensajesFIPA.setRowCount(0);
        areaLogs.setText("");
        infoRappis.clear();
        pedidosActivos.clear();
    }

    public void capturarPantalla(File destino) throws IOException {
        destino.getParentFile().mkdirs();
        BufferedImage img = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();
        g2.setColor(getContentPane().getBackground());
        g2.fillRect(0, 0, getWidth(), getHeight());
        this.printAll(g2);
        g2.dispose();
        ImageIO.write(img, "png", destino);
    }
}
