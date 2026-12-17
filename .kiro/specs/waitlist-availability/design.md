# Lista de espera y disponibilidad de equipos
**LabPréstamo Plus · Fase II de SDD · Planificar · Pendiente de aprobación**

La [especificación actualizada](requirements.md) incorpora H-01 a H-03. El [registro de coevolución](evidencias-sdd/fase-II-nivel4.md) conserva la línea base y explica los 60 criterios de los 12 requisitos.

## Overview

La lista de espera extiende el sistema con alta, consulta y conversión de solicitudes sin modificar la reserva directa. Conserva la arquitectura por capas y el modelo de transacción existente.

**Decisiones clave:**

- **D-01:** Evaluar la condición de turno justo antes de la conversión asistida bajo bloqueo del equipo, impidiendo que una reserva directa se adelante a quien ya tenía prioridad.
- **D-02:** Usar un único origen H2 con transacciones READ_COMMITTED y bloqueo fila a fila para serializar operaciones concurrentes en el mismo equipo o estudiante, coordinando avisos con cambios del catálogo en la misma transacción para garantizar consistencia y rollback completo.
- **D-03:** Separar WaitlistNotifier para evitar la dependencia circular del borrador entre WaitlistService y LabService, permitiendo que el primero solo consuma la API pública de disponibilidad de RF-05 y que el segundo llame al notificador tras cambios de estado.
- **D-04:** Mantener el límite global en la validación de alta, no en las reglas de Spring Security, delegando a las políticas de negocio y conservando el diseño del control de acceso actual.
- **D-05:** Comparar entradas por fecha de creación del servidor y desempatar por id, obteniendo el turno mediante una consulta de conjunto que enfrenta cada candidata con todas las anteriores superpuestas del mismo equipo en lugar de múltiples lecturas secuenciales.
- **D-06:** Reutilizar el filtro de ocupación de RF-05 (AvailabilityPolicy) para decidir elegibilidad y autorizar conversión, manteniendo una única lógica de disponibilidad pública.
- **D-07:** Anexar avisos en PlanningService.alerts con un tipo de alerta nuevo, sin duplicar el controlador y conservando el flujo previo de incidencias.

## Architecture

La interfaz estática usa la sesión de Spring Security y consume JSON. Los controladores validan la forma de la petición y obtienen el actor de la sesión. Los servicios delimitan las transacciones y comparten el mismo origen de datos H2 mediante JdbcTemplate.

**Responsabilidades por componente:**

| Componente | Responsabilidad |
|---|---|
| WaitlistController | Rutas propias y administrativas, DTO y códigos HTTP |
| WaitlistService | Alta, consultas, cancelación, conversión, lectura y auditoría de entradas |
| LabService | Autoridad pública de RF-05, reservas, catálogo y cambios de disponibilidad |
| AvailabilityPolicy | Consulta JDBC común de ocupación extraída de RF-05, compartida por LabService y el notificador |
| WaitlistNotifier | Selección FIFO y escritura síncrona de avisos dentro de la transacción llamante |
| WaitlistQueries | Proyecciones de entradas, competidores directos, conteos y alertas |
| PlanningService | Conserva la delegación de guardado a LabService y añade avisos al final de alerts |

Separar el notificador evita la dependencia circular del borrador. LabService nunca necesita invocar WaitlistService. Los [diagramas de dependencias de nivel 2](evidencias-sdd/fase-II-nivel2.md) muestran los consumidores de cada regla y los puntos de integración.

## Components and Interfaces

### WaitlistController

Expone las rutas propias y administrativas con validación de DTO y códigos HTTP apropiados. Obtiene el usuario actual de Spring Security y delega la lógica de negocio a WaitlistService.

**Rutas de estudiante:**
- `POST /api/waitlist/entries` → alta
- `GET /api/waitlist/entries` → historial propio
- `POST /api/waitlist/entries/{id}/cancel` → cancelación propia
- `POST /api/waitlist/notifications/{id}/read` → lectura de aviso

**Rutas administrativas (ENCARGADO):**
- `GET /api/admin/waitlist/entries` → historial global
- `POST /api/admin/waitlist/entries/{id}/cancel` → cancelación administrativa
- `POST /api/admin/waitlist/entries/{id}/convert` → conversión a reserva

### WaitlistService

