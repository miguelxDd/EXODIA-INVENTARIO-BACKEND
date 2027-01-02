# Exodia Inventario

[Catálogo](../catalogo/README.md) administra productos y proveedores. Configura `CATALOGO_BASE_URL` para validar referencias por empresa en recepción, picking, transferencia, salida de venta y configuración de productos. El adaptador REST envía los IDs de cada operación en una sola consulta. El permiso `inventario` permite esta comprobación. El alta de unidades sigue en Inventario mientras `INVENTARIO_UNIDADES_ADMINISTRACION` sea `inventario` (ver «Unidades»).

Las recepciones `ORDEN_COMPRA` se registran contra [Compras](../compras/README.md#recepción-e-inventario) con `COMPRAS_BASE_URL` (en desarrollo `http://localhost:8085`; HTTPS obligatorio en producción). Inventario consulta la orden con la sesión del usuario, crea el stock y registra la recepción en Compras al final de la misma transacción con una `Idempotency-Key` derivada de la clave del comando; si Compras rechaza, no se crea stock. El permiso `inventario` basta para recibir contra una orden aprobada. Las cantidades van en la unidad base: se usan `saldoBase` y `precioBase` (costo) de la orden y, si la línea trae `unidadBaseId`, la recepción debe ir en esa unidad.

Las operaciones de recepción, picking y despacho tienen condiciones de idempotencia. Consulta [los contratos vigentes y las comprobaciones antes de migrar](../operaciones/P0.md). El publicador HTTP necesita un receptor que confirme la entrega de cada evento.

Microservicio de inventario del ERP Exodia construido con Java 21 y Spring Boot. El diseño del dominio está centrado en contenedores trazables por código de barras y en un kardex de operaciones donde el stock siempre se calcula; no se persiste como una columna acumulada.

El repositorio ya no está solo en fase de base técnica. Hoy combina:

- modelo JPA amplio
- migraciones Flyway
- servicios de dominio
- servicios de aplicación
- API REST documentada con Swagger/OpenAPI
- DTOs y mappers
- una primera suite de pruebas unitarias

## Panorama actual

Estado observado directamente en el código:

- 30 entidades JPA en `domain/`
- 20 migraciones Flyway en `src/main/resources/db/migration`
- 52 archivos de aplicación entre `comando/` y `consulta/`
- 23 controllers REST
- 18 mappers MapStruct
- 44 archivos de test entre unitarios e integración

Cobertura funcional expuesta hoy por API:

- catálogos: bodegas, ubicaciones, unidades, conversiones
- consultas: stock y kardex
- recepciones
- ajustes
- ajustes por venta facturada
- transferencias
- picking
- conteos físicos
- reservas
- movimientos internos y standby
- extensiones: máximos y mínimos, merma, valorización y fotos de costo
- reportes operativos y etiquetas

Pendientes o incompletos a nivel de plataforma:

- no hay CRUD/API para empresas
- no hay end-to-end ejecutados en este entorno

## Stack y versiones

| Componente | Versión / estado |
| --- | --- |
| Java | 21 |
| Spring Boot | 4.0.4 |
| Maven Wrapper | 3.9.14 |
| Maven Wrapper plugin | 3.3.4 |
| Spring Data JPA | gestionado por Spring Boot 4.0.4 |
| Flyway | gestionado por Spring Boot 4.0.4 |
| PostgreSQL | base principal; la documentación interna apunta a PostgreSQL 18 |
| Spring Security | gestionado por Spring Boot 4.0.4 |
| SpringDoc OpenAPI | 3.0.0 |
| MapStruct | 1.6.3 |
| Lombok | 1.18.44 |
| H2 | dependencia de test declarada en `pom.xml` |

Coordenadas Maven actuales:

- `groupId`: `com.Exodia`
- `artifactId`: `Exodia-inventory`
- `version`: `0.0.1-SNAPSHOT`

## Principios del dominio

- el stock nunca se persiste; se reconstruye con `SUM(cantidad)` sobre `inv_operaciones`
- el contenedor es la unidad mínima trazable del inventario
- toda entrada, salida o ajuste relevante debe pasar por el kardex
- el proyecto usa DDD pragmático con capas claras de dominio, aplicación, persistencia e interfaz
- la lectura y la escritura ya están separadas en `aplicacion/consulta` y `aplicacion/comando`

## Arquitectura del código

Paquete base: `com.exodia.inventario`

Estructura principal:

- `config/`: configuración Spring, OpenAPI, seguridad y auditoría JPA
- `domain/`: entidades JPA, enums, eventos, value objects, políticas y servicios de dominio
- `aplicacion/comando/`: servicios de escritura
- `aplicacion/consulta/`: servicios de lectura
- `repository/`: repositorios Spring Data JPA y proyecciones
- `interfaz/rest/`: controllers REST
- `interfaz/dto/`: request y response DTOs
- `interfaz/mapper/`: mappers MapStruct
- `exception/`: excepciones de negocio y manejador global
- `util/`: constantes del módulo

Patrones visibles en el código:

- `ApiResponse<T>` como contrato de respuesta estándar
- `PaginaResponse<T>` para respuestas paginadas
- consultas de stock y kardex combinando JPQL y SQL nativo
- `open-in-view: false`
- `ddl-auto: validate`
- auditoría JPA habilitada vía `@EnableJpaAuditing`

## Base de datos

La base ejecutable del esquema está en las migraciones Flyway. Los documentos del directorio `db/` sirven como referencia de modelado y nomenclatura.

Grupos de tablas presentes:

- catálogos: empresas, bodegas, ubicaciones, unidades, conversiones, tipos y estados
- núcleo: lotes, contenedores, operaciones y reservas
- flujos: recepciones, transferencias, ajustes, picking y conteos
- extensiones: máximos/mínimos, merma, fotos de costo, secuencias de barcode y auditoría

Datos iniciales cargados por migración:

- tipos de operación
- tipos de ajuste
- estados de contenedor
- estados de transferencia

Importante:

- no existe CRUD de empresas en la API actual
- para usar casi todos los endpoints debes contar con al menos un registro en `inv_empresas`

## Documentos base del repositorio

- [`CLAUDE.md`](CLAUDE.md): arranque rápido y reglas mínimas
- [`.github/AGENTS.md`](.github/AGENTS.md): decisiones arquitectónicas y estándares del proyecto
- [`docs/inventario_arquitectura_java.md`](docs/inventario_arquitectura_java.md): arquitectura objetivo y estructura de referencia
- [`db/inventario_modelo_db.md`](db/inventario_modelo_db.md): modelo de base de datos y decisiones de diseño
- [`db/inventario_mapeo_bd_java.md`](db/inventario_mapeo_bd_java.md): mapeo entre nombres de BD y clases Java
- [`db/inventario_ddl_postgresql_es.sql`](db/inventario_ddl_postgresql_es.sql): DDL de referencia en PostgreSQL
- [`baseDeERPdeMigracion.md`](baseDeERPdeMigracion.md): análisis técnico del inventario legado a replicar o mejorar
- [`docs/qa_cierre_inventario.md`](docs/qa_cierre_inventario.md): checklist de QA y validación manual para cierre funcional
- [`plan.md`](plan.md): roadmap por fases

## Prerrequisitos

- JDK 21 instalado
- `JAVA_HOME` configurado correctamente
- PostgreSQL disponible localmente
- base de datos de desarrollo creada: `exodia_inventario`
- opcionalmente base de datos de prueba: `exodia_inventario_test`

Configuración por defecto en `application.yml`:

- URL: `jdbc:postgresql://localhost:5432/exodia_inventario`
- usuario: `exodia`
- contraseña: `exodia`
- puerto HTTP: `8080`
- context path: `/api`

Variables de entorno soportadas:

- `DB_USERNAME`
- `DB_PASSWORD`

Perfiles disponibles:

- `default`: PostgreSQL local en `exodia_inventario`
- `dev`: habilita `show-sql`, aumenta logs del módulo y deja `flyway.clean-disabled: false`
- `test`: usa `exodia_inventario_test` en PostgreSQL local

## Puesta en marcha local

1. Configura Java 21 y `JAVA_HOME`.
2. Crea la base de datos en PostgreSQL.
3. Exporta credenciales si no usarás las de ejemplo.
4. Ejecuta el proyecto con Maven Wrapper.

Ejemplo:

```bash
export JAVA_HOME=/ruta/a/jdk-21
export DB_USERNAME=exodia
export DB_PASSWORD=<tu contraseña local>
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Comandos útiles:

```bash
./mvnw clean compile
./mvnw test
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

## Empresa base para desarrollo

La empresa procede de [Accesos](../sesion-erp/README.md). Instala primero `sesion-cliente` desde la raíz del workspace y configura una cuenta con permiso `inventario`. Después de que Flyway cree el esquema, puedes insertar una empresa base manualmente:

```sql
INSERT INTO inv_empresas (codigo, nombre, nit)
VALUES ('EXODIA', 'Exodia', NULL);
```

Comprueba el ID creado y su correspondencia con la cuenta. Usa el token devuelto por el login en todas las llamadas.

```http
Authorization: Bearer <token>
```

## API disponible hoy

Todos los perfiles exigen la sesión Bearer. `X-Empresa-Id` es opcional y debe coincidir con la sesión. En los ejemplos, `TOKEN` es el valor de `datos.token`.
Tambien puedes enviar `X-Correlation-Id` (8 a 64 caracteres `A-Za-z0-9._:-`); si no se envia o no cumple, el servicio genera uno. Se devuelve en la respuesta, aparece en los registros, se reenvia a Catalogo, Compras y Ventas y queda en los eventos del outbox.

Los errores salen como `application/problem+json` (RFC 9457) con `type`, `title`, `status`, `detail`, `instance`, `codigo`, `servicio`, `correlacion` y los alias `exito`, `codigoError` (`INV-xxx`) y `mensaje`. La validacion de campos añade `errores: [{campo, mensaje}]`. Los fallos de otro servicio usan `ERP-<estado>`: 504 si agoto la espera y 503 si esta caido.

Nota importante sobre rutas:

- los controllers están mapeados con `/api/v1/...`
- en el `application.yml` actual no hay `context-path` adicional
- por eso las rutas efectivas hoy quedan como `/api/v1/...`

Módulos expuestos:

- `/api/v1/bodegas`: `POST`, `GET/{id}`, `GET`, `PATCH/{id}`, `DELETE/{id}/desactivar`
- `/api/v1/ubicaciones`: `POST`, `GET/{id}`, `GET?bodegaId=...` (ver «Ubicaciones desactivadas»), `GET /buscar`, `POST /vista-previa`, `PATCH/{id}`, `DELETE/{id}/desactivar`
- `/api/v1/unidades`: `POST`, `GET/{id}`, `GET` (`?incluirInactivas=true`), `PATCH/{id}`, `DELETE/{id}/desactivar`, `GET/{id}/uso`
- `/api/v1/conversiones-unidad`: `POST`, `GET/{id}`, `GET` (`?incluirInactivas=true`), `PATCH/{id}`, `DELETE/{id}/desactivar` (ver «Equivalencias»)
- `/api/v1/inventario/conversiones`: `POST`
- `/api/v1/inventario/stock`: `GET /contenedor/{id}`, `GET /barcode/{codigoBarras}`, `GET /producto-bodega`, `GET /consolidado`, `GET /agrupado`, `GET /proximos-a-vencer`, `GET /disponible-fefo`, `GET /disponible-por-producto`
- `/api/v1/inventario/kardex`: `GET`
- `/api/v1/recepciones`: `POST` (exige `Idempotency-Key`), `GET/{id}`, `GET`
- `/api/v1/ajustes`: `POST` (`Idempotency-Key` opcional), `GET/{id}`, `GET`, `PATCH /{id}/aprobar`, `PATCH /{id}/rechazar` (ver «Ajustes con aprobación»)
- `/api/v1/ventas-ajustes`: `POST` (solo administradores), `GET /salidas/{ventaId}`
- `/interno/v1` (token de servicio, acciones en `META-INF/exodia/acciones.json`): `ventas-ajustes`, `ventas-ajustes/salidas/{ventaId}`, `registro-control/documentos`, `ajustes-costo` (ver Ajuste de costo de compra), `bodegas/{id}`, `sucursales/{id}/uso`, `stock/disponible-fefo`, `stock/disponible-por-producto`, `unidades/{id}` y las fuentes de Reportes. Al atenderlas, Catálogo y Ventas se consultan con la identidad de Inventario
- `/api/v1/transferencias`: `POST` (`Idempotency-Key` opcional), `GET/{id}`, `GET`, `PATCH /{id}/confirmar`, `PATCH /{id}/despachar`, `PATCH /{id}/recibir`, `PATCH /{id}/cancelar`
- `/api/v1/picking`: `POST`, `PATCH /{id}/ejecutar`, `GET/{id}`, `GET`, `PATCH /{id}/cancelar`
- `/api/v1/conteos`: `POST` (`Idempotency-Key` opcional), `POST /{id}/lineas`, `PATCH /{id}/aplicar`, `GET/{id}`, `GET`, `PATCH /{id}/cancelar`
- `/api/v1/reservas`: `POST` (solo administradores), `GET`, `GET/{id}`, `GET /contenedor/{contenedorId}`, `PATCH /{id}/cancelar`
- `/api/v1/maximos-minimos`: `POST`, `GET/{id}`, `GET?bodegaId=...`, `PATCH/{id}`, `DELETE/{id}/desactivar`
- `/api/v1/mermas`: `POST`, `GET/{id}`, `GET`
- `/api/v1/config-merma`: `POST`, `GET/{id}`, `GET`, `PATCH/{id}`, `DELETE/{id}/desactivar`
- `/api/v1/configuracion-producto`: `GET/{productoId}` (la crea si falta), `PATCH/{productoId}`
- `/api/v1/configuracion-empresa`: `GET`, `PATCH`
- `/api/v1/movimientos/contenedores`: `POST /{id}/mover`, `POST /{id}/enviar-standby`, `POST /{id}/sacar-standby`
- `/api/v1/valorizacion`: `POST /foto-costo`, `GET /fotos-costo`
- `/api/v1/reportes`: `GET /auxiliar-inventario`, `GET /valorizacion-actual/paginada`
- `/api/v1/etiquetas`: `GET /{contenedores|ubicaciones|nodos}/{id}` (JSON con ZPL y SVG), `/zpl`, `/svg` y `/png` de cada uno, con `?simbologia=CODE_128|QR` (por defecto CODE_128) y las de GS1 en contenedores y lotes (ver «Códigos GS1 y enlaces QR»), y `POST /lotes/zpl` (ZPL de varias etiquetas)
- `/api/v1/estructura` (estructura física de la bodega): `GET /bodegas/{id}/arbol?incluirInactivos=`, `GET /nodos/{id}`, `GET /nodos/{id}/ubicaciones?descendientes=`, `POST /nodos`, `PATCH /nodos/{id}`, `DELETE /nodos/{id}`, `POST /bodegas/{id}/generaciones`. Una ubicación se cuelga de un nodo con `POST /api/v1/ubicaciones` y `nodoId`
- `/api/v1/lecturas`: `GET /{codigo}` y `GET ?codigo=` (usa el parámetro si el código lleva `/`); reconoce también enlaces de QR, SSCC y lecturas GS1

Detalles de estos contratos:

- **Salida y reserva manuales**: `POST /api/v1/ventas-ajustes` y `POST /api/v1/reservas` exigen `inventario.salida_venta.registrar` e `inventario.reserva.crear_manual` (por módulo, `inventario` y ser administrador de la empresa; 403 en otro caso): una salida manual por venta impide después el despacho real. Ventas usa las rutas `/interno/v1`, con token de servicio.
- **Ubicaciones desactivadas**: se leen para nombrar el kardex y los documentos antiguos. `GET /api/v1/ubicaciones/{id}` devuelve también las desactivadas y las de una bodega desactivada; `GET ?bodegaId=` lista las activas aunque la bodega esté desactivada y, con `incluirInactivas=true`, todas. Cada una trae `activo`. `/buscar`, `vista-previa` y las escrituras no las admiten.
- **Lotes por vencer**: `GET /api/v1/lotes/por-vencer` sin `dias` usa `diasAlertaVencimiento` de la empresa.
- **Rutas sin pantalla que se conservan**: las consultas por id (`/mermas`, `/config-merma`, `/maximos-minimos`, `/conversiones-unidad`, `/reservas` y `/motivos-ajuste`), `/cierres` (no hay cierre de 2026) y `/valorizacion` (fotos de costo).

- **Idempotencia en ajuste, transferencia y conteo**: la cabecera `Idempotency-Key` es opcional para no romper clientes antiguos. Con clave, la misma clave y el mismo cuerpo devuelven el resultado guardado; la misma clave con otro cuerpo responde 409; una clave con formato inválido, 400. Sin clave, cada llamada crea un documento nuevo. Usa el mismo mecanismo (`ComandoUnico`, `inv_comandos`) que recepciones y picking.
- **Etiquetas**: se componen con las plantillas de la biblioteca `codigos`, que dibujan el mismo diseño en ZPL, SVG y PNG (`CompositorEtiquetas` traduce los datos de Inventario e `ImpresorEtiquetas` imprime). El ZPL sale en ASCII, sin acentos. Un Code 128 largo ensancha la etiqueta. Las etiquetas de nodos y ubicaciones llevan la ruta (Bodega, Zona, Pasillo, Estante, Nivel). `POST /lotes/zpl` acepta `nodoIds`, `ubicacionIds` y/o `raizNodoId` (todo lo que cuelga, con `incluirNodos` e `incluirUbicaciones`) y rechaza más de 500 etiquetas. El PNG necesita fuentes en el JRE; sin ellas sale sin textos.
- **Lecturas**: resuelve el código de un lector láser o de cámara a `{ tipo, id, codigo, descripcion, bodegaId?, productoId? }` con `tipo` en `CONTENEDOR`, `UBICACION`, `ZONA`, `PASILLO`, `ESTANTE`, `NIVEL`, `RECEPCION`, `TRANSFERENCIA`, `PICKING` o `CONTEO`. Cada tipo es una implementación de `ResolutorLectura` (los documentos se reconocen por el prefijo de `BarcodeService`: `REC`, `TRF`, `PKG`, `CNT`) y siempre se filtra por la empresa de la sesión; si ninguna lo reconoce, 404. Una ubicación se busca por código de barras y después por código; si dos bodegas repiten el código, gana la de menor id.
- **Saldo inicial**: `tipoRecepcion=SALDO_INICIAL` registra saldos de apertura de una migración sin referencia de origen. Genera operaciones `SALDO_INICIAL` (signo +1, migración V417) en lugar de `RECEPCION`, de modo que el kardex distingue la carga inicial.

## Ajustes con aprobación

La empresa decide en `PATCH /api/v1/configuracion-empresa` (`inventario.parametro.gestionar`) qué ajustes manuales (`POST /api/v1/ajustes`) esperan aprobación:

| Campo | Valor |
|---|---|
| `ajusteAprobacion` | `NUNCA`, `SIEMPRE` (con la que empiezan las empresas nuevas) o `SOBRE_UMBRAL`. Las anteriores a V469 conservan la suya |
| `ajusteUmbralUnidades` | Suma de las diferencias de todas las líneas, sin signo, en la unidad base de cada producto |
| `ajusteUmbralValor` | Esas diferencias al costo promedio (al precio del contenedor si no hay), más el cambio de precio por la existencia, sin signo |

Con `SOBRE_UMBRAL` hace falta al menos un umbral (400 `INV-004`) y basta superar uno; igualarlo no lo supera, y un cambio de solo precio no cuenta unidades. Al enviar `ajusteAprobacion`, los dos umbrales se reemplazan por los enviados (omitirlo lo borra); sin él, solo cambia el umbral que venga. Conteos, cierres forzados y salidas por venta no pasan por aprobación.

El `POST` responde 201 como siempre. Si requiere aprobación, `estado` es `PENDIENTE`: no hay movimiento en el kardex ni cambio de precio, el stock no se reserva y cada contenedor va en una sola línea. La lista se filtra con `GET /api/v1/ajustes?estado=PENDIENTE`. La respuesta trae `version`, `solicitadoPor`, `resueltoPor`, `resueltoEn` y `motivoRechazo`.

En el modo por módulos solo aprueban y rechazan los administradores; además, la plantilla `supervisor_bodega` y los roles que incluyan la acción.

| Ruta (`inventario.ajuste.aprobar`) | Cuerpo | Resultado |
|---|---|---|
| `PATCH /api/v1/ajustes/{id}/aprobar` | `{"version":0}` | 200, `APLICADO` |
| `PATCH /api/v1/ajustes/{id}/rechazar` | `{"version":0,"motivo":"…"}` (hasta 500) | 200, `RECHAZADO` |

Al aprobar se aplica la **diferencia** pedida, no el saldo: si desde la solicitud salieron 3 unidades, el saldo final las descuenta también. El precio pedido se aplica tal cual.

| Error | HTTP | Cuándo |
|---|---|---|
| `INV-048` | 409 | Quien aprueba o rechaza es quien lo pidió |
| `INV-053` | 409 | El ajuste ya no está `PENDIENTE` |
| `INV-008` | 409 | La `version` no es la actual |
| `INV-054` | 409 | El contenedor ya no admite la salida (sin stock, reservado o en un estado que no deja), cambió de unidad o se trasladó a otra bodega |
| `INV-055` | 422 | Al crear: un contenedor no está en la bodega del ajuste |
| `ACC-105` | 404 | Ajuste de una bodega fuera del alcance |

Un ajuste pendiente bloquea el cambio de unidad base de sus productos.

## Permisos por acción

Cada manejador declara su acceso con `@RequiereAccion`; las acciones, su módulo heredado y las concesiones a otros servicios están en `META-INF/exodia/acciones.json`. Solo vale la acción del usuario. `PermisosHeredadosTest` compara ruta por ruta con `src/test/resources/seguridad/matriz-legada.csv` y `CoberturaAccionesTest` falla si un manejador no declara su acceso.

Sin `inventario.costo.consultar`, las respuestas de `/api` no incluyen los campos de costo, precio de compra ni valor (`@CampoDeCosto`): existencias, kardex, lotes, corte, recepciones, ajustes, conversiones, auxiliar y cierres. Las fuentes del registro de control y del F-983 de `/interno` no se recortan; ver «Fuentes internas para Reportes».

## Devoluciones a proveedor

Compras las aprueba y Bodega las despacha: `GET /api/v1/inventario/devoluciones-proveedor`, `GET /{id}` (con los contenedores de los que puede salir, también en cuarentena) y `POST /{id}/despacho` (`Idempotency-Key`, `{lineas:[{contenedorId,cantidad}]}`), con `inventario.devolucion_proveedor.despachar`. Las operaciones `DEVOLUCION_PROVEEDOR` salen al costo promedio vigente y, si Compras no acepta el despacho, no queda nada. Compras confirma con `POST /interno/v1/devoluciones-proveedor/por-referencia/{referencia}/resolver` y, al anular, repone con `POST …/{id}/reintegrar` (`DEVOLUCION_ANULADA`, al mismo importe).

## Disponible por producto

`GET /api/v1/inventario/stock/disponible-por-producto?bodegaId=1&productoId=10&productoId=11` (`inventario.stock.consultar`) y, para Ventas, `GET /interno/v1/stock/disponible-por-producto` con los mismos parámetros (`inventario.disponibilidad.consultar`). Entrega `[{productoId, unidadId, disponible}]`: lo vendible sin reservas, con las mismas reglas que `disponible-fefo`. Entre 1 y 100 productos (400 `INV-004`); uno sin existencias no aparece; bodega ajena o fuera del alcance, 404.

## Fuentes internas para Reportes

`GET /interno/v1/` + `fuentes-reporte/registro-control`, `fuentes-reporte/inventario-fisico`, `kardex`, `stock/consolidado`, `existencias/corte`, `reportes/auxiliar-inventario`, `reportes/valorizacion-actual/paginada`, `bodegas`, `ubicaciones` y `unidades` atienden con los mismos parámetros, campos y alcance que sus rutas `/api` (son el mismo manejador). Cada una exige su acción de servicio (concedida a `reportes`) y un token con usuario; sin él, 403 (`unidades` es la que ya usaba Catálogo).

Costos: el token delegado solo trae las acciones que pide el consumidor. `kardex` y `stock/consolidado` los omiten salvo que también traiga `inventario.costo.consultar`. Registro de control, inventario físico, corte, auxiliar y valorización los llevan siempre, porque todo reporte que los lee exige esa acción al usuario; Inventario no puede comprobarlo por sí mismo.

## Salidas por contenedor

Cada fila de `GET /api/v1/inventario/stock/consolidado` trae `salidas.{venta,traslado,ajuste,merma}`, cada una `{permitida, motivo}`, evaluadas con las mismas políticas que ejecutan la operación:

| Operación | Impide |
|---|---|
| `venta` (venta y picking) | estado distinto de DISPONIBLE o RESERVADO; standby, ubicación sin picking o zona que no despacha; lote no activo; vencido (salvo «vender vencidos»); todo reservado |
| `traslado` (por contenedor) | estado; todo reservado |
| `ajuste` (bajar la cantidad) | estado; todo reservado |
| `merma` (del contenedor) | estado; todo reservado; sin apartar cuando la empresa lo exige |

Desde una ubicación de standby se puede trasladar por contenedor (es como se libera) pero no surtir ni vender; el traslado por producto la excluye. Un contenedor en estado `EN_STANDBY` (enviado con `enviar-standby`) se libera con `sacar-standby`. No se anticipan los límites de merma ni el bloqueo temporal por cambio de unidad, que dependen de la petición. Una orden con reserva propia puede usar lo reservado aunque `venta` diga que todo está reservado.

## Códigos GS1 y enlaces QR

EXODIA siempre lee GS1 y solo genera SSCC con un prefijo GS1 registrado.

- **Prefijo GS1**: se registra en Configuración. Inventario lo copia en `inv_empresas` desde `GET /interno/v1/empresas/{id}` con `CONFIGURACION_URL` y su token de servicio (`configuracion.empresa_estado.consultar`), como mucho una vez por minuto y empresa (`inventario.gs1.vigencia`). Sin identidad de servicio o sin respuesta se conserva la copia anterior.
- **SSCC**: cada contenedor nuevo de una empresa con prefijo recibe uno (`inv_contenedores.sscc`, serie en `inv_secuencias_sscc`). Los creados antes de registrar el prefijo no tienen. Si la serie ya no cabe en el SSCC, el contenedor se crea sin él y se registra el error.
- **Simbologías** (contenedores y lotes): `GS1_128`, `ITF_14` y `GS1_DATA_MATRIX` codifican GTIN, vencimiento y lote con el `gtin14` de Catálogo. Sin GTIN responden 422 `INV-038`.
- **Plantillas** (contenedores y lotes): `?plantilla=lote-gs1` (con `GS1_128` o `GS1_DATA_MATRIX`) y `?plantilla=logistica-gs1` (solo contenedores). Sin SSCC responde 422 `INV-039`; el GTIN del contenido es opcional en la logística.
- **QR como enlace**: con `EXODIA_ENLACE_BASE` (HTTPS, o HTTP en `localhost`) los QR de contenedor, ubicación, nodo, lote y rangos llevan `<base>/e/<código>?em=<empresa>`. `qrComoEnlace` de `/api/v1/configuracion-empresa` lo apaga; las empresas anteriores a V456 lo tienen apagado.
- **Lecturas**: `GET /api/v1/lecturas?codigo=` acepta el código interno, el enlace de un QR (el de otra empresa es 404), un SSCC (contenedor, con lote, vencimiento y saldo) y una cadena GS1 con (01) o (02): devuelve `LOTE` si el lote ya existe y `PRODUCTO` si no, con GTIN, lote, vencimiento, cantidad y serie. Catálogo resuelve el GTIN.

## Unidades

- `inv_unidades` guarda `magnitud`, `factor_referencia` y `decimales`. Dos unidades de la misma magnitud convierten solas (1 lb = 0.45359237 kg); las propias (`OTRA`) y los cruces entre magnitudes necesitan una regla en `inv_conversiones`. `EquivalenciaUnidad` es la única fuente de factores.
- `INVENTARIO_UNIDADES_ADMINISTRACION=catalogo` (tras migrar): `POST/PATCH/DELETE /api/v1/unidades` responden 409 `INV-034` y una unidad desconocida se trae de `GET /interno/v1/unidades/{id}` de Catálogo.
- `PUT /interno/v1/unidades/{id}/proyeccion` (servicio `catalogo`, `inventario.unidad.proyectar`): conserva el id e ignora con 200 una versión que no sea mayor que la guardada.
- `GET /api/v1/unidades/{id}/uso` devuelve `{unidadId, enUso, usos[]}`; Catálogo usa `GET /interno/v1/unidades`, `/unidades/{id}/uso` y `/conversiones-unidad` (`inventario.unidad.consultar`).

### Equivalencias

Las reglas de `inv_conversiones` siguen a las unidades: con `INVENTARIO_UNIDADES_ADMINISTRACION=catalogo` su dueño es [Catálogo](../catalogo/README.md#equivalencias-entre-unidades) e Inventario guarda una copia de solo lectura.

- `POST`, `PATCH` y `DELETE /api/v1/conversiones-unidad` responden 409 `INV-052`. `GET` sale de la copia y lo admite también el permiso `catalogo` y cada regla indica `activo`.
- `PUT /interno/v1/conversiones-unidad/{id}/proyeccion` (servicio `catalogo`, `inventario.unidad.proyectar`): `{productoId, unidadOrigenId, unidadDestinoId, factor, operacion, activo, version}`. Conserva el id, ignora una versión menor que la guardada y reemplaza otra regla del mismo par. 409 `INV-030` al desactivar una regla con existencias convertidas, salvo que un cambio de unidad base ya aplicado la haya dejado sin efecto; 404 si el id o una unidad son de otra empresa.
- Antes de cambiar el dueño, un administrador de cada empresa ejecuta en Catálogo `POST /api/v1/equivalencias-unidad/importacion-inventario`.
- Las líneas de ajuste, conteo y merma guardan su `unidadId`: convertir un contenedor después no reescribe el histórico.

## Swagger y OpenAPI

- Swagger UI: `http://localhost:8080/api/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/api/api-docs`

## Ejemplos rápidos

Crear una bodega:

```bash
curl --request POST 'http://localhost:8080/api/v1/bodegas' \
  --header 'Content-Type: application/json' \
  --header "Authorization: Bearer $TOKEN" \
  --data '{
    "codigo": "BOD-CEN",
    "nombre": "Bodega Central",
    "direccion": "San Salvador",
    "ciudad": "San Salvador",
    "pais": "El Salvador",
    "esProductoTerminado": false,
    "esConsignacion": false
  }'
```

Crear una recepción:

```bash
curl --request POST 'http://localhost:8080/api/v1/recepciones' \
  --header 'Content-Type: application/json' \
  --header "Authorization: Bearer $TOKEN" \
  --data '{
    "bodegaId": 1,
    "tipoRecepcion": "MANUAL",
    "proveedorId": 10,
    "comentarios": "Carga inicial",
    "lineas": [
      {
        "productoId": 1001,
        "unidadId": 1,
        "ubicacionId": 1,
        "cantidad": 12,
        "cantidadMerma": 1,
        "precioUnitario": 8.50,
        "numeroLote": "L-20260325",
        "fechaVencimiento": "2026-12-31"
      }
    ]
  }'
```

`cantidadMerma` es opcional. Si se envia, la recepcion registra la entrada y descuenta esa porcion automaticamente como merma del mismo contenedor.

Consultar stock consolidado:

```bash
curl 'http://localhost:8080/api/v1/inventario/stock/consolidado?pagina=0&tamanio=20' \
  --header "Authorization: Bearer $TOKEN"
```

## Pruebas

Estado actual del testing:

- 37 archivos de test unitario
- 7 archivos de test de integración con `@SpringBootTest` y Testcontainers
- 0 tests end-to-end

Cobertura observada:

- value objects
- políticas de dominio
- servicios de dominio
- `BarcodeService`
- `OperacionService`
- consultas de stock y kardex

Aunque la superficie REST ya es mucho mayor, la cobertura automática todavía no es total ni cubre todos los flujos end-to-end.
Aunque la cobertura todavía no es total, el repositorio ya incluye varias pruebas de integración con `@SpringBootTest` y Testcontainers para flujos principales.

## Costeo, cierre y registro de control

- Costo promedio ponderado por empresa y producto en la unidad base (`MetodoValuacion`), fijado en la misma transacción del movimiento y guardado en tablas de solo inserción (`inv_costos_operacion`). Entrada al precio de la línea o de la orden de compra, salida al promedio, devolución (`DEVOLUCION` con `referenciaOrigenId` = venta) al costo de la salida original y ajuste de precio por importe. Traslados y movimientos no cambian el costo.
- `GET /api/v1/existencias/corte?fecha=` y `POST /api/v1/cierres` (con `Idempotency-Key`, ligado a conteos aplicados; diferencias justificadas; uno por ejercicio).
- Fuentes para Reportes: `GET /api/v1/fuentes-reporte/registro-control` e `/inventario-fisico` (`operaciones/contrato-fuentes-reporte.md`). Con `bodegaId`, el registro incluye los traslados de la bodega con correlativo 0.
- `POST /api/v1/registro-control/documentos` adjunta una vez el DTE y el cliente a una venta, picking u otro movimiento ya registrado; mientras tanto figura como `INTERNO`.
- Recepción: `documento`, `codigoNuevo`, datos del contenedor, `aplicarMermaSugerida` y `GET /api/v1/recepciones/merma-sugerida`. `reusarCodigo` en `/api/v1/configuracion-empresa`. Etiquetas en lote por `contenedorIds` o `recepcionId`.
- Los eventos de inventario incluyen `monto` valorizado cuando cambian el valor.

## Eventos hacia Notificaciones (RabbitMQ)

Se publican con la biblioteca `mensajeria` en el exchange `exodia.eventos`, con origen `inventario` y `versionEsquema` 1. Cada evento se anota en `inv_outbox` en la misma transacción que el cambio. Con `MENSAJERIA_ENABLED=false` (valor por defecto) Inventario arranca sin RabbitMQ y los eventos quedan pendientes; al activarlo se publican los acumulados de stock y conciliación; los avisos de lote no se generan mientras está apagada. La conexión usa `SPRING_RABBITMQ_HOST`, `SPRING_RABBITMQ_PORT`, `SPRING_RABBITMQ_USERNAME` y `SPRING_RABBITMQ_PASSWORD`.

| Tipo | Cuándo | `datos` |
|---|---|---|
| `inventario.stock.bajo-minimo` | Al confirmar un movimiento (o el recálculo) que deja un producto por debajo de su mínimo en una bodega. Una vez por cruce; se rearma cuando el saldo vuelve a alcanzar el mínimo o se cambia el mínimo | `productoId`, `producto`, `sku`, `bodegaId`, `bodega`, `existencia`, `minimo`, `unidad` |
| `inventario.lote.por-vencer` | Tarea diaria (06:00 de El Salvador), solo con `MENSAJERIA_ENABLED=true`, para los lotes con saldo. Un aviso al entrar en `diasAlertaVencimiento` (90 por defecto) y otro al pasar a `diasAlertaCritica` (30 por defecto); no se repite aunque el lote reciba más saldo | `productoId`, `producto`, `sku`, `loteId`, `lote`, `bodega`, `fechaVencimiento`, `diasRestantes`, `cantidad`, `unidad`, `nivel` (`PLAZO` o `CRITICO`) |
| `inventario.ajuste.pendiente-aprobacion` | Un ajuste manual queda `PENDIENTE` | `ajusteId`, `numeroAjuste`, `bodegaId`, `bodega`, `tipoAjuste`, `motivo`, `lineas`, `unidades` (base), `solicitadoPor` |
| `inventario.conciliacion.diferencia` | Conciliación con diferencias | `totalDiferencias`, `diferencias` (hasta 100: `regla`, `invariante`, `entidad`, `entidadId`, `esperado`, `encontrado`, `detalle`) |

- `producto` y `sku` salen de `inv_fichas_producto`, la última ficha vista en Catálogo, o de Catálogo si hay sesión. Las tareas programadas no tienen sesión: sin nombre, `producto` lleva el SKU y, sin ficha, `Producto sin ficha en Inventario`. `CompletadorFichas` es el punto previsto para completarlas con identidad de servicio; hoy no hace nada.
- En un lote repartido en varias bodegas, `bodega` las enumera. `cantidad` y `unidad` se omiten si el saldo está en unidades distintas.
- El outbox HTTP (`inv_eventos_outbox`, `INVENTARIO_OUTBOX_*`) no cambia y sigue llevando todos sus eventos, incluida la conciliación. La migración V457 copia a `inv_outbox` las diferencias que no se habían entregado.

## Bodegas por sucursal

Las sucursales son de Configuración; cada bodega pertenece a una (`inv_bodegas.sucursal_id`, V458). Nulo significa casa matriz.

| Ruta | Contrato |
|---|---|
| `POST /api/v1/bodegas` | `sucursalId` opcional; sin él, la casa matriz |
| `PATCH /api/v1/bodegas/{id}` | `sucursalId` opcional. La primera asignación es libre; cambiar una ya asignada exige la bodega sin existencias, traslados, pickings, conteos ni reservas abiertos. Queda en `inv_auditoria` |
| Respuestas de bodega | `sucursal: {id, nombre, asignada}`. Sin asignar: la casa matriz con `asignada:false`. Si aún no hay proyección y Configuración no responde, se omiten `id` y `nombre` |
| `GET /api/v1/bodegas?sucursalId=` | La casa matriz incluye las bodegas sin asignar |
| `GET /api/v1/bodegas/sucursal-pendiente` | Bodegas sin sucursal, inactivas incluidas. Acción `inventario.bodega.asignar_sucursal` y alcance sobre toda la empresa |
| `POST /api/v1/bodegas/{id}/sucursal` | `{sucursalId}`: primera asignación, aun con existencias; repetirla no cambia nada; con otra ya asignada, 409 `INV-SUC-004` |
| `GET /interno/v1/sucursales/{id}/uso` | `{bodegasActivas:[{codigo,nombre}]}` de la empresa del token; acción `inventario.sucursal.consultar_uso`, concedida a `configuracion` |

| Error | HTTP | Cuándo |
|---|---|---|
| `INV-SUC-001` | 422 | La sucursal no existe en la empresa o no está `ACTIVA` |
| `INV-SUC-002` | 409 | Cambiar la sucursal de una bodega en uso: es un traslado |
| `INV-SUC-003` | 503 | Configuración no responde y no hay proyección |
| `INV-SUC-004` | 409 | La bodega ya tiene otra sucursal: no es una asignación pendiente |

`inv_sucursales` es una proyección del canal `GET /interno/v1/sucursales` (acción `configuracion.estructura.consultar`, `CONFIGURACION_URL`). Las lecturas la refrescan cuando supera `exodia.estructura.vigencia` (5 min) y, con el canal caído, usan lo que haya. Asignar una sucursal consulta siempre el canal. Con `MENSAJERIA_ENABLED=true`, la cola `inventario.eventos` recibe `configuracion.sucursal.*` (inbox `inv_inbox`) y solo adelanta el refresco; una versión menor que la aplicada se ignora.

La misma cola recibe `configuracion.empresa.actualizada`, `.desactivada` y `.reactivada`: actualizan el nombre (razón social) y el estado de `inv_empresas` e ignoran versiones menores que la aplicada (`version_configuracion`, V467). Una empresa inactiva no opera ni entra en las tareas programadas. Si la empresa aún no existe en Inventario no se crea: la proyecta su primera petición.

Las bodegas y su sucursal no tienen todavía alcance por usuario (fase F4).

`sucursal_id` pasa a obligatorio cuando no queda ninguna bodega sin sucursal. Lo hace `db/restricciones/R__sucursal_obligatoria_en_bodegas.sql`, una migración repetible que se evalúa en cada arranque: con pendientes solo avisa en el registro y no detiene el servicio. Tras asignar la última, la restricción se aplica en el siguiente arranque. Las bodegas de empresas dadas de baja también cuentan. El perfil `test` no la incluye.

## Alcance por bodega

Cada usuario ve y opera solo las bodegas de su alcance, acotado por la sucursal activa. Lo ajeno responde 404 `ACC-105` y las listas filtran en SQL. La tabla de todas las rutas, con lo que aplica cada una, está en [docs/alcance_bodegas.md](docs/alcance_bodegas.md).

`GET /api/v1/inventario/bodegas/opciones` devuelve `[{id, codigo, nombre, sucursalId}]` para los selectores y el editor de alcance; `?destinoTraslado=true` lista todas las activas como destino de un traslado, y `?paraAlcance=true` todas sin la sucursal activa, para el editor de alcance (exige alcance total).

## Limitaciones y decisiones actuales

- seguridad por sesión de Accesos, permiso de Inventario y empresa verificada
- no hay CRUD/API para empresas
- el proyecto requiere `JAVA_HOME`; sin eso `./mvnw` no arranca
- el perfil `test` apunta a PostgreSQL local aunque `pom.xml` también declara `H2`
- valorización ya calcula foto de costo con promedio ponderado, pero todavía requiere validación funcional de negocio antes de considerarse costeo final
- la API ya cubre muchos flujos, pero la cobertura automática todavía no es total

## Siguiente enfoque recomendado

El siguiente paso natural no es abrir más endpoints, sino endurecer lo ya construido:

- conectar auditoría con el usuario autenticado
- agregar tests de integración para flujos verticales
- revisar valorización para sustituir el costo placeholder por una lógica real de costeo

## Estructura física de la bodega

Cada bodega tiene un árbol de nodos `ZONA`, `PASILLO`, `ESTANTE` y `NIVEL` (`inv_nodos_estructura`, V418) con segmento propio (`P03`), código compuesto desde la raíz (`Z01-P03-E02-N4`, único por bodega), código de barras (por defecto `{bodega}-{código}`, único por empresa), nombre, orden, versión y estado. Una `Ubicacion` cuelga de un nodo (`nodo_id`), normalmente un NIVEL, y sus columnas `zona`, `pasillo`, `estante` y `nivel` se derivan del nodo (segmento sin prefijo: `P03` da `03`).

- **Política de jerarquía** (`PoliticaJerarquiaEstructura`): por defecto raíz → ZONA o PASILLO; ZONA → PASILLO o ESTANTE; PASILLO → ESTANTE; ESTANTE → NIVEL. Una bodega sin pasillos o con otra profundidad registra su propio bean y los servicios no cambian (`EstructuraConfig` usa `@ConditionalOnMissingBean`).
- **Estrategia de código** (`EstrategiaCodigoEstructura`): prefijos Z, P, E y N, separador `-`, segmento en mayúsculas y alfanumérico de hasta 20 caracteres, también sustituible. El código compuesto de un nodo no se edita porque está impreso en las etiquetas; el `PATCH` cambia nombre, código de barras y orden y exige `version` (409 `INV-008` si cambió).
- **Choques de códigos**: `FabricaNodos` es el único punto que crea nodos y `VerificadorCodigoLibre` pregunta a la cadena de `ResolutorLectura` si el código de barras ya identifica algo en la empresa (nodo, ubicación, contenedor o documento): 409 `INV-014`. Las ubicaciones, a su vez, no pueden usar un código impreso en la estructura.
- **Desactivar** (`DELETE /nodos/{id}`): 409 `INV-014` si hay existencias, nodos hijos activos o ubicaciones activas.
- **Ruta en texto**: una ubicación que llega con `zona`, `pasillo`, `estante` o `nivel` y sin `nodoId` (Importación) busca o crea los nodos de esa ruta; un nivel que la política no admite bajo el anterior corta la ruta y ese texto queda como llegó. Los textos originales no se reescriben.
- **Generación masiva** (`POST /bodegas/{id}/generaciones`): `niveles` anidados con `cantidad`, `prefijo`, `desde` y `digitos` (relleno de ceros), `padreId` opcional y `ubicaciones` por hoja. Con `simular: true` devuelve el plan sin crear nada ni exigir clave; si no, `Idempotency-Key` es obligatoria (misma clave y datos devuelven el resultado anterior, otros datos 409). Lo que ya existe se respeta y se cuenta como `existentes`. Tope de 5000 elementos (nodos y ubicaciones) por llamada. El montaje de una bodega se serializa con un bloqueo asesor por bodega.
- **Migración V418**: crea los nodos a partir de los textos distintos de cada bodega (omite los vacíos y corta la ruta donde la política por defecto no admite el nivel) y enlaza cada ubicación; no toca las columnas de texto.

## Ajuste de costo de compra

`POST /interno/v1/ajustes-costo` (`inventario.ajuste_costo.registrar`, solo Compras, con `Idempotency-Key`) recibe, por producto, la cantidad base de la factura y la diferencia de costo: `{ordenId, documento, proveedorId?, proveedorNombre?, revierte?, lineas: [{productoId, unidadId, cantidad, diferencia}]}`.

Capitaliza `diferencia × min(1, existencia del producto / cantidad)` y devuelve el resto como `variacion`: con costo promedio no se sabe qué unidades salieron. Lo capitalizado es un `AJUSTE_INFORMATIVO` con referencia `AJUSTE_COSTO`, origen `AJUSTE_COSTO_COMPRA` y la factura como documento de respaldo, fechado hoy; el kardex no se reescribe. El valor de un producto nunca queda negativo (el excedente es variación). `revierte` (la clave del ajuste original) deshace exactamente lo capitalizado.

## Alcance, trazabilidad e integridad del stock

### Endpoints

- `GET /api/v1/existencias/alcance?codigo=` o `?tipo=&id=`: ficha de solo lectura de `BODEGA`, `ZONA`, `PASILLO`, `ESTANTE`, `NIVEL`, `UBICACION`, `CONTENEDOR`, `LOTE` o `PRODUCTO` (producto solo por tipo e id). Paginación: `pagina`, `tamano`, `paginaProductos`, `tamanoProductos` (máximo 100). Un código o id de otra empresa es 404.
- `GET /api/v1/lotes/{id}/trazabilidad`: origen, existencias, kardex cronológico y ventas del lote.
- `GET /api/v1/inventario/stock/por-lote`: una fila por lote, bodega y unidad con saldo, reservado, disponible, valor (saldo por precio unitario) y vencimiento; totales por unidad. Filtros `loteId` (repetible), `productoId`, `bodegaId`, `numeroLote` (texto contenido), `estado` (`VIGENTE`, `POR_VENCER`, `VENCIDO`, `SIN_VENCIMIENTO`), `diasAviso` (30) e `incluirAgotados`; `pagina` y `tamanio` (máximo 100). Orden por vencimiento, sin vencimiento al final.
- `GET /api/v1/lotes/{id}/contenedores`: contenedores del lote con código de barras, saldo, reservado y la ruta de su ubicación desde la bodega (`bodegaId`, `incluirAgotados`, `pagina`, `tamanio`).
- `GET /api/v1/etiquetas/{bodegas|lotes}/{id}[/zpl|/png|/svg]?simbologia=CODE_128|QR`. Los códigos son derivados: `BOD-{codigo}` y `LOT-{id de 8 dígitos}`.
- `GET /api/v1/conciliacion` y `POST /api/v1/conciliacion/ejecuciones` (la segunda deja `inventario.conciliacion.diferencia` en el outbox si algo no cuadra). Tarea nocturna con `INVENTARIO_CONCILIACION_ENABLED=true` y `INVENTARIO_CONCILIACION_CRON`.
- `POST /api/v1/conteos/por-alcance`: conteo de un nodo o ubicación, opcionalmente ciego; lo aplica una persona distinta de quien contó. Al aplicar cualquier conteo, si un contenedor contado ya está en otra bodega responde 409 `INV-054` y el conteo sigue `EN_PROGRESO`.

### Salidas por venta

`POST /api/v1/ventas-ajustes` admite por línea `loteId` o `numeroLote` (opcionales) y `contenedorId`. La respuesta trae `asignaciones` por línea, que suman la cantidad pedida.

- Con `contenedorId` sale de ese contenedor, sea cual sea la política.
- Sin él, un lote pedido acota la búsqueda y se reparte por FEFO o FIFO dentro del lote.
- Con política `MANUAL` hace falta contenedor o lote; si faltan los dos: `400 INV-016` «La politica de salida es MANUAL: indica el contenedor o el lote del producto {id}».
- Lote insuficiente o no vendible: `422 INV-015`, sin descontar nada.

### Reglas de integridad

- Picking, traslados automáticos y ventas no toman lotes en cuarentena o bloqueados ni vencidos (`venderVencidos` en la configuración de la empresa permite los vencidos; por defecto no).
- Las reservas de la venta son lo primero que consume su despacho; lo que sobre se cancela. Las reservas ajenas se respetan.
- `AGOTADO` sigue al saldo real en cada operación.
- Toda salida bloquea sus contenedores por id antes de leer saldos.
- En la base: el kardex es de solo inserción (no admite `UPDATE` ni `DELETE`), un disparador diferido impide el saldo negativo y el lote es único por empresa, producto y número.
- Migración V420: fusiona lotes repetidos solo si no difieren en vencimiento, estado ni proveedor; si difieren se detiene y los lista.
- `DB_PASSWORD` no tiene valor por defecto.

### Pendiente

- Validar la salida contra la venta real: hoy `VentasAdapterStub` acepta cualquier `ventaId` y, como solo hay una salida por venta, una salida manual bloquea el despacho real. Requiere identidad de servicio entre microservicios.
- Anular una venta no libera sus reservas en Inventario; vencen por la tarea de expiración.


## Almacén configurable

Los tipos de zona y de ubicación son una lista fija del sistema. Cada empresa los activa o desactiva, les pone su nombre y su orden (`GET|PUT /api/v1/config-almacen`, con `version`) y elige por bodega las ubicaciones de recibo, merma, despacho y cuarentena (`.../bodegas/{id}/ubicaciones-defecto`). Sin elección se usa la primera ubicación activa que corresponda. Un tipo desactivado no se ofrece en altas; lo existente sigue funcionando.

| Zona | Despacha | Reserva | Además |
|---|---|---|---|
| GENERAL o sin zona, PICKING, RESERVA, BULK | Sí | Sí | El picking desempata PICKING, general, RESERVA, BULK |
| RECIBO | No | No | Destino de la recepción sin `ubicacionId` |
| CUARENTENA | No | No | Entrar o salir exige motivo |
| DEVOLUCIONES, MERMA | No | No | MERMA recibe los apartados |
| DESPACHO | Sí | Sí | |

- `permiteReserva=false` impide reservar; un lote o contenedor en cuarentena solo entra a zona CUARENTENA o a una ubicación con `permiteCuarentena`; `maximoContenedores` rechaza el ingreso (peso y volumen son informativos).
- `prioridadZona`: `DESEMPATE` (manda el vencimiento) o `ZONA_PRIMERO`.
- Merma: `GET /mermas/evaluacion`, `POST /mermas/apartar` (con `Idempotency-Key`), `GET /mermas/apartados` y la baja con `POST /mermas`. Con `mermaExigeApartar` no hay baja sin apartado.
- Ubicaciones: la ruta en texto solo crea nodos con `crearNodos:true`; `PATCH` vacía campos con `limpiar`; `POST /ubicaciones/vista-previa` y `GET /ubicaciones/buscar`.
- Etiquetas: `GET /etiquetas/bodegas/{id}/todas[/zpl]`, `POST /etiquetas/{ubicaciones|nodos}/{id}/reemplazar` y `.../historial`. Escanear un código reemplazado responde 410.

| Código | HTTP | Causa |
|---|---|---|
| INV-040 | 422 | La ruta crearía nodos (`nodosFaltantes`) |
| INV-041 | 410 | Etiqueta reemplazada (`codigoNuevo`) |
| INV-042 | 409 | El tipo no se puede desactivar |
| INV-043 | 422 | Tipo desactivado o retirado |
| INV-044 | 422 | Falta el motivo de cuarentena |
| INV-045 | 422 | Capacidad superada |
| INV-046 | 422 | La empresa exige apartar antes de la baja |
| INV-047 | 422 | La ubicación no admite reserva o stock en cuarentena |

## Kardex y auxiliar para Reportes

- `GET /api/v1/inventario/kardex` entrega `numeroDocumento`. Movimientos y conversiones, que no tienen documento propio, se identifican con el código de barras del contenedor.
- Las salidas por venta se comentan con el número de la venta que Ventas manda en `comentarios`; las anteriores conservan el texto con el id.
- Auxiliar: `totalEntradasBase`, `totalSalidasBase` y `unidadBaseId` por movimiento, sin contar el cambio de unidad. Con `bodegaId`, `saldoFinalValorPromedio` usa el promedio vigente al cierre del período.

## Datos para las pantallas

- Toda bodega tiene ubicación de standby: `PATCH /api/v1/bodegas/{id}` con `limpiar` responde 400 sin cambiar nada; para cambiarla se envía otro `ubicacionStandbyId`.
- La línea de recepción admite `paisOrigenCodigo` (CAT-020, dos letras mayúsculas). Solo se valida el formato, porque la lista es de Catálogo. `origenId` queda obsoleto y se sigue aceptando.

- `creadoPor` es el id del usuario de Accesos que registró el movimiento o documento (el original en llamadas delegadas). Es nulo en trabajos programados, en llamadas de servicio sin usuario y en lo registrado antes. Inventario no conoce su nombre.
- `GET /api/v1/lotes/{id}/contenedores` trae `sscc`.
- `GET /api/v1/bodegas` y `/bodegas/{id}` los leen también Ventas y Compras; escribir, la estructura y las ubicaciones siguen siendo de Inventario.
- `ubicacionRuta` (tramos `tipo`, `id`, `codigo`, `nombre`, desde la bodega) viene en el kardex, el auxiliar, la merma, los apartados y cada contenedor de una salida por venta, aunque la ubicación esté inactiva.

## Cambio de unidad base

Catálogo orquesta el cambio e Inventario participa en `/interno/v1/inventario/cambios-unidad` (solo el servicio `catalogo`, `inventario.cambio_unidad.participar`): `POST /simulacion`, `PUT /{cambioId}`, `POST /{cambioId}/aplicar`, `POST /{cambioId}/finalizar`, `DELETE /{cambioId}` y `GET /{cambioId}`.

- Mientras el cambio está `BLOQUEADO` o `APLICADO` no se crean documentos ni movimientos ni reservas del producto (`INV-036`); el disparador de V452 cubre las carreras.
- El número `CU-` se asigna al aplicar: antes `numero` es nulo y los cambios cancelados no dejan huecos.
- `GET /api/v1/fuentes-reporte/registro-control` lleva `unidadId` en cada fila.
- `aplicar` saca todo con `SALIDA_CAMBIO_UNIDAD` y lo vuelve a entrar con `ENTRADA_CAMBIO_UNIDAD` por el mismo importe: cambia la cantidad y el costo unitario, no el valor.
- Los reportes de entradas y salidas deben excluir esos dos tipos de sus totales y conservarlos en el saldo.

## Contratos para otros servicios y pantallas

`GET /interno/v1/ventas-ajustes/salidas/{ventaId}` (acción `inventario.salida_venta.consultar`) la pueden usar Facturación y Ventas; solo ve las salidas de la empresa del token.

### Reservas de ventas (interno, acción `inventario.reserva_venta.gestionar`)

| Ruta | Efecto |
|---|---|
| `POST /interno/v1/reservas/ventas` | `{ventaId, bodegaId, vigenteHasta?, lineas:[{referenciaLineaId, productoId, unidadId, cantidad, contenedorId?, loteId?, numeroLote?}]}`. El contenedor manda; el lote acota; sin ellos aparta según FEFO o FIFO, sin usar ubicaciones que no admiten reserva. Todo o nada; 201 con las reservas de la venta. |
| `POST /interno/v1/reservas/ventas/{ventaId}/liberar` | Cancela lo pendiente. Repetible. |
| `GET /interno/v1/reservas/ventas/{ventaId}` | Reservas vigentes y cumplidas. |
| `POST /interno/v1/reservas/pedidos`, `POST .../{pedidoId}/liberar`, `GET .../{pedidoId}` | Lo mismo para un pedido de venta (referencia `PEDIDO_VENTA`, cuerpo con `pedidoId`; `reemplazar: true` sustituye lo apartado en la misma transacción). |
| `POST /interno/v1/reservas/pedidos/{pedidoId}/traspaso` | `{ventaId, bodegaId, vigenteHasta?, lineas:[{referenciaPedido, referenciaVenta, productoId, unidadId, cantidad, contenedorId?, numeroLote?}]}`. En una transacción pasa a la venta esa cantidad de lo apartado, partiendo la reserva si es menor; con lote o contenedor elegido suelta lo del pedido y aparta el elegido; lo que falte se aparta. Repetible. |

Repetir una línea con los mismos datos no reserva otra vez; con otro producto, cantidad, lote o contenedor, 409 `INV-051`. Una venta con salida registrada responde 409 `INV-050`. Sin stock, 422 `INV-001`. Sin `vigenteHasta` rigen las horas de expiración de la empresa. El despacho de la venta (`ventas-ajustes` o picking con `tipoReferencia=VENTA`) consume sus reservas.

### Listas y paginación

Recepciones, transferencias, ajustes, picking y conteos aceptan `estado`, `bodegaId`, `desde`, `hasta` y `numero`; las transferencias además `bodegaOrigenId` y `bodegaDestinoId`. `GET /reservas` filtra por bodega, producto, estado y documento, y `GET /lotes/buscar` pagina los lotes. Los parámetros son `pagina` y `tamanio`; `page`, `size` y `tamano` siguen valiendo.

### Cambios de comportamiento
- La política de salida `MANUAL` ya no se puede elegir. Quien la tenga la conserva: sus ventas y picking siguen pidiendo contenedor o lote hasta que cambie a FEFO o FIFO.
- El costeo es solo por promedio ponderado.
- `por-lote` usa los días de alerta de la empresa si no se envía `diasAviso`.
- Lote, vencimiento y unidad base de un producto se definen en Catálogo. `/api/v1/configuracion-producto` solo guarda `toleranciaMerma`: `manejaLote`, `manejaVencimiento` y `unidadBaseId` se aceptan sin efecto y `unidadBaseId` se devuelve nulo. Las columnas se conservan.
- La unidad base del costo es la del libro (`inv_costos_producto`) y, en el primer movimiento, la de ese movimiento.
- Si Catálogo es el dueño de las equivalencias, el cambio de unidad base no las escribe aquí: Catálogo las rehace y las proyecta. El producto con reglas contra la base anterior que aún no estén en Catálogo se bloquea con `EQUIVALENCIAS_SIN_MIGRAR`.
- Cada empresa nace con sus motivos de ajuste y cada bodega con ubicaciones de standby y temporal.
- Los CSV de `/reportes` se retiraron: los genera Reportes.

## Consignación de proveedores

Lo consignado lleva `consignante_id` (proveedor) en el contenedor y en cada movimiento. No entra al promedio, al corte valorizado, al registro de control ni genera hechos contables, y solo puede estar en bodegas `esConsignacion`, que a su vez no admiten mercadería propia. La bandera de la bodega no se cambia con existencias.

- **Entrada:** `POST /api/v1/recepciones` con `tipoRecepcion=CONSIGNACION`, `proveedorId` y sin precio ni merma.
- **Consumo:** picking, ajuste negativo, ajuste de venta, merma y conteo negativo. `GET /interno/v1/consignaciones/consumos?bodegaId&desde&hasta[&proveedorId]` (acción `inventario.consignacion.consultar`) devuelve los que faltan por liquidar: `[{movimientoId, productoId, cantidadBase, fecha, proveedorId}]`.
- **Liquidación:** `POST /interno/v1/consignaciones/liquidaciones` (acción `inventario.consignacion.liquidar`, idempotente por `referencia`), cuerpo `{referencia, proveedorId?, documento?, movimientos:[{movimientoId, precioUnitario}]}`. Anota una compra y un consumo al precio pactado (existencia y promedio quedan igual) y publica `inventario.recepcion.valorizada` (`COMPRA`) e `inventario.salida.valorizada` con la naturaleza del consumo. Cada movimiento se liquida una vez: repetirlo con otra referencia es `409 INV-060`. La orden de compra cuyo destino es una bodega de consignación no se recibe físicamente.

- **Devolución al proveedor:** `POST /api/v1/inventario/consignaciones/devoluciones` (acción `inventario.consignacion.devolver`, con `Idempotency-Key`), cuerpo `{bodegaId, proveedorId, comentarios?, lineas:[{contenedorId, cantidad}]}`. No es consumo. Compras la lee en `GET /interno/v1/consignaciones/devoluciones?bodegaId&desde&hasta[&proveedorId]`.
- **Devolución de un cliente:** recepción `DEVOLUCION` con `referenciaOrigenId` de la venta. Si va a la bodega de consignación, revierte el consumo sin liquidar (la mercadería vuelve a ser del proveedor); si ya se liquidó, va a una bodega propia y entra al costo liquidado. La liquidación admite `cantidadBase` por movimiento: si una devolución la cambió, responde `409 INV-061`.

La existencia separa `consignado` de `propio` (`cantidadConsignada` y `cantidadPropia` en el agrupado).
