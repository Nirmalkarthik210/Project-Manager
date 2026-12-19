# Windows builds and installation

## Available packages

The portable ZIP contains a complete 64-bit application folder. Extract it and launch ProjectManager.exe. The setup EXE contains a per-user MSI made from the same folder. Both include JavaFX, SQLite and a runtime created by Temurin JDK 25 jlink. No separate Java installation is required to run the application.

The offline installer is an unsigned test build. Close Project Manager and back up the data before testing it. Setup targets `%LOCALAPPDATA%\Programs\ProjectManager`, adds a Start menu entry and offers a desktop shortcut. Windows Settings → Apps → Installed apps is the intended removal path. Application data lives separately under `%LOCALAPPDATA%\ProjectManager`. Do not combine the offline installer and the production WiX installer on one account. They use different upgrade identifiers.

Compare `Get-FileHash .\dist\Unsigned-1.0.3\ProjectManager-1.0.3.exe` with the corresponding entry in `dist\Unsigned-1.0.3\SHA256.txt`. Checksums detect accidental changes. They do not authenticate the publisher.

## Production build

Use a full x64 Windows JDK 25 with jmods, jlink and jpackage. Set JAVA_HOME to its root. The Maven wrapper requires network access on first use. Run from a Windows desktop session with a writable checkout.

```powershell
.\mvnw.cmd -B verify
.\build-windows.bat
.\build-windows.bat installer
```

The first batch command creates a portable image. The installer command builds another image and an EXE. Install a compatible WiX toolset for the latter, such as WiX 3.14 with candle.exe and light.exe on PATH. Use `Get-Command candle,light` to check. Each build prints its directory under target. The script uses jlink for JDK modules and jpackage for the launcher. Third-party JARs remain on the classpath. The portable build passed with JDK 25. The equivalent WiX command succeeded with elevated installer validation. Review the ICE61 downgrade and ICE69 shortcut warnings before distributing a WiX build.

## Offline packaging route

The current image was built with JDK 25 jlink and jpackage. To package an already tested ProjectManager image, use Windows PowerShell 5.1 on x64 Windows with the .NET Framework 4.x C# compiler, Windows Installer automation, makecab and expand. Use a trusted, clean image and a fresh output folder. Your organization must permit running the local scripts.

```powershell
Expand-Archive .\dist\Unsigned-1.0.3\ProjectManager-1.0.3-portable.zip .\target\portable-check
.\packaging\Build-OfflineInstaller.ps1 -Image .\target\portable-check\ProjectManager -Output .\target\offline-release
```

The build creates a cabinet, Windows Installer database and WinForms setup launcher. The test script extracts the embedded cabinet into a new verification directory, checks every file path and SHA-256 hash, and checks both shortcut targets. The launcher verifies its embedded MSI against the build output using the non-installing `--verify` option. Distribute only the final EXE. Keep the MSI and verification files for diagnostics.

## Signing

For the offline installer, supply both `-SigningThumbprint` and `-TimestampServer` to Build-OfflineInstaller.ps1. Use a trusted code-signing certificate in the current user or local machine Personal store and the HTTPS timestamp endpoint specified by the issuer. The build checks the private key, validity dates and certificate trust. It signs the MSI before embedding it and verifies both MSI and setup signatures and timestamps. The packaged application launcher itself is outside this optional step. This path requires validation with a real certificate. The current build is unsigned.

## Verification limits and release checklist

The 1.0.2 offline installer passed package comparison against 1.0.1. Administrative extraction reproduced all 271 files. The 1.0.1 executable opened a disposable demo ledger, followed by two launches of the extracted 1.0.2 executable. All 12 tables matched the original database. Administrative extraction does not register the application with Windows.

Use the following command to check installer identity, version ordering, upgrade rules, action order, destination, payload and shortcuts without installing anything. Use the extracted portable image from the example above. Set $previousMsi to a separately supplied older offline MSI. Set $demo to a closed disposable workspace generated as described in [Development](DEVELOPMENT.md).

```powershell
.\packaging\Test-Upgrade.ps1 -PreviousMsi $previousMsi -CandidateMsi .\dist\Unsigned-1.0.3\ProjectManager-1.0.3.msi -CandidateImage .\target\portable-check\ProjectManager -DemoWorkspace $demo
```

Only in a clean disposable Windows VM, add `-RunInDisposableVM` to exercise MSI installation, upgrade, removal and reinstallation. This mode copies the demo workspace into the test profile and checks retained files after every operation. It leaves demo data in that profile. It has not been run on the development computer.

On 19 December 2026, the initial 1.0.3 upgrade left the launcher missing. The corrected offline MSI records native file versions and verifies them during packaging. On this Windows 11 Home PC with application data reset, the 1.0.2 install, 1.0.3 upgrade, removal and reinstall passed. Both shortcuts and all 271 installed files were checked. The demo database hash stayed unchanged. An isolated restore matched 5 projects, 27 entries and 10 material lines. The installed app then opened with zero business records. The interactive EXE also passed cancellation (1602) and fresh installation (0) in this account. All 271 files matched, both shortcuts existed and the database hash was unchanged. A same-version repair previously returned SecureRepair error 1603. The updated EXE detects this product before installation and displays an already-installed message, verified on this PC. It does not perform a repair. Clean VM testing remains open. This release is intentionally unsigned.

Before release, test these steps in a clean Windows VM.

1. Install as a normal user with and without the desktop shortcut. Launch from Start without a system Java installation.
2. Create a project, a paid invoice, income, an attachment and a backup. Reopen, export both formats and verify digital output.
3. Install a higher version from the same installer family. Verify balances, files and settings. For a new release, update the version in the application, Maven, packaging scripts and setup metadata together.
4. Remove the app from Installed apps. Verify the application and shortcuts disappeared and the database, attachments and backups remain. Reinstall and reopen that project.
