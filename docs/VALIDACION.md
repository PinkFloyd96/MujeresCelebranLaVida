# Validación de la entrega

Los resultados que se detallan a continuación son los esperados. Completar después de ejecutar las pruebas en una base de prueba y en el equipo Windows de destino. No utilizar datos personales reales en las evidencias académicas.

| Prueba | Resultado esperado | Fecha / evidencia / estado |
|---|---|---|
| Instalación y primer inicio de sesión | Acceso directo creado, API disponible e inicio de sesión sin terminal | Pendiente |
| Cerrar y volver a abrir | Los datos persisten; el puerto 8080 se libera al cerrar | Pendiente |
| Contraseña incorrecta y usuario inactivo | Acceso denegado | Pendiente |
| Consulta por API | GET permitido tras iniciar sesión, POST devuelve 403, sin token devuelve 401 | Pendiente |
| Artículo individual | Cantidad 1, código único, fotografía opcional | Pendiente |
| Donación | Dos líneas, saldos y movimientos correctos | Pendiente |
| Préstamo | 10 unidades; devolver 3; saldo pendiente 7 | Pendiente |
| Devolución deteriorada | Devolver 2; saldo pendiente 5; 2 en REPARACION | Pendiente |
| Stock insuficiente | Ninguna salida supera el saldo | Pendiente |
| Reserva | Cancelar libera el saldo; completar genera entrega | Pendiente |
| Historial | Intervalo inclusivo; abrir ficha; fecha legible | Pendiente |
| Reportes | Gráficos y exportación de datos correctos | Pendiente |
| Móvil | flutter analyze, flutter test, ejecución en Chrome y registro reflejado en el escritorio | Pendiente |
| Fotografías | JPG/PNG/WebP, opcionales, persistencia tras reiniciar | Pendiente |
| Copia de seguridad | Base y fotos restauradas en un entorno separado | Pendiente |

Revisión estática realizada: lectura de los proyectos, comprobación del contrato REST, análisis sintáctico de archivos Java y verificación de integridad de los archivos. Compilación y validación en Windows todavía pendientes.

## Verificación durante la preparación

El asistente ejecuta `VerificacionInstalacion` contra una base temporal identificada y vacía: fechas, autenticación, catálogos, altas, edición, donación con dos líneas, préstamo y devoluciones parciales, reparación, reservas, entregas, rechazo de excesos, historial, fotografías, exportaciones y restricción del rol Consulta. Después consulta los modelos con una cuenta de la base de trabajo. Los registros se conservan en la carpeta local `logs`. Una prueba fallida detiene el reemplazo del programa.

Estas pruebas se incluyen en el código; no se consideran aprobadas hasta ejecutarlas. La comprobación visual de todas las pantallas, el cierre y reapertura del acceso directo y Flutter siguen siendo pruebas de aceptación necesarias.

## Validación posterior a la reunión con la ONG

Comprobar la matriz de aceptación de `03_Anexo_validacion_clienta.md`. La prueba automatizada de instalación incluye correlativos MU/EL, cédula obligatoria, historial de tercero y dos fotografías. La compilación completa y la revisión visual de Windows y Flutter no han sido ejecutadas en el entorno de preparación de esta revisión.
