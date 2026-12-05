package mx.ipn.escom.sma.metro4.gui;

import mx.ipn.escom.sma.metro4.config.SimConfig;
import mx.ipn.escom.sma.metro4.metrics.MetricasDesempeno;
import mx.ipn.escom.sma.metro4.metrics.RegistroMensajeACL;
import mx.ipn.escom.sma.metro4.model.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.List;
import java.util.Locale;

/**
 * Ventana principal del sistema multiagente para la simulación de la Línea 4 del Metro CDMX.
 * Integra visualización gráfica del trazado, supervisión de los 22 agentes JADE,
 * consola de protocolos FIPA-ACL, inyección de escenarios de prueba y métricas de desempeño.
 */
public class MetroSimulationGUI extends JFrame {

    private final PanelTrazadoLinea4 panelTrazado;
    private final DefaultTableModel modeloTablaTrenes;
    private final DefaultTableModel modeloTablaEstaciones;
    private final DefaultTableModel modeloTablaACL;
    private final DefaultListModel<String> modeloListaEventos;

    private JCheckBox chkOcultarReportesRutinarios;
    private JLabel lblKpiDespachados;
    private JLabel lblKpiIntervaloDespacho;
    private JLabel lblKpiSeparacionMin;
    private JLabel lblKpiDetencionesSeg;
    private JLabel lblKpiIncidentesResueltos;
    private JLabel lblKpiRetrasoTotal;
    private JLabel lblKpiRecuperacionProm;
    private JLabel lblKpiMensajesACL;

