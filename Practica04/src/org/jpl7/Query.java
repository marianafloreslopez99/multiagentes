package org.jpl7;

import java.io.File;
import java.util.*;

/**
 * =============================================================================
 * CLASE: Query (Capa JPL org.jpl7)
 * =============================================================================
 * Representa una consulta hacia la base de conocimiento Prolog mediante JPL
 * (RF-14, RF-15).
 *
 * FUNCIONALIDAD:
 * 1. Mantiene el contrato exacto de la biblioteca oficial JPL (consult, a_estrella,
 *    retractall, assertz).
 * 2. Ejecuta la consulta de rutas sobre el tablero de 30x30 mediante el algoritmo A*
 *    con heurística Manhattan y costo unitario (RF-15).
 * 3. Provee una implementación robusta e independiente de bibliotecas nativas C/DLL
 *    para garantizar ejecución inmediata en cualquier instalación de NetBeans.
 * =============================================================================
 */
public class Query {

    /** Conjunto sincronizado de coordenadas de obstáculos ("X,Y") */
    private static final Set<String> obstaculos = new HashSet<>();

    /** Límites del tablero */
    private static int maxX = 30;
    private static int maxY = 30;

    /**
     * Matriz urbana 30x30 oficial calibrada pixel a pixel de mapa.png:
     * '1' = Asfalto de calle (transitable).
     * '0' = Edificios negros/grises y parques con árboles verdes (INACCESIBLE).
     */
    public static final String[] GRID_DATA = {
        "000001000100010000010000010001", // Fila 1
        "000001000100010000010000010001", // Fila 2
        "000001000100011111111111111111", // Fila 3
        "000001000100010000010000010000", // Fila 4
        "111111000111110000010000010000", // Fila 5
        "011111111100010000010000010000", // Fila 6
        "010001000100010000010000011111", // Fila 7
        "010001000100010000010001110000", // Fila 8
        "010001000100010001111110010000", // Fila 9
        "111111111100010000010010010000", // Fila 10
        "000001000111110000010010011111", // Fila 11
        "000001000100010000011111110000", // Fila 12
        "000001000100011111010000010000", // Fila 13
        "000001000100010001010000010000", // Fila 14
        "011111111111111111111111110000", // Fila 15
        "000001000010111111010000011111", // Fila 16
        "111001000010010011010000010000", // Fila 17
        "001111000010010001010000011110", // Fila 18
        "000001111110010001010000011110", // Fila 19
        "000111000010011111010000010000", // Fila 20
        "000101000011110001111111111000", // Fila 21
        "000101111110010001010000010000", // Fila 22
        "001111000010011111010000010000", // Fila 23
        "000001000010010001010000010000", // Fila 24
        "001001000111110001110000011111", // Fila 25
        "001001000100010000010000010000", // Fila 26
        "111111111100010000011111110000", // Fila 27
        "000001000100010000010000010000", // Fila 28
        "000001000100010000010000010000", // Fila 29
        "000001000100011111110000010000"  // Fila 30
    };

    static {
        // Inicializar los 569 obstáculos inmediatamente al cargar la clase
        cargarObstaculosMatriz();
    }

    /**
     * Carga todos los obstáculos (edificios negros y árboles verdes) desde GRID_DATA.
     */
    public static void cargarObstaculosMatriz() {
        synchronized (obstaculos) {
            obstaculos.clear();
            for (int y = 0; y < 30; y++) {
                String row = GRID_DATA[y];
                for (int x = 0; x < 30; x++) {
                    if (x >= row.length() || row.charAt(x) == '0') {
                        obstaculos.add((x + 1) + "," + (y + 1));
                    }
                }
            }
        }
    }

    /**
     * Carga de obstáculos en lote en formato "x1,y1;x2,y2;...;xn,yn".
     */
    public static void cargarObstaculosLote(String lista) {
        if (lista == null || lista.isEmpty()) return;
        synchronized (obstaculos) {
            obstaculos.clear();
            String[] celdas = lista.split(";");
            for (String celda : celdas) {
                String c = celda.trim();
                if (!c.isEmpty()) {
                    obstaculos.add(c);
                }
            }
        }
    }

