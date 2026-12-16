# Requirements Document

## Introduction

Este documento especifica los requisitos del módulo de **Lista de Espera y Gestión de Disponibilidad de Equipos** para LabPréstamo Plus v0.3.0. El módulo extiende la aplicación web académica existente permitiendo a los estudiantes inscribirse en una lista de espera cuando el equipo que desean reservar ya está ocupado en el intervalo solicitado, gestionar turnos de manera ordenada (FIFO por equipo entre solicitudes elegibles superpuestas), recibir notificaciones en la aplicación cuando el intervalo quede libre, y al encargado gestionar y cancelar entradas de la lista.

El módulo no reemplaza ni modifica el flujo de reservas, préstamos, devoluciones o mantenimiento existente. Se integra sobre la arquitectura actual: Java 17, Spring Boot 4.0.3, Spring Security, JDBC, H2 y frontend estático.

El marco de cinco niveles de Rosa et al. (2026) orienta la calidad de las especificaciones: (1) calidad de los enunciados EARS, (2) dependencias entre requisitos, (3) trazabilidad hacia los RF existentes, (4) coevolución con el esquema y los servicios actuales, e (5) integración con la suite de pruebas G07.

## Glossary

| Término | Definición |
|---|---|
| **Sistema** | La aplicación web LabPréstamo Plus en su conjunto, incluyendo el módulo de lista de espera. |
| **Estudiante** | Usuario autenticado con rol `ESTUDIANTE` según la tabla `app_user`. |
| **Encargado** | Usuario autenticado con rol `ENCARGADO` según la tabla `app_user`. |
| **Equipo** | Registro en la tabla `equipment` con estado `OPERATIVO` o `MANTENIMIENTO`. |
| **Reserva** | Registro en la tabla `reservation` con estado `PENDIENTE`, `APROBADA`, `PRESTADO`, `DEVUELTO`, `RECHAZADA` o `CANCELADA`. |
| **Intervalo solicitado** | Par (inicio, fin) con tipo `TIMESTAMP` que el Estudiante indica al solicitar la lista de espera. Debe cumplir `fin > inicio` e `inicio > ahora`, donde "ahora" se evalúa con la misma comparación `!start.isAfter(LocalDateTime.now())` que usa RF-05. |
| **Lista de espera** | Tabla `waitlist_entry` que agrupa entradas por equipo e intervalo solicitado. |
| **Entrada de lista** | Registro en `waitlist_entry` que representa un Estudiante esperando un equipo en un intervalo. |
| **Posición de turno** | Orden relativo calculado según AC-2.2 para cada entrada activa. Nunca se persiste. |
| **Intervalo libre** | Situación en que, para un equipo y un período, no existe ninguna Reserva activa (estado `PENDIENTE`, `APROBADA` o `PRESTADO`) que se superponga usando la condición `starts_at < :fin AND ends_at > :inicio`. |
| **Notificación interna** | Registro en la tabla `waitlist_notification` visible desde el frontend cuando el Estudiante carga la vista de alertas. No es un correo electrónico ni un push externo. Se marca como leída mediante `POST /api/waitlist/notifications/{id}/read`. |
| **Ocupación bloqueante** | Reserva con estado `PENDIENTE`, `APROBADA` o `PRESTADO` cuyo intervalo se superpone con el Intervalo solicitado (condición `starts_at < :fin AND ends_at > :inicio`), o préstamo vencido (`PRESTADO` con `ends_at < CURRENT_TIMESTAMP`) que bloquea futuras reservas según RF-05. |
| **FIFO** | Tienen prioridad las solicitudes elegibles anteriores del mismo equipo que se superponen directamente con la solicitud evaluada. Orden ascendente por `created_at` y luego `id`. Los intervalos contiguos o disjuntos no compiten entre sí. |
| **Superposición de intervalos** | Condición en que dos intervalos [a, b) y [c, d) se solapan cuando `a < d AND b > c`. Se usa tanto para Ocupación bloqueante como para `waitlist_count`. Los intervalos contiguos (`b = c`) no se consideran solapados, en coherencia con RF-04 y RF-05. |
| **Grupo de lista** | Para cada entrada de referencia se consideran las activas del mismo equipo que se superponen directamente con su intervalo. El solapamiento no es transitivo. |
| **Estudiante elegible** | Su entrada está ACTIVA, aún no ha comenzado, el equipo está OPERATIVO y todo su intervalo está libre de Ocupación bloqueante. Tiene prioridad FIFO si ninguna otra entrada elegible anterior compite directamente con ella. |
| **RF-LE** | Prefijo de requisito funcional propio del módulo de lista de espera. |
| **RNF-LE** | Prefijo de requisito no funcional propio del módulo de lista de espera. |

