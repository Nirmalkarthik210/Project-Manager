# Windows builds and installation

## Available packages

The portable ZIP contains a complete 64-bit application folder. Extract it and launch ProjectManager.exe. The setup EXE contains a per-user MSI made from the same folder. Both include JavaFX, SQLite and a JetBrains Java 25 runtime. No separate Java installation is required to run the application.

The offline installer is an unsigned test build. Close Project Manager and back up the data before testing it. Setup targets `%LOCALAPPDATA%\Programs\ProjectManager`, adds a Start menu entry and offers a desktop shortcut. Windows Settings → Apps → Installed apps is the intended removal path. Application data lives separately under `%LOCALAPPDATA%\ConstructionManager`. Do not combine the offline installer and the production WiX installer on one account. They use different upgrade identifiers.

Compare `Get-FileHash .\dist\ProjectManager-1.0.0.exe` with the corresponding entry in `dist\ProjectManager-1.0.0-SHA256.txt`. Checksums detect accidental changes. They do not authenticate the publisher.

## Production build

Use a full x64 Windows JDK 25 with jmods, jlink and jpackage. Set JAVA_HOME to its root. The Maven wrapper requires network access on first use. Run from a Windows desktop session with a writable checkout.

```powershell
.\mvnw.cmd -B verify
.\build-windows.bat
.\build-windows.bat installer
```

The first batch command creates a portable image. The installer command builds another image and an EXE. Install a compatible WiX toolset for the latter, such as WiX 3.14 with candle.exe and light.exe on PATH. Use `Get-Command candle,light` to check. Each build prints its directory under target. The script uses jlink for JDK modules and jpackage for the launcher. Third-party JARs remain on the classpath. These production commands still need verification with the complete toolchain.

## Offline packaging route

The local build used JDK 21 jpackage with a previously bundled Java 25 runtime. It did not regenerate the runtime with jlink. To package an already tested ProjectManager image, use Windows PowerShell 5.1 on x64 Windows with the .NET Framework 4.x C# compiler, Windows Installer automation, makecab and expand. Use a trusted, clean image and a fresh output folder. Your organization must permit running the local scripts.

```powershell
.\packaging\Build-OfflineInstaller.ps1 -Image .\dist\portable-20261218\ProjectManager -Output .\target\offline-release
```

The build creates a cabinet, Windows Installer database and WinForms setup launcher. The test script extracts the embedded cabinet into a new verification directory, checks every file path and SHA-256 hash, and checks both shortcut targets. The launcher verifies its embedded MSI against the build output using the non-installing `--verify` option. Distribute only the final EXE. Keep the MSI and verification files for diagnostics.

## Verification limits and release checklist

The portable launcher opened an isolated database. The offline package passed checks for all 509 files, its embedded MSI, the per-user destination and both desktop shortcut choices. A Windows Installer administrative extraction reached InstallFinalize and failed with errors 2503 and 2502 after access was denied to the system installer state file. Component-level verification did not install the application.

Before release, test these steps in a clean Windows VM.

1. Install as a normal user with and without the desktop shortcut. Launch from Start without a system Java installation.
2. Create a project, a paid invoice, income, an attachment and a backup. Reopen, export both formats and verify printing.
3. Install a higher version from the same installer family. Verify balances, files and settings. For a new release, update the version in the application, Maven, packaging scripts and setup metadata together.
4. Remove the app from Installed apps. Verify the application and shortcuts disappeared and the database, attachments and backups remain. Reinstall and reopen that project.
