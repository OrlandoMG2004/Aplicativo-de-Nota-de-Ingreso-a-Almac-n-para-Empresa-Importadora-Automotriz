@echo off
setlocal
cd /d "%~dp0"
call COMPILAR_JAVA.bat
if errorlevel 1 exit /b 1
java -Dfile.encoding=UTF-8 -cp "app\NotaIngresoAlmacen.jar;lib\postgresql-42.7.14.jar" com.notaingreso.Main %*
if errorlevel 1 pause
