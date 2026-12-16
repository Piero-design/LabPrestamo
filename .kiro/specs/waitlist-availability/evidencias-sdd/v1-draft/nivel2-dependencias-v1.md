# Nivel 2 — Dependencias entre Requisitos

**Marco:** Rosa et al. (2026) — Cinco Niveles de Visualización SDD  
**Documento analizado:** `requirements.md` v0.3.0-draft  
**Fecha de análisis:** 2026-12-16  

---

## 1. Tipos de dependencia identificados

| Tipo | Símbolo | Descripción |
|---|---|---|
| **Precondition** | `--precond-->` | El requisito destino debe existir o estar satisfecho para que el origen funcione |
| **Extension** | `--extends-->` | El origen extiende o especializa el comportamiento del destino |
| **Conflict** | `--conflict-->` | El origen introduce tensión o contradicción potencial con el destino |
| **Data** | `--data-->` | El origen consume o produce datos definidos por el destino |
| **Policy** | `--policy-->` | El origen está gobernado por las reglas del destino |
| **Traceability** | `--traces-->` | El origen es una nueva capacidad trazada a un RF del sistema base |

---

## 2. Inventario de dependencias

### 2.1 Dependencias entre requisitos nuevos (RF-LE)

| Origen | Tipo | Destino | Justificación |
|---|---|---|---|
| R1 (Inscripción) | `precond` | R10 (Esquema) | La tabla `waitlist_entry` debe existir antes de que se puedan crear entradas. |
| R2 (Consulta propia) | `data` | R1 (Inscripción) | La consulta devuelve entradas creadas por R1. Sin R1 no hay datos. |
| R2 (Consulta propia) | `data` | R10 (Esquema) | Lee de `waitlist_entry` definida en R10. |
| R3 (Consulta encargado) | `extends` | R2 (Consulta propia) | Mismos campos (AC-3.1 referencia AC-2.1); agrega vista global sin filtro de usuario. |
| R3 (Consulta encargado) | `policy` | R12 (No funcionales) | Restricción de rol (AC-3.2) gobernada por AC-12.3. |
| R4 (Cancelación estudiante) | `data` | R1 (Inscripción) | Opera sobre entradas creadas por R1. |
| R4 (Cancelación estudiante) | `data` | R10 (Esquema) | Escribe `cancelled_at` en `waitlist_entry`. |
| R4 (Cancelación estudiante) | `policy` | R12 (No funcionales) | Registra en `audit_event` según AC-12.4. |
| R5 (Cancelación encargado) | `extends` | R4 (Cancelación estudiante) | Mismo comportamiento de cancelación + `cancelled_by`. |
| R5 (Cancelación encargado) | `policy` | R12 (No funcionales) | Restricción de rol y auditoría (AC-12.3, AC-12.4). |
| R5 (Cancelación encargado) | `conflict` | R6 (Notificaciones) | Cancelar posición 1 podría (o no) disparar notificación — hallazgo AC-5.1. |
| R6 (Notificaciones) | `precond` | R10 (Esquema) | La tabla `waitlist_notification` debe existir antes de crear notificaciones. |
| R6 (Notificaciones) | `data` | R1 (Inscripción) | Evalúa entradas ACTIVA creadas por R1. |
| R6 (Notificaciones) | `data` | R2 (Consulta propia) | Usa el cálculo de posición de R2 para identificar al primer estudiante. |
| R7 (Conversión) | `precond` | R1 (Inscripción) | Solo convierte entradas creadas por R1. |
| R7 (Conversión) | `precond` | R6 (Notificaciones) | La conversión solo debería proceder sobre una entrada notificada (turno disponible). |
| R7 (Conversión) | `data` | R10 (Esquema) | Escribe `converted_at`, `reservation_id` en `waitlist_entry`. |
| R7 (Conversión) | `policy` | R9 (Concurrencia) | La atomicidad y el lock de R9 (AC-9.1, AC-9.4) gobiernan la conversión (AC-7.4). |
| R7 (Conversión) | `policy` | R12 (No funcionales) | Restricción de rol y auditoría. |
| R8 (Visibilidad) | `data` | R1 (Inscripción) | Calcula `waitlist_count` a partir de entradas ACTIVA de R1. |
| R8 (Visibilidad) | `data` | R10 (Esquema) | Lee de `waitlist_entry`. |
| R9 (Concurrencia) | `policy` | R1 (Inscripción) | Las reglas de AC-9.1 y AC-9.2 gobiernan el flujo de R1. |
| R9 (Concurrencia) | `policy` | R7 (Conversión) | AC-9.3 y AC-9.4 gobiernan las precondiciones de conversión. |
| R11 (Alertas) | `extends` | R6 (Notificaciones) | Integra las notificaciones de R6 en el canal de alertas existente. |
| R11 (Alertas) | `precond` | R6 (Notificaciones) | Solo puede mostrar notificaciones si R6 las crea. |
| R12 (No funcionales) | `policy` | R1–R11 (todos) | Los criterios de autenticación, auditoría y rendimiento aplican transversalmente. |

