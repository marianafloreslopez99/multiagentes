package mx.ipn.escom.sma.metro4.gui;

import mx.ipn.escom.sma.metro4.config.SimConfig;
import mx.ipn.escom.sma.metro4.metrics.MetricasDesempeno;
import mx.ipn.escom.sma.metro4.model.*;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.Locale;

/**
 * Lienzo gráfico 2D (Sección 2 y 5.4 de la Actividad 3.2):
 * Muestra el trazado proporcional de los 9.3 km de la Línea 4 (Martín Carrera a Santa Anita),
 * las 10 estaciones, las dos vías (Sentido SUR y Sentido NORTE), el depósito en Martín Carrera,
 * los trenes representados como puntos sobre el trazado con su halo de separación de 0.50 km,
 * las perturbaciones por lluvia y los incidentes puntuales por estación y sentido.
 */
public class PanelTrazadoLinea4 extends JPanel {

    private static final Color BG_DARK = new Color(16, 24, 35);
    private static final Color CARD_BG = new Color(26, 37, 52);
    private static final Color L4_TEAL = new Color(42, 183, 202);
    private static final Color VIA_SUR_COLOR = new Color(56, 189, 248);
    private static final Color VIA_NORTE_COLOR = new Color(52, 211, 153);
    private static final Color RAIN_OVERLAY = new Color(59, 130, 246, 38);

    private int animFrame = 0;

    public PanelTrazadoLinea4() {
        setBackground(BG_DARK);
        setPreferredSize(new Dimension(1180, 410));
    }

