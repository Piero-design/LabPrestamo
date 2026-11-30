# Validación de LabPréstamo Plus

30/11/2026: `mvn clean test` terminó con 55 casos aprobados, cero fallos, errores u omisiones. Incluye 8 pruebas SQL nuevas para incidencias, prioridad, duplicados, resolución, reapertura y panel. Cobertura de LabService: 110/111 líneas (99,10 %). Se conserva el umbral JaCoCo de 80 %. Los informes anteriores documentan la versión previa y no se presentan como evidencia de esta ampliación.

`mvn -Pselenium verify`: ocho recorridos existentes aprobados. Los flujos nuevos se validaron con SQL; todavía no cuentan con casos Selenium propios.
