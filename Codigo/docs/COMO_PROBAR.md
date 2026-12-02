# Pruebas del código y de la aplicación

`PROBAR_CODIGO.bat` compila y ejecuta pruebas de los nueve módulos definidos, escape de identificadores SQL, exportación CSV, título, configuración neutra y ausencia del recurso gráfico antiguo. Estas pruebas no requieren servidor PostgreSQL, aunque el compilador de Windows prepara el controlador JDBC.

Para una vista previa sin base de datos, ejecuta `cmd /c ABRIR_APP.bat --vista-previa`. Es una vista de ejemplo, no prueba de conexión. Para pruebas reales, abre sin ese parámetro, conecta la base de demostración y completa `PRUEBAS_ENTREGA.md`.
