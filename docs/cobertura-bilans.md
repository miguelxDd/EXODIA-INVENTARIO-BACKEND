# Cobertura del inventario de Bilans en EXODIA

Comparación punto por punto de [`baseDeERPdeMigracion.md`](../baseDeERPdeMigracion.md) con el código de `inventario` en el commit `80c2eb0`. Fecha: 26-12-2026.

**Cómo leerlo**

- Es un análisis estático: no se compiló ni se ejecutó nada.
- Se evalúa el backend (API). Que exista la API no significa que exista la pantalla.
- **Completo:** el resultado funcional de Bilans se puede lograr, aunque el diseño sea distinto. **Parcial:** existe una parte o tiene un defecto que cambia el resultado. **Falta:** no existe. **Descartado a propósito:** EXODIA lo sustituye por otro diseño.
- «Dueño» es el servicio que debe hacer lo pendiente; en las filas completas, quien ya lo hace.

**No está completo al 100 %.** El núcleo (contenedor, kardex, recepción, picking, traslados, ajustes, conteos) está; faltan sobre todo el costeo, las obligaciones fiscales (registro auxiliar y F-983), varias operaciones de almacén y el inventario documental.

## 1. Porcentaje de cobertura

| Alcance | Filas | Completo | Parcial | Falta | Descartado | Completo / aplicables | Ponderado (parcial = ½) |
|---|---|---|---|---|---|---|---|
| Todo Bilans, incluidos otros servicios | 125 | 52 | 24 | 46 | 3 | **43 %** (52 de 122) | **52 %** |
| Sin el inventario documental | 116 | 52 | 24 | 37 | 3 | **46 %** (52 de 113) | **57 %** |
| Solo lo que pertenece a Inventario | 101 | 52 | 22 | 24 | 3 | **53 %** (52 de 98) | **64 %** |

«Aplicables» excluye lo descartado. Cada fila pesa igual, sea una consulta AJAX o el F-983: el porcentaje mide amplitud, no esfuerzo ni riesgo. «Solo lo que pertenece a Inventario» quita las filas cuyo pendiente es de otro servicio.

| Dueño de lo pendiente | Filas |
|---|---|
| Inventario | 46: E04, E05, E06, E11, E14, E16, N02, N03, N07, N08, N10, N11, R05, Q01, Q02, Q05, Q08, Q10, V04, A04, M02, M03, M05, M06, M07, T02, T03, T05, T06, T12, P03, P05, P07, P08, S05, K01, K02, K03, K05, K06, K08, X02, X03, X04, Y03, Y04 |
| Reportes | 6: E08, Q04, K04, K07, X05, Y07 |
| Catálogo | 2: R08, S03 |
| Producción | 3: R09, P01, P10 |
| Contabilidad | 3: A05, P11, Y08 |
| Facturación | 1: A06 |
| Gestión documental | 9: G01, G02, G03, G04, G05, G06, G07, G08, G09 |


## 2. Matriz completa

### Bodegas, ubicaciones, unidades y conversiones (§4 y §5)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| E01 | Listar bodegas | 5.1 | Completo | `GET /api/v1/bodegas` (`BodegaController`) | — | Inventario |
| E02 | Crear bodega | 5.1 | Completo | `POST /api/v1/bodegas` | — | Inventario |
| E03 | Editar bodega | 5.1 | Completo | `PATCH /api/v1/bodegas/{id}` | — | Inventario |
| E04 | Eliminar bodega | 5.1 | Parcial | `DELETE /bodegas/{id}/desactivar` (`BodegaServiceImpl.desactivar`) | Se desactiva sin comprobar existencias, ubicaciones ni documentos abiertos: se puede ocultar una bodega con stock. | Inventario |
| E05 | Ubicaciones automáticas al crear la bodega (standby y temporales de producto terminado) | 5.1 | Falta | `BodegaServiceImpl.crear` no crea ubicaciones | Creación automática, sustituible por empresa. | Inventario |
| E06 | Standby y recepción temporal asignados a la bodega | 3.1, 5.1 | Falta | Columna `ubicacion_standby_id` (V002) y `BodegaResponse.ubicacionStandbyId`; ningún código la asigna | Campo en crear/actualizar bodega. Sin él, `enviar-standby` responde siempre error. No hay recepción temporal. | Inventario |
| E07 | Bodegas de producto terminado y de consignación | 5.1 | Completo | `esProductoTerminado`, `esConsignacion` (V002, V413) | Son solo marcas, como dato. | Inventario |
| E08 | Exportaciones y reportes de bodegas | 5.1 | Falta | No existe | Exportación PDF/Excel. | Reportes |
| E09 | Administrar ubicaciones por bodega | 4.2, 5.2 | Completo | `/api/v1/ubicaciones` y `/api/v1/estructura` | — | Inventario |
| E10 | Barcode de ubicación escaneable | 5.2 | Completo | `ResolutorUbicacion`, `GET /etiquetas/ubicaciones/{id}` | — | Inventario |
| E11 | Impedir borrar una ubicación con contenedores u operaciones | 5.2 | Falta | `UbicacionServiceImpl.desactivar` no valida (los nodos de estructura sí) | Comprobar existencias antes de desactivar. | Inventario |
| E12 | Cargar ubicaciones por bodega (AJAX) | 5.2 | Completo | `GET /api/v1/ubicaciones?bodegaId=` | — | Inventario |
| E13 | CRUD de unidades con código único | 5.3 | Completo | `/api/v1/unidades`, `uq_unidades_empresa_codigo` (V003) | El nombre no es único. | Inventario |
| E14 | Impedir borrar una unidad en uso | 5.3 | Falta | `UnidadServiceImpl.desactivar` no valida | Comprobar contenedores y conversiones. | Inventario |
| E15 | CRUD de reglas de conversión, por producto o generales | 4.4, 5.4 | Completo | `/api/v1/conversiones-unidad` (`uq_conversiones`) | — | Inventario |
| E16 | Probar una conversión en pantalla (factor y tipo) | 5.4 | Parcial | Solo se listan las reglas; `ConversionUnidad.convertir` no se expone | Endpoint de cálculo y filtro por unidad de origen. | Inventario |

