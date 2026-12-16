# Design Document — Lista de Espera y Gestión de Disponibilidad

**Feature:** waitlist-availability  
**Versión:** 0.3.0  
**Estado:** Propuesta de diseño — pendiente de aprobación  
**Marco:** Rosa et al. (2026) — Niveles 2 (Dependencias) y 3 (Trazabilidad)

---

## Overview

El módulo de Lista de Espera y Gestión de Disponibilidad extiende LabPréstamo Plus v0.3.0 permitiendo a los estudiantes registrar su interés en un equipo ocupado, gestionar turnos en orden FIFO, recibir notificaciones internas cuando el equipo quede libre y al encargado convertir una entrada en una reserva pendiente. Se integra sobre la arquitectura por capas existente (Spring Boot 4, JDBC, H2, frontend estático) sin modificar ninguna tabla, servicio ni controlador del sistema base, salvo dos puntos de enganche mínimos en `LabService` y `PlanningService`.

### Decisiones clave

| ID | Decisión | Alternativa descartada | Razón |
|---|---|---|---|
| D-01 | `WaitlistService` llama a `LabService.reserve()` para crear la Reserva en la conversión | Duplicar la lógica de RF-05 en `WaitlistService` | Evita duplicación de reglas; cumple AC-7.4 y AC-12.6 |
| D-02 | Posición de turno calculada en tiempo real con SQL (`COUNT … WHERE created_at < ?`) | Columna `position` persistida | Elimina actualizaciones en cascada; AC-2.2 y AC-4.4 lo exigen |
| D-03 | `WaitlistService` inyectado con `@Lazy` en `LabService` y `PlanningService` para disparar notificaciones desde la misma transacción | Listener de eventos Spring | Mantiene simplicidad; sin infraestructura adicional; H2 no requiere pub-sub |
| D-04 | Unicidad de inscripción activa verificada por servicio (no por constraint DDL) | UNIQUE parcial en H2 | H2 no soporta índices únicos parciales filtrados por estado; cumple AC-10.1 |
| D-05 | Lock de equipo con `SELECT … FOR UPDATE` para serializar inscripciones | Tabla de locks separada | Reutiliza el patrón de RF-05 ya probado en PU-17/PU-41; cumple AC-9.1 |
| D-06 | Marcado de notificación como leída mediante `POST` explícito | Marcado automático en `GET /api/alerts` | Preserva el carácter de solo lectura de `alerts()`; cumple AC-6.4 y AC-11.3 |
| D-07 | `reason` de la Reserva generada por conversión = `"Convertido desde lista de espera (entrada #N)"` | Campo `reason` en `waitlist_entry` | Evita ampliar el esquema de `waitlist_entry`; cumple AC-7.1 |

---

## Architecture

El módulo se integra en la arquitectura por capas existente de LabPréstamo Plus sin modificar ningún servicio, controlador ni tabla del sistema base. Se añaden tres artefactos nuevos:

| Artefacto | Tipo | Justificación |
|---|---|---|
| `WaitlistService` | `@Service` Spring | Encapsula toda la lógica de lista de espera, notificaciones y conversión. Recibe `LabService` y `JdbcTemplate` por inyección. |
| `WaitlistController` | `@RestController` | Expone los endpoints REST del módulo bajo `/api/waitlist/**` y `/api/admin/waitlist/**`. |
| `schema.sql` (extensión) | DDL `IF NOT EXISTS` | Añade `waitlist_entry` y `waitlist_notification` sin tocar las tablas existentes. |

### Decisiones de diseño relevantes

| ID | Decisión | Alternativa descartada | Razón |
|---|---|---|---|
| D-01 | `WaitlistService` llama a `LabService.reserve()` para crear la Reserva en la conversión | Duplicar la lógica de RF-05 en `WaitlistService` | Evita duplicación de reglas; cumple AC-7.4 y AC-12.6 |
| D-02 | Posición de turno calculada en tiempo real con SQL (`COUNT … WHERE created_at < ?`) | Columna `position` persistida | Elimina actualizaciones en cascada; AC-2.2 y AC-4.4 lo exigen |
| D-03 | Notificaciones disparadas desde `WaitlistService` vía método `checkAndNotify(equipmentId, start, end)` llamado por `LabService` y `PlanningService` a través de un nuevo método público | Listener de eventos Spring | Mantiene simplicidad; sin infraestructura adicional; H2 no requiere pub-sub |
| D-04 | Unicidad de inscripción activa verificada por servicio (no por constraint DDL) | UNIQUE parcial en H2 | H2 no soporta índices únicos parciales filtrados por estado; cumple AC-10.1 |
| D-05 | Lock de equipo con `SELECT … FOR UPDATE` para serializar inscripciones | Tabla de locks separada | Reutiliza el mismo patrón de RF-05 ya probado en PU-17/PU-41; cumple AC-9.1 |
| D-06 | Marcado de notificación como leída mediante `POST` explícito | Marcado automático en `GET /api/alerts` | Preserva el carácter de solo lectura de `alerts()`; cumple AC-6.4 y AC-11.3 |
| D-07 | `reason` de la Reserva generada por conversión = `"Convertido desde lista de espera (entrada #N)"` | Campo `reason` en `waitlist_entry` | Evita ampliar el esquema de `waitlist_entry`; cumple AC-7.1 |

---

## Components and Interfaces

### Component diagram

```mermaid
graph TD
    subgraph Frontend["Frontend (app.js + index.html)"]
        UI_CATALOG["Vista: Catálogo\n(waitlist_count, has_waitlist)"]
        UI_MINE["Vista: Mis reservas\n(+ Mi lista de espera)"]
        UI_ALERTS["Vista: Alertas\n(notificaciones LISTA_ESPERA)"]
        UI_MANAGE["Vista: Gestión\n(lista completa + conversión)"]
    end

    subgraph API["API Layer"]
        CTRL_EXISTING["ApiController\n(existente — sin cambios)"]
        CTRL_WAITLIST["WaitlistController\n(NUEVO)\n/api/waitlist/**\n/api/admin/waitlist/**"]
    end

    subgraph Services["Service Layer"]
        LAB["LabService\n(existente)\n+ notifyOnEquipmentReady(id)\n(método público nuevo)"]
        PLANNING["PlanningService\n(existente)\n+ alertas LISTA_ESPERA\n(extensión de alerts())"]
        WAITLIST["WaitlistService\n(NUEVO)\nenlist / cancel / convert\ncheckAndNotify / position"]
    end

    subgraph Persistence["Persistence (JdbcTemplate + H2)"]
        T_EXISTING["Tablas existentes\napp_user · equipment\nreservation · audit_event\nmaintenance_ticket · renewal_request"]
        T_WAITLIST["Tablas nuevas\nwaitlist_entry\nwaitlist_notification"]
    end

    subgraph Security["SecurityConfig (existente — sin cambios)"]
        SEC["Spring Security\nENCAR: /api/admin/**\nAUTH: /api/waitlist/**\n401/403 automáticos"]
    end

    UI_CATALOG --> CTRL_WAITLIST
    UI_MINE --> CTRL_WAITLIST
    UI_ALERTS --> CTRL_EXISTING
    UI_MANAGE --> CTRL_WAITLIST

    CTRL_EXISTING --> PLANNING
    CTRL_WAITLIST --> WAITLIST

    PLANNING --> LAB
    PLANNING --> T_WAITLIST
    WAITLIST --> LAB
    WAITLIST --> T_WAITLIST
    LAB --> T_EXISTING

    SEC -.->|"protege"| CTRL_WAITLIST
    SEC -.->|"protege"| CTRL_EXISTING
```

