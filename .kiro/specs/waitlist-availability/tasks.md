# Implementation Plan: Lista de espera y disponibilidad

**Fase III · Ejecución verificada · 18 tareas en siete etapas**

[Requisitos aprobados](requirements.md) · [Diseño aprobado](design.md) · [Matriz de nivel 3](evidencias-sdd/fase-II-nivel3.md) · [Coevolución](evidencias-sdd/fase-II-nivel4.md)

## Overview

La implementación añade lista de espera y notificaciones al sistema de préstamos existente, extendiendo el esquema H2, servicios y vistas sin alterar la reserva directa. Las 18 tareas avanzan por capas: datos, negocio, seguridad, REST, interfaz, integración y verificación. Cada etapa valida sus criterios antes de continuar.

La [línea base y la regresión](evidencias-sdd/ejecucion/regresion.md) documentan el entorno y las comprobaciones realizadas.

Cada casilla se cierra cuando se cumplan sus dependencias, pasen las pruebas indicadas y se compruebe la condición de cierre. Cada AC remite a la prueba P del mismo número en la matriz. Una tarea puede cubrir solo una parte del criterio. Su aceptación completa requiere todas las tareas relacionadas.

## Task Dependency Graph

```json
{
  "waves": [
    {"id": 1, "tasks": ["1"]},
    {"id": 2, "tasks": ["2", "8"]},
    {"id": 3, "tasks": ["3", "4", "7"]},
    {"id": 4, "tasks": ["5", "6", "11"]},
    {"id": 5, "tasks": ["9", "10", "14"]},
    {"id": 6, "tasks": ["12", "13", "15"]},
    {"id": 7, "tasks": ["16"]},
    {"id": 8, "tasks": ["17"]},
    {"id": 9, "tasks": ["18"]}
  ]
}
```

```mermaid
graph TD
    T01[1: Esquema H2]
    T02[2: RF-05 centralizado]
    T03[3: Turnos y proyecciones]
    T04[4: Alta y auditoría]
    T05[5: Notificador y lectura]
    T06[6: Cancelaciones]
    T07[7: Conversión]
    T08[8: Seguridad]
    T09[9: Endpoints estudiante]
    T10[10: Endpoints encargado]
    T11[11: Catálogo y alertas]
    T12[12: UI estudiante]
    T13[13: UI encargado]
    T14[14: Liberaciones reales]
    T15[15: Concurrencia]
    T16[16: Recorrido completo]
    T17[17: Regresión]
    T18[18: Rendimiento]

    T01 --> T02
    T01 --> T08
    T02 --> T03
    T02 --> T04
    T02 --> T07
    T03 --> T04
    T03 --> T05
    T03 --> T11
    T04 --> T05
    T05 --> T06
    T05 --> T11
    T05 --> T14
    T06 --> T09
    T06 --> T14
    T07 --> T10
    T08 --> T09
    T09 --> T10
    T09 --> T12
    T10 --> T13
    T11 --> T12
    T11 --> T14
    T12 --> T13
    T13 --> T16
    T14 --> T15
    T15 --> T16
    T16 --> T17
    T17 --> T18
```

## Tasks

### Rutas relativas a la raíz del proyecto

| Clave | Directorio |
|---|---|
| J | `src/main/java/pe/labprestamo/` |
| T | `src/test/java/pe/labprestamo/` |
| U | `src/main/resources/static/` |
| E | `.kiro/specs/waitlist-availability/evidencias-sdd/ejecucion/` |

**C** indica creación y **M** modificación. Las rutas sin clave parten de la raíz. Los archivos de ejecución se generarán durante la implementación y conservarán separadas las evidencias previstas y las obtenidas.

### 1. Base de datos

- [x] 1. Preparar el esquema H2 y las pruebas aisladas

  - **Requisitos** R10.
  - **Criterios** AC-10.1, AC-10.2, AC-10.3, AC-10.4, AC-10.5.
  - **Archivos** C `E/regresion.md`. M `src/main/resources/schema.sql`, `pom.xml`. C `T/WaitlistSchemaTest.java`
  - **Dependencias** Ninguna.
  - **Pruebas** Añadir soporte de pruebas Spring MVC y Security con alcance test. Ejecutar dos veces el esquema sobre una base temporal con datos. Intentar claves inválidas, estado ilegal y fin igual al inicio.
  - **Cierre** Existen ambas tablas, sus claves y los tres índices en el orden aprobado. Se rechazan registros inválidos. Las seis tablas previas conservan estructura y filas.

