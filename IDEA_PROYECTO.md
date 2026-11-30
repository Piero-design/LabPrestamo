# LabPréstamo Plus — Idea del proyecto

## Descripción del proyecto

LabPréstamo es una plataforma web orientada a la gestión integral de los recursos tecnológicos y equipos de laboratorio de una institución educativa. Su finalidad es centralizar y optimizar los procesos de inventario, reserva, préstamo, devolución y mantenimiento de equipos, proporcionando un control organizado, seguro y trazable de cada recurso.

La plataforma permite a los estudiantes consultar la disponibilidad de los equipos y realizar solicitudes de reserva, mientras que los encargados administran los recursos, autorizan los préstamos, registran las entregas y devoluciones y supervisan el estado de los equipos.

Además, incorpora herramientas de seguimiento, generación de reportes estadísticos, historial de movimientos y alertas para facilitar la toma de decisiones y reducir pérdidas, retrasos y problemas relacionados con la administración de los recursos.

## Módulos funcionales

1. **Autenticación y control de acceso:** inicio y cierre de sesión y autorización por roles.
2. **Inventario de equipos:** catálogo, registro, edición, clasificación, estado operativo y mantenimiento.
3. **Disponibilidad y reservas:** consulta por intervalo, solicitud y prevención de reservas superpuestas.
4. **Gestión de préstamos:** aprobación, rechazo, entrega, devolución y condición del equipo.
5. **Incidencias y mantenimiento:** reporte de fallas, prioridad, seguimiento y resolución.
6. **Panel general:** indicadores de equipos, reservas pendientes, préstamos activos/vencidos e incidencias abiertas.
7. **Reportes:** filtros por fechas y estado, resumen y exportación CSV.
8. **Auditoría:** historial de eventos del módulo de incidencias y responsables.

## Roles

- **Estudiante:** consulta equipos, disponibilidad y sus reservas; solicita préstamos y reporta incidencias.
- **Encargado:** administra inventario, atiende solicitudes, registra movimientos, gestiona mantenimiento y consulta indicadores, reportes y auditoría.

## Procesos principales

- Solicitud y aprobación de reserva.
- Entrega y devolución de equipos.
- Reporte, seguimiento y resolución de incidencias.

## Tecnologías

Java 17+, Spring Boot, Spring Security, JDBC, H2, HTML, CSS y JavaScript.

## Evolución futura

Calendario visual avanzado, notificaciones por correo, lectura QR real, exportación PDF/XLSX y auditoría completa de todas las operaciones. Estas funciones son propuestas futuras, no funcionalidades incluidas en la versión actual.
