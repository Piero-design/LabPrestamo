# Nivel 1 — Calidad de Especificaciones

**Marco:** Rosa et al. (2026) — Cinco Niveles de Visualización SDD  
**Documento analizado:** `requirements.md` v0.3.0-draft  
**Fecha de análisis:** 2026-12-16  
**Analista:** Revisión automatizada mediante Kiro + inspección manual del código fuente

---

## 1. Metodología

Se aplicaron cuatro dimensiones de calidad de especificaciones:

| Dimensión | Descripción |
|---|---|
| **Claridad** | Enunciados sin ambigüedad, con sujeto, verbo y resultado definidos |
| **Consistencia** | Ausencia de contradicciones internas y con el código base |
| **Completitud** | Cobertura de flujos normales, alternos y de error |
| **Verificabilidad** | Criterios medibles, con valores concretos y comportamiento observable |

Adicionalmente se buscaron los siguientes **spec smells** reconocidos en la literatura:

- **Ambiguous pronoun** — referencia pronominal sin antecedente claro  
- **Passive without actor** — acción sin sujeto responsable  
- **Vague quantifier** — términos como "rápidamente", "normalmente", sin valor numérico  
- **Compound requirement** — un AC que especifica dos comportamientos distintos  
- **Missing error path** — flujo feliz sin su contrapartida de error  
- **Circular definition** — término definido con sí mismo  
- **Implementation dictate** — AC que prescribe el mecanismo interno en lugar del comportamiento observable  
- **Untestable state** — precondición o resultado que no puede observarse externamente  
- **Cross-requirement ghost** — referencia a un AC sin definición local suficiente

---

## 2. Matriz de calidad por requisito

### Requirement 1: Inscripción en la lista de espera (6 AC)

| AC | Patrón EARS | Hallazgo | Severidad | Corrección propuesta |
|---|---|---|---|---|
| AC-1.1 | WHEN…THE…SHALL ✓ | **Compound requirement**: crea entrada + asigna posición + registra `created_at`. Son tres efectos; el texto "asignarle la siguiente Posición de turno disponible" no define qué ocurre si dos transacciones concurrentes obtienen el mismo `created_at` con microsegundo igual (H2 en modo archivo puede colapsar timestamps). Duplica parcialmente AC-9.1. | Media | Separar la asignación de posición en un AC propio o remitir explícitamente a AC-9.1 para el comportamiento bajo concurrencia. Aclarar que la posición es un valor calculado, no persistido. |
| AC-1.2 | IF…THEN THE…SHALL ✓ | **Vague boundary**: `inicio ≤ ahora` no especifica la tolerancia de reloj (segundos, milisegundos). En la validación actual de RF-05 (`LabService.reserve`) se usa `!start.isAfter(LocalDateTime.now())` sin margen. Conviene alinear el criterio explícitamente. | Baja | Añadir: "usando la misma comparación `!start.isAfter(LocalDateTime.now())` que RF-05" o definir la tolerancia en el Glossary. |
| AC-1.3 | IF…THEN THE…SHALL ✓ | Correcto. Verificable, alineado con `one()` que lanza 404. | — | Sin cambio. |
| AC-1.4 | IF…THEN THE…SHALL ✓ | **Missing error path**: no especifica qué ocurre si el equipo existe pero está en `MANTENIMIENTO` y sin Ocupación bloqueante activa. En ese caso `available = false` (por estado), pero no hay Ocupación bloqueante de tipo Reserva. El AC-1.4 rechazaría la inscripción, dejando al estudiante sin opción de reservar ni esperar. | Alta | Agregar AC: "IF el equipo existe, no tiene Ocupación bloqueante pero está en estado `MANTENIMIENTO`, THEN THE Sistema SHALL permitir la inscripción en la lista de espera, ya que el equipo podría quedar operativo antes del intervalo." (Ver también interacción con AC-2.3.) |
| AC-1.5 | IF…THEN THE…SHALL ✓ | **Missing error path**: no define qué ocurre si el Estudiante ya tiene una Entrada de lista `CANCELADA` o `CONVERTIDA` para el mismo equipo e intervalo. ¿Puede inscribirse de nuevo? El silencio implica que sí, lo que podría ser correcto, pero debe ser explícito. | Media | Añadir: "Un Estudiante PUEDE crear una nueva Entrada de lista para el mismo equipo e intervalo si su entrada anterior tiene estado `CANCELADA` o `CONVERTIDA`." |
| AC-1.6 | THE…SHALL (Ubiquitous) ✓ | **Incomplete field list**: la tabla `waitlist_entry` definida en AC-10.1 incluye `status` y no aparece en AC-1.6. Inconsistencia menor. | Baja | Agregar `status` (valor inicial `'ACTIVA'`) a la lista de campos almacenados. |

