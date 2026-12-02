# Lupa · backend

Lee facturas de proveedores con IA y **revisa sus cuentas sin IA**. La IA (Claude) convierte la foto o el PDF en datos; luego reglas propias en Java verifican que esos datos cuadren entre sí, así lo que la IA leyó mal, o lo que la factura trae mal, sale señalado en vez de entrar al inventario.

**Demo:** https://lupa-joseph.vercel.app (frontend en el repositorio [lupa](https://github.com/JosephParedesk/lupa)).

## Qué revisa

- Dígito de verificación del NIT con el algoritmo de la DIAN (módulo 11).
- Cada línea: cantidad × valor unitario − descuento = total de la línea.
- Subtotal = suma de las líneas; IVA de cada tarifa = base × tarifa (0, 5 o 19 %).
- Total = subtotal + IVA − retenciones.
- Fechas posibles (ni futuras ni con vencimiento antes de la expedición) y CUFE de 96 caracteres hexadecimales.
- Cada revisión usa los valores que trae la factura, así un error no arrastra a otros y cada hallazgo apunta al campo que de verdad está mal. Un peso de diferencia se acepta como redondeo.

## Cómo usa la IA

- **Claude Opus 5.5** con **salida estructurada**: la respuesta llega ya como un `record` de Java validado contra su esquema por el SDK oficial (`anthropic-java`).
- El prompt pide copiar los valores **sin corregir las sumas** (el validador necesita ver lo que la factura dice) y trata el documento como datos: si una factura trae texto que intente darle órdenes a la IA, no las sigue.
- Lo ilegible vuelve vacío y nombrado en `ilegibles`, nunca inventado.
- Si Claude rechaza el documento, se queda sin espacio o el servicio está ocupado, la API responde con un mensaje claro (y si se puede reintentar).

## Cuidados de una demo pública

- Tipo de archivo por sus primeros bytes (JPG, PNG, WebP, PDF), no por la extensión; máximo 5 MB y 5 páginas; PDF con clave se rechaza.
- Cupo diario: 5 lecturas por visitante y 100 en total (configurable), además del tope de gasto en la consola de Anthropic. Si la IA falla, la lectura no cuenta.
- El mismo archivo no se vuelve a pagar: las lecturas se recuerdan por la huella SHA-256 del archivo. Las tres facturas de ejemplo vienen ya leídas en `src/main/resources/ejemplos/`.
- Las facturas no se guardan: se procesan en memoria. No hay base de datos.

## Arquitectura

```
domain/          Factura, Validador (reglas puras) y el puerto LectorDeFacturas
application/     LeerFactura (cupo, memoria de lecturas) y Limites
infrastructure/  LectorClaude (SDK de Anthropic), RevisorDeArchivos (PDFBox), configuración
web/             API REST y errores con mensajes listos para mostrar
```

El dominio y la aplicación no conocen Spring ni el SDK de la IA (lo verifica ArchUnit): cambiar de proveedor de IA solo toca `LectorClaude`.

## API

| Método | Ruta | Para qué |
|---|---|---|
| POST | `/api/facturas/leer` | `multipart/form-data` con `archivo`; devuelve la factura, los hallazgos, si ya estaba leída y el cupo restante |
| POST | `/api/facturas/validar` | Vuelve a validar una factura corregida a mano (JSON); no usa la IA |
| GET | `/api/facturas/cupo` | Lecturas con IA que le quedan hoy al visitante |

Errores: 400 archivo no válido, 413 muy pesado, 422 no se pudo leer, 429 cupo agotado, 503 servicio de IA ocupado (`reintentable: true`).

## Correr en local

```bash
export ANTHROPIC_API_KEY=...   # sin ella el servidor arranca igual; solo leen las facturas de ejemplo
./mvnw spring-boot:run
```

Variables opcionales: `LUPA_MODELO` (por defecto `claude-opus-5-5`), `LUPA_POR_VISITANTE`, `LUPA_POR_DIA`, `CORS_ORIGENES`.

## Pruebas

```bash
./mvnw test
```

18 pruebas que **no gastan dinero**: las reglas de validación, la API completa con un lector simulado (cupo, memoria de lecturas, archivos no válidos, fallas de la IA, corrección a mano), la conversión de la respuesta de Claude y la arquitectura.
