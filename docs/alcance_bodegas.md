# Alcance por bodega

Cada usuario ve y opera solo las bodegas de su alcance (`PoliticaAlcanceBodegas`, sustituible con un bean propio).

- El alcance llega en la sesión de Accesos (o en el token delegado): todas, las de unas sucursales o una lista.
- La sucursal activa acota además lo que se ve. Una bodega sin sucursal cuenta como casa matriz.
- Pedir algo de otra bodega responde 404 `ACC-105`; las listas filtran en la consulta SQL.
- Una llamada de servicio sin usuario no se filtra.
- `sucursalId` (fuentes de reporte) deja solo las bodegas de esa sucursal antes de sumar; fuera del alcance responde 404 `ACC-105`. Con bodegas filtradas, `enTransito` es 0 y el costo promedio sigue siendo el de la empresa.
- Un traslado se crea, confirma, despacha, cancela y cierra desde el origen, y se recibe desde el destino.
- Como red de seguridad, `OperacionService.crearOperacion()` rechaza mover stock fuera del alcance.

Un endpoint nuevo declara su alcance con `@EnAlcance` o `@ExigeTodaLaEmpresa` y añade su fila aquí;
`AlcanceBodegasIntegrationTest` falla si falta.

## API

| Método | Ruta | Aplica | Detalle |
|---|---|---|---|
| POST | `/api/v1/ajustes` | Exige | Exige: bodega (`bodegaId`). |
| GET | `/api/v1/ajustes/{id}` | Exige | Exige: ajuste (`id`). |
| GET | `/api/v1/ajustes` | Filtra y exige | La lista se filtra por las bodegas visibles. Exige: bodega (`bodegaId`). |
| PATCH | `/api/v1/ajustes/{id}/aprobar` | Exige | Exige: ajuste (`id`). |
| PATCH | `/api/v1/ajustes/{id}/rechazar` | Exige | Exige: ajuste (`id`). |
| POST | `/api/v1/motivos-ajuste` | No aplica | Catálogo de la empresa. |
| GET | `/api/v1/motivos-ajuste` | No aplica | Catálogo de la empresa. |
| GET | `/api/v1/motivos-ajuste/{id}` | No aplica | Catálogo de la empresa. |
| PATCH | `/api/v1/motivos-ajuste/{id}` | No aplica | Catálogo de la empresa. |
| PATCH | `/api/v1/motivos-ajuste/{id}/reactivar` | No aplica | Catálogo de la empresa. |
| DELETE | `/api/v1/motivos-ajuste/{id}/desactivar` | No aplica | Catálogo de la empresa. |
| GET | `/api/v1/config-almacen` | No aplica | Reglas por tipo de zona de la empresa. |
| PUT | `/api/v1/config-almacen` | No aplica | Reglas por tipo de zona de la empresa. |
| GET | `/api/v1/config-almacen/bodegas/{bodegaId}/ubicaciones-defecto` | Exige | Exige: bodega (`bodegaId`). |
| PUT | `/api/v1/config-almacen/bodegas/{bodegaId}/ubicaciones-defecto` | Exige | Exige: bodega (`bodegaId`). |
| POST | `/api/v1/bodegas` | Exige | La sucursal de la bodega nueva debe estar en el alcance; con lista de bodegas no se crea. |
| GET | `/api/v1/bodegas/{id}` | Exige | Exige: bodega (`id`). |
| GET | `/api/v1/bodegas` | Filtra | Solo las bodegas visibles. |
| PATCH | `/api/v1/bodegas/{id}` | Exige | Exige: bodega (`id`); ubicación (`ubicacionStandbyId`). |
| DELETE | `/api/v1/bodegas/{id}/desactivar` | Exige | Exige: bodega (`id`). |
| GET | `/api/v1/bodegas/sucursal-pendiente` | Exige | Alcance sobre toda la empresa; no depende de la sucursal activa. |
| POST | `/api/v1/bodegas/{id}/sucursal` | Exige | Alcance sobre toda la empresa. |
| GET | `/api/v1/inventario/bodegas/opciones` | Filtra | Bodegas del alcance. `destinoTraslado=true` lista todas las activas y exige el módulo Inventario. `paraAlcance=true` lista todas sin la sucursal activa, para el editor de alcance, y exige alcance total. |
| POST | `/api/v1/conversiones-unidad` | No aplica | Catálogo de la empresa. |
| GET | `/api/v1/conversiones-unidad/{id}` | No aplica | Catálogo de la empresa. |
| GET | `/api/v1/conversiones-unidad` | No aplica | Catálogo de la empresa. |
| PATCH | `/api/v1/conversiones-unidad/{id}` | No aplica | Catálogo de la empresa. |
| DELETE | `/api/v1/conversiones-unidad/{id}/desactivar` | No aplica | Catálogo de la empresa. |
| GET | `/api/v1/estructura/bodegas/{bodegaId}/arbol` | Exige | Exige: bodega (`bodegaId`). |
| GET | `/api/v1/estructura/nodos/{id}` | Exige | Exige: nodo (`id`). |
| GET | `/api/v1/estructura/nodos/{id}/ubicaciones` | Exige | Exige: nodo (`id`). |
| POST | `/api/v1/estructura/nodos` | Exige | Exige: bodega (`bodegaId`); nodo (`padreId`). |
| PATCH | `/api/v1/estructura/nodos/{id}` | Exige | Exige: nodo (`id`). |
| DELETE | `/api/v1/estructura/nodos/{id}` | Exige | Exige: nodo (`id`). |
| POST | `/api/v1/estructura/bodegas/{bodegaId}/generaciones` | Exige | Exige: bodega (`bodegaId`); nodo (`padreId`). |
| POST | `/api/v1/ubicaciones` | Exige | Exige: bodega (`bodegaId`); nodo (`nodoId`). |
| POST | `/api/v1/ubicaciones/vista-previa` | Exige | Exige: bodega (`bodegaId`); nodo (`nodoId`). |
| GET | `/api/v1/ubicaciones/buscar` | Filtra y exige | Solo ubicaciones de bodegas visibles. Exige: bodega (`bodegaId`). |
| GET | `/api/v1/ubicaciones/{id}` | Exige | Exige: ubicación (`id`). |
| GET | `/api/v1/ubicaciones` | Exige | Exige: bodega (`bodegaId`). |
| PATCH | `/api/v1/ubicaciones/{id}` | Exige | Exige: ubicación (`id`); nodo (`nodoId`). |
| DELETE | `/api/v1/ubicaciones/{id}/desactivar` | Exige | Exige: ubicación (`id`). |
| POST | `/api/v1/unidades` | No aplica | Catálogo de la empresa. |
| GET | `/api/v1/unidades/{id}` | No aplica | Catálogo de la empresa. |
| GET | `/api/v1/unidades` | No aplica | Catálogo de la empresa. |
| GET | `/api/v1/unidades/{id}/uso` | No aplica | Catálogo de la empresa. |
| PATCH | `/api/v1/unidades/{id}` | No aplica | Catálogo de la empresa. |
| DELETE | `/api/v1/unidades/{id}/desactivar` | No aplica | Catálogo de la empresa. |
| POST | `/api/v1/conteos` | Exige | Exige: bodega (`bodegaId`). |
| POST | `/api/v1/conteos/por-alcance` | Exige | La bodega, lote o código elegido se resuelve dentro del alcance y solo cuenta lo visible. |
| POST | `/api/v1/conteos/{id}/lineas` | Exige | Exige: conteo (`id`); contenedor (`contenedorId`). |
| PATCH | `/api/v1/conteos/{id}/aplicar` | Exige | Exige: conteo (`id`). |
| GET | `/api/v1/conteos/{id}` | Exige | Exige: conteo (`id`). |
| GET | `/api/v1/conteos` | Filtra y exige | La lista se filtra por las bodegas visibles. Exige: bodega (`bodegaId`). |
| PATCH | `/api/v1/conteos/{id}/cancelar` | Exige | Exige: conteo (`id`). |
| POST | `/api/v1/cierres` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| GET | `/api/v1/cierres/{id}` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| GET | `/api/v1/cierres` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| GET | `/api/v1/existencias/corte` | Filtra y exige | Sin bodega, suma las visibles. Exige: bodega (`bodegaId`). Admite `sucursalId`. |
| GET | `/api/v1/fuentes-reporte/registro-control` | Filtra y exige | Sin bodega, incluye las visibles. Exige: bodega (`bodegaId`). Admite `sucursalId`. |
| GET | `/api/v1/fuentes-reporte/inventario-fisico` | Filtra y exige | Sin bodega, incluye las visibles. Exige: bodega (`bodegaId`). Admite `sucursalId`. |
| POST | `/api/v1/registro-control/documentos` | Exige | La bodega del movimiento referenciado; un cambio de unidad exige toda la empresa. |
| POST | `/api/v1/config-merma` | Exige | Exige: bodega (`bodegaId`). |
| GET | `/api/v1/config-merma/{id}` | Exige | Exige: regla de merma (`id`). |
| GET | `/api/v1/config-merma` | Filtra | Las reglas de bodegas visibles y las de toda la empresa. |
| PATCH | `/api/v1/config-merma/{id}` | Exige | Exige: regla de merma (`id`). |
| DELETE | `/api/v1/config-merma/{id}/desactivar` | Exige | Exige: regla de merma (`id`). |
| GET | `/api/v1/configuracion-empresa` | No aplica | Parámetros de la empresa. |
| PATCH | `/api/v1/configuracion-empresa` | No aplica | Parámetros de la empresa. |
| GET | `/api/v1/configuracion-producto/{productoId}` | No aplica | Parámetros del producto en la empresa. |
| PATCH | `/api/v1/configuracion-producto/{productoId}` | No aplica | Parámetros del producto en la empresa. |
| POST | `/api/v1/maximos-minimos` | Exige | Exige: bodega (`bodegaId`). |
| GET | `/api/v1/maximos-minimos/{id}` | Exige | Exige: regla de máximos y mínimos (`id`). |
| GET | `/api/v1/maximos-minimos` | Filtra y exige | Solo reglas de bodegas visibles. Exige: bodega (`bodegaId`). |
| GET | `/api/v1/maximos-minimos/resumen` | Filtra y exige | Solo reglas de bodegas visibles. Exige: bodega (`bodegaId`). |
| POST | `/api/v1/maximos-minimos/recalculo` | Filtra y exige | Sin bodega, recalcula solo las visibles. Exige: bodega (`bodegaId`). |
| PATCH | `/api/v1/maximos-minimos/{id}` | Exige | Exige: regla de máximos y mínimos (`id`). |
| DELETE | `/api/v1/maximos-minimos/{id}/desactivar` | Exige | Exige: regla de máximos y mínimos (`id`). |
| POST | `/api/v1/mermas` | Exige | Exige: contenedor (`contenedorId`); código de contenedor (`codigoBarras`). |
| POST | `/api/v1/mermas/por-producto` | Exige | Exige: bodega (`bodegaId`); alguna bodega del lote (`loteId`); ubicación (`ubicacionId`). |
| POST | `/api/v1/mermas/apartar` | Exige | Exige: contenedor (`contenedorId`); código de contenedor (`codigoBarras`); ubicación (`ubicacionId`). |
| GET | `/api/v1/mermas/apartados` | Filtra y exige | La lista se filtra por las bodegas visibles. Exige: bodega (`bodegaId`). |
| GET | `/api/v1/mermas/evaluacion` | Exige | Exige: contenedor (`contenedorId`); código de contenedor (`codigoBarras`). |
| GET | `/api/v1/mermas/{id}` | Exige | Exige: merma (`id`). |
| GET | `/api/v1/mermas` | Filtra | Filtra por la bodega del movimiento. |
| POST | `/api/v1/valorizacion/foto-costo` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| GET | `/api/v1/valorizacion/fotos-costo` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| GET | `/api/v1/valorizacion/costos-venta` | Exige toda la empresa | Costo por venta; la sucursal activa no cuenta. |
| GET | `/api/v1/valorizacion/saldo` | Exige toda la empresa | Valor del inventario a una fecha; la sucursal activa no cuenta. |
| GET | `/api/v1/conciliacion` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| POST | `/api/v1/conciliacion/ejecuciones` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| POST | `/api/v1/inventario/conversiones` | Exige | Exige: contenedor (`contenedorId`). |
| GET | `/api/v1/existencias/alcance` | Filtra | Exige la bodega o el lote pedido y suma solo lo visible. |
| GET | `/api/v1/inventario/cambios-unidad/{cambioId}` | No aplica | Solo el número y el estado del documento de un cambio de toda la empresa. |
| GET | `/api/v1/inventario/kardex` | Filtra y exige | Solo movimientos de bodegas visibles. Exige: contenedor (`contenedorId`); bodega (`bodegaId`); ubicación (`ubicacionId`); bodega (`bodegaIds`). Admite `sucursalId`. |
| GET | `/api/v1/lecturas/{codigo:.+}` | Exige | El código de otra bodega responde 404 `ACC-105`. |
| GET | `/api/v1/lecturas` | Exige | El código de otra bodega responde 404 `ACC-105`. |
| GET | `/api/v1/lotes/buscar` | Filtra | Lotes con contenedores en bodegas visibles o sin contenedores. |
| GET | `/api/v1/lotes/{id}` | Exige | Exige: alguna bodega del lote (`id`). |
| GET | `/api/v1/lotes/{id}/contenedores` | Filtra y exige | Solo contenedores de bodegas visibles. Exige: alguna bodega del lote (`id`); bodega (`bodegaId`). |
| GET | `/api/v1/lotes/{id}/trazabilidad` | Filtra y exige | Origen, ventas y saldos solo de bodegas visibles. Exige: alguna bodega del lote (`id`). |
| GET | `/api/v1/lotes/por-producto/{productoId}` | Filtra | Lotes con contenedores en bodegas visibles o sin contenedores. |
| GET | `/api/v1/lotes/por-vencer` | Filtra | Lotes con contenedores en bodegas visibles o sin contenedores. |
| PATCH | `/api/v1/lotes/{id}` | Exige | Exige: todas las bodegas del lote (`id`). |
| GET | `/api/v1/inventario/stock/contenedor/{contenedorId}` | Exige | Exige: contenedor (`contenedorId`). |
| GET | `/api/v1/inventario/stock/barcode/{codigoBarras}` | Exige | Exige: código de contenedor (`codigoBarras`). |
| GET | `/api/v1/inventario/stock/producto-bodega` | Exige | Exige: bodega (`bodegaId`). |
| GET | `/api/v1/inventario/stock/consolidado` | Filtra y exige | Solo contenedores de bodegas visibles. Exige: bodega (`bodegaId`); ubicación (`ubicacionId`); bodega (`bodegaIds`). Admite `sucursalId`. |
| GET | `/api/v1/inventario/stock/consolidado/total` | Filtra y exige | Suma solo las bodegas visibles. Exige: bodega (`bodegaId`); ubicación (`ubicacionId`); bodega (`bodegaIds`). Admite `sucursalId`. |
| GET | `/api/v1/inventario/stock/por-lote` | Filtra y exige | Filas y totales de bodegas visibles. Exige: bodega (`bodegaId`). |
| GET | `/api/v1/inventario/stock/agrupado` | Filtra y exige | Solo bodegas visibles. Exige: bodega (`bodegaId`); bodega (`bodegaIds`). |
| GET | `/api/v1/inventario/stock/proximos-a-vencer` | Filtra y exige | Solo contenedores de bodegas visibles. Exige: bodega (`bodegaId`). |
| GET | `/api/v1/inventario/stock/disponible-fefo` | Exige | Exige: bodega (`bodegaId`). |
| GET | `/api/v1/inventario/stock/disponible-por-producto` | Exige | Exige: bodega (`bodegaId`). |
| POST | `/api/v1/movimientos/lotes` | Exige | Exige: ubicación (`ubicacionDestinoId`); contenedor (`contenedorIds`); alguna bodega del lote (`loteId`); recepción (`recepcionId`). |
| POST | `/api/v1/movimientos/contenedores/{contenedorId}/mover` | Exige | Exige: contenedor (`contenedorId`); ubicación (`ubicacionDestinoId`). |
| POST | `/api/v1/movimientos/contenedores/{contenedorId}/enviar-standby` | Exige | Exige: contenedor (`contenedorId`). |
| POST | `/api/v1/movimientos/contenedores/{contenedorId}/sacar-standby` | Exige | Exige: contenedor (`contenedorId`); ubicación (`ubicacionDestinoId`). |
| POST | `/api/v1/picking` | Exige | Exige: bodega (`bodegaId`). |
| PATCH | `/api/v1/picking/{id}/ejecutar` | Exige | Exige: orden de picking (`id`). |
| GET | `/api/v1/picking/{id}` | Exige | Exige: orden de picking (`id`). |
| GET | `/api/v1/picking` | Filtra y exige | La lista se filtra por las bodegas visibles. Exige: bodega (`bodegaId`). |
| PATCH | `/api/v1/picking/{id}/cancelar` | Exige | Exige: orden de picking (`id`). |
| POST | `/api/v1/picking/{id}/lineas/{lineaId}/surtidos` | Exige | Exige: orden de picking (`id`); contenedor (`contenedorId`); código de contenedor (`codigoBarras`). |
| PATCH | `/api/v1/picking/{id}/cerrar` | Exige | Exige: orden de picking (`id`). |
| GET | `/api/v1/picking/{id}/reservas` | Exige | Exige: orden de picking (`id`). |
| POST | `/api/v1/recepciones` | Exige | Exige: bodega (`bodegaId`). |
| GET | `/api/v1/recepciones/merma-sugerida` | Exige | Exige: bodega (`bodegaId`). |
| GET | `/api/v1/recepciones/{id}` | Exige | Exige: recepción (`id`). |
| GET | `/api/v1/recepciones` | Filtra y exige | La lista se filtra por las bodegas visibles. Exige: bodega (`bodegaId`). |
| GET | `/api/v1/inventario/devoluciones-proveedor` | Filtra | La lista se filtra por las bodegas visibles. |
| GET | `/api/v1/inventario/devoluciones-proveedor/{id}` | Exige | Exige: la bodega de la devolución. |
| POST | `/api/v1/inventario/devoluciones-proveedor/{id}/despacho` | Exige | Exige: la bodega de la devolución, de la que deben ser los contenedores. |
| GET | `/api/v1/etiquetas/{recurso:bodegas\|lotes}/{id}` | Exige | La bodega o el lote de la etiqueta. |
| GET | `/api/v1/etiquetas/{recurso:bodegas\|lotes}/{id}/zpl` | Exige | La bodega o el lote de la etiqueta. |
| GET | `/api/v1/etiquetas/{recurso:bodegas\|lotes}/{id}/{formato:png\|svg}` | Exige | La bodega o el lote de la etiqueta. |
| GET | `/api/v1/etiquetas/contenedores/{id}` | Exige | Exige: contenedor (`id`). |
| GET | `/api/v1/etiquetas/contenedores/{id}/zpl` | Exige | Exige: contenedor (`id`). |
| GET | `/api/v1/etiquetas/contenedores/{id}/png` | Exige | Exige: contenedor (`id`). |
| GET | `/api/v1/etiquetas/contenedores/{id}/svg` | Exige | Exige: contenedor (`id`). |
| GET | `/api/v1/etiquetas/ubicaciones/{id}` | Exige | Exige: ubicación (`id`). |
| GET | `/api/v1/etiquetas/ubicaciones/{id}/zpl` | Exige | Exige: ubicación (`id`). |
| GET | `/api/v1/etiquetas/ubicaciones/{id}/png` | Exige | Exige: ubicación (`id`). |
| GET | `/api/v1/etiquetas/ubicaciones/{id}/svg` | Exige | Exige: ubicación (`id`). |
| GET | `/api/v1/etiquetas/nodos/{id}` | Exige | Exige: nodo (`id`). |
| GET | `/api/v1/etiquetas/nodos/{id}/zpl` | Exige | Exige: nodo (`id`). |
| GET | `/api/v1/etiquetas/nodos/{id}/png` | Exige | Exige: nodo (`id`). |
| GET | `/api/v1/etiquetas/nodos/{id}/svg` | Exige | Exige: nodo (`id`). |
| GET | `/api/v1/etiquetas/bodegas/{bodegaId}/todas` | Exige | Exige: bodega (`bodegaId`). |
| GET | `/api/v1/etiquetas/bodegas/{bodegaId}/todas/zpl` | Exige | Exige: bodega (`bodegaId`). |
| POST | `/api/v1/etiquetas/lotes/zpl` | Exige | Exige: nodo (`nodoIds`); ubicación (`ubicacionIds`); nodo (`raizNodoId`); contenedor (`contenedorIds`); recepción (`recepcionId`). |
| POST | `/api/v1/etiquetas/rangos` | No aplica | Reserva códigos en blanco, aún sin bodega. |
| POST | `/api/v1/etiquetas/ubicaciones/{id}/reemplazar` | Exige | Exige: ubicación (`id`). |
| POST | `/api/v1/etiquetas/nodos/{id}/reemplazar` | Exige | Exige: nodo (`id`). |
| GET | `/api/v1/etiquetas/ubicaciones/{id}/historial` | Exige | Exige: ubicación (`id`). |
| GET | `/api/v1/etiquetas/nodos/{id}/historial` | Exige | Exige: nodo (`id`). |
| GET | `/api/v1/reportes/auxiliar-inventario` | Filtra y exige | Sin bodega, incluye las visibles. Exige: bodega (`bodegaId`). Admite `sucursalId`. |
| GET | `/api/v1/reportes/valorizacion-actual/paginada` | Filtra y exige | Sin bodega, incluye las visibles. Exige: bodega (`bodegaId`). Admite `sucursalId`. |
| POST | `/api/v1/reservas` | Exige | Exige: contenedor (`contenedorId`). |
| GET | `/api/v1/reservas` | Filtra y exige | La lista se filtra por las bodegas visibles. Exige: bodega (`bodegaId`). |
| GET | `/api/v1/reservas/{id}` | Exige | Exige: reserva (`id`). |
| GET | `/api/v1/reservas/contenedor/{contenedorId}` | Exige | Exige: contenedor (`contenedorId`). |
| PATCH | `/api/v1/reservas/{id}/cancelar` | Exige | Exige: reserva (`id`). |
| POST | `/api/v1/transferencias` | Exige | Exige: bodega (`bodegaOrigenId`). |
| GET | `/api/v1/transferencias/{id}` | Exige | Exige: origen o destino del traslado (`id`). |
| GET | `/api/v1/transferencias` | Filtra y exige | Aparece si el origen o el destino están en el alcance. Exige: bodega (`bodegaId`). |
| PATCH | `/api/v1/transferencias/{id}/confirmar` | Exige | Exige: origen del traslado (`id`). |
| PUT | `/api/v1/transferencias/{id}/lineas` | Exige | Exige: origen del traslado (`id`). |
| PATCH | `/api/v1/transferencias/{id}/cierre-forzado` | Exige | Exige: origen del traslado (`id`). |
| PATCH | `/api/v1/transferencias/{id}/despachar` | Exige | Exige: origen del traslado (`id`). |
| PATCH | `/api/v1/transferencias/{id}/recibir` | Exige | Exige: destino del traslado (`id`); ubicación (`ubicacionDestinoId`). |
| PATCH | `/api/v1/transferencias/{id}/cancelar` | Exige | Exige: origen del traslado (`id`). |
| GET | `/api/v1/ventas-ajustes/salidas/{ventaId}` | Exige | Exige: bodega de la salida (`ventaId`). |
| POST | `/api/v1/ventas-ajustes` | Exige | Exige: bodega (`bodegaId`). |

