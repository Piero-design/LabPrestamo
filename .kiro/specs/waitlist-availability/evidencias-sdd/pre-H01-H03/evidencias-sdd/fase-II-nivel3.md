# Nivel 3 · Matriz de trazabilidad prevista

Rosa et al. (2026) según el marco del proyecto · [Diseño](../design.md) · [Fuente aprobada](../requirements.md)

La [revisión anterior](revision-final.md) informa 51 criterios. El inventario de encabezados AC del archivo aprobado arroja 58 criterios en 12 requisitos. Distribución de R1 a R12 en orden creciente de requisito: 7, 4, 3, 4, 4, 7, 7, 3, 5, 5, 3, 6. No se excluye ni añade ningún criterio. SHA-256 de la fuente conservada `1f9ed474b4b6ebafcdc1e586b37855e8418a4e443959843fad0a3dd8058afc9b`.

Cada P identifica una prueba prevista o revisión técnica. La cobertura de esta tabla es documental. No hay resultados de ejecución.

| Requisito | Criterio | Componente principal | Prueba | Comprobación prevista |
|---|---|---|---|---|
| R1 | AC-1.1 | WaitlistService | P-1.1 | Alta válida, hora del servidor y posición ausente en tabla |
| R1 | AC-1.2 | WaitlistService | P-1.2 | Inicio actual o pasado y fin no posterior dan 400 sin alta |
| R1 | AC-1.3 | WaitlistService | P-1.3 | Equipo inexistente da 404 |
| R1 | AC-1.4 | WaitlistService | P-1.4 | Operativo libre da 409 |
| R1 | AC-1.5 | WaitlistService | P-1.5 | Mantenimiento sin reserva admite alta sin aviso |
| R1 | AC-1.6 | WaitlistService | P-1.6 | Duplicado activo da 409 y terminal permite nueva alta si sigue ocupado |
| R1 | AC-1.7 | WaitlistService | P-1.7 | Sexta alta da 409 con texto exacto |
| R2 | AC-2.1 | WaitlistQueries | P-2.1 | Tres estados propios con campos completos y sin ajenos |
| R2 | AC-2.2 | WaitlistQueries | P-2.2 | Empate de fecha se resuelve por id, terminales sin turno |
| R2 | AC-2.3 | WaitlistQueries | P-2.3 | Mantenimiento conserva la posición |
| R2 | AC-2.4 | WaitlistQueries | P-2.4 | Historial del más reciente al más antiguo |
| R3 | AC-3.1 | WaitlistQueries | P-3.1 | Dos usuarios y equipos con ambos nombres y turnos |
| R3 | AC-3.2 | SecurityConfig | P-3.2 | Estudiante recibe 403 en GET global |
| R3 | AC-3.3 | WaitlistQueries | P-3.3 | Verificar orden por código, fecha e id |
| R4 | AC-4.1 | WaitlistService | P-4.1 | Baja propia registra estado, fecha y evento |
| R4 | AC-4.2 | WaitlistService | P-4.2 | Intento ajeno da 403 sin escritura |
| R4 | AC-4.3 | WaitlistService | P-4.3 | Ambos estados terminales dan 409 |
| R4 | AC-4.4 | WaitlistService | P-4.4 | Segundo pasa a primero solo en el grupo exacto |
| R5 | AC-5.1 | WaitlistService | P-5.1 | Baja registra encargado, fecha y evento |
| R5 | AC-5.2 | WaitlistService + WaitlistNotifier | P-5.2 | Primera libre avisa al sucesor una vez, ocupada, en mantenimiento o no primera no avisa |
| R5 | AC-5.3 | WaitlistService | P-5.3 | Repetición y convertida dan 409 |
| R5 | AC-5.4 | SecurityConfig | P-5.4 | Estudiante recibe 403 al cancelar por ruta administrativa |
| R6 | AC-6.1 | WaitlistNotifier | P-6.1 | Liberar por los tres estados y reactivar equipo, comprobar primero por grupo y excluir bloqueo residual |
| R6 | AC-6.2 | WaitlistNotifier | P-6.2 | Forzar error del aviso y verificar reversión del estado origen |
| R6 | AC-6.3 | PlanningService | P-6.3 | GET devuelve solo pendientes propios con campos y texto exactos |
| R6 | AC-6.4 | WaitlistService | P-6.4 | POST registra hora y excluye aviso del siguiente GET |
| R6 | AC-6.5 | WaitlistService | P-6.5 | Segunda lectura da 409 sin alterar hora |
| R6 | AC-6.6 | WaitlistService | P-6.6 | Dos disparos concurrentes dejan un pendiente por entrada |
| R6 | AC-6.7 | WaitlistService | P-6.7 | Id ausente da 404 y ajeno 403 sin mutación |
| R7 | AC-7.1 | WaitlistService + LabService | P-7.1 | Verificar titular, intervalo, motivo y estado PENDIENTE |
| R7 | AC-7.2 | WaitlistService + LabService | P-7.2 | Enlace a clave real, fecha y estado CONVERTIDA |
| R7 | AC-7.3 | WaitlistService + LabService | P-7.3 | Reserva competidora ganadora deja entrada activa y devuelve 409 |
| R7 | AC-7.4 | WaitlistService + LabService | P-7.4 | Inspeccionar bloqueo y RF-05 pública, forzar fallo posterior y comprobar reversión conjunta |
| R7 | AC-7.5 | WaitlistService + LabService | P-7.5 | Terminales dan 409 sin reserva |
| R7 | AC-7.6 | WaitlistService + LabService | P-7.6 | Inicio exacto y fin pasado dan 409 con texto literal |
| R7 | AC-7.7 | SecurityConfig | P-7.7 | Estudiante recibe 403 al convertir |
| R8 | AC-8.1 | LabService + WaitlistQueries | P-8.1 | Cruces parciales cuentan, contiguas y terminales se excluyen |
| R8 | AC-8.2 | LabService + WaitlistQueries | P-8.2 | Inspeccionar JSON sin identidad de participantes |
| R8 | AC-8.3 | LabService + WaitlistQueries | P-8.3 | Cruzar disponibilidad y conteo cero o positivo en las cuatro combinaciones |
| R9 | AC-9.1 | WaitlistService + LabService | P-9.1 | Dos altas simultáneas producen turnos 1 y 2 incluso con reloj fijo |
| R9 | AC-9.2 | WaitlistService + LabService | P-9.2 | Liberar mientras espera el bloqueo da 409 al releer, salvo mantenimiento |
| R9 | AC-9.3 | WaitlistService + LabService | P-9.3 | Inicio alcanzado durante espera da 409 |
| R9 | AC-9.4 | WaitlistService + LabService | P-9.4 | Mantenimiento da 409 con mensaje exacto |
| R9 | AC-9.5 | WaitlistService + LabService | P-9.5 | Desde cuatro activas competir en equipos distintos y terminar con cinco |
| R10 | AC-10.1 | schema.sql | P-10.1 | Verificar identidad, claves foráneas, estados e intervalo y unicidad activa por servicio |
| R10 | AC-10.2 | schema.sql | P-10.2 | Comprobar claves, copia temporal, longitud y lectura nula |
| R10 | AC-10.3 | schema.sql | P-10.3 | Consultar metadatos de los tres índices y orden de columnas |
| R10 | AC-10.4 | schema.sql | P-10.4 | Ejecutar esquema dos veces conservando filas |
| R10 | AC-10.5 | schema.sql | P-10.5 | Comparar estructura de las seis tablas previas |
| R11 | AC-11.1 | PlanningService + WaitlistQueries | P-11.1 | Comprobar LISTA_ESPERA al final con mensaje de AC-6.3 |
| R11 | AC-11.2 | PlanningService + WaitlistQueries | P-11.2 | Contar una consulta adicional filtrada e inspeccionar plan con idx_waitlist_notif_user |
| R11 | AC-11.3 | PlanningService + WaitlistQueries | P-11.3 | Comparar prefijo de cinco tipos anteriores y repetir GET sin escritura |
| R12 | AC-12.1 | WaitlistQueries | P-12.1 | Ambas vistas por debajo de 500 ms con mil filas y un usuario |
| R12 | AC-12.2 | LabService + WaitlistService | P-12.2 | JaCoCo superior a 80 % en LabService y en métodos nuevos de WaitlistService |
| R12 | AC-12.3 | SecurityConfig | P-12.3 | Todas las rutas sin sesión dan 401, incluso POST sin token |
| R12 | AC-12.4 | WaitlistService | P-12.4 | Verificar acción, entidad, id textual, actor y detalle de alta, ambas bajas y conversión |
| R12 | AC-12.5 | LabService | P-12.5 | Medir /api/reservations con actividad de cola, degradación máxima 10 % frente a G08 o máximo 200 ms sin referencia |
| R12 | AC-12.6 | WaitlistService | P-12.6 | Revisar llamadas públicas y ausencia de predicado RF-05 duplicado |