### Minimal changes to existing components

| Componente | Cambio | Motivo |
|---|---|---|
| `LabService` | Añadir método público `notifyWaitlistOnRelease(long equipmentId, LocalDateTime start, LocalDateTime end, WaitlistService waitlist)` invocado al final de `transition("cancel"/"reject"/"return")` y al final de `updateMaintenance()` cuando el equipo pasa a OPERATIVO | Disparar notificaciones desde la misma transacción (AC-6.2) sin acoplar `LabService` a `WaitlistService` en la inyección circular |
| `PlanningService` | Añadir inyección de `WaitlistService`; en `alerts()` agregar consulta de `waitlist_notification` no leídas al final de la lista | AC-11.1 |
| `PlanningService.saveEquipment()` | Al terminar `lab.saveEquipment()` con state=OPERATIVO, invocar `waitlist.checkAndNotify(id, null, null)` para notificar todos los grupos activos del equipo | AC-6.1 disparador MANTENIMIENTO→OPERATIVO |
| `SecurityConfig` | Sin cambios. Las rutas `/api/waitlist/**` quedan protegidas por `anyRequest().authenticated()`; `/api/admin/waitlist/**` por `.hasRole("ENCARGADO")` automáticamente. | AC-3.2, AC-5.4, AC-7.7, AC-12.3 |
| `ApiController` | Sin cambios | — |

> **Nota sobre dependencia circular:** `LabService` no inyecta `WaitlistService`. En cambio, `LabService.transition()` y `LabService.updateMaintenance()` reciben un parámetro opcional `Consumer<Void>` (o se usa el patrón de evento de dominio ligero). La solución más simple y sin infraestructura adicional es que `WaitlistController` y `WaitlistService` se inyecten en `LabService` usando `@Lazy` de Spring, o que `LabService` exponga un método `notifyWaitlistOnRelease` que `WaitlistService` registre como callback. Se elige la segunda opción para no alterar las firmas públicas existentes de `LabService`.

**Decisión refinada (D-03b):** `LabService` y `PlanningService` llaman directamente a `WaitlistService` usando `@Lazy` inyección para evitar la dependencia circular. `LabService` recibe `@Lazy WaitlistService waitlist` como campo final adicional.

---

## Data Models

### New tables — DDL specification

#### `waitlist_entry`

| Columna | Tipo | Restricción | Descripción |
|---|---|---|---|
| `id` | BIGINT IDENTITY PK | NOT NULL | Identificador único |
| `equipment_id` | BIGINT FK→equipment | NOT NULL | Equipo esperado |
| `username` | VARCHAR(80) FK→app_user | NOT NULL | Estudiante en espera |
| `starts_at` | TIMESTAMP | NOT NULL | Inicio del Intervalo solicitado |
| `ends_at` | TIMESTAMP | NOT NULL | Fin del Intervalo solicitado |
| `status` | VARCHAR(20) CHECK | NOT NULL | `ACTIVA` \| `CANCELADA` \| `CONVERTIDA` |
| `created_at` | TIMESTAMP DEFAULT now | NOT NULL | Tiempo de inscripción (clave FIFO) |
| `cancelled_at` | TIMESTAMP | NULL | Cuándo se canceló |
| `cancelled_by` | VARCHAR(80) | NULL | Quién canceló (vacío si fue el propio estudiante) |
| `converted_at` | TIMESTAMP | NULL | Cuándo se convirtió |
| `reservation_id` | BIGINT FK→reservation | NULL | Reserva generada en la conversión |
| — | CHECK | — | `ends_at > starts_at` |

**Unicidad activa:** verificada en `WaitlistService.enlist()` antes del INSERT (AC-10.1, D-04).

#### `waitlist_notification`

| Columna | Tipo | Restricción | Descripción |
|---|---|---|---|
| `id` | BIGINT IDENTITY PK | NOT NULL | Identificador único |
| `username` | VARCHAR(80) FK→app_user | NOT NULL | Destinatario |
| `waitlist_entry_id` | BIGINT FK→waitlist_entry | NOT NULL | Entrada que originó la notificación |
| `equipment_id` | BIGINT FK→equipment | NOT NULL | Equipo disponible (desnormalizado) |
| `starts_at` | TIMESTAMP | NOT NULL | Inicio del intervalo (desnormalizado) |
| `ends_at` | TIMESTAMP | NOT NULL | Fin del intervalo (desnormalizado) |
| `message` | VARCHAR(500) | NOT NULL | Texto formateado según AC-6.3 |
| `created_at` | TIMESTAMP DEFAULT now | NOT NULL | Momento de creación |
| `read_at` | TIMESTAMP | NULL | NULL = no leída |

**Desnormalización de `starts_at`/`ends_at`:** evita JOIN en `PlanningService.alerts()` (AC-10.2, D-03).

### New indexes

| Nombre | Tabla | Columnas | Uso |
|---|---|---|---|
| `idx_waitlist_equipment` | `waitlist_entry` | `(equipment_id, status, starts_at, ends_at)` | Consulta de Ocupación bloqueante, `waitlist_count`, detección de Grupos de lista |
| `idx_waitlist_user` | `waitlist_entry` | `(username, status)` | Consulta de entradas propias del Estudiante (AC-2.1) |
| `idx_waitlist_notif_user` | `waitlist_notification` | `(username, read_at)` | Consulta de alertas no leídas (AC-11.2) |

### Entity-Relationship diagram

