package co.lupa.facturas.infrastructure;

import co.lupa.facturas.application.LeerFactura;
import co.lupa.facturas.application.Limites;
import co.lupa.facturas.domain.LectorDeFacturas;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Conecta las piezas. La clave de la IA llega por la variable de entorno ANTHROPIC_API_KEY. */
@Configuration
public class LupaConfig {

    @Bean
    Clock reloj() {
        return Clock.systemUTC();
    }

    @Bean
    @ConditionalOnMissingBean(LectorDeFacturas.class)
    LectorDeFacturas lector(@Value("${lupa.modelo}") String modelo, @Value("${ANTHROPIC_API_KEY:}") String clave) {
        if (clave.isBlank()) {
            // Sin clave el servidor arranca igual: las lecturas fallan con un mensaje claro y las de ejemplo
            // ya guardadas siguen funcionando.
            LoggerFactory.getLogger(LupaConfig.class).warn("ANTHROPIC_API_KEY no está definida: la lectura con IA no funcionará.");
            return archivo -> {
                throw new LectorDeFacturas.LecturaFallida("El servidor no tiene configurada la IA todavía. Prueba con una factura de ejemplo.", false);
            };
        }
        return new LectorClaude(AnthropicOkHttpClient.fromEnv(), modelo);
    }

    @Bean
    Limites limites(@Value("${lupa.lecturas-por-visitante}") int porVisitante, @Value("${lupa.lecturas-por-dia}") int porDia, Clock reloj) {
        return new Limites(porVisitante, porDia, reloj);
    }

    @Bean
    LeerFactura leerFactura(LectorDeFacturas lector, Limites limites, Clock reloj, LecturasDeEjemplo ejemplos) {
        LeerFactura caso = new LeerFactura(lector, limites, reloj);
        ejemplos.cargarEn(caso);
        return caso;
    }
}