---

## Requirements

### Requirement 1: Inscripción en la lista de espera

**User Story:** Como Estudiante, quiero inscribirme en la lista de espera de un equipo no disponible (o en mantenimiento) para el intervalo que necesito, de modo que el sistema reserve mi turno y me notifique cuando el equipo quede disponible.

#### Acceptance Criteria

**AC-1.1** WHEN el Estudiante envía una solicitud de inscripción con equipo, inicio y fin válidos y el equipo tiene Ocupación bloqueante en el Intervalo solicitado, THE Sistema SHALL crear una Entrada de lista con estado `ACTIVA`, registrar `created_at` con la hora actual del servidor y almacenar los campos `equipment_id`, `username`, `starts_at`, `ends_at` y `status = 'ACTIVA'`. La Posición de turno se calculará en tiempo real según la definición del Glossary y no se persistirá. Para el comportamiento bajo solicitudes simultáneas, ver AC-9.1.

**AC-1.2** IF el Intervalo solicitado tiene `fin ≤ inicio` o el `inicio` no es posterior a `LocalDateTime.now()` al momento de procesar la solicitud, THEN THE Sistema SHALL rechazar la solicitud con HTTP 400 y un mensaje descriptivo, sin crear ninguna Entrada de lista.

**AC-1.3** IF el equipo indicado no existe en la tabla `equipment`, THEN THE Sistema SHALL rechazar la solicitud con HTTP 404, sin crear ninguna Entrada de lista.

**AC-1.4** IF el equipo existe, no tiene Ocupación bloqueante en el Intervalo solicitado y tiene estado `OPERATIVO`, THEN THE Sistema SHALL rechazar la solicitud con HTTP 409 e indicar que el equipo ya está disponible para ese intervalo, sin crear ninguna Entrada de lista.

**AC-1.5** IF el equipo existe, no tiene Ocupación bloqueante en el Intervalo solicitado y tiene estado `MANTENIMIENTO`, THEN THE Sistema SHALL permitir la inscripción en la lista de espera, creando la Entrada de lista con estado `ACTIVA`. La notificación al Estudiante se generará solo cuando el equipo vuelva a estado `OPERATIVO` y no tenga Ocupación bloqueante en el intervalo (ver AC-6.1).

**AC-1.6** IF el Estudiante ya tiene una Entrada de lista con estado `ACTIVA` para el mismo equipo e Intervalo solicitado idéntico (`starts_at` y `ends_at` exactos), THEN THE Sistema SHALL rechazar la solicitud con HTTP 409 e indicar inscripción duplicada, sin crear una segunda Entrada de lista. Un Estudiante SÍ puede crear una nueva Entrada de lista para el mismo equipo e intervalo si su entrada anterior tiene estado `CANCELADA` o `CONVERTIDA`.

**AC-1.7** THE Sistema SHALL verificar que el Estudiante autenticado no supere el límite de 5 Entradas de lista con estado `ACTIVA` simultáneamente en todos los equipos; si lo supera, SHALL rechazar la solicitud con HTTP 409 y el mensaje "Has alcanzado el límite de 5 entradas activas en la lista de espera" (límite académico: un estudiante no puede bloquear más de 5 equipos simultáneamente). Este criterio sustituye a AC-9.5 como punto de verificación del límite en la inscripción.

---

### Requirement 2: Consulta de posición y estado de la lista propia

