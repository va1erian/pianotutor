; Single-file installer for the Windows app, built by the Gradle task :desktop:packageReleaseSetupExe.
; LZMA2 over the uncompressed app image gives the smallest download (the MSI's cabinet compression is much weaker).
; AppDir, OutDir and AppVersion are passed in by Gradle with /D.

[Setup]
; Identifies the app for upgrades and uninstall; do not change.
AppId={{7C0F6F0E-5A41-4B0E-9D59-2F1F4F0C9A31}
AppName=Piano Tutor
AppVersion={#AppVersion}
AppPublisher=Piano Tutor
DefaultDirName={autopf}\Piano Tutor
DefaultGroupName=Piano Tutor
DisableProgramGroupPage=yes
; Installs for the current user without an administrator prompt.
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
Compression=lzma2/ultra64
SolidCompression=yes
LZMAUseSeparateProcess=yes
OutputDir={#OutDir}
OutputBaseFilename=PianoTutor-{#AppVersion}-setup
UninstallDisplayIcon={app}\PianoTutor.exe
WizardStyle=modern

[Files]
Source: "{#AppDir}\*"; DestDir: "{app}"; Flags: recursesubdirs createallsubdirs ignoreversion

[Icons]
Name: "{group}\Piano Tutor"; Filename: "{app}\PianoTutor.exe"
Name: "{autodesktop}\Piano Tutor"; Filename: "{app}\PianoTutor.exe"; Tasks: desktopicon

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; Flags: unchecked

[Run]
Filename: "{app}\PianoTutor.exe"; Description: "{cm:LaunchProgram,Piano Tutor}"; Flags: nowait postinstall skipifsilent