```mermaid
erDiagram
    app_user {
        varchar username PK
        varchar password
        varchar name
        varchar role
    }
    equipment {
        bigint id PK
        varchar code
        varchar name
        varchar category
        varchar state
        varchar location
        varchar serial_number
    }
    reservation {
        bigint id PK
        bigint equipment_id FK
        varchar username FK
        timestamp starts_at
        timestamp ends_at
        varchar reason
        varchar status
        timestamp created_at
    }
    waitlist_entry {
        bigint id PK
        bigint equipment_id FK
        varchar username FK
        timestamp starts_at
        timestamp ends_at
        varchar status
        timestamp created_at
        timestamp cancelled_at
        varchar cancelled_by
        timestamp converted_at
        bigint reservation_id FK
    }
    waitlist_notification {
        bigint id PK
        varchar username FK
        bigint waitlist_entry_id FK
        bigint equipment_id FK
        timestamp starts_at
        timestamp ends_at
        varchar message
        timestamp created_at
        timestamp read_at
    }
    audit_event {
        bigint id PK
        varchar username
        varchar action
        varchar entity_type
        varchar entity_id
        varchar detail
        timestamp created_at
    }

    app_user ||--o{ reservation : "hace"
    equipment ||--o{ reservation : "objeto de"
    app_user ||--o{ waitlist_entry : "se inscribe en"
    equipment ||--o{ waitlist_entry : "objeto de"
    waitlist_entry }o--o| reservation : "convierte en"
    app_user ||--o{ waitlist_notification : "recibe"
    waitlist_entry ||--o{ waitlist_notification : "origina"
    equipment ||--o{ waitlist_notification : "referenciado en"
```

---

## 4. Interfaces y endpoints REST

### REST endpoints — WaitlistController (new)

#### Rutas del Estudiante (`/api/waitlist/**` — `anyRequest().authenticated()`)

| Método | Ruta | Acción | AC |
|---|---|---|---|
| `POST` | `/api/waitlist/entries` | Inscribirse en lista de espera | AC-1.1–1.7 |
| `GET` | `/api/waitlist/entries` | Consultar entradas propias con posición | AC-2.1–2.4 |
| `POST` | `/api/waitlist/entries/{id}/cancel` | Cancelar entrada propia | AC-4.1–4.4 |
| `POST` | `/api/waitlist/notifications/{id}/read` | Marcar notificación como leída | AC-6.4–6.7 |

#### Rutas del Encargado (`/api/admin/waitlist/**` — `hasRole("ENCARGADO")`)

| Método | Ruta | Acción | AC |
|---|---|---|---|
| `GET` | `/api/admin/waitlist/entries` | Consultar lista completa global | AC-3.1–3.3 |
| `POST` | `/api/admin/waitlist/entries/{id}/cancel` | Cancelar entrada de cualquier estudiante | AC-5.1–5.4 |
| `POST` | `/api/admin/waitlist/entries/{id}/convert` | Convertir entrada en Reserva | AC-7.1–7.7 |

### Change to existing endpoint

| Método | Ruta | Cambio | AC |
|---|---|---|---|
| `GET` | `/api/equipment?start=…&end=…` | Respuesta enriquecida: añade `waitlist_count` y `has_waitlist` a cada fila | AC-8.1–8.3 |

### Java records (request/response bodies)

```java
// WaitlistController — inputs
record WaitlistInput(long equipmentId, LocalDateTime start, LocalDateTime end) {}

// WaitlistController — outputs (construidos como Map<String,Object> o records)
// GET /api/waitlist/entries: lista de WaitlistEntryView
// WaitlistEntryView incluye: id, equipmentId, code, equipmentName,
//   startsAt, endsAt, status, createdAt, position (Integer|null)

// GET /api/admin/waitlist/entries: lista de WaitlistEntryAdminView
// WaitlistEntryAdminView incluye todos los campos de WaitlistEntryView
//   más: username, studentName (de app_user.name)
```

### HTTP response codes

| Situación | Código | Coherencia con sistema base |
|---|---|---|
| Creación exitosa | 200 (void, igual que `reserve`) | Patrón de `ApiController` existente |
| Input malformado (intervalo inválido, inicio pasado) | 400 | `LabService.interval()` → 400 |
| Equipo no encontrado | 404 | `LabService.one()` → 404 |
| Duplicado / conflicto de estado | 409 | `LabService.conflict()` → 409 |
| Sin sesión | 401 | `SecurityConfig.authenticationEntryPoint` |
| Rol insuficiente | 403 | `SecurityConfig.accessDeniedHandler` |

---

### WaitlistService business logic

### enlist(username, equipmentId, starts_at, ends_at)

```
1. Validar intervalo: ends_at > starts_at AND starts_at > now()          → 400 si falla
2. Lock equipo: SELECT id FROM equipment WHERE id=? FOR UPDATE           → 404 si no existe
3. Leer estado del equipo
4. Contar Ocupación bloqueante para el intervalo
5. IF ocupación = 0 AND estado = OPERATIVO → rechazar (AC-1.4)           → 409
6. IF ocupación = 0 AND estado = MANTENIMIENTO → permitir (AC-1.5)
7. Verificar inscripción duplicada activa (AC-1.6)                       → 409 si duplicado
8. Verificar límite de 5 entradas ACTIVA del usuario (AC-1.7)            → 409 si > 5
9. INSERT INTO waitlist_entry … status='ACTIVA'
10. audit("CREAR_LISTA_ESPERA", …)
```

### position(entryId) — real-time calculation

```sql
SELECT COUNT(*) + 1
FROM waitlist_entry
WHERE equipment_id = :equipmentId
  AND starts_at = :startsAt
  AND ends_at   = :endsAt
  AND status    = 'ACTIVA'
  AND (created_at < :createdAt
       OR (created_at = :createdAt AND id < :id))
```

### cancelByStudent(entryId, username)

```
1. SELECT * FROM waitlist_entry WHERE id=? FOR UPDATE
2. IF entry.username ≠ username → 403
3. IF status ≠ ACTIVA → 409
4. UPDATE status=CANCELADA, cancelled_at=now()
5. audit("CANCELAR_LISTA_ESPERA", …)
```

### cancelByAdmin(entryId, encargadoUsername)

```
1. SELECT * FROM waitlist_entry WHERE id=? FOR UPDATE
2. IF status ≠ ACTIVA → 409
3. UPDATE status=CANCELADA, cancelled_at=now(), cancelled_by=encargadoUsername
4. audit("CANCELAR_LISTA_ESPERA", …)
5. IF entrada era posición 1 del Grupo de lista:
     checkAndNotify(entry.equipment_id, entry.starts_at, entry.ends_at)
```

### convert(entryId, encargadoUsername)