### 2.2 Dependencias hacia el sistema base (RF existentes)

| Requisito nuevo | Tipo | RF base | Justificación |
|---|---|---|---|
| R1 (Inscripción) | `traces` | RF-05 (Reserva) | La inscripción exige que el equipo tenga Ocupación bloqueante definida en RF-05. |
| R1 (Inscripción) | `traces` | RF-04 (Disponibilidad) | Usa la misma lógica de consulta de disponibilidad de RF-04. |
| R6 (Notificaciones) | `extends` | RF-05 (Reserva) | Se dispara cuando `LabService.transition` produce `CANCELADA`, `RECHAZADA` o `DEVUELTO`. |
| R7 (Conversión) | `traces` | RF-05 (Reserva) | Crea una Reserva `PENDIENTE` usando los mismos datos y reglas de RF-05. |
| R7 (Conversión) | `policy` | RF-07 (Aprobación) | La Reserva creada por conversión pasa por el flujo de aprobación normal de RF-07. |
| R8 (Visibilidad) | `extends` | RF-04 (Disponibilidad) | Agrega `waitlist_count` a la respuesta existente de `/api/equipment`. |
| R11 (Alertas) | `extends` | `PlanningService.alerts` | Extiende el método `alerts` en `PlanningService` sin modificar los tipos existentes. |
| R12 (No funcionales) | `traces` | G07 (Cobertura) | AC-12.2 traza al umbral de 80% definido en `pom.xml` y verificado en G07. |
| R12 (No funcionales) | `traces` | G08 (Rendimiento) | AC-12.5 traza a las líneas base de carga medidas en G08. |

---

## 3. Grafo de dependencias

