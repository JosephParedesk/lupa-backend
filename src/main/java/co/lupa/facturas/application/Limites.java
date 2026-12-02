package co.lupa.facturas.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

/**
 * Cuántas lecturas con IA se permiten por día: por visitante y en total. La demo es pública y
 * cada lectura cuesta; además del tope de gasto en la consola de Anthropic, esto evita que un
 * solo visitante o un robot agote el presupuesto.
 *
 * ponytail: cuenta en memoria de este proceso; se reinicia si el servidor se reinicia y no
 * sirve con varios servidores. Con más tráfico, llevar la cuenta en Redis o en la base.
 */
public class Limites {

    private static final ZoneId COLOMBIA = ZoneId.of("America/Bogota");

    private final int porVisitante;
    private final int porDia;
    private final Clock reloj;
    private LocalDate dia;
    private final Map<String, Integer> usados = new HashMap<>();
    private int total;

    public Limites(int porVisitante, int porDia, Clock reloj) {
        this.porVisitante = porVisitante;
        this.porDia = porDia;
        this.reloj = reloj;
    }

    /** Reserva una lectura para el visitante o explica por qué no se puede. */
    public synchronized void reservar(String visitante) {
        reiniciarSiCambioElDia();
        if (total >= porDia) {
            throw new LimiteAlcanzado("La demo ya leyó las " + porDia + " facturas de hoy. Prueba con las facturas de ejemplo o vuelve mañana.");
        }
        int suyas = usados.getOrDefault(visitante, 0);
        if (suyas >= porVisitante) {
            throw new LimiteAlcanzado("Ya leíste " + porVisitante + " facturas hoy. Las de ejemplo siguen disponibles.");
        }
        usados.put(visitante, suyas + 1);
        total++;
    }

    /** Si la lectura falló, no cuenta. */
    public synchronized void devolver(String visitante) {
        usados.computeIfPresent(visitante, (k, v) -> v > 1 ? v - 1 : null);
        total = Math.max(0, total - 1);
    }

    public synchronized int restantes(String visitante) {
        reiniciarSiCambioElDia();
        return Math.max(0, Math.min(porVisitante - usados.getOrDefault(visitante, 0), porDia - total));
    }

    private void reiniciarSiCambioElDia() {
        LocalDate hoy = LocalDate.now(reloj.withZone(COLOMBIA));
        if (!hoy.equals(dia)) {
            dia = hoy;
            usados.clear();
            total = 0;
        }
    }
}