```
1. SELECT e.id FROM equipment WHERE id=? FOR UPDATE  (lock equipo)
2. SELECT * FROM waitlist_entry WHERE id=? FOR UPDATE
3. IF status ≠ ACTIVA → 409
4. IF starts_at ≤ now() OR ends_at ≤ now() → 409 (AC-7.6)
5. IF equipment.state = MANTENIMIENTO → 409 (AC-9.4)
6. Verificar disponibilidad: contar Ocupación bloqueante para el intervalo → 409 si > 0
7. lab.reserve(entry.username, entry.equipment_id,
               entry.starts_at, entry.ends_at,
               "Convertido desde lista de espera (entrada #" + entryId + ")")
   (reserve() aplica su propio lock + checkAvailability + INSERT — AC-7.4)
8. Leer id de la Reserva recién creada
9. UPDATE waitlist_entry SET status=CONVERTIDA, converted_at=now(),
                             reservation_id=<nuevo id>
10. audit("CONVERTIR_LISTA_ESPERA", …)
```

> `lab.reserve()` ya incluye `SELECT … FOR UPDATE` sobre el equipo. La doble adquisición del lock es harmless en H2 (mismo hilo, misma transacción) y garantiza que la verificación del paso 6 y la creación de la reserva sean atómicas.

### checkAndNotify(equipmentId, startsAt, endsAt)

Llamado desde: `LabService.transition()` (cancel/reject/return), `LabService.updateMaintenance()` (→ OPERATIVO), `PlanningService.saveEquipment()` (→ OPERATIVO), `WaitlistService.cancelByAdmin()` (posición 1 cancelada).

```
Parámetros: startsAt/endsAt pueden ser null (caso saveEquipment → notificar todos los grupos)

SI startsAt/endsAt son nulos:
  Buscar todos los Grupos de lista activos del equipo (todos los intervalos)
  Para cada Grupo:
    checkAndNotifyGroup(equipmentId, group.starts_at, group.ends_at)
SI no son nulos:
  Verificar que el equipo no tiene Ocupación bloqueante para el intervalo
  SI equipo libre:
    Buscar Grupos de lista cuyo intervalo se superponga con (startsAt, endsAt)
    Para cada Grupo → checkAndNotifyGroup(…)

checkAndNotifyGroup(equipmentId, groupStartsAt, groupEndsAt):
  Verificar si equipo libre para este intervalo exacto
  SI NO libre: return (sin notificación)
  Encontrar Estudiante elegible (posición 1 del Grupo) por FIFO (created_at ASC, id ASC)
  SI no hay entrada ACTIVA: return
  Verificar no-duplicado: ¿existe notif no leída para waitlist_entry_id?
  SI ya existe: return (AC-6.6)
  Construir mensaje según formato de AC-6.3
  INSERT INTO waitlist_notification(username, waitlist_entry_id, equipment_id,
    starts_at, ends_at, message) VALUES (…)
```

---

## 6. Diagramas de secuencia

### 6.1 Inscripción en lista de espera

```mermaid
sequenceDiagram
    actor E as Estudiante
    participant FE as app.js
    participant WC as WaitlistController
    participant WS as WaitlistService
    participant LS as LabService
    participant DB as H2 (JdbcTemplate)

    E->>FE: Clic "Unirse a la lista de espera"
    FE->>WC: POST /api/waitlist/entries {equipmentId, start, end}
    WC->>WS: enlist(username, equipmentId, start, end)
    WS->>DB: SELECT id FROM equipment WHERE id=? FOR UPDATE
    DB-->>WS: equipo encontrado + estado
    WS->>DB: COUNT(*) reservas bloqueantes en [start,end]
    DB-->>WS: count
    alt equipo disponible y OPERATIVO
        WS-->>WC: 409 "El equipo ya está disponible"
        WC-->>FE: HTTP 409
    else equipo disponible y MANTENIMIENTO
        WS->>DB: verificar duplicado activo
        WS->>DB: verificar límite 5 entradas activas
        WS->>DB: INSERT waitlist_entry (status=ACTIVA)
        WS->>DB: INSERT audit_event
        WS-->>WC: OK
        WC-->>FE: HTTP 200
    else Ocupación bloqueante
        WS->>DB: verificar duplicado activo
        WS->>DB: verificar límite 5 entradas activas
        WS->>DB: INSERT waitlist_entry (status=ACTIVA)
        WS->>DB: INSERT audit_event
        WS-->>WC: OK
        WC-->>FE: HTTP 200
    end
    FE-->>E: "Inscrito en lista de espera"
```

### 6.2 Liberación de intervalo y notificación (desde cancelación de Reserva)

```mermaid
sequenceDiagram
    actor EN as Encargado
    participant FE as app.js
    participant AC as ApiController
    participant LS as LabService
    participant WS as WaitlistService
    participant DB as H2

    EN->>FE: Clic "Cancelar" / "Rechazar" / "Registrar devolución"
    FE->>AC: POST /api/reservations/{id}/cancel
    AC->>LS: transition(id, "cancel"/"reject"/"return", …)
    LS->>DB: SELECT … FOR UPDATE (equipo + reserva)
    LS->>DB: UPDATE reservation SET status=CANCELADA/RECHAZADA/DEVUELTO
    Note over LS,WS: Dentro de la misma transacción @Transactional
    LS->>WS: checkAndNotify(equipmentId, starts_at, ends_at)
    WS->>DB: COUNT(*) Ocupación bloqueante restante
    alt equipo queda libre
        WS->>DB: SELECT Grupos de lista con intervalos superpuestos
        loop Por cada Grupo de lista
            WS->>DB: SELECT Estudiante elegible (posición 1 FIFO)
            WS->>DB: ¿Notificación no leída ya existe para waitlist_entry_id?
            alt no existe duplicado
                WS->>DB: INSERT waitlist_notification
            end
        end
    end
    DB-->>LS: commit
    LS-->>AC: OK
    AC-->>FE: HTTP 200
    FE-->>EN: "Operación guardada"
```

### 6.3 Conversión de entrada a Reserva

