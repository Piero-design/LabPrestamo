# Fase III · Línea base y resultados incrementales

16 de diciembre de 2026 · mejora-sdd · dd56ce071770e0e68616e5d189f01e46763f943d · macOS ARM64 · Maven 3.9.11

| Ejecución previa a T01 | Resultado |
|---|---|
| `mvn -B clean test` con JDK 17 | 55 correctas en 3,394 s de compilación y pruebas. LoanTest 19, EquipmentTest 10, ReservationTest 12, MaintenanceSqlTest 8 y AvailabilitySqlTest 6 |
| JaCoCo sobre LabService | 110 de 111 líneas, 99,10 % |
| `./selenium.sh -B` con JDK 25, Chrome 159 sin interfaz y H2 en memoria | 55 anteriores y 8 SeleniumIT correctas en 44,398 s |

Cero fallos, errores u omisiones. JAVA_HOME heredado apuntaba a una instalación ausente. Se seleccionó Java 17 para Maven y el script Selenium seleccionó el JDK predeterminado. Avisos de telemetría y CDP sin efecto en las pruebas.

## Cambios y justificación por commit local

Cada entrada corresponde al commit identificado por su tarea en el historial Git de este archivo. Los totales incrementales incluyen la regresión unitaria y SQL.

- **T01** · preservar datos con esquema idempotente y claves de lista. Maven test, 56 pruebas correctas, sin errores ni omisiones. WaitlistSchemaTest.repeatableSchema.

- **T02** · compartir RF-05 y obtener el id del propio INSERT sin buscar la última reserva. Maven test, 59 pruebas correctas, sin errores ni omisiones. AvailabilityPolicyTest.returnsInsertedKeyAndKeepsOrdinaryApi, overdueBlocksNonOverlapping, maintenanceIsIndependentOfOccupation y regresión SQL.

- **T03** · calcular FIFO por cruces directos antes de filtrar el historial. Maven test, 62 pruebas correctas, sin errores ni omisiones. WaitlistQueriesTest.directOverlapAndPrivacy, skipBlockedAndExpired, maintenanceAndTerminalHistory.

- **T04** · serializar altas por usuario y equipo para proteger cupo y auditoría. Maven test, 65 pruebas correctas, sin errores ni omisiones. WaitlistServiceTest.rejectedWithoutWriting, maintenanceDuplicateLimitAndHistory, occupiedAndAtomicAudit.

- **T05** · comprobar pendientes bajo bloqueo para evitar avisos duplicados y exigir lectura del titular. Maven test, 67 pruebas correctas, sin errores ni omisiones. WaitlistNotificationTest.mandatoryAndReadOnce, competitorsOutsideEventAndRollback.

- **T06** · validar titularidad antes del estado y avisar solo tras baja administrativa prioritaria. Maven test, 70 pruebas correctas, sin errores ni omisiones. WaitlistCancellationTest.ownershipBeforeStatusAndRecalculation, adminFreesTwoIntervals, noNoticeForBlockedOrSecondary.

### Verificación de cierre de T07

La compilación limpia con Java 17 pasó 74 pruebas, incluidas las 55 originales. JaCoCo registró 115/116 líneas de LabService (99,14 %). La medición de WaitlistService se mantiene en T17.

En dos ejecuciones de `./selenium.sh -B` pasaron 7/8 pruebas de navegador. SeleniumIT.validReservation, línea 107, agotó 15 segundos al buscar #my-reservations tbody después de confirmar el guardado. Se reprodujo el mismo timeout en una copia aislada de dd56ce07 con `./selenium.sh -B -Dit.test=SeleniumIT#validReservation`. La última ejecución completa de T07 pasó 74/74 y 8/8 sin cambiar la interfaz ni la prueba. Intermitencia previa pendiente de diagnóstico, causa sin confirmar.

- **T07** · revalidar prioridad y disponibilidad en la misma transacción para evitar conversiones fuera de turno. Maven test, 74 pruebas correctas, sin errores ni omisiones. WaitlistConversionTest.tiesAndPreviousNoticeCannotOverridePriority, blockedEarlierAndContiguousDoNotCompete, rejectsMissingCancelledMaintenanceAndExpired, failedAuditRollsBackReservationAndLink.

- **T08** · distinguir sesión ausente de rol o CSRF inválidos en la lista. Maven test, 76 pruebas correctas, sin errores ni omisiones. WaitlistSecurityTest.publicAndAnonymous, csrfAndRoles.

- **T09** · usar identidad de sesión y limitar el historial y las acciones al titular. Maven test, 79 pruebas correctas, sin errores ni omisiones. WaitlistControllerTest.sessionOwnsEntry, invalidAndUnknown, notificationOwnerOnly y WaitlistSecurityTest.csrfAndRoles.

- **T10** · separar gestión administrativa y exigir conversión con prioridad. Maven test, 80 pruebas correctas, sin errores ni omisiones. WaitlistControllerTest.adminCannotSkipPriority y WaitlistSecurityTest.csrfAndRoles.