Delimita transacciones y coordina alta, consultas, cancelación, conversión y auditoría:
- `enlist(username, equipmentId, start, end)` → valida, comprueba duplicado y límite, consulta disponibilidad en LabService y registra
- `findMyEntries(username)` → proyecta historial con turnos
- `cancelEntry(username, entryId, isSelfCancel)` → marca cancelación y reevalúa avisos si había prioridad
- `convertToReservation(username, entryId)` → revalida elegibilidad y turno, reserva mediante LabService y marca CONVERTIDA
- `findAllEntries()` → proyecta historial global
- `readNotification(username, notificationId)` → marca lectura

### WaitlistNotifier

Recibe una lista de candidatas dentro de la transacción activa. Para cada activa futura, consulta AvailabilityPolicy y compara con anteriores elegibles. Si tiene prioridad e inserta aviso solo cuando no existe otro sin leer para el mismo usuario y equipo. Falla ruidosamente si no hay transacción.

### AvailabilityPolicy

Proporciona la consulta JDBC común de ocupación (RF-05) extraída para ser compartida por LabService y el notificador. Evalúa equipos operativos, reservas bloqueantes y préstamos vencidos abiertos.

### WaitlistQueries

Proyecta entradas, competidores directos, conteos de agregación y avisos:
- `projectMyEntries(username)` → fila propia con posición
- `projectAllEntries()` → fila global con nombre de estudiante
- `countActiveCompetitors(equipmentId, start, end, createdAt, entryId)` → competidoras elegibles anteriores
- `findPendingNotifications(username)` → avisos sin leer
- `countActiveByEquipment(equipmentIds, start, end)` → agregación de ocupación para catálogo

### Integración con LabService y PlanningService

**LabService** conserva la lógica de RF-05 y expone:
- `checkAvailability(equipmentId, start, end)` → booleano público usado por WaitlistService
- `reserveAndReturnId(username, equipmentId, start, end, reason)` → creación delegada desde conversión con clave generada
- Tras devolución vencida o cambio de MANTENIMIENTO a OPERATIVO, invoca `WaitlistNotifier.evaluateAndNotify(candidates)`

**PlanningService** conserva su delegación a LabService y agrega avisos propios al resultado de `alerts` con tipo `LISTA_ESPERA`.

## Data Models

Los tipos, tamaños, claves, nulabilidad y restricciones normativas son los de AC-10.1 a AC-10.5. Ambas tablas tienen identidad BIGINT y fecha de creación del servidor. El esquema se amplía con creación condicional de tablas e índices, sin alterar las seis tablas existentes.

```mermaid
erDiagram
    APP_USER ||--o{ WAITLIST_ENTRY : solicita
    EQUIPMENT ||--o{ WAITLIST_ENTRY : agrupa
    RESERVATION o|--o| WAITLIST_ENTRY : origina_desde_entrada
    WAITLIST_ENTRY ||--o{ WAITLIST_NOTIFICATION : genera
    APP_USER ||--o{ WAITLIST_NOTIFICATION : recibe
    EQUIPMENT ||--o{ WAITLIST_NOTIFICATION : identifica
```

- `waitlist_entry` conserva `id`, `equipment_id`, `username`, `starts_at`, `ends_at`, `created_at` y `status`. El fin debe superar al inicio. Solo se permiten dos transiciones desde ACTIVA. CANCELADA registra `cancelled_at` y, para intervención administrativa, `cancelled_by`. CONVERTIDA registra `converted_at` y `reservation_id`. Ambas son terminales.
- `waitlist_notification` guarda `id`, `waitlist_entry_id`, `equipment_id`, `username`, copia de ambos extremos, `message`, `created_at` y `read_at` inicialmente nulo. Cada aviso conserva su intervalo. El nombre del equipo se obtiene en la misma consulta mediante equipment, sin volver a leer la entrada.
- `idx_waitlist_equipment` cubre equipo, estado, inicio y fin. `idx_waitlist_user` cubre usuario y estado. `idx_waitlist_notif_user` cubre usuario y fecha de lectura.

**Turno.** WaitlistQueries proyecta las activas del equipo y su elegibilidad en una lectura coherente usando el predicado común de AvailabilityPolicy. Comparar cada candidata con las anteriores por (created_at, id) del mismo equipo cuyo inicio sea menor que el fin de la candidata y cuyo fin supere su inicio. Para una candidata elegible contar solo anteriores elegibles. Para las demás activas contar todas las anteriores que se cruzan como referencia informativa. Sumar uno, unir al historial y filtrar al propietario al final. Terminales sin posición. La condición para avisar o convertir exige elegibilidad y cero competidoras elegibles anteriores.

