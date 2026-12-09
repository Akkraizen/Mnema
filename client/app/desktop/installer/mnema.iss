#ifndef AppVersion
  #error AppVersion is required
#endif
#ifndef SourceDir
  #error SourceDir is required
#endif
#ifndef IconFile
  #error IconFile is required
#endif
#ifndef OutputDir
  #define OutputDir "."
#endif

[Setup]
AppId={{6E0C9B52-6F0B-4A57-9C7B-2E5F9D3A8C41}
AppName=Mnema
AppVersion={#AppVersion}
AppVerName=Mnema {#AppVersion}
AppPublisher=Mnema
VersionInfoVersion={#AppVersion}
DefaultDirName={localappdata}\Programs\Mnema
DisableDirPage=auto
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
OutputDir={#OutputDir}
OutputBaseFilename=Mnema-windows-{#AppVersion}
SetupIconFile={#IconFile}
UninstallDisplayIcon={app}\Mnema.exe
UninstallDisplayName=Mnema
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
CloseApplications=force
RestartApplications=no
SetupMutex=MnemaSetup

[Languages]
Name: "russian"; MessagesFile: "compiler:Languages\Russian.isl"
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: unchecked

[InstallDelete]
Type: filesandordirs; Name: "{app}\app"
Type: filesandordirs; Name: "{app}\runtime"

[Files]
Source: "{#SourceDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autoprograms}\Mnema"; Filename: "{app}\Mnema.exe"
Name: "{autodesktop}\Mnema"; Filename: "{app}\Mnema.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\Mnema.exe"; Description: "{cm:LaunchProgram,Mnema}"; Flags: nowait postinstall skipifsilent
Filename: "{app}\Mnema.exe"; Flags: nowait; Check: RelaunchRequested

[UninstallDelete]
Type: filesandordirs; Name: "{localappdata}\Mnema\browser-host"
Type: filesandordirs; Name: "{localappdata}\Mnema\browser-extension"
Type: filesandordirs; Name: "{localappdata}\Mnema\updates"

[Code]
function RelaunchRequested: Boolean;
begin
  Result := WizardSilent and (ExpandConstant('{param:relaunch|0}') = '1');
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
begin
  if CurUninstallStep = usPostUninstall then
    RegDeleteKeyIncludingSubkeys(HKEY_CURRENT_USER, 'Software\Mozilla\NativeMessagingHosts\dev.akkraizen.mnema');
end;
