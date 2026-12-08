# Mujeres Celebran la Vida
## Anexo de requisitos — validación con la organización

**Objeto:** incorporar las observaciones surgidas durante la presentación del sistema a la representante de la ONG. Se mantienen los requisitos originales de inventario, stock, recepción, préstamos, devoluciones, entregas, reservas, reportes, permisos y trazabilidad.

| ID | Solicitud | Criterio de aceptación |
|---|---|---|
| RF-01 | Código por categoría | Al seleccionar Muebles, se sugiere MU-0001; para Electrodomésticos, EL-0001. Se admite edición manual. |
| RF-02 | Correlativos independientes | Crear otro mueble sugiere MU-0002 sin modificar el correlativo de electrodomésticos. No se admiten duplicados nuevos. |
| RF-03 | Historial del tercero | Consultar donaciones recibidas, entregas definitivas, préstamos, devoluciones y reservas vinculadas al tercero; abrir el artículo desde el historial. |
| RF-04 | Fotografías múltiples | Conservar y consultar varias imágenes de un mismo artículo. |
| RF-05 | Fotografías en el registro | Adjuntar imágenes opcionales al crear o editar un artículo y al añadir un artículo a una donación. |
| RF-06 | Búsqueda de terceros | Escribir parte del nombre o de la cédula y mostrar coincidencias por nombre. |
| RF-07 | Alta contextual del tercero | Registrar un tercero desde donaciones, préstamos, reservas y entregas, sin abandonar la operación. |
| RF-08 | Cédula obligatoria | Rechazar altas sin documento y altas duplicadas con la misma cédula; completar los registros anteriores antes de una nueva operación. |
| RF-09 | Búsqueda de artículos | Buscar por código, descripción, marca, modelo, serie, categoría y ubicación, entre otros campos disponibles. |
| RM-01 | Legibilidad | Mejorar el contraste de encabezados, textos, filtros y formularios. |
| RM-02 | Identidad institucional | Utilizar una variante del logo con letras blancas sobre el encabezado oscuro. |
| RNF-01 | Instalación y arranque | Conservar el asistente gráfico, el respaldo previo, la verificación automática y el acceso directo. |
| RNF-02 | Validación | Ejecutar las pruebas sobre una base temporal y comprobar visualmente los flujos en Windows antes de entregar a la organización. |

### Decisiones técnicas y de uso

- Los prefijos se conservan en `categoria_codigo`; si dos categorías requieren las mismas letras, se agrega un sufijo numérico al segundo prefijo. Los códigos previos no se renombran. La sugerencia se obtiene de la API; el servidor comprueba duplicados al guardar, incluyendo altas concurrentes. La sugerencia no es una reserva: ante un conflicto, solicitar otro código.
- Se reutiliza `tercero.documento`. No se inventan documentos para los registros históricos ni se eliminan terceros. La API exige documento para altas, ediciones y nuevas donaciones, préstamos, entregas y reservas. Se permiten puntos, espacios y guiones; la comparación de duplicados ignora dichos separadores. Para familias e instituciones se registra el documento del representante. Confirmar esta última regla con la ONG. No se valida el dígito verificador de la cédula ni la identidad de su titular.
- Las devoluciones y el cierre de reservas existentes no se bloquean por faltar el documento, a fin de no impedir la regularización de operaciones históricas.
- La tabla `fotografia` conserva una relación de uno a muchos. Las imágenes nuevas se guardan mediante la API; en escritorio se admiten JPG y PNG de hasta 4 MB cada uno. Una falla de carga no vuelve a registrar la donación ni altera el stock; el sistema avisa y permite agregar las fotografías desde la edición de la ficha. Las rutas históricas que apuntan a archivos inexistentes no pueden recuperarse automáticamente.
- El perfil Consulta conserva acceso de lectura. El perfil operativo puede registrar terceros; la edición de terceros queda reservada a inventario y administración.
- No se publican cédulas, datos de donantes y receptores, imágenes privadas, contraseñas ni respaldos de producción en GitHub.

### Guía complementaria de uso

**Artículos:** elegir la categoría, comprobar el código sugerido, completar descripción, ubicación y tipo de control; añadir las fotografías si corresponde y guardar. Para ver las imágenes ya registradas, entrar en la ficha y seleccionar «Ver fotografías»; para agregar otras, utilizar «Editar información».

**Donaciones:** buscar al donante por nombre o cédula, seleccionar una coincidencia o pulsar «Registrar tercero». Añadir cada artículo a la donación con sus datos y fotografías opcionales; confirmar la donación completa.

**Terceros:** abrir el menú «Terceros», buscar por nombre o cédula y seleccionar «Ver historial» o hacer doble clic en la fila. Filtrar por tipo de operación y abrir el artículo si se necesita más información.

### Estado de validación

Se realizó análisis sintáctico Java. La compilación completa, el funcionamiento contra PostgreSQL, la compilación Flutter y la prueba visual de instalación y operaciones quedan pendientes de ejecución en el equipo de destino. El asistente de instalación conserva las verificaciones automáticas y se ampliaron las pruebas de aceptación con correlativos por categoría, documento obligatorio, historial de terceros y múltiples fotografías.
