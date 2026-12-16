# Nivel 2 — Dependencias entre Requisitos (v2 — post-corrección)

**Marco:** Rosa et al. (2026) — Cinco Niveles de Visualización SDD  
**Documento analizado:** `requirements.md` v0.3.0 (revisado)  
**Versión anterior archivada:** `v1-draft/nivel2-dependencias-v1.md`  
**Fecha de análisis:** 2026-12-16  

---

## 1. Cambios en la topología de dependencias respecto a v1

| Cambio | Descripción |
|---|---|
| **Nuevo nodo R1→R6 vía MANTENIMIENTO** | AC-1.5 añade un camino de inscripción cuando el equipo está en MANTENIMIENTO; R6 ahora debe escuchar también el evento `OPERATIVO` del equipo, creando una nueva arista `equipment state change → R6`. |
| **Conflicto R5→R6 resuelto** | El conflicto `R5 -.-> R6` de v1 (AC-5.1 sin definir) se convirtió en dependencia explícita: AC-5.2 define que R5 llama la misma lógica de R6 al cancelar posición 1. La arista punteada de conflicto se convierte en arista sólida `extends`. |
| **Nuevo nodo AC-6.7** | R6 incorpora un AC de error de acceso (404/403), sin impacto en dependencias externas. |
| **AC-7.6 independiente** | La condición de tiempo que era AC-9.3 se convirtió en AC-7.6 dentro de R7, fortaleciendo la dependencia `R9 --policy--> R7` y haciendo explícita la dependencia `R7 --policy--> R9`. |
| **R5 ahora `extends` R6** | Antes solo había conflicto; ahora R5 consume activamente la lógica de notificación de R6. |
| **Nuevo índice notif en R10→R11** | AC-10.3 añade `idx_waitlist_notif_user` que R11 usa; formaliza arista `R10 --precond--> R11`. |

---

## 2. Inventario de dependencias v2

### 2.1 Dependencias entre requisitos nuevos (RF-LE)

| Origen | Tipo | Destino | AC fuente | Justificación |
|---|---|---|---|---|
| R1 | `precond` | R10 | AC-1.1, AC-10.1 | Tabla `waitlist_entry` debe existir. |
| R2 | `data` | R1 | AC-2.1 | Consulta entradas creadas por R1. |
| R2 | `data` | R10 | AC-2.2 | Lee de `waitlist_entry`. |
| R3 | `extends` | R2 | AC-3.1 | Vista global con mismos campos + `student_name`. |
| R3 | `policy` | R12 | AC-3.2, AC-12.3 | Restricción de rol. |
| R4 | `data` | R1 | AC-4.1 | Opera sobre entradas de R1. |
| R4 | `data` | R10 | AC-4.1 | Escribe `cancelled_at`. |
| R4 | `policy` | R12 | AC-4.1, AC-12.4 | Auditoría. |
| R5 | `extends` | R4 | AC-5.1 | Mismo mecanismo + `cancelled_by`. |
| R5 | `extends` | R6 | AC-5.2 | Cancelar posición 1 dispara lógica de notificación de R6. |
| R5 | `policy` | R12 | AC-5.1, AC-12.4 | Auditoría y restricción de rol. |
| R6 | `precond` | R10 | AC-6.1, AC-10.2 | Tabla `waitlist_notification` debe existir. |
| R6 | `data` | R1 | AC-6.1 | Evalúa entradas ACTIVA de R1. |
| R6 | `data` | R2 | AC-6.1 | Usa cálculo de posición FIFO de R2 para identificar Estudiante elegible. |
| R7 | `precond` | R1 | AC-7.1 | Convierte entradas creadas por R1. |
| R7 | `data` | R10 | AC-7.2 | Escribe `converted_at`, `reservation_id`. |
| R7 | `policy` | R9 | AC-7.4, AC-9.3, AC-9.4 | Concurrencia, tiempo y estado de equipo gobiernan conversión. |
| R7 | `policy` | R12 | AC-7.7, AC-12.4, AC-12.6 | Auditoría, restricción de rol, integración limpia. |
| R8 | `data` | R1 | AC-8.1 | Calcula `waitlist_count` a partir de entradas ACTIVA. |
| R8 | `data` | R10 | AC-8.1 | Lee de `waitlist_entry` usando índice de R10. |
| R9 | `policy` | R1 | AC-9.1, AC-9.2 | Lock y límite de 5 gobiernan inscripción. |
| R9 | `policy` | R7 | AC-9.3, AC-9.4 | Tiempo y estado de equipo gobiernan conversión. |
| R10 | `precond` | R11 | AC-10.3, AC-11.2 | Índice `idx_waitlist_notif_user` requerido por R11. |
| R11 | `extends` | R6 | AC-11.1 | Integra notificaciones de R6 en canal de alertas. |
| R11 | `precond` | R6 | AC-11.1 | Solo muestra notificaciones si R6 las crea. |
| R12 | `policy` | R1–R11 | Todos | Autenticación, auditoría y rendimiento transversales. |

