package mx.ipn.escom.sma.metro4.config;

/**
 * Parámetros de ingeniería, constantes físicas/operativas y supuestos explícitos
 * del modelo de simulación de la Línea 4 del Metro CDMX (Martín Carrera - Santa Anita).
 *
 * Cumple con las secciones 3, 5 y 6 de la Actividad 3.2 / Práctica 06.
 */
public final class SimConfig {

    private SimConfig() {
    }

    // ==================== 1. ENTORNO FÍSICO Y UNIDADES ====================
    public static final int NUM_ESTACIONES = 10;
    public static final int NUM_TRENES = 10;
    public static final double LONGITUD_TOTAL_KM = 9.3;

    // ==================== 2. NOMBRES DE AGENTES EN JADE ====================
    public static final String AID_PUESTO_CONTROL = "PuestoControl";
    public static final String AID_GHOST = "Ghost";

    public static String getNombreAgenteTren(int numero) {
        return String.format("Tren-%02d", numero);
    }

    public static String getNombreAgenteEstacion(int indiceCeroBased) {
        return String.format("Estacion-%02d", indiceCeroBased + 1);
    }

    // ==================== 3. VELOCIDADES Y ESCALAMIENTO TEMPORAL ====================
    /**
     * Velocidad de referencia normal (didáctica): 36.0 km/h = 0.010 km/s (10 m/s).
     * Permite recorrer tramos de 800 m a 1,300 m en 80 a 130 s simulados.
     */
    public static final double VELOCIDAD_NORMAL_KMH = 36.0;

    /**
     * Velocidad en régimen de marcha lenta por lluvia: 18.0 km/h = 0.005 km/s (5 m/s).
     * Reducción del 50% respecto a la velocidad normal.
     */
    public static final double VELOCIDAD_MARCHA_LENTA_KMH = 18.0;

    /**
     * Velocidad preventiva cuando la separación se acerca al umbral crítico (0.50 - 0.65 km): 18.0 km/h.
     */
    public static final double VELOCIDAD_PREVENTIVA_KMH = 18.0;

    /**
     * Paso base de integración de la simulación: 1.0 segundo simulado por tick lógico.
     */
    public static final double PASO_SIMULACION_SEG = 1.0;

    /**
     * Factor de aceleración temporal inicial (10x: 1 segundo real = 10 segundos simulados,
     * es decir, cada tick de 1.0 s simulado dura 100 ms reales). Modificable en vivo desde la GUI.
     */
    private static volatile double factorAceleracion = 10.0;
    private static volatile boolean simulacionPausada = false;

    // ==================== 4. REGLAS DE CIRCULACIÓN, DESPACHO Y PARADAS ====================
    /**
     * Tiempo de parada programada en cada estación intermedia: 20 segundos simulados.
     */
    public static final double TIEMPO_PARADA_ESTACION_SEG = 20.0;

    /**
     * Tiempo requerido para la maniobra de cambio de vía y sentido en terminales
     * (Santa Anita y Martín Carrera): 25 segundos simulados.
     */
    public static final double TIEMPO_CAMBIO_SENTIDO_SEG = 25.0;

    /**
     * Distancia mínima que debe alcanzar el tren precedente (Estación 2: Talismán = 1.3 km)
     * para que el Puesto de Control habilite el despacho del siguiente tren desde el depósito
     * de Martín Carrera (Sección 5.1, viñeta 2).
     */
    public static final double KM_HABILITACION_DESPACHO_SIGUIENTE = 1.30;

    /**
     * Si es true, al regresar a Martín Carrera en sentido NORTE el tren invierte vía y sentido
     * para continuar otro ciclo; si es false, se reintegra a la cola del depósito de Martín Carrera
     * para ser despachado nuevamente por el PC. Ambos tratamientos son consistentes y configurables.
     */
    private static volatile boolean reintegrarAlDepositoEnMartinCarrera = false;

    // ==================== 5. CONTROL DE SEPARACIÓN Y SEGURIDAD (SECCIÓN 5.2) ====================
    /**
     * Separación puntual mínima de referencia entre trenes consecutivos en la misma vía y sentido: 0.50 km.
     */
    public static final double SEPARACION_MINIMA_KM = 0.50;

    /**
     * Umbral preventivo (0.65 km): compensa el periodo de reporte (1.0 s) y la latencia de comunicación
     * FIPA-ACL (~0.5 s). A 36 km/h (0.01 km/s), un tren avanza 0.015 km en 1.5 s; el margen de 0.15 km
     * sobre los 0.50 km garantiza frenado preventivo antes de comprometer los 0.50 km.
     */
    public static final double SEPARACION_PREVENTIVA_KM = 0.65;