**User Story:** Como Estudiante, quiero ver todas mis entradas en la lista de espera con su posición de turno y estado actual, para saber cuándo podré reservar.

#### Acceptance Criteria

**AC-2.1** WHEN el Estudiante consulta su lista de espera, THE Sistema SHALL devolver todas las Entradas de lista asociadas a su `username`, independientemente de su estado (`ACTIVA`, `CANCELADA` o `CONVERTIDA`), incluyendo los campos: `id`, `equipment_id`, código y nombre del equipo, `starts_at`, `ends_at`, `status`, `created_at` y `position` (Posición de turno calculada en tiempo real; `null` para entradas no `ACTIVA`).

**AC-2.2** THE Sistema SHALL calcular `position` en tiempo real para cada ACTIVA como uno más el número de entradas anteriores de su Grupo de lista según FIFO. Para una entrada elegible solo contarán las anteriores elegibles. Para una entrada activa no elegible, incluso en mantenimiento, la posición será informativa y contará las activas anteriores del grupo. Una posición informativa no habilita avisos ni conversiones. Para CANCELADA o CONVERTIDA devolverá `null`.

**AC-2.3** WHILE el equipo esté en mantenimiento (`state = 'MANTENIMIENTO'`), THE Sistema SHALL incluir la Entrada de lista en la respuesta con `position` calculada normalmente según AC-2.2, sin eliminarla ni suspenderla de forma automática.

**AC-2.4** THE Sistema SHALL ordenar las Entradas de lista en la respuesta por `created_at` descendente, mostrando las más recientes primero para facilitar el seguimiento del estudiante. Este orden es distinto al orden FIFO ascendente de la vista del Encargado (AC-3.3), que refleja el turno de atención.

---

### Requirement 3: Consulta de la lista completa por el Encargado

**User Story:** Como Encargado, quiero ver todas las entradas de la lista de espera de todos los equipos, para gestionar situaciones de alta demanda y tomar decisiones operativas.

#### Acceptance Criteria

**AC-3.1** WHEN el Encargado consulta la lista de espera global, THE Sistema SHALL devolver todas las Entradas de lista de todos los equipos y todos los estudiantes, incluyendo los campos: `id`, `equipment_id`, `code` del equipo, `name` del equipo, `username`, `name` del estudiante (obtenido de `app_user.name`), `starts_at`, `ends_at`, `status`, `created_at` y `position`. La vista del Encargado expone la identidad del estudiante en espera.

**AC-3.2** THE Sistema SHALL restringir el acceso a la lista completa al rol `ENCARGADO` mediante la configuración de Spring Security en `/api/admin/**`; un Estudiante que acceda a la ruta administrativa SHALL recibir HTTP 403.

**AC-3.3** THE Sistema SHALL ordenar la lista global por `code` del equipo (`ASC`) y luego por `created_at ASC` y `id ASC`, reflejando el orden FIFO por equipo para la gestión de turnos por parte del Encargado.

---

### Requirement 4: Cancelación de entrada por el Estudiante

**User Story:** Como Estudiante, quiero cancelar mi entrada en la lista de espera cuando ya no necesite el equipo, para liberar el turno a otros estudiantes.

#### Acceptance Criteria

**AC-4.1** WHEN el Estudiante solicita cancelar una Entrada de lista propia con estado `ACTIVA`, THE Sistema SHALL cambiar el estado de la Entrada de lista a `CANCELADA`, registrar la fecha en `cancelled_at` y registrar el evento en `audit_event` con `action = 'CANCELAR_LISTA_ESPERA'`, `entity_type = 'LISTA_ESPERA'` y `entity_id` igual al `id` de la Entrada de lista (ver AC-12.4).

**AC-4.2** IF la Entrada de lista no pertenece al usuario autenticado (independientemente de su rol), THEN THE Sistema SHALL rechazar la cancelación con HTTP 403, sin modificar ningún registro.

**AC-4.3** IF la Entrada de lista ya tiene estado `CANCELADA` o `CONVERTIDA`, THEN THE Sistema SHALL rechazar la solicitud con HTTP 409, sin modificar ningún registro.

