# Actualización 1.1.0 — instalación automática de PostgreSQL

**Proyecto:** Aplicativo de Nota de Ingreso a Almacén para Empresa Importadora Automotriz.

## Qué se agregó (sin rehacer el aplicativo)

- `LocalDatabase.java`: inicia un clúster PostgreSQL 18 privado del usuario, crea la base `bd_nota_ingreso`, aplica el SQL una sola vez, valida la instalación y proporciona los datos de conexión al `DbConfig` existente.
- `instalacion_bd/estructura_final.sql`: 58 definiciones DDL recuperadas de los campos del archivo Custom `Backup_Final` (PostgreSQL 18.6). Incluye nueve tablas de negocio, dos tablas de auditoría, tres funciones, cinco procedimientos, nueve triggers, siete índices explícitos, ocho claves foráneas y demás restricciones. Sin creación de la antigua base, sin propietarios originales, sin datos privados. El SQL no es una exportación con `pg_restore`: se extrajeron las definiciones exactas de los registros de la cabecera del archivo. SHA-256 del respaldo original indicado en el archivo.
- `instalacion_bd/datos_demostracion.sql`: datos ficticios NUEVOS y neutros, no los datos reales del respaldo. Se prepararon para no distribuir identificadores personales, nombres de empresa ni contenido histórico. La BD del usuario no se cambia.
- `instalacion_bd/verificar.sql`: verifica tablas, triggers, procedimientos y funciones, ejecuta una prueba de INSERT/UPDATE/DELETE y llamadas a procedimientos, y revierte únicamente esos cambios de prueba. Crea un marcador técnico `gdi_app.instalacion_local` para evitar recargar el esquema. Las secuencias pueden saltar números por las pruebas revertidas, comportamiento normal de PostgreSQL.
- `tools/PrepararMotor.java`: descarga los binarios oficiales PostgreSQL 18.7 x64 de EDB, verifica SHA-256 publicado por EDB, extrae el motor y conserva avisos/licencias incluidos. Descarga y valida la firma Microsoft del redistribuible VC++ x64. Se ejecuta en la PC de construcción; el usuario final no necesita Internet para descargar dependencias.
- `PREPARAR_BD.bat`: opción de preparación independiente para la distribución generada (no es necesario usarlo en una instalación normal).
- `Main.java`: únicamente se añadió la ruta automática de inicio y un botón para volver a la BD local. El modo manual se conserva. `DbConfig.java`, `Repo.java`, `Reports.java`, `Schema.java`, `Theme.java`, `tests/Smoke.java` y los cuatro scripts de `sql/` se conservan byte por byte.
- Inno Setup: instala componentes privados junto a la aplicación y ejecuta `--preparar-bd` durante la instalación; comprueba el código de salida. Al desinstalar intenta detener el servidor propio, sin borrar datos del usuario.

Los documentos previos y el manual no se han corregido. Esta nota describe únicamente la modificación técnica. El nombre académico y la ausencia de logos comerciales se mantienen; no se agregó una imagen comercial ni se cambió el diseño de la versión neutra.

## Generar el EXE en la PC de desarrollo (Windows 10/11 x64)

1. Descomprimir este ZIP en una carpeta nueva. No mezclar con el proyecto anterior.
2. Abrir `NotaIngreso_Java_Escritorio` en VS Code. Cerrar cualquier instancia anterior del aplicativo.
3. Requisitos de construcción: JDK 21 x64 en PATH, Inno Setup 6.3+ o 7, PowerShell de Windows, Internet y varios GB libres. Los binarios PostgreSQL pesan cientos de MB y la primera compilación requiere una descarga considerable. Si se interrumpe la descarga, volver a ejecutar. Los archivos verificados se guardan en `build/dependencias-postgresql` para reutilizarlos. Si falla el checksum o la firma del redistribuible, no continuar con un archivo no verificado.
4. Ejecutar `CREAR_INSTALADOR_EXE.bat`. El archivo recompila los siete Java, incorpora JDBC, crea la imagen Windows con Java incluido y añade PostgreSQL. Inno Setup genera `instalador/NotaIngresoAlmacen_Instalador.exe`.
5. Confirmar que aparece `[OK] Instalador`. El instalador generado es el archivo de distribución. No entregar una copia antigua de 1.0.0.
6. En una PC nueva ejecutar ese único instalador con una cuenta normal de Windows. Si necesita el runtime Microsoft, Windows solicitará permiso administrativo para ese componente. Si exige reinicio, reiniciar y volver a ejecutar el instalador. No desactivar Smart App Control, Defender ni otras protecciones: el instalador propio sigue sin firma, de modo que algunas políticas lo pueden bloquear.
7. Tras la instalación, abrir desde el acceso directo. Debe conectarse a `bd_nota_ingreso` sin pedir que se restaure un respaldo ni que se instale pgAdmin. Cada usuario de Windows tiene su propia instancia privada y sus datos son independientes de otros equipos.

