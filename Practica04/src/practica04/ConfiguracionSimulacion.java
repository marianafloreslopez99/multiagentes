package practica04;

/**
 * =============================================================================
 * CLASE: ConfiguracionSimulacion
 * =============================================================================
 * Contiene y valida todos los parámetros configurables de la simulación
 * especificados en los requerimientos funcionales RF-02 y RF-03:
 * - Número de motociclistas N (donde N >= 2).
 * - Intervalos mínimo y máximo para la generación aleatoria periódica de pedidos.
 * - Tiempo de preparación de los establecimientos de pizza (Shop).
 * - Duración total del período de generación de la simulación.
 * =============================================================================
 */
public class ConfiguracionSimulacion {

    /** Número de motociclistas Rappi (N >= 2, por defecto 3) (RF-02) */
    private int numMotociclistas = 3;

    /** Intervalo mínimo en segundos para la generación de pedidos (RF-03) */
    private int intervaloMinGeneracionSeg = 3;

    /** Intervalo máximo en segundos para la generación de pedidos (RF-03) */
    private int intervaloMaxGeneracionSeg = 7;

    /** Tiempo en segundos que tarda un Shop en preparar una pizza (RF-03) */
    private int tiempoPreparacionSeg = 3;

    /** Duración en segundos del período de generación de pedidos (RF-03, RF-22) */
    private int duracionSimulacionSeg = 45;

    public ConfiguracionSimulacion() {
    }

    public int getNumMotociclistas() {
        return Math.max(2, numMotociclistas);
    }

    public void setNumMotociclistas(int numMotociclistas) {
        this.numMotociclistas = Math.max(2, numMotociclistas);
    }

    public int getIntervaloMinGeneracionSeg() {
        return intervaloMinGeneracionSeg;
    }

    public void setIntervaloMinGeneracionSeg(int intervaloMinGeneracionSeg) {
        this.intervaloMinGeneracionSeg = Math.max(1, intervaloMinGeneracionSeg);
    }

    public int getIntervaloMaxGeneracionSeg() {
        return intervaloMaxGeneracionSeg;
    }

    public void setIntervaloMaxGeneracionSeg(int intervaloMaxGeneracionSeg) {
        this.intervaloMaxGeneracionSeg = Math.max(intervaloMinGeneracionSeg, intervaloMaxGeneracionSeg);
    }

    public int getTiempoPreparacionSeg() {
        return tiempoPreparacionSeg;
    }

    public void setTiempoPreparacionSeg(int tiempoPreparacionSeg) {
        this.tiempoPreparacionSeg = Math.max(1, tiempoPreparacionSeg);
    }

    public int getDuracionSimulacionSeg() {
        return duracionSimulacionSeg;
    }

    public void setDuracionSimulacionSeg(int duracionSimulacionSeg) {
        this.duracionSimulacionSeg = Math.max(10, duracionSimulacionSeg);
    }
}