**AC-4.4** WHEN el Estudiante cancela su entrada, THE Sistema SHALL reflejar la baja en las posiciones de las activas del mismo equipo con intervalos superpuestos en las consultas posteriores según AC-2.2, sin persistir posiciones.

---

### Requirement 5: Cancelación de entrada por el Encargado

**User Story:** Como Encargado, quiero poder cancelar cualquier entrada de la lista de espera, para gestionar situaciones excepcionales como equipos retirados del servicio o demandas incoherentes.

#### Acceptance Criteria

**AC-5.1** WHEN el Encargado solicita cancelar una Entrada de lista con estado `ACTIVA`, THE Sistema SHALL cambiar el estado a `CANCELADA`, registrar `cancelled_at` y almacenar el `username` del Encargado en `cancelled_by`, y registrar el evento en `audit_event` según AC-12.4.

**AC-5.2** WHEN el Encargado cancela una entrada elegible con prioridad FIFO, THE Sistema SHALL reevaluar las activas del mismo equipo superpuestas con la cancelada y avisar a cada estudiante que adquiera prioridad según AC-6.1 y AC-6.6. Si el equipo está en mantenimiento o persiste ocupación bloqueante para la candidata, no se le enviará aviso.

**AC-5.3** IF la Entrada de lista ya tiene estado `CANCELADA` o `CONVERTIDA`, THEN THE Sistema SHALL rechazar la solicitud con HTTP 409, sin modificar ningún registro.

**AC-5.4** THE Sistema SHALL restringir esta operación al rol `ENCARGADO` mediante la configuración de Spring Security; cualquier otro rol SHALL recibir HTTP 403.

---

### Requirement 6: Notificación interna al liberar un intervalo

**User Story:** Como Estudiante, quiero recibir una notificación en la aplicación cuando el equipo que esperaba quede disponible en mi intervalo, para poder solicitar la conversión antes que otros.

#### Acceptance Criteria

**AC-6.1** WHEN una Reserva pasa a CANCELADA, RECHAZADA o DEVUELTO, THE Sistema SHALL reevaluar las activas del equipo superpuestas con el intervalo liberado, salvo el alcance ampliado de AC-6.8. Al pasar de MANTENIMIENTO a OPERATIVO reevaluará todas las activas del equipo. Para cada candidata elegible con prioridad FIFO frente a todas sus competidoras directas, generará un aviso según AC-6.2 y AC-6.6. Podrán recibir avisos varias solicitudes sin conflicto entre sí.

**AC-6.2** THE Sistema SHALL crear la Notificación interna dentro de la misma transacción que el cambio de estado desencadenante (cambio de Reserva o cambio de estado de equipo), garantizando atomicidad: o ambos cambios se confirman o ninguno persiste.

**AC-6.3** WHEN el Estudiante carga la vista de alertas (`GET /api/alerts`), THE Sistema SHALL incluir las Notificaciones internas no leídas (`read_at IS NULL`) del Estudiante con los campos: `id`, nombre del equipo, `starts_at`, `ends_at`, `created_at` y `message`. El campo `message` SHALL tener el formato: `"El equipo [nombre del equipo] está disponible para el intervalo [starts_at]–[ends_at]. Es tu turno en la lista de espera."`.

**AC-6.4** WHEN el Estudiante envía `POST /api/waitlist/notifications/{id}/read` y la Notificación interna le pertenece (`username` coincide con el usuario autenticado) y está no leída, THE Sistema SHALL cambiar `read_at` al instante actual (`LocalDateTime.now()`) y dejar de incluirla en las alertas no leídas.

**AC-6.5** IF la Notificación interna ya fue leída (`read_at IS NOT NULL`), THEN THE Sistema SHALL rechazar la solicitud de `POST /api/waitlist/notifications/{id}/read` con HTTP 409, sin modificar el registro.

**AC-6.6** THE Sistema SHALL crear como máximo una Notificación interna no leída por `waitlist_entry_id`; si ya existe una Notificación interna con `read_at IS NULL` para la misma `waitlist_entry_id`, THE Sistema SHALL omitir la creación de un duplicado sin generar error.

