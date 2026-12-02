package co.lupa.facturas.infrastructure;

import co.lupa.facturas.application.LeerFactura;
import co.lupa.facturas.domain.Factura;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Las facturas de ejemplo de la demo ya leídas por Claude una vez (resources/ejemplos/*.json, cada
 * una nombrada con la huella SHA-256 de su imagen). Se cargan al arrancar: así los visitantes las
 * prueban sin gastar dinero ni cupo, aunque el servidor se haya reiniciado.
 */
@Component
public class LecturasDeEjemplo {

    private static final Logger log = LoggerFactory.getLogger(LecturasDeEjemplo.class);
    private final ObjectMapper json;

    public LecturasDeEjemplo(ObjectMapper json) {
        this.json = json;
    }

    void cargarEn(LeerFactura caso) {
        try {
            for (Resource r : new PathMatchingResourcePatternResolver().getResources("classpath:ejemplos/*.json")) {
                String huella = r.getFilename().replace(".json", "");
                caso.recordar(huella, json.readValue(r.getInputStream(), Factura.class));
            }
        } catch (IOException e) {
            log.warn("No se pudieron cargar las lecturas de ejemplo", e);
        }
    }
}
