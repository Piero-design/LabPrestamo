# Lista de espera y disponibilidad de equipos
**LabPréstamo Plus · Fase II de SDD · Planificar · Pendiente de aprobación**

La [especificación actualizada](requirements.md) incorpora H-01 a H-03. El [registro de coevolución](evidencias-sdd/fase-II-nivel4.md) conserva la línea base y explica los 60 criterios de los 12 requisitos.

## 1. Arquitectura y responsabilidades

La interfaz estática usa la sesión de Spring Security y consume JSON. Los controladores validan la forma de la petición y obtienen el actor de la sesión. Los servicios delimitan las transacciones y comparten el mismo origen de datos H2 mediante JdbcTemplate.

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

## 2. Modelo de datos y consultas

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

## 3. Contrato REST y seguridad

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

## 4. Transacciones e integración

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

## 5. Verificación prevista

La [matriz de nivel 3](evidencias-sdd/fase-II-nivel3.md) vincula cada criterio con un componente y una prueba observable. Son pruebas propuestas, pendientes de ejecución.

- **Dominio y persistencia.** Usar reloj controlado para límites temporales y H2 real para claves, restricciones, consultas y rollback. Forzar fallos tras insertar la reserva y al escribir un aviso. Comprobar desde otra conexión que no quedan cambios parciales.
- **Concurrencia.** Usar dos transacciones independientes sincronizadas con barreras. Competir por la quinta plaza en equipos diferentes, repetir un alta idéntica, enfrentar conversión con reserva directa, cancelación y otra conversión parcialmente superpuesta, haciendo llegar primero al solicitante de menor prioridad, y repetir la lectura. Verificar estados finales y número de filas tras ambos commits o reversiones.
- **HTTP e interfaz.** Probar con MockMvc sesiones de ambos roles, anónimo y CSRF. Recorrer en navegador la primera alta, liberación, lectura, conversión y actualización de las dos vistas.
- **Regresión.** Ejecutar la suite existente y JaCoCo. Medir en el entorno local del README con H2 en archivo, un usuario, calentamiento y 30 consultas por vista con 1 000 entradas. Registrar tiempos individuales y máximo. Comparar reservas con G08 bajo carga equivalente o aplicar el umbral alternativo de AC-12.5. Conservar datos y condiciones de cada medición.

La aprobación de este diseño queda pendiente. No se han definido tareas de implementación.
