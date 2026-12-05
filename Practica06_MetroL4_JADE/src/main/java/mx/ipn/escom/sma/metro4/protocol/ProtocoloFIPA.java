package mx.ipn.escom.sma.metro4.protocol;

import jade.core.AID;
import jade.core.Agent;
import jade.lang.acl.ACLMessage;
import mx.ipn.escom.sma.metro4.config.SimConfig;
import mx.ipn.escom.sma.metro4.metrics.MetricasDesempeno;
import mx.ipn.escom.sma.metro4.metrics.RegistroMensajeACL;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Especificación formal de Protocolos FIPA-ACL, Ontología, Performativas,
 * Confirmaciones (ACK) y Control de Secuencia para la Línea 4 del Metro CDMX.
 */
public final class ProtocoloFIPA {

    private ProtocoloFIPA() {
    }

    // ==================== ONTOLOGÍA Y LENGUAJE ====================
    public static final String ONTOLOGIA = "ONTOLOGIA_METRO_L4_CDMX";
    public static final String LENGUAJE = "FIPA-SL-KV";

    // ==================== PROTOCOLOS ESTÁNDAR FIPA ====================
    public static final String PROTO_TELEMETRIA = "FIPA-Inform-Telemetria";
    public static final String PROTO_DESPACHO = "FIPA-Request-Despacho";
    public static final String PROTO_SEGURIDAD = "FIPA-Request-ControlSeparacion";
    public static final String PROTO_INCIDENTES = "FIPA-Request-GestionIncidentes";
    public static final String PROTO_CAMBIO_VIA = "FIPA-Request-CambioSentido";

    // ==================== TIPOS DE MENSAJE DE CONTENIDO ====================
    // 1. Tren -> PC
    public static final String TIPO_REPORTE_POSICION = "REPORTE_POSICION";
    public static final String TIPO_SOLICITUD_CAMBIO_SENTIDO = "SOLICITUD_CAMBIO_SENTIDO";
    public static final String TIPO_NOTIF_REINGRESO_DEPOSITO = "NOTIF_REINGRESO_DEPOSITO";

    // 2. PC -> Tren
    public static final String TIPO_ORDEN_DESPACHO = "ORDEN_DESPACHO";
    public static final String TIPO_ORDEN_ALTO_SEGURIDAD = "ORDEN_ALTO_SEGURIDAD";
    public static final String TIPO_ORDEN_REANUDAR_SEGURIDAD = "ORDEN_REANUDAR_SEGURIDAD";
    public static final String TIPO_ORDEN_VELOCIDAD_PREVENTIVA = "ORDEN_VELOCIDAD_PREVENTIVA";
    public static final String TIPO_ORDEN_VELOCIDAD_NORMAL = "ORDEN_VELOCIDAD_NORMAL";
    public static final String TIPO_ORDEN_MARCHA_LENTA_ON = "ORDEN_MARCHA_LENTA_ON";
    public static final String TIPO_ORDEN_MARCHA_LENTA_OFF = "ORDEN_MARCHA_LENTA_OFF";
    public static final String TIPO_ORDEN_SUSPENSION_INCIDENTE = "ORDEN_SUSPENSION_INCIDENTE";
    public static final String TIPO_ORDEN_REANUDAR_INCIDENTE = "ORDEN_REANUDAR_INCIDENTE";
    public static final String TIPO_RESPUESTA_CAMBIO_SENTIDO = "RESPUESTA_CAMBIO_SENTIDO";

    // 3. Ghost -> PC / Estación
    public static final String TIPO_INICIO_LLUVIA = "INICIO_LLUVIA";
    public static final String TIPO_FIN_LLUVIA = "FIN_LLUVIA";
    public static final String TIPO_EVENTO_INCIDENTE_PUNTUAL = "EVENTO_INCIDENTE_PUNTUAL";

    // 4. Estación -> PC
    public static final String TIPO_REPORTE_INCIDENTE_ACTIVO = "REPORTE_INCIDENTE_ACTIVO";
    public static final String TIPO_INCIDENTE_RESUELTO = "INCIDENTE_RESUELTO";

    // 5. Confirmación explícita (ACK)
    public static final String TIPO_ACK_CONFIRMACION = "ACK_CONFIRMACION";

    private static final AtomicLong SEQ_GENERATOR = new AtomicLong(1L);

    public static long siguienteSeqId() {
        return SEQ_GENERATOR.getAndIncrement();
    }