**Veredicto R1:** Aprobado con 2 correcciones obligatorias (AC-1.4 alta, AC-1.5 media).

---

### Requirement 2: Consulta de posición y estado de la lista propia (4 AC)

| AC | Patrón EARS | Hallazgo | Severidad | Corrección propuesta |
|---|---|---|---|---|
| AC-2.1 | WHEN…THE…SHALL ✓ | **Missing field**: el campo `status` está en la lista de campos pero no se indica si se devuelven entradas de todos los estados (`ACTIVA`, `CANCELADA`, `CONVERTIDA`) o solo las `ACTIVA`. La User Story habla de "mis entradas", sin filtro. | Media | Especificar: "THE Sistema SHALL devolver las Entradas de lista de todos los estados para el `username` dado." O, si se desea filtrar, indicarlo explícitamente. |
| AC-2.2 | THE…SHALL (Ubiquitous) ✓ | **Implementation dictate parcial**: la fórmula de cálculo de posición es correcta como especificación del comportamiento observable, no del mecanismo interno. No hay smells. | — | Sin cambio. |
| AC-2.3 | WHILE…THE…SHALL ✓ | **Interaction gap con AC-1.4** (ver hallazgo de alta severidad en R1): si se aprueba la corrección de AC-1.4 (permitir inscripción cuando equipo en mantenimiento), este AC queda consistente. Si no se aprueba, existe una contradicción: AC-1.4 impide la inscripción cuando no hay Ocupación bloqueante, pero AC-2.3 asume que puede haber Entradas de lista con equipo en mantenimiento. | Media (condicional) | Resolver al aprobar corrección de AC-1.4. |
| AC-2.4 | THE…SHALL (Ubiquitous) ✓ | **Ordering conflict con AC-3.3**: AC-2.4 ordena `created_at DESC` (más recientes primero), AC-3.3 ordena `created_at ASC` (FIFO). Son vistas distintas (propia vs. global), pero la inconsistencia de orden puede confundir a quien implemente. | Baja | Añadir nota justificativa: "El orden descendente en la vista propia prioriza las entradas más recientes para el estudiante. El orden ascendente en la vista global refleja el turno FIFO para el encargado." |

**Veredicto R2:** Aprobado con 1 corrección obligatoria (AC-2.1 media).

---

### Requirement 3: Consulta de la lista completa por el Encargado (3 AC)

| AC | Patrón EARS | Hallazgo | Severidad | Corrección propuesta |
|---|---|---|---|---|
| AC-3.1 | WHEN…THE…SHALL ✓ | **Cross-requirement ghost**: "con los mismos campos definidos en AC-2.1" crea dependencia semántica. Si AC-2.1 se modifica, AC-3.1 cambia silenciosamente. | Baja | Listar explícitamente los campos o añadir "incluyendo `student_name` obtenido de `app_user.name`" para indicar que el encargado sí puede ver la identidad del estudiante en espera. |
| AC-3.2 | THE…SHALL (Ubiquitous) ✓ | Correcto. Verificable con la configuración real de `SecurityConfig` que devuelve 403 para roles incorrectos. | — | Sin cambio. |
| AC-3.3 | THE…SHALL (Ubiquitous) ✓ | Correcto. Criterio de orden concreto y verificable. | — | Sin cambio. |