## Aislamiento y credenciales

- Motor incluido: `%LOCALAPPDATA%\Programs\NotaIngresoAlmacen\postgresql` en la ruta predeterminada de instalación (puede variar si se elige otra).
- Datos persistentes: `%LOCALAPPDATA%\NotaIngresoAlmacen\postgres-local-v1\data`.
- Registro diagnóstico: `%LOCALAPPDATA%\NotaIngresoAlmacen\postgres-local-v1\preparacion.log` y `servidor.log`.
- Conexión exclusiva a `127.0.0.1`; se intenta usar 55432, se elige otro puerto libre si está ocupado. El puerto efectivo queda en `puerto.txt` y aparece en Configurar BD. No se modifica el PostgreSQL del puerto 5432 ni se crean servicios Windows.
- La primera vez se generan credenciales aleatorias independientes para el administrador del clúster y el usuario de aplicación `nota_app` (sin privilegios globales de administrador). Se conservan cifradas con DPAPI en la cuenta Windows actual. Para initdb se utiliza un archivo temporal de contraseña que se elimina al finalizar; no se publican contraseñas en el ZIP ni en argumentos de comandos.
- El servidor se inicia al abrir el aplicativo y se intenta detener al cerrar. Una segunda instancia simultánea del aplicativo no puede administrar ese mismo clúster. Un cierre anormal puede dejar el proceso iniciado; se reutiliza y verifica su directorio antes de usarlo. La desinstalación conserva la carpeta de datos para evitar pérdida de registros. No se borra ni reinicializa una BD existente por error.
- El modo manual sigue disponible al ejecutar `NotaIngresoAlmacen.exe --conexion-manual`, o usando Configurar BD. El ejecutable abierto desde código fuente con `ABRIR_APP.bat` no trae el motor y conserva su comportamiento anterior de conexión manual.

## Pruebas y alcance de verificación

En el entorno de preparación se compiló todo el Java con JDK 21, se aprobaron las ocho pruebas Smoke anteriores, se comprobó la conservación de los archivos no modificados y se verificó que el SQL extraído contiene las definiciones del respaldo. No se pudo ejecutar PostgreSQL ni Inno Setup Windows en el entorno Linux, ni descargar las dependencias externas desde este entorno. La validación de la instalación automática y ejecución SQL efectiva requiere construir y ejecutar el EXE en Windows.

Prueba de aceptación en una PC Windows x64 sin PostgreSQL ni Java:
- Instalar con protecciones de seguridad vigentes.
- Confirmar que no se necesita instalar PostgreSQL o pgAdmin manualmente.
- Confirmar panel conectado, cuatro productos ficticios, dos notas de ingreso, nueve módulos, diez reportes (seis JOIN).
- Crear, editar y eliminar un producto temporal y verificar tres eventos en Auditoría y procedimientos.
- Registrar una revisión mediante procedimiento; cerrar y reabrir. Confirmar persistencia.
- Ejecutar nuevamente el instalador y comprobar que no duplica registros ni borra cambios.
- En PC con PostgreSQL previamente instalado, comprobar que la base anterior continúa accesible y no se altera.

El SQL de verificación se ejecuta en la primera carga. Los reportes se prueban también desde el Java antes de confirmar esa carga como operativa. Si aparece un error, conservar la carpeta de datos y compartir el registro diagnóstico sin contraseñas; no borrar manualmente el clúster.

## Fuentes de dependencias

- https://www.postgresql.org/download/windows/
- https://www.enterprisedb.com/download-postgresql-binaries
- https://get.enterprisedb.com/postgresql/postgresql-18.7-1-windows-x64-binaries.zip
- https://get.enterprisedb.com/postgresql/postgresql-18.7-1-windows-x64-binaries.zip.sha256
- https://learn.microsoft.com/cpp/windows/latest-supported-vc-redist/
- https://jdbc.postgresql.org/download/

Antes de redistribuir el instalador, conservar los avisos/licencias correspondientes de Java, PostgreSQL, sus bibliotecas y Microsoft. El ZIP de código fuente no incluye los binarios nativos de terceros: se obtienen de los sitios oficiales al construir.