### Contenedor, kardex y códigos de barras (§1, §2, §3, §6.3 a §6.5)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| N01 | Contenedor trazable por barcode (producto, proveedor, unidad, precio, bodega, ubicación, lote, vencimiento) | 2.1 | Completo | `Contenedor`, V101 | — | Inventario |
| N02 | Serie, garantía, origen y marca del contenedor | 2.1, 6.2 | Falta | Columnas en V101; ningún request las escribe (solo la conversión las copia) | Aceptarlas en la recepción y devolverlas en consultas. | Inventario |
| N03 | Documento asociado a la recepción o al ajuste (`documento_id`) y caja | 2.1, 2.2, 9.1 | Falta | `CrearRecepcionRequest` y `CrearAjusteRequest` no tienen número de documento | Tipo y número de documento de respaldo (lo exige además el art. 142-A). | Inventario |
| N04 | Kardex de operaciones con bodega, ubicación, lote, comentario y referencia | 2.2 | Completo | `inv_operaciones`, `OperacionService.crearOperacion`, inmutable desde V420 | — | Inventario |
| N05 | Stock calculado por suma (barcode, producto, bodega) | 2.3 | Completo | `OperacionRepository`, `StockQueryService` | La suma por producto y bodega mezcla unidades (ver V04). | Inventario |
| N06 | Barcode automático en la recepción | 6.3 | Completo | `BarcodeServiceImpl.generarBarcode` | — | Inventario |
| N07 | Barcode manual digitado para un contenedor nuevo | 6.1, 6.3 | Falta | `RecepcionServiceImpl`: si `codigoBarras` no existe responde «no encontrado» | Alta con código propio, validando que no esté en uso (`VerificadorCodigoLibre`). | Inventario |
| N08 | Reutilización de barcode cuando los datos coinciden | 6.4 | Parcial | `RecepcionServiceImpl.procesarLinea` (valida producto, unidad, ubicación, proveedor, precio, lote y vencimiento) | No hay interruptor `reusar_caja` por empresa; un precio distinto se rechaza en lugar de actualizarse. | Inventario |
| N09 | Etiqueta de barcode de contenedor (PDF en Bilans) | 19, 20.1 | Completo | `GET /etiquetas/contenedores/{id}` en ZPL, SVG y PNG, CODE_128 o QR | — | Inventario |
| N10 | Impresión masiva de etiquetas de contenedores | 20.1 | Falta | `EtiquetaLoteRequest` solo admite nodos y ubicaciones | `contenedorIds` y `recepcionId` en `POST /etiquetas/lotes/zpl`; hoja PDF si no hay impresora Zebra. | Inventario |
| N11 | Generar una tanda de barcodes nuevos sin asignar (preimpresos) | 20.1 | Falta | No existe | Reservar un rango de la secuencia e imprimirlo; la recepción debe aceptar esos códigos (N07). | Inventario |

### Recepción (§6 y §20.3)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| R01 | Recepción manual | 6.3 | Completo | `POST /api/v1/recepciones` (`Idempotency-Key`) | — | Inventario |
| R02 | Recepción por orden de compra con saldo y cierre de la orden | 6.5 | Completo | `OrigenOrdenCompra`, `ComprasAdapterRest` | El precio de la orden no llega solo al costo (ver K03). | Inventario |
| R03 | Recepción por traslado, total o parcial (clona el contenedor) | 6.6 | Completo | `PATCH /api/v1/transferencias/{id}/recibir` | — | Inventario |
| R04 | Lote y fecha de vencimiento obligatorios cuando aplica | 6.7 | Completo | `ProductoAdapter.verificar`, `LoteService.buscarOCrear` | — | Inventario |
| R05 | Merma automática en recepción | 6.8 | Parcial | `cantidadMerma` por línea (`MermaService.registrarAutomaticaEnRecepcion`) | No se calcula sola con el porcentaje configurado. En Bilans estaba desactivada. | Inventario |
| R06 | Cantidad disponible del producto en la bodega al recibir | 6.2, 20.3 | Completo | `GET /inventario/stock/producto-bodega` | — | Inventario |
| R07 | Unidad según producto u orden de compra | 20.3 | Completo | Catálogo fija la unidad base y se valida en la recepción | — | Inventario |
| R08 | Productos por proveedor | 6.2, 20.1 | Falta | Catálogo no tiene la relación producto-proveedor | Relación producto-proveedor (código y costo del proveedor). | Catálogo |
| R09 | Recepción por orden de producción (ingreso de producto terminado) | 6.1, 3.1 | Parcial | `OrigenProduccion` con `ProduccionAdapterStub`; escribe `RECEPCION`, no `INGRESO_PRODUCCION` | Adaptador real y tipo de operación propio. | Producción |

