package practica04;

import java.io.Serializable;

/**
 * =============================================================================
 * CLASE: Pedido
 * =============================================================================
 * Representa la entidad de un pedido generado por el Agente APP, cumpliendo
 * con los requerimientos RF-05 y RF-19:
 * - Identificador único (ej. "PED-001").
 * - Establecimiento de pizza seleccionado aleatoriamente (Pizza Hut o Little Caesars).
 * - Coordenadas fijas de la tienda y coordenadas aleatorias del cliente en celda transitable.
 * - Marcas de tiempo (timestamps) de creación, preparación, asignación y entrega.
 * - Estados visuales diferenciados para la interfaz gráfica (RF-19).
 * =============================================================================
 */
public class Pedido implements Serializable {

    /**
     * Estados del ciclo de vida del pedido (RF-19):
     * - PENDIENTE: Pedido recién creado por APP.
     * - EN_PREPARACION: Remitido al Shop correspondiente; simulación de cocción en curso.
     * - LISTO: Confirmado por el Shop mediante INFORM; en espera en cola FIFO para Contract Net.
     * - ASIGNADO: Convocatoria Contract Net adjudicada a un Rappi ganador.
     * - ENTREGADO: Entregado exitosamente al cliente y motociclista de vuelta en el Kiosco.
     * - FALLIDO: Destino inaccesible o error insalvable de ruta (RF-04).
     */
    public enum EstadoPedido {
        PENDIENTE,
        EN_PREPARACION,
        LISTO,
        ASIGNADO,
        ENTREGADO,
        FALLIDO
    }

    private final String id;
    private final String tienda;
    private final int tiendaX;
    private final int tiendaY;
    private final int clienteX;
    private final int clienteY;
    private final long timestampCreacion;

    private long timestampListo;
    private long timestampAsignado;
    private long timestampEntregado;

    private EstadoPedido estado;
    private String rappiAsignado;
    private double tiempoEstimado;
    private int distanciaReal;

    /**
     * Constructor del Pedido.
     * @param id Identificador único (ej. "PED-001")
     * @param tienda Nombre del establecimiento ("Pizza Hut" o "Little Caesars")
     * @param tiendaX Coordenada X del establecimiento
     * @param tiendaY Coordenada Y del establecimiento
     * @param clienteX Coordenada X del cliente (celda transitable)
     * @param clienteY Coordenada Y del cliente (celda transitable)
     */
    public Pedido(String id, String tienda, int tiendaX, int tiendaY, int clienteX, int clienteY) {
        this.id = id;
        this.tienda = tienda;
        this.tiendaX = tiendaX;
        this.tiendaY = tiendaY;
        this.clienteX = clienteX;
        this.clienteY = clienteY;
        this.timestampCreacion = System.currentTimeMillis();
        this.estado = EstadoPedido.PENDIENTE;
        this.rappiAsignado = "-";
        this.tiempoEstimado = 0.0;
        this.distanciaReal = 0;
    }

    // --- MÉTODOS GETTERS Y SETTERS ---

    public String getId() {
        return id;
    }

    public String getTienda() {
        return tienda;
    }

    public int getTiendaX() {
        return tiendaX;
    }

    public int getTiendaY() {
        return tiendaY;
    }

    public int getClienteX() {
        return clienteX;
    }

    public int getClienteY() {
        return clienteY;
    }

    public long getTimestampCreacion() {
        return timestampCreacion;
    }

    public long getTimestampListo() {
        return timestampListo;
    }

    public void setTimestampListo(long timestampListo) {
        this.timestampListo = timestampListo;
    }

    public long getTimestampAsignado() {
        return timestampAsignado;
    }

    public void setTimestampAsignado(long timestampAsignado) {
        this.timestampAsignado = timestampAsignado;
    }

    public long getTimestampEntregado() {
        return timestampEntregado;
    }

    public void setTimestampEntregado(long timestampEntregado) {
        this.timestampEntregado = timestampEntregado;
    }

    public EstadoPedido getEstado() {
        return estado;
    }

    public void setEstado(EstadoPedido estado) {
        this.estado = estado;
    }

    public String getRappiAsignado() {
        return rappiAsignado;
    }

    public void setRappiAsignado(String rappiAsignado) {
        this.rappiAsignado = rappiAsignado;
    }

    public double getTiempoEstimado() {
        return tiempoEstimado;
    }

    public void setTiempoEstimado(double tiempoEstimado) {
        this.tiempoEstimado = tiempoEstimado;
    }

    public int getDistanciaReal() {
        return distanciaReal;
    }

    public void setDistanciaReal(int distanciaReal) {
        this.distanciaReal = distanciaReal;
    }

    /**
     * Calcula el tiempo total del ciclo de servicio en segundos desde la creación.
     */
    public long getTiempoTotalSegundos() {
        if (timestampEntregado > timestampCreacion) {
            return (timestampEntregado - timestampCreacion) / 1000L;
        }
        return (System.currentTimeMillis() - timestampCreacion) / 1000L;
    }

    @Override
    public String toString() {
        return String.format("[%s] %s -> (%d,%d) | %s | Rappi: %s",
                id, tienda, clienteX, clienteY, estado, rappiAsignado);
    }
}
