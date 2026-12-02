# Verificación de la actualización de identidad

- Compilación de las seis clases con OpenJDK 21: aprobada.
- Ocho pruebas básicas Smoke: aprobadas (sin PostgreSQL).
- Apertura gráfica del panel y diálogo de conexión en pantalla virtual Linux: aprobada. Título exacto de la ventana, diálogo con título académico, ausencia de icono personalizado y de recursos gráficos de la empresa.
- Repo.java y Schema.java coinciden con el original salvo el nombre del paquete; Reports.java conserva su lógica SQL y actualiza la cabecera de exportación. Los cuatro SQL conservan su lógica y únicamente cambian las referencias de identidad en comentarios.
- No se distribuyen el JAR antiguo, capturas, logotipos, imágenes o instaladores anteriores.
- Pendiente: descargar JDBC si falta, probar conexión a la base de demostración, CRUD y reportes con PostgreSQL, y compilar/probar el instalador en Windows con Inno Setup. No se adjuntó el respaldo final de la base de datos ni el JAR del controlador JDBC.