- **T11** · exponer solo conteos en catálogo y anexar avisos propios sin alterar alertas anteriores. Maven test, 82 pruebas correctas, sin errores ni omisiones. WaitlistProjectionTest.aggregateOnly, appendOwnUnreadOnly con EXPLAIN de H2.

- **T12** · permitir la primera inscripción y refrescar entradas y alertas del titular. Maven test, 82 pruebas correctas, sin errores ni omisiones. WaitlistSeleniumIT.studentHistoryAndRead y staleAvailability, 2 de 2 con activación DOM de botones visibles y habilitados tras clics nativos intermitentes, segunda sesión de encargado y aviso preparado en H2.

### Verificación de cierre de T13

En mejora-sdd, `./selenium.sh -B` ejecutó 82 pruebas Maven y 11 de navegador (8 SeleniumIT y 3 WaitlistSeleniumIT) sin fallos, errores ni omisiones. JaCoCo registró 116/117 líneas de LabService (99,15 %). Se mantiene el antecedente de SeleniumIT.validReservation aunque pasó en esta ejecución.

Las pruebas nuevas activan botones visibles y habilitados mediante el DOM de Chrome. Verifican resultados en pantalla y H2, sin certificar la precisión de clics físicos. Se comprobaron controles y textos de las tarjetas del encargado en escritorio y con ancho emulado de 390 px. Se prepararon avisos en H2 para aislar la lectura de la integración de liberaciones prevista en T14.

- **T13** · permitir al encargado resolver turnos y refrescar la lista ante conflictos sin repetir acciones. Maven test, 82 pruebas correctas, sin errores ni omisiones. WaitlistSeleniumIT.administrativeLifecycle y assertFits, dos sesiones, rechazo FIFO, baja concurrente, conversión y limpieza de identidad al salir.

## Cierre de T14 a T18 · 16 de diciembre de 2026

La ejecución final de `./selenium.sh -o -B` con Java 25.0.2, macOS ARM64 y Chrome 159 completó 107 pruebas Surefire, 12 de navegador y una de rendimiento. No hubo fallos, errores ni omisiones. Se conservan las 55 pruebas iniciales y las 8 de navegador de la línea base. Para repetir con descarga de dependencias se puede omitir `-o`.

- **T14**. Se validaron cancelación, rechazo, devolución y reactivación. La prueba de daño prepara un préstamo ya entregado y un intervalo futuro superpuesto. La delegación de PlanningService en LabService mantiene un único disparo.
- **T15**. Las pruebas con transacciones independientes cubren el quinto cupo, empates, inscripciones, avisos, lecturas, conversiones y cambios durante la espera del bloqueo. Restricciones temporales de H2 fuerzan fallos en aviso, enlace y auditoría. Después se comprueba el estado persistido.
- **T16**. Dos sesiones de Chrome verifican devolución vencida, aviso, lectura, conversión y reserva pendiente. El recorrido administrativo comprueba prioridad y baja. Se mantienen las limitaciones de clics DOM indicadas en T13.
- **T17**. Se reprodujo el timeout histórico de SEL-04 en una ejecución intermedia. La espera del reemplazo de la tarjeta tras guardar no bastó. La prueba activa Mis reservas por el DOM tras comprobar que el botón es visible y está habilitado. Este paso no certifica el clic físico. Se conservaron las aserciones de estado, motivo y persistencia. La ejecución final pasó. Chrome emitió un aviso de compatibilidad CDP.
- **T18**. Se aisló la configuración de datos de las pruebas SQL para evitar que reemplazara la base de la aplicación. Se descartó la medición inicial en memoria. La prueba exige que DATABASE_PATH() devuelva una ruta y conserva [las muestras HTTP](rendimiento.md). G08 no aporta un perfil de carga reproducible ni una línea base de reservas. La comparación usa el umbral alternativo bajo la carga local descrita.

### JaCoCo y revisión de API

| Clase | Líneas cubiertas | Porcentaje |
|---|---:|---:|
| LabService | 132/133 | 99,25 % |
| WaitlistService | 82/85 | 96,47 % |

La configuración evalúa por clase. WaitlistService.Entry se contabiliza aparte con 3/3. Los informes se regeneran en `target/site/jacoco/`. WaitlistService llama a los métodos públicos occupied y reserveAndReturnId. AvailabilityPolicy.blockers concentra RF-05. El bloqueo del equipo precede a la comprobación de prioridad y disponibilidad. La bandeja añade una consulta de pendientes por usuario y el plan H2 usa IDX_WAITLIST_NOTIF_USER.

Las pruebas HTTP verifican sesión, rol, pertenencia y CSRF. Se revisaron los eventos CREAR_LISTA_ESPERA, CANCELAR_LISTA_ESPERA y CONVERTIR_LISTA_ESPERA con actor, entidad LISTA_ESPERA, id textual y detalle. Los fallos transaccionales no dejan eventos ni reservas parciales. Véase la [matriz de resultados](resultados-aceptacion.md).
