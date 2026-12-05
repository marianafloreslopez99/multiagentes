package mx.ipn.escom.sma.metro4.metrics;

/**
 * Registro individual de un mensaje FIPA-ACL intercambiado entre agentes,
 * utilizado por la consola de observación (Sniffer integrado) y el análisis de protocolos.
 */
public class RegistroMensajeACL {
    private final double tiempoSimulacion;
    private final String performativa;
    private final String emisor;
    private final String receptor;
    private final String protocolo;
    private final String conversationId;
    private final String tipoMensaje;
    private final long seqId;
    private final String contenidoResumen;
    private final boolean esReporteRutinario;

    public RegistroMensajeACL(double tiempoSimulacion, String performativa, String emisor,
                              String receptor, String protocolo, String conversationId,
                              String tipoMensaje, long seqId, String contenidoResumen,
                              boolean esReporteRutinario) {
        this.tiempoSimulacion = tiempoSimulacion;
        this.performativa = performativa;
        this.emisor = emisor;
        this.receptor = receptor;
        this.protocolo = protocolo;
        this.conversationId = conversationId;
        this.tipoMensaje = tipoMensaje;
        this.seqId = seqId;
        this.contenidoResumen = contenidoResumen;
        this.esReporteRutinario = esReporteRutinario;
    }

    public double getTiempoSimulacion() { return tiempoSimulacion; }
    public String getPerformativa() { return performativa; }
    public String getEmisor() { return emisor; }
    public String getReceptor() { return receptor; }
    public String getProtocolo() { return protocolo; }
    public String getConversationId() { return conversationId; }
    public String getTipoMensaje() { return tipoMensaje; }
    public long getSeqId() { return seqId; }
    public String getContenidoResumen() { return contenidoResumen; }
    public boolean isEsReporteRutinario() { return esReporteRutinario; }
}