Aplicar la comparación por pares en una consulta de conjunto, sin una consulta por entrada. Los filtros por evento limitan las candidatas, nunca el universo de competidoras. No agrupar por igualdad de extremos ni por cadenas transitivas. Por ejemplo, dos solicitudes de 09–10 y 10–11 pueden avanzar juntas frente a una posterior de 09:30–10:30. Si esta última es la más antigua elegible, ambas esperan. La igualdad de extremos sigue siendo necesaria para detectar duplicados del mismo estudiante (AC-1.6).

**Disponibilidad.** Para cada equipo contar activas con `starts_at < end` y `ends_at > start` en una agregación agrupada, completando ceros. Intervalos contiguos no se solapan. El conteo del catálogo incluye todas las activas superpuestas aunque aún no sean elegibles. RF-05 bloquea por PENDIENTE, APROBADA o PRESTADO superpuesto y también por préstamo vencido abierto aunque no se cruce. La cola no limita la reserva ordinaria. La conversión sí exige prioridad.

## Error Handling

Los errores de validación devuelven 400 con el mensaje literal del criterio. Los conflictos de negocio (duplicado, límite, estado terminal, falta de prioridad, ocupación bloqueante) devuelven 409. Las operaciones que requieren ser titular devuelven 403 cuando el username no coincide. Los recursos inexistentes devuelven 404.

**Mensajes específicos:**
- Duplicado activo: «Ya tienes una entrada activa para este equipo en este intervalo»
- Límite global: «Has alcanzado el límite de 5 entradas activas en la lista de espera»
- Intervalo vencido o iniciado en conversión: «El intervalo solicitado ya comenzó o ha vencido»
- Equipo en mantenimiento en conversión: «El equipo requiere mantenimiento»
- Ocupación RF-05 en conversión: «El equipo no está disponible en el intervalo solicitado»
- Falta de prioridad en conversión: «Otra entrada tiene prioridad para este intervalo»
- Estado terminal en cancelación o conversión: 409 sin mensaje adicional

Los fallos de escritura en auditoría o avisos propagan la excepción, revierten toda la transacción y devuelven 500. Spring Security resuelve sesión ausente como 401, rol indebido como 403.

## Testing Strategy

La [matriz de nivel 3](evidencias-sdd/fase-II-nivel3.md) vincula cada criterio con un componente y una prueba observable. Son pruebas propuestas, pendientes de ejecución.

**Pruebas unitarias (28):** Usar reloj controlado para límites temporales y H2 real para claves, restricciones, consultas y rollback. Forzar fallos tras insertar la reserva y al escribir un aviso. Comprobar desde otra conexión que no quedan cambios parciales.

**Pruebas de concurrencia (8 SQL):** Usar dos transacciones independientes sincronizadas con barreras. Competir por la quinta plaza en equipos diferentes, repetir un alta idéntica, enfrentar conversión con reserva directa, cancelación y otra conversión parcialmente superpuesta, haciendo llegar primero al solicitante de menor prioridad, y repetir la lectura. Verificar estados finales y número de filas tras ambos commits o reversiones.

**Pruebas de interfaz (6 Selenium):** Probar con MockMvc sesiones de ambos roles, anónimo y CSRF. Recorrer en navegador la primera alta, liberación, lectura, conversión y actualización de las dos vistas.

**Regresión:** Ejecutar la suite existente y JaCoCo. Medir en el entorno local del README con H2 en archivo, un usuario, calentamiento y 30 consultas por vista con 1 000 entradas. Registrar tiempos individuales y máximo. Comparar reservas con G08 bajo carga equivalente o aplicar el umbral alternativo de AC-12.5. Conservar datos y condiciones de cada medición.

## REST Contract and Security

Fechas locales ISO 8601 con la misma precisión en JSON y H2. Se propone devolver listas JSON en consultas, identificadores y estado en creaciones, y cuerpo vacío en 204.

| Método y ruta | Acceso | Resultado |
|---|---|---|
| POST /api/waitlist/entries | ESTUDIANTE | 201 con id y estado. Recibe equipment_id, starts_at y ends_at |
| GET /api/waitlist/entries | ESTUDIANTE | 200 historial propio por creación descendente, luego id descendente |
| POST /api/waitlist/entries/{id}/cancel | ESTUDIANTE titular | 204 |
| GET /api/admin/waitlist/entries | ENCARGADO | 200 historial global por code, created_at e id ascendentes |
| POST /api/admin/waitlist/entries/{id}/cancel | ENCARGADO | 204 |
| POST /api/admin/waitlist/entries/{id}/convert | ENCARGADO | 201 con id de entrada, estado y reservation_id |
| GET /api/equipment?start=…&end=… | Sesión válida | 200 con waitlist_count y has_waitlist |
| GET /api/alerts | Sesión válida | 200 con avisos propios anexados |
| POST /api/waitlist/notifications/{id}/read | ESTUDIANTE titular | 204 |