**AC-6.7** IF el `id` de la Notificación interna no existe o no pertenece al usuario autenticado, THEN THE Sistema SHALL rechazar la solicitud de marcado de lectura con HTTP 404 o HTTP 403 respectivamente, sin modificar ningún registro.

**AC-6.8** WHEN se registra la devolución de un préstamo que estaba PRESTADO con `ends_at < CURRENT_TIMESTAMP` antes del cambio, THE Sistema SHALL reevaluar todas las entradas en estado ACTIVA del equipo, incluso las que no se superponen con el préstamo. Con el estado resultante aplicará elegibilidad y FIFO según AC-6.1, en la misma transacción y con un máximo de un aviso no leído por entrada.

---

### Requirement 7: Conversión de entrada a reserva asistida por el Encargado

**User Story:** Como Estudiante, quiero que el Encargado pueda convertir mi entrada en la lista de espera en una reserva pendiente cuando sea mi turno y el equipo quede disponible, para agilizar el proceso sin que yo tenga que estar conectado en ese momento. Una notificación previa indica que es mi turno, pero no garantiza la reserva.

#### Acceptance Criteria

**AC-7.1** WHEN el Encargado solicita la conversión de una Entrada de lista con estado `ACTIVA` para un equipo e intervalo, THE Sistema SHALL verificar disponibilidad del equipo en ese intervalo en el momento exacto de la operación (sin reservas activas superpuestas y sin préstamos vencidos abiertos para ese equipo, usando la misma lógica de RF-05 accedida a través de métodos públicos de `LabService` o del `WaitlistService`) y, si el equipo está disponible y en estado `OPERATIVO` y la entrada tiene prioridad FIFO según AC-7.8, SHALL crear una Reserva con estado `PENDIENTE` para el Estudiante, usando los datos de `equipment_id`, `starts_at`, `ends_at` del Intervalo solicitado de la Entrada de lista y el motivo predefinido `"Convertido desde lista de espera (entrada #[id])"`, donde `[id]` es el identificador de la Entrada de lista.

**AC-7.2** WHEN la Reserva se crea por conversión, THE Sistema SHALL cambiar el estado de la Entrada de lista de `ACTIVA` a `CONVERTIDA`, registrar `converted_at` con la hora actual del servidor y almacenar el `id` de la Reserva creada en el campo `reservation_id` de la Entrada de lista.

**AC-7.3** THE Sistema SHALL verificar disponibilidad del equipo justo antes de crear la Reserva, dentro de la transacción de conversión. IF el equipo no está disponible en ese momento (tiene Ocupación bloqueante o estado `MANTENIMIENTO`), THEN THE Sistema SHALL rechazar la conversión con HTTP 409 y el mensaje descriptivo correspondiente, sin modificar la Entrada de lista.

**AC-7.4** THE Sistema SHALL ejecutar la conversión dentro de una transacción atómica que: (a) bloquee la fila del equipo con `SELECT … FOR UPDATE`; (b) verifique la disponibilidad usando los métodos públicos de `LabService` que encapsulan las reglas de RF-05, sin invocar métodos privados ni duplicar la lógica de disponibilidad; (c) revalide la prioridad FIFO bajo el mismo bloqueo justo antes de crear la Reserva y confirme toda la conversión en un único commit. Esta restricción es consistente con AC-12.6.

**AC-7.5** IF la Entrada de lista ya tiene estado `CANCELADA` o `CONVERTIDA`, THEN THE Sistema SHALL rechazar la conversión con HTTP 409, sin crear ninguna Reserva.

**AC-7.6** IF la Entrada de lista tiene `starts_at ≤ CURRENT_TIMESTAMP` o `ends_at ≤ CURRENT_TIMESTAMP` en el momento de la conversión (el intervalo ya comenzó o ha vencido completamente), THEN THE Sistema SHALL rechazar la conversión con HTTP 409 con el mensaje "El intervalo solicitado ya comenzó o ha vencido", sin modificar la Entrada de lista. Esta condición es consistente con las validaciones de tiempo de RF-07 (`!end.isAfter(now)`) y RF-08 (`now.isBefore(start)`): una Reserva PENDIENTE con inicio pasado no podría ser aprobada ni entregada dentro de horario.

