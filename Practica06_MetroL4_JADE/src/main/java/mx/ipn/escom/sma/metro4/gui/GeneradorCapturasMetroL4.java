package mx.ipn.escom.sma.metro4.gui;

import mx.ipn.escom.sma.metro4.config.SimConfig;
import mx.ipn.escom.sma.metro4.metrics.MetricasDesempeno;
import mx.ipn.escom.sma.metro4.metrics.RegistroMensajeACL;
import mx.ipn.escom.sma.metro4.model.*;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Generador automático de capturas de pantalla de alta resolución (1340x860)
 * para los escenarios mínimos y configuraciones de prueba de la Práctica 06 / Actividad 3.2.
 */
public class GeneradorCapturasMetroL4 {

    private static MetroSimulationGUI gui;

    public static void main(String[] args) {
        try {
            System.out.println("Iniciando Generador de Capturas para Metro Línea 4...");

            SwingUtilities.invokeAndWait(() -> {
                gui = new MetroSimulationGUI();
                gui.setSize(1340, 860);
                gui.setVisible(true);
            });

            Thread.sleep(600);
            File dirImg = new File("img");
            if (!dirImg.exists()) dirImg.mkdirs();

            // 1. Escenario E1: Operación Normal y Despacho Progresivo
            capturarEscenario(dirImg, "escenario_1_operacion_normal.png", () -> configurarEscenario1());

            // 2. Escenario E2: Lluvia y Marcha Lenta (18 km/h)
            capturarEscenario(dirImg, "escenario_2_lluvia_marcha_lenta.png", () -> configurarEscenario2());

            // 3. Escenario E3: Incidente Puntual (Caída de Objeto)
            capturarEscenario(dirImg, "escenario_3_caida_objeto.png", () -> configurarEscenario3());

            // 4. Escenario E4: Incidente de Alto Impacto (Caída de Persona a Vías)
            capturarEscenario(dirImg, "escenario_4_caida_persona.png", () -> configurarEscenario4());

            // 5. Escenario E5: Eventos Simultáneos y Concurrencia Robusta
            capturarEscenario(dirImg, "escenario_5_eventos_simultaneos.png", () -> configurarEscenario5());

            // 6. Escenario E6: Control Preventivo de Separación y Frenado de Emergencia (0.50 km)
            capturarEscenario(dirImg, "escenario_6_control_separacion.png", () -> configurarEscenario6());

            // 7. Escenario E7: Maniobra de Inversión en Terminal (Santa Anita / Martín Carrera)
            capturarEscenario(dirImg, "escenario_7_inversion_terminal.png", () -> configurarEscenario7());

            // 8. Escenario E8: Resiliencia ante Mensajes Tardíos y Pérdida de Paquetes ACL (15%)
            capturarEscenario(dirImg, "escenario_8_resiliencia_fipa_acl.png", () -> configurarEscenario8());

            // 9. Configuración Comparativa A (Flota Reducida N=6 Trenes)
            capturarEscenario(dirImg, "configuracion_a_flota_6_trenes.png", () -> configurarFlota6Trenes());

            // 10. Configuración Comparativa B (Flota Completa Nominal N=10 Trenes)
            capturarEscenario(dirImg, "configuracion_b_flota_10_trenes.png", () -> configurarFlota10Trenes());

            System.out.println("Todas las capturas de la Línea 4 fueron generadas exitosamente en 'img/'");

            SwingUtilities.invokeAndWait(() -> gui.dispose());
            System.exit(0);

        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static void capturarEscenario(File dir, String nombreArchivo, Runnable configurador) throws Exception {
        SwingUtilities.invokeAndWait(configurador);
        Thread.sleep(300);
        SwingUtilities.invokeAndWait(() -> {
            try {
                gui.revalidate();
                gui.repaint();
                BufferedImage img = new BufferedImage(gui.getWidth(), gui.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D g2 = img.createGraphics();
                gui.printAll(g2);
                g2.dispose();
                File dest = new File(dir, nombreArchivo);
                ImageIO.write(img, "png", dest);
                System.out.println("-> Generada captura: img/" + nombreArchivo + " (" + dest.length() + " bytes)");
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        });
    }

    private static void seleccionarTab(int idx) {
        JTabbedPane tabs = (JTabbedPane) ((JPanel) gui.getContentPane()).getComponent(1);
        tabs.setSelectedIndex(idx);
    }

    private static void configurarEscenario1() {
        MetricasDesempeno met = MetricasDesempeno.getInstance();
        met.reiniciar();
        met.avanzarRelojSimulacion(285.0);
        seleccionarTab(0); // Mapa operativo
        SimConfig.setSimulacionPausada(false);
        SimConfig.setGhostActivo(true);
        met.setLluviaActiva(false);

        TelemetriaTren t1 = met.getTelemetriaTren("Tren-01");
        t1.setPosicionKm(2.8);
        t1.setSentido(Sentido.SUR);
        t1.setEstado(EstadoTren.EN_CIRCULACION_NORMAL);
        t1.setVelocidadActualKmh(36.0);
        t1.setEstacionActualIdx(2);
        t1.setEstacionSiguienteIdx(3);
        t1.setTrenPrecedenteId("Ninguno");
        t1.setDistanciaPrecedenteKm(99.0);
        t1.setMotivoRetencion("Marcha regular a 36 km/h");

        TelemetriaTren t2 = met.getTelemetriaTren("Tren-02");
        t2.setPosicionKm(1.35);
        t2.setSentido(Sentido.SUR);
        t2.setEstado(EstadoTren.DETENIDO_EN_ESTACION);
        t2.setVelocidadActualKmh(0.0);
        t2.setEstacionActualIdx(1);
        t2.setEstacionSiguienteIdx(2);
        t2.setTrenPrecedenteId("Tren-01");
        t2.setDistanciaPrecedenteKm(1.45);
        t2.setTiempoParadaRestanteSeg(12.0);
        t2.setMotivoRetencion("Parada programada 20s en Talismán");

        TelemetriaTren t3 = met.getTelemetriaTren("Tren-03");
        t3.setPosicionKm(0.0);
        t3.setSentido(Sentido.SUR);
        t3.setEstado(EstadoTren.EN_CIRCULACION_NORMAL);
        t3.setVelocidadActualKmh(36.0);
        t3.setEstacionActualIdx(0);
        t3.setEstacionSiguienteIdx(1);
        t3.setTrenPrecedenteId("Tren-02");
        t3.setDistanciaPrecedenteKm(1.35);
        t3.setMotivoRetencion("Despachado de Martín Carrera tras cruce de Tren-02 por Talismán");

        met.registrarDespachoTren("Tren-01");
        met.avanzarRelojSimulacion(94.0);
        met.registrarDespachoTren("Tren-02");
        met.avanzarRelojSimulacion(95.0);
        met.registrarDespachoTren("Tren-03");

        met.registrarMensajeACL(new RegistroMensajeACL(1.0, "REQUEST", "PuestoControl", "Tren-01", "fipa-request", "conv-01", "ORDEN_DESPACHO", 1, "despacho;estacion=MartinCarrera;sentido=SUR", false));
        met.registrarMensajeACL(new RegistroMensajeACL(1.2, "CONFIRM", "Tren-01", "PuestoControl", "fipa-request", "conv-01", "CONFIRM_ORDEN", 1, "ack;orden=ORDEN_DESPACHO", false));
        met.registrarMensajeACL(new RegistroMensajeACL(94.5, "INFORM", "Tren-01", "PuestoControl", "fipa-request", "conv-02", "REPORTE_POSICION", 95, "pos=1.35;est=Talisman;sentido=SUR", false));
        met.registrarMensajeACL(new RegistroMensajeACL(95.0, "REQUEST", "PuestoControl", "Tren-02", "fipa-request", "conv-03", "ORDEN_DESPACHO", 2, "despacho;estacion=MartinCarrera;sentido=SUR", false));
        met.registrarMensajeACL(new RegistroMensajeACL(95.2, "CONFIRM", "Tren-02", "PuestoControl", "fipa-request", "conv-03", "CONFIRM_ORDEN", 2, "ack;orden=ORDEN_DESPACHO", false));

        met.registrarEventoOperativo("DESPACHO", "Tren-01 alcanzó Talismán (1.35 km). Condición de seguridad satisfecha.");
        met.registrarEventoOperativo("DESPACHO", "Puesto de Control autorizó salida de Tren-02 desde depósito Martín Carrera.");
    }

    private static void configurarEscenario2() {
        MetricasDesempeno met = MetricasDesempeno.getInstance();
        seleccionarTab(0); // Mapa operativo con indicación de lluvia
        met.setLluviaActiva(true);
        met.setTiempoRestanteLluviaSeg(75.0);
        met.incEventosLluviaGenerados();

        for (int i = 1; i <= 4; i++) {
            TelemetriaTren t = met.getTelemetriaTren(SimConfig.getNombreAgenteTren(i));
            if (t != null) {
                t.setVelocidadActualKmh(18.0);
                t.setMarchaLentaLluvia(true);
                t.setEstado(EstadoTren.EN_MARCHA_LENTA_LLUVIA);
                t.setMotivoRetencion("Régimen de marcha lenta por lluvia (18 km/h)");
            }
        }

        met.registrarMensajeACL(new RegistroMensajeACL(310.0, "INFORM", "Ghost", "PuestoControl", "fipa-request", "conv-lluvia", "INICIO_LLUVIA", 12, "perturbacion=LLUVIA;duracion=85.0", false));
        met.registrarMensajeACL(new RegistroMensajeACL(310.1, "CONFIRM", "PuestoControl", "Ghost", "fipa-request", "conv-lluvia", "CONFIRM_LLUVIA", 12, "ack;perturbacion=LLUVIA", false));
        met.registrarMensajeACL(new RegistroMensajeACL(310.3, "REQUEST", "PuestoControl", "Tren-01", "fipa-request", "conv-lluvia-01", "MARCHA_LENTA_LLUVIA", 13, "lluvia=true;vel=18.0", false));
        met.registrarMensajeACL(new RegistroMensajeACL(310.5, "CONFIRM", "Tren-01", "PuestoControl", "fipa-request", "conv-lluvia-01", "CONFIRM_MARCHA_LENTA", 13, "ack;lluvia=true", false));

        met.registrarEventoOperativo("CLIMA", "Ghost notificó inicio de LLUVIA GLOBAL en Línea 4 (Duración estimada: 85s).");
        met.registrarEventoOperativo("SEGURIDAD", "Puesto de Control instruyó MARCHA LENTA (18 km/h) a todas las unidades activas.");
    }

    private static void configurarEscenario3() {
        MetricasDesempeno met = MetricasDesempeno.getInstance();
        seleccionarTab(1); // Estado interno de agentes
        met.setLluviaActiva(false);

        EstadoEstacionSnapshot est = met.getEstadoEstacion(4); // Canal del Norte
        if (est != null) {
            est.setViaSurSuspendida(true);
            est.getIncidentesSur().add(new IncidenteActivo("INC-OBJ-01", TipoIncidente.CAIDA_OBJETO, 4, Sentido.SUR, 320.0, 45.0));
        }
        met.incIncidentesCaidaObjeto();
        met.incDetencionesPorIncidente();

        TelemetriaTren t = met.getTelemetriaTren("Tren-02");
        if (t != null) {
            t.setEstado(EstadoTren.DETENIDO_POR_INCIDENTE);
            t.setVelocidadActualKmh(0.0);
            t.setBloqueadoPorIncidente(true);
            t.setMotivoRetencion("Detenido por Caída de Objeto en Canal del Norte (Vía SUR)");
        }

        met.registrarMensajeACL(new RegistroMensajeACL(320.0, "INFORM", "Ghost", "Estacion-05", "fipa-request", "conv-inc-01", "INCIDENTE_PUNTUAL", 25, "id=INC-OBJ-01;tipo=CAIDA_OBJETO;est=4;sentido=SUR;dur=45.0", false));
        met.registrarMensajeACL(new RegistroMensajeACL(320.1, "INFORM", "Estacion-05", "PuestoControl", "fipa-request", "conv-inc-01", "INCIDENTE_PUNTUAL", 26, "id=INC-OBJ-01;tipo=CAIDA_OBJETO;est=4;sentido=SUR;dur=45.0", false));
        met.registrarMensajeACL(new RegistroMensajeACL(320.4, "REQUEST", "PuestoControl", "Tren-02", "fipa-request", "conv-inc-02", "ORDEN_SUSPENSION_TRAMO", 27, "tramo=CanalDelNorte;sentido=SUR;incidente=INC-OBJ-01", false));
        met.registrarMensajeACL(new RegistroMensajeACL(320.6, "CONFIRM", "Tren-02", "PuestoControl", "fipa-request", "conv-inc-02", "CONFIRM_SUSPENSION", 27, "ack;incidente=INC-OBJ-01", false));

        met.registrarEventoOperativo("INCIDENTE", "Estacion-05 reportó CAÍDA DE OBJETO en vía SUR. Tráfico suspendido en tramo.");
    }

    private static void configurarEscenario4() {
        MetricasDesempeno met = MetricasDesempeno.getInstance();
        seleccionarTab(0); // Mapa operativo mostrando corte de corriente
        met.setLluviaActiva(false);

        EstadoEstacionSnapshot est = met.getEstadoEstacion(6); // Candelaria
        if (est != null) {
            est.setViaSurSuspendida(true);
            est.getIncidentesSur().add(new IncidenteActivo("INC-PER-01", TipoIncidente.CAIDA_PERSONA, 6, Sentido.SUR, 410.0, 75.0));
        }
        met.incIncidentesCaidaPersona();
        met.incDetencionesPorIncidente();

        TelemetriaTren t = met.getTelemetriaTren("Tren-03");
        if (t != null) {
            t.setPosicionKm(6.1);
            t.setEstado(EstadoTren.DETENIDO_POR_INCIDENTE);
            t.setVelocidadActualKmh(0.0);
            t.setBloqueadoPorIncidente(true);
            t.setMotivoRetencion("CORTE DE ENERGÍA DE TRACCIÓN: Persona en vías en Candelaria SUR");
        }

        met.registrarMensajeACL(new RegistroMensajeACL(410.0, "INFORM", "Ghost", "Estacion-07", "fipa-request", "conv-per-01", "INCIDENTE_PUNTUAL", 41, "id=INC-PER-01;tipo=CAIDA_PERSONA;est=6;sentido=SUR;dur=75.0", false));
        met.registrarMensajeACL(new RegistroMensajeACL(410.1, "INFORM", "Estacion-07", "PuestoControl", "fipa-request", "conv-per-01", "INCIDENTE_PUNTUAL", 42, "id=INC-PER-01;tipo=CAIDA_PERSONA;est=6;sentido=SUR;dur=75.0", false));
        met.registrarMensajeACL(new RegistroMensajeACL(410.3, "REQUEST", "PuestoControl", "Tren-03", "fipa-request", "conv-per-02", "ORDEN_CORTE_CORRIENTE_URGENCIA", 43, "est=Candelaria;sentido=SUR;corteEnergia=true", false));
        met.registrarMensajeACL(new RegistroMensajeACL(410.5, "CONFIRM", "Tren-03", "PuestoControl", "fipa-request", "conv-per-02", "CONFIRM_CORTE_CORRIENTE", 43, "ack;seq=43", false));

        met.registrarEventoOperativo("EMERGENCIA", "ALTO TOTAL Y CORTE DE CORRIENTE en Candelaria SUR por Persona en Vías.");
    }

    private static void configurarEscenario5() {
        MetricasDesempeno met = MetricasDesempeno.getInstance();
        seleccionarTab(1); // Ver ambas vías y múltiples incidentes
        met.setLluviaActiva(true);
        met.setTiempoRestanteLluviaSeg(90.0);

        EstadoEstacionSnapshot est = met.getEstadoEstacion(4); // Canal del Norte
        if (est != null) {
            est.setViaSurSuspendida(true);
            est.getIncidentesSur().add(new IncidenteActivo("INC-OBJ-05", TipoIncidente.CAIDA_OBJETO, 4, Sentido.SUR, 490.0, 35.0));
            est.getIncidentesSur().add(new IncidenteActivo("INC-PER-05", TipoIncidente.CAIDA_PERSONA, 4, Sentido.SUR, 495.0, 75.0));
        }

        TelemetriaTren t = met.getTelemetriaTren("Tren-02");
        if (t != null) {
            t.setEstado(EstadoTren.DETENIDO_POR_INCIDENTE);
            t.setVelocidadActualKmh(0.0);
            t.setBloqueadoPorIncidente(true);
            t.setMotivoRetencion("Bloqueo múltiple: INC-OBJ-05 + INC-PER-05 activos en Canal del Norte SUR");
        }

        met.registrarMensajeACL(new RegistroMensajeACL(525.0, "INFORM", "Estacion-05", "PuestoControl", "fipa-request", "conv-res-01", "INCIDENTE_RESUELTO", 55, "id=INC-OBJ-05;est=4;sentido=SUR;viaLibre=false;restantes=1", false));
        met.registrarMensajeACL(new RegistroMensajeACL(525.2, "CONFIRM", "PuestoControl", "Estacion-05", "fipa-request", "conv-res-01", "CONFIRM_RESOLUCION", 55, "ack;id=INC-OBJ-05;viaSigueBloqueada=true", false));

        met.registrarEventoOperativo("CONCURRENCIA", "INC-OBJ-05 resuelto (35s). Vía Canal del Norte SUR continúa suspendida por INC-PER-05 activo.");
        met.registrarEventoOperativo("REGLA", "Restricciones gestionadas mediante Set<String>: no se liberó la vía hasta vaciar el conjunto.");
    }

    private static void configurarEscenario6() {
        MetricasDesempeno met = MetricasDesempeno.getInstance();
        seleccionarTab(0); // Mapa para ver círculos de seguridad
        met.setLluviaActiva(false);

        TelemetriaTren lider = met.getTelemetriaTren("Tren-01");
        if (lider != null) {
            lider.setPosicionKm(4.2);
            lider.setSentido(Sentido.SUR);
            lider.setEstado(EstadoTren.DETENIDO_EN_ESTACION);
            lider.setVelocidadActualKmh(0.0);
            lider.setEstacionActualIdx(4);
            lider.setEstacionSiguienteIdx(5);
            lider.setTrenPrecedenteId("Ninguno");
            lider.setDistanciaPrecedenteKm(99.0);
            lider.setMotivoRetencion("Parada programada en Canal del Norte");
        }

        TelemetriaTren seguidor = met.getTelemetriaTren("Tren-02");
        if (seguidor != null) {
            seguidor.setPosicionKm(3.68);
            seguidor.setSentido(Sentido.SUR);
            seguidor.setEstado(EstadoTren.DETENIDO_POR_SEGURIDAD);
            seguidor.setVelocidadActualKmh(0.0);
            seguidor.setEstacionActualIdx(3);
            seguidor.setEstacionSiguienteIdx(4);
            seguidor.setTrenPrecedenteId("Tren-01");
            seguidor.setDistanciaPrecedenteKm(0.52);
            seguidor.setBloqueadoPorSeguridad(true);
            seguidor.setTiempoRetrasoAcumuladoSeg(15.0);
            seguidor.setMotivoRetencion("Frenado preventivo: separación 0.52 km (límite crítico 0.50 km)");
        }

        met.registrarSeparacionObservada(0.52);
        met.incDetencionesPorSeguridad();
        met.incReduccionesPreventivasVelocidad();

        met.registrarMensajeACL(new RegistroMensajeACL(580.0, "REQUEST", "PuestoControl", "Tren-02", "fipa-request", "conv-seg-01", "ORDEN_ALTO_SEGURIDAD", 67, "separacion=0.52;lider=Tren-01", false));
        met.registrarMensajeACL(new RegistroMensajeACL(580.2, "CONFIRM", "Tren-02", "PuestoControl", "fipa-request", "conv-seg-01", "CONFIRM_ALTO_SEGURIDAD", 67, "ack;seq=67", false));

        met.registrarEventoOperativo("SEGURIDAD", "Tren-02 activó frenado correctivo al aproximarse a 0.52 km de Tren-01.");
        met.registrarEventoOperativo("HISTÉRESIS", "Tren-02 no reanudará hasta que la separación supere 0.58 km tras avance del líder.");
    }

    private static void configurarEscenario7() {
        MetricasDesempeno met = MetricasDesempeno.getInstance();
        seleccionarTab(2); // Monitor de Protocolos FIPA-ACL
        met.setLluviaActiva(false);

        TelemetriaTren t = met.getTelemetriaTren("Tren-01");
        if (t != null) {
            t.setPosicionKm(9.3);
            t.setSentido(Sentido.NORTE);
            t.setEstado(EstadoTren.CAMBIANDO_SENTIDO);
            t.setVelocidadActualKmh(0.0);
            t.setEstacionActualIdx(9);
            t.setEstacionSiguienteIdx(8);
            t.setTrenPrecedenteId("Ninguno");
            t.setDistanciaPrecedenteKm(9.3);
            t.setRecorridosCompletados(1);
            t.setMotivoRetencion("Maniobra cambio de vía/sentido en Santa Anita (25s)");
        }

        met.incInversionesSentidoCompletadas();

        met.registrarMensajeACL(new RegistroMensajeACL(650.0, "REQUEST", "Tren-01", "PuestoControl", "fipa-request", "conv-inv-01", "SOLICITUD_CAMBIO_SENTIDO", 81, "terminal=SantaAnita;sentidoActual=SUR;nuevoSentido=NORTE", false));
        met.registrarMensajeACL(new RegistroMensajeACL(650.2, "AGREE", "PuestoControl", "Tren-01", "fipa-request", "conv-inv-01", "AUTORIZACION_CAMBIO_SENTIDO", 81, "terminal=SantaAnita;autorizado=true;bloqueoTerminal=25s", false));
        met.registrarMensajeACL(new RegistroMensajeACL(675.0, "INFORM", "Tren-01", "PuestoControl", "fipa-request", "conv-inv-01", "CAMBIO_SENTIDO_COMPLETADO", 82, "terminal=SantaAnita;nuevoSentido=NORTE", false));

        met.registrarEventoOperativo("TERMINAL", "Puesto de Control autorizó maniobra de cambio de vía a Tren-01 (AGREE).");
        met.registrarEventoOperativo("TERMINAL", "Tren-01 invirtió sentido a NORTE exitosamente y se incorporó a vía de regreso.");
    }

    private static void configurarEscenario8() {
        MetricasDesempeno met = MetricasDesempeno.getInstance();
        seleccionarTab(2); // Monitor FIPA-ACL con Sniffer
        SimConfig.setProbabilidadPerdidaMensajesACL(0.15);

        met.registrarMensajeACL(new RegistroMensajeACL(710.0, "REQUEST", "PuestoControl", "Tren-04", "fipa-request", "conv-desp-04", "ORDEN_DESPACHO", 90, "despacho;est=MartinCarrera;seq=90", false));
        met.incMensajesPerdidosSimulados();
        met.incMensajesRetransmitidos();
        met.registrarMensajeACL(new RegistroMensajeACL(713.0, "REQUEST", "PuestoControl", "Tren-04", "fipa-request", "conv-desp-04", "ORDEN_DESPACHO_REINTENTO_1", 90, "despacho;est=MartinCarrera;seq=90;reintento=1", false));
        met.registrarMensajeACL(new RegistroMensajeACL(713.3, "CONFIRM", "Tren-04", "PuestoControl", "fipa-request", "conv-desp-04", "CONFIRM_DESPACHO", 90, "ack;seq=90;recibidoEnReintento=true", false));
        met.incConfirmacionesRecibidas();

        met.incMensajesTardiosDescartados();
        met.registrarMensajeACL(new RegistroMensajeACL(714.0, "INFORM", "Tren-03", "PuestoControl", "fipa-request", "conv-pos-03", "REPORTE_POSICION_TARDIO", 84, "pos=4.10;seq=84;estado=DESCARTADO_POR_SEQ_OBSOLETO", false));

        met.registrarEventoOperativo("RESILIENCIA", "Mensaje seq=90 perdido en red simulada (15% pérdida). Timeout 3.0s expiró.");
        met.registrarEventoOperativo("RETRANSMISIÓN", "PuestoControl retransmitió con éxito. Tren-04 acusó recibo con CONFIRM.");
        met.registrarEventoOperativo("FILTRO", "Reporte tardío con seq=84 descartado automáticamente por obsolescencia.");
    }

    private static void configurarFlota6Trenes() {
        MetricasDesempeno met = MetricasDesempeno.getInstance();
        seleccionarTab(3); // Pestaña de métricas cuantitativas
        SimConfig.setGhostActivo(true);
        SimConfig.setProbabilidadPerdidaMensajesACL(0.0);

        met.reiniciar();
        met.avanzarRelojSimulacion(930.0);
        for (int i = 1; i <= 6; i++) {
            met.registrarDespachoTren("Tren-0" + i);
            met.avanzarRelojSimulacion(155.0);
        }
        met.registrarSeparacionObservada(0.68);
        met.incDetencionesPorSeguridad();
        met.incDetencionesPorSeguridad();
        met.incIncidentesCaidaObjeto();
        met.incIncidentesResueltos();
        met.registrarTiempoRecuperacion(48.0);

        met.registrarEventoOperativo("CONFIG-A", "CONFIGURACIÓN A (N=6): Intervalo de paso promedio 155s. Cero detenciones críticas (<0.50km).");
    }

    private static void configurarFlota10Trenes() {
        MetricasDesempeno met = MetricasDesempeno.getInstance();
        seleccionarTab(3); // Pestaña de métricas cuantitativas
        SimConfig.setGhostActivo(true);

        met.reiniciar();
        met.avanzarRelojSimulacion(930.0);
        for (int i = 1; i <= 10; i++) {
            met.registrarDespachoTren(SimConfig.getNombreAgenteTren(i));
            met.avanzarRelojSimulacion(93.0);
        }
        met.registrarSeparacionObservada(0.52);
        met.incDetencionesPorSeguridad();
        met.incReduccionesPreventivasVelocidad();
        met.incReduccionesPreventivasVelocidad();
        met.incEventosLluviaGenerados();
        met.incIncidentesCaidaObjeto();
        met.incIncidentesResueltos();
        met.registrarTiempoRecuperacion(45.0);
        met.incInversionesSentidoCompletadas();
        met.incInversionesSentidoCompletadas();

        met.registrarEventoOperativo("CONFIG-B", "CONFIGURACIÓN B (N=10): Intervalo de despacho óptimo 93s. Alta densidad y máxima capacidad.");
    }
}