**Veredicto R3:** Aprobado con 1 observación menor (AC-3.1 baja).

---

### Requirement 4: Cancelación de entrada por el Estudiante (4 AC)

| AC | Patrón EARS | Hallazgo | Severidad | Corrección propuesta |
|---|---|---|---|---|
| AC-4.1 | WHEN…THE…SHALL ✓ | **Missing audit**: la cancelación por estudiante no menciona el registro en `audit_event`. AC-12.4 sí lo exige globalmente, pero la omisión local crea riesgo de que el implementador no conecte ambos AC. | Media | Añadir: "y SHALL registrar el evento en `audit_event` con `action = 'CANCELAR_LISTA_ESPERA'`" o añadir referencia explícita a AC-12.4. |
| AC-4.2 | IF…THEN THE…SHALL ✓ | **Passive without actor**: "pertenece a otro Estudiante" no cubre el caso de que el solicitante sea un Encargado (que podría acceder a la ruta del estudiante). | Baja | Aclarar: "IF la Entrada de lista no pertenece al Estudiante autenticado (independientemente del rol)…" |
| AC-4.3 | IF…THEN THE…SHALL ✓ | Correcto y verificable. | — | Sin cambio. |
| AC-4.4 | WHEN…THE…SHALL ✓ | **Vague mechanism**: "recalcular" implica un comportamiento observable pero no indica cuándo exactamente sucede. La frase "en las consultas posteriores" es suficientemente precisa porque el cálculo es en tiempo real (AC-2.2). Sin smells adicionales. | — | Sin cambio. |

**Veredicto R4:** Aprobado con 1 corrección media (AC-4.1).

---

### Requirement 5: Cancelación de entrada por el Encargado (3 AC)

| AC | Patrón EARS | Hallazgo | Severidad | Corrección propuesta |
|---|---|---|---|---|
| AC-5.1 | WHEN…THE…SHALL ✓ | **Missing trigger for notification**: cuando el Encargado cancela una entrada, el intervalo podría quedar libre para otro estudiante en espera. No hay indicación de si se debe disparar notificación (AC-6.1 cubre liberación de Reservas, no de Entradas de lista). | Alta | Definir explícitamente: "WHEN el Encargado cancela la Entrada de lista en posición 1 de un grupo, THE Sistema SHALL evaluar si deben emitirse notificaciones a los estudiantes en posiciones siguientes del mismo grupo, igual que en AC-6.1." O justificar por qué no aplica (cancelar una entrada no libera el equipo, solo mueve el turno). |
| AC-5.2 | IF…THEN THE…SHALL ✓ | Correcto. | — | Sin cambio. |
| AC-5.3 | THE…SHALL (Ubiquitous) ✓ | **Redundant with SecurityConfig**: la restricción de rol ya la aplica Spring Security al mapear la ruta a `/api/admin/**`. El AC es correcto como especificación del comportamiento observable pero conviene indicar el mecanismo de forma no normativa. | Baja | Sin cambio obligatorio; añadir nota informativa de que la restricción se delega a `SecurityConfig`. |

**Veredicto R5:** Aprobado con 1 corrección obligatoria (AC-5.1 alta).

---

### Requirement 6: Notificación interna al liberar un intervalo (6 AC)

