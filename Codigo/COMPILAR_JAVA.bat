@echo off
setlocal EnableExtensions
cd /d "%~dp0"
where javac >nul 2>nul || goto :fail
where jar >nul 2>nul || goto :fail
call DESCARGAR_DRIVER_JDBC.bat
if errorlevel 1 goto :fail
rem Clean previous outputs so no old classes or images can survive.
if exist "build\classes" rmdir /s /q "build\classes"
if exist "build\package-input" rmdir /s /q "build\package-input"
if exist "build\classes" goto :fail
if exist "build\package-input" goto :fail
mkdir "build\classes" || goto :fail
mkdir "build\package-input\lib" || goto :fail
if not exist "app" mkdir "app"
echo Compilando Java 21...
javac -encoding UTF-8 --release 21 -d "build\classes" ^
 "src\com\notaingreso\Main.java" ^
 "src\com\notaingreso\DbConfig.java" ^
 "src\com\notaingreso\Repo.java" ^
 "src\com\notaingreso\Reports.java" ^
 "src\com\notaingreso\Schema.java" ^
 "src\com\notaingreso\Theme.java" ^
 "src\com\notaingreso\LocalDatabase.java"
if errorlevel 1 goto :fail
jar cfm "build\package-input\NotaIngresoAlmacen.jar" "MANIFEST.MF" -C "build\classes" .
if errorlevel 1 goto :fail
copy /Y "build\package-input\NotaIngresoAlmacen.jar" "app\NotaIngresoAlmacen.jar" >nul || goto :fail
copy /Y "lib\postgresql-42.7.14.jar" "build\package-input\lib\postgresql-42.7.14.jar" >nul || goto :fail
echo [OK] Compilacion terminada: app\NotaIngresoAlmacen.jar
exit /b 0
:fail
echo [ERROR] No se pudo compilar. Revisa el JDK 21, el controlador JDBC y los mensajes anteriores.
pause
exit /b 1