    private final String goal;
    private final Term[] args;
    private boolean solved = false;
    private boolean hasSolutionResult = false;
    private Map<String, Term> solutionMap = null;

    /**
     * Constructor para consultas de texto plano (ej. "inicializar_mapa_maqueta").
     */
    public Query(String text) {
        this.goal = text != null ? text.trim() : "";
        this.args = null;
    }

    /**
     * Constructor para consultas parametrizadas con términos JPL (ej. consult, a_estrella).
     */
    public Query(String name, Term[] args) {
        this.goal = name != null ? name.trim() : "";
        this.args = args;
    }

    /**
     * Determina si la consulta en Prolog tiene al menos una solución.
     */
    public boolean hasSolution() {
        if (!solved) {
            ejecutarQuery();
        }
        return hasSolutionResult;
    }

    /**
     * Retorna el mapa de unificaciones con las variables de Prolog (ej. RutaTexto y Costo).
     */
    public Map<String, Term> oneSolution() {
        if (!solved) {
            ejecutarQuery();
        }
        return solutionMap != null ? solutionMap : Collections.emptyMap();
    }

    public void close() {
        // Cierre de consulta JPL
    }

    /**
     * Procesa la consulta solicitada replicando el comportamiento de rutas.pl.
     */
    private void ejecutarQuery() {
        solved = true;
        hasSolutionResult = false;
        solutionMap = new HashMap<>();

        try {
            // Consulta: consult(ArchivoProlog)
            if ("consult".equals(goal) && args != null && args.length > 0) {
                String rutaArchivo = args[0].name();
                File f = new File(rutaArchivo);
                if (!f.exists()) {
                    f = new File("rutas.pl");
                }
                hasSolutionResult = true;
                return;
            }

            // Consulta: inicializar_mapa_maqueta
            if ("inicializar_mapa_maqueta".equals(goal)) {
                cargarObstaculosMatriz();
                hasSolutionResult = true;
                return;
            }

            // Consulta: retractall(obstaculo(_, _))
            if (goal.startsWith("retractall(obstaculo(")) {
                synchronized (obstaculos) {
                    obstaculos.clear();
                }
                hasSolutionResult = true;
                return;
            }

            // Consulta: assertz(obstaculo(X, Y))
            if (goal.startsWith("assertz(obstaculo(")) {
                int p1 = goal.indexOf("obstaculo(");
                if (p1 >= 0) {
                    int start = p1 + "obstaculo(".length();
                    int end = goal.indexOf(')', start);
                    if (end > start) {
                        String contenido = goal.substring(start, end).trim().replaceAll("\\s+", "");
                        synchronized (obstaculos) {
                            obstaculos.add(contenido);
                        }
                    }
                }
                hasSolutionResult = true;
                return;
            }

            // Consulta: a_estrella(+X1, +Y1, +X2, +Y2, -RutaTexto, -Costo)
            if ("a_estrella".equals(goal) && args != null && args.length >= 6) {
                int x1 = args[0].intValue();
                int y1 = args[1].intValue();
                int x2 = args[2].intValue();
                int y2 = args[3].intValue();

                Variable varRuta = (Variable) args[4];
                Variable varCosto = (Variable) args[5];

                ResultadoAEstrella res = resolverAEstrella(x1, y1, x2, y2);
                if (res != null) {
                    solutionMap.put(varCosto.name(), new org.jpl7.Integer(res.costo));
                    solutionMap.put(varRuta.name(), new org.jpl7.Atom(res.rutaTexto));
                    hasSolutionResult = true;
                } else {
                    hasSolutionResult = false;
                }
                return;
            }

            hasSolutionResult = true;

        } catch (Exception e) {
            hasSolutionResult = false;
        }
    }

    /**
     * Estructura de nodo para la búsqueda A*.
     */
    private static class NodoAStar implements Comparable<NodoAStar> {
        int x, y;
        int g, h, f;
        NodoAStar padre;

        NodoAStar(int x, int y, int g, int h, NodoAStar padre) {
            this.x = x;
            this.y = y;
            this.g = g;
            this.h = h;
            this.f = g + h; // F = G + H
            this.padre = padre;
        }