| AC | Patrón EARS | Hallazgo | Severidad | Corrección propuesta |
|---|---|---|---|---|
| AC-6.1 | WHEN…THE…SHALL ✓ | **Compound requirement + ambiguity**: el AC encadena tres condiciones (Reserva cambia de estado + equipo queda libre + hay entradas en espera) y una acción compuesta. La frase "para el Estudiante en la primera Posición de turno de cada grupo" es ambigua: si hay 10 grupos (10 intervalos de lista de espera distintos que se solapan con el intervalo liberado), ¿se crean 10 notificaciones? No está claro. Además, "el intervalo de esa Reserva" difiere del "intervalo de lista de espera": no necesariamente coinciden, solo se solapan. | Alta | Dividir en dos AC: (a) condición de disparo, (b) lógica de selección del destinatario. Precisar: "para cada grupo (equipo + intervalo de lista de espera con estado ACTIVA) cuyo intervalo se superponga con el intervalo liberado, THE Sistema SHALL crear una Notificación interna para el Estudiante con `created_at` más antiguo (`position = 1`) de ese grupo." |
| AC-6.2 | THE…SHALL (Ubiquitous) ✓ | **Implementation dictate aceptable**: exigir atomicidad transaccional es un requisito no funcional de integridad, legítimo en un AC. Sin cambio requerido. | — | Sin cambio. |
| AC-6.3 | WHEN…THE…SHALL ✓ | **Missing field**: no especifica qué contiene `message`. ¿Es texto libre generado por el sistema o tiene formato fijo? | Baja | Añadir formato de mensaje esperado, p. ej.: "El equipo [nombre] está disponible para el intervalo [inicio]–[fin]. Es tu turno." |
| AC-6.4 | WHEN…THE…SHALL ✓ | **Missing actor**: "el Estudiante lee una Notificación interna (marca como leída)" no define qué acción HTTP desencadena esto. ¿Es automático al listar alertas o requiere una llamada explícita? | Alta | Especificar: "WHEN el Estudiante envía `POST /api/waitlist/notifications/{id}/read`, THE Sistema SHALL…" O alternativamente: "WHEN `GET /api/alerts` devuelve la notificación, THE Sistema SHALL marcarla como leída automáticamente." Elegir uno de los dos modelos y ser explícito. |
| AC-6.5 | IF…THEN THE…SHALL ✓ | Correcto; consistente con el modelo de idempotencia de lectura. | — | Sin cambio. |
| AC-6.6 | THE…SHALL (Ubiquitous) ✓ | **Vague scope**: "por Estudiante, equipo e intervalo de lista de espera" — el intervalo de lista de espera aquí es el de la `waitlist_entry`, no el de la Reserva liberada. Si hay dos `waitlist_entry` del mismo estudiante y equipo pero con intervalos distintos, ambas podrían recibir notificación. ¿Es la restricción por `waitlist_entry_id` o por `(username, equipment_id, starts_at, ends_at)`? | Media | Redactar: "THE Sistema SHALL crear como máximo una Notificación interna no leída por `waitlist_entry_id`; si ya existe una para la misma `waitlist_entry`, no SHALL crear duplicado." |

**Veredicto R6:** Requiere revisión — 2 correcciones obligatorias (AC-6.1 alta, AC-6.4 alta), 1 media, 1 baja.

---

### Requirement 7: Conversión automática de entrada a reserva (6 AC)

