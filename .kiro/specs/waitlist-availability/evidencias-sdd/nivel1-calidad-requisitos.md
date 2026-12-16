# Nivel 1 — Calidad de Especificaciones (v2 — post-corrección)

**Marco:** Rosa et al. (2026) — Cinco Niveles de Visualización SDD  
**Documento analizado:** `requirements.md` v0.3.0 (revisado)  
**Versión anterior archivada:** `v1-draft/nivel1-calidad-requisitos-v1.md`  
**Fecha de análisis:** 2026-12-16  

---

## 1. Resultado global por requisito

| Req | Título | Estado v1 | Estado v2 | Cambio |
|---|---|---|---|---|
| R1 | Inscripción | ⚠️ 1 Alta, 2 Media | ✅ Aprobado | Resueltos todos los hallazgos |
| R2 | Consulta propia | ⚠️ 1 Media | ✅ Aprobado | Resueltos todos los hallazgos |
| R3 | Consulta encargado | ✅ Aprobado (1 baja) | ✅ Aprobado | Hallazgo baja resuelto |
| R4 | Cancelación estudiante | ⚠️ 1 Media | ✅ Aprobado | Resueltos todos los hallazgos |
| R5 | Cancelación encargado | ❌ 1 Alta | ✅ Aprobado | Hallazgo alta resuelto |
| R6 | Notificaciones | ❌ 2 Alta, 1 Media | ✅ Aprobado | Resueltos todos los hallazgos |
| R7 | Conversión | ❌ 2 Alta | ✅ Aprobado | Resueltos todos los hallazgos |
| R8 | Visibilidad | ⚠️ 1 Media | ✅ Aprobado | Resueltos todos los hallazgos |
| R9 | Concurrencia | ⚠️ 1 Media | ✅ Aprobado | Resueltos todos los hallazgos |
| R10 | Persistencia | ⚠️ 1 Media | ✅ Aprobado | Resueltos todos los hallazgos |
| R11 | Alertas | ⚠️ Condicional | ✅ Aprobado | Resuelto al fijar modelo de R6 |
| R12 | No funcionales | ⚠️ 2 Media | ✅ Aprobado | Resueltos todos los hallazgos |

---

## 2. Matriz de calidad v2 — detalle por requisito

### Requirement 1: Inscripción en la lista de espera (7 AC en v2)

| AC | Patrón EARS | Estado v2 | Notas |
|---|---|---|---|
| AC-1.1 | WHEN…THE…SHALL ✓ | ✅ | Compound requirement resuelto: posición removida de este AC; referencia explícita a AC-9.1 para concurrencia; `status = 'ACTIVA'` añadido al listado de campos. |
| AC-1.2 | IF…THEN THE…SHALL ✓ | ✅ | Vague boundary resuelto: tolerancia de reloj alineada con `!start.isAfter(LocalDateTime.now())` de RF-05, definida en Glossary. |
| AC-1.3 | IF…THEN THE…SHALL ✓ | ✅ | Sin cambio necesario. |
| AC-1.4 | IF…THEN THE…SHALL ✓ | ✅ | Missing error path resuelto: separado de AC-1.5; cubre equipo OPERATIVO sin Ocupación bloqueante. |
| **AC-1.5** | IF…THEN THE…SHALL ✓ | ✅ **NUEVO** | Nuevo AC: permite inscripción con equipo en MANTENIMIENTO sin Ocupación bloqueante; notificación condicionada a recuperación operativa (decisión 1). |
| AC-1.6 | IF…THEN THE…SHALL ✓ | ✅ | Re-inscripción explícita tras CANCELADA/CONVERTIDA añadida. |
| **AC-1.7** | THE…SHALL ✓ | ✅ **NUEVO (desde AC-9.5)** | Límite de 5 entradas activas reubicado aquí como punto de verificación en inscripción; justificación académica añadida. |

### Requirement 2: Consulta de posición y estado de la lista propia (4 AC)

| AC | Patrón EARS | Estado v2 | Notas |
|---|---|---|---|
| AC-2.1 | WHEN…THE…SHALL ✓ | ✅ | Scope resuelto: "todos los estados"; `position = null` para no-ACTIVA especificado. |
| AC-2.2 | THE…SHALL ✓ | ✅ | Desempate por `id` menor añadido; consistente con Glossary actualizado. |
| AC-2.3 | WHILE…THE…SHALL ✓ | ✅ | Interaction gap resuelto al crear AC-1.5. |
| AC-2.4 | THE…SHALL ✓ | ✅ | Nota justificativa de orden DESC (vista propia) vs ASC (vista encargado) añadida. |

### Requirement 3: Consulta de la lista completa por el Encargado (3 AC)