```mermaid
sequenceDiagram
    actor EN as Encargado
    participant FE as app.js
    participant WC as WaitlistController
    participant WS as WaitlistService
    participant LS as LabService
    participant DB as H2

    EN->>FE: Clic "Convertir a reserva" (entrada #N)
    FE->>WC: POST /api/admin/waitlist/entries/{id}/convert
    WC->>WS: convert(entryId, encargadoUsername)
    WS->>DB: SELECT id FROM equipment WHERE id=? FOR UPDATE
    WS->>DB: SELECT * FROM waitlist_entry WHERE id=? FOR UPDATE
    alt status ≠ ACTIVA
        WS-->>WC: 409 "Entrada no activa"
    else starts_at ≤ now() OR ends_at ≤ now()
        WS-->>WC: 409 "El intervalo ya comenzó o ha vencido"
    else equipment.state = MANTENIMIENTO
        WS-->>WC: 409 "El equipo requiere mantenimiento"
    else Ocupación bloqueante > 0
        WS-->>WC: 409 "El equipo ya está reservado en ese horario"
    else Todo OK
        WS->>LS: reserve(username, equipmentId, starts_at, ends_at, reason)
        Note over LS: reserve() aplica su propio lock + checkAvailability
        LS->>DB: INSERT reservation (status=PENDIENTE)
        DB-->>LS: reservation.id
        LS-->>WS: OK
        WS->>DB: UPDATE waitlist_entry SET status=CONVERTIDA,\nconverted_at=now(), reservation_id=?
        WS->>DB: INSERT audit_event (CONVERTIR_LISTA_ESPERA)
        DB-->>WS: commit
        WS-->>WC: OK
        WC-->>FE: HTTP 200
        FE-->>EN: "Reserva PENDIENTE creada para el estudiante"
    end
```

### 6.4 Lectura de notificación por el Estudiante

```mermaid
sequenceDiagram
    actor E as Estudiante
    participant FE as app.js
    participant WC as WaitlistController
    participant WS as WaitlistService
    participant DB as H2

    E->>FE: Clic "Marcar como leída" (notificación #M)
    FE->>WC: POST /api/waitlist/notifications/{id}/read
    WC->>WS: markRead(notifId, username)
    WS->>DB: SELECT * FROM waitlist_notification WHERE id=?
    alt no encontrada
        WS-->>WC: 404
    else username ≠ autenticado
        WS-->>WC: 403
    else read_at IS NOT NULL
        WS-->>WC: 409 "Ya fue leída"
    else OK
        WS->>DB: UPDATE waitlist_notification SET read_at=now()
        DB-->>WS: OK
        WS-->>WC: OK
        WC-->>FE: HTTP 200
        FE-->>E: Notificación marcada como leída
    end
```

---

## 7. Seguridad y control de roles

| Ruta | Rol requerido | Mecanismo | AC |
|---|---|---|---|
| `POST /api/waitlist/entries` | Autenticado (cualquier rol) | `anyRequest().authenticated()` en `SecurityConfig` | AC-12.3 |
| `GET /api/waitlist/entries` | Autenticado | Idem | AC-12.3 |
| `POST /api/waitlist/entries/{id}/cancel` | Autenticado + propietario | `anyRequest().authenticated()` + verificación en servicio | AC-4.2 |
| `POST /api/waitlist/notifications/{id}/read` | Autenticado + propietario | Idem | AC-6.4, AC-6.7 |
| `GET /api/admin/waitlist/entries` | ENCARGADO | `/api/admin/**` → `hasRole("ENCARGADO")` | AC-3.2 |
| `POST /api/admin/waitlist/entries/{id}/cancel` | ENCARGADO | Idem | AC-5.4 |
| `POST /api/admin/waitlist/entries/{id}/convert` | ENCARGADO | Idem | AC-7.7 |

**Sin cambios en `SecurityConfig`**: las rutas `/api/admin/**` ya exigen `ENCARGADO` y `/api/**` ya exigen autenticación. No se añade ninguna regla nueva.

**Verificación de propiedad en servicio:** para `cancelByStudent` y `markRead`, la comparación `entry.username.equals(authenticatedUsername)` ocurre en `WaitlistService`, igual al patrón de `LabService.transition("cancel")`.

---

## 8. Gestión de concurrencia y transacciones

### 8.1 Protocolo de lock

Todos los métodos escritores de `WaitlistService` siguen el protocolo establecido en RF-05:

```
1. Lock equipo:   SELECT id FROM equipment WHERE id=? FOR UPDATE
2. Lock entrada:  SELECT * FROM waitlist_entry WHERE id=? FOR UPDATE  (si aplica)
3. Verificaciones de negocio
4. DML (INSERT / UPDATE)
5. Audit INSERT
6. Commit (@Transactional propaga automáticamente)
```

### 8.2 Escenario de concurrencia — inscripción simultánea

Dos estudiantes A y B envían `enlist` para el mismo equipo e intervalo al mismo tiempo:

```
T1: A adquiere lock equipo → verifica Ocupación bloqueante → verifica duplicado → INSERT waitlist_entry (created_at=T1)
T2: B espera el lock equipo
T3: A hace commit → B adquiere lock → verifica (sin duplicado de B) → INSERT waitlist_entry (created_at=T3)
Resultado: A en posición 1, B en posición 2 (FIFO por created_at ASC, id ASC)
```

### 8.3 Atomicidad de notificaciones (AC-6.2)

`checkAndNotify()` se invoca dentro del método `@Transactional` del llamador (`LabService.transition`, etc.). El INSERT en `waitlist_notification` participa en la misma transacción Spring (`propagation = REQUIRED` por defecto). Si el commit falla, ninguna notificación se persiste.

### 8.4 Prevención de notificaciones duplicadas (AC-6.6)

```sql
-- Verificación antes de INSERT en waitlist_notification:
SELECT COUNT(*) FROM waitlist_notification
WHERE waitlist_entry_id = :entryId
  AND read_at IS NULL
-- Si count > 0: omitir INSERT silenciosamente
```

### 8.5 Prevención de doble inscripción activa (AC-1.6, D-04)

```sql
-- Verificación en WaitlistService.enlist(), después del lock:
SELECT COUNT(*) FROM waitlist_entry
WHERE equipment_id = :equipmentId
  AND username     = :username
  AND starts_at    = :startsAt
  AND ends_at      = :endsAt
  AND status       = 'ACTIVA'
-- Si count > 0: rechazar HTTP 409
```

---

## 9. Manejo de intervalos superpuestos

La condición de Superposición de intervalos usada en todo el módulo es:

```sql
-- Dos intervalos [a,b) y [c,d) se superponen cuando:
a < d AND b > c
-- Equivalente en las consultas:
w.starts_at < :endParam AND w.ends_at > :startParam
```

Esta condición es idéntica a la de `LabService.checkAvailability()` y a la de los `NOT EXISTS` en `LabService.equipment()`, garantizando coherencia con RF-04 y RF-05.

Los intervalos contiguos (`b = c`) **no** se consideran solapados (coherente con SQL03 de `AvailabilitySqlTest`).

---

## 10. Integración con `LabService` y `PlanningService`

### 10.1 Punto de enganche en `LabService.transition()`

Al final del `switch(action)` para los casos `cancel`, `reject` y `return`, antes del `return` / fin del bloque, se añade:

