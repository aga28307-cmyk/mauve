#ifndef AppVersion
  #define AppVersion "1.2.0"
#endif

#define AppName "Mauve"
#define AppPublisher "Mauve"
#define AppExeName "Mauve.exe"
#define AppMutexName "MauveDesktopSingleInstance"

[Setup]
AppId={{D6E9C8A2-4B71-4F3C-9A2E-8C1F5B7D3E42}
AppName={#AppName}
AppVersion={#AppVersion}
AppVerName={#AppName} {#AppVersion}
AppPublisher={#AppPublisher}
DefaultDirName={autopf}\{#AppName}
DefaultGroupName={#AppName}
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
CloseApplications=force
CloseApplicationsFilter=*.exe
RestartApplications=no
SetupIconFile=assets\mauve.ico
UninstallDisplayIcon={app}\{#AppExeName}
UninstallDisplayName={#AppName}
WizardStyle=modern
WizardImageFile=assets\wizard-sidebar.bmp,assets\wizard-sidebar-200.bmp
WizardSmallImageFile=assets\wizard-small.bmp
WizardImageStretch=yes
Compression=lzma2/max
SolidCompression=yes
ShowLanguageDialog=auto
OutputDir=..\dist
OutputBaseFilename=Mauve-Setup-{#AppVersion}
VersionInfoVersion={#AppVersion}.0
VersionInfoProductName={#AppName}
VersionInfoCompany={#AppPublisher}
VersionInfoDescription=Установщик {#AppName} Desktop Cinema
VersionInfoCopyright=Copyright (c) {#AppPublisher}

[Languages]
Name: "russian"; MessagesFile: "compiler:Languages\Russian.isl"
Name: "english"; MessagesFile: "compiler:Default.isl"

[CustomMessages]
russian.LaunchAfterInstall=Запустить {#AppName}
english.LaunchAfterInstall=Launch {#AppName}
russian.CreateDesktopIcon=Создать значок на рабочем столе
english.CreateDesktopIcon=Create a desktop shortcut
russian.InstallingWebView2=Установка Microsoft Edge WebView2 Runtime...
english.InstallingWebView2=Installing Microsoft Edge WebView2 Runtime...
russian.RemoveUserDataPrompt=Удалить сохранённые данные {#AppName} (историю просмотров, список желаний, избранное и настройки)?
english.RemoveUserDataPrompt=Remove saved {#AppName} user data (watch history, wishlist, favorites, and settings)?

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "staging\Mauve.exe"; DestDir: "{app}"; Flags: ignoreversion
Source: "staging\Mauve.exe.config"; DestDir: "{app}"; Flags: ignoreversion
Source: "staging\Microsoft.Web.WebView2.Core.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "staging\Microsoft.Web.WebView2.WinForms.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "staging\WebView2Loader.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "staging\runtime\node.exe"; DestDir: "{app}\runtime"; Flags: ignoreversion
Source: "staging\app\*"; DestDir: "{app}\app"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: ".cache\MicrosoftEdgeWebview2Setup.exe"; DestDir: "{tmp}"; Flags: deleteafterinstall; Check: NeedsWebView2Runtime

[Icons]
Name: "{autoprograms}\{#AppName}"; Filename: "{app}\{#AppExeName}"; IconFilename: "{app}\{#AppExeName}"; Comment: "Mauve — Desktop Cinema App"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\{#AppExeName}"; IconFilename: "{app}\{#AppExeName}"; Comment: "Mauve — Desktop Cinema App"; Tasks: desktopicon

[Run]
Filename: "{tmp}\MicrosoftEdgeWebview2Setup.exe"; Parameters: "/silent /install"; StatusMsg: "{cm:InstallingWebView2}"; Flags: waituntilterminated; Check: NeedsWebView2Runtime
Filename: "{app}\{#AppExeName}"; Description: "{cm:LaunchAfterInstall}"; Flags: nowait postinstall skipifsilent
Filename: "{app}\{#AppExeName}"; Flags: nowait postinstall skipifnotsilent

[Code]
const
  WebView2Guid = '{F3017226-FE2A-4295-8BDF-00C3A9A7E4C5}';

function HasWebView2At(RootKey: Integer; const SubKey: String): Boolean;
var
  Ver: String;
begin
  Result := RegQueryStringValue(RootKey, SubKey, 'pv', Ver) and (Ver <> '') and (Ver <> '0.0.0.0');
end;

function NeedsWebView2Runtime(): Boolean;
begin
  Result := not (
    HasWebView2At(HKLM64, 'SOFTWARE\WOW6432Node\Microsoft\EdgeUpdate\Clients\' + WebView2Guid) or
    HasWebView2At(HKLM32, 'SOFTWARE\Microsoft\EdgeUpdate\Clients\' + WebView2Guid) or
    HasWebView2At(HKCU,   'Software\Microsoft\EdgeUpdate\Clients\' + WebView2Guid)
  );
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
var
  ResultCode: Integer;
begin
  // Close running Mauve.exe WITHOUT /T so an installer spawned from Mauve never kills itself!
  // CloseApplications=force handles any remaining runtime\node.exe locked inside {app}.
  Exec(ExpandConstant('{sys}\taskkill.exe'), '/F /IM {#AppExeName}', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Sleep(550);
  Result := '';
end;

function InitializeUninstall(): Boolean;
var
  ResultCode: Integer;
begin
  Exec(ExpandConstant('{sys}\taskkill.exe'), '/F /IM {#AppExeName}', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Sleep(450);
  Result := True;
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
var
  DataDir: String;
begin
  if (CurUninstallStep = usPostUninstall) and (not UninstallSilent) then
  begin
    DataDir := ExpandConstant('{localappdata}\Mauve');
    if DirExists(DataDir) then
    begin
      if MsgBox(CustomMessage('RemoveUserDataPrompt'), mbConfirmation, MB_YESNO or MB_DEFBUTTON2) = IDYES then
      begin
        DelTree(DataDir, True, True, True);
      end;
    end;
  end;
end;
