package co.lupa.facturas.application;

public class LimiteAlcanzado extends RuntimeException {
    public LimiteAlcanzado(String mensaje) {
        super(mensaje);
    }
}