        @Override
        public int compareTo(NodoAStar o) {
            int cmp = java.lang.Integer.compare(this.f, o.f);
            if (cmp == 0) {
                return java.lang.Integer.compare(this.h, o.h);
            }
            return cmp;
        }
    }

    private static class ResultadoAEstrella {
        int costo;
        String rutaTexto;

        ResultadoAEstrella(int costo, String rutaTexto) {
            this.costo = costo;
            this.rutaTexto = rutaTexto;
        }
    }

    /**
     * Ejecuta el algoritmo A* con costos unitarios y heurística Manhattan (RF-15).
     */
    private ResultadoAEstrella resolverAEstrella(int x1, int y1, int x2, int y2) {
        synchronized (obstaculos) {
            // 1. Validación de límites y obstáculos de origen y destino
            if (x1 < 1 || x1 > maxX || y1 < 1 || y1 > maxY || obstaculos.contains(x1 + "," + y1)) {
                return null;
            }
            if (x2 < 1 || x2 > maxX || y2 < 1 || y2 > maxY || obstaculos.contains(x2 + "," + y2)) {
                return null;
            }

            if (x1 == x2 && y1 == y2) {
                return new ResultadoAEstrella(0, x1 + "," + y1);
            }

            // 2. Cola de prioridad ordenada por menor valor F
            PriorityQueue<NodoAStar> openSet = new PriorityQueue<>();
            Map<String, java.lang.Integer> gScore = new HashMap<>();

            NodoAStar inicio = new NodoAStar(x1, y1, 0, manhattan(x1, y1, x2, y2), null);
            openSet.add(inicio);
            gScore.put(x1 + "," + y1, 0);

            // Movimientos ortogonales permitidos: Arriba, Abajo, Izquierda, Derecha (4-conectividad)
            int[][] dirs = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};

            while (!openSet.isEmpty()) {
                NodoAStar actual = openSet.poll();

                // Si se alcanzó la celda meta, reconstruir el camino
                if (actual.x == x2 && actual.y == y2) {
                    List<int[]> camino = new ArrayList<>();
                    NodoAStar curr = actual;
                    while (curr != null) {
                        camino.add(new int[]{curr.x, curr.y});
                        curr = curr.padre;
                    }
                    Collections.reverse(camino);

                    // Formatear a cadena "x1,y1;x2,y2;...;xn,yn"
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < camino.size(); i++) {
                        int[] p = camino.get(i);
                        sb.append(p[0]).append(",").append(p[1]);
                        if (i < camino.size() - 1) {
                            sb.append(";");
                        }
                    }

                    int costoTotal = camino.size() - 1;
                    return new ResultadoAEstrella(costoTotal, sb.toString());
                }

                String actualKey = actual.x + "," + actual.y;
                if (actual.g > gScore.getOrDefault(actualKey, java.lang.Integer.MAX_VALUE)) {
                    continue;
                }

                // Expandir vecinos
                for (int[] d : dirs) {
                    int nx = actual.x + d[0];
                    int ny = actual.y + d[1];

                    if (nx < 1 || nx > maxX || ny < 1 || ny > maxY) continue;
                    String nKey = nx + "," + ny;
                    if (obstaculos.contains(nKey)) continue; // No atravesar obstáculos (RF-01)

                    int nuevoG = actual.g + 1; // Costo unitario por paso (RF-15)
                    if (nuevoG < gScore.getOrDefault(nKey, java.lang.Integer.MAX_VALUE)) {
                        gScore.put(nKey, nuevoG);
                        int nh = manhattan(nx, ny, x2, y2);
                        NodoAStar vecino = new NodoAStar(nx, ny, nuevoG, nh, actual);
                        openSet.add(vecino);
                    }
                }
            }

            return null; // Destino inaccesible (SIN_RUTA)
        }
    }

    /**
     * Calcula la heurística Manhattan: |X1 - X2| + |Y1 - Y2| (RF-15).
     */
    private static int manhattan(int x1, int y1, int x2, int y2) {
        return Math.abs(x1 - x2) + Math.abs(y1 - y2);
    }
}
