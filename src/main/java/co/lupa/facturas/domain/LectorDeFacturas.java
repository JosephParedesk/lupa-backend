package co.lupa.facturas.domain;

/** Quien lee la factura (la IA). En las pruebas es un lector simulado que no gasta dinero. */
public interface LectorDeFacturas {

    /**
     * @throws LecturaFallida si el lector no pudo leerla (imagen ilegible, rechazo, servicio caído)
     */
    Factura leer(Archivo archivo);

    class LecturaFallida extends RuntimeException {
        private final boolean reintentable;

        public LecturaFallida(String mensaje, boolean reintentable) {
            super(mensaje);
            this.reintentable = reintentable;
        }

        /** true si el problema es del servicio (saturado, caído) y vale la pena volver a intentar. */
        public boolean reintentable() {
            return reintentable;
        }
    }
}
