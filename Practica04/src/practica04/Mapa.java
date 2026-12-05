package practica04;

import java.awt.Point;
import java.util.*;

/**
 * =============================================================================
 * CLASE: Mapa
 * =============================================================================
 * Representa el entorno de la ciudad modelado mediante una cuadrícula de 30x30
 * celdas según los requerimientos RF-01, RF-02 y RF-04.
 *
 * CRITERIO ESTRICTO DE TRANSITABILIDAD:
 * -------------------------------------
 * - Lugares INACCESIBLES ('0'):
 *   1. Recuadros negros/grises oscuros (edificios y manzanas construidas).
 *   2. Recuadros verdes con árboles (jardines, parques y zonas arboladas).
 * - Lugares TRANSITABLES ('1'):
 *   Calles de asfalto blanco/gris claro donde transitan los motociclistas.
 *
 * ALINEACIÓN GEOMÉTRICA CON mapa.png:
 * -----------------------------------
 * La imagen oficial mapa.png mide 994x1042 píxeles y cuenta con bordes exteriores
 * azules con numeración del 1 al 30.
 * La cuadrícula real de la ciudad se encuentra en el rectángulo:
 *   X: de 43.0 a 984.0 píxeles (ancho neto = 941 px)
 *   Y: de 34.0 a 1034.0 píxeles (alto neto = 1000 px)
 * Cada una de las 30 celdas tiene dimensiones exactas:
 *   Ancho celda = 941.0 / 30 = 31.3667 px
 *   Alto celda = 1000.0 / 30 = 33.3333 px
 * =============================================================================
 */
public class Mapa {

    /** Dimensión de la cuadrícula: 30 filas x 30 columnas (RF-01) */
    public static final int TAMANIO = 30;

    /** Límites en píxeles del tablero interno dentro de mapa.png (994x1042) */
    public static final double IMG_ORIG_W = 994.0;
    public static final double IMG_ORIG_H = 1042.0;
    public static final double BOARD_X0 = 43.0;
    public static final double BOARD_Y0 = 34.0;
    public static final double BOARD_X1 = 984.0;
    public static final double BOARD_Y1 = 1034.0;

    /** Posición fija y transitable del Kiosco central (RF-02): base de los motociclistas */
    public static final Point POS_KIOSCO = new Point(15, 16);

    /** Posición fija y transitable de Pizza Hut (RF-02) */
    public static final Point POS_PIZZA_HUT = new Point(4, 6);

    /** Posición fija y transitable de Little Caesars (RF-02) */
    public static final Point POS_LITTLE_CAESARS = new Point(27, 18);

    /**
     * Matriz de 30 filas x 30 columnas calibrada píxel a píxel sobre mapa.png:
     * '1' = Asfalto de calle (transitable).
     * '0' = Recuadro negro (edificio) o verde (árboles) (INACCESIBLE).
     */
    private static final String[] GRID_DATA = {
        "000001000100010000010000010001", // Fila 1: Arboleda (1-5), calle (6), edificios, calle (10), etc.
        "000001000100010000010000010001", // Fila 2
        "000001000100011111111111111111", // Fila 3: Calle horizontal ancha
        "000001000100010000010000010000", // Fila 4
        "111111000111110000010000010000", // Fila 5: Calle y acceso Pizza Hut
        "011111111100010000010000010000", // Fila 6: Entrada Pizza Hut en (4,6)
        "010001000100010000010000011111", // Fila 7
        "010001000100010000010001110000", // Fila 8: Parque central (16-18)
        "010001000100010001111110010000", // Fila 9
        "111111111100010000010010010000", // Fila 10: Calle transversal
        "000001000111110000010010011111", // Fila 11
        "000001000100010000011111110000", // Fila 12
        "000001000100011111010000010000", // Fila 13
        "000001000100010001010000010000", // Fila 14
        "011111111111111111111111110000", // Fila 15: Calle principal central del Kiosco
        "000001000010111111010000011111", // Fila 16: Kiosco en (15,16)
        "111001000010010011010000010000", // Fila 17
        "001111000010010001010000011110", // Fila 18: Acceso Little Caesars en (27,18)
        "000001111110010001010000011110", // Fila 19
        "000111000010011111010000010000", // Fila 20
        "000101000011110001111111111000", // Fila 21
        "000101111110010001010000010000", // Fila 22
        "001111000010011111010000010000", // Fila 23
        "000001000010010001010000010000", // Fila 24
        "001001000111110001110000011111", // Fila 25
        "001001000100010000010000010000", // Fila 26
        "111111111100010000011111110000", // Fila 27: Calle transversal inferior
        "000001000100010000010000010000", // Fila 28
        "000001000100010000010000010000", // Fila 29
        "000001000100011111110000010000"  // Fila 30
    };

