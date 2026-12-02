package co.lupa.facturas.domain;

/** Algo que no cuadra en la factura, atado al campo donde está. */
public record Hallazgo(Nivel nivel, String campo, String mensaje) {

    public enum Nivel {
        /** La factura no se debería registrar así. */
        ERROR,
        /** Conviene revisarlo, pero puede ser correcto. */
        AVISO
    }

    static Hallazgo error(String campo, String mensaje) {
        return new Hallazgo(Nivel.ERROR, campo, mensaje);
    }

    static Hallazgo aviso(String campo, String mensaje) {
        return new Hallazgo(Nivel.AVISO, campo, mensaje);
    }
}
