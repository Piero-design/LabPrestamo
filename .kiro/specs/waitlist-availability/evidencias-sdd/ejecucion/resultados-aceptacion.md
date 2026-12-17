# Resultados de aceptación

Ejecución local del 16 de diciembre de 2026. Cada fila enlaza el caso de la matriz con las suites ejecutadas o la revisión indicada. Los 60 casos agrupan pruebas y comprobaciones de código.

## Evidencia de ejecución

| Suite | Pruebas correctas |
|---|---:|
| AvailabilityPolicyTest | 3 |
| AvailabilitySqlTest | 6 |
| EquipmentTest | 10 |
| LoanTest | 19 |
| MaintenanceSqlTest | 8 |
| ReservationTest | 12 |
| SeleniumIT | 8 |
| WaitlistCancellationTest | 3 |
| WaitlistConcurrencyTest | 9 |
| WaitlistControllerTest | 4 |
| WaitlistConversionTest | 4 |
| WaitlistNotificationTest | 2 |
| WaitlistPerformanceIT | 1 |
| WaitlistProjectionTest | 2 |
| WaitlistQueriesTest | 3 |
| WaitlistRegressionTest | 1 |
| WaitlistReleaseTest | 11 |
| WaitlistRollbackTest | 4 |
| WaitlistSchemaTest | 1 |
| WaitlistSecurityTest | 2 |
| WaitlistSeleniumIT | 4 |
| WaitlistServiceTest | 3 |

## Trazabilidad