### Consultas (§7)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| Q01 | Consulta consolidada por contenedor con reservado y disponible | 7.1 | Parcial | `GET /inventario/stock/consolidado` | Sin total valorizado, sin nombres de producto y proveedor y sin filtro por ubicación. | Inventario |
| Q02 | Filtro por fecha (existencias a una fecha de corte) | 7.1 | Falta | El consolidado no admite fecha | Existencias a fecha, necesarias para el cierre y el F-983. | Inventario |
| Q03 | Consulta por localidad | 7.1 | Completo | `GET /existencias/alcance?tipo=UBICACION` (80c2eb0) | — | Inventario |
| Q04 | Exportar la consulta a PDF y Excel | 7.1 | Falta | No hay exportación de existencias | PDF/XLSX. | Reportes |
| Q05 | Editar lote y fecha de vencimiento | 7.4 | Falta | `PATCH /lotes/{id}` solo cambia estado y notas (`LoteServiceImpl.actualizarEstado`) | Corrección auditada de número y vencimiento en lote y contenedores. | Inventario |
| Q06 | Propagar la edición a todas las operaciones históricas | 7.4 | Descartado a propósito | Kardex de solo inserción (V420) | El histórico conserva lo que se sabía al mover. | Inventario |
| Q07 | Detalle de reservas de un contenedor | 7.1, 20.1 | Completo | `GET /reservas/contenedor/{id}` | — | Inventario |
| Q08 | Historial de operaciones por fecha o rango con filtros | 7.2 | Parcial | `GET /inventario/kardex` | Faltan filtros por proveedor, lote y tipo de operación (la trazabilidad de lote cubre el lote). | Inventario |
| Q09 | Trazabilidad por lote y vencimiento | 23.4 | Completo | `GET /lotes/{id}/trazabilidad` (80c2eb0) | — | Inventario |
| Q10 | Comparativo de varios productos contra varias bodegas | 7.3 | Parcial | `GET /inventario/stock/agrupado` | Admite uno o todos; no una selección múltiple. | Inventario |
| Q11 | Listado de contenedores vivos para ajustar | 9.1, 20.2 | Completo | Consolidado y `existencias/alcance` | — | Inventario |
| Q12 | Existencias ordenadas por vencimiento o antigüedad (FEFO/FIFO) | 12.3 | Completo | `GET /inventario/stock/disponible-fefo`, `OrdenSalidaFefo/Fifo` | — | Inventario |

### Conversión de unidades (§8)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| V01 | Conversión total (mismo contenedor, cambia la unidad) | 8 | Completo | `POST /inventario/conversiones` (`ConversionInventarioServiceImpl`) | — | Inventario |
| V02 | Conversión parcial que divide el contenedor y genera otro barcode | 8 | Completo | Mismo endpoint (rama parcial) | — | Inventario |
| V03 | Precio unitario resultante de la conversión | 8 | Completo | Valor total conservado | — | Inventario |
| V04 | Que saldos y salidas sigan siendo coherentes tras convertir | 8, 21.4 | Parcial | FEFO/FIFO (`OperacionRepository`) y suma por producto-bodega no filtran unidad | Una salida puede escoger un contenedor de otra unidad y fallar; máximos/mínimos y costo suman cajas con unidades. | Inventario |

### Ajustes (§9)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| A01 | Ajuste positivo | 9.2 | Completo | `POST /api/v1/ajustes` | — | Inventario |
| A02 | Ajuste negativo sin dejar saldo negativo | 9.2 | Completo | `AjusteInventarioServiceImpl`, V420 | — | Inventario |
| A03 | Ajuste mixto (positivos y negativos en la misma operación) | 9.2 | Completo | Varias líneas en un ajuste, cada una con su signo | — | Inventario |
| A04 | Catálogo de tipos y razones de ajuste | 3.1, 23.2 | Parcial | `inv_tipos_ajuste` sembrado; `motivo` es texto libre | Administración de tipos y motivos por empresa. | Inventario |
| A05 | Partida contable del ajuste | 9.3 | Falta | `ContabilidadAdapterStub` solo registra en el log y recibe monto nulo | Asiento real; Inventario debe enviar el monto. | Contabilidad |
| A06 | Nota de remisión (DTE 04) desde un ajuste negativo | 9.4 | Falta | Sin conexión; Facturación ya tiene `NotaRemisionJsonStrategy` | Cliente, detalle y emisión a partir del ajuste o del traslado. | Facturación |
| A07 | Ajuste de precio con huella de cantidad cero | 9.5 | Completo | `precioNuevo` en la línea; operación `AJUSTE_INFORMATIVO` | No registra el importe revalorizado (ver K05). | Inventario |

### Movimientos y standby (§10)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| M01 | Mover un contenedor entre ubicaciones (salida y entrada) | 10, 20.4 | Completo | `POST /movimientos/contenedores/{id}/mover` | — | Inventario |
| M02 | Enviar un contenedor a standby | 10.1 | Parcial | `POST .../enviar-standby` | La bodega no puede tener standby configurado por API (E06). | Inventario |
| M03 | Mover un grupo de contenedores a la vez | 10.1, 20.4 | Falta | Los endpoints aceptan un solo id | Movimiento en lote transaccional. | Inventario |
| M04 | Mover a standby de otra bodega desde Movimientos | 20.4 | Descartado a propósito | Movimientos solo dentro de la bodega; entre bodegas, transferencia `POR_CONTENEDOR` | — | Inventario |
| M05 | Sacar de standby a una ubicación normal | 10.2 | Parcial | `POST .../sacar-standby` | Depende de E06 o de usar una ubicación tipo `STANDBY`. | Inventario |
| M06 | Movimiento por lote: asignar bodega y ubicación a contenedores sin asignar | 10.3 | Falta | La ubicación es obligatoria (V101); no hay operación por lote | Reubicar en bloque por lote o recepción. | Inventario |
| M07 | Lo que está en standby o temporal no se despacha | 10, 5.1 | Parcial | El estado `EN_STANDBY` sí bloquea; `ubicacion.permitePicking` se guarda y no se usa | Respetar `permitePicking` en FEFO, FIFO, picking y ventas. | Inventario |