| AC | Patrón EARS | Hallazgo | Severidad | Corrección propuesta |
|---|---|---|---|---|
| AC-7.1 | WHEN…THE…SHALL ✓ | **Naming contradiction vs. User Story**: la User Story dice "se convierta automáticamente" pero AC-7.1 dice "WHEN el Encargado acepta la conversión". Esto no es automático: requiere acción explícita del Encargado. La User Story genera expectativas incorrectas. | Alta | Corregir la User Story: "Como Estudiante, quiero que el Encargado pueda convertir mi entrada en la lista de espera en una reserva pendiente cuando sea mi turno, para agilizar el proceso." O cambiar el modelo a verdaderamente automático y especificarlo. |
| AC-7.2 | WHEN…THE…SHALL ✓ | Correcto y verificable. Traza claramente `ACTIVA → CONVERTIDA`. | — | Sin cambio. |
| AC-7.3 | THE…SHALL + IF…THEN ✓ | **Compound requirement**: mezcla la verificación previa (ubiquitous) con el rechazo (unwanted event). Verificable pero debe separarse para el tester. | Baja | Separar en dos enunciados EARS distintos. |
| AC-7.4 | THE…SHALL (Ubiquitous) ✓ | **Implementation dictate**: referenciar `checkAvailability` por nombre de método Java privado es un dictado de implementación. El método es `private` en `LabService`; si el `WaitlistService` lo llama, viola AC-12.6. Contradicción interna. | Alta | Reemplazar "aplique `checkAvailability` del flujo RF-05" por "aplique la misma lógica de verificación de disponibilidad que RF-05 (sin reservas activas superpuestas ni préstamos vencidos abiertos para el equipo), accediendo a través de métodos públicos de `LabService` o del mismo `WaitlistService`." |
| AC-7.5 | IF…THEN THE…SHALL ✓ | Correcto. | — | Sin cambio. |
| AC-7.6 | THE…SHALL (Ubiquitous) ✓ | Correcto; consistente con `SecurityConfig`. | — | Sin cambio. |

**Veredicto R7:** Requiere revisión — 2 correcciones obligatorias (AC-7.1 alta, AC-7.4 alta).

---

### Requirement 8: Visibilidad de disponibilidad con lista de espera (3 AC)

| AC | Patrón EARS | Hallazgo | Severidad | Corrección propuesta |
|---|---|---|---|---|
| AC-8.1 | WHEN…THE…SHALL ✓ | **Scope ambiguity**: "cuyo intervalo se superponga con el intervalo consultado" — ¿la superposición es estricta (`starts_at < end AND ends_at > start`) o incluye contiguos? La lógica de RF-05 usa superposición estricta; conviene alinearlo. | Baja | Añadir: "usando la misma condición de superposición que RF-04: `w.starts_at < :end AND w.ends_at > :start`." |
| AC-8.2 | THE…SHALL (Ubiquitous) ✓ | Correcto. Verificable inspeccionando la respuesta JSON. | — | Sin cambio. |
| AC-8.3 | IF…THEN THE…SHALL ✓ | **Untestable state parcial**: "THE Sistema SHALL indicar al frontend la condición" es ambiguo. ¿Es un campo en el JSON de respuesta (`waiting_available: true`)? ¿O el frontend lo infiere de `available=false AND waitlist_count>0`? | Media | Especificar: "THE Sistema SHALL incluir en la respuesta el campo booleano `has_waitlist` = `(waitlist_count > 0 AND available = false)`, y el frontend DEBERÁ usar este campo para mostrar el botón apropiado." O indicar que es responsabilidad del frontend inferirlo. |

**Veredicto R8:** Aprobado con 1 corrección media (AC-8.3) y 1 baja.

---

### Requirement 9: Reglas de negocio y control de concurrencia (5 AC)

