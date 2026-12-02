package co.lupa.facturas.application;

public class ArchivoNoValido extends RuntimeException {
    public ArchivoNoValido(String mensaje) {
        super(mensaje);
    }
}