    /**
     * Umbral de histéresis para reanudación tras detención por seguridad (0.58 km):
     * evita oscilaciones (frenar/arrancar continuamente) en el límite de 0.50 km.
     */
    public static final double SEPARACION_REANUDACION_KM = 0.58;

    /**
     * Frecuencia de reporte periódico de posición del Tren al Puesto de Control: cada 1.0 s simulado.
     */
    public static final double PERIODO_REPORTE_POSICION_SEG = 1.0;

    // ==================== 6. PROTOCOLO FIPA-ACL Y RECUPERACIÓN ====================
    /**
     * Tiempo máximo de espera de confirmación (CONFIRM) antes de retransmitir una orden crítica: 3.0 s simulados.
     */
    public static final double TIMEOUT_ACK_SEG = 3.0;
    public static final int MAX_REINTENTOS_ACL = 3;

    /**
     * Probabilidad experimental de pérdida simulada de paquetes ACL (0.0 por defecto, ajustable en GUI
     * para demostrar el mecanismo de recuperación y retransmisión de mensajes perdidos de la sección 6).
     */
    private static volatile double probabilidadPerdidaMensajesACL = 0.0;

    // ==================== 7. MODELO ESTOCÁSTICO DEL AGENTE GHOST ====================
    private static volatile long semillaGhost = 20260406L;
    private static volatile boolean ghostActivo = true;
    private static volatile double probInicioLluviaPorCiclo = 0.035;
    private static volatile double probCaidaObjetoPorCiclo = 0.045;
    private static volatile double probCaidaPersonaPorCiclo = 0.025;

    public static final double DURACION_MIN_LLUVIA_SEG = 65.0;
    public static final double DURACION_MAX_LLUVIA_SEG = 120.0;

    public static final double DURACION_MIN_OBJETO_SEG = 40.0;
    public static final double DURACION_MAX_OBJETO_SEG = 75.0;

    public static final double DURACION_MIN_PERSONA_SEG = 65.0;
    public static final double DURACION_MAX_PERSONA_SEG = 110.0;

    public static final int MAX_INCIDENTES_ESTACION_SIMULTANEOS = 3;

    // ==================== GETTERS / SETTERS DINÁMICOS ====================
    public static double getFactorAceleracion() {
        return factorAceleracion;
    }

    public static void setFactorAceleracion(double factor) {
        factorAceleracion = Math.max(1.0, Math.min(50.0, factor));
    }

    public static long getTickPeriodMillis() {
        return Math.max(15L, Math.round((PASO_SIMULACION_SEG * 1000.0) / factorAceleracion));
    }

    public static boolean isSimulacionPausada() {
        return simulacionPausada;
    }

    public static void setSimulacionPausada(boolean pausada) {
        simulacionPausada = pausada;
    }

    public static boolean isReintegrarAlDepositoEnMartinCarrera() {
        return reintegrarAlDepositoEnMartinCarrera;
    }

    public static void setReintegrarAlDepositoEnMartinCarrera(boolean valor) {
        reintegrarAlDepositoEnMartinCarrera = valor;
    }

    public static double getProbabilidadPerdidaMensajesACL() {
        return probabilidadPerdidaMensajesACL;
    }

    public static void setProbabilidadPerdidaMensajesACL(double prob) {
        probabilidadPerdidaMensajesACL = Math.max(0.0, Math.min(0.50, prob));
    }

    public static long getSemillaGhost() {
        return semillaGhost;
    }

    public static void setSemillaGhost(long semilla) {
        semillaGhost = semilla;
    }

    public static boolean isGhostActivo() {
        return ghostActivo;
    }

    public static void setGhostActivo(boolean activo) {
        ghostActivo = activo;
    }

    public static double getProbInicioLluviaPorCiclo() {
        return probInicioLluviaPorCiclo;
    }

    public static void setProbInicioLluviaPorCiclo(double p) {
        probInicioLluviaPorCiclo = Math.max(0.0, Math.min(1.0, p));
    }

    public static double getProbCaidaObjetoPorCiclo() {
        return probCaidaObjetoPorCiclo;
    }

    public static void setProbCaidaObjetoPorCiclo(double p) {
        probCaidaObjetoPorCiclo = Math.max(0.0, Math.min(1.0, p));
    }

    public static double getProbCaidaPersonaPorCiclo() {
        return probCaidaPersonaPorCiclo;
    }

    public static void setProbCaidaPersonaPorCiclo(double p) {
        probCaidaPersonaPorCiclo = Math.max(0.0, Math.min(1.0, p));
    }

    public static double kmhToKmPerSec(double kmh) {
        return kmh / 3600.0;
    }
}
