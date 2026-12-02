# Aplicativo de Nota de Ingreso a Almacén para Empresa Importadora Automotriz

Proyecto académico GDI 2026. Aplicación de escritorio desarrollada con Java 21, Swing, JDBC y PostgreSQL 18. La distribución final 1.1.0 incluye un motor PostgreSQL privado y prepara automáticamente una base local durante la instalación.

## 1. Ejecutar desde el código fuente

1. Extrae el proyecto y abre la carpeta `NotaIngreso_Java_Escritorio` en Visual Studio Code.
2. Para compilar desde el código se requiere JDK 21 x64 o superior en `PATH` (`java -version`, `javac -version`).
3. Ejecuta `ABRIR_APP.bat`. El script compila las clases Java y usa el controlador pgJDBC 42.7.14 de `lib/`.
4. La ejecución directa desde el código fuente es el modo de desarrollo: si no existe `postgresql/bin/` en la raíz, la aplicación muestra `Configurar BD` para conectarse a un servidor PostgreSQL existente. No crea ni modifica bases externas.

## 2. Crear el instalador final para Windows

Requisitos del equipo que construye el instalador:

- Windows 10/11 de 64 bits.
- JDK 21 x64 o superior, con `java`, `javac` y `jpackage` disponibles en `PATH`.
- Inno Setup 6 o 7, con `ISCC.exe` disponible o instalado en una ruta estándar.
- PowerShell de Windows e Internet para descargar las dependencias oficiales si aún no están en caché.
- Espacio libre suficiente para los binarios de PostgreSQL y el instalador.

Ejecuta `CREAR_INSTALADOR_EXE.bat`. El proceso compila el código, prepara la imagen de aplicación con Java incluido, descarga y verifica PostgreSQL 18.7 x64 y el redistribuible de Microsoft, incorpora los scripts SQL y compila el instalador con Inno Setup.

El resultado es `instalador/NotaIngresoAlmacen_Instalador.exe`. En esta entrega ya se incluye una versión compilada de ese instalador.

## 3. Qué hace el instalador en la computadora de destino

- No exige instalar Java, PostgreSQL ni pgAdmin por separado.
- Instala la aplicación, el runtime Java, el controlador JDBC y los binarios privados de PostgreSQL 18.7.
- Durante la instalación ejecuta la preparación automática de la base de datos.
- Crea el clúster local del usuario, el rol de aplicación `nota_app` y la base `bd_nota_ingreso`.
- Ejecuta `instalacion_bd/estructura_final.sql`, `datos_demostracion.sql` y `verificar.sql`.
- Al abrir el aplicativo, inicia el servidor privado y conecta automáticamente la interfaz a la base local.

El servidor privado escucha únicamente en `127.0.0.1` (normalmente puerto `55432`; si está ocupado, elige otro puerto libre). No crea un servicio global de Windows ni modifica una instalación PostgreSQL que ya exista en el puerto 5432. Los datos persistentes se guardan en `%LOCALAPPDATA%\NotaIngresoAlmacen\postgres-local-v1\data` y se conservan al desinstalar.

Cada usuario/equipo tiene su propia base local independiente. Esta modalidad no sincroniza automáticamente datos entre computadoras. La base incluida se inicializa con datos ficticios de demostración, no con el respaldo privado original.

## 4. Archivos principales del proyecto

- `src/com/notaingreso/Main.java`: interfaz Swing, navegación, formularios y operaciones de usuario.
- `src/com/notaingreso/DbConfig.java`: parámetros y conexión JDBC.
- `src/com/notaingreso/LocalDatabase.java`: preparación, inicio, conexión y cierre del PostgreSQL privado.
- `src/com/notaingreso/Repo.java`: acceso a datos, CRUD, consultas y exportación CSV.
- `src/com/notaingreso/Reports.java`: diez consultas de reporte, seis con JOIN.
- `src/com/notaingreso/Schema.java`: lectura de metadatos de las nueve tablas de negocio.
- `src/com/notaingreso/Theme.java`: componentes visuales e iconos dibujados mediante Java; no usa imágenes comerciales.
- `instalacion_bd/`: DDL, datos de demostración y validaciones de la base automática.
- `sql/`: scripts complementarios de diagnóstico, auditoría, índices y verificación.
- `tools/PrepararMotor.java`: descarga verificada y preparación del motor PostgreSQL para la distribución.
- `tests/Smoke.java`: pruebas estáticas básicas del código.
- `*.bat` y `NotaIngresoAlmacen_Instalador.iss`: automatización de compilación, empaquetado, preparación de BD y creación del instalador.

## 5. Pruebas

Ejecuta `PROBAR_CODIGO.bat` para compilar y ejecutar las pruebas estáticas. Para validar la instalación real, instala `instalador/NotaIngresoAlmacen_Instalador.exe` en una PC Windows x64 de prueba que no tenga Java ni PostgreSQL, y sigue `PRUEBAS_ENTREGA.md`.

La ejecución de las pruebas estáticas no sustituye una prueba de aceptación en Windows con el instalador y el motor PostgreSQL reales.
