# Nivel 3 · Matriz de trazabilidad prevista

Rosa et al. (2026) según el marco del proyecto · [Diseño](../design.md) · [Fuente actualizada](../requirements.md)

12 requisitos y 60 criterios tras [H-01 a H-03](fase-II-nivel4.md). Distribución por requisito en orden ascendente de R1 a R12 — 7, 4, 3, 4, 4, 8, 8, 3, 5, 5, 3, 6. SHA-256 de requirements.md `2914d73638518d8ca932cafd8bbbf4a71030e78e77c54f3849154be875359c6b`.

[Plan incremental](../tasks.md) · [Matriz anterior a la planificación](pre-tasks/fase-II-nivel3.md)

La última columna vincula cada criterio con las tareas que lo implementan o verifican. T18 consolida los resultados de toda la matriz. Cada P identifica una prueba prevista o revisión técnica. La cobertura de esta tabla es documental. No hay resultados de ejecución.

| Requisito | Criterio | Componente principal | Prueba | Comprobación prevista | Tareas previstas |
|---|---|---|---|---|---|
| R1 | AC-1.1 | WaitlistService | P-1.1 | Alta válida, hora del servidor y posición ausente en tabla | T04, T09, T12, T16 |
| R1 | AC-1.2 | WaitlistService | P-1.2 | Inicio actual o pasado y fin no posterior dan 400 sin alta | T04, T09, T12 |
| R1 | AC-1.3 | WaitlistService | P-1.3 | Equipo inexistente da 404 | T04, T09, T12 |
| R1 | AC-1.4 | WaitlistService | P-1.4 | Operativo libre da 409 | T04, T09, T12 |
| R1 | AC-1.5 | WaitlistService | P-1.5 | Mantenimiento sin reserva admite alta sin aviso | T04, T09, T12 |
| R1 | AC-1.6 | WaitlistService | P-1.6 | Duplicado activo da 409 y terminal permite nueva alta si sigue ocupado | T04, T09, T12, T15 |
| R1 | AC-1.7 | WaitlistService | P-1.7 | Sexta alta da 409 con texto exacto | T04, T09, T12, T15 |
| R2 | AC-2.1 | WaitlistQueries | P-2.1 | Tres estados propios con campos completos y sin ajenos | T03, T09, T12 |
| R2 | AC-2.2 | WaitlistQueries | P-2.2 | Cruce parcial y empate por id, excluir anteriores bloqueadas para candidatas elegibles, conservar posición informativa y terminales sin turno | T03, T09, T12, T16 |
| R2 | AC-2.3 | WaitlistQueries | P-2.3 | Mantenimiento conserva la posición | T03, T09, T12 |
| R2 | AC-2.4 | WaitlistQueries | P-2.4 | Historial del más reciente al más antiguo | T03, T09, T12 |
| R3 | AC-3.1 | WaitlistQueries | P-3.1 | Dos usuarios y equipos con ambos nombres y turnos | T03, T10, T13, T16 |
| R3 | AC-3.2 | SecurityConfig | P-3.2 | Estudiante recibe 403 en GET global | T08, T10, T13 |
| R3 | AC-3.3 | WaitlistQueries | P-3.3 | Verificar orden por código, fecha e id | T03, T10, T13 |
| R4 | AC-4.1 | WaitlistService | P-4.1 | Baja propia registra estado, fecha y evento | T06, T09, T12 |
| R4 | AC-4.2 | WaitlistService | P-4.2 | Intento ajeno da 403 sin escritura | T06, T08, T09, T12 |
| R4 | AC-4.3 | WaitlistService | P-4.3 | Ambos estados terminales dan 409 | T06, T09, T12 |
| R4 | AC-4.4 | WaitlistService | P-4.4 | Baja propia adelanta a competidoras superpuestas y mantiene turnos disjuntos | T03, T06, T09, T12, T16 |
| R5 | AC-5.1 | WaitlistService | P-5.1 | Baja registra encargado, fecha y evento | T06, T10, T13 |
| R5 | AC-5.2 | WaitlistService + WaitlistNotifier | P-5.2 | Baja de primera elegible libera dos sucesoras contiguas, sin duplicados ni avisos en mantenimiento, ocupación o baja sin prioridad | T06, T10, T13, T14, T15, T16 |
| R5 | AC-5.3 | WaitlistService | P-5.3 | Repetición y convertida dan 409 | T06, T10, T13 |
| R5 | AC-5.4 | SecurityConfig | P-5.4 | Estudiante recibe 403 al cancelar por ruta administrativa | T06, T08, T10, T13 |
| R6 | AC-6.1 | WaitlistNotifier | P-6.1 | Probar tres liberaciones y reactivación, comparar cruces parciales incluso con competidoras fuera del filtro del evento y excluir bloqueos residuales | T03, T05, T06, T14, T16 |
| R6 | AC-6.2 | WaitlistNotifier | P-6.2 | Forzar error del aviso y verificar reversión del estado origen | T05, T14, T15 |
| R6 | AC-6.3 | PlanningService | P-6.3 | GET devuelve solo pendientes propios con campos y texto exactos | T05, T11, T12, T16 |
| R6 | AC-6.4 | WaitlistService | P-6.4 | POST registra hora y excluye aviso del siguiente GET | T05, T09, T11, T12, T16 |
| R6 | AC-6.5 | WaitlistService | P-6.5 | Segunda lectura da 409 sin alterar hora | T05, T09, T12, T15 |
| R6 | AC-6.6 | WaitlistService | P-6.6 | Dos disparos concurrentes dejan un pendiente por entrada | T05, T06, T14, T15 |
| R6 | AC-6.7 | WaitlistService | P-6.7 | Id ausente da 404 y ajeno 403 sin mutación | T05, T08, T09 |
| R6 | AC-6.8 | LabService + WaitlistNotifier + WaitlistQueries | P-6.8 | Devolver vencido sin cruce futuro, avisar a dos prioritarias disjuntas, excluir rivales, otro equipo, daño y avisos pendientes. Comparar con devolución puntual y forzar rollback | T05, T14, T15, T16 |
| R7 | AC-7.1 | WaitlistService + LabService | P-7.1 | Verificar prioridad, titular, intervalo, motivo y estado PENDIENTE | T02, T07, T10, T13, T16 |
| R7 | AC-7.2 | WaitlistService + LabService | P-7.2 | Enlace a clave real, fecha y estado CONVERTIDA | T07, T10, T13, T15, T16 |
| R7 | AC-7.3 | WaitlistService + LabService | P-7.3 | Reserva competidora ganadora deja entrada activa y devuelve 409 | T07, T10, T13, T15 |
| R7 | AC-7.4 | WaitlistService + LabService | P-7.4 | Inspeccionar bloqueo y revalidación de FIFO y RF-05 pública, forzar fallo posterior y comprobar reversión conjunta | T02, T07, T10, T13, T15, T17 |
| R7 | AC-7.5 | WaitlistService + LabService | P-7.5 | Terminales dan 409 sin reserva | T07, T10, T13 |
| R7 | AC-7.6 | WaitlistService + LabService | P-7.6 | Inicio exacto y fin pasado dan 409 con texto literal | T07, T10, T13 |
| R7 | AC-7.7 | SecurityConfig | P-7.7 | Estudiante recibe 403 al convertir | T07, T08, T10, T13 |
| R7 | AC-7.8 | WaitlistService + WaitlistQueries + LabService | P-7.8 | Intentar primero la posterior con aviso previo y cruce parcial, esperar 409 sin cambios. Probar empate por id, anterior no elegible, contigüidad y dos conversiones concurrentes | T03, T07, T10, T13, T15, T16 |
| R8 | AC-8.1 | LabService + WaitlistQueries | P-8.1 | Cruces parciales cuentan, contiguas y terminales se excluyen | T11, T12, T17 |
| R8 | AC-8.2 | LabService + WaitlistQueries | P-8.2 | Inspeccionar JSON sin identidad de participantes | T11, T12 |
| R8 | AC-8.3 | LabService + WaitlistQueries | P-8.3 | Cruzar disponibilidad y conteo cero o positivo en las cuatro combinaciones | T11, T12, T16 |
| R9 | AC-9.1 | WaitlistService + LabService | P-9.1 | Dos altas simultáneas parcialmente superpuestas producen turnos 1 y 2 incluso con reloj fijo | T04, T15 |
| R9 | AC-9.2 | WaitlistService + LabService | P-9.2 | Liberar mientras espera el bloqueo da 409 al releer, salvo mantenimiento | T02, T04, T15 |
| R9 | AC-9.3 | WaitlistService + LabService | P-9.3 | Inicio alcanzado durante espera da 409 | T07, T15 |
| R9 | AC-9.4 | WaitlistService + LabService | P-9.4 | Mantenimiento da 409 con mensaje exacto | T07, T15 |
| R9 | AC-9.5 | WaitlistService + LabService | P-9.5 | Desde cuatro activas competir en equipos distintos y terminar con cinco | T04, T15 |
| R10 | AC-10.1 | schema.sql | P-10.1 | Verificar identidad, claves foráneas, estados e intervalo y unicidad activa por servicio | T01, T04 |
| R10 | AC-10.2 | schema.sql | P-10.2 | Comprobar claves, copia temporal, longitud y lectura nula | T01 |
| R10 | AC-10.3 | schema.sql | P-10.3 | Consultar metadatos de los tres índices y orden de columnas | T01 |
| R10 | AC-10.4 | schema.sql | P-10.4 | Ejecutar esquema dos veces conservando filas | T01 |
| R10 | AC-10.5 | schema.sql | P-10.5 | Comparar estructura de las seis tablas previas | T01 |
| R11 | AC-11.1 | PlanningService + WaitlistQueries | P-11.1 | Comprobar LISTA_ESPERA al final con mensaje de AC-6.3 | T11, T12, T14 |
| R11 | AC-11.2 | PlanningService + WaitlistQueries | P-11.2 | Contar una consulta adicional filtrada e inspeccionar plan con idx_waitlist_notif_user | T11 |
| R11 | AC-11.3 | PlanningService + WaitlistQueries | P-11.3 | Comparar prefijo de cinco tipos anteriores y repetir GET sin escritura | T11, T16, T17 |
| R12 | AC-12.1 | WaitlistQueries | P-12.1 | Ambas vistas por debajo de 500 ms con mil filas y un usuario | T18 |
| R12 | AC-12.2 | LabService + WaitlistService | P-12.2 | JaCoCo superior a 80 % en LabService y en métodos nuevos de WaitlistService | T17 |
| R12 | AC-12.3 | SecurityConfig | P-12.3 | Todas las rutas sin sesión dan 401, incluso POST sin token | T08, T09, T10, T11, T17 |
| R12 | AC-12.4 | WaitlistService | P-12.4 | Verificar acción, entidad, id textual, actor y detalle de alta, ambas bajas y conversión | T04, T06, T07, T15, T17 |
| R12 | AC-12.5 | LabService | P-12.5 | Medir /api/reservations con actividad de cola, degradación máxima 10 % frente a G08 o máximo 200 ms sin referencia | T18 |
| R12 | AC-12.6 | WaitlistService | P-12.6 | Revisar llamadas públicas y ausencia de predicado RF-05 duplicado | T02, T04, T07, T14, T17 |

