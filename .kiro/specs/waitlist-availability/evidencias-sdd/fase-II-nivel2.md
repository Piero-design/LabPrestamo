# Nivel 2 · Dependencias previstas del diseño

Aplicación del nivel 2 de Rosa et al. (2026) según el marco del proyecto. Complementa el [análisis de requisitos](nivel2-dependencias.md). En ambos diagramas la flecha va del consumidor a aquello que necesita.

## Reglas y datos

```mermaid
flowchart LR
    R1[Alta R1] --> R9[Reglas y bloqueos R9]
    R7[Conversión R7] --> R9
    R2[Historial propio R2] --> F[Prioridad FIFO por cruce directo]
    R3[Vista global R3] --> F
    R4[Baja propia R4] --> R2
    R5[Baja administrativa R5] --> F
    R5 -->|si era primera| R6[Avisos R6]
    R6 --> F
    R7 -->|AC-7.8| F
    F --> S
    F --> A[Elegibilidad según RF-05 y tiempo]
    R6 -->|AC-6.8| V[Devolución vencida del equipo]
    R11[Alertas R11] --> R6
    R8[Catálogo R8] --> S[Solapamiento]
    R6 --> S
    R9 --> S
    F --> R10[Persistencia R10]
    S --> R10
    R12[Verificación transversal R12] --> R10
    R12 --> R9
```

R4 depende de la proyección de R2 para observar el nuevo turno. R12 atraviesa todas las rutas mediante autenticación y medición. La auditoría cubre R1, R4, R5 y R7.

## Componentes y dirección de llamadas

```mermaid
flowchart TD
    UI[Interfaz] --> SEC[Spring Security]
    SEC --> C[WaitlistController]
    SEC --> B[Controladores existentes]
    C --> W[WaitlistService]
    B --> L[LabService]
    B --> P[PlanningService]
    P --> L
    W -->|API pública RF-05| L
    L -->|devolución vencida o reactivación| N[WaitlistNotifier]
    L -->|liberación ordinaria| N
    W -->|baja administrativa| N
    L --> A[AvailabilityPolicy]
    N --> A
    W --> Q[WaitlistQueries]
    N --> Q
    P --> Q
    L --> Q
    Q -->|elegibilidad| A
    Q --> DB[(H2)]
    A --> DB
    W --> DB
    N --> DB
    L --> DB
    P --> DB
```

| Cambio potencial | Impacto que debe revisarse |
|---|---|
| Predicado de RF-05 | Alta, conversión, reserva ordinaria y liberación deben coincidir ante vencidos |
| Prioridad FIFO | Historiales, avisos y conversiones comparten comparación por cruce directo, fecha e id. El catálogo sigue contando solapamientos |
| Límite transaccional | Un commit independiente del aviso o de la reserva rompe AC-6.2 o AC-7.4 |
| Proyección de alertas | Mantener el orden anterior y la lectura explícita |

[Diseño](../design.md) · [Trazabilidad prevista](fase-II-nivel3.md)
