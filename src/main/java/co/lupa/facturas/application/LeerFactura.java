package co.lupa.facturas.application;

import co.lupa.facturas.domain.Archivo;
import co.lupa.facturas.domain.Factura;
import co.lupa.facturas.domain.Hallazgo;
import co.lupa.facturas.domain.LectorDeFacturas;
import co.lupa.facturas.domain.Validador;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lee una factura y la valida. Si el mismo archivo ya se leyó (por ejemplo una factura de
 * ejemplo), devuelve esa lectura sin volver a pagarle a la IA ni gastar el cupo del visitante.
 */
public class LeerFactura {

    private static final ZoneId COLOMBIA = ZoneId.of("America/Bogota");
    private static final int MEMORIA = 200;

    private final LectorDeFacturas lector;
    private final Limites limites;
    private final Clock reloj;
    /** Las últimas lecturas, por huella del archivo. Se vacía sola de la más vieja a la más nueva. */
    private final Map<String, Factura> yaLeidas = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Factura> mas) {
            return size() > MEMORIA;
        }
    };

    public LeerFactura(LectorDeFacturas lector, Limites limites, Clock reloj) {
        this.lector = lector;
        this.limites = limites;
        this.reloj = reloj;
    }

    public record Lectura(Factura factura, List<Hallazgo> hallazgos, boolean yaLeida, int restantes) {
    }

    public Lectura leer(Archivo archivo, String visitante) {
        String huella = huella(archivo.datos());
        Factura guardada;
        synchronized (yaLeidas) {
            guardada = yaLeidas.get(huella);
        }
        if (guardada != null) {
            return new Lectura(guardada, validar(guardada), true, limites.restantes(visitante));
        }
        limites.reservar(visitante);
        Factura leida;
        try {
            leida = lector.leer(archivo);
        } catch (RuntimeException e) {
            limites.devolver(visitante);
            throw e;
        }
        synchronized (yaLeidas) {
            yaLeidas.put(huella, leida);
        }
        return new Lectura(leida, validar(leida), false, limites.restantes(visitante));
    }

    /** Vuelve a validar una factura que la persona corrigió a mano. No usa la IA. */
    public List<Hallazgo> validar(Factura factura) {
        return Validador.validar(factura, LocalDate.now(reloj.withZone(COLOMBIA)));
    }

    /** Guarda una lectura ya hecha (las facturas de ejemplo de la demo). */
    public void recordar(String huella, Factura factura) {
        synchronized (yaLeidas) {
            yaLeidas.put(huella, factura);
        }
    }

    public int restantes(String visitante) {
        return limites.restantes(visitante);
    }

    private static String huella(byte[] datos) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(datos));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