### Traslados (§11 y §12.1 a §12.2 de la matriz)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| T01 | Crear traslado con bodega origen y destino y sus líneas | 11.1, 11.2 | Completo | `POST /api/v1/transferencias`, `confirmar` | — | Inventario |
| T02 | Agregar, quitar o cambiar contenedores o líneas de un traslado pendiente | 11.1, 20.5 | Falta | No hay endpoints de edición; solo cancelar y volver a crear | Edición en BORRADOR. | Inventario |
| T03 | Validar barcode y stock en origen al agregar | 20.5 | Parcial | La validación ocurre al despachar | Validar al crear o confirmar. | Inventario |
| T04 | Cierre y despacho por contenedor | 11.1 | Completo | `PATCH /{id}/despachar` (`POR_CONTENEDOR`) | — | Inventario |
| T05 | Descarga en destino escaneando cada ítem, con su avance | 11.1 | Parcial | `recibir` acepta contenedores sueltos y marca `recibido`; `/lecturas` resuelve el código | No existe el estado de descarga iniciada ni el escaneo ítem a ítem guiado. | Inventario |
| T06 | Descarga terminada forzada (con faltantes) | 11.1 | Falta | Estado `CIERRE_FORZADO` en el validador, sin endpoint | El faltante queda en tránsito para siempre. | Inventario |
| T07 | Recepción final en la bodega destino | 11.1 | Completo | `PATCH /{id}/recibir`, parcial o total | — | Inventario |
| T08 | Traslado por producto con FIFO/FEFO | 11.2 | Completo | `POR_PRODUCTO`: descuenta al despachar (mejora sobre Bilans, §21.5) | — | Inventario |
| T09 | Buscar productos con stock para el traslado | 11.2 | Completo | `stock/agrupado`, `existencias/alcance` | — | Inventario |
| T10 | Numeración del traslado | 11.2 | Completo | Prefijo `TRF` | — | Inventario |
| T11 | Listado y detalle del traslado con su estado | 20.5 | Completo | `GET /transferencias` y `/{id}` (incluye contenedores) | El detalle no muestra el stock disponible. | Inventario |
| T12 | Reservar el stock al crear el traslado | 11.2, 23.2 | Falta | Ni Bilans ni EXODIA reservan al crear | Reserva opcional al confirmar. | Inventario |

### Requisiciones y picking (§12)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| P01 | Requisición de materiales como documento propio | 12.1, 12.2 | Falta | Solo existe la orden de picking con referencia | Solicitud de materiales con detalle y avance. | Producción |
| P02 | Picking que descuenta y queda ligado a la referencia | 12.4 | Completo | `POST /picking`, `PATCH /{id}/ejecutar` | — | Inventario |
| P03 | Picking por avance parcial línea a línea | 12.4 | Falta | `ejecutar` es todo o nada (`PENDIENTE` → `COMPLETADO`) | Surtidos parciales y saldo pendiente. | Inventario |
| P04 | Picking múltiple: todas las líneas en una llamada | 12.5 | Completo | Ejecutar la orden procesa todas sus líneas | — | Inventario |
| P05 | Picking general asistido por escaneo (valida el barcode leído) | 12.6 | Parcial | Con FEFO/FIFO se ignora `contenedorId`; solo se respeta en `MANUAL` (`PickingServiceImpl.procesarLineaPicking`) | Surtir el contenedor escaneado y validar que sirve para la línea. | Inventario |
| P06 | Validar reservas al pickear | 12.6 | Completo | `ReservasDeReferencia` | — | Inventario |
| P07 | Cerrar la requisición a mano y liberar reservas | 20.6 | Parcial | `PATCH /{id}/cancelar` solo en `PENDIENTE`; no libera reservas | Cierre con motivo que libere lo reservado. | Inventario |
| P08 | Ubicaciones y barcodes reservados por material | 20.6 | Parcial | Se obtiene contenedor por contenedor en `/reservas` | Consulta por referencia. | Inventario |
| P09 | Estado «procesada en inventario» al completar | 12.4 | Completo | Orden `COMPLETADO`, evento `PickingCompletadoEvent` | — | Inventario |
| P10 | Cambiar estados de la orden de producción | 12.7 | Falta | `ProduccionAdapterStub` | Integración real. | Producción |
| P11 | Partida contable del consumo de materia prima | 12.7 | Falta | `ContabilidadAdapterStub` | Asiento real con costo. | Contabilidad |

### Ventas y facturación (§13 y §18)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| S01 | Cola de ventas facturadas pendientes de descontar | 13 | Descartado a propósito | Ventas despacha antes de emitir el DTE; una salida por venta (V415) | Un DTE emitido fuera de Ventas no descuenta nada. | Inventario |
| S02 | Descontar una venta registrando de qué barcode salió | 13 | Completo | `POST /ventas-ajustes` con `asignaciones`; `GET /ventas-ajustes/salidas/{ventaId}` | — | Inventario |
| S03 | Descomponer combos en sus productos | 13, 18 | Falta | No existen combos en Catálogo ni en Ventas | Productos compuestos (kit) y su explosión al vender. | Catálogo |
| S04 | Validar disponibilidad y hacer el picking automático al vender | 18 | Completo | Ventas → `ventas-ajustes` (FEFO/FIFO, reservas) | — | Inventario |
| S05 | El descuento parte de la venta real (no de datos digitados) | 13 | Parcial | `VentasAdapterStub` acepta cualquier `ventaId` | Adaptador real y salidas solo desde Ventas (identidad de servicio). | Inventario |
| S06 | Reservas de picking y de pedidos | 18 | Completo | `/api/v1/reservas`, `ExpiracionReservasJob` | Ventas aún no reserva al confirmar ni libera al anular. | Inventario |

### Costos y reportes (§14)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| K01 | Inventario de costos: existencias valorizadas por producto | 14.1 | Parcial | `GET /reportes/valorizacion-actual` y CSV | Promedia el precio de los contenedores vivos, mezcla unidades y no trae nombres. | Inventario |
| K02 | Costo fijo configurable | 14.1 | Falta | No existe | Costo estándar por producto, si el negocio lo pide (en Bilans estaba incompleto, §21.6). | Inventario |
| K03 | Costo promedio móvil desde el historial de operaciones | 14.1, 14.2 | Falta | `CalculadorCosto.calcularPromedioPoInterado` existe y nadie lo llama | Costo fijado en cada movimiento. | Inventario |
| K04 | Exportar el inventario de costos a PDF y Excel | 14.1 | Falta | Solo CSV | PDF/XLSX. | Reportes |
| K05 | Registro auxiliar: saldo inicial, entradas, salidas y saldo en unidades y monto | 14.2 | Parcial | `GET /reportes/auxiliar-inventario` (`ReporteInventarioServiceImpl`) | Monto = cantidad × precio del contenedor; cuenta movimientos internos, traslados y conversiones como entradas y salidas; los cambios de precio no revalorizan; un producto por consulta. | Inventario |
| K06 | Auxiliar con cliente, proveedor y documento de cada movimiento | 14.2 | Falta | Solo tipo e id de referencia | Datos del documento y del tercero. | Inventario |
| K07 | Exportar el auxiliar a PDF y Excel | 14.2 | Parcial | CSV (`/auxiliar-inventario/exportar-csv`) | PDF y XLSX. | Reportes |
| K08 | Reporte F-983 (CSV del inventario físico) | 14.3 | Falta | No existe | Archivo F983v4 a partir del corte y del conteo de cierre. | Inventario |