## Rutas internas

| Método | Ruta | Aplica | Detalle |
|---|---|---|---|
| PUT | `/interno/v1/aprovisionamiento/bodega` | Sin alcance | Alta de la empresa: solo la identidad de Configuración, sin usuario. |
| GET | `/interno/v1/bodegas` | Filtra | Fuente de Reportes. Solo las bodegas visibles. |
| GET | `/interno/v1/existencias/corte` | Filtra y exige | Fuente de Reportes; igual que en `/api`. |
| GET | `/interno/v1/fuentes-reporte/inventario-fisico` | Filtra y exige | Fuente de Reportes; igual que en `/api`. |
| GET | `/interno/v1/fuentes-reporte/registro-control` | Filtra y exige | Fuente de Reportes; igual que en `/api`. |
| GET | `/interno/v1/kardex` | Filtra y exige | Fuente de Reportes; igual que en `/api/v1/inventario/kardex`. |
| GET | `/interno/v1/maximos-minimos` | Filtra y exige | Fuente de reposición de Compras; `bodegaId` obligatorio. |
| GET | `/interno/v1/reportes/auxiliar-inventario` | Filtra y exige | Fuente de Reportes; igual que en `/api`. |
| GET | `/interno/v1/reportes/valorizacion-actual/paginada` | Filtra y exige | Fuente de Reportes; igual que en `/api`. |
| GET | `/interno/v1/stock/consolidado` | Filtra y exige | Fuente de Reportes; igual que en `/api/v1/inventario/stock/consolidado`. |
| GET | `/interno/v1/ubicaciones` | Exige | Fuente de Reportes. Exige: bodega (`bodegaId`). |
| GET | `/interno/v1/bodegas/{id}` | Exige | Exige: bodega (`id`). |
| GET | `/interno/v1/unidades/{id}` | No aplica | La unidad es de la empresa. |
| GET | `/interno/v1/stock/disponible-fefo` | Exige | Exige: bodega (`bodegaId`). |
| GET | `/interno/v1/stock/disponible-por-producto` | Exige | Exige: bodega (`bodegaId`). |
| POST | `/interno/v1/registro-control/documentos` | Exige | Igual que la ruta pública, si la llamada es delegada. |
| POST | `/interno/v1/reservas/ventas` | Exige | Exige: bodega (`bodegaId`); contenedor (`contenedorId`). |
| POST | `/interno/v1/reservas/ventas/{ventaId}/liberar` | Exige | Exige: bodegas de las reservas de la venta (`ventaId`). |
| GET | `/interno/v1/reservas/ventas/{ventaId}` | Exige | Exige: bodegas de las reservas de la venta (`ventaId`). |
| POST | `/interno/v1/reservas/pedidos` | Exige | Exige: bodega (`bodegaId`); contenedor (`contenedorId`). |
| POST | `/interno/v1/reservas/pedidos/{pedidoId}/liberar` | Exige | Exige: bodegas de las reservas del pedido (`pedidoId`). |
| GET | `/interno/v1/reservas/pedidos/{pedidoId}` | Exige | Exige: bodegas de las reservas del pedido (`pedidoId`). |
| POST | `/interno/v1/reservas/pedidos/{pedidoId}/traspaso` | Exige | Exige: bodegas de las reservas del pedido (`pedidoId`), bodega (`bodegaId`) y contenedor elegido (`contenedorId`). |
| GET | `/interno/v1/valorizacion/costos-venta` | No aplica | Token de servicio sin usuario: costo de salida de una venta para el margen de Ventas. |
| GET | `/interno/v1/valorizacion/costo-promedio` | No aplica | Token de servicio sin usuario: promedio del producto en toda la empresa, sin cantidades. |
| POST | `/interno/v1/inspecciones/liberar` | No aplica | Token de servicio sin usuario: saca de cuarentena lo que el acta de Compras aceptó, dentro de la bodega donde entró. |
| POST | `/interno/v1/ajustes-costo` | No aplica | Token de servicio sin usuario: revaloriza el costo del producto para Compras; no mueve cantidades. |
| GET | `/interno/v1/consignaciones/consumos` | Exige | Exige: bodega (`bodegaId`). Solo Compras. |
| GET | `/interno/v1/consignaciones/devoluciones` | Exige | Exige: bodega (`bodegaId`). Solo Compras. |
| POST | `/api/v1/inventario/consignaciones/devoluciones` | Exige | Exige: bodega (`bodegaId`). |
| POST | `/interno/v1/consignaciones/liquidaciones` | No aplica | Token de servicio sin usuario: cambia la propiedad de lo ya consumido; no mueve existencias. |
| POST | `/interno/v1/devoluciones-proveedor/por-referencia/{referencia}/resolver` | No aplica | Token de servicio sin usuario: confirma o descarta una salida anotada en Compras. |
| POST | `/interno/v1/devoluciones-proveedor/{id}/reintegrar` | No aplica | Token de servicio sin usuario: deshace la salida de una devolución anulada en Compras, que ya aplicó el alcance. |
| POST | `/interno/v1/recepciones/por-referencia/{referencia}/resolver` | No aplica | Token de servicio sin usuario: Compras concilia sus recepciones; no lee ni mueve stock. |
| GET | `/interno/v1/sucursales/{id}/uso` | No aplica | Token de servicio sin usuario: Configuración necesita el uso completo. |
| GET | `/interno/v1/ventas-ajustes/salidas/{ventaId}` | Exige | Exige: bodega de la salida (`ventaId`). |
| POST | `/interno/v1/ventas-ajustes` | Exige | Exige: bodega (`bodegaId`). |
| PUT | `/interno/v1/conversiones-unidad/{id}/proyeccion` | No aplica | Catálogo de la empresa. |
| PUT | `/interno/v1/unidades/{id}/proyeccion` | No aplica | Catálogo de la empresa. |
| POST | `/interno/v1/inventario/cambios-unidad/simulacion` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| PUT | `/interno/v1/inventario/cambios-unidad/{cambioId}` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| POST | `/interno/v1/inventario/cambios-unidad/{cambioId}/aplicar` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| POST | `/interno/v1/inventario/cambios-unidad/{cambioId}/finalizar` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| DELETE | `/interno/v1/inventario/cambios-unidad/{cambioId}` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| GET | `/interno/v1/inventario/cambios-unidad/{cambioId}` | Exige toda la empresa | Cruza o altera todas las bodegas; la sucursal activa no cuenta. |
| GET | `/interno/v1/unidades` | No aplica | Catálogo de la empresa. |
| GET | `/interno/v1/unidades/{id}/uso` | No aplica | Catálogo de la empresa. |
| GET | `/interno/v1/conversiones-unidad` | No aplica | Catálogo de la empresa. |
