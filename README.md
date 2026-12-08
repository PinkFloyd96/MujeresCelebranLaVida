# Mujeres Celebran la Vida

Mujeres Celebran la Vida es una aplicación de gestión de inventario desarrollada para facilitar el control de artículos, stock, donaciones, entregas, préstamos, devoluciones y movimientos, manteniendo la trazabilidad de los recursos de la organización.

Sistema de gestión de inventario, donaciones, préstamos, devoluciones, entregas y reservas de la ONG.

- `desktop/`: interfaz JavaFX (JDK 21, JavaFX 21.0.2, Maven).
- `api/`: Spring Boot 3.5.6, JDBC y PostgreSQL. Único servicio compartido.
- `mobile/`: Flutter/Dart, cliente HTTP. Demostración local en Chrome.
- `database/`: esquema vacío y migraciones.
- `docs/`: requisitos y documentación.
- `instalacion/`: preparación de la instalación local en Windows.

## Instalación
Consultar la guía técnica. En Windows, abrir `instalacion/Instalar o actualizar.vbs` una sola vez con JDK 21 x64, PostgreSQL y conexión para resolver dependencias Maven. No requiere Maven ni terminal para el uso cotidiano después de la preparación.

La API escucha en 127.0.0.1:8080 por defecto. No publicar directamente en Internet. No subir datos reales, fotografías de beneficiarios, credenciales, archivos de configuración local ni respaldos al repositorio.

El asistente gráfico comprueba la compilación, respalda la base existente y verifica las operaciones en una base temporal antes de sustituir el programa. La cuenta PostgreSQL necesita permiso de creación de bases de datos. Las comprobaciones de ejecución deben completarse en Windows; consultar `docs/VALIDACION.md`.