**AC-7.7** THE Sistema SHALL restringir la acción de conversión al rol `ENCARGADO` mediante la configuración de Spring Security; cualquier Estudiante que intente invocar esta acción SHALL recibir HTTP 403.

**AC-7.8** IF al revalidar la conversión existe una solicitud elegible anterior del mismo equipo superpuesta con la solicitada, THEN THE Sistema SHALL rechazar la conversión con HTTP 409 por prioridad FIFO, sin crear reserva ni modificar la entrada. Una anterior no elegible o sin solapamiento no impedirá la conversión. Una notificación previa no exime de esta comprobación.

---

### Requirement 8: Visibilidad de disponibilidad con lista de espera

**User Story:** Como Estudiante, quiero ver cuántos estudiantes esperan un equipo para un intervalo, para decidir si inscribirme o buscar otra franja horaria.

#### Acceptance Criteria

**AC-8.1** WHEN el Estudiante consulta la disponibilidad de equipos con un intervalo (`GET /api/equipment?start=…&end=…`), THE Sistema SHALL incluir en cada fila el campo `waitlist_count`: número de Entradas de lista con estado `ACTIVA` cuyo intervalo se superponga con el intervalo consultado usando la condición de Superposición de intervalos (`w.starts_at < :end AND w.ends_at > :start`), alineada con la lógica de RF-04.

**AC-8.2** THE Sistema SHALL calcular `waitlist_count` sin exponer el `username` ni datos personales de los estudiantes en espera en la respuesta al Estudiante.

**AC-8.3** IF el equipo tiene `available = false` y `waitlist_count > 0`, THEN THE Sistema SHALL incluir en la respuesta el campo booleano `has_waitlist = true`, de modo que el frontend pueda mostrar el botón "Unirse a la lista de espera" en lugar de "Solicitar reserva". Cuando `available = false` y `waitlist_count = 0`, `has_waitlist` SHALL ser `false`. Cuando `available = true`, `has_waitlist` SHALL ser `false` independientemente de `waitlist_count`.

---

### Requirement 9: Reglas de negocio y control de concurrencia

**User Story:** Como equipo de desarrollo, necesitamos que el módulo de lista de espera sea consistente bajo concurrencia y no genere conflictos con las reservas existentes.

#### Acceptance Criteria

**AC-9.1** WHEN dos Estudiantes intentan inscribirse simultáneamente en la lista de espera para el mismo equipo, incluso con intervalos parcialmente superpuestos, THE Sistema SHALL serializar el acceso mediante el bloqueo de la fila del equipo con `SELECT … FOR UPDATE` dentro de una transacción, garantizando que ambas Entradas de lista se creen con valores de `created_at` distintos o, si el timestamp coincide, con `id` distintos que preservan el orden FIFO (ver definición de Posición de turno en el Glossary).

**AC-9.2** WHEN se crea una Entrada de lista, THE Sistema SHALL verificar que el Intervalo solicitado tiene Ocupación bloqueante en ese instante, después de adquirir el lock del equipo y antes del INSERT. IF en ese punto la consulta de Ocupación bloqueante devuelve cero resultados y el equipo está en estado `OPERATIVO`, THEN THE Sistema SHALL rechazar la creación con HTTP 409 indicando que el equipo quedó disponible (coincide con la condición de AC-1.4). Si el equipo está en `MANTENIMIENTO` sin Ocupación bloqueante, se aplica AC-1.5.

**AC-9.3** IF la Entrada de lista tiene `starts_at ≤ CURRENT_TIMESTAMP` en el momento de intentar la conversión, THEN THE Sistema SHALL rechazar la conversión con HTTP 409 (este criterio complementa AC-7.6 desde la perspectiva de la regla de negocio global).