Cada fila propia incluye id, equipment_id, code, name, starts_at, ends_at, status, created_at y position. La global agrega username y student_name de app_user para distinguir ambos nombres. El catálogo solo expone agregados. `has_waitlist` equivale a equipo no disponible con conteo positivo. Para permitir la primera alta se propone mostrar «Unirse a la lista de espera» también cuando el equipo no está disponible y el conteo es cero, manteniendo el indicador falso.

Spring Security aplica la regla administrativa existente y una regla explícita de estudiante antes de la regla general. Mantener CSRF en POST. Para rutas protegidas, resolver sesión ausente como 401 incluso si falta el token, mediante tratamiento de acceso denegado que distinga anónimos. Con sesión, token inválido, rol indebido o titular distinto dan 403. Verificar titular antes del estado. Nunca aceptar actor o propietario en el cuerpo. Recurso inexistente da 404, formato o intervalo de alta inválido 400 y conflicto de negocio 409. Conservar los mensajes literales de los AC.

## Transactions and Integration

Usar transacciones Spring REQUIRED con aislamiento READ_COMMITTED, sin confirmaciones intermedias. El notificador exige una transacción activa. Los fallos de escritura se propagan y revierten toda la operación, incluida la auditoría. Cada alta, baja o conversión registra en audit_event la acción CREAR_LISTA_ESPERA, CANCELAR_LISTA_ESPERA o CONVERTIR_LISTA_ESPERA, entidad LISTA_ESPERA, id textual, actor real y detalle.

### Alta y límite global

```mermaid
sequenceDiagram
    actor E as Estudiante
    participant W as WaitlistService
    participant DB as H2
    participant L as LabService
    E->>W: Solicitar equipo e intervalo
    W->>DB: Bloquear app_user y luego equipment FOR UPDATE
    W->>W: Validar inicio futuro y fin posterior
    W->>DB: Comprobar duplicado activo y total global
    W->>L: Consultar ocupación RF-05 bajo bloqueo
    alt Duplicado, cinco activas o equipo operativo libre
        W-->>E: 409 sin alta
    else Ocupado o en mantenimiento con cupo
        W->>DB: Insertar ACTIVA y auditoría
        W-->>E: 201 tras confirmar
    end
```

El bloqueo del estudiante serializa altas en equipos distintos cuando quedan cuatro activas. El de equipo ordena a estudiantes distintos y protege la comprobación previa al alta. Asignar created_at con reloj del servidor tras la espera del bloqueo y desempatar por identidad. Una entrada terminal no impide reinscripción. Al llegar al límite devolver «Has alcanzado el límite de 5 entradas activas en la lista de espera».

### Liberación y cancelaciones

```mermaid
sequenceDiagram
    participant L as LabService
    participant DB as H2
    participant N as WaitlistNotifier
    participant P as AvailabilityPolicy
    L->>DB: Bloquear equipo y reserva, capturar vencimiento previo y aplicar cambio
    L->>N: Todas las activas si devolución vencida, si no las superpuestas
    loop Cada candidata afectada
        N->>P: Comprobar ocupación del intervalo completo
        opt Activa futura, equipo operativo y sin bloqueo
            N->>DB: Consultar anteriores elegibles superpuestas por fecha e id
            opt Sin competidora anterior
                N->>DB: Insertar solo si no hay aviso pendiente
            end
        end
    end
    N-->>L: Evaluación completa
    L->>DB: Confirmar cambio y avisos juntos
```

