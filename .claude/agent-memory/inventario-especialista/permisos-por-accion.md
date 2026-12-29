---
name: permisos-por-accion
description: Qué hay que tocar además del controlador al añadir rutas o respuestas en Inventario desde los permisos por acción (S4)
metadata:
  type: project
---

- Una ruta `/api` nueva necesita su fila en `src/test/resources/seguridad/matriz-legada.csv`, o falla `PermisosHeredadosTest`.
- Un campo de costo nuevo en una respuesta `/api` lleva `@CampoDeCosto`; si no, llega a quien no puede verlo.
- En modo MIXTO una ruta que no existe responde 404, ya no el 403 del filtro por módulo.
- `mensajeria` admite un solo consumidor: los eventos nuevos van como `ManejadorEventos` detrás de `EnrutadorEventos`.

**Why:** ninguna de las cuatro se ve leyendo solo el controlador que se está cambiando.
**How to apply:** al añadir un endpoint, una respuesta con importes o un evento consumido.
