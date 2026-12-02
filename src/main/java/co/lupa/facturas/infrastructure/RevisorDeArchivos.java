package co.lupa.facturas.infrastructure;

import co.lupa.facturas.application.ArchivoNoValido;
import co.lupa.facturas.domain.Archivo;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Decide qué es el archivo por sus primeros bytes (no por la extensión ni por lo que diga el
 * navegador) y rechaza lo que no se debe mandar a la IA: otros formatos, archivos muy pesados,
 * PDF con muchas páginas o protegidos con clave.
 */
@Component
public class RevisorDeArchivos {

    static final int MAXIMO_BYTES = 5 * 1024 * 1024;
    static final int MAXIMO_PAGINAS = 5;

    public Archivo revisar(byte[] datos) {
        if (datos == null || datos.length == 0) {
            throw new ArchivoNoValido("El archivo está vacío.");
        }
        if (datos.length > MAXIMO_BYTES) {
            throw new ArchivoNoValido("El archivo pesa más de 5 MB. Toma la foto con menos resolución o comprime el PDF.");
        }
        Archivo.Tipo tipo = tipo(datos);
        if (tipo == Archivo.Tipo.PDF) {
            revisarPdf(datos);
        }
        return new Archivo(datos, tipo);
    }

    static Archivo.Tipo tipo(byte[] d) {
        if (empieza(d, 0xFF, 0xD8, 0xFF)) {
            return Archivo.Tipo.JPEG;
        }
        if (empieza(d, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return Archivo.Tipo.PNG;
        }
        if (d.length >= 12 && texto(d, 0, 4).equals("RIFF") && texto(d, 8, 12).equals("WEBP")) {
            return Archivo.Tipo.WEBP;
        }
        if (empieza(d, '%', 'P', 'D', 'F', '-')) {
            return Archivo.Tipo.PDF;
        }
        throw new ArchivoNoValido("Solo se leen fotos (JPG, PNG o WebP) y PDF.");
    }

    private static void revisarPdf(byte[] datos) {
        try (PDDocument pdf = Loader.loadPDF(datos)) {
            if (pdf.getNumberOfPages() > MAXIMO_PAGINAS) {
                throw new ArchivoNoValido("El PDF tiene " + pdf.getNumberOfPages() + " páginas; se leen hasta " + MAXIMO_PAGINAS + ".");
            }
        } catch (org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException e) {
            throw new ArchivoNoValido("El PDF está protegido con clave.");
        } catch (IOException e) {
            throw new ArchivoNoValido("El PDF está dañado o no se puede abrir.");
        }
    }

    private static boolean empieza(byte[] d, int... firma) {
        if (d.length < firma.length) {
            return false;
        }
        for (int i = 0; i < firma.length; i++) {
            if ((d[i] & 0xFF) != firma[i]) {
                return false;
            }
        }
        return true;
    }

    private static String texto(byte[] d, int desde, int hasta) {
        return new String(Arrays.copyOfRange(d, desde, hasta), StandardCharsets.US_ASCII);
    }
}