### 2. Lógica de negocio

- [x] 2. Centralizar RF-05 y recuperar la clave de reserva

  - **Requisitos** R7, R9, R12.
  - **Criterios** AC-7.1, AC-7.4, AC-9.2, AC-12.6.
  - **Archivos** C `J/AvailabilityPolicy.java`, `T/AvailabilityPolicyTest.java`. M `J/LabService.java`, `T/BusinessTestSupport.java`, `T/AvailabilitySqlTest.java`, `T/MaintenanceSqlTest.java`
  - **Dependencias** 1.
  - **Pruebas** Comparar reserve y reserveAndReturnId ante cruces, contiguos, mantenimiento y vencido sin cruce. Adaptar constructores y el doble JDBC para claves generadas. Ejecutar ReservationTest y AvailabilitySqlTest.
  - **Cierre** La API antigua sigue operativa. La nueva devuelve la clave real del INSERT. Ambas usan una sola regla de ocupación y el mismo bloqueo. La consulta pública permite comprobar ocupación sin insertar.

- [x] 3. Calcular turnos y proyectar historiales

  - **Requisitos** R2, R3, R4, R6, R7.
  - **Criterios** AC-2.1, AC-2.2, AC-2.3, AC-2.4, AC-3.1, AC-3.3, AC-4.4, AC-6.1, AC-7.8.
  - **Archivos** C `J/WaitlistQueries.java`, `T/WaitlistQueriesTest.java`
  - **Dependencias** 1.
  - **Pruebas** Probar en H2 empates, cruces parciales, anteriores no elegibles, mantenimiento, terminales y la cadena A–B–C donde A y C no se cruzan. Incluir competidores fuera del filtro de usuario.
  - **Cierre** Se obtiene posición antes de filtrar, nula en terminales e informativa en activas no elegibles. A y C pueden avanzar juntas si preceden a B. Las vistas respetan campos, privacidad y orden.

- [x] 4. Registrar altas y auditar operaciones de lista

  - **Requisitos** R1, R9, R10, R12.
  - **Criterios** AC-1.1, AC-1.2, AC-1.3, AC-1.4, AC-1.5, AC-1.6, AC-1.7, AC-9.1, AC-9.2, AC-9.5, AC-10.1, AC-12.4, AC-12.6.
  - **Archivos** C `J/WaitlistService.java`, `T/WaitlistServiceTest.java`
  - **Dependencias** 2, 3.
  - **Pruebas** Validar equipo ausente, fechas, alta libre u ocupada, mantenimiento, duplicado exacto, reinscripción y sexta activa. Inspeccionar auditoría y mensajes literales.
  - **Cierre** Se bloquea usuario antes de equipo y se revalida tras esperar. Cada alta válida deja una ACTIVA y un evento con actor e id. Los rechazos 400, 404 y 409 dejan cero escrituras.

- [x] 5. Seleccionar destinatarios y registrar lecturas

  - **Requisitos** R6.
  - **Criterios** AC-6.1, AC-6.2, AC-6.3, AC-6.4, AC-6.5, AC-6.6, AC-6.7, AC-6.8.
  - **Archivos** C `J/WaitlistNotifier.java`, `T/WaitlistNotificationTest.java`. M `J/WaitlistQueries.java`, `J/WaitlistService.java`
  - **Dependencias** 3, 4.
  - **Pruebas** Simular liberación parcial y total, competidora externa, intervalos contiguos y disparos repetidos. Leer como titular, tercero y con id ausente. Probar segundo marcado.
  - **Cierre** El notificador exige transacción existente, consulta todo rival directo y guarda el texto y fechas aprobados. Hay como máximo un aviso pendiente por entrada. Solo la primera lectura válida cambia read_at.