```mermaid
flowchart TD
    subgraph "Sistema Base"
        RF04["RF-04\nDisponibilidad"]
        RF05["RF-05\nReserva"]
        RF07["RF-07\nAprobación"]
        ALERTS["PlanningService\n.alerts()"]
        G07["G07\nCobertura 80%"]
        G08["G08\nRendimiento"]
    end

    subgraph "Módulo Lista de Espera"
        R10["R10\nEsquema DDL\n(waitlist_entry,\nwaitlist_notification)"]
        R1["R1\nInscripción"]
        R9["R9\nConcurrencia\ny Reglas"]
        R2["R2\nConsulta\nPropia"]
        R3["R3\nConsulta\nEncargado"]
        R4["R4\nCancelación\nEstudiante"]
        R5["R5\nCancelación\nEncargado"]
        R6["R6\nNotificaciones"]
        R7["R7\nConversión"]
        R8["R8\nVisibilidad\nwaitlist_count"]
        R11["R11\nIntegración\nAlertas"]
        R12["R12\nNo Funcionales\n(transversal)"]
    end

    %% Dependencias de esquema (precond)
    R10 -->|precond| R1
    R10 -->|precond| R2
    R10 -->|precond| R4
    R10 -->|precond| R6
    R10 -->|precond| R8

    %% Cadena de datos principales
    R1 -->|data| R2
    R1 -->|data| R4
    R1 -->|data| R5
    R1 -->|data| R6
    R1 -->|data| R7
    R1 -->|data| R8

    %% Extensiones
    R3 -->|extends| R2
    R5 -->|extends| R4
    R11 -->|extends| R6

    %% Concurrencia governa inscripción y conversión
    R9 -->|policy| R1
    R9 -->|policy| R7

    %% Conversión depende de posición
    R6 -->|precond| R7
    R2 -->|data| R6

    %% No funcionales transversales
    R12 -->|policy| R1
    R12 -->|policy| R4
    R12 -->|policy| R5
    R12 -->|policy| R7

    %% Conflict detectado
    R5 -.->|conflict\nAC-5.1| R6

    %% Trazabilidad hacia sistema base
    R1 -->|traces| RF05
    R1 -->|traces| RF04
    R6 -->|extends| RF05
    R7 -->|traces| RF05
    R7 -->|policy| RF07
    R8 -->|extends| RF04
    R11 -->|extends| ALERTS
    R12 -->|traces| G07
    R12 -->|traces| G08

    %% Estilos
    classDef base fill:#e8f4f8,stroke:#2196F3,color:#000
    classDef new fill:#f3e8ff,stroke:#9C27B0,color:#000
    classDef critical fill:#fde8e8,stroke:#f44336,color:#000
    classDef policy fill:#fff8e1,stroke:#FF9800,color:#000

    class RF04,RF05,RF07,ALERTS,G07,G08 base
    class R10,R1,R2,R3,R4,R8 new
    class R6,R7 critical
    class R9,R12 policy
```

---

## 4. Análisis de cadenas críticas

### Cadena 1 — Inscripción → Notificación → Conversión (ruta crítica)

```
R10 → R1 → R6 → R7 → RF05(Reserva)
```

Esta es la cadena de mayor riesgo. Un fallo en cualquier eslabón interrumpe el valor principal del módulo. Los hallazgos de alta severidad en R6 (AC-6.1, AC-6.4) y R7 (AC-7.1, AC-7.4) bloquean el diseño de esta cadena.

### Cadena 2 — Disponibilidad enriquecida (impacto en RF-04)

```
R10 → R1 → R8 → RF04
```

Esta cadena modifica una respuesta existente (`/api/equipment`). El riesgo de regresión en RF-04 debe cubrirse con pruebas de no-regresión.

### Cadena 3 — Alertas integradas (extensión de PlanningService)

```
R6 → R11 → PlanningService.alerts()
```

Extensión del servicio más complejo del sistema. La dependencia condicional con AC-6.4 (modelo de lectura) bloquea el diseño de R11.

---

## 5. Requisitos bloqueantes para el avance a diseño

| Requisito | Bloqueo | Resolución requerida |
|---|---|---|
| R6 | AC-6.1 (alta), AC-6.4 (alta) | Aprobar correcciones antes de diseñar |
| R7 | AC-7.1 (alta), AC-7.4 (alta) | Aprobar correcciones antes de diseñar |
| R5 | AC-5.1 (alta, conflicto con R6) | Definir si cancelación de posición 1 dispara notificación |

---

## 6. Matriz de impacto de cambio

Si un requisito cambia, estos otros se ven afectados:

| Requisito modificado | Impacto directo | Impacto en diseño |
|---|---|---|
| R1 (lógica de inscripción) | R2, R4, R5, R6, R7, R8, R9 | Esquema de `WaitlistService`, endpoints, transacciones |
| R6 (modelo de notificación) | R7, R11 | `WaitlistService.notifyOnRelease()`, integración con `PlanningService` |
| R10 (DDL) | Todos los que leen/escriben | `schema.sql`, todos los `JdbcTemplate` queries del módulo |
| RF-05 (Reserva, cambio en `transition`) | R6 (disparo), R7 (creación de reserva) | `LabService.transition` debe llamar hook de notificación |