```java
// Al final de transition(), dentro de @Transactional, después de los UPDATEs:
if (List.of("cancel","reject","return").contains(action)) {
    waitlist.checkAndNotify(equipmentId, start, end);
}
```

Donde `waitlist` es `@Lazy WaitlistService` inyectado en `LabService`.

### 10.2 Punto de enganche en `LabService.updateMaintenance()`

Al final del bloque `if (status.equals("RESUELTO"))`, después de que el equipo pasa a `OPERATIVO`:

```java
if (open == 0) {
    db.update("UPDATE equipment SET state='OPERATIVO' WHERE id=?", equipmentId);
    waitlist.checkAndNotify(equipmentId, null, null); // notifica todos los grupos
}
```

### 10.3 Punto de enganche en `PlanningService.saveEquipment()`

Después de `lab.saveEquipment(id, code, name, category, state)`, si `state.equals("OPERATIVO")`:

```java
lab.saveEquipment(id, code, name, category, state);
db.update("UPDATE equipment SET location=?,serial_number=? WHERE code=?", …);
if ("OPERATIVO".equals(state) && id != null) {
    waitlist.checkAndNotify(id, null, null);
}
```

### 10.4 Extensión de `PlanningService.alerts()`

Al final del bucle existente, antes del `return result`:

```java
// Alertas de lista de espera (AC-11.1)
for (var n : db.queryForList(
        "SELECT wn.*, e.name AS equipment_name FROM waitlist_notification wn " +
        "JOIN equipment e ON e.id = wn.equipment_id " +
        "WHERE wn.username = ? AND wn.read_at IS NULL " +
        "ORDER BY wn.created_at DESC", username)) {
    result.add(Map.of(
        "message", n.get("MESSAGE"),
        "kind", "LISTA_ESPERA",
        "notificationId", n.get("ID"),
        "startsAt", n.get("STARTS_AT"),
        "endsAt", n.get("ENDS_AT")
    ));
}
```

### 10.5 Extensión de `LabService.equipment()` para `waitlist_count` y `has_waitlist`

La consulta SQL existente se envuelve en una CTE o subconsulta que añade el conteo:

```sql
SELECT e.*,
  (…cálculo de available existente…) AS available,
  (SELECT COUNT(*) FROM waitlist_entry w
   WHERE w.equipment_id = e.id
     AND w.status = 'ACTIVA'
     AND w.starts_at < :end
     AND w.ends_at   > :start) AS waitlist_count
FROM equipment e ORDER BY e.code
```

El campo `has_waitlist` = `available = false AND waitlist_count > 0` se calcula en `WaitlistService` o en el controlador antes de serializar la respuesta.

---

## 11. Estrategia de pruebas

### 11.1 Pruebas unitarias — `WaitlistServiceTest` (patrón `BusinessTestSupport`)

Siguiendo el patrón de `FakeDb` sin conexión real:

| ID | Nombre | AC cubierto | Tipo de riesgo |
|---|---|---|---|
| PW-01 | `enlistValid_createsEntry` | AC-1.1 | R-U2 |
| PW-02 | `enlistInvalidInterval_rejects400` | AC-1.2 | R-U1 |
| PW-03 | `enlistUnknownEquipment_rejects404` | AC-1.3 | R-U1 |
| PW-04 | `enlistAvailableOperational_rejects409` | AC-1.4 | R-U2 |
| PW-05 | `enlistAvailableMaintenanceAllowed` | AC-1.5 | R-U2 |
| PW-06 | `enlistDuplicate_rejects409` | AC-1.6 | R-U2 |
| PW-07 | `enlistOverLimit_rejects409` | AC-1.7, AC-9.5 | R-U1 |
| PW-08 | `cancelOwnEntry_setsCANCELADA` | AC-4.1, AC-4.4 | R-U3 |
| PW-09 | `cancelOtherEntry_rejects403` | AC-4.2 | R-U3 |
| PW-10 | `cancelAlreadyCancelled_rejects409` | AC-4.3 | R-U3 |
| PW-11 | `cancelByAdmin_setsCANCELADA_withBy` | AC-5.1 | R-U3 |
| PW-12 | `cancelByAdmin_positionOne_triggersNotify` | AC-5.2 | R-U2 |
| PW-13 | `cancelByAdmin_alreadyCancelled_rejects409` | AC-5.3 | R-U3 |
| PW-14 | `convertValid_createsReservation` | AC-7.1, AC-7.2 | R-U3 |
| PW-15 | `convertCancelled_rejects409` | AC-7.5 | R-U3 |
| PW-16 | `convertExpiredInterval_rejects409` | AC-7.6, AC-9.3 | R-U1 |
| PW-17 | `convertIntervalFullyExpired_rejects409` | AC-7.6 (ends_at ≤ now) | R-U1 |
| PW-18 | `convertEquipmentMaintenance_rejects409` | AC-7.3, AC-9.4 | R-U2 |
| PW-19 | `convertOccupied_rejects409` | AC-7.3 | R-U2 |
| PW-20 | `markRead_setsReadAt` | AC-6.4 | R-U3 |
| PW-21 | `markReadAlready_rejects409` | AC-6.5 | R-U3 |
| PW-22 | `markReadNotFound_rejects404` | AC-6.7 | R-U1 |
| PW-23 | `markReadOtherUser_rejects403` | AC-6.7 | R-U3 |
| PW-24 | `positionCalculation_fifoOrder` | AC-2.2, AC-9.1 | R-U2 |
| PW-25 | `positionNull_forCancelledEntry` | AC-2.2 | R-U1 |
| PW-26 | `checkAndNotify_createsNotification` | AC-6.1, AC-6.2 | R-U2 |
| PW-27 | `checkAndNotify_noDuplicate_whenUnread` | AC-6.6 | R-U2 |
| PW-28 | `checkAndNotify_noNotif_whenOccupied` | AC-6.1 | R-U2 |

**Total mínimo: 28 pruebas unitarias.** Con la misma estructura de `FakeDb` del sistema base.

### 11.2 Pruebas de integración SQL — `WaitlistSqlTest` (patrón `AvailabilitySqlTest`)

H2 en memoria, schema.sql completo:

