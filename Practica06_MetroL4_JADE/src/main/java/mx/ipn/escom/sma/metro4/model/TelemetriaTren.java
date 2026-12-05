package mx.ipn.escom.sma.metro4.model;

/**
 * Snapshot del estado operativo e información interna de un Agente Tren.
 */
public class TelemetriaTren {
    private final String nombreAgente;
    private final int numeroTren;
    private long seqId;
    private double ultimoReporteSimTime;
    private double posicionKm;
    private Sentido sentido;
    private EstadoTren estado;
    private double velocidadActualKmh;
    private int estacionActualIdx;
    private int estacionSiguienteIdx;
    private String trenPrecedenteId;
    private double distanciaPrecedenteKm;
    private boolean bloqueadoPorSeguridad;
    private boolean bloqueadoPorIncidente;
    private boolean marchaLentaLluvia;
    private boolean marchaPreventivaProximidad;
    private double tiempoParadaRestanteSeg;
    private int recorridosCompletados;
    private double tiempoRetrasoAcumuladoSeg;
    private String motivoRetencion;

    public TelemetriaTren(String nombreAgente, int numeroTren) {
        this.nombreAgente = nombreAgente;
        this.numeroTren = numeroTren;
        this.seqId = 0L;
        this.ultimoReporteSimTime = 0.0;
        this.posicionKm = 0.0;
        this.sentido = Sentido.SUR;
        this.estado = EstadoTren.EN_DEPOSITO;
        this.velocidadActualKmh = 0.0;
        this.estacionActualIdx = 0;
        this.estacionSiguienteIdx = 1;
        this.trenPrecedenteId = "Ninguno";
        this.distanciaPrecedenteKm = 99.9;
        this.bloqueadoPorSeguridad = false;
        this.bloqueadoPorIncidente = false;
        this.marchaLentaLluvia = false;
        this.marchaPreventivaProximidad = false;
        this.tiempoParadaRestanteSeg = 0.0;
        this.recorridosCompletados = 0;
        this.tiempoRetrasoAcumuladoSeg = 0.0;
        this.motivoRetencion = "En cola de depósito";
    }

    public TelemetriaTren copiar() {
        TelemetriaTren c = new TelemetriaTren(nombreAgente, numeroTren);
        c.seqId = this.seqId;
        c.ultimoReporteSimTime = this.ultimoReporteSimTime;
        c.posicionKm = this.posicionKm;
        c.sentido = this.sentido;
        c.estado = this.estado;
        c.velocidadActualKmh = this.velocidadActualKmh;
        c.estacionActualIdx = this.estacionActualIdx;
        c.estacionSiguienteIdx = this.estacionSiguienteIdx;
        c.trenPrecedenteId = this.trenPrecedenteId;
        c.distanciaPrecedenteKm = this.distanciaPrecedenteKm;
        c.bloqueadoPorSeguridad = this.bloqueadoPorSeguridad;
        c.bloqueadoPorIncidente = this.bloqueadoPorIncidente;
        c.marchaLentaLluvia = this.marchaLentaLluvia;
        c.marchaPreventivaProximidad = this.marchaPreventivaProximidad;
        c.tiempoParadaRestanteSeg = this.tiempoParadaRestanteSeg;
        c.recorridosCompletados = this.recorridosCompletados;
        c.tiempoRetrasoAcumuladoSeg = this.tiempoRetrasoAcumuladoSeg;
        c.motivoRetencion = this.motivoRetencion;
        return c;
    }

    public String getNombreAgente() { return nombreAgente; }
    public int getNumeroTren() { return numeroTren; }
    public long getSeqId() { return seqId; }
    public void setSeqId(long seqId) { this.seqId = seqId; }
    public double getUltimoReporteSimTime() { return ultimoReporteSimTime; }
    public void setUltimoReporteSimTime(double ultimoReporteSimTime) { this.ultimoReporteSimTime = ultimoReporteSimTime; }
    public double getPosicionKm() { return posicionKm; }
    public void setPosicionKm(double posicionKm) { this.posicionKm = posicionKm; }
    public Sentido getSentido() { return sentido; }
    public void setSentido(Sentido sentido) { this.sentido = sentido; }
    public EstadoTren getEstado() { return estado; }
    public void setEstado(EstadoTren estado) { this.estado = estado; }
    public double getVelocidadActualKmh() { return velocidadActualKmh; }
    public void setVelocidadActualKmh(double velocidadActualKmh) { this.velocidadActualKmh = velocidadActualKmh; }
    public int getEstacionActualIdx() { return estacionActualIdx; }
    public void setEstacionActualIdx(int estacionActualIdx) { this.estacionActualIdx = estacionActualIdx; }
    public int getEstacionSiguienteIdx() { return estacionSiguienteIdx; }
    public void setEstacionSiguienteIdx(int estacionSiguienteIdx) { this.estacionSiguienteIdx = estacionSiguienteIdx; }
    public String getTrenPrecedenteId() { return trenPrecedenteId; }
    public void setTrenPrecedenteId(String trenPrecedenteId) { this.trenPrecedenteId = trenPrecedenteId; }
    public double getDistanciaPrecedenteKm() { return distanciaPrecedenteKm; }
    public void setDistanciaPrecedenteKm(double distanciaPrecedenteKm) { this.distanciaPrecedenteKm = distanciaPrecedenteKm; }
    public boolean isBloqueadoPorSeguridad() { return bloqueadoPorSeguridad; }
    public void setBloqueadoPorSeguridad(boolean bloqueadoPorSeguridad) { this.bloqueadoPorSeguridad = bloqueadoPorSeguridad; }
    public boolean isBloqueadoPorIncidente() { return bloqueadoPorIncidente; }
    public void setBloqueadoPorIncidente(boolean bloqueadoPorIncidente) { this.bloqueadoPorIncidente = bloqueadoPorIncidente; }
    public boolean isMarchaLentaLluvia() { return marchaLentaLluvia; }
    public void setMarchaLentaLluvia(boolean marchaLentaLluvia) { this.marchaLentaLluvia = marchaLentaLluvia; }
    public boolean isMarchaPreventivaProximidad() { return marchaPreventivaProximidad; }
    public void setMarchaPreventivaProximidad(boolean marchaPreventivaProximidad) { this.marchaPreventivaProximidad = marchaPreventivaProximidad; }
    public double getTiempoParadaRestanteSeg() { return tiempoParadaRestanteSeg; }
    public void setTiempoParadaRestanteSeg(double tiempoParadaRestanteSeg) { this.tiempoParadaRestanteSeg = tiempoParadaRestanteSeg; }
    public int getRecorridosCompletados() { return recorridosCompletados; }
    public void setRecorridosCompletados(int recorridosCompletados) { this.recorridosCompletados = recorridosCompletados; }
    public double getTiempoRetrasoAcumuladoSeg() { return tiempoRetrasoAcumuladoSeg; }
    public void setTiempoRetrasoAcumuladoSeg(double tiempoRetrasoAcumuladoSeg) { this.tiempoRetrasoAcumuladoSeg = tiempoRetrasoAcumuladoSeg; }
    public String getMotivoRetencion() { return motivoRetencion; }
    public void setMotivoRetencion(String motivoRetencion) { this.motivoRetencion = motivoRetencion; }
}