| AC | Patrón EARS | Hallazgo | Severidad | Corrección propuesta |
|---|---|---|---|---|
| AC-9.1 | WHEN…THE…SHALL ✓ | **Duplicate content**: este AC repite la mecánica de concurrencia ya descrita en AC-1.1. La duplicación no es un error per se pero genera riesgo de divergencia. | Baja | Añadir referencia: "Ver también AC-1.1 para el comportamiento de creación." Mantener AC-9.1 como el AC autoritativo de concurrencia. |
| AC-9.2 | WHEN…IF…THEN THE…SHALL ✓ (Complex EARS) | **Race condition spec**: el AC describe correctamente la condición de carrera, pero no especifica si el rechazo ocurre durante el `SELECT … FOR UPDATE` o después del `INSERT`. En H2 el lock de equipo serializa la operación, pero el orden de las comprobaciones determina el mensaje de error. Podría ser un AC de implementación. | Baja | Aclarar: "IF, después de adquirir el lock del equipo y antes del INSERT, la consulta de Ocupación bloqueante devuelve cero resultados, THEN…". Esto hace el AC verificable como prueba unitaria con mock. |
| AC-9.3 | THE…SHALL (Ubiquitous) ✓ | **Missing trigger**: "THE Sistema SHALL impedir" sin WHEN ni IF crea un AC ubiquitous sobre una condición de tiempo. Debería ser: "IF `starts_at ≤ now()` al momento de la conversión…" | Media | Corregir: "IF la Entrada de lista tiene `starts_at ≤ CURRENT_TIMESTAMP` en el momento de la conversión, THEN THE Sistema SHALL rechazar la conversión con HTTP 409." |
| AC-9.4 | WHILE…THE…SHALL ✓ | Correcto. Patrón State-driven bien aplicado. Verificable. | — | Sin cambio. |
| AC-9.5 | THE…SHALL (Ubiquitous) ✓ | **Magic number sin justificación**: el límite de 5 entradas activas es arbitrario y no se justifica. Verificable sí, pero la falta de trazabilidad hacia una regla de negocio lo hace frágil. | Baja | Añadir nota: "El límite de 5 corresponde a la restricción académica de que un estudiante no puede bloquear más de 5 equipos simultáneamente. Este valor es configurable." |

**Veredicto R9:** Aprobado con 1 corrección media (AC-9.3), 3 observaciones menores.

---

### Requirement 10: Persistencia y esquema de datos (5 AC)

| AC | Patrón EARS | Hallazgo | Severidad | Corrección propuesta |
|---|---|---|---|---|
| AC-10.1 | THE…SHALL (Ubiquitous) ✓ | **DDL en requisito**: incluir DDL completo en un AC es un implementation dictate de alto nivel. Es aceptable en contexto académico SDD para garantizar trazabilidad, pero el `CHECK` de `status` no incluye la restricción de unicidad de inscripción activa (un estudiante + equipo + intervalo exacto = máximo una entrada ACTIVA). Falta esta constraint. | Media | Agregar: `CONSTRAINT uq_waitlist_active UNIQUE (equipment_id, username, starts_at, ends_at)` — o si se permiten múltiples históricas, añadir un índice único parcial filtrado (H2 no soporta índices parciales filtrados; deberá ser verificado en servicio). |
| AC-10.2 | THE…SHALL (Ubiquitous) ✓ | **Redundant columns**: `starts_at` y `ends_at` en `waitlist_notification` duplican datos ya presentes en `waitlist_entry` (vía `waitlist_entry_id`). Es una desnormalización intencional para eficiencia de consultas, pero no se justifica. | Baja | Añadir nota: "Las columnas `starts_at` y `ends_at` se denormalizan para evitar JOIN en la consulta de alertas." |
| AC-10.3 | THE…SHALL (Ubiquitous) ✓ | Correcto. Índices suficientes para los patrones de consulta identificados. | — | Sin cambio. |
| AC-10.4 | THE…SHALL (Ubiquitous) ✓ | Correcto. Patrón ya establecido en el esquema existente. | — | Sin cambio. |
| AC-10.5 | THE…SHALL (Ubiquitous) ✓ | Correcto. Restricción de no-regresión necesaria. | — | Sin cambio. |

**Veredicto R10:** Aprobado con 1 corrección media (AC-10.1 constraint de unicidad).

---

### Requirement 11: Integración con el servicio de alertas existente (3 AC)