| ID | Verificación | AC cubierto |
|---|---|---|
| SQL-W01 | Inscripción con Ocupación bloqueante → entrada ACTIVA | AC-1.1 |
| SQL-W02 | Superposición parcial de intervalos → `waitlist_count` correcto | AC-8.1 |
| SQL-W03 | Intervalos contiguos no cuentan como solapados en `waitlist_count` | AC-8.1, Superposición |
| SQL-W04 | Posición FIFO: orden por `created_at ASC, id ASC` | AC-2.2 |
| SQL-W05 | No-duplicado de notificación para misma `waitlist_entry_id` | AC-6.6 |
| SQL-W06 | `has_waitlist = true` cuando `available=false AND waitlist_count>0` | AC-8.3 |
| SQL-W07 | Cancelación de entrada → posición de siguientes recalculada correctamente | AC-4.4 |
| SQL-W08 | Conversión → `reservation_id` en `waitlist_entry`, estado CONVERTIDA | AC-7.2 |

### 11.3 Pruebas de aceptación (Selenium / G09)

| ID | Flujo | AC cubierto |
|---|---|---|
| SE-W01 | Estudiante consulta catálogo con intervalo → ve `waitlist_count` y botón "Unirse" | AC-8.1, AC-8.3 |
| SE-W02 | Estudiante se inscribe en lista → aparece en "Mi lista de espera" con posición 1 | AC-1.1, AC-2.1 |
| SE-W03 | Encargado cancela reserva → Estudiante ve notificación en Alertas | AC-6.1, AC-6.3, AC-11.1 |
| SE-W04 | Estudiante marca notificación como leída → desaparece de Alertas | AC-6.4 |
| SE-W05 | Encargado convierte entrada → Reserva PENDIENTE aparece en Gestión | AC-7.1, AC-7.2 |
| SE-W06 | Encargado cancela entrada posición 1 → siguiente estudiante recibe notificación | AC-5.2 |

### 11.4 Cobertura esperada

| Componente | Cobertura objetivo | Base |
|---|---|---|
| `LabService` (existente) | ≥ 80% (sin degradación) | 98,61% en G07 — PW-xx no tocan LabService directamente |
| `WaitlistService` (nuevo) | ≥ 80% | 28 pruebas unitarias + 8 SQL cubren todos los caminos relevantes |
| `WaitlistController` (nuevo) | ≥ 80% | Cubierto por pruebas de aceptación Selenium |

---

## 12. Manejo de errores

| Situación | Código | Mensaje | Componente |
|---|---|---|---|
| Equipo no encontrado | 404 | "Registro no encontrado." | `WaitlistService` usando patrón `one()` |
| Intervalo inválido | 400 | "El fin debe ser posterior al inicio." | `LabService.interval()` |
| Inicio en el pasado | 400 | "El inicio debe estar en el futuro." | `WaitlistService` |
| Equipo disponible (OPERATIVO) | 409 | "El equipo ya está disponible para ese intervalo." | `WaitlistService` |
| Inscripción duplicada activa | 409 | "Ya tienes una inscripción activa para este equipo e intervalo." | `WaitlistService` |
| Límite de 5 entradas activas | 409 | "Has alcanzado el límite de 5 entradas activas en la lista de espera." | `WaitlistService` |
| Entrada no activa (cancelar/convertir) | 409 | "La entrada ya no está activa." | `WaitlistService` |
| Intervalo vencido (conversión) | 409 | "El intervalo solicitado ya comenzó o ha vencido." | `WaitlistService` |
| Equipo en mantenimiento (conversión) | 409 | "El equipo requiere mantenimiento." | `WaitlistService` |
| Equipo ocupado (conversión) | 409 | "El equipo ya está reservado en ese horario o tiene una devolución pendiente." | Delegado a `LabService.reserve()` |
| Notificación no encontrada | 404 | "Registro no encontrado." | `WaitlistService` |
| Notificación de otro usuario | 403 | Lanzado por Spring Security / verificación en servicio | `WaitlistService` |
| Notificación ya leída | 409 | "La notificación ya fue leída." | `WaitlistService` |
| Sin sesión | 401 | (gestionado por Spring Security) | `SecurityConfig` |
| Rol insuficiente | 403 | (gestionado por Spring Security) | `SecurityConfig` |

El `@ExceptionHandler` existente en `ApiController` captura `ResponseStatusException` y devuelve `{"message": "…"}`. `WaitlistController` hereda este handler o define el suyo propio con la misma estructura.

---

## 13. Correctness properties

Las siguientes propiedades, verificables con pruebas unitarias o de integración, garantizan la corrección del módulo:

**P-1 — Monotonicidad de posición FIFO**  
Para cualquier conjunto de entradas ACTIVA de un mismo grupo, la posición calculada de la entrada con `created_at` más antiguo (menor `id` en empate) siempre es 1.  
_**Validates: AC-2.2, AC-9.1**_

**P-2 — Atomicidad notificación-transición**  
Si la transacción que actualiza una Reserva o el estado de un equipo hace rollback, no existe ninguna `waitlist_notification` creada en esa llamada.  
_**Validates: AC-6.2**_

**P-3 — Idempotencia de no-duplicado**  
Invocar `checkAndNotify()` N veces para el mismo equipo e intervalo cuando ya existe una notificación no leída para la misma `waitlist_entry_id` produce exactamente 0 registros adicionales en `waitlist_notification`.  
_**Validates: AC-6.6**_

**P-4 — Invariante de límite activo**  
En cualquier estado válido de la base de datos, ningún `username` tiene más de 5 registros en `waitlist_entry` con `status = 'ACTIVA'`.  
_**Validates: AC-1.7, AC-9.5**_

**P-5 — Preservación del carácter de solo lectura de `alerts()`**  
Invocar `PlanningService.alerts(username)` no produce ningún `INSERT` ni `UPDATE` en ninguna tabla.  
_**Validates: AC-11.3**_

**Nota sobre property-based testing:** para P-1 (invariante de orden FIFO) y P-4 (invariante de límite), las propiedades son adecuadas para pruebas orientadas a ejemplos con múltiples datasets en `WaitlistSqlTest`. El patrón de doble JDBC existente no favorece un framework PBT; se prefiere cobertura por tabla de verdad exhaustiva (hasta 5 entradas, múltiples órdenes de `created_at`).

---

## 14. Niveles 2 y 3 del marco de Rosa et al. (2026)

### 14.1 Nivel 2 — Diagrama de dependencias de componentes

```mermaid
graph LR
    subgraph NEW["Nuevos componentes"]
        WC["WaitlistController"]
        WS["WaitlistService"]
    end
    subgraph EXISTING["Componentes existentes (modificados mínimamente)"]
        AC["ApiController\n(sin cambios)"]
        LS["LabService\n(+@Lazy WS + hooks)"]
        PS["PlanningService\n(+WS inyectado + alerts ext.)"]
    end
    subgraph INFRA["Infraestructura"]
        DB["H2 / JdbcTemplate"]
        SC["SecurityConfig\n(sin cambios)"]
    end

    WC -->|"delega"| WS
    WS -->|"reserve(), equipment()\n(métodos públicos)"| LS
    WS -->|"JdbcTemplate directo\n(waitlist_entry,\nwaitlist_notification)"| DB
    LS -->|"@Lazy checkAndNotify()"| WS
    PS -->|"@Lazy checkAndNotify()"| WS
    PS -->|"alerts() ext.\n(SQL waitlist_notif)"| DB
    LS -->|"JdbcTemplate"| DB
    SC -.->|"protege"| WC
    SC -.->|"protege"| AC
```

