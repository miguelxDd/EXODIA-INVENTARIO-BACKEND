---
name: costeo-registro-control
description: Reglas de costeo promedio, registro de control (art. 142-A) y cierre que no se deducen del código
metadata:
  type: project
---

- País del tercero: ISO de dos letras (`SV`), no `9300`; se copia tal como llega de Catálogo (corrección del contrato de fuentes, dic-2026).
- El orden de candados es: secuencia de códigos, contenedores, costo por producto (ids ordenados) y, al confirmar, el contador del correlativo.

**Why:** evitar interbloqueos entre recepción, salidas y conteo, y no dejar huecos en el registro.

**How to apply:** un flujo nuevo que bloquee contenedores llama después a `costeo.bloquear`. Si registra una merma o un faltante sin operación (p. ej. cierre forzado de un traslado), el libro de costos no lo ve: debe crear la operación.

Pendiente de confirmar con un contador: ajuste de precio revaloriza por existencia del contenedor, devolución al costo de la venta original y precio de la orden de compra sin IVA.