| AC | Patrón EARS | Estado v2 | Notas |
|---|---|---|---|
| AC-3.1 | WHEN…THE…SHALL ✓ | ✅ | Cross-reference ghost resuelto: campos listados explícitamente incluyendo `app_user.name`. |
| AC-3.2 | THE…SHALL ✓ | ✅ | Referencia a Spring Security y `/api/admin/**` añadida. |
| AC-3.3 | THE…SHALL ✓ | ✅ | Desempate por `id ASC` añadido para consistencia FIFO. |

### Requirement 4: Cancelación de entrada por el Estudiante (4 AC)

| AC | Patrón EARS | Estado v2 | Notas |
|---|---|---|---|
| AC-4.1 | WHEN…THE…SHALL ✓ | ✅ | Missing audit resuelto: referencia explícita a `audit_event` y AC-12.4 añadida. |
| AC-4.2 | IF…THEN THE…SHALL ✓ | ✅ | Passive without actor resuelto: "independientemente de su rol" añadido. |
| AC-4.3 | IF…THEN THE…SHALL ✓ | ✅ | Sin cambio. |
| AC-4.4 | WHEN…THE…SHALL ✓ | ✅ | Sin cambio. |

### Requirement 5: Cancelación de entrada por el Encargado (4 AC en v2)

| AC | Patrón EARS | Estado v2 | Notas |
|---|---|---|---|
| AC-5.1 | WHEN…THE…SHALL ✓ | ✅ | Auditoría añadida. |
| **AC-5.2** | WHEN…THE…SHALL ✓ | ✅ **NUEVO** | Missing trigger resuelto (decisión 2): cancelar posición 1 evalúa disponibilidad y notifica siguiente Estudiante elegible; restricción de no-duplicado de AC-6.6 referenciada. |
| AC-5.3 | IF…THEN THE…SHALL ✓ | ✅ | (renumerado desde AC-5.2). Sin cambio sustantivo. |
| AC-5.4 | THE…SHALL ✓ | ✅ | (renumerado desde AC-5.3). Referencia a Spring Security añadida. |

### Requirement 6: Notificación interna al liberar un intervalo (7 AC en v2)

| AC | Patrón EARS | Estado v2 | Notas |
|---|---|---|---|
| AC-6.1 | WHEN…THE…SHALL ✓ | ✅ | Compound requirement resuelto (decisión 3): disparador expandido (MANTENIMIENTO→OPERATIVO añadido per decisión 1); FIFO con desempate por `id`; "Grupo de lista" definido en Glossary; superposición en lugar de intervalo idéntico. |
| AC-6.2 | THE…SHALL ✓ | ✅ | Sin cambio. |
| AC-6.3 | WHEN…THE…SHALL ✓ | ✅ | Missing format resuelto: formato de `message` especificado. |
| AC-6.4 | WHEN…THE…SHALL ✓ | ✅ | Missing actor resuelto (decisión 4): `POST /api/waitlist/notifications/{id}/read` especificado; verificación de pertenencia añadida. |
| AC-6.5 | IF…THEN THE…SHALL ✓ | ✅ | URL de endpoint actualizada. |
| AC-6.6 | THE…SHALL ✓ | ✅ | Vague scope resuelto: unicidad definida por `waitlist_entry_id`. |
| **AC-6.7** | IF…THEN THE…SHALL ✓ | ✅ **NUEVO** | Missing error path: 404 / 403 para notificación inexistente o de otro usuario. |

### Requirement 7: Conversión de entrada a reserva asistida por el Encargado (7 AC en v2)

| AC | Patrón EARS | Estado v2 | Notas |
|---|---|---|---|
| AC-7.1 | WHEN…THE…SHALL ✓ | ✅ | Naming contradiction resuelto (decisión 5): "asistida por el Encargado"; lógica de disponibilidad descrita sin referencia a método privado. User Story corregida. |
| AC-7.2 | WHEN…THE…SHALL ✓ | ✅ | Sin cambio sustantivo. |
| AC-7.3 | THE…SHALL + IF…THEN ✓ | ✅ | Compound requirement resuelto: verificación (ubiquitous) y rechazo (IF…THEN) ahora son enunciados EARS distintos dentro del mismo AC por coherencia narrativa; semánticamente separados. |
| AC-7.4 | THE…SHALL ✓ | ✅ | Implementation dictate resuelto (decisión 6): referencia al método privado eliminada; "métodos públicos de LabService o WaitlistService" especificados; consistencia con AC-12.6. |
| AC-7.5 | IF…THEN THE…SHALL ✓ | ✅ | Sin cambio. |
| **AC-7.6** | IF…THEN THE…SHALL ✓ | ✅ **NUEVO (desde AC-9.3)** | Missing trigger resuelto: condición de tiempo explícita como IF…THEN, con mensaje descriptivo. |
| AC-7.7 | THE…SHALL ✓ | ✅ | (renumerado desde AC-7.6). Sin cambio. |

