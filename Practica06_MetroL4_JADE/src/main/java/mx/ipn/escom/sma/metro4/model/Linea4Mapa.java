package mx.ipn.escom.sma.metro4.model;

import mx.ipn.escom.sma.metro4.config.SimConfig;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Catálogo oficial del trazado de la Línea 4 del Metro de la Ciudad de México
 * según la Tabla de la Sección 3 de la Actividad 3.2.
 */
public final class Linea4Mapa {

    public static final List<EstacionInfo> ESTACIONES = Collections.unmodifiableList(Arrays.asList(
        new EstacionInfo(1,  "Martín Carrera",  0,    0.0, SimConfig.getNombreAgenteEstacion(0)),
        new EstacionInfo(2,  "Talismán",        1300, 1.3, SimConfig.getNombreAgenteEstacion(1)),
        new EstacionInfo(3,  "Bondojito",       1100, 2.4, SimConfig.getNombreAgenteEstacion(2)),
        new EstacionInfo(4,  "Consulado",       800,  3.2, SimConfig.getNombreAgenteEstacion(3)),
        new EstacionInfo(5,  "Canal del Norte", 1000, 4.2, SimConfig.getNombreAgenteEstacion(4)),
        new EstacionInfo(6,  "Morelos",         1100, 5.3, SimConfig.getNombreAgenteEstacion(5)),
        new EstacionInfo(7,  "Candelaria",      1100, 6.4, SimConfig.getNombreAgenteEstacion(6)),
        new EstacionInfo(8,  "Fray Servando",   900,  7.3, SimConfig.getNombreAgenteEstacion(7)),
        new EstacionInfo(9,  "Jamaica",         1100, 8.4, SimConfig.getNombreAgenteEstacion(8)),
        new EstacionInfo(10, "Santa Anita",     900,  9.3, SimConfig.getNombreAgenteEstacion(9))
    ));

    private Linea4Mapa() {
    }

    public static EstacionInfo getEstacion(int indice) {
        if (indice < 0 || indice >= ESTACIONES.size()) {
            throw new IllegalArgumentException("Índice de estación fuera de rango: " + indice);
        }
        return ESTACIONES.get(indice);
    }

    public static EstacionInfo getEstacionMasCercana(double posicionKm) {
        EstacionInfo mejor = ESTACIONES.get(0);
        double minDiff = Math.abs(posicionKm - mejor.getKmAcumulado());
        for (EstacionInfo est : ESTACIONES) {
            double diff = Math.abs(posicionKm - est.getKmAcumulado());
            if (diff < minDiff) {
                minDiff = diff;
                mejor = est;
            }
        }
        return mejor;
    }

    /**
     * Calcula la distancia de avance (en km, siempre >= 0 si 'adelante' va delante de 'atras')
     * entre dos trenes que circulan en el mismo sentido.
     */
    public static double calcularSeparacionMismoSentido(double kmLider, double kmSeguidor, Sentido sentido) {
        if (sentido == Sentido.SUR) {
            return kmLider - kmSeguidor;
        } else {
            return kmSeguidor - kmLider;
        }
    }
}