### 14.2 Nivel 3 — Matriz de trazabilidad

| Req | AC(s) | Componente | Método | Prueba(s) |
|---|---|---|---|---|
| R1 | AC-1.1 | `WaitlistService` | `enlist()` | PW-01, SQL-W01 |
| R1 | AC-1.2 | `WaitlistService` | `enlist()` | PW-02 |
| R1 | AC-1.3 | `WaitlistService` | `enlist()` | PW-03 |
| R1 | AC-1.4 | `WaitlistService` | `enlist()` | PW-04 |
| R1 | AC-1.5 | `WaitlistService` | `enlist()` | PW-05 |
| R1 | AC-1.6 | `WaitlistService` | `enlist()` | PW-06 |
| R1 | AC-1.7 | `WaitlistService` | `enlist()` | PW-07 |
| R2 | AC-2.1 | `WaitlistService`, `WaitlistController` | `listOwn()` | PW-24 |
| R2 | AC-2.2 | `WaitlistService` | `position()` SQL | PW-24, PW-25, SQL-W04 |
| R2 | AC-2.3 | `WaitlistService` | `listOwn()` | PW-05 (equipo en MANT.) |
| R2 | AC-2.4 | `WaitlistController` | `GET /api/waitlist/entries` | SE-W02 |
| R3 | AC-3.1 | `WaitlistService`, `WaitlistController` | `listAll()` | SE-W05 |
| R3 | AC-3.2 | `SecurityConfig` | `/api/admin/**` rule | SE-W05 |
| R3 | AC-3.3 | `WaitlistService` | SQL `ORDER BY code, created_at, id` | SQL-W04 |
| R4 | AC-4.1 | `WaitlistService` | `cancelByStudent()` | PW-08 |
| R4 | AC-4.2 | `WaitlistService` | `cancelByStudent()` | PW-09 |
| R4 | AC-4.3 | `WaitlistService` | `cancelByStudent()` | PW-10 |
| R4 | AC-4.4 | `WaitlistService` | `position()` recalculo | SQL-W07 |
| R5 | AC-5.1 | `WaitlistService` | `cancelByAdmin()` | PW-11 |
| R5 | AC-5.2 | `WaitlistService` | `cancelByAdmin()` → `checkAndNotify()` | PW-12, SE-W06 |
| R5 | AC-5.3 | `WaitlistService` | `cancelByAdmin()` | PW-13 |
| R5 | AC-5.4 | `SecurityConfig` | `/api/admin/**` rule | Verificación de rol |
| R6 | AC-6.1 | `WaitlistService` | `checkAndNotify()`, `checkAndNotifyGroup()` | PW-26, PW-28 |
| R6 | AC-6.2 | `LabService` (`@Transactional`) | `transition()` + hook | PW-26, P-2 |
| R6 | AC-6.3 | `WaitlistService` | `buildMessage()` | PW-26 |
| R6 | AC-6.4 | `WaitlistService` | `markRead()` | PW-20, SE-W04 |
| R6 | AC-6.5 | `WaitlistService` | `markRead()` | PW-21 |
| R6 | AC-6.6 | `WaitlistService` | `checkAndNotifyGroup()` | PW-27, SQL-W05 |
| R6 | AC-6.7 | `WaitlistService` | `markRead()` | PW-22, PW-23 |
| R7 | AC-7.1 | `WaitlistService`, `LabService` | `convert()` → `lab.reserve()` | PW-14, SQL-W08 |
| R7 | AC-7.2 | `WaitlistService` | `convert()` | PW-14, SQL-W08 |
| R7 | AC-7.3 | `WaitlistService` | `convert()` | PW-18, PW-19 |
| R7 | AC-7.4 | `WaitlistService` → `LabService.reserve()` | `convert()` | PW-14, D-01 |
| R7 | AC-7.5 | `WaitlistService` | `convert()` | PW-15 |
| R7 | AC-7.6 | `WaitlistService` | `convert()` | PW-16, PW-17 |
| R7 | AC-7.7 | `SecurityConfig` | `/api/admin/**` rule | SE-W05 |
| R8 | AC-8.1 | `LabService.equipment()` | SQL `waitlist_count` subquery | SQL-W02, SQL-W03 |
| R8 | AC-8.2 | `LabService.equipment()` | SQL (solo COUNT) | SQL-W02 |
| R8 | AC-8.3 | `WaitlistController` / `LabService` | `has_waitlist` campo | SE-W01, SQL-W06 |
| R9 | AC-9.1 | `WaitlistService` | `enlist()` lock equipo | PW-01, D-05 |
| R9 | AC-9.2 | `WaitlistService` | `enlist()` post-lock check | PW-04 |
| R9 | AC-9.3 | `WaitlistService` | `convert()` | PW-16 |
| R9 | AC-9.4 | `WaitlistService` | `convert()` | PW-18 |
| R9 | AC-9.5 | `WaitlistService` | `enlist()` | PW-07 |
| R10 | AC-10.1–10.5 | `schema.sql` | DDL `IF NOT EXISTS` | SQL-W01…SQL-W08 (usan schema) |
| R11 | AC-11.1 | `PlanningService` | `alerts()` extensión | SE-W03 |
| R11 | AC-11.2 | `PlanningService` | SQL `WHERE read_at IS NULL` | Inspección SQL |
| R11 | AC-11.3 | `PlanningService` | `alerts()` (solo lectura) | P-5 |
| R12 | AC-12.1 | `WaitlistService`, índices | Tiempo respuesta | Benchmark manual |
| R12 | AC-12.2 | JaCoCo | Cobertura `WaitlistService` | `mvn test` + jacoco report |
| R12 | AC-12.3 | `SecurityConfig` | `anyRequest().authenticated()` | PW-22 (401 indirecto) |
| R12 | AC-12.4 | `WaitlistService` | `audit()` calls | PW-08, PW-11, PW-14 |
| R12 | AC-12.5 | — | Degradación `/api/reservations` | Benchmark G08 baseline |
| R12 | AC-12.6 | `WaitlistService` | Solo métodos públicos LabService | Revisión de código |
