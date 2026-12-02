# Preparación y modalidades de base de datos

La distribución final 1.1.0 utiliza por defecto una base local privada llamada `bd_nota_ingreso`. El instalador incluye los binarios PostgreSQL 18.7 y prepara automáticamente el clúster y la base durante la instalación. No es necesario instalar PostgreSQL ni pgAdmin por separado para utilizar la versión instalada.

## 1. Instalación automática (modalidad recomendada para la entrega)

1. Ejecuta `instalador/NotaIngresoAlmacen_Instalador.exe` en Windows 10/11 x64.
2. El instalador copia la aplicación, el runtime Java, el controlador JDBC, los binarios PostgreSQL y los scripts SQL.
3. Durante la instalación ejecuta la preparación automática: inicializa el clúster privado, crea el rol `nota_app`, crea `bd_nota_ingreso`, carga el esquema y los datos ficticios, y ejecuta las verificaciones.
4. Al abrir el acceso directo, la aplicación inicia el servidor privado y se conecta automáticamente.

La base de datos se guarda en `%LOCALAPPDATA%\NotaIngresoAlmacen\postgres-local-v1\data`. El servidor escucha solo en `127.0.0.1`, normalmente en el puerto `55432` o en otro puerto libre si existe un conflicto. No modifica una instalación PostgreSQL externa ni crea un servicio Windows global.

La instalación automática carga datos ficticios de demostración. No distribuye el respaldo original ni datos personales o comerciales del proyecto. Cada PC mantiene una base independiente; no hay sincronización entre equipos.

## 2. Conexión manual a un servidor existente (opcional)

La aplicación conserva el botón `Configurar BD` para conectarse a una instancia PostgreSQL externa o institucional. En ese caso, el usuario debe disponer de un servidor y una base compatibles, y proporcionar host, puerto, nombre de base, usuario, contraseña y modo SSL. Esta modalidad no es necesaria para la instalación normal del EXE final.

La ejecución directa desde el código fuente mediante `ABRIR_APP.bat` corresponde al modo de desarrollo y utiliza la conexión manual si no encuentra los binarios PostgreSQL privados en la raíz del proyecto.

## 3. Respaldo y datos originales

Si se necesita probar una copia de la base original, primero crea un respaldo independiente y autorizado. Restaura el respaldo en una base separada, revisa y anonimiza los datos personales/comerciales y los valores JSON del historial de auditoría. No sobrescribas la base original ni incorpores un respaldo privado al instalador sin autorización.

Los scripts de la instalación automática son:

- `instalacion_bd/estructura_final.sql`: estructura, restricciones, índices, funciones, procedimientos y triggers.
- `instalacion_bd/datos_demostracion.sql`: datos ficticios de demostración.
- `instalacion_bd/verificar.sql`: comprobaciones estructurales y funcionales, con reversión de los registros temporales de prueba.

`PREPARAR_BD.bat` permite ejecutar de nuevo la preparación en una distribución ya construida. La preparación reconoce la instalación existente y no vuelve a cargar datos ni sobrescribe registros.
