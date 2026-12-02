package co.lupa.facturas.domain;

/** El archivo de la factura ya revisado: su tipo sale de sus primeros bytes, no de la extensión. */
public record Archivo(byte[] datos, Tipo tipo) {

    public enum Tipo {
        JPEG("image/jpeg"), PNG("image/png"), WEBP("image/webp"), PDF("application/pdf");

        private final String mime;

        Tipo(String mime) {
            this.mime = mime;
        }

        public String mime() {
            return mime;
        }

        public boolean esImagen() {
            return this != PDF;
        }
    }
}