| AC | Patrón EARS | Hallazgo | Severidad | Corrección propuesta |
|---|---|---|---|---|
| AC-11.1 | WHEN…THE…SHALL ✓ | **Ordering gap**: el AC no especifica en qué posición de la lista de alertas se insertan las notificaciones de lista de espera (¿antes o después de las existentes?). AC-11.3 dice "no reordenar las alertas existentes" pero no dice dónde se colocan las nuevas. | Media | Añadir: "THE Sistema SHALL agregar las notificaciones de lista de espera al final de la lista de alertas, después de las alertas de préstamos, renovaciones e incidencias." |
| AC-11.2 | THE…SHALL (Ubiquitous) ✓ | Correcto. Criterio de eficiencia específico y verificable mediante inspección del SQL generado. | — | Sin cambio. |
| AC-11.3 | THE…SHALL (Ubiquitous) ✓ | **Inconsistency con AC-6.4**: si las notificaciones se marcan como leídas automáticamente al listar alertas (una de las opciones de AC-6.4), `PlanningService.alerts` tendría un efecto secundario de escritura, contradiciendo el principio de que un GET no produce side effects. Esto debe resolverse en AC-6.4. | Alta (condicional) | Resolver al definir el modelo de lectura en AC-6.4. Si la lectura es explícita (POST), este AC queda limpio. |

**Veredicto R11:** Aprobado condicionalmente (depende de resolución de AC-6.4).

---

### Requirement 12: Requisitos no funcionales (6 AC)

| AC | Patrón EARS | Hallazgo | Severidad | Corrección propuesta |
|---|---|---|---|---|
| AC-12.1 | THE…SHALL (Ubiquitous) ✓ | **Vague quantifier — "carga normal"**: el término "carga normal de un único proceso local" no define número de usuarios concurrentes ni tamaño del dataset. Verificable solo relativamente. | Media | Precisar: "bajo una carga de 1 usuario concurrente y un dataset de hasta 1 000 Entradas de lista, en el entorno de desarrollo local descrito en `README.md`." |
| AC-12.2 | THE…SHALL (Ubiquitous) ✓ | **Scope ambiguity**: "los nuevos métodos del servicio de lista de espera deberán alcanzar cobertura equivalente" — ¿equivalente a 80% o al 98,61% de `LabService`? | Baja | Reemplazar "equivalente" por "superior al 80%". |
| AC-12.3 | THE…SHALL (Ubiquitous) ✓ | **Implementation already guaranteed**: Spring Security ya aplica HTTP 401 a rutas no públicas (verificado en `SecurityConfig`). El AC es correcto como restricción observable pero es redundante con la infraestructura. Sin smells adicionales. | — | Sin cambio (válido como criterio de regresión). |
| AC-12.4 | THE…SHALL (Ubiquitous) ✓ | Correcto y específico. Los tres valores de `action` están enumerados. Verificable con una consulta a `audit_event`. | — | Sin cambio. |
| AC-12.5 | WHERE…THE…SHALL (Optional feature) ✓ | **Vague baseline**: "respecto a la línea base medida en G08" asume que ese informe está disponible y contiene las métricas necesarias. Si G08 no tiene baseline para `/api/reservations`, el criterio no es verificable. | Media | Añadir: "Si no existe baseline documentada en G08, el criterio se considerará cumplido si el tiempo de respuesta de `/api/reservations` no supera 200 ms bajo la misma carga de G08." |
| AC-12.6 | THE…SHALL (Ubiquitous) ✓ | **Contradiction con AC-7.4** (ya registrada): AC-7.4 original referenciaba `checkAvailability` privado. Resuelta la corrección de AC-7.4, este AC queda sin contradicción. | — (condicional) | Sin cambio adicional. |

**Veredicto R12:** Aprobado con 2 correcciones medias (AC-12.1, AC-12.5) y 1 baja.

---

## 3. Resumen ejecutivo de hallazgos

### Conteo por severidad

| Severidad | Cantidad | Requisitos afectados |
|---|---|---|
| **Alta** | 6 | R1(AC-1.4), R5(AC-5.1), R6(AC-6.1, AC-6.4), R7(AC-7.1, AC-7.4) |
| **Media** | 10 | R1(AC-1.1, AC-1.5), R2(AC-2.1), R4(AC-4.1), R6(AC-6.6), R8(AC-8.3), R9(AC-9.3), R10(AC-10.1), R11(AC-11.1), R12(AC-12.1, AC-12.5) |
| **Baja** | 10 | R1(AC-1.2, AC-1.6), R2(AC-2.4), R3(AC-3.1), R4(AC-4.2), R5(AC-5.3), R6(AC-6.3), R7(AC-7.3), R8(AC-8.1), R9(AC-9.1, AC-9.2, AC-9.5), R10(AC-10.2), R12(AC-12.2) |