**AC-9.4** WHILE el equipo esté en estado `MANTENIMIENTO`, THE Sistema SHALL impedir la conversión de cualquier Entrada de lista a Reserva, devolviendo HTTP 409 con el mensaje "El equipo requiere mantenimiento" (alineado con la validación equivalente en RF-05 y RF-07).

**AC-9.5** THE Sistema SHALL impedir que un Estudiante tenga más de **5** Entradas de lista con estado `ACTIVA` simultáneamente en todos los equipos. Este límite se verifica en el momento de la inscripción (AC-1.7). El valor de 5 corresponde a la restricción académica de que un estudiante no puede bloquear más de 5 equipos simultáneamente; es configurable en futuras versiones.

---

### Requirement 10: Persistencia y esquema de datos

**User Story:** Como equipo de desarrollo, necesitamos que las tablas del módulo se integren en `schema.sql` usando creación condicional, sin romper el esquema existente.

#### Acceptance Criteria

**AC-10.1** THE Sistema SHALL agregar a `schema.sql` la tabla `waitlist_entry` con las siguientes columnas y restricciones:
- `id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY`
- `equipment_id BIGINT NOT NULL REFERENCES equipment(id)`
- `username VARCHAR(80) NOT NULL REFERENCES app_user(username)`
- `starts_at TIMESTAMP NOT NULL`
- `ends_at TIMESTAMP NOT NULL`
- `status VARCHAR(20) NOT NULL CHECK(status IN ('ACTIVA','CANCELADA','CONVERTIDA'))`
- `created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`
- `cancelled_at TIMESTAMP`
- `cancelled_by VARCHAR(80)`
- `converted_at TIMESTAMP`
- `reservation_id BIGINT REFERENCES reservation(id)`
- `CHECK(ends_at > starts_at)`

La unicidad de inscripción activa (máximo una Entrada de lista con estado `ACTIVA` por combinación `equipment_id + username + starts_at + ends_at`) SHALL verificarse mediante lógica de servicio en `WaitlistService` antes del INSERT, dado que H2 no soporta índices únicos parciales filtrados por estado.

**AC-10.2** THE Sistema SHALL agregar a `schema.sql` la tabla `waitlist_notification` con las siguientes columnas. Las columnas `starts_at` y `ends_at` se denormalizan deliberadamente para evitar JOIN en la consulta de alertas de `PlanningService.alerts()`:
- `id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY`
- `username VARCHAR(80) NOT NULL REFERENCES app_user(username)`
- `waitlist_entry_id BIGINT NOT NULL REFERENCES waitlist_entry(id)`
- `equipment_id BIGINT NOT NULL REFERENCES equipment(id)`
- `starts_at TIMESTAMP NOT NULL`
- `ends_at TIMESTAMP NOT NULL`
- `message VARCHAR(500) NOT NULL`
- `created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`
- `read_at TIMESTAMP`

**AC-10.3** THE Sistema SHALL crear los siguientes índices usando `CREATE INDEX IF NOT EXISTS`:
- `idx_waitlist_equipment` sobre `waitlist_entry(equipment_id, status, starts_at, ends_at)`, para optimizar la consulta de Ocupación bloqueante y `waitlist_count`.
- `idx_waitlist_user` sobre `waitlist_entry(username, status)`, para optimizar la consulta de entradas propias del Estudiante.
- `idx_waitlist_notif_user` sobre `waitlist_notification(username, read_at)`, para optimizar la consulta de alertas no leídas.

**AC-10.4** THE Sistema SHALL crear todas las tablas e índices nuevos con `CREATE TABLE IF NOT EXISTS` y `CREATE INDEX IF NOT EXISTS`, preservando los datos existentes en ejecuciones posteriores del script.

**AC-10.5** THE Sistema SHALL mantener las tablas existentes (`app_user`, `equipment`, `reservation`, `maintenance_ticket`, `audit_event`, `renewal_request`) sin cambios estructurales.

---

### Requirement 11: Integración con el servicio de alertas existente

**User Story:** Como Estudiante, quiero que las notificaciones de la lista de espera aparezcan junto con mis alertas de préstamos y renovaciones, sin necesidad de revisar una pantalla separada.

