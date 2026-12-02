@echo off
setlocal EnableExtensions
cd /d "%~dp0"
set "ISCC="
for %%I in (ISCC.exe) do if not "%%~$PATH:I"=="" set "ISCC=%%~$PATH:I"
if not defined ISCC if exist "%ProgramFiles%\Inno Setup 7\ISCC.exe" set "ISCC=%ProgramFiles%\Inno Setup 7\ISCC.exe"
if not defined ISCC if exist "%ProgramFiles(x86)%\Inno Setup 7\ISCC.exe" set "ISCC=%ProgramFiles(x86)%\Inno Setup 7\ISCC.exe"
if not defined ISCC if exist "%ProgramFiles%\Inno Setup 6\ISCC.exe" set "ISCC=%ProgramFiles%\Inno Setup 6\ISCC.exe"
if not defined ISCC if exist "%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe" set "ISCC=%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe"
if not defined ISCC if exist "%LOCALAPPDATA%\Programs\Inno Setup 7\ISCC.exe" set "ISCC=%LOCALAPPDATA%\Programs\Inno Setup 7\ISCC.exe"
if not defined ISCC goto :noinno
rem Remove stale installer before building. Data directories are never touched.
if exist "instalador\NotaIngresoAlmacen_Instalador.exe" del /q "instalador\NotaIngresoAlmacen_Instalador.exe"
if exist "instalador\NotaIngresoAlmacen_Instalador.exe" goto :fail
call CREAR_EXE_WINDOWS.bat /sinpausa
if errorlevel 1 exit /b 1
"%ISCC%" "NotaIngresoAlmacen_Instalador.iss"
if errorlevel 1 goto :fail
if not exist "instalador\NotaIngresoAlmacen_Instalador.exe" goto :fail
echo [OK] Instalador: instalador\NotaIngresoAlmacen_Instalador.exe
echo Incluye Java, JDBC, PostgreSQL privado y preparacion automatica de la base.
pause
exit /b 0
:noinno
echo [ERROR] No se encontro Inno Setup 6 o 7. Instala el compilador o agrega ISCC.exe a PATH.
pause
exit /b 1
:fail
echo [ERROR] No se genero el instalador. Revisa la salida del compilador.
pause
exit /b 1