    public MetroSimulationGUI() {
        super("ESCOM IPN - Sistemas Multiagentes | Práctica 06 / Actividad 3.2: Simulación Línea 4 Metro CDMX (Java/JADE)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1340, 860);
        setMinimumSize(new Dimension(1180, 760));
        setLocationRelativeTo(null);

        this.panelTrazado = new PanelTrazadoLinea4();
        this.modeloListaEventos = new DefaultListModel<>();

        this.modeloTablaTrenes = new DefaultTableModel(new String[]{
            "Agente Tren", "Posición (km)", "Sentido", "Estado Operativo", "Velocidad (km/h)",
            "Estación Actual", "Siguiente Est.", "Tren Precedente", "Separación (km)",
            "Lluvia (18km/h)", "Seguridad", "Incidente", "Vueltas", "Retraso (s)", "Detalle / Condición"
        }, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        this.modeloTablaEstaciones = new DefaultTableModel(new String[]{
            "Orden", "Agente Estación", "Nombre Estación", "Ubicación (km)", "Dist. Anterior (m)",
            "Estado General", "Incidentes Vía SUR", "Incidentes Vía NORTE", "Incidentes Resueltos"
        }, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        this.modeloTablaACL = new DefaultTableModel(new String[]{
            "t_sim (s)", "Performativa FIPA", "Emisor (AID)", "Receptor (AID)",
            "Protocolo", "Conversation-ID", "Tipo Mensaje", "Seq", "Contenido FIPA-ACL"
        }, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        construirInterfaz();

        // Timer de refresco visual (10 FPS)
        Timer uiTimer = new Timer(100, e -> actualizarVista());
        uiTimer.start();
    }

    private void construirInterfaz() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(8, 8, 8, 8));
        root.setBackground(new Color(15, 23, 42));

        // Barra superior de controles globales y escenarios rápidos
        root.add(crearBarraControlesSuperiores(), BorderLayout.NORTH);

        // Pestañas principales
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("SansSerif", Font.BOLD, 12));

        tabs.addTab("1. Mapa Operativo en Tiempo Real (Línea 4)", crearTabMapaOperativo());
        tabs.addTab("2. Estado Interno de Agentes (10 Trenes y 10 Estaciones)", crearTabEstadoAgentes());
        tabs.addTab("3. Monitor de Protocolos FIPA-ACL (Sniffer)", crearTabMonitorACL());
        tabs.addTab("4. Métricas de Desempeño y Decisiones de Ingeniería (Rúbrica)", crearTabMetricasYRubrica());

        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel crearBarraControlesSuperiores() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        bar.setBackground(new Color(30, 41, 59));
        bar.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(42, 183, 202), 1),
            new EmptyBorder(4, 8, 4, 8)
        ));

        JButton btnPausa = new JButton("Pausar / Reanudar");
        btnPausa.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnPausa.addActionListener(e -> {
            boolean nuevo = !SimConfig.isSimulacionPausada();
            SimConfig.setSimulacionPausada(nuevo);
            btnPausa.setText(nuevo ? "Reanudar Simulación" : "Pausar Simulación");
        });
        bar.add(btnPausa);

        bar.add(crearEtiquetaBlanca("Escala Temporal:"));
        JComboBox<String> cmbEscala = new JComboBox<>(new String[]{"1x (Tiempo Real)", "5x", "10x (Recomendado)", "20x (Rápido)", "30x (Turbo)"});
        cmbEscala.setSelectedIndex(2);
        cmbEscala.addActionListener(e -> {
            int idx = cmbEscala.getSelectedIndex();
            double[] factores = {1.0, 5.0, 10.0, 20.0, 30.0};
            SimConfig.setFactorAceleracion(factores[idx]);
        });
        bar.add(cmbEscala);

        JCheckBox chkGhost = new JCheckBox("Ghost Estocástico Activo", SimConfig.isGhostActivo());
        chkGhost.setForeground(Color.WHITE);
        chkGhost.setOpaque(false);
        chkGhost.addActionListener(e -> SimConfig.setGhostActivo(chkGhost.isSelected()));
        bar.add(chkGhost);

        JCheckBox chkReintegrar = new JCheckBox("Reintegrar al Depósito al volver a M. Carrera", SimConfig.isReintegrarAlDepositoEnMartinCarrera());
        chkReintegrar.setForeground(Color.WHITE);
        chkReintegrar.setOpaque(false);
        chkReintegrar.addActionListener(e -> SimConfig.setReintegrarAlDepositoEnMartinCarrera(chkReintegrar.isSelected()));
        bar.add(chkReintegrar);

        bar.add(crearEtiquetaBlanca("Pérdida Simulada ACL:"));
        JComboBox<String> cmbPerdidaACL = new JComboBox<>(new String[]{"0% (Red Ideal)", "5% (Probar Retransmisión)", "15% (Red Ruidosa)"});
        cmbPerdidaACL.addActionListener(e -> {
            int idx = cmbPerdidaACL.getSelectedIndex();
            double[] probs = {0.0, 0.05, 0.15};
            SimConfig.setProbabilidadPerdidaMensajesACL(probs[idx]);
        });
        bar.add(cmbPerdidaACL);

        return bar;
    }

    private JPanel crearTabMapaOperativo() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setOpaque(false);

        panel.add(panelTrazado, BorderLayout.CENTER);

        // Panel inferior dividido en: Panel de Inyección de Incidentes/Escenarios (Izquierda) y Bitácora Operativa (Derecha)
        JPanel bottom = new JPanel(new GridLayout(1, 2, 10, 0));
        bottom.setOpaque(false);
        bottom.setPreferredSize(new Dimension(1200, 235));

        bottom.add(crearPanelControlIncidentesYEscenarios());
        bottom.add(crearPanelBitacoraOperativa());

        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel crearPanelControlIncidentesYEscenarios() {
        JPanel p = new JPanel(new BorderLayout(6, 6));
        p.setBackground(new Color(30, 41, 59));
        TitledBorder tb = BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new Color(56, 189, 248)),
            "Panel del Agente Ghost y Escenarios de Prueba (Secciones 5.3 y 6)"
        );
        tb.setTitleColor(new Color(56, 189, 248));
        tb.setTitleFont(new Font("SansSerif", Font.BOLD, 12));
        p.setBorder(tb);

        JPanel form = new JPanel(new GridLayout(4, 1, 4, 4));
        form.setOpaque(false);
        form.setBorder(new EmptyBorder(4, 8, 4, 8));

        // Fila 1: Controles de Lluvia
        JPanel filaLluvia = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        filaLluvia.setOpaque(false);
        filaLluvia.add(crearEtiquetaBlanca("Perturbación Global (Lluvia):"));
        JButton btnLluviaOn = new JButton("Iniciar Lluvia (Marcha Lenta 18 km/h)");
        btnLluviaOn.addActionListener(e -> MetricasDesempeno.getInstance().encolarComandoPrueba("LLUVIA_ON"));
        JButton btnLluviaOff = new JButton("Detener Lluvia");
        btnLluviaOff.addActionListener(e -> MetricasDesempeno.getInstance().encolarComandoPrueba("LLUVIA_OFF"));
        filaLluvia.add(btnLluviaOn);
        filaLluvia.add(btnLluviaOff);
        form.add(filaLluvia);

        // Fila 2: Selección de Estación y Sentido para Incidente Puntual
        JPanel filaSel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        filaSel.setOpaque(false);
        filaSel.add(crearEtiquetaBlanca("Estación:"));
        String[] nombresEst = new String[Linea4Mapa.ESTACIONES.size()];
        for (int i = 0; i < Linea4Mapa.ESTACIONES.size(); i++) {
            EstacionInfo info = Linea4Mapa.ESTACIONES.get(i);
            nombresEst[i] = info.getOrden() + ". " + info.getNombre() + " (" + info.getKmAcumulado() + " km)";
        }
        JComboBox<String> cmbEstacion = new JComboBox<>(nombresEst);
        cmbEstacion.setSelectedIndex(4); // Canal del Norte por defecto
        filaSel.add(cmbEstacion);

        filaSel.add(crearEtiquetaBlanca("Sentido:"));
        JComboBox<String> cmbSentido = new JComboBox<>(new String[]{"SUR", "NORTE"});
        filaSel.add(cmbSentido);
        form.add(filaSel);

        // Fila 3: Botones de disparo de Caída de Objeto y Caída de Persona
        JPanel filaBotonesInc = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        filaBotonesInc.setOpaque(false);
        JButton btnObjeto = new JButton("Generar Caída de Objeto (45s)");
        btnObjeto.addActionListener(e -> {
            int estIdx = cmbEstacion.getSelectedIndex();
            String sent = (String) cmbSentido.getSelectedItem();
            MetricasDesempeno.getInstance().encolarComandoPrueba("INCIDENTE:CAIDA_OBJETO:" + estIdx + ":" + sent + ":45.0");
        });
        JButton btnPersona = new JButton("Generar Caída de Persona a Vías (75s)");
        btnPersona.addActionListener(e -> {
            int estIdx = cmbEstacion.getSelectedIndex();
            String sent = (String) cmbSentido.getSelectedItem();
            MetricasDesempeno.getInstance().encolarComandoPrueba("INCIDENTE:CAIDA_PERSONA:" + estIdx + ":" + sent + ":75.0");
        });
        filaBotonesInc.add(btnObjeto);
        filaBotonesInc.add(btnPersona);
        form.add(filaBotonesInc);

        // Fila 4: Prueba de Eventos Simultáneos (Sección 5.3 viñeta 4)
        JPanel filaSim = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        filaSim.setOpaque(false);
        JButton btnSimultaneos = new JButton("Probar Eventos Simultáneos (Objeto 35s + Persona 75s + Lluvia en misma Estación)");
        btnSimultaneos.setBackground(new Color(185, 28, 28));
        btnSimultaneos.setForeground(Color.WHITE);
        btnSimultaneos.addActionListener(e -> {
            int estIdx = cmbEstacion.getSelectedIndex();
            String sent = (String) cmbSentido.getSelectedItem();
            MetricasDesempeno.getInstance().encolarComandoPrueba("SIMULTANEOS_PRUEBA:" + estIdx + ":" + sent);
        });
        filaSim.add(btnSimultaneos);
        form.add(filaSim);

        p.add(form, BorderLayout.CENTER);
        return p;
    }

    private JPanel crearPanelBitacoraOperativa() {
        JPanel p = new JPanel(new BorderLayout(4, 4));
        p.setBackground(new Color(30, 41, 59));
        TitledBorder tb = BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new Color(74, 222, 128)),
            "Bitácora Operativa del Puesto de Control (PC), Estaciones y Ghost"
        );
        tb.setTitleColor(new Color(74, 222, 128));
        tb.setTitleFont(new Font("SansSerif", Font.BOLD, 12));
        p.setBorder(tb);

        JList<String> lista = new JList<>(modeloListaEventos);
        lista.setBackground(new Color(15, 23, 42));
        lista.setForeground(new Color(226, 232, 240));
        lista.setFont(new Font("Monospaced", Font.PLAIN, 11));
        p.add(new JScrollPane(lista), BorderLayout.CENTER);
        return p;
    }

    private JPanel crearTabEstadoAgentes() {
        JPanel panel = new JPanel(new GridLayout(2, 1, 8, 8));
        panel.setBackground(new Color(15, 23, 42));
        panel.setBorder(new EmptyBorder(6, 6, 6, 6));

        JTable tablaTrenes = new JTable(modeloTablaTrenes);
        tablaTrenes.setRowHeight(23);
        tablaTrenes.setFont(new Font("SansSerif", Font.PLAIN, 11));
        tablaTrenes.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 11));
        JScrollPane spTrenes = new JScrollPane(tablaTrenes);
        spTrenes.setBorder(BorderFactory.createTitledBorder("Estado Interno y Telemetría de los 10 Agentes Tren (Tren-01 a Tren-10)"));

        JTable tablaEstaciones = new JTable(modeloTablaEstaciones);
        tablaEstaciones.setRowHeight(23);
        tablaEstaciones.setFont(new Font("SansSerif", Font.PLAIN, 11));
        tablaEstaciones.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 11));
        JScrollPane spEstaciones = new JScrollPane(tablaEstaciones);
        spEstaciones.setBorder(BorderFactory.createTitledBorder("Estado Local y Gestión de Incidentes de los 10 Agentes Estación (Martín Carrera a Santa Anita)"));

        panel.add(spTrenes);
        panel.add(spEstaciones);
        return panel;
    }

    private JPanel crearTabMonitorACL() {
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        panel.setBorder(new EmptyBorder(6, 6, 6, 6));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
        chkOcultarReportesRutinarios = new JCheckBox(
            "Mostrar solo órdenes operativas, eventos e interacciones de control (ocultar REPORTE_POSICION periódico)",
            true
        );
        top.add(chkOcultarReportesRutinarios);
        panel.add(top, BorderLayout.NORTH);

        JTable tablaACL = new JTable(modeloTablaACL);
        tablaACL.setRowHeight(22);
        tablaACL.setFont(new Font("Monospaced", Font.PLAIN, 11));
        tablaACL.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 11));
        panel.add(new JScrollPane(tablaACL), BorderLayout.CENTER);
        return panel;
    }

    private JPanel crearTabMetricasYRubrica() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(new EmptyBorder(8, 8, 8, 8));
        panel.setBackground(new Color(15, 23, 42));

        // Panel superior de tarjetas KPI (Sección 5.4 y 6.7)
        JPanel kpiGrid = new JPanel(new GridLayout(2, 4, 10, 10));
        kpiGrid.setOpaque(false);

        lblKpiDespachados = crearTarjetaKPI(kpiGrid, "Trenes Despachados / En Cola", "0 / 10");
        lblKpiIntervaloDespacho = crearTarjetaKPI(kpiGrid, "Intervalo Prom. Despacho", "0.0 s");
        lblKpiSeparacionMin = crearTarjetaKPI(kpiGrid, "Separación Mín. Observada", "9.30 km (Ref >=0.50)");
        lblKpiDetencionesSeg = crearTarjetaKPI(kpiGrid, "Acciones Control Separación", "0 altos / 0 prev.");
        lblKpiIncidentesResueltos = crearTarjetaKPI(kpiGrid, "Incidentes (Resueltos / Eventos)", "0 resueltos");
        lblKpiRetrasoTotal = crearTarjetaKPI(kpiGrid, "Retraso Acumulado Sistema", "0.0 s");
        lblKpiRecuperacionProm = crearTarjetaKPI(kpiGrid, "Tiempo Prom. Recuperación", "0.0 s");
        lblKpiMensajesACL = crearTarjetaKPI(kpiGrid, "Protocolo FIPA-ACL (Env/ACK/Retx)", "0 / 0 / 0");

        JPanel northWrapper = new JPanel(new BorderLayout(6, 6));
        northWrapper.setOpaque(false);
        northWrapper.add(kpiGrid, BorderLayout.CENTER);

        JPanel exportBar = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        exportBar.setOpaque(false);
        JButton btnExportar = new JButton("Exportar Reporte de Métricas y Bitácora FIPA-ACL (.txt)");
        btnExportar.addActionListener(e -> exportarReporteMetricas());
        exportBar.add(btnExportar);
        northWrapper.add(exportBar, BorderLayout.SOUTH);

        panel.add(northWrapper, BorderLayout.NORTH);
        panel.add(new PanelDecisionesRubrica(), BorderLayout.CENTER);
        return panel;
    }

    private JLabel crearTarjetaKPI(JPanel contenedor, String titulo, String valorInicial) {
        JPanel card = new JPanel(new BorderLayout(4, 4));
        card.setBackground(new Color(30, 41, 59));
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(56, 189, 248), 1),
            new EmptyBorder(8, 12, 8, 12)
        ));
        JLabel lblTit = new JLabel(titulo);
        lblTit.setFont(new Font("SansSerif", Font.PLAIN, 11));
        lblTit.setForeground(new Color(148, 163, 184));
        JLabel lblVal = new JLabel(valorInicial);
        lblVal.setFont(new Font("Monospaced", Font.BOLD, 15));
        lblVal.setForeground(Color.WHITE);
        card.add(lblTit, BorderLayout.NORTH);
        card.add(lblVal, BorderLayout.CENTER);
        contenedor.add(card);
        return lblVal;
    }

    private JLabel crearEtiquetaBlanca(String texto) {
        JLabel l = new JLabel(texto);
        l.setForeground(Color.WHITE);
        l.setFont(new Font("SansSerif", Font.BOLD, 11));
        return l;
    }

    private void actualizarVista() {
        panelTrazado.avanzarAnimacion();
        MetricasDesempeno met = MetricasDesempeno.getInstance();

        // 1. Actualizar bitácora operativa
        List<String> eventos = met.getBitacoraEventosOperativos();
        modeloListaEventos.clear();
        int maxEv = Math.min(60, eventos.size());
        for (int i = 0; i < maxEv; i++) {
            modeloListaEventos.addElement(eventos.get(i));
        }

        // 2. Actualizar tabla de trenes
        List<TelemetriaTren> trenes = met.getListaTelemetriaTrenesOrdenada();
        modeloTablaTrenes.setRowCount(0);
        for (TelemetriaTren t : trenes) {
            String estAct = Linea4Mapa.getEstacion(t.getEstacionActualIdx()).getNombre();
            String estSig = Linea4Mapa.getEstacion(t.getEstacionSiguienteIdx()).getNombre();
            String distStr = t.getDistanciaPrecedenteKm() > 50.0
                    ? "Vía libre"
                    : String.format(Locale.US, "%.2f km", t.getDistanciaPrecedenteKm());
            modeloTablaTrenes.addRow(new Object[]{
                t.getNombreAgente(),
                String.format(Locale.US, "%.2f km", t.getPosicionKm()),
                t.getSentido().name(),
                t.getEstado().getEtiqueta(),
                String.format(Locale.US, "%.1f", t.getVelocidadActualKmh()),
                estAct,
                estSig,
                t.getTrenPrecedenteId(),
                distStr,
                t.isMarchaLentaLluvia() ? "SÍ (18 km/h)" : "No",
                t.isBloqueadoPorSeguridad() ? "RETENIDO" : (t.isMarchaPreventivaProximidad() ? "PREVENTIVA" : "OK"),
                t.isBloqueadoPorIncidente() ? "SUSPENDIDO" : "OK",
                t.getRecorridosCompletados(),
                String.format(Locale.US, "%.0f s", t.getTiempoRetrasoAcumuladoSeg()),
                t.getMotivoRetencion()
            });
        }

        // 3. Actualizar tabla de estaciones
        List<EstadoEstacionSnapshot> estaciones = met.getListaEstadosEstaciones();
        modeloTablaEstaciones.setRowCount(0);
        for (EstadoEstacionSnapshot s : estaciones) {
            EstacionInfo info = Linea4Mapa.getEstacion(s.getIndice());
            String incSur = s.getIncidentesSur().isEmpty() ? "Ninguno (Vía Libre)" : s.getIncidentesSur().toString();
            String incNorte = s.getIncidentesNorte().isEmpty() ? "Ninguno (Vía Libre)" : s.getIncidentesNorte().toString();
            modeloTablaEstaciones.addRow(new Object[]{
                info.getOrden(),
                s.getNombreAgente(),
                s.getNombreEstacion(),
                String.format(Locale.US, "%.1f km", s.getKm()),
                info.getDistanciaAnteriorM() == 0 ? "—" : (info.getDistanciaAnteriorM() + " m"),
                s.getEstadoTexto(),
                incSur,
                incNorte,
                s.getTotalIncidentesResueltos()
            });
        }

        // 4. Actualizar tabla FIPA-ACL
        boolean ocultarRutinarios = chkOcultarReportesRutinarios != null && chkOcultarReportesRutinarios.isSelected();
        List<RegistroMensajeACL> historialACL = met.getHistorialMensajesACL();
        modeloTablaACL.setRowCount(0);
        int mostrados = 0;
        for (RegistroMensajeACL reg : historialACL) {
            if (ocultarRutinarios && reg.isEsReporteRutinario()) {
                continue;
            }
            modeloTablaACL.addRow(new Object[]{
                String.format(Locale.US, "%.1f", reg.getTiempoSimulacion()),
                reg.getPerformativa(),
                reg.getEmisor(),
                reg.getReceptor(),
                reg.getProtocolo(),
                reg.getConversationId(),
                reg.getTipoMensaje(),
                reg.getSeqId(),
                reg.getContenidoResumen()
            });
            mostrados++;
            if (mostrados >= 120) break;
        }

        // 5. Actualizar KPIs
        int enCola = met.getColaDepositoMartinCarrera().size();
        lblKpiDespachados.setText(met.getTrenesDespachadosTotal() + " desp. / " + enCola + " en depósito");
        lblKpiIntervaloDespacho.setText(String.format(Locale.US, "%.1f s", met.getIntervaloPromedioDespachoSeg()));
        lblKpiSeparacionMin.setText(String.format(Locale.US, "%.2f km (Mín: 0.50 km)", met.getSeparacionMinimaObservadaKm()));
        lblKpiDetencionesSeg.setText(met.getDetencionesPorSeguridad() + " altos / " + met.getReduccionesPreventivasVelocidad() + " prev.");
        lblKpiIncidentesResueltos.setText(String.format("%d resueltos (L:%d, P:%d, O:%d)",
                met.getIncidentesResueltos(), met.getEventosLluviaGenerados(),
                met.getIncidentesCaidaPersona(), met.getIncidentesCaidaObjeto()));
        lblKpiRetrasoTotal.setText(String.format(Locale.US, "%.0f s", met.getRetrasoTotalSistemaSeg()));
        lblKpiRecuperacionProm.setText(String.format(Locale.US, "%.1f s", met.getTiempoPromedioRecuperacionSeg()));
        lblKpiMensajesACL.setText(String.format("%d / %d ACK / %d Retx",
                met.getMensajesEnviadosTotal(), met.getConfirmacionesRecibidas(), met.getMensajesRetransmitidos()));
    }

    private void exportarReporteMetricas() {
        try {
            File out = new File("Reporte_Metricas_Linea4_JADE.txt");
            MetricasDesempeno met = MetricasDesempeno.getInstance();
            try (PrintWriter pw = new PrintWriter(new FileWriter(out))) {
                pw.println("=========================================================================");
                pw.println("REPORTE DE DESEMPEÑO Y BITÁCORA OPERATIVA - LÍNEA 4 METRO CDMX (JAVA/JADE)");
                pw.println("=========================================================================");
                pw.printf(Locale.US, "Tiempo de simulación alcanzado: %.1f s (%s)%n", met.getRelojSimulacionSeg(), met.getRelojFormateado());
                pw.printf(Locale.US, "Trenes despachados desde Martín Carrera: %d%n", met.getTrenesDespachadosTotal());
                pw.printf(Locale.US, "Intervalo promedio de despacho: %.2f s%n", met.getIntervaloPromedioDespachoSeg());
                pw.printf(Locale.US, "Separación mínima observada entre trenes: %.3f km (Referencia: 0.500 km)%n", met.getSeparacionMinimaObservadaKm());
                pw.printf(Locale.US, "Detenciones por margen de seguridad: %d | Reducciones preventivas: %d%n",
                        met.getDetencionesPorSeguridad(), met.getReduccionesPreventivasVelocidad());
                pw.printf(Locale.US, "Eventos generados por Ghost -> Lluvia: %d | Caída Persona: %d | Caída Objeto: %d%n",
                        met.getEventosLluviaGenerados(), met.getIncidentesCaidaPersona(), met.getIncidentesCaidaObjeto());
                pw.printf(Locale.US, "Incidentes puntuales resueltos por Estaciones: %d%n", met.getIncidentesResueltos());
                pw.printf(Locale.US, "Tiempo promedio de recuperación del servicio: %.2f s%n", met.getTiempoPromedioRecuperacionSeg());
                pw.printf(Locale.US, "Inversiones de vía y sentido completadas: %d%n", met.getInversionesSentidoCompletadas());
                pw.printf(Locale.US, "Mensajes FIPA-ACL enviados: %d | Confirmaciones (CONFIRM): %d | Retransmisiones: %d%n",
                        met.getMensajesEnviadosTotal(), met.getConfirmacionesRecibidas(), met.getMensajesRetransmitidos());
                pw.println("\n--- ÚLTIMOS EVENTOS OPERATIVOS ---");
                for (String ev : met.getBitacoraEventosOperativos()) {
                    pw.println(ev);
                }
            }
            JOptionPane.showMessageDialog(this,
                "Reporte exportado exitosamente en:\n" + out.getAbsolutePath(),
                "Reporte Exportado", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                "Error al exportar reporte: " + ex.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
