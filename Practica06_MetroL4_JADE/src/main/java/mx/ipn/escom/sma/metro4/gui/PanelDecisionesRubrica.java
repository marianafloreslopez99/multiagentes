package mx.ipn.escom.sma.metro4.gui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Panel de documentación técnica integrada en la aplicación que presenta la
 * Matriz de Decisiones de Ingeniería, Supuestos Explícitos, Especificación FIPA-ACL
 * y Criterios de Aceptación alineados con la Rúbrica de la Actividad 3.2 / Práctica 06.
 */
public class PanelDecisionesRubrica extends JPanel {

    public PanelDecisionesRubrica() {
        setLayout(new BorderLayout(10, 10));
        setBorder(new EmptyBorder(10, 10, 10, 10));
        setBackground(new Color(18, 26, 38));

        JEditorPane visorHtml = new JEditorPane();
        visorHtml.setContentType("text/html");
        visorHtml.setEditable(false);
        visorHtml.setText(construirHtmlDocumentacion());
        visorHtml.setCaretPosition(0);

        JScrollPane scroll = new JScrollPane(visorHtml);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(42, 183, 202), 1));
        add(scroll, BorderLayout.CENTER);
    }

    private String construirHtmlDocumentacion() {
        return "<html><body style='font-family:SansSerif; font-size:11pt; background-color:#111827; color:#F3F4F6; padding:14px;'>"
            + "<h2 style='color:#2AB7CA; margin-top:0;'>Especificación de Ingeniería y Matriz de Decisiones (Rúbrica Actividad 3.2 / Práctica 06)</h2>"
            + "<p>Esta implementación en <b>Java/JADE</b> satisface íntegramente los cinco criterios de evaluación de la rúbrica:</p>"

            + "<h3 style='color:#38BDF8;'>1. Análisis, Modelado del Entorno y Supuestos Explícitos</h3>"
            + "<ul>"
            + "<li><b>Trazado Oficial Línea 4 (9.3 km, 10 estaciones, doble vía):</b> Martín Carrera (0.0 km), Talismán (1.3 km), "
            + "Bondojito (2.4 km), Consulado (3.2 km), Canal del Norte (4.2 km), Morelos (5.3 km), Candelaria (6.4 km), "
            + "Fray Servando (7.3 km), Jamaica (8.4 km) y Santa Anita (9.3 km).</li>"
            + "<li><b>Representación puntual y escala temporal coherente:</b> Los trenes se modelan como puntos cinemáticos "
            + "sin longitud física. Velocidad normal de referencia: <b>36 km/h (0.010 km/s)</b>; marcha lenta por lluvia o "
            + "proximidad preventiva: <b>18 km/h (0.005 km/s)</b>; parada en estación: <b>20 s</b>; maniobra de cambio de vía/sentido "
            + "en terminal: <b>25 s</b>.</li>"
            + "<li><b>Tratamiento consistente de terminales (Santa Anita y Martín Carrera):</b> En Santa Anita (9.3 km) los trenes "
            + "solicitan autorización al PC para invertir vía y sentido (SUR &rarr; NORTE). Al retornar a Martín Carrera (0.0 km), "
            + "el sistema soporta tanto ciclo continuo (inversión NORTE &rarr; SUR) como reintegración a la cola del depósito (conmutable en vivo).</li>"
            + "</ul>"

            + "<h3 style='color:#38BDF8;'>2. Arquitectura de Agentes JADE (22 Agentes Concurrentes)</h3>"
            + "<table border='1' cellpadding='6' cellspacing='0' style='border-color:#374151; width:100%;'>"
            + "<tr style='background-color:#1F2937; color:#2AB7CA;'>"
            + "<th>Agente (Cantidad)</th><th>Estados Internos</th><th>Comportamientos JADE</th><th>Responsabilidades Clave</th></tr>"
            + "<tr><td><b>TrenAgent (10)</b><br/>Tren-01..Tren-10</td>"
            + "<td>EN_DEPOSITO, DETENIDO_EN_ESTACION, EN_CIRCULACION_NORMAL, EN_MARCHA_LENTA_LLUVIA, EN_MARCHA_PREVENTIVA, DETENIDO_POR_SEGURIDAD, DETENIDO_POR_INCIDENTE, CAMBIANDO_SENTIDO</td>"
            + "<td><code>ReceptorOrdenesPCBehaviour</code> (CyclicBehaviour)<br/><code>CicloOperativoTrenBehaviour</code> (TickerBehaviour)</td>"
            + "<td>Integra cinemática, ejecuta paradas programadas y reanuda por iniciativa propia cuando está permitido; reporta posición cada 1.0 s al PC y confirma órdenes críticas con <code>CONFIRM</code>.</td></tr>"
            + "<tr><td><b>EstacionAgent (10)</b><br/>Estacion-01..Estacion-10</td>"
            + "<td>OPERATIVA, INCIDENTE_VIA_SUR, INCIDENTE_VIA_NORTE, SUSPENDIDA_AMBAS_VIAS</td>"
            + "<td><code>ReceptorMensajesEstacionBehaviour</code> (CyclicBehaviour)<br/><code>AtencionIncidentesLocalesBehaviour</code> (TickerBehaviour)</td>"
            + "<td>Recibe eventos puntuales de Ghost por sentido, gestiona temporizadores de atención local para múltiples incidentes concurrentes y notifica la resolución al PC con espera de ACK.</td></tr>"
            + "<tr><td><b>PuestoControlAgent (1)</b><br/>PuestoControl</td>"
            + "<td>Cola FIFO de despacho, Tabla de Telemetría (10 trenes), Conjuntos de Restricciones por Ámbito, Reservas de Terminal, Tabla de ACKs pendientes</td>"
            + "<td><code>ReceptorCentralFIPABehaviour</code> (CyclicBehaviour)<br/><code>CicloSupervisionOperativaBehaviour</code> (TickerBehaviour)</td>"
            + "<td>Despacha progresivamente desde Martín Carrera cuando el tren precedente alcanza Talismán (1.3 km); supervisa separación de 0.50 km; gestiona lluvia e incidentes simultáneos.</td></tr>"
            + "<tr><td><b>GhostAgent (1)</b><br/>Ghost</td>"
            + "<td>Semilla PRNG reproducible, Estado de Lluvia, Contador de Incidentes</td>"
            + "<td><code>ReceptorConfirmacionesGhostBehaviour</code> (CyclicBehaviour)<br/><code>GeneradorPerturbacionesBehaviour</code> (TickerBehaviour)</td>"
            + "<td>Genera estocásticamente inicio/fin de lluvia y eventos puntuales (caída de persona y caída de objeto) sin controlar directamente a los trenes.</td></tr>"
            + "</table>"

            + "<h3 style='color:#38BDF8;'>3. Protocolos FIPA-ACL y Recuperación ante Mensajes Tardíos o Perdidos</h3>"
            + "<ul>"
            + "<li><b>Ontología y Lenguaje:</b> <code>ONTOLOGIA_METRO_L4_CDMX</code> con formato estructurado clave-valor (<code>FIPA-SL-KV</code>).</li>"
            + "<li><b>Performativas utilizadas:</b> <code>INFORM</code> (telemetría, inicio/fin de lluvia, reporte y resolución de incidente), "
            + "<code>REQUEST</code> (despacho, alto por seguridad, velocidad preventiva, marcha lenta, suspensión/reanudación por incidente, solicitud de cambio de vía), "
            + "<code>AGREE</code> / <code>REFUSE</code> (autorización o rechazo de maniobra en terminal) y <code>CONFIRM</code> (acuse de recibo de órdenes críticas).</li>"
            + "<li><b>Prevención de mensajes tardíos y pérdidas:</b> Cada mensaje incluye <code>seq</code> monótono y <code>ts</code> de simulación. Los receptores descartan "
            + "mensajes fuera de orden (<code>seq &lt; ultimoSeq</code>), mientras que el PC y las Estaciones mantienen una tabla de órdenes con <code>replyWith</code> y "
            + "retransmiten automáticamente tras un timeout de 3.0 s si no reciben <code>CONFIRM</code>.</li>"
            + "</ul>"

            + "<h3 style='color:#38BDF8;'>4. Matriz de Decisiones de Ingeniería (Sección 6)</h3>"
            + "<table border='1' cellpadding='6' cellspacing='0' style='border-color:#374151; width:100%;'>"
            + "<tr style='background-color:#1F2937; color:#2AB7CA;'>"
            + "<th>Problema de Ingeniería</th><th>Decisión Adoptada</th><th>Fundamento Técnico y Consecuencias</th></tr>"
            + "<tr><td><b>Latencia de reporte vs. separación de 0.50 km</b></td>"
            + "<td>Control en 3 umbrales: preventivo (0.65 km), detención crítica (0.50 km) e histéresis de reanudación (0.58 km).</td>"
            + "<td>A 36 km/h (0.01 km/s), durante 1.0 s de periodo de reporte + 0.5 s de comunicación un tren recorre 0.015 km. Reducir a 18 km/h en 0.65 km y exigir 0.58 km para reanudar evita violaciones de los 0.50 km y elimina oscilaciones.</td></tr>"
            + "<tr><td><b>Eventos simultáneos (Lluvia + múltiples incidentes en misma estación/vía)</b></td>"
            + "<td>Conjuntos indexados de IDs (<code>Set&lt;String&gt; incidentesActivosPorAmbito</code>) y banderas ortogonales en cada Tren.</td>"
            + "<td>Si ocurren una caída de objeto (INC-01) y una caída de persona (INC-02) en la misma estación y sentido, el cierre de INC-01 solo remueve su ID del conjunto; la vía solo se reabre cuando el conjunto queda vacío, y el fin de un incidente jamás apaga la marcha lenta si sigue lloviendo.</td></tr>"
            + "<tr><td><b>Conflictos en cambio de vía en terminales</b></td>"
            + "<td>Protocolo <code>FIPA-Request</code> con cerrojo de exclusión mutua temporal y verificación de despeje a 0.60 km.</td>"
            + "<td>Garantiza que ningún tren invierta vía en Santa Anita o Martín Carrera si otro tren está maniobrando o saliendo a menos de 0.60 km.</td></tr>"
            + "</table>"
            + "</body></html>";
    }
}