### Máximos y mínimos (§15)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| X01 | Configurar mínimo y máximo por producto, unidad y bodega (alta, edición, baja, detalle) | 15 | Completo | `/api/v1/maximos-minimos` | — | Inventario |
| X02 | Releer el stock de una configuración o de todas a demanda | 15, 20.8 | Parcial | `RecalculoMaxMinJob` nocturno y `VigilanteStockMinimo` al confirmar cada movimiento | No hay endpoint para refrescar. | Inventario |
| X03 | Estado bajo / en promedio / exceso y filtro por estado | 15 | Falta | Enum `EstadoStock` sin uso; la respuesta no trae estado | Calcular y filtrar el estado. | Inventario |
| X04 | Tablero de todas las configuraciones con estadísticas | 20.8 | Parcial | La lista exige `bodegaId` | Lista general, filtros y conteos por estado. | Inventario |
| X05 | Exportar el reporte de máximos y mínimos | 15 | Falta | No existe | PDF/XLSX. | Reportes |

### Merma (§16)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| Y01 | Configuración de merma y porcentaje por defecto | 16 | Completo | `/api/v1/config-merma` | — | Inventario |
| Y02 | Merma manual por contenedor | 16 | Completo | `POST /api/v1/mermas` | — | Inventario |
| Y03 | Merma por producto con distribución automática FIFO | 16 | Falta | Solo por contenedor | Repartir entre contenedores según la política de salida. | Inventario |
| Y04 | Simular la distribución antes de aplicar | 16, 20.9 | Falta | No existe | Modo `simular`. | Inventario |
| Y05 | Validar que el contenedor soporte la merma | 16 | Completo | `PoliticaDeduccionStock` y tolerancias al registrar | — | Inventario |
| Y06 | Historial de operaciones de merma | 20.9 | Completo | `GET /api/v1/mermas` | — | Inventario |
| Y07 | Estadísticas históricas de merma | 16 | Falta | No existe | Agregados por producto, motivo y período. | Reportes |
| Y08 | Costo promedio y partida contable de la merma | 16 | Falta | Sin costo ni asiento | Asiento desde el evento de merma. | Contabilidad |

### Inventario documental (§17 y §20.10)

| Id | Funcionalidad de Bilans | § | Estado | En EXODIA (comprobado en el código) | Qué falta | Dueño |
|---|---|---|---|---|---|---|
| G01 | Alta de caja documental con su operación inicial | 17 | Falta | No existe | Todo el subsistema. | Gestión documental |
| G02 | Catálogos documentales (empresas, categorías, tipos, municipios, períodos, tipos de producto) | 17 | Falta | No existe | Todo. | Gestión documental |
| G03 | Ubicaciones documentales (alta, edición, estado, listado) | 17 | Falta | No existe | Todo. | Gestión documental |
| G04 | Impresión de barcodes de cajas y ubicaciones documentales | 17 | Falta | La biblioteca `codigos` es reutilizable | Todo. | Gestión documental |
| G05 | Ajuste de cantidad de una caja | 17 | Falta | No existe | Todo. | Gestión documental |
| G06 | Mover una caja entre ubicaciones | 17 | Falta | No existe | Todo. | Gestión documental |
| G07 | Movimiento masivo de una ubicación a otra | 17 | Falta | No existe | Todo. | Gestión documental |
| G08 | Consulta y panel del archivo documental | 17 | Falta | No existe | Todo. | Gestión documental |
| G09 | Detalle de un barcode y contenido de una ubicación | 17 | Falta | No existe | Todo. | Gestión documental |


### Deuda técnica de Bilans (§21), fuera del conteo

| Punto | Estado en EXODIA |
|---|---|
| 21.1 Números mágicos | Resuelto: catálogos por código y enums |
| 21.2 Dos criterios de picking | Resuelto: un tipo `PICKING` |
| 21.3 Standby fijo `locacion_id = 1` | Sin número fijo, pero el standby por bodega no se puede configurar (E06) |
| 21.4 Filtro de unidad no aplicado | **Sigue presente** en FEFO/FIFO (V04) |
| 21.5 Traslado descuenta al recibir | Resuelto: descuenta al despachar |
| 21.6 Costo fijo incompleto | No se implementó (K02) |
| 21.7 Merma automática desacoplada | Resuelto con `cantidadMerma` explícita (R05) |
| 21.8 y 21.9 Controlador gigante y sin dominio | Resuelto: capas y políticas de dominio |

## 3. Qué hace EXODIA que Bilans no hacía

- Kardex de solo inserción y saldo negativo impedido en la base (V420).
- Aislamiento por empresa, permiso por módulo y bloqueo pesimista en las salidas.
- Comandos idempotentes (`Idempotency-Key`) y una sola salida por venta.
- Políticas FEFO, FIFO o manual por empresa; exclusión de lotes vencidos, en cuarentena o bloqueados.
- Reservas con vencimiento, consumidas por el despacho.
- Conteo físico por bodega o por alcance; el de alcance admite conteo ciego y lo aprueba otra persona.
- Estructura física (zona, pasillo, estante, nivel) con generación masiva.
- QR además de CODE_128, etiquetas ZPL, lector universal de códigos.
- Ficha de existencias por alcance y trazabilidad de lote hasta la venta.
- Conciliación automática de diez reglas, con evento si algo no cuadra.
- Outbox con acuse, alertas de vencimiento y de stock mínimo, fotos de costo mensuales.
- Recepción contra orden de compra integrada y saldo inicial diferenciado para migraciones.

## 4. Obligaciones fiscales de El Salvador

