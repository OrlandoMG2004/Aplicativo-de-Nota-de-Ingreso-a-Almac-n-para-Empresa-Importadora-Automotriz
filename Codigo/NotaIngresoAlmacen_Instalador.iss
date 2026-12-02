; Instalador académico de Windows. Sin logotipos ni recursos comerciales.
#define AppTitle "Aplicativo de Nota de Ingreso a Almacén para Empresa Importadora Automotriz"
[Setup]
AppId={{C0F7F842-DA74-4D7A-96CD-3A2F10DF409E}
AppName={#AppTitle}
AppVersion=1.1.0
AppVerName={#AppTitle} 1.1.0
AppPublisher=Proyecto académico GDI
DefaultDirName={localappdata}\Programs\NotaIngresoAlmacen
DefaultGroupName={#AppTitle}
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
CloseApplications=yes
OutputDir=instalador
OutputBaseFilename=NotaIngresoAlmacen_Instalador
UninstallDisplayIcon={app}\NotaIngresoAlmacen.exe
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
[Languages]
Name: "spanish"; MessagesFile: "compiler:Languages\Spanish.isl"
[Tasks]
Name: "desktopicon"; Description: "Crear un acceso directo en el escritorio"; GroupDescription: "Accesos directos:"
[Files]
Source: "build\dependencias-postgresql\vc_redist.x64.exe"; DestDir: "{tmp}"; Flags: deleteafterinstall
Source: "dist\NotaIngresoAlmacen\*"; DestDir: "{app}"; Excludes: "*.lnk"; Flags: ignoreversion recursesubdirs createallsubdirs
[Icons]
Name: "{autoprograms}\{#AppTitle}"; Filename: "{app}\NotaIngresoAlmacen.exe"; WorkingDir: "{app}"
Name: "{autodesktop}\{#AppTitle}"; Filename: "{app}\NotaIngresoAlmacen.exe"; WorkingDir: "{app}"; Tasks: desktopicon
[Run]
Filename: "{app}\NotaIngresoAlmacen.exe"; Description: "Abrir el aplicativo"; Flags: nowait postinstall skipifsilent

[Code]
procedure CurStepChanged(CurStep: TSetupStep);
var ResultCode: Integer;
begin
  if CurStep = ssPostInstall then begin
    WizardForm.StatusLabel.Caption := 'Comprobando componentes de PostgreSQL...';
    if (not Exec(ExpandConstant('{app}\postgresql\bin\postgres.exe'), '--version', '', SW_HIDE, ewWaitUntilTerminated, ResultCode)) or (ResultCode <> 0) then begin
      WizardForm.StatusLabel.Caption := 'Instalando bibliotecas de Microsoft Visual C++...';
      if not ShellExec('runas', ExpandConstant('{tmp}\vc_redist.x64.exe'), '/install /passive /norestart', '', SW_SHOWNORMAL, ewWaitUntilTerminated, ResultCode) then
        RaiseException('No se autorizó la instalación del componente de Microsoft. Vuelve a ejecutar el instalador.');
      if (ResultCode <> 0) and (ResultCode <> 1638) and (ResultCode <> 3010) and (ResultCode <> 1641) then
        RaiseException('El componente de Microsoft no se instaló. Código: ' + IntToStr(ResultCode));
      if (ResultCode = 3010) or (ResultCode = 1641) then
        RaiseException('Windows necesita reiniciarse. Reinicia y vuelve a ejecutar el instalador; los datos existentes se conservarán.');
    end;
    WizardForm.StatusLabel.Caption := 'Creando y verificando la base de datos local...';
    if not Exec(ExpandConstant('{app}\NotaIngresoAlmacen.exe'), '--preparar-bd', ExpandConstant('{app}'), SW_HIDE, ewWaitUntilTerminated, ResultCode) then
      RaiseException('No se pudo iniciar la preparación automática de PostgreSQL.');
    if ResultCode <> 0 then
      RaiseException('No se pudo completar la base de datos. Revisa el aviso y el registro local.');
  end;
end;

function InitializeUninstall(): Boolean;
var ResultCode: Integer;
begin
  Result := True;
  if FileExists(ExpandConstant('{app}\postgresql\bin\pg_ctl.exe')) then begin
    if not Exec(ExpandConstant('{app}\NotaIngresoAlmacen.exe'), '--detener-bd', ExpandConstant('{app}'), SW_HIDE, ewWaitUntilTerminated, ResultCode) then begin
      MsgBox('Cierra el aplicativo antes de desinstalar. Los datos locales se conservarán.', mbError, MB_OK);
      Result := False;
    end else if ResultCode <> 0 then begin
      MsgBox('No se pudo detener la base local. Cierra el aplicativo y vuelve a intentar.', mbError, MB_OK);
      Result := False;
    end;
  end;
end;