    public void avanzarAnimacion() {
        animFrame = (animFrame + 1) % 1000;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();

        MetricasDesempeno met = MetricasDesempeno.getInstance();
        boolean lluvia = met.isLluviaActiva();

        // 1. Fondo y efecto visual de lluvia si está activa
        if (lluvia) {
            g2.setColor(RAIN_OVERLAY);
            g2.fillRect(0, 0, w, h);
            g2.setColor(new Color(147, 197, 253, 95));
            g2.setStroke(new BasicStroke(1.2f));
            for (int x = -40; x < w + 40; x += 32) {
                int offset = (animFrame * 7 + x) % h;
                g2.drawLine(x, offset, x - 8, offset + 18);
                int offset2 = (offset + h / 2) % h;
                g2.drawLine(x + 14, offset2, x + 6, offset2 + 18);
            }
        }

        // 2. Encabezado informativo superior
        dibujarEncabezado(g2, w, met);

        // 3. Coordenadas maestras del trazado
        int depotX = 20;
        int depotW = 145;
        int trackStartX = depotX + depotW + 45;
        int trackEndX = w - 65;
        int trackWidthPx = Math.max(300, trackEndX - trackStartX);

        int centerY = h / 2 + 10;
        int viaSurY = centerY - 48;
        int viaNorteY = centerY + 48;

        // 4. Dibujar Depósito de Martín Carrera (izquierda)
        dibujarDepositoMartinCarrera(g2, depotX, centerY - 95, depotW, 190, met.getColaDepositoMartinCarrera());

        // 5. Dibujar bucles de inversión de vía y sentido en terminales (Martín Carrera y Santa Anita)
        g2.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0, new float[]{6f, 5f}, 0));
        g2.setColor(new Color(192, 132, 252, 180));
        // Bucle izquierdo (Martín Carrera)
        g2.draw(new Arc2D.Double(trackStartX - 28, viaSurY, 56, viaNorteY - viaSurY, 90, 180, Arc2D.OPEN));
        // Bucle derecho (Santa Anita)
        g2.draw(new Arc2D.Double(trackEndX - 28, viaSurY, 56, viaNorteY - viaSurY, 270, 180, Arc2D.OPEN));

        // 6. Dibujar las dos vías principales (SUR y NORTE)
        dibujarViasPrincipales(g2, trackStartX, trackEndX, viaSurY, viaNorteY, trackWidthPx);

        // 7. Dibujar las 10 estaciones y sus alertas de incidentes locales
        dibujarEstaciones(g2, trackStartX, trackWidthPx, viaSurY, viaNorteY, centerY, met.getListaEstadosEstaciones());

        // 8. Dibujar los trenes como puntos sobre el trazado + radio de seguridad de 0.50 km
        dibujarTrenesEnTrazado(g2, trackStartX, trackWidthPx, viaSurY, viaNorteY, centerY, met.getListaTelemetriaTrenesOrdenada());

        // 9. Dibujar leyenda inferior de estados y escala
        dibujarLeyendaInferior(g2, w, h, trackWidthPx);

        g2.dispose();
    }

    private void dibujarEncabezado(Graphics2D g2, int w, MetricasDesempeno met) {
        g2.setColor(CARD_BG);
        g2.fill(new RoundRectangle2D.Double(15, 10, w - 30, 44, 12, 12));
        g2.setColor(L4_TEAL);
        g2.setStroke(new BasicStroke(1.5f));
        g2.draw(new RoundRectangle2D.Double(15, 10, w - 30, 44, 12, 12));

        g2.setFont(new Font("SansSerif", Font.BOLD, 14));
        g2.setColor(L4_TEAL);
        g2.drawString("LÍNEA 4 METRO CDMX: MARTÍN CARRERA ↔ SANTA ANITA (9.3 km)", 28, 37);

        // Reloj de simulación y factor de escala
        g2.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2.setColor(Color.WHITE);
        String textoReloj = String.format(Locale.US, "Reloj Sim: %s | Escala: %.0fx",
                met.getRelojFormateado(), SimConfig.getFactorAceleracion());
        g2.drawString(textoReloj, 515, 37);

        // Indicador de clima / régimen de marcha
        int badgeX = w - 305;
        if (met.isLluviaActiva()) {
            g2.setColor(new Color(30, 64, 175));
            g2.fill(new RoundRectangle2D.Double(badgeX, 16, 275, 32, 10, 10));
            g2.setColor(new Color(96, 165, 250));
            g2.draw(new RoundRectangle2D.Double(badgeX, 16, 275, 32, 10, 10));
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            g2.drawString(String.format(Locale.US, "LLUVIA ACTIVA (18 km/h) - %.0fs", met.getTiempoRestanteLluviaSeg()), badgeX + 14, 36);
        } else {
            g2.setColor(new Color(20, 83, 45));
            g2.fill(new RoundRectangle2D.Double(badgeX, 16, 275, 32, 10, 10));
            g2.setColor(new Color(74, 222, 128));
            g2.draw(new RoundRectangle2D.Double(badgeX, 16, 275, 32, 10, 10));
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            g2.drawString("OPERACIÓN NORMAL (36 km/h)", badgeX + 35, 36);
        }
    }

    private void dibujarDepositoMartinCarrera(Graphics2D g2, int x, int y, int w, int h, List<String> colaDeposito) {
        g2.setColor(CARD_BG);
        g2.fill(new RoundRectangle2D.Double(x, y, w, h, 12, 12));
        g2.setColor(new Color(100, 116, 139));
        g2.setStroke(new BasicStroke(1.5f));
        g2.draw(new RoundRectangle2D.Double(x, y, w, h, 12, 12));

        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        g2.setColor(new Color(226, 232, 240));
        g2.drawString("DEPÓSITO M. CARRERA", x + 10, y + 20);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
        g2.setColor(new Color(148, 163, 184));
        g2.drawString("Cola despacho (" + colaDeposito.size() + "/10):", x + 10, y + 36);

        int col = 0;
        int row = 0;
        for (String trenId : colaDeposito) {
            int bx = x + 12 + col * 62;
            int by = y + 46 + row * 26;
            g2.setColor(new Color(51, 65, 85));
            g2.fill(new RoundRectangle2D.Double(bx, by, 56, 20, 6, 6));
            g2.setColor(new Color(148, 163, 184));
            g2.draw(new RoundRectangle2D.Double(bx, by, 56, 20, 6, 6));
            g2.setFont(new Font("Monospaced", Font.BOLD, 10));
            g2.setColor(Color.WHITE);
            String corto = trenId.replace("Tren-", "T");
            g2.drawString(corto, bx + 16, by + 14);
            col++;
            if (col >= 2) {
                col = 0;
                row++;
            }
        }
        if (colaDeposito.isEmpty()) {
            g2.setFont(new Font("SansSerif", Font.ITALIC, 11));
            g2.setColor(new Color(74, 222, 128));
            g2.drawString("10/10 trenes en línea", x + 14, y + 95);
        }
    }

    private void dibujarViasPrincipales(Graphics2D g2, int startX, int endX, int viaSurY, int viaNorteY, int widthPx) {
        // Etiquetas de sentido
        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        g2.setColor(VIA_SUR_COLOR);
        g2.drawString("VÍA SUR (Martín Carrera → Santa Anita) >>>", startX, viaSurY - 30);

        g2.setColor(VIA_NORTE_COLOR);
        g2.drawString("<<< VÍA NORTE (Santa Anita → Martín Carrera)", startX, viaNorteY + 42);

        // Líneas de vía
        g2.setStroke(new BasicStroke(5.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(new Color(30, 58, 95));
        g2.drawLine(startX, viaSurY, endX, viaSurY);
        g2.setColor(new Color(20, 70, 60));
        g2.drawLine(startX, viaNorteY, endX, viaNorteY);

        g2.setStroke(new BasicStroke(2.2f));
        g2.setColor(VIA_SUR_COLOR);
        g2.drawLine(startX, viaSurY, endX, viaSurY);
        g2.setColor(VIA_NORTE_COLOR);
        g2.drawLine(startX, viaNorteY, endX, viaNorteY);
    }

    private void dibujarEstaciones(Graphics2D g2, int startX, int widthPx, int viaSurY, int viaNorteY,
                                   int centerY, List<EstadoEstacionSnapshot> estaciones) {
        for (int i = 0; i < Linea4Mapa.ESTACIONES.size(); i++) {
            EstacionInfo est = Linea4Mapa.ESTACIONES.get(i);
            int x = kmToPixelX(est.getKmAcumulado(), startX, widthPx);

            // Conector vertical de la estación entre ambas vías
            g2.setStroke(new BasicStroke(1.5f));
            g2.setColor(new Color(71, 85, 105));
            g2.drawLine(x, viaSurY - 8, x, viaNorteY + 8);

            // Verificar si hay incidente activo en SUR o NORTE en esta estación
            EstadoEstacionSnapshot snap = (i < estaciones.size()) ? estaciones.get(i) : null;
            boolean incSur = snap != null && snap.isViaSurSuspendida();
            boolean incNorte = snap != null && snap.isViaNorteSuspendida();

            // Nodo en Vía Sur
            g2.setColor(incSur ? new Color(239, 68, 68) : Color.WHITE);
            g2.fill(new Ellipse2D.Double(x - 6, viaSurY - 6, 12, 12));
            g2.setColor(incSur ? new Color(254, 202, 202) : L4_TEAL);
            g2.setStroke(new BasicStroke(2.0f));
            g2.draw(new Ellipse2D.Double(x - 6, viaSurY - 6, 12, 12));

            // Nodo en Vía Norte
            g2.setColor(incNorte ? new Color(239, 68, 68) : Color.WHITE);
            g2.fill(new Ellipse2D.Double(x - 6, viaNorteY - 6, 12, 12));
            g2.setColor(incNorte ? new Color(254, 202, 202) : L4_TEAL);
            g2.draw(new Ellipse2D.Double(x - 6, viaNorteY - 6, 12, 12));

            // Nombre de estación y kilometraje en la franja central (alternando alturas para legibilidad)
            int labelY = (i % 2 == 0) ? (centerY - 6) : (centerY + 14);
            g2.setFont(new Font("SansSerif", Font.BOLD, 10));
            g2.setColor(new Color(241, 245, 249));
            FontMetrics fm = g2.getFontMetrics();
            int textW = fm.stringWidth(est.getNombre());
            g2.drawString(est.getNombre(), x - textW / 2, labelY);

            g2.setFont(new Font("Monospaced", Font.PLAIN, 9));
            g2.setColor(new Color(148, 163, 184));
            String kmStr = String.format(Locale.US, "%.1fkm", est.getKmAcumulado());
            int kmW = g2.getFontMetrics().stringWidth(kmStr);
            g2.drawString(kmStr, x - kmW / 2, labelY + 11);

            // Mostrar distancia inter-estación en metros
            if (i > 0) {
                EstacionInfo prev = Linea4Mapa.ESTACIONES.get(i - 1);
                int prevX = kmToPixelX(prev.getKmAcumulado(), startX, widthPx);
                int midX = (prevX + x) / 2;
                String distM = est.getDistanciaAnteriorM() + "m";
                g2.setFont(new Font("SansSerif", Font.PLAIN, 9));
                g2.setColor(new Color(100, 116, 139));
                g2.drawString(distM, midX - 14, viaSurY - 10);
            }

            // Dibujar alerta visual si hay incidente puntual activo en la estación
            if (incSur && snap != null && !snap.getIncidentesSur().isEmpty()) {
                IncidenteActivo inc = snap.getIncidentesSur().get(0);
                String tag = (inc.getTipo() == TipoIncidente.CAIDA_PERSONA ? "PERSONA" : "OBJETO")
                        + " (" + snap.getIncidentesSur().size() + ") "
                        + String.format(Locale.US, "%.0fs", inc.getTiempoRestanteSim());
                dibujarAlertaIncidente(g2, x, viaSurY - 52, tag);
            }
            if (incNorte && snap != null && !snap.getIncidentesNorte().isEmpty()) {
                IncidenteActivo inc = snap.getIncidentesNorte().get(0);
                String tag = (inc.getTipo() == TipoIncidente.CAIDA_PERSONA ? "PERSONA" : "OBJETO")
                        + " (" + snap.getIncidentesNorte().size() + ") "
                        + String.format(Locale.US, "%.0fs", inc.getTiempoRestanteSim());
                dibujarAlertaIncidente(g2, x, viaNorteY + 50, tag);
            }
        }
    }

    private void dibujarAlertaIncidente(Graphics2D g2, int centerX, int y, String texto) {
        g2.setFont(new Font("SansSerif", Font.BOLD, 10));
        int tw = g2.getFontMetrics().stringWidth(texto) + 12;
        int bx = centerX - tw / 2;
        g2.setColor(new Color(185, 28, 28));
        g2.fill(new RoundRectangle2D.Double(bx, y - 13, tw, 18, 6, 6));
        g2.setColor(new Color(252, 165, 165));
        g2.setStroke(new BasicStroke(1.2f));
        g2.draw(new RoundRectangle2D.Double(bx, y - 13, tw, 18, 6, 6));
        g2.setColor(Color.WHITE);
        g2.drawString(texto, bx + 6, y);
    }

    private void dibujarTrenesEnTrazado(Graphics2D g2, int startX, int widthPx, int viaSurY, int viaNorteY,
                                        int centerY, List<TelemetriaTren> trenes) {
        // Radio visual equivalente a la mitad de la separación mínima de 0.50 km
        int radioSeguridadPx = Math.max(8, (int) Math.round((SimConfig.SEPARACION_MINIMA_KM / SimConfig.LONGITUD_TOTAL_KM) * widthPx));

        for (TelemetriaTren t : trenes) {
            if (t.getEstado() == EstadoTren.EN_DEPOSITO) {
                continue;
            }

            int x = kmToPixelX(t.getPosicionKm(), startX, widthPx);
            int y;
            if (t.getEstado() == EstadoTren.CAMBIANDO_SENTIDO) {
                y = centerY;
                if (t.getEstacionActualIdx() == 9) {
                    x += 22;
                } else if (t.getEstacionActualIdx() == 0) {
                    x -= 22;
                }
            } else {
                y = (t.getSentido() == Sentido.SUR) ? viaSurY : viaNorteY;
            }

            Color colorTren = obtenerColorEstadoTren(t.getEstado());

            // Halo traslúcido de margen de separación (0.50 km)
            g2.setColor(new Color(colorTren.getRed(), colorTren.getGreen(), colorTren.getBlue(), 40));
            g2.fill(new Ellipse2D.Double(x - radioSeguridadPx / 2.0, y - 14, radioSeguridadPx, 28));
            g2.setColor(new Color(colorTren.getRed(), colorTren.getGreen(), colorTren.getBlue(), 110));
            g2.setStroke(new BasicStroke(1.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0, new float[]{3f, 3f}, 0));
            g2.draw(new Ellipse2D.Double(x - radioSeguridadPx / 2.0, y - 14, radioSeguridadPx, 28));

            // Punto representativo del tren sobre el trazado (Sección 2)
            g2.setColor(colorTren);
            g2.fill(new Ellipse2D.Double(x - 8, y - 8, 16, 16));
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.8f));
            g2.draw(new Ellipse2D.Double(x - 8, y - 8, 16, 16));

            // Etiqueta compacta del tren (T01..T10) y su posición
            String corto = String.format("T%02d", t.getNumeroTren());
            g2.setFont(new Font("Monospaced", Font.BOLD, 10));
            int labelY = (t.getSentido() == Sentido.SUR) ? (y - 13) : (y + 21);
            g2.setColor(Color.WHITE);
            g2.drawString(corto, x - 10, labelY);
        }
    }

    private void dibujarLeyendaInferior(Graphics2D g2, int w, int h, int trackWidthPx) {
        int y = h - 32;
        g2.setColor(CARD_BG);
        g2.fill(new RoundRectangle2D.Double(15, y - 16, w - 30, 36, 10, 10));

        Object[][] items = {
            {"Normal (36 km/h)", new Color(34, 197, 94)},
            {"Marcha Lenta Lluvia (18 km/h)", new Color(56, 189, 248)},
            {"Preventiva Proximidad (18 km/h)", new Color(250, 204, 21)},
            {"En Estación (Parada 20s)", new Color(99, 102, 241)},
            {"Alto por Seguridad (<0.5 km)", new Color(249, 115, 22)},
            {"Suspendido por Incidente", new Color(239, 68, 68)},
            {"Cambiando Vía/Sentido", new Color(192, 132, 252)}
        };

        int x = 28;
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        for (Object[] it : items) {
            String label = (String) it[0];
            Color c = (Color) it[1];
            g2.setColor(c);
            g2.fill(new Ellipse2D.Double(x, y - 5, 11, 11));
            g2.setColor(Color.WHITE);
            g2.drawString(label, x + 15, y + 5);
            x += g2.getFontMetrics().stringWidth(label) + 30;
        }
    }

    private int kmToPixelX(double km, int startX, int widthPx) {
        double ratio = Math.max(0.0, Math.min(1.0, km / SimConfig.LONGITUD_TOTAL_KM));
        return startX + (int) Math.round(ratio * widthPx);
    }

    public static Color obtenerColorEstadoTren(EstadoTren estado) {
        if (estado == null) return Color.GRAY;
        switch (estado) {
            case EN_CIRCULACION_NORMAL:
                return new Color(34, 197, 94);
            case EN_MARCHA_LENTA_LLUVIA:
                return new Color(56, 189, 248);
            case EN_MARCHA_PREVENTIVA:
                return new Color(250, 204, 21);
            case DETENIDO_EN_ESTACION:
                return new Color(99, 102, 241);
            case DETENIDO_POR_SEGURIDAD:
                return new Color(249, 115, 22);
            case DETENIDO_POR_INCIDENTE:
                return new Color(239, 68, 68);
            case CAMBIANDO_SENTIDO:
                return new Color(192, 132, 252);
            default:
                return new Color(148, 163, 184);
        }
    }
}