| Caso | Comprobación | Evidencia | Resultado |
|---|---|---|---|
| P-1.1 | Alta válida, hora del servidor y posición ausente en tabla | [WaitlistServiceTest](../../../../../src/test/java/pe/labprestamo/WaitlistServiceTest.java), [WaitlistControllerTest](../../../../../src/test/java/pe/labprestamo/WaitlistControllerTest.java), [WaitlistSchemaTest](../../../../../src/test/java/pe/labprestamo/WaitlistSchemaTest.java) | Conforme |
| P-1.2 | Inicio actual o pasado y fin no posterior dan 400 sin alta | [WaitlistServiceTest](../../../../../src/test/java/pe/labprestamo/WaitlistServiceTest.java), [WaitlistControllerTest](../../../../../src/test/java/pe/labprestamo/WaitlistControllerTest.java) | Conforme |
| P-1.3 | Equipo inexistente da 404 | [WaitlistServiceTest](../../../../../src/test/java/pe/labprestamo/WaitlistServiceTest.java) | Conforme |
| P-1.4 | Operativo libre da 409 | [WaitlistServiceTest](../../../../../src/test/java/pe/labprestamo/WaitlistServiceTest.java), [WaitlistSeleniumIT](../../../../../src/test/java/pe/labprestamo/WaitlistSeleniumIT.java), [WaitlistConcurrencyTest](../../../../../src/test/java/pe/labprestamo/WaitlistConcurrencyTest.java) | Conforme |
| P-1.5 | Mantenimiento sin reserva admite alta sin aviso | [WaitlistServiceTest](../../../../../src/test/java/pe/labprestamo/WaitlistServiceTest.java) | Conforme |
| P-1.6 | Duplicado activo da 409 y terminal permite nueva alta si sigue ocupado | [WaitlistServiceTest](../../../../../src/test/java/pe/labprestamo/WaitlistServiceTest.java), [WaitlistConcurrencyTest](../../../../../src/test/java/pe/labprestamo/WaitlistConcurrencyTest.java) | Conforme |
| P-1.7 | Sexta alta da 409 con texto exacto | [WaitlistServiceTest](../../../../../src/test/java/pe/labprestamo/WaitlistServiceTest.java), [WaitlistConcurrencyTest](../../../../../src/test/java/pe/labprestamo/WaitlistConcurrencyTest.java) | Conforme |
| P-2.1 | Tres estados propios con campos completos y sin ajenos | [WaitlistQueriesTest](../../../../../src/test/java/pe/labprestamo/WaitlistQueriesTest.java), [WaitlistControllerTest](../../../../../src/test/java/pe/labprestamo/WaitlistControllerTest.java), [WaitlistSeleniumIT](../../../../../src/test/java/pe/labprestamo/WaitlistSeleniumIT.java) | Conforme |
| P-2.2 | Cruce parcial y empate por id, excluir anteriores bloqueadas para candidatas elegibles, conservar posición informativa y terminales sin turno | [WaitlistQueriesTest](../../../../../src/test/java/pe/labprestamo/WaitlistQueriesTest.java), [WaitlistConversionTest](../../../../../src/test/java/pe/labprestamo/WaitlistConversionTest.java) | Conforme |
| P-2.3 | Mantenimiento conserva la posición | [WaitlistQueriesTest](../../../../../src/test/java/pe/labprestamo/WaitlistQueriesTest.java) | Conforme |
| P-2.4 | Historial del más reciente al más antiguo | [WaitlistQueriesTest](../../../../../src/test/java/pe/labprestamo/WaitlistQueriesTest.java) | Conforme |
| P-3.1 | Dos usuarios y equipos con ambos nombres y turnos | [WaitlistQueriesTest](../../../../../src/test/java/pe/labprestamo/WaitlistQueriesTest.java), [WaitlistControllerTest](../../../../../src/test/java/pe/labprestamo/WaitlistControllerTest.java), [WaitlistSeleniumIT](../../../../../src/test/java/pe/labprestamo/WaitlistSeleniumIT.java) | Conforme |
| P-3.2 | Estudiante recibe 403 en GET global | [WaitlistSecurityTest](../../../../../src/test/java/pe/labprestamo/WaitlistSecurityTest.java) | Conforme |
| P-3.3 | Verificar orden por código, fecha e id | [WaitlistQueriesTest](../../../../../src/test/java/pe/labprestamo/WaitlistQueriesTest.java) | Conforme |
| P-4.1 | Baja propia registra estado, fecha y evento | [WaitlistCancellationTest](../../../../../src/test/java/pe/labprestamo/WaitlistCancellationTest.java) | Conforme |
| P-4.2 | Intento ajeno da 403 sin escritura | [WaitlistCancellationTest](../../../../../src/test/java/pe/labprestamo/WaitlistCancellationTest.java), [WaitlistControllerTest](../../../../../src/test/java/pe/labprestamo/WaitlistControllerTest.java) | Conforme |
| P-4.3 | Ambos estados terminales dan 409 | [WaitlistCancellationTest](../../../../../src/test/java/pe/labprestamo/WaitlistCancellationTest.java) | Conforme |
| P-4.4 | Baja propia adelanta a competidoras superpuestas y mantiene turnos disjuntos | [WaitlistCancellationTest](../../../../../src/test/java/pe/labprestamo/WaitlistCancellationTest.java), [WaitlistQueriesTest](../../../../../src/test/java/pe/labprestamo/WaitlistQueriesTest.java) | Conforme |
| P-5.1 | Baja registra encargado, fecha y evento | [WaitlistCancellationTest](../../../../../src/test/java/pe/labprestamo/WaitlistCancellationTest.java) | Conforme |
| P-5.2 | Baja de primera elegible libera dos sucesoras contiguas, sin duplicados ni avisos en mantenimiento, ocupación o baja sin prioridad | [WaitlistCancellationTest](../../../../../src/test/java/pe/labprestamo/WaitlistCancellationTest.java), [WaitlistSeleniumIT](../../../../../src/test/java/pe/labprestamo/WaitlistSeleniumIT.java), [WaitlistRollbackTest](../../../../../src/test/java/pe/labprestamo/WaitlistRollbackTest.java) | Conforme |
| P-5.3 | Repetición y convertida dan 409 | [WaitlistCancellationTest](../../../../../src/test/java/pe/labprestamo/WaitlistCancellationTest.java) | Conforme |
| P-5.4 | Estudiante recibe 403 al cancelar por ruta administrativa | [WaitlistSecurityTest](../../../../../src/test/java/pe/labprestamo/WaitlistSecurityTest.java) | Conforme |
| P-6.1 | Probar tres liberaciones y reactivación, comparar cruces parciales incluso con competidoras fuera del filtro del evento y excluir bloqueos residuales | [WaitlistReleaseTest](../../../../../src/test/java/pe/labprestamo/WaitlistReleaseTest.java), [WaitlistNotificationTest](../../../../../src/test/java/pe/labprestamo/WaitlistNotificationTest.java) | Conforme |
| P-6.2 | Forzar error del aviso y verificar reversión del estado origen | [WaitlistRollbackTest](../../../../../src/test/java/pe/labprestamo/WaitlistRollbackTest.java) | Conforme |
| P-6.3 | GET devuelve solo pendientes propios con campos y texto exactos | [WaitlistNotificationTest](../../../../../src/test/java/pe/labprestamo/WaitlistNotificationTest.java), [WaitlistProjectionTest](../../../../../src/test/java/pe/labprestamo/WaitlistProjectionTest.java) | Conforme |
| P-6.4 | POST registra hora y excluye aviso del siguiente GET | [WaitlistNotificationTest](../../../../../src/test/java/pe/labprestamo/WaitlistNotificationTest.java), [WaitlistControllerTest](../../../../../src/test/java/pe/labprestamo/WaitlistControllerTest.java), [WaitlistSeleniumIT](../../../../../src/test/java/pe/labprestamo/WaitlistSeleniumIT.java) | Conforme |
| P-6.5 | Segunda lectura da 409 sin alterar hora | [WaitlistNotificationTest](../../../../../src/test/java/pe/labprestamo/WaitlistNotificationTest.java), [WaitlistConcurrencyTest](../../../../../src/test/java/pe/labprestamo/WaitlistConcurrencyTest.java) | Conforme |
| P-6.6 | Dos disparos concurrentes dejan un pendiente por entrada | [WaitlistConcurrencyTest](../../../../../src/test/java/pe/labprestamo/WaitlistConcurrencyTest.java), [WaitlistReleaseTest](../../../../../src/test/java/pe/labprestamo/WaitlistReleaseTest.java) | Conforme |
| P-6.7 | Id ausente da 404 y ajeno 403 sin mutación | [WaitlistControllerTest](../../../../../src/test/java/pe/labprestamo/WaitlistControllerTest.java), [WaitlistNotificationTest](../../../../../src/test/java/pe/labprestamo/WaitlistNotificationTest.java) | Conforme |
| P-6.8 | Devolver vencido sin cruce futuro, avisar a dos prioritarias disjuntas, excluir rivales, otro equipo, daño y avisos pendientes. Comparar con devolución puntual y forzar rollback | [WaitlistReleaseTest](../../../../../src/test/java/pe/labprestamo/WaitlistReleaseTest.java), [WaitlistRollbackTest](../../../../../src/test/java/pe/labprestamo/WaitlistRollbackTest.java), [WaitlistSeleniumIT](../../../../../src/test/java/pe/labprestamo/WaitlistSeleniumIT.java) | Conforme |
| P-7.1 | Verificar prioridad, titular, intervalo, motivo y estado PENDIENTE | [WaitlistConversionTest](../../../../../src/test/java/pe/labprestamo/WaitlistConversionTest.java) | Conforme |
| P-7.2 | Enlace a clave real, fecha y estado CONVERTIDA | [WaitlistConversionTest](../../../../../src/test/java/pe/labprestamo/WaitlistConversionTest.java), [WaitlistSeleniumIT](../../../../../src/test/java/pe/labprestamo/WaitlistSeleniumIT.java) | Conforme |
| P-7.3 | Reserva competidora ganadora deja entrada activa y devuelve 409 | [WaitlistConversionTest](../../../../../src/test/java/pe/labprestamo/WaitlistConversionTest.java), [WaitlistConcurrencyTest](../../../../../src/test/java/pe/labprestamo/WaitlistConcurrencyTest.java) | Conforme |
| P-7.4 | Inspeccionar bloqueo y revalidación de FIFO y RF-05 pública, forzar fallo posterior y comprobar reversión conjunta | [WaitlistConversionTest](../../../../../src/test/java/pe/labprestamo/WaitlistConversionTest.java), [WaitlistRollbackTest](../../../../../src/test/java/pe/labprestamo/WaitlistRollbackTest.java) | Conforme |
| P-7.5 | Terminales dan 409 sin reserva | [WaitlistConversionTest](../../../../../src/test/java/pe/labprestamo/WaitlistConversionTest.java) | Conforme |
| P-7.6 | Inicio exacto y fin pasado dan 409 con texto literal | [WaitlistConversionTest](../../../../../src/test/java/pe/labprestamo/WaitlistConversionTest.java) | Conforme |
| P-7.7 | Estudiante recibe 403 al convertir | [WaitlistSecurityTest](../../../../../src/test/java/pe/labprestamo/WaitlistSecurityTest.java) | Conforme |
| P-7.8 | Intentar primero la posterior con aviso previo y cruce parcial, esperar 409 sin cambios. Probar empate por id, anterior no elegible, contigüidad y dos conversiones concurrentes | [WaitlistConversionTest](../../../../../src/test/java/pe/labprestamo/WaitlistConversionTest.java), [WaitlistConcurrencyTest](../../../../../src/test/java/pe/labprestamo/WaitlistConcurrencyTest.java), [WaitlistSeleniumIT](../../../../../src/test/java/pe/labprestamo/WaitlistSeleniumIT.java) | Conforme |
| P-8.1 | Cruces parciales cuentan, contiguas y terminales se excluyen | [WaitlistProjectionTest](../../../../../src/test/java/pe/labprestamo/WaitlistProjectionTest.java) | Conforme |
| P-8.2 | Inspeccionar JSON sin identidad de participantes | [WaitlistProjectionTest](../../../../../src/test/java/pe/labprestamo/WaitlistProjectionTest.java) | Conforme |
| P-8.3 | Cruzar disponibilidad y conteo cero o positivo en las cuatro combinaciones | [WaitlistProjectionTest](../../../../../src/test/java/pe/labprestamo/WaitlistProjectionTest.java), [WaitlistRegressionTest](../../../../../src/test/java/pe/labprestamo/WaitlistRegressionTest.java) | Conforme |
| P-9.1 | Dos altas simultáneas parcialmente superpuestas producen turnos 1 y 2 incluso con reloj fijo | [WaitlistConcurrencyTest](../../../../../src/test/java/pe/labprestamo/WaitlistConcurrencyTest.java) | Conforme |
| P-9.2 | Liberar mientras espera el bloqueo da 409 al releer, salvo mantenimiento | [WaitlistConcurrencyTest](../../../../../src/test/java/pe/labprestamo/WaitlistConcurrencyTest.java), [WaitlistServiceTest](../../../../../src/test/java/pe/labprestamo/WaitlistServiceTest.java) | Conforme |
| P-9.3 | Inicio alcanzado durante espera da 409 | [WaitlistConcurrencyTest](../../../../../src/test/java/pe/labprestamo/WaitlistConcurrencyTest.java), [WaitlistConversionTest](../../../../../src/test/java/pe/labprestamo/WaitlistConversionTest.java) | Conforme |
| P-9.4 | Mantenimiento da 409 con mensaje exacto | [WaitlistConversionTest](../../../../../src/test/java/pe/labprestamo/WaitlistConversionTest.java) | Conforme |
| P-9.5 | Desde cuatro activas competir en equipos distintos y terminar con cinco | [WaitlistConcurrencyTest](../../../../../src/test/java/pe/labprestamo/WaitlistConcurrencyTest.java) | Conforme |
| P-10.1 | Verificar identidad, claves foráneas, estados e intervalo y unicidad activa por servicio | [WaitlistSchemaTest](../../../../../src/test/java/pe/labprestamo/WaitlistSchemaTest.java), [WaitlistServiceTest](../../../../../src/test/java/pe/labprestamo/WaitlistServiceTest.java) | Conforme |
| P-10.2 | Comprobar claves, copia temporal, longitud y lectura nula | [WaitlistSchemaTest](../../../../../src/test/java/pe/labprestamo/WaitlistSchemaTest.java), [WaitlistNotificationTest](../../../../../src/test/java/pe/labprestamo/WaitlistNotificationTest.java) | Conforme |
| P-10.3 | Consultar metadatos de los tres índices y orden de columnas | [WaitlistSchemaTest](../../../../../src/test/java/pe/labprestamo/WaitlistSchemaTest.java) | Conforme |
| P-10.4 | Ejecutar esquema dos veces conservando filas | [WaitlistSchemaTest](../../../../../src/test/java/pe/labprestamo/WaitlistSchemaTest.java) | Conforme |
| P-10.5 | Comparar estructura de las seis tablas previas | [WaitlistSchemaTest](../../../../../src/test/java/pe/labprestamo/WaitlistSchemaTest.java) | Conforme |
| P-11.1 | Comprobar LISTA_ESPERA al final con mensaje de AC-6.3 | [WaitlistProjectionTest](../../../../../src/test/java/pe/labprestamo/WaitlistProjectionTest.java), [WaitlistReleaseTest](../../../../../src/test/java/pe/labprestamo/WaitlistReleaseTest.java) | Conforme |
| P-11.2 | Contar una consulta adicional filtrada e inspeccionar plan con idx_waitlist_notif_user | [WaitlistProjectionTest](../../../../../src/test/java/pe/labprestamo/WaitlistProjectionTest.java) | Conforme |
| P-11.3 | Comparar prefijo de cinco tipos anteriores y repetir GET sin escritura | [WaitlistProjectionTest](../../../../../src/test/java/pe/labprestamo/WaitlistProjectionTest.java) | Conforme |
| P-12.1 | Ambas vistas por debajo de 500 ms con mil filas y un usuario | [WaitlistPerformanceIT](../../../../../src/test/java/pe/labprestamo/WaitlistPerformanceIT.java), [Muestras](rendimiento.md) | Conforme |
| P-12.2 | JaCoCo superior a 80 % en LabService y en métodos nuevos de WaitlistService | [Revisión JaCoCo](regresion.md) | Conforme |
| P-12.3 | Todas las rutas sin sesión dan 401, incluso POST sin token | [WaitlistSecurityTest](../../../../../src/test/java/pe/labprestamo/WaitlistSecurityTest.java) | Conforme |
| P-12.4 | Verificar acción, entidad, id textual, actor y detalle de alta, ambas bajas y conversión | [WaitlistServiceTest](../../../../../src/test/java/pe/labprestamo/WaitlistServiceTest.java), [WaitlistCancellationTest](../../../../../src/test/java/pe/labprestamo/WaitlistCancellationTest.java), [WaitlistConversionTest](../../../../../src/test/java/pe/labprestamo/WaitlistConversionTest.java), [WaitlistRollbackTest](../../../../../src/test/java/pe/labprestamo/WaitlistRollbackTest.java) | Conforme |
| P-12.5 | Medir /api/reservations con actividad de cola, degradación máxima 10 % frente a G08 o máximo 200 ms sin referencia | [WaitlistPerformanceIT](../../../../../src/test/java/pe/labprestamo/WaitlistPerformanceIT.java), [Muestras](rendimiento.md) | Conforme |
| P-12.6 | Revisar llamadas públicas y ausencia de predicado RF-05 duplicado | [Revisión API](regresion.md) | Conforme |
