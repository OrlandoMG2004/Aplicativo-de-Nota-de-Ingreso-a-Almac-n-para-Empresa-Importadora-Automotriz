@echo off
setlocal
cd /d "%~dp0"
if not exist "lib" mkdir "lib"
set "DRIVER=%~dp0lib\postgresql-42.7.14.jar"
if exist "%DRIVER%" (
    echo [OK] Controlador JDBC encontrado.
    exit /b 0
)
echo Descargando controlador PostgreSQL JDBC 42.7.14 desde el sitio oficial...
powershell -NoProfile -Command "$ErrorActionPreference='Stop'; $url='https://jdbc.postgresql.org/download/postgresql-42.7.14.jar'; $dest=Join-Path (Get-Location) 'lib\postgresql-42.7.14.jar'; Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $dest; if((Get-Item $dest).Length -lt 250000){throw 'Descarga incompleta'}"
if errorlevel 1 (
  echo.
  echo ERROR: No se pudo descargar el driver. Necesitas internet para la primera instalacion.
  echo Descargalo manualmente de https://jdbc.postgresql.org/download/
  echo Coloca postgresql-42.7.14.jar en la carpeta lib y vuelve a intentar.
  if exist "%DRIVER%" del /q "%DRIVER%"
  exit /b 1
)
echo [OK] Controlador instalado.
exit /b 0
