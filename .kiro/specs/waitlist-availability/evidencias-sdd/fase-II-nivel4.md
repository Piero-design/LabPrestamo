# Nivel 4 · Coevolución inicial de la especificación y el diseño

**16 de diciembre de 2026 · Fase II · Decisiones H-01, H-02 y H-03 autorizadas por el usuario**

La [línea base](pre-H01-H03/requirements.md) contenía 12 requisitos y 58 criterios. Se conservan los identificadores originales y se incorporan AC-6.8 y AC-7.8 para probar por separado dos reglas nuevas. La [versión actual](../requirements.md) contiene 12 requisitos y 60 criterios. El recuento histórico de 51 ya era incorrecto antes de estos cambios.

| Decisión y motivo | Criterios afectados | Cambio de diseño y evidencia prevista |
|---|---|---|
| H-01. Los intervalos exactos dejaban empatar solicitudes que competían parcialmente. | AC-2.2, AC-4.4, AC-5.2, AC-6.1, AC-9.1 y glosario | WaitlistQueries compara cruces directos por creación e id. P-2.2, P-4.4, P-5.2, P-6.1 y P-9.1 cubren empates, bajas y alcance. |
| H-02. Un encargado podía convertir una entrada posterior antes que su competidora. | AC-7.1, AC-7.4 y nuevo AC-7.8 | WaitlistService revalida prioridad y disponibilidad bajo bloqueo junto con LabService. P-7.1, P-7.4 y P-7.8 comprueban conversión, reversión y rechazo sin cambios. |
| H-03. El bloqueo global por vencimiento alcanzaba intervalos fuera del préstamo devuelto. | AC-6.1 y nuevo AC-6.8 | LabService identifica el vencimiento antes de la devolución. WaitlistNotifier reevalúa todo el equipo después. P-6.8 complementa P-6.2 y P-6.6 sobre atomicidad y duplicados. |

**Interpretación de elegibilidad.** Se aplica a cada intervalo completo, activo, futuro, operativo y disponible según RF-05. Durante el bloqueo la posición es informativa para conservar AC-2.3. Las anteriores no elegibles no impiden atender una solicitud disponible. La inscripción duplicada conserva igualdad exacta según AC-1.6. La reserva ordinaria permanece fuera del FIFO asistido.

**Ejemplo de revisión.** Para A de 09 a 10, B de 10 a 11 y C de 09:30 a 10:30, con A y B anteriores a C, A y B tienen prioridad simultánea si las tres son elegibles. C debe esperar. Si C es anterior a ambas y elegible, solo C tiene prioridad. Si C está bloqueada por una reserva de 09:30 a 09:45, A también queda bloqueada y B puede avanzar.

## Historial verificable

| Documento | Versión anterior | Versión vigente |
|---|---|---|
| Requisitos | [Base](pre-H01-H03/requirements.md) | [Actual](../requirements.md) |
| Diseño | [Base](pre-H01-H03/design.md) | [Actual](../design.md) |
| Grafo de requisitos | [Base](pre-H01-H03/evidencias-sdd/nivel2-dependencias.md) | [Actual](nivel2-dependencias.md) |
| Grafo técnico | [Base](pre-H01-H03/evidencias-sdd/fase-II-nivel2.md) | [Actual](fase-II-nivel2.md) |
| Matriz | [Base](pre-H01-H03/evidencias-sdd/fase-II-nivel3.md) | [Actual](fase-II-nivel3.md) |

[Huellas SHA-256 de las cinco versiones previas](pre-H01-H03/SHA256SUMS). La revisión cubre documentos y trazabilidad prevista. La ejecución de pruebas queda fuera de esta fase.
