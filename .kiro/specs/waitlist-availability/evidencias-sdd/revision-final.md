# Revisión Final — Consistencia requirements.md vs LabService.java

**Fecha:** 2026-12-16  
**Alcance:** Verificación de AC-7.6, coherencia global de los 51 ACs con el comportamiento de `LabService.java` y `PlanningService.java`  
**Resultado:** ✅ Aprobado — 0 contradicciones, 2 observaciones de precisión aplicadas

---

## Hallazgos

| ID | AC(s) | Tipo | Descripción | Acción |
|---|---|---|---|---|
| RF-01 | AC-7.6 | Precisión | Condición de tiempo solo cubría `starts_at ≤ now`; faltaba el caso de intervalo completamente vencido (`ends_at ≤ now`), que RF-07 ya valida con `!end.isAfter(now)`. | Añadida condición `OR ends_at ≤ CURRENT_TIMESTAMP`; mensaje actualizado a "ya comenzó o ha vencido". |
| RF-02 | AC-7.1 | Gap de datos | `LabService.reserve()` requiere `reason` (VARCHAR 500 NOT NULL). La Entrada de lista no almacena motivo. La conversión necesita un motivo predefinido. | Añadido motivo `"Convertido desde lista de espera (entrada #[id])"` en AC-7.1. |

---

## Verificaciones realizadas

### AC-7.6 — validación de tiempo

| Situación | starts_at | ends_at | Resultado AC-7.6 | Coherencia con sistema |
|---|---|---|---|---|
| Intervalo futuro (normal) | > now | > now | Permite conversión | ✅ Alineado con `reserve()`: `start.isAfter(now)` |
| Inicio exactamente ahora | = now | > now | Rechaza (409) | ✅ Consistente: `!start.isAfter(now)` → 400 en `reserve()` |
| Inicio pasado, fin futuro | < now | > now | Rechaza (409) | ✅ Correcto: reserva PENDIENTE no podría entregarse (RF-08 requiere `now ≥ start`) |
| Intervalo completamente vencido | < now | < now | Rechaza (409) | ✅ Alineado con RF-07: `!end.isAfter(now)` → 409 en `approve` |
| Inicio pasado, fin = ahora | < now | = now | Rechaza (409) | ✅ `ends_at ≤ now` cubre este límite |

### Código HTTP 409 para AC-7.6

La elección de HTTP 409 (Conflict) es correcta porque:
- La validación ocurre sobre el **estado actual** de la Entrada de lista y del reloj (condición de estado, no de input del usuario).
- `LabService.transition("approve")` y `transition("deliver")` usan 409 para rechazos por tiempo.
- HTTP 400 se reserva para input malformado (`interval()`, inicio nulo): es la convención del sistema base.

### Métodos públicos de LabService disponibles (AC-7.4, AC-12.6)

| Método | Acceso | Uso en módulo |
|---|---|---|
| `reserve(username, equipmentId, start, end, reason)` | public | Creación de Reserva en conversión (AC-7.1) |
| `reservations(username)` | public | Consulta por usuario (R2, R11) |
| `equipment(start, end)` | public | Consulta de disponibilidad (R8) |
| `transition(id, action, username, admin, note, damaged)` | public | No usado directamente por WaitlistService |
| `saveEquipment(id, code, name, category, state)` | public | Punto de enganche para notificación MANTENIMIENTO→OPERATIVO (AC-6.1) |

Métodos privados **no accesibles** y no requeridos: `checkAvailability`, `one`, `conflict`, `audit`.

---

## Estado final del documento

- **Versión:** v0.3.0 final  
- **ACs totales:** 51 (12 requisitos)  
- **Hallazgos bloqueantes:** 0  
- **Listo para fase de diseño:** ✅ Sí