### 2.2 Dependencias hacia el sistema base (RF existentes)

| Requisito nuevo | Tipo | RF base | AC fuente | Justificación |
|---|---|---|---|---|
| R1 | `traces` | RF-05 | AC-1.1, AC-9.2 | Ocupación bloqueante definida por RF-05. |
| R1 | `traces` | RF-04 | AC-1.4, AC-8.1 | Lógica de disponibilidad alineada con RF-04. |
| R6 | `extends` | RF-05 | AC-6.1, AC-6.2 | Disparo transaccional en `LabService.transition`. |
| R6 | `extends` | `equipment state` | AC-6.1 | Nuevo disparador: cambio de estado MANTENIMIENTO→OPERATIVO. |
| R7 | `traces` | RF-05 | AC-7.1, AC-7.4 | Crea Reserva PENDIENTE con mismas reglas. |
| R7 | `policy` | RF-07 | AC-7.1 | Reserva creada entra al flujo de aprobación. |
| R8 | `extends` | RF-04 | AC-8.1, AC-8.3 | Agrega `waitlist_count` y `has_waitlist` a respuesta existente. |
| R11 | `extends` | `PlanningService.alerts()` | AC-11.1–11.3 | Extiende `alerts()` sin modificar tipos existentes. |
| R12 | `traces` | G07 | AC-12.2 | Umbral de cobertura JaCoCo. |
| R12 | `traces` | G08 | AC-12.5 | Línea base de rendimiento con fallback. |

---

## 3. Grafo de dependencias v2

```mermaid
flowchart TD
    subgraph BASE ["Sistema Base (existente)"]
        RF04["RF-04\nDisponibilidad"]
        RF05["RF-05\nReserva / transition()"]
        RF07["RF-07\nAprobación"]
        ALERTS["PlanningService\n.alerts()"]
        EQSTATE["equipment\nstate change\n(MANTENIMIENTO→OPERATIVO)"]
        G07["G07\nCobertura ≥80%"]
        G08["G08\nRendimiento baseline"]
    end

    subgraph INFRA ["Infraestructura (R10 + R12)"]
        R10["R10\nEsquema DDL\nwaitlist_entry\nwaitlist_notification\n+ índice notif"]
        R12["R12\nNo Funcionales\nAut · Auditoría · Perf"]
    end

    subgraph CORE ["Flujo Principal"]
        R9["R9\nConcurrencia\ny Reglas"]
        R1["R1\nInscripción\n(+ caso MANTENIMIENTO AC-1.5)"]
        R6["R6\nNotificaciones\n✅ Resuelto"]
        R7["R7\nConversión\nasistida Encargado\n✅ Resuelto"]
    end

    subgraph CONSULTA ["Consulta y Gestión"]
        R2["R2\nConsulta propia\n✅"]
        R3["R3\nConsulta encargado\n✅"]
        R4["R4\nCancelación\nestudiante\n✅"]
        R5["R5\nCancelación\nencargado\n✅ Resuelto"]
        R8["R8\nVisibilidad\nwaitlist_count\n✅"]
    end

    subgraph INTEG ["Integración con alertas"]
        R11["R11\nAlertas integradas\n✅"]
    end

    %% Precondiciones de esquema
    R10 -->|"precond\n(tablas + índices)"| R1
    R10 -->|"precond"| R2
    R10 -->|"precond"| R4
    R10 -->|"precond"| R6
    R10 -->|"precond"| R8
    R10 -->|"precond\nidx_notif"| R11

    %% Cadena de datos principales
    R1 -->|"data"| R2
    R1 -->|"data"| R4
    R1 -->|"data"| R5
    R1 -->|"data"| R6
    R1 -->|"data"| R7
    R1 -->|"data"| R8

    %% Extensiones
    R3 -->|"extends\n(vista global)"| R2
    R5 -->|"extends\n(+ cancelled_by)"| R4
    R5 -->|"extends\n(AC-5.2: notifica pos 2)"| R6
    R11 -->|"extends\n(canal alertas)"| R6

    %% Posición → Notificación → Conversión (ruta crítica)
    R2 -->|"data\n(posición FIFO)"| R6
    R6 -->|"precond\n(turno disponible)"| R7

    %% Concurrencia governa
    R9 -->|"policy\n(lock + límite 5)"| R1
    R9 -->|"policy\n(tiempo + estado)"| R7

    %% No funcionales transversales
    R12 -->|"policy\n(autenticación)"| R1
    R12 -->|"policy\n(auditoría)"| R4
    R12 -->|"policy\n(auditoría)"| R5
    R12 -->|"policy\n(auditoría + integración)"| R7

    %% Trazabilidad hacia sistema base
    R1 -->|"traces\n(Ocupación bloqueante)"| RF05
    R1 -->|"traces\n(consulta disponibilidad)"| RF04
    R6 -->|"extends\n(dispara en transition())"| RF05
    R6 -->|"extends\n(AC-1.5: nuevo disparador)"| EQSTATE
    R7 -->|"traces\n(crea Reserva PENDIENTE)"| RF05
    R7 -->|"policy\n(reserva pasa por)"| RF07
    R8 -->|"extends\n(waitlist_count, has_waitlist)"| RF04
    R11 -->|"extends\n(kind=LISTA_ESPERA)"| ALERTS
    R12 -->|"traces"| G07
    R12 -->|"traces"| G08

    %% Estilos
    classDef base fill:#e3f2fd,stroke:#1565c0,color:#0d1b2a
    classDef infra fill:#f3e5f5,stroke:#6a1b9a,color:#0d1b2a
    classDef resolved fill:#e8f5e9,stroke:#2e7d32,color:#0d1b2a
    classDef policy fill:#fff3e0,stroke:#bf360c,color:#0d1b2a

    class RF04,RF05,RF07,ALERTS,EQSTATE,G07,G08 base
    class R10,R12 infra
    class R1,R2,R3,R4,R5,R6,R7,R8,R11 resolved
    class R9 policy
```