    /** Matriz booleana indexada [x-1][y-1] donde true = transitable y false = obstáculo */
    private final boolean[][] transitable = new boolean[TAMANIO][TAMANIO];

    /** Lista de puntos (X, Y) correspondientes a calles transitables (1 a 30) */
    private final List<Point> celdasTransitables = new ArrayList<>();

    /** Lista de puntos (X, Y) correspondientes a obstáculos (edificios y árboles) */
    private final List<Point> celdasObstaculos = new ArrayList<>();

    /**
     * Constructor del Mapa:
     * Configura la transitabilidad asegurando que edificios y árboles sean estrictamente
     * inaccesibles ('0'), y que solo las calles asfaltadas ('1') permitan paso.
     */
    public Mapa() {
        for (int y = 0; y < TAMANIO; y++) {
            String row = GRID_DATA[y];
            for (int x = 0; x < TAMANIO; x++) {
                boolean esCalle = (x < row.length() && row.charAt(x) == '1');
                int cx = x + 1; // Coordenadas 1 a 30
                int cy = y + 1;

                // Asegurar transitabilidad de los puntos de interés fijados
                if ((cx == POS_KIOSCO.x && cy == POS_KIOSCO.y) ||
                    (cx == POS_PIZZA_HUT.x && cy == POS_PIZZA_HUT.y) ||
                    (cx == POS_LITTLE_CAESARS.x && cy == POS_LITTLE_CAESARS.y)) {
                    esCalle = true;
                }

                transitable[x][y] = esCalle;
                if (esCalle) {
                    celdasTransitables.add(new Point(cx, cy));
                } else {
                    celdasObstaculos.add(new Point(cx, cy));
                }
            }
        }
    }

    /**
     * Verifica si una coordenada específica (1 a 30) es transitable o un obstáculo.
     * @param x Columna (1 a 30)
     * @param y Fila (1 a 30)
     * @return true si es calle transitable; false si es edificio oscuro o parque con árboles.
     */
    public boolean esTransitable(int x, int y) {
        if (x < 1 || x > TAMANIO || y < 1 || y > TAMANIO) return false;
        return transitable[x - 1][y - 1];
    }

    /**
     * Retorna todas las celdas transitables (todas interconectadas por calles).
     */
    public List<Point> getCeldasTransitables() {
        return celdasTransitables;
    }

    /**
     * Retorna todas las celdas no transitables (edificios negros y árboles).
     */
    public List<Point> getCeldasObstaculos() {
        return celdasObstaculos;
    }

    /**
     * Genera un destino aleatorio estrictamente en una celda transitable (RF-04),
     * garantizando que nunca caiga en edificios negros ni en árboles.
     */
    public Point generarDestinoClienteAleatorio(Random rnd) {
        List<Point> candidatos = new ArrayList<>();
        for (Point p : celdasTransitables) {
            if (!p.equals(POS_KIOSCO) && !p.equals(POS_PIZZA_HUT) && !p.equals(POS_LITTLE_CAESARS)) {
                candidatos.add(p);
            }
        }
        if (candidatos.isEmpty()) {
            return new Point(POS_KIOSCO.x, POS_KIOSCO.y);
        }
        return candidatos.get(rnd.nextInt(candidatos.size()));
    }

    /**
     * Serializa los obstáculos en formato "x1,y1;x2,y2;...;xn,yn" para Prolog.
     */
    public String generarCadenaObstaculos() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < celdasObstaculos.size(); i++) {
            Point p = celdasObstaculos.get(i);
            sb.append(p.x).append(",").append(p.y);
            if (i < celdasObstaculos.size() - 1) {
                sb.append(";");
            }
        }
        return sb.toString();
    }
}
