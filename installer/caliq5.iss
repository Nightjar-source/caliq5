[Setup]
AppId={{7B8F9C2A-4D3E-4B1A-9F8E-1234567890AB}
AppName=حاسبة الإعفاء والسعي لطلاب العراق
AppVersion=5.14.90
AppPublisher=Nightjar
DefaultDirName={localappdata}\Programs\Caliq5
DefaultGroupName=حاسبة الإعفاء والسعي لطلاب العراق
UninstallDisplayIcon={app}\Caliq5.exe
SetupIconFile=..\desktopApp\src\main\resources\icon.ico
OutputDir=..\desktopApp\build\inno
OutputBaseFilename=Caliq5-v5.14.90-windows-setup
Compression=lzma2/fast
SolidCompression=yes
WizardStyle=modern
PrivilegesRequired=lowest

[Languages]
Name: "arabic"; MessagesFile: "compiler:Languages\Arabic.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "..\desktopApp\build\compose\binaries\main\app\Caliq5\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\حاسبة الإعفاء والسعي لطلاب العراق"; Filename: "{app}\Caliq5.exe"; IconFilename: "{app}\Caliq5.exe"
Name: "{group}\إلغاء تثبيت حاسبة الإعفاء والسعي"; Filename: "{uninstallexe}"
Name: "{autodesktop}\حاسبة الإعفاء والسعي لطلاب العراق"; Filename: "{app}\Caliq5.exe"; IconFilename: "{app}\Caliq5.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\Caliq5.exe"; Description: "{cm:LaunchProgram,حاسبة الإعفاء والسعي لطلاب العراق}"; Flags: nowait postinstall skipifsilent