---

## 4. Análisis de cadenas críticas v2

### Cadena 1 — Ruta crítica (sin cambios en estructura, con nuevos disparadores)

```
R10 → R1 → R6 → R7 → RF05(Reserva)
```

La cadena sigue siendo la de mayor riesgo. Ahora con los hallazgos resueltos está completamente especificada. El nuevo disparador `EQSTATE → R6` amplía la cobertura de R6 sin cambiar la cadena principal.

### Cadena 2 — Cancelación encargado con notificación (nueva en v2)

```
R5(AC-5.2) → R6 → Estudiante elegible en posición 2
```

Antes era un conflicto no resuelto. Ahora es una extensión explícita con la misma lógica de R6.

### Cadena 3 — Disponibilidad enriquecida

```
R10 → R1 → R8 → RF04
```

Sin cambios estructurales. `has_waitlist` añade campo adicional verificable.

### Cadena 4 — Alertas integradas

```
R10(idx) → R6 → R11 → PlanningService.alerts()
```

El índice `idx_waitlist_notif_user` formaliza la dependencia R10→R11.

---

## 5. Requisitos bloqueantes para el avance a diseño

| Requisito | Estado v1 | Estado v2 |
|---|---|---|
| R6 | ❌ Bloqueado (2 altas) | ✅ Desbloqueado |
| R7 | ❌ Bloqueado (2 altas) | ✅ Desbloqueado |
| R5 | ❌ Conflicto no resuelto | ✅ Resuelto (AC-5.2) |

**No quedan requisitos bloqueantes. Todos los requisitos están listos para avanzar al diseño.**

---

## 6. Matriz de impacto de cambio v2

| Requisito modificado | Impacto directo | Impacto en diseño |
|---|---|---|
| R1 (lógica de inscripción) | R2, R4, R5, R6, R7, R8, R9 | Esquema de `WaitlistService`, endpoints, transacciones |
| R6 (modelo de notificación) | R7, R11, R5 | `WaitlistService.notifyOnRelease()`, integración con `PlanningService` y `LabService.transition` |
| R10 (DDL) | Todos los que leen/escriben | `schema.sql`, todos los `JdbcTemplate` queries del módulo |
| RF-05 (cambio en `transition`) | R6 (disparo transaccional), R7 (creación de reserva) | `LabService.transition` debe invocar gancho de notificación de `WaitlistService` |
| Equipment state change | R6 (nuevo disparador MANTENIMIENTO→OPERATIVO) | `LabService.saveEquipment` o `PlanningService.saveEquipment` debe invocar gancho de R6 |