Los artículos 142, 142-A y 143 se consultaron en una fuente secundaria ([art. 142](https://hazconta.com/leyes/codigo-tributario/art-142), [art. 142-A](https://hazconta.com/leyes/codigo-tributario/art-142-a), [art. 143](https://hazconta.com/leyes/codigo-tributario/art-143)) y la estructura del F-983 en el [manual oficial de carga F983v4](https://transparencia.mh.gob.sv/downloads/pdf/700-DGII-MN-2021-10220.pdf). Antes de cerrar el diseño, un contador debe contrastarlos con el texto consolidado vigente.

> **Urgente.** El ejercicio 2026 cierra en cinco días. El art. 142 pide inventario físico al final del ejercicio, y el informe se presenta en los dos primeros meses de 2027. Si alguna empresa ya opera con EXODIA, o migra desde Bilans con este cierre, hay que planificar el conteo del 31-12 ahora y decidir desde qué sistema sale el F-983 de 2026.

### 4.1 Registro de control de inventarios (arts. 142 y 142-A)

Es un registro permanente e independiente, obligatorio para quien transfiere bienes muebles (también productores, constructores y servicios que entregan bienes).

| Exigencia del art. 142-A | Hoy en EXODIA |
|---|---|
| Encabezado: título, contribuyente, período, NIT y NRC | No. Los datos están en Configuración |
| Correlativo de cada operación y fecha | Fecha sí; no hay correlativo propio del registro (solo el id técnico) |
| Número del documento de respaldo (CCF, factura, nota, sujeto excluido, declaración de mercancías) | **No** se captura en la recepción; las salidas guardan el id de la venta, no el DTE |
| Nombre y nacionalidad del proveedor | Solo `proveedorId`; Catálogo no tiene nacionalidad |
| Descripción que identifique el producto | En Catálogo; el auxiliar no la trae |
| Fuente del costo (compras locales, retaceo, hoja de costo) | No |
| Unidades de entrada, salida y saldo | Sí, con el defecto de contar movimientos internos |
| Montos a costo de entradas, salidas y saldo | **No confiables** (K03, K05) |
| Ajustes por descuentos, rebajas, bonificaciones y precios | El cambio de precio queda sin importe |
| Cuadre al 31-12 contra el inventario físico valuado | Hay conteo, no el informe de cuadre valorizado |
| Retiros, consumos y mermas | Mermas y picking sí; falta distinguir el retiro y autoconsumo |
| Control por casa matriz y por cada establecimiento | No hay sucursal |

El art. 143 permite, a opción del contribuyente, costo de última compra, promedio directo de las últimas cinco compras, promedio ponderado o PEPS (además de reglas agropecuarias); el método no se cambia sin autorización. El costo de adquisición incluye fletes, seguros y derechos de importación. Recomendación: **promedio ponderado** por empresa y producto, detrás de una estrategia `MetodoValuacion` para añadir PEPS sin tocar casos de uso.

### 4.2 Informe F-983 de inventario físico

- Lo presentan los contribuyentes con ingresos de 2,753 salarios mínimos mensuales o más, con firma, en los dos primeros meses del año. El inventario físico al inicio y al cierre es más amplio: aplica aunque no se llegue al umbral.
- Archivo CSV separado por punto y coma, **sin encabezados**:

| Col. | Dato | Formato | De dónde saldría |
|---|---|---|---|
| A | Denominación y descripción | texto 50 | Catálogo (`nombre`) |
| B | Código de inventario | texto 25 | Catálogo (`sku`) |
| C | Unidad de medida | numérico, 25 | Falta el código oficial por unidad |
| D | Unidades del inventario final | 12 enteros, 10 decimales | Corte al 31-12 cuadrado con el conteo |
| E | Costo unitario sin IVA | igual | Costeo (no existe) |
| F | Costo total (D × E) | igual | Calculado |
| G | Categoría: 01 terminado, 02 en proceso, 03 materia prima, 04 construcción | 2 | Falta en la ficha |
| H | Referencia en libros: 01 costos, 02 retaceos, 03 compras locales | 2 | Falta en la recepción |
| I | Ejercicio | 4 | Parámetro |

El manual no trae el catálogo de códigos de la columna C, y la página de formularios del MH aún lista la versión 3 frente a la 4 del manual: confirmar ambas cosas en el portal.

### 4.3 ¿Inventario o Reportes?

**Los datos, el costo y el cierre van en Inventario; el formato, en Reportes.**

- El costo de cada movimiento se fija en la misma transacción que el movimiento. Calcularlo después, en otro servicio, daría cifras distintas según cuándo se ejecute.
- Reportes no lee bases ajenas (documento 00, §7). Inventario expone `/interno/v1/inventario/fuentes/registro-control` y `/fuentes/inventario-fisico`, paginadas; Reportes les pone encabezado, marca, PDF, XLSX, programación y el CSV del F-983.
- SOLID: cambia el formulario de Hacienda y solo cambia Reportes (una estrategia por formato); cambia el método de valuación y solo cambia Inventario.
- Mientras Reportes no exista y por el plazo, Inventario puede entregar el CSV del F-983 con un `ExportadorInventarioFisico` que después se muda.

## 5. Trabajo dentro de Inventario

Las migraciones empiezan en V421. Tamaño: S (hasta 2 días), M (3 a 5), L (más de una semana); son tamaños relativos para una persona, no plazos medidos. Toda pieza lleva prueba unitaria y de integración con repetición, concurrencia y empresa ajena.

| # | Prio. | Tam. | Brecha (filas) | Diseño | Pruebas clave |
|---|---|---|---|---|---|
| 1 | P0 | S | Unidades mezcladas tras convertir (V04, N05) | Filtro `unidad_id` en `findContenedoresDisponiblesFEFO/FIFO` y en `SelectorStockVenta`; stock, costo y máximos/mínimos agrupan por unidad o convierten a la base | Convertir caja a unidad y despachar; saldo por producto |
| 2 | P0 | M | Salida contra la venta real (S05) | `VentasAdapterRest` por canal interno; `ventas-ajustes` solo con identidad de servicio. Depende de C1 | Venta inexistente, cantidades distintas, venta ajena |
| 3 | P0 | L | Costeo promedio ponderado (K03, K01) | V421: `costo_unitario` y `costo_total` en `inv_operaciones` y `inv_costos_producto` (saldo y promedio, bloqueo por empresa y producto); `MetodoValuacion` con `PromedioPonderado`; `OperacionService` los fija; el precio de la orden llega por `ComprasAdapterRest`; carga inicial desde saldo inicial y conciliación del histórico | Dos recepciones concurrentes; salida y devolución; traslado no cambia el costo |
| 4 | P0 | M | Existencias a fecha, cierre y F-983 (Q02, K08) | `GET /existencias/corte?fecha=`; V422 `inv_cierres` (conteo ligado, diferencias valorizadas y justificadas); `GET /reportes/f983?ejercicio=&formato=csv` | Corte con movimientos posteriores; CSV sin encabezados, `;`, decimales; cierre repetido |
| 5 | P0 | L | Registro de control 142-A (N03, K05, K06) | V423: tipo, número y fecha de documento, origen del costo y datos del tercero copiados en recepción y salida; correlativo por registro; `GET /reportes/registro-control` excluyendo movimientos internos y traslados dentro del mismo establecimiento | Saldo y monto cuadran con K03; ajuste de precio con importe |
| 6 | P1 | S | Standby y ubicaciones no despachables (E05, E06, M02, M05, M07) | `ubicacionStandbyId` en `PATCH /bodegas/{id}`; `InicializadorBodega` (bean sustituible) al crear; FEFO, FIFO y ventas respetan `permitePicking` | Standby no se vende; bodega nueva |
| 7 | P1 | S | Borrados seguros (E04, E11, E14) | `VerificadorUso` (uno por agregado) antes de desactivar; 409 | Con stock, sin stock, ajeno |
| 8 | P1 | S | Corregir lote y vencimiento (Q05) | `PATCH /lotes/{id}` con `numeroLote` y `fechaVencimiento`, motivo obligatorio; actualiza lote y contenedores, no el kardex; auditoría | Choque con otro lote; FEFO reordena |
| 9 | P1 | S | Barcode propio e impresión masiva (N07, N10) | `codigoNuevo: true` en la línea de recepción; `contenedorIds` y `recepcionId` en `POST /etiquetas/lotes/zpl` | Código duplicado; tope de 500 |
| 10 | P1 | M | Faltantes y edición de traslados (T02, T03, T06) | `PUT /transferencias/{id}/lineas` en BORRADOR; `PATCH /{id}/cierre-forzado` que ajusta el faltante con motivo | Cierre repetido; recepción concurrente |
| 11 | P1 | M | Picking parcial y por escaneo (P03, P05, P07, P08) | `POST /picking/{id}/lineas/{lineaId}/surtidos` (contenedor y cantidad, idempotente), estado `PARCIAL`, `PATCH /{id}/cerrar` que libera reservas; V424 si hace falta | Doble escaneo; contenedor ajeno o no vendible |
| 12 | P2 | S | Máximos y mínimos (X02, X03, X04) | Estado calculado con `EstadoStock`; lista sin `bodegaId` con filtro; `POST /maximos-minimos/recalculo` | Límites exactos |
| 13 | P2 | M | Merma por producto y simulación (Y03, Y04) | `POST /mermas/por-producto` con `simular` y clave; reutiliza `PoliticaOrdenSalida` | Reparto y concurrencia |
| 14 | P2 | S | Movimientos en bloque (M03, M06) | `POST /movimientos/lotes` por ids, lote o recepción | Todo o nada |
| 15 | P2 | S | Consultas (Q01, Q08, Q10, E16) | Más filtros, listas de ids, valor total, endpoint de cálculo de conversión | Filtros combinados |
| 16 | P2 | S | Datos del contenedor y motivos (N02, N08, A04) | Campos en recepción; `reusarCodigo` en configuración de empresa; tabla `inv_motivos_ajuste` | Política activada y desactivada |
| 17 | P2 | S | Barcodes preimpresos y reserva al confirmar traslado (N11, T12) | `POST /etiquetas/rangos`; reserva opcional | Rango concurrente |
| 18 | P2 | S | Merma por porcentaje en recepción y monto contable (R05, A05) | Estrategia de merma sugerida; eventos con `monto` | Con y sin configuración |

## 6. Trabajo fuera de Inventario

| Brecha | Recomendación | Argumento |
|---|---|---|
| PDF/XLSX, estadísticas, programación, formato del F-983 y del registro (E08, Q04, K04, K07, X05, Y07) | **Servicio nuevo: Reportes** (ya previsto, documento 00 §7) | Responsabilidad distinta (presentar y programar), cruza varios servicios y se escala aparte |
| Partidas contables (A05, P11, Y08) | **Servicio nuevo: Contabilidad** | Plan de cuentas y partidas son otro lenguaje de dominio; consume eventos con monto y requiere el costeo antes |
| Requisiciones, órdenes de producción, ingreso de producto terminado (P01, P10, R09) | **Servicio nuevo: Producción**, cuando haya un cliente que produzca | Inventario solo ejecuta el consumo y el ingreso; la orden y su avance tienen ciclo propio |
| Nota de remisión desde ajuste o traslado (A06) | **Ampliar Facturación** (ya tiene la estrategia 04) | Es un documento fiscal; Inventario publica el hecho y no conoce el DTE |
| Productos por proveedor, combos, categoría F-983, código de unidad MH, país del proveedor (R08, S03) | **Ampliar Catálogo** | Son datos maestros. La explosión de un kit la pide Ventas y la ejecuta Inventario como líneas normales |
| Establecimientos para el registro por sucursal | **Ampliar Configuración** (documento 00, fase C2) | La sucursal es de la empresa; Inventario guarda `bodega.sucursal_id` |

### 6.1 Inventario documental (§17): otro dominio

Sí es otro dominio, y la propia especificación de Bilans recomienda no mezclarlo (§17). No tiene producto de Catálogo, costo, lote, venta ni obligaciones de los arts. 142 y 143; sus catálogos son de archivo (empresa, categoría, tipo de documento, municipio, período). Meterlo en `inv_contenedores` obligaría a volver opcionales `producto_id`, `unidad_id` y `precio_unitario` y a excluirlo de cada saldo, del registro y del F-983 (rompe la responsabilidad única y la sustitución).

- **Recomendación:** si un cliente lo pide, un servicio pequeño propio (`archivo`, «Gestión documental») que reutilice `codigos`, `sesion-cliente` y la idea de ubicaciones. Con retención documental, préstamos y disposición final sería además vendible por separado.
- **Ahora no:** no aporta a la operación comercial ni al cumplimiento. Queda como decisión del negocio y explica buena parte de las filas «Falta».

No conviene separar bodegas, lotes, picking ni kardex en más servicios: comparten la transacción del stock.

## Anexo: cada función del §20 y su fila (124 funciones)

**20.1 `InventarioController`**: `conversionUnidadesInventario` → V01, V02, V03; `imprimir` → N10; `barcodesPdf` → N09, N10; `barcode` → N11; `getConversionesByUnidadInicio` → E16; `consultaInventario` → Q01; `updateLoteFecha` → Q05, Q06; `getLocaciones` → E12; `getProductosProveedor` → R08; `consultaInventarioDetalle` → Q08; `consultaInventarioPorProductoBodega` → Q10; `ajusteDeInventario` → Q11; `storeAjusteInventario` → A01 a A06; `storeAjustePrecio` → A07; `reporteF983` → K08; `detalleReservas` → Q07; `inventarioDeCostoIndex` → K01; `reportInventarioDeCosto` → K01, K04; `auxiliarInventarioIndex` → K05; `reportAuxiliarInventario` → K05, K07; `maximosMinimosIndex` → X04; `reportMaximosMinimos` → X04, X05.

**20.2 `InventarioRepository`**: `createPickingOperation` → P02; `getContainerAvailableByProduct` → Q12; `consultasInventarioProductoBodega` → Q10; `consultasInventario` → Q01, Q08; `consultasInventarioReq` → Q12, V04; `consultasInventarioAjuste` → Q11; `movimientoInventarioPorContenedor` → M01, M02, M05; `reporteInventarioDeCosto` → K01, K04; `costoInventario` → K01, K02; `reportPdfAuxiliarInventario` → K07; `auxiliarInventario` → K05, K06; `acumuladoAntesDe` → K05; `costoPromedio` → K03.

**20.3 `RecepcionController`**: `getLocalidad` → E12; `create` → R01; `storeContainer` → R01, R02, R03, N07, N08; `obtenerCantidadProductoBodega` → R06; `getUnidadByProducto` → R07.

**20.4 `MovimientosController`**: `movimientoContenedor` → M02, M03, M04; `movimientoContenedorPorLote` → M06; `movimientoContenedorPorLoteGetLocalidad` → E12; `movimientoContenedorTemporal` → M05; `storeMovimientoContenedor` → M01; `storeMovimientoContenedorTemporal` → M05.

**20.5 `TrasladoInventarioController`**: `index` → T11; `create` → T01, T02; `getContenedorTraslado` → T03; `store` → T01; `agregarContenedorTraslado` → T02; `deleteItemTraslado` → T02; `cerrarTraslado` → T04; `getTraslados` → T07, T11; `getProveedoresTraslado` → T11; `getProductosProveedorTraslado` → T11; `getFieldsProductoProveedorTraslado` → T11; `getBarcodesByTraslado` → T11; `getFieldsByBarcodeTraslado` → T11, T05; `getUnidadesMedida` → E13; `indexTrasladoPorProductos` → T11; `createTrasladoPorProducto` → T08; `buscarProductosConStock` → T09; `storeTrasladoPorProducto` → T08, T10; `recibirTraslado` → T07; `storeRecibirTraslado` → T07, T08; `detalleTraslado` → T11; `updateTrasladoPorProducto` → T02; `eliminarDetalleTraslado` → T02; `agregarDetalleTraslado` → T02.

**20.6 `InvRequisicionesController`**: `index` → P03, P05; `indexListadoNoSelect` → P04; `pickMultiple` → P04; `picking` → P05; `getMateriales` → P01; `getLocations` → P08; `cerrarRequisicion` → P07; `getMaterialesDetails` → P01; `storePicking` → P02, P05, P06; `barcode` → P05.

**20.7 `VentaAjusteController`**: `ajuste` → S01, S02; `calcularCantidadReal` → S01, S03.

**20.8 `MaximosMinimosController`**: `index` → X04; `create` → X01; `store` → X01, X03; `show` → X01; `edit` → X01; `update` → X01, X03; `destroy` → X01; `actualizarStock` → X02; `actualizarTodosLosStocks` → X02; `indexData` → X04.

**20.9 `MermaConfigurationController`**: `index` → Y01; `updateConfiguration` → Y01; `statistics` → Y07; `operationsData` → Y06; `processManualMerma` → Y02, Y03; `manualMerma` → Y02; `getProductContainers` → Y03, Q12; `simulateDistribution` → Y04; `validateContainerStock` → Y05.

**20.10 `InvDocumentController`**: `index` → G08; `inventoryData` → G08; `addContainer` → G01; `storeContainer` → G01; `documentType` → G02; `storeCompanies` → G02; `storeProductType` → G02; `storeMunicipalities` → G02; `storePeriods` → G02; `barcodesPdf` → G04; `generateBarcodesPdf` → G04; `invDocumentLocation` → G03; `indexData` → G03; `barcodesLocationPdf` → G04; `invDocumentLocationStore` → G03; `invDocumentLocationEdit` → G03; `invDocumentLocationStatus` → G03; `indexAdjustment` → G05, G06, G07; `infoBarcode` → G09; `adjustmentQty` → G05; `movementBarcode` → G06; `movementLocation` → G07; `barcodesInLocation` → G09.

