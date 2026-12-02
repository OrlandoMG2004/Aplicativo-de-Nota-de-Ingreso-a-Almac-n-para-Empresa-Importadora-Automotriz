@echo off
setlocal
cd /d "%~dp0"
call COMPILAR_JAVA.bat
if errorlevel 1 exit /b 1
if not exist "build\test-classes" mkdir "build\test-classes"
javac -encoding UTF-8 --release 21 -cp "build\classes" -d "build\test-classes" "tests\Smoke.java"
if errorlevel 1 goto :fail
java -cp "build\classes;build\test-classes" com.notaingreso.Smoke
if errorlevel 1 goto :fail
pause
exit /b 0
:fail
echo [ERROR] Pruebas no aprobadas.
pause
exit /b 1