- En `LabService.transition` capturar bajo bloqueo si el préstamo estaba PRESTADO y su fin era anterior al instante de devolución. Tras DEVUELTO y cualquier cambio por daño, reevaluar todas las activas del equipo si estaba vencido. En devolución ordinaria, CANCELADA o RECHAZADA aplicar el filtro de solapamiento. Releer la ocupación resultante para cada intervalo completo, incluido cualquier otro préstamo vencido. Si falla un aviso, revertir también la devolución.
- En `updateMaintenance` y `LabService.saveEquipment` capturar el estado anterior bajo bloqueo del equipo. Al pasar de MANTENIMIENTO a OPERATIVO evaluar todas las entradas activas. PlanningService.saveEquipment delega en ese mismo punto, evitando un segundo disparo. Coordinar la comprobación de incidencias bajo el mismo bloqueo.
- Para cancelar o convertir, localizar primero el equipo sin bloquear la entrada, bloquear equipo y después releer la entrada FOR UPDATE. Rechazar terminales con 409. Antes de la baja administrativa determinar elegibilidad y prioridad. Si ambas se cumplen, tras la baja reevaluar todas las activas directamente superpuestas y avisar a quienes ganen prioridad según AC-5.2. La baja propia recalcula turnos en la siguiente consulta.
- Todas las altas de avisos pasan por el mismo bloqueo de equipo. Si falta sucesor o ya existe aviso sin leer, terminar normalmente. Una lectura permite otro aviso ante una liberación posterior.

### Conversión asistida

```mermaid
sequenceDiagram
    actor A as Encargado
    participant W as WaitlistService
    participant DB as H2
    participant L as LabService
    A->>W: Convertir entrada
    W->>DB: Bloquear equipo y entrada, releer
    W->>L: Consultar disponibilidad actual para entrada activa futura
    W->>DB: Revalidar prioridad si está disponible
    alt Terminal, iniciada, vencida o en mantenimiento
        W-->>A: 409 sin cambios
    else Ocupación RF-05 o competidora elegible anterior al revalidar bajo bloqueo
        W-->>A: 409 por ocupación o turno sin escrituras
    else Activa disponible con prioridad
        W->>L: Reservar para el titular con motivo fijo
        L->>L: Revalidar RF-05
        alt Ocupación bloqueante
            L-->>W: Conflicto
            W-->>A: 409 y reversión
        else Disponible
            L->>DB: Insertar PENDIENTE y obtener clave generada
            L-->>W: reservation_id
            W->>DB: Marcar CONVERTIDA y auditar al encargado
            W-->>A: 201 tras confirmar
        end
    end
```

El `reserve` actual devuelve void. Se propone conservar su contrato y exponer `reserveAndReturnId` en LabService. Ambas vías usan la misma operación interna de RF-05 con clave generada por JDBC. No buscar la última reserva por fecha o máximo id. Para el alta, LabService expone una consulta pública respaldada por AvailabilityPolicy. WaitlistService solo consume la API pública.

Con el equipo bloqueado, consultar disponibilidad actual mediante LabService. Si RF-05 detecta ocupación, devolver 409. WaitlistService consulta WaitlistQueries para revalidar prioridad con el mismo reloj y datos actuales justo antes de reservar. Si una anterior elegible compite, responder 409 sin identificar al otro estudiante y sin escribir. Un aviso leído o pendiente nunca concede prioridad. LabService vuelve a comprobar RF-05 al insertar. Mantener el bloqueo hasta confirmar reserva, enlace y auditoría.

Revalidar el reloj al insertar. Si el intervalo ya empezó, devolver 409 «El intervalo solicitado ya comenzó o ha vencido». Para mantenimiento devolver «El equipo requiere mantenimiento». El motivo es «Convertido desde lista de espera (entrada #[id])» sustituyendo [id] por la clave.

### Alertas y lectura

```mermaid
sequenceDiagram
    actor E as Estudiante
    participant P as PlanningService
    participant W as WaitlistService
    participant DB as H2
    E->>P: GET /api/alerts
    P->>DB: Consultar avisos propios con read_at nulo
    P-->>E: Alertas previas y luego LISTA_ESPERA
    E->>W: POST de lectura con id y CSRF
    W->>DB: Bloquear aviso y validar titular y lectura
    alt Existe, propio y pendiente
        W->>DB: Registrar read_at del servidor
        W-->>E: 204
    else Ausente, ajeno o leído
        W-->>E: 404, 403 o 409 respectivamente
    end
```

PlanningService.alerts conserva el orden previo y agrega en una sola consulta filtrada por username y read_at nulo los campos id, equipment_name, starts_at, ends_at, created_at, kind y message. El texto almacenado sigue AC-6.3, «El equipo [nombre del equipo] está disponible para el intervalo [starts_at]–[ends_at]. Es tu turno en la lista de espera.». GET nunca modifica el aviso.

---

La aprobación de este diseño queda pendiente. No se han definido tareas de implementación.
