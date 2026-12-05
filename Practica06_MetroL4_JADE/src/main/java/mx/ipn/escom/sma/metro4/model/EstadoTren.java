package mx.ipn.escom.sma.metro4.model;

/**
 * Estados operativos formales de cada Agente Tren (Sección 4 y 6.1).
 */
public enum EstadoTren {
    EN_DEPOSITO("En Depósito (Martín Carrera)"),
    ESPERANDO_AUTORIZACION("Esperando Autorización PC"),
    EN_CIRCULACION_NORMAL("Circulación Normal (36 km/h)"),
    EN_MARCHA_LENTA_LLUVIA("Marcha Lenta por Lluvia (18 km/h)"),
    EN_MARCHA_PREVENTIVA("Marcha Preventiva Proximidad (18 km/h)"),
    DETENIDO_EN_ESTACION("Detenido en Estación (Parada)"),
    DETENIDO_POR_SEGURIDAD("Detenido por Seguridad (<0.5 km)"),
    DETENIDO_POR_INCIDENTE("Detenido por Incidente en Estación"),
    CAMBIANDO_SENTIDO("Cambiando Vía y Sentido en Terminal");

    private final String etiqueta;

    EstadoTren(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