- [x] 6. Cancelar entradas propias y administrativas

  - **Requisitos** R4, R5, R6, R12.
  - **Criterios** AC-4.1, AC-4.2, AC-4.3, AC-4.4, AC-5.1, AC-5.2, AC-5.3, AC-5.4, AC-6.1, AC-6.6, AC-12.4.
  - **Archivos** M `J/WaitlistService.java`, `T/WaitlistServiceTest.java`. C `T/WaitlistCancellationTest.java`
  - **Dependencias** 5.
  - **Pruebas** Cancelar entrada ajena, terminal, primera y posterior. Usar dos sucesoras disjuntas, equipo ocupado y mantenimiento. Consultar turnos tras la baja.
  - **Cierre** Se valida titular antes de estado en la ruta propia. Quedan fecha, actor administrativo cuando corresponda y evento correcto. Solo la baja administrativa prioritaria avisa a nuevas elegibles. Las bajas rechazadas no escriben.

- [x] 7. Convertir una entrada respetando prioridad y disponibilidad

  - **Requisitos** R7, R9, R12.
  - **Criterios** AC-7.1, AC-7.2, AC-7.3, AC-7.4, AC-7.5, AC-7.6, AC-7.7, AC-7.8, AC-9.3, AC-9.4, AC-12.4, AC-12.6.
  - **Archivos** M `J/WaitlistService.java`. C `T/WaitlistConversionTest.java`
  - **Dependencias** 2, 3, 4.
  - **Pruebas** Probar turno posterior con aviso previo, empate, rival bloqueada, inicio alcanzado, terminal, mantenimiento y disponibilidad perdida. Contrastar motivo, titular y actor.
  - **Cierre** Bajo bloqueo de equipo y entrada se revalidan FIFO y RF-05. El éxito deja una PENDIENTE vinculada, entrada CONVERTIDA y evento del encargado en un commit. Conflictos devuelven 409 sin cambios.

### 3. Seguridad

- [x] 8. Restringir rutas por sesión, rol y CSRF

  - **Requisitos** R3, R4, R5, R6, R7, R12.
  - **Criterios** AC-3.2, AC-4.2, AC-5.4, AC-6.7, AC-7.7, AC-12.3.
  - **Archivos** M `J/SecurityConfig.java`. C `T/WaitlistSecurityTest.java`
  - **Dependencias** 1.
  - **Pruebas** Probar la cadena de filtros con rutas de prueba, sesiones de ambos roles y solicitudes anónimas con y sin token. Repetir sobre controladores reales en T09 y T10.
  - **Cierre** Anónimo recibe 401 incluso en POST sin token. Con sesión, rol incorrecto o CSRF inválido reciben 403. Se mantienen acceso público al inicio y obtención de CSRF.

### 4. Endpoints REST

- [x] 9. Exponer las cuatro operaciones del estudiante

  - **Requisitos** R1, R2, R4, R6, R12.
  - **Criterios** AC-1.1, AC-1.2, AC-1.3, AC-1.4, AC-1.5, AC-1.6, AC-1.7, AC-2.1, AC-2.2, AC-2.3, AC-2.4, AC-4.1, AC-4.2, AC-4.3, AC-4.4, AC-6.4, AC-6.5, AC-6.7, AC-12.3.
  - **Archivos** C `J/WaitlistController.java`, `T/WaitlistControllerTest.java`. M `T/WaitlistSecurityTest.java`
  - **Dependencias** 6, 8.
  - **Pruebas** Con MockMvc probar POST y GET de entries, cancelación y lectura bajo /api/waitlist. Enviar actor falsificado, id ajeno, fechas inválidas y token ausente.
  - **Cierre** El actor procede de la sesión. Altas devuelven 201, historial 200 y mutaciones sin cuerpo 204. Los errores 400, 401, 403, 404 y 409 respetan el contrato sin filtrar datos.

- [x] 10. Exponer la lista global, cancelación y conversión

  - **Requisitos** R3, R5, R7, R12.
  - **Criterios** AC-3.1, AC-3.2, AC-3.3, AC-5.1, AC-5.2, AC-5.3, AC-5.4, AC-7.1, AC-7.2, AC-7.3, AC-7.4, AC-7.5, AC-7.6, AC-7.7, AC-7.8, AC-12.3.
  - **Archivos** M `J/WaitlistController.java`, `T/WaitlistControllerTest.java`, `T/WaitlistSecurityTest.java`
  - **Dependencias** 7, 9.
  - **Pruebas** Probar GET y los POST cancel y convert bajo /api/admin/waitlist/entries con ambos roles. Verificar orden, nombres diferenciados, motivo y rechazo por turno.
  - **Cierre** Solo ENCARGADO recibe datos globales y puede mutar. GET devuelve 200, baja 204 y conversión 201 con reservation_id. Un intento fuera de turno devuelve 409.

