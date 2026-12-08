# Organización y publicación en GitHub

Se recomienda un único repositorio privado hasta obtener autorización para su publicación. Nombre sugerido: `mujeres-celebran-la-vida`. Utilizar `Codigo_fuente` como raíz para que escritorio, móvil, API y base de datos compartan versión y documentación.

## Repositorio nuevo (sin historial anterior)

Crear un repositorio vacío en GitHub (sin README inicial). En PowerShell, dentro de `Codigo_fuente`:

```powershell
git init
git add .
git status
git commit -m "Entrega final del sistema de inventario"
git branch -M main
git remote add origin https://github.com/TU_USUARIO/mujeres-celebran-la-vida.git
git push -u origin main
```

Sustituir `TU_USUARIO` por el usuario u organización real. Revisar `git status` y los archivos antes de confirmar el commit. Si Git solicita identificación, configurar `git config user.name` y `git config user.email` con los datos reales del equipo.

## Repositorio existente (preferible si el equipo ya cuenta con historial)

Clonar el repositorio actual en otra carpeta, crear una rama `entrega-final` y copiar las carpetas organizadas de `Codigo_fuente` a esa copia. Revisar las versiones anteriores y retirar duplicados deliberadamente, sin borrar `.git`, sin `push --force` y sin reescribir commits. Ejecutar `git status`, `git diff`, `git add .`, `git commit -m "Organiza entrega final"` y `git push -u origin entrega-final`. Abrir una solicitud de incorporación de cambios (pull request) hacia `main` y solicitar la revisión del equipo. Después de las pruebas, crear una versión etiquetada `v1.0.0`.

## Qué no publicar

- Archivos de configuración con credenciales, copias de bases con datos reales, fotografías de clientes o beneficiarios, documentos de identificación ni registros técnicos.
- Carpetas `target`, `build`, `.dart_tool`, archivos locales del entorno de desarrollo e instaladores de terceros.
- Artículo con datos aún no aprobados o evidencias sin autorización.

El esquema SQL vacío es adecuado para el control de versiones. El `.gitignore` excluye resultados de compilación y archivos de configuración local. Revisar también el historial del repositorio anterior: quitar una contraseña de la versión actual no la elimina de los commits antiguos; si se publicó una credencial, cambiarla.

La entrega de Moodle puede contener el código fuente organizado en ZIP, los PDF, el artículo final y las fotografías autorizadas. No publicar fotografías de la clienta en el repositorio por defecto.