## Implementación por tarea

Usar la columna de tareas para cruzar cada criterio con los métodos reales. Clases en src/main/java/pe/labprestamo y pruebas en src/test/java/pe/labprestamo. Cobertura parcial hasta cerrar las demás tareas asociadas.

| Tarea | Archivos y métodos | Pruebas ejecutadas |
|---|---|---|
| T01 | src/main/resources/schema.sql · waitlist_entry, waitlist_notification, índices AC-10.3 · pom.xml | WaitlistSchemaTest.repeatableSchema |
| T02 | AvailabilityPolicy.java · blockers, occupied. LabService.java · equipment, occupied, reserve, reserveAndReturnId, checkAvailability | AvailabilityPolicyTest.returnsInsertedKeyAndKeepsOrdinaryApi, overdueBlocksNonOverlapping, maintenanceIsIndependentOfOccupation y regresión SQL |
| T03 | WaitlistQueries.java · history, all, priority y proyección RANKED | WaitlistQueriesTest.directOverlapAndPrivacy, skipBlockedAndExpired, maintenanceAndTerminalHistory |
| T04 | WaitlistService.java · enlist, lockEquipment, audit | WaitlistServiceTest.rejectedWithoutWriting, maintenanceDuplicateLimitAndHistory, occupiedAndAtomicAudit |
| T05 | WaitlistNotifier.java · reevaluateInterval, reevaluateAll, notifyEligible. WaitlistQueries.java · unread. WaitlistService.java · markRead | WaitlistNotificationTest.mandatoryAndReadOnce, competitorsOutsideEventAndRollback |
| T06 | WaitlistService.java · lockEntry, cancelByStudent, cancelByAdmin, cancel, hasPriority | WaitlistCancellationTest.ownershipBeforeStatusAndRecalculation, adminFreesTwoIntervals, noNoticeForBlockedOrSecondary |
| T07 | WaitlistService.java · convert, requireFuture, lockEntry, hasPriority, audit. LabService.java · occupied, reserveAndReturnId | WaitlistConversionTest.tiesAndPreviousNoticeCannotOverridePriority, blockedEarlierAndContiguousDoNotCompete, rejectsMissingCancelledMaintenanceAndExpired, failedAuditRollsBackReservationAndLink |
| T08 | SecurityConfig.java · security | WaitlistSecurityTest.publicAndAnonymous, csrfAndRoles |
| T09 | WaitlistController.java · enlist, history, fields, cancel, read | WaitlistControllerTest.sessionOwnsEntry, invalidAndUnknown, notificationOwnerOnly y WaitlistSecurityTest.csrfAndRoles |
| T10 | WaitlistController.java · all, cancelAsAdmin, convert | WaitlistControllerTest.adminCannotSkipPriority y WaitlistSecurityTest.csrfAndRoles |
| T11 | LabService.java · equipment. PlanningService.java · alerts. WaitlistQueries.java · unread, UNREAD | WaitlistProjectionTest.aggregateOnly, appendOwnUnreadOnly con EXPLAIN de H2 |
| T12 | static/index.html, style.css y app.js · loadEquipment, loadWaitlist, waitAction, loadAlerts, showLogin | WaitlistSeleniumIT.studentHistoryAndRead y staleAvailability, 2 de 2 con activación DOM de botones visibles y habilitados tras clics nativos intermitentes, segunda sesión de encargado y aviso preparado en H2 |
| T13 | static/index.html, style.css y app.js · signedIn, waitPath, loadWaitlist, waitAction, showLogin | WaitlistSeleniumIT.administrativeLifecycle y assertFits, dos sesiones, rechazo FIFO, baja concurrente, conversión y limpieza de identidad al salir |