- [x] 11. Extender catálogo y alertas existentes

  - **Requisitos** R6, R8, R11, R12.
  - **Criterios** AC-6.3, AC-6.4, AC-8.1, AC-8.2, AC-8.3, AC-11.1, AC-11.2, AC-11.3, AC-12.3.
  - **Archivos** M `J/LabService.java`, `J/PlanningService.java`, `J/WaitlistQueries.java`. C `T/WaitlistProjectionTest.java`
  - **Dependencias** 3, 5, 8.
  - **Pruebas** Consultar /api/equipment con y sin intervalo. Cruzar disponibilidad y conteo cero o positivo. Comparar dos GET /api/alerts antes y después de leer. Inspeccionar SQL y plan de índice.
  - **Cierre** El catálogo añade solo agregados de activas superpuestas y has_waitlist correcto. Una consulta adicional trae avisos propios pendientes al final sin reordenar los cinco tipos existentes ni escribir en GET.

### 5. Interfaz de usuario

- [x] 12. Incorporar inscripción, historial y avisos del estudiante

  - **Requisitos** R1, R2, R4, R6, R8, R11.
  - **Criterios** AC-1.1, AC-1.2, AC-1.3, AC-1.4, AC-1.5, AC-1.6, AC-1.7, AC-2.1, AC-2.2, AC-2.3, AC-2.4, AC-4.1, AC-4.2, AC-4.3, AC-4.4, AC-6.3, AC-6.4, AC-6.5, AC-8.1, AC-8.2, AC-8.3, AC-11.1.
  - **Archivos** M `U/index.html`, `U/app.js`, `U/style.css`. C `T/WaitlistSeleniumIT.java`
  - **Dependencias** 9, 11.
  - **Pruebas** Probar con datos preparados la primera alta con conteo cero, historial en mantenimiento, cancelación, lectura y conflicto de disponibilidad desde otra sesión.
  - **Cierre** Equipo libre permite reservar y equipo ocupado permite iniciar la cola. Se muestran turnos, estados y avisos propios. Tras cada respuesta se refrescan los datos afectados sin recargar la sesión.

- [x] 13. Añadir gestión de turnos del encargado

  - **Requisitos** R3, R5, R7.
  - **Criterios** AC-3.1, AC-3.2, AC-3.3, AC-5.1, AC-5.2, AC-5.3, AC-5.4, AC-7.1, AC-7.2, AC-7.3, AC-7.4, AC-7.5, AC-7.6, AC-7.7, AC-7.8.
  - **Archivos** M `U/index.html`, `U/app.js`, `U/style.css`, `T/WaitlistSeleniumIT.java`
  - **Dependencias** 10, 12.
  - **Pruebas** Abrir ambas sesiones, cancelar y convertir desde la vista global. Simular turno obsoleto y 409. Revisar textos y controles en ancho móvil y escritorio.
  - **Cierre** Solo el encargado ve la gestión global. Las terminales no ofrecen acciones. Ante un conflicto se indica la causa y se actualiza la lista sin repetir la operación.

### 6. Integración

- [x] 14. Conectar las liberaciones reales y la reactivación del equipo

  - **Requisitos** R5, R6, R11, R12.
  - **Criterios** AC-5.2, AC-6.1, AC-6.2, AC-6.6, AC-6.8, AC-11.1, AC-12.6.
  - **Archivos** M `J/LabService.java`, `J/PlanningService.java`, `T/BusinessTestSupport.java`, `T/AvailabilitySqlTest.java`, `T/MaintenanceSqlTest.java`. C `T/WaitlistReleaseTest.java`
  - **Dependencias** 5, 6, 11.
  - **Pruebas** Ejercitar cancelación, rechazo, devolución puntual, vencida y con daño. Resolver última incidencia y reactivar mediante saveEquipment. Verificar ausencia de ciclos en el contexto Spring.
  - **Cierre** Se captura vencimiento antes de DEVUELTO y se evalúa el estado final. Vencidos y reactivación revisan todo el equipo. Liberaciones ordinarias revisan cruces. No hay avisos duplicados por delegación ni ante bloqueos residuales.

