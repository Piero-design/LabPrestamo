# Nivel 2 · Dependencias de requisitos tras H-01 a H-03

Cada flecha apunta a la regla o dato que necesita el requisito de origen. La [versión previa](pre-H01-H03/evidencias-sdd/nivel2-dependencias.md) conserva el análisis de Fase I. El [grafo técnico](fase-II-nivel2.md) detalla las llamadas.

```mermaid
flowchart TD
    R1[Inscripción R1] --> R9[Reglas y concurrencia R9]
    R9 --> RF[RF-05 y bloqueo de equipo]
    R2[Historial propio R2] --> F[Comparación FIFO por solapamiento directo]
    R3[Historial global R3] --> F
    R4[Cancelación propia R4] --> R2
    R5[Cancelación administrativa R5] --> F
    R5 -->|sucesoras| R6[Notificaciones R6]
    R6 --> F
    R6 -->|AC-6.8| V[Estado previo del préstamo y alcance por equipo]
    R7[Conversión R7] -->|AC-7.8| F
    R7 --> R9
    F --> E[Elegibilidad temporal y disponibilidad]
    E --> RF
    F --> S[Solapamiento directo]
    R8[Catálogo R8] --> S
    R11[Alertas R11] --> R6
    R6 -->|aviso pendiente por entrada| R10[Persistencia R10]
    R7 --> R10
    R1 --> R10
    R12[Verificación transversal R12] --> R9
    R12 --> R10
```

| Decisión | Efecto en las dependencias |
|---|---|
| H-01 | R2 y R3 calculan antes de filtrar por usuario. R4 y R5 alteran el conjunto de competidoras. R8 mantiene el conteo de todas las activas. |
| H-02 | R7 exige prioridad y disponibilidad bajo el bloqueo de R9. No depende de haber recibido o leído un aviso en R11. |
| H-03 | R6 necesita el vencimiento previo y la disponibilidad posterior. Solo la devolución vencida amplía el alcance de las devoluciones a todo el equipo. |

R12 mantiene autenticación, auditoría, rendimiento y cobertura como controles transversales. [Matriz prevista](fase-II-nivel3.md) · [Historial del cambio](fase-II-nivel4.md)
