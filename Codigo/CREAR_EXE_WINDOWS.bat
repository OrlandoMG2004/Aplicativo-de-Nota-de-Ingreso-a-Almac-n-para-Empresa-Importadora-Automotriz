@echo off
setlocal EnableExtensions
cd /d "%~dp0"
where jpackage >nul 2>nul || goto :fail
call COMPILAR_JAVA.bat
if errorlevel 1 exit /b 1
if not exist "dist" mkdir "dist"
if exist "dist\NotaIngresoAlmacen" rmdir /s /q "dist\NotaIngresoAlmacen"
if exist "dist\NotaIngresoAlmacen" goto :fail
jpackage --type app-image --name NotaIngresoAlmacen --app-version 1.1.0 --vendor "Proyecto academico GDI" --description "Aplicativo de Nota de Ingreso a Almacen para Empresa Importadora Automotriz" --input "build\package-input" --main-jar "NotaIngresoAlmacen.jar" --main-class "com.notaingreso.Main" --dest "dist" --java-options "-Dfile.encoding=UTF-8" --add-modules java.desktop,java.sql,java.naming,java.security.jgss,jdk.crypto.ec
if errorlevel 1 goto :fail
if not exist "dist\NotaIngresoAlmacen\NotaIngresoAlmacen.exe" goto :fail
echo Preparando PostgreSQL privado y scripts de inicializacion...
java -Dfile.encoding=UTF-8 "tools\PrepararMotor.java"
if errorlevel 1 goto :fail
echo [OK] Ejecutable: dist\NotaIngresoAlmacen\NotaIngresoAlmacen.exe
echo Incluye Java, JDBC, PostgreSQL privado y scripts de carga inicial.
if /I not "%~1"=="/sinpausa" pause
exit /b 0
:fail
echo [ERROR] Cierra la aplicacion y revisa los mensajes de jpackage. Requiere Windows y JDK 21 o superior.
pause
exit /b 1