    /**
     * Construye un mensaje ACL estandarizado con metadatos FIPA completos.
     */
    public static ACLMessage crearMensaje(
            int performativa,
            String receptorLocalName,
            String protocolo,
            String conversationId,
            String tipoMensaje,
            Map<String, String> campos,
            boolean requiereConfirmacion) {

        ACLMessage msg = new ACLMessage(performativa);
        if (receptorLocalName != null && !receptorLocalName.isBlank()) {
            msg.addReceiver(new AID(receptorLocalName, AID.ISLOCALNAME));
        }
        msg.setOntology(ONTOLOGIA);
        msg.setLanguage(LENGUAJE);
        msg.setProtocol(protocolo);
        msg.setConversationId(conversationId);

        long seq = siguienteSeqId();
        double simTime = MetricasDesempeno.getInstance().getRelojSimulacionSeg();

        if (requiereConfirmacion) {
            msg.setReplyWith("REQ-ACK-" + seq);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("tipo=").append(tipoMensaje);
        sb.append(";seq=").append(seq);
        sb.append(String.format(Locale.US, ";ts=%.1f", simTime));

        if (campos != null) {
            for (Map.Entry<String, String> entry : campos.entrySet()) {
                sb.append(";").append(entry.getKey()).append("=").append(entry.getValue());
            }
        }
        msg.setContent(sb.toString());
        return msg;
    }

    /**
     * Envía un mensaje ACL desde un agente registrándolo en el monitor FIPA-ACL.
     * Incluye soporte opcional de pérdida simulada para demostrar la retransmisión por timeout.
     */
    public static void enviarMensaje(Agent emisor, ACLMessage msg) {
        if (emisor == null || msg == null) return;

        Map<String, String> kv = parsearContenido(msg.getContent());
        String tipo = kv.getOrDefault("tipo", "DESCONOCIDO");
        long seq = parseLongSafe(kv.get("seq"), 0L);
        boolean esRutinario = TIPO_REPORTE_POSICION.equals(tipo);

        // Si el usuario activó pérdida simulada de paquetes ACL en la GUI (para probar recuperación)
        double probPerdida = SimConfig.getProbabilidadPerdidaMensajesACL();
        if (!esRutinario && probPerdida > 0.0 && ThreadLocalRandom.current().nextDouble() < probPerdida) {
            MetricasDesempeno.getInstance().incMensajesPerdidosSimulados();
            MetricasDesempeno.getInstance().registrarEventoOperativo(
                "RED-ACL",
                "Pérdida simulada de mensaje " + ACLMessage.getPerformative(msg.getPerformative())
                + " (" + tipo + ", seq=" + seq + ") de " + emisor.getLocalName()
            );
            return;
        }

        StringBuilder dests = new StringBuilder();
        Iterator<AID> it = msg.getAllReceiver();
        while (it.hasNext()) {
            if (dests.length() > 0) dests.append(",");
            dests.append(it.next().getLocalName());
        }

        RegistroMensajeACL reg = new RegistroMensajeACL(
            MetricasDesempeno.getInstance().getRelojSimulacionSeg(),
            ACLMessage.getPerformative(msg.getPerformative()),
            emisor.getLocalName(),
            dests.toString(),
            msg.getProtocol() != null ? msg.getProtocol() : "-",
            msg.getConversationId() != null ? msg.getConversationId() : "-",
            tipo,
            seq,
            msg.getContent(),
            esRutinario
        );
        MetricasDesempeno.getInstance().registrarMensajeACL(reg);

        emisor.send(msg);
    }

    /**
     * Envía una respuesta CONFIRM estándar cuando un mensaje entrante incluye replyWith.
     */
    public static void enviarConfirmacion(Agent receptorActual, ACLMessage mensajeOriginal, String detalleEstado) {
        if (receptorActual == null || mensajeOriginal == null || mensajeOriginal.getReplyWith() == null) {
            return;
        }
        ACLMessage ack = mensajeOriginal.createReply();
        ack.setPerformative(ACLMessage.CONFIRM);
        long seq = siguienteSeqId();
        double simTime = MetricasDesempeno.getInstance().getRelojSimulacionSeg();
        ack.setContent(String.format(Locale.US,
            "tipo=%s;seq=%d;ts=%.1f;ackId=%s;estado=%s",
            TIPO_ACK_CONFIRMACION, seq, simTime, mensajeOriginal.getReplyWith(),
            detalleEstado != null ? detalleEstado : "OK"
        ));
        enviarMensaje(receptorActual, ack);
    }

    public static Map<String, String> parsearContenido(String content) {
        Map<String, String> map = new HashMap<>();
        if (content == null || content.isBlank()) return map;
        String[] pares = content.split(";");
        for (String par : pares) {
            int eq = par.indexOf('=');
            if (eq > 0) {
                String k = par.substring(0, eq).trim();
                String v = par.substring(eq + 1).trim();
                map.put(k, v);
            }
        }
        return map;
    }

    public static long parseLongSafe(String val, long def) {
        if (val == null) return def;
        try {
            return Long.parseLong(val.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static int parseIntSafe(String val, int def) {
        if (val == null) return def;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static double parseDoubleSafe(String val, double def) {
        if (val == null) return def;
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