#### Acceptance Criteria

**AC-11.1** WHEN `PlanningService.alerts(username)` es invocado, THE Sistema SHALL incluir en la lista de alertas devuelta las Notificaciones internas no leídas (`read_at IS NULL`) del Estudiante con `kind = 'LISTA_ESPERA'` y el mensaje formateado según AC-6.3. Las alertas de lista de espera SHALL agregarse al final de la lista, después de las alertas de tipos `APROBADA`, `RECHAZADA`, `PRESTADO`, `RENOVACION` y `MANTENIMIENTO`.

**AC-11.2** THE Sistema SHALL obtener las Notificaciones internas no leídas con una única consulta SQL que filtre por `username` y `read_at IS NULL` (usando el índice `idx_waitlist_notif_user`), sin cargar todas las notificaciones en memoria.

**AC-11.3** THE Sistema SHALL preservar el comportamiento existente de `PlanningService.alerts` para los tipos `APROBADA`, `RECHAZADA`, `PRESTADO`, `RENOVACION` y `MANTENIMIENTO`; la adición de alertas de lista de espera no SHALL modificar ni reordenar las alertas de esos tipos existentes. Dado que las alertas de lista de espera se marcan como leídas mediante `POST` explícito (AC-6.4) y no como efecto secundario del `GET /api/alerts`, el método `alerts()` mantiene su carácter de solo lectura.

---

### Requirement 12: Requisitos no funcionales

**User Story:** Como equipo de desarrollo y docentes evaluadores, necesitamos que el módulo cumpla restricciones de calidad, mantenibilidad y trazabilidad académica.

#### Acceptance Criteria

**AC-12.1** THE Sistema SHALL responder las consultas de lista de espera (Requirement 2 y Requirement 3) en menos de **500 ms** bajo una carga de 1 usuario concurrente y un dataset de hasta 1 000 Entradas de lista, en el entorno de desarrollo local descrito en `README.md` (un único proceso Java con H2 en archivo).

**AC-12.2** THE Sistema SHALL mantener la cobertura de líneas de `LabService` por encima del **80 %** (umbral definido en `pom.xml`) tras añadir el nuevo código; los nuevos métodos de `WaitlistService` deberán alcanzar una cobertura de líneas superior al **80 %** medida con JaCoCo.

**AC-12.3** THE Sistema SHALL proteger todas las rutas del módulo de lista de espera con autenticación mediante Spring Security; una solicitud sin sesión válida SHALL recibir HTTP 401, en coherencia con la configuración existente de `SecurityConfig`.

**AC-12.4** THE Sistema SHALL registrar en `audit_event` cada creación, cancelación y conversión de Entrada de lista con los valores:
- `action`: `'CREAR_LISTA_ESPERA'`, `'CANCELAR_LISTA_ESPERA'` o `'CONVERTIR_LISTA_ESPERA'`
- `entity_type`: `'LISTA_ESPERA'`
- `entity_id`: el `id` de la Entrada de lista como `String`
- `username`: el usuario que realizó la acción
- `detail`: mensaje descriptivo de la operación

**AC-12.5** WHERE el módulo de lista de espera esté habilitado, THE Sistema SHALL procesar las solicitudes de inscripción, cancelación y consulta sin degradar el tiempo de respuesta de las rutas existentes de reservas (`/api/reservations`) más allá de un **10 %** respecto a la línea base documentada en el informe G08. Si no existe una línea base documentada en G08 para `/api/reservations`, el criterio se considerará cumplido si el tiempo de respuesta de dicha ruta no supera **200 ms** bajo carga equivalente.

**AC-12.6** THE Sistema SHALL garantizar que `WaitlistService` no invoque métodos privados de `LabService` (tales como `checkAvailability` o `one`) ni duplique su lógica de negocio; la integración SHALL realizarse únicamente a través de los métodos públicos de `LabService` (`reserve`, `reservations`, `equipment`, `transition`, `saveEquipment`) o de métodos públicos nuevos que `LabService` exponga específicamente para el módulo.