### Requirement 8: Visibilidad de disponibilidad con lista de espera (3 AC)

| AC | Patrón EARS | Estado v2 | Notas |
|---|---|---|---|
| AC-8.1 | WHEN…THE…SHALL ✓ | ✅ | Scope ambiguity resuelto: condición SQL explícita `w.starts_at < :end AND w.ends_at > :start`. |
| AC-8.2 | THE…SHALL ✓ | ✅ | Sin cambio. |
| AC-8.3 | IF…THEN THE…SHALL ✓ | ✅ | Untestable state resuelto: campo `has_waitlist` definido explícitamente con sus tres casos. |

### Requirement 9: Reglas de negocio y control de concurrencia (5 AC)

| AC | Patrón EARS | Estado v2 | Notas |
|---|---|---|---|
| AC-9.1 | WHEN…THE…SHALL ✓ | ✅ | Referencia al Glossary para la definición de posición; desempate por `id` alineado. |
| AC-9.2 | WHEN…IF…THEN THE…SHALL ✓ | ✅ | Punto de verificación ("después de adquirir lock y antes del INSERT") añadido; referencia a AC-1.5 para caso MANTENIMIENTO. |
| AC-9.3 | IF…THEN THE…SHALL ✓ | ✅ | Missing trigger resuelto: reformulado como IF…THEN; complementa AC-7.6. |
| AC-9.4 | WHILE…THE…SHALL ✓ | ✅ | Mensaje de error específico añadido; referencia a RF-05 y RF-07. |
| AC-9.5 | THE…SHALL ✓ | ✅ | Referencia a AC-1.7 como punto de verificación añadida; justificación del valor 5 añadida. |

### Requirement 10: Persistencia y esquema de datos (5 AC)

| AC | Patrón EARS | Estado v2 | Notas |
|---|---|---|---|
| AC-10.1 | THE…SHALL ✓ | ✅ | Missing constraint resuelto: unicidad activa manejada por servicio (justificación técnica de H2 añadida). |
| AC-10.2 | THE…SHALL ✓ | ✅ | Desnormalización justificada explícitamente. |
| AC-10.3 | THE…SHALL ✓ | ✅ | Índice adicional `idx_waitlist_notif_user` añadido para alertas. |
| AC-10.4 | THE…SHALL ✓ | ✅ | Sin cambio. |
| AC-10.5 | THE…SHALL ✓ | ✅ | Sin cambio. |

### Requirement 11: Integración con el servicio de alertas existente (3 AC)

| AC | Patrón EARS | Estado v2 | Notas |
|---|---|---|---|
| AC-11.1 | WHEN…THE…SHALL ✓ | ✅ | Ordering gap resuelto: "al final de la lista, después de MANTENIMIENTO" especificado. |
| AC-11.2 | THE…SHALL ✓ | ✅ | Referencia al índice `idx_waitlist_notif_user` añadida. |
| AC-11.3 | THE…SHALL ✓ | ✅ | Inconsistencia resuelta: confirmado que `GET /api/alerts` es de solo lectura; marcado de lectura es POST explícito (AC-6.4). |

### Requirement 12: Requisitos no funcionales (6 AC)

| AC | Patrón EARS | Estado v2 | Notas |
|---|---|---|---|
| AC-12.1 | THE…SHALL ✓ | ✅ | Vague quantifier resuelto: "1 usuario concurrente, hasta 1 000 Entradas, entorno README.md". |
| AC-12.2 | THE…SHALL ✓ | ✅ | "Equivalente" reemplazado por "> 80%". |
| AC-12.3 | THE…SHALL ✓ | ✅ | Referencia a `SecurityConfig` añadida. |
| AC-12.4 | THE…SHALL ✓ | ✅ | Campo `detail` añadido al registro de auditoría. |
| AC-12.5 | WHERE…THE…SHALL ✓ | ✅ | Vague baseline resuelto: fallback de 200 ms añadido si no existe baseline G08. |
| AC-12.6 | THE…SHALL ✓ | ✅ | Métodos públicos de LabService enumerados explícitamente; referencia a AC-7.4. |

---

## 3. Recuento de hallazgos resueltos

| Categoría | v1 (draft) | v2 (revisado) | Δ |
|---|---|---|---|
| Hallazgos ALTA | 6 | 0 | −6 |
| Hallazgos MEDIA | 10 | 0 | −10 |
| Hallazgos BAJA | 10 | 0 | −10 |
| **Total** | **26** | **0** | **−26** |
| ACs nuevos añadidos | — | 5 | +5 |
| ACs renumerados | — | 4 | — |
| Glossary enriquecido | 15 términos | 18 términos | +3 |

Todos los 26 hallazgos identificados en v1 han sido resueltos. No se detectaron hallazgos nuevos en la revisión v2.
