# LabPréstamo Plus — Guía de instalación y ejecución

## 1. Descripción

LabPréstamo Plus es una plataforma web para la gestión integral de recursos tecnológicos y equipos de laboratorio. Centraliza inventario, disponibilidad, reservas, préstamos, devoluciones, mantenimiento, reportes y trazabilidad.

## 2. Requisitos previos

- Windows 10/11, Linux o macOS.
- JDK 17 o superior (recomendado JDK 21).
- Apache Maven 3.6.3 o superior.
- Navegador actualizado (Chrome, Edge o Firefox).
- Conexión a Internet en la primera ejecución para descargar dependencias Maven.

Comprobar instalaciones:

```bash
java -version
mvn -version
```

## 3. Ejecutar en Windows

1. Descomprime `LabPrestamo-Plus.zip` en una carpeta sin caracteres especiales, por ejemplo `C:\Proyectos\LabPrestamo-Plus`.
2. Instala JDK 17+ y Maven si aún no los tienes.
3. Abre la carpeta del proyecto.
4. Haz doble clic en `INICIAR_WINDOWS.bat`, o abre PowerShell en esa carpeta y ejecuta:

```powershell
mvn spring-boot:run
```

5. Espera el mensaje de inicio de Spring Boot.
6. Abre en el navegador: http://localhost:8080

## 4. Ejecutar en Linux/macOS

Desde la raíz del proyecto:

```bash
chmod +x ejecutar.sh
./ejecutar.sh
```

Alternativa multiplataforma:

```bash
mvn spring-boot:run
```

## 5. Cuentas de demostración

| Rol | Usuario | Contraseña |
|---|---|---|
| Estudiante | `estudiante` | `Estudiante123!` |
| Estudiante | `estudiante2` | `Estudiante123!` |
| Encargado | `encargado` | `Encargado123!` |

Son credenciales académicas de demostración. No reutilizarlas en producción.

## 6. Módulos incluidos

1. **Autenticación y roles:** inicio/cierre de sesión y autorización de operaciones.
2. **Inventario:** catálogo, registro, edición y estado operativo/mantenimiento.
3. **Disponibilidad y reservas:** consulta por intervalo, solicitud, validación de solapamientos y cancelación.
4. **Gestión de préstamos:** aprobación/rechazo, entrega, devolución y condición del equipo.
5. **Incidencias y mantenimiento:** reporte por estudiantes o encargados, prioridad, seguimiento y resolución. Al registrar una incidencia el equipo pasa a mantenimiento; al resolver la última incidencia abierta se habilita nuevamente. Una incidencia resuelta no se reabre: se registra otra si aparece una nueva falla.
6. **Panel general:** indicadores de equipos, solicitudes pendientes, préstamos activos/vencidos e incidencias abiertas.
7. **Reportes:** filtros por fecha y estado, resumen y exportación CSV.
8. **Auditoría:** registro de eventos de incidencias y cambios de su ciclo de vida (la ampliación inicial no pretende ser una auditoría normativa completa).

## 7. Recorrido de demostración

1. Inicia sesión como `estudiante`.
2. En Equipos y disponibilidad, consulta un intervalo futuro y solicita una reserva.
3. Cierra sesión e ingresa como `encargado`.
4. En Gestión de préstamos, aprueba la solicitud.
5. Cuando comience el intervalo reservado, registra la entrega y condición inicial.
6. Registra la devolución y condición final.
7. En Incidencias y mantenimiento, reporta una incidencia de un equipo.
8. Como encargado, cambia su estado a En proceso y luego Resuelto, describiendo la solución.
9. Revisa Panel general, Reportes y Auditoría.

## 8. Base de datos y persistencia

La aplicación utiliza H2 en modo archivo. Los datos se guardan dentro de `data/` y sobreviven al reinicio. No borres esa carpeta si deseas conservar los registros. Para respaldo, detén la aplicación y copia la carpeta `data/` completa. Para restaurar, detén la aplicación y reemplaza la carpeta por la copia.

El esquema agrega las tablas `maintenance_ticket` y `audit_event`, además de campos de ubicación y número de serie para equipos. El esquema se aplica al inicio con `schema.sql`.

## 9. Pruebas

Pruebas unitarias:

```bash
mvn clean test
```

Suite Selenium (requiere navegador compatible y configuración del entorno):

```bash
./selenium.sh
```

En Windows se puede ejecutar:

```powershell
mvn -Pselenium verify
```

No declares que las pruebas pasaron sin ejecutar los comandos en tu propio entorno y guardar los reportes resultantes.

## 10. Solución de problemas

- **`java` no se reconoce:** instala JDK 17+ y agrega `JAVA_HOME\bin` al `PATH`.
- **`mvn` no se reconoce:** instala Maven y agrega su carpeta `bin` al `PATH`.
- **Puerto 8080 ocupado:** inicia con `mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8081` y abre http://localhost:8081.
- **No carga la página:** revisa la consola donde ejecutaste Maven y espera a que Spring Boot indique que inició.
- **No aparecen datos:** revisa que la inicialización de datos demo se haya ejecutado y que la base H2 sea accesible.
- **No puedes resolver una incidencia:** inicia sesión como `encargado`; la actualización del estado es una operación administrativa.

## 11. Alcance y limitaciones

Esta versión es una ampliación académica del repositorio base. Incluye panel, gestión de incidencias y trazabilidad de incidencias. El calendario visual avanzado, notificaciones por correo, lectura real de QR, exportación PDF/XLSX y auditoría exhaustiva de cada operación quedan como mejoras futuras y no deben presentarse como implementadas. Las credenciales demo son públicas. Antes de un despliegue real se requiere endurecimiento de seguridad, gestión de secretos, HTTPS, política de respaldos y revisión de privacidad.

## 12. Tecnologías

Java 17+, Spring Boot 4.0.3, Spring Security, JDBC, H2, HTML5, CSS y JavaScript. No requiere Node.js ni compilación del frontend.
