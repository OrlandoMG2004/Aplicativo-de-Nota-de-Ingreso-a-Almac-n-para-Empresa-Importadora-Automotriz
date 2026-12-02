@echo off
setlocal
cd /d "%~dp0"
if not exist "dist\NotaIngresoAlmacen\NotaIngresoAlmacen.exe" (
 echo Primero ejecuta CREAR_EXE_WINDOWS.bat o CREAR_INSTALADOR_EXE.bat.
 pause
 exit /b 1
)
start "" /wait "dist\NotaIngresoAlmacen\NotaIngresoAlmacen.exe" --preparar-bd
if errorlevel 1 (
 echo [ERROR] Revisa el aviso de la aplicacion y el registro en LOCALAPPDATA.
 pause
 exit /b 1
)
echo [OK] Base preparada. Los datos previos se conservan.
pause