### Spec smells más frecuentes

| Smell | Ocurrencias | ACs |
|---|---|---|
| Compound requirement | 3 | AC-1.1, AC-6.1, AC-7.3 |
| Missing error path | 3 | AC-1.4, AC-1.5, AC-5.1 |
| Implementation dictate | 3 | AC-7.4, (AC-6.2 aceptable), AC-10.1 (parcial) |
| Vague quantifier | 2 | AC-1.2, AC-12.1 |
| Missing actor / trigger | 2 | AC-6.4, AC-9.3 |
| Naming contradiction | 1 | AC-7.1 |
| Cross-requirement ghost | 1 | AC-3.1 |
| Circular/untestable state | 1 | AC-8.3 |

### Veredicto global

| Requisito | Estado |
|---|---|
| R1 Inscripción | ⚠️ Correcciones obligatorias |
| R2 Consulta propia | ⚠️ Corrección obligatoria |
| R3 Consulta encargado | ✅ Aprobado (observación menor) |
| R4 Cancelación estudiante | ⚠️ Corrección media |
| R5 Cancelación encargado | ⚠️ Corrección obligatoria |
| R6 Notificaciones | ❌ Requiere revisión (2 altas) |
| R7 Conversión | ❌ Requiere revisión (2 altas) |
| R8 Visibilidad | ⚠️ Corrección media |
| R9 Concurrencia | ⚠️ Corrección media |
| R10 Persistencia | ⚠️ Corrección media |
| R11 Alertas | ⚠️ Condicional a R6 |
| R12 No funcionales | ⚠️ 2 correcciones medias |

**Requisitos que requieren edición antes del diseño: R1, R5, R6, R7** (hallazgos de alta severidad).  
**Requisitos que pueden avanzar al diseño con correcciones menores:** R2, R3, R4, R8, R9, R10, R11, R12.

---

## 4. Correcciones propuestas (consolidadas)

Las siguientes ediciones deben aplicarse al `requirements.md` antes de aprobar el avance a diseño:

### Obligatorias (Alta)

1. **AC-1.4 — nuevo AC-1.7**: Permitir inscripción cuando el equipo está en `MANTENIMIENTO` sin Ocupación bloqueante activa.
2. **AC-5.1 — nuevo AC-5.4**: Definir si la cancelación por encargado de la entrada en posición 1 dispara notificación a la siguiente posición.
3. **AC-6.1**: Dividir en dos AC y precisar la lógica de selección de destinatario de notificación.
4. **AC-6.4**: Elegir y especificar explícitamente el modelo de marcado de lectura (acción HTTP explícita vs. automático en GET).
5. **AC-7.1**: Corregir la User Story para alinear con el modelo de conversión asistida por Encargado.
6. **AC-7.4**: Eliminar referencia al método privado `checkAvailability`; reemplazar por descripción de comportamiento observable.

### Medias

7. **AC-10.1**: Aclarar restricción de unicidad para inscripción activa (una sola entrada ACTIVA por equipo+usuario+intervalo exacto).
8. **AC-9.3**: Reformular como patrón IF…THEN con condición de tiempo explícita.
9. **AC-6.6**: Redefinir el scope de unicidad de notificación por `waitlist_entry_id`.
10. **AC-11.1**: Especificar posición de las alertas de lista de espera en la lista ordenada.
11. **AC-12.1**: Precisar "carga normal" con valores concretos.
12. **AC-12.5**: Añadir fallback si no existe baseline G08.