- [x] 15. Verificar carreras y reversión de transacciones completas

  - **Requisitos** R1, R5, R6, R7, R9, R12.
  - **Criterios** AC-1.6, AC-1.7, AC-5.2, AC-6.2, AC-6.5, AC-6.6, AC-6.8, AC-7.2, AC-7.3, AC-7.4, AC-7.8, AC-9.1, AC-9.2, AC-9.3, AC-9.4, AC-9.5, AC-12.4.
  - **Archivos** C `T/WaitlistConcurrencyTest.java`, `T/WaitlistRollbackTest.java`
  - **Dependencias** 7, 14.
  - **Pruebas** Usar H2 real, conexiones independientes y barreras con tiempo límite. Competir por quinta plaza en equipos distintos, alta duplicada, lectura doble, avisos, dos conversiones y conversión contra baja o reserva directa. Forzar fallos de aviso, enlace y auditoría.
  - **Cierre** Otra conexión confirma máximo cinco activas, FIFO estable, un único ganador por conflicto y ninguna reserva huérfana. Las operaciones disjuntas pueden completarse. Un fallo revierte también el cambio desencadenante y su auditoría.

- [x] 16. Validar el recorrido completo con dos roles

  - **Requisitos** R1, R2, R3, R4, R5, R6, R7, R8, R11.
  - **Criterios** AC-1.1, AC-2.2, AC-3.1, AC-4.4, AC-5.2, AC-6.1, AC-6.3, AC-6.4, AC-6.8, AC-7.1, AC-7.2, AC-7.8, AC-8.3, AC-11.3.
  - **Archivos** M `T/WaitlistSeleniumIT.java`
  - **Dependencias** 13, 15.
  - **Pruebas** Ejecutar en navegador inscripción, liberación, aviso, lectura y conversión con sesiones independientes. Repetir con cancelación administrativa, devolución vencida y rival anterior.
  - **Cierre** Las vistas y las filas persistidas coinciden. Solo las personas prioritarias reciben avisos, el encargado no salta turnos y la reserva aparece en el flujo ordinario del titular.

### 7. Pruebas y regresión

- [x] 17. Ejecutar la regresión funcional y revisar cobertura

  - **Requisitos** R7, R8, R11, R12.
  - **Criterios** AC-7.4, AC-8.1, AC-11.3, AC-12.2, AC-12.3, AC-12.4, AC-12.6.
  - **Archivos** M `pom.xml`. C `T/WaitlistRegressionTest.java`. M `E/regresion.md`
  - **Dependencias** 16.
  - **Pruebas** Ejecutar mvn clean test y ./selenium.sh en entorno aislado. Comparar con la línea base previa a tarea 1. Incluir EquipmentTest, ReservationTest, LoanTest, MaintenanceSqlTest, AvailabilitySqlTest y SeleniumIT. Probar además renovaciones, alertas, acceso y catálogo sin cola.
  - **Cierre** Pasan suites existentes y nuevas sin omitir casos. JaCoCo informa por separado más de 80 % de líneas de LabService y de los métodos nuevos de WaitlistService. La revisión confirma API pública sin duplicar RF-05 y registra resultados de auditoría y seguridad.

- [x] 18. Medir latencia y cerrar la trazabilidad ejecutada

  - **Requisitos** R12.
  - **Criterios** AC-12.1, AC-12.5.
  - **Archivos** C `T/WaitlistPerformanceIT.java`, `E/rendimiento.md`, `E/resultados-aceptacion.md`
  - **Dependencias** 17.
  - **Pruebas** Con H2 en archivo y un usuario, calentar y medir 30 consultas por vista con 1 000 entradas. Medir /api/reservations bajo altas, bajas y consultas con carga equivalente a G08. Contrastar los 60 casos P con los informes obtenidos.
  - **Cierre** Cada consulta propia y global tarda menos de 500 ms. Reservas se degrada como máximo 10 % frente a G08 o tarda como máximo 200 ms si no hay referencia documentada para esa ruta. Se conservan entorno, muestras, máximos y resultado verificable de cada P.

## Evidencias

- [Resultados de los 60 criterios](evidencias-sdd/ejecucion/resultados-aceptacion.md)
- [Regresión y cobertura](evidencias-sdd/ejecucion/regresion.md)
- [Mediciones y límites de la comparación con G08](evidencias-sdd/ejecucion/rendimiento.md)
