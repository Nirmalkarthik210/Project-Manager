# Run only in a disposable Windows VM using a clean local account.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$PreviousMsi,
    [Parameter(Mandatory)][string]$CandidateMsi,
    [Parameter(Mandatory)][string]$CandidateImage,
    [Parameter(Mandatory)][string]$DemoWorkspace,
    [switch]$RunInDisposableVM
)
$ErrorActionPreference='Stop'
$previous=(Resolve-Path -LiteralPath $PreviousMsi).Path
$candidate=(Resolve-Path -LiteralPath $CandidateMsi).Path
$image=(Resolve-Path -LiteralPath $CandidateImage).Path
$demo=(Resolve-Path -LiteralPath $DemoWorkspace).Path
if (!(Test-Path -LiteralPath "$demo\database\project.db" -PathType Leaf)) { throw 'Supply a closed demo workspace.' }
& "$PSScriptRoot\Test-OfflineInstaller.ps1" -Msi $candidate -Image $image -PreviousMsi $previous
if (!$RunInDisposableVM) {
    Write-Output 'Package preflight only. No Windows installation requested.'
    return
}
$homeDir=Join-Path $env:LOCALAPPDATA 'ProjectManager'
$install=Join-Path $env:LOCALAPPDATA 'Programs\ProjectManager'
$menu=Join-Path ([Environment]::GetFolderPath('Programs')) 'Project Manager.lnk'
$desktop=Join-Path ([Environment]::GetFolderPath('DesktopDirectory')) 'Project Manager.lnk'
foreach ($path in $homeDir,$install,$menu,$desktop,"$env:LOCALAPPDATA\ConstructionManager",'HKCU:\Software\ProjectManager') {
    if (Test-Path -LiteralPath $path) { throw 'Use a clean disposable account without previous app files or shortcuts.' }
}
$engine=New-Object -ComObject WindowsInstaller.Installer
$family='{8FCD7F98-14AC-4361-8893-0FFD606A26A9}'
$related=$engine.GetType().InvokeMember('RelatedProducts','GetProperty',$null,$engine,@($family))
if ($related.Count -ne 0) { throw 'This account already has a related product.' }
$logs=(New-Item -ItemType Directory -Path (Join-Path $env:TEMP ('PM-check-'+[guid]::NewGuid()))).FullName
Write-Output "Installer logs in $logs"
function Invoke-TestPackage([string]$Name,[string]$Operation,[string]$Package,[string]$Features) {
    $arguments=@($Operation,('"' + $Package + '"'),'/qn','/norestart','/L*v',('"' + $logs + '\' + $Name + '.log"'))
    if ($Features) { $arguments+="ADDLOCAL=$Features" }
    $process=Start-Process -FilePath "$env:WINDIR\System32\msiexec.exe" -ArgumentList $arguments -WindowStyle Hidden -PassThru -Wait
    if ($process.ExitCode -ne 0) { throw "$Name failed with exit code $($process.ExitCode)" }
}
function Assert-TestData {
    foreach ($file in $baseline.Keys) {
        if ((Get-FileHash -LiteralPath (Join-Path $homeDir $file)).Hash -ne $baseline[$file]) {
            throw "Changed data after installer operation: $file"
        }
    }
}
Invoke-TestPackage 'previous' '/i' $previous 'Main'
if (!(Test-Path -LiteralPath $menu) -or (Test-Path -LiteralPath $desktop)) { throw 'Unexpected initial shortcuts' }
Copy-Item -LiteralPath $demo -Destination $homeDir -Recurse
$baseline=@{}
foreach ($file in (Get-ChildItem -LiteralPath $homeDir -File -Recurse -Force)) {
    $baseline[$file.FullName.Substring($homeDir.Length+1)]=(Get-FileHash -LiteralPath $file.FullName).Hash
}
foreach ($phase in 'upgrade','reinstall') {
    Invoke-TestPackage $phase '/i' $candidate 'Main,Desktop'
    Assert-TestData
    if (!(Test-Path -LiteralPath $menu) -or !(Test-Path -LiteralPath $desktop)) { throw 'Missing shortcut' }
    foreach ($file in (Get-ChildItem -LiteralPath $image -File -Recurse -Force)) {
        $installed=Join-Path $install $file.FullName.Substring($image.Length+1)
        if ((Get-FileHash -LiteralPath $installed).Hash -ne (Get-FileHash -LiteralPath $file.FullName).Hash) {
            throw "Installed file mismatch: $installed"
        }
    }
    Invoke-TestPackage "remove-$phase" '/x' $candidate ''
    Assert-TestData
    foreach ($path in $menu,$desktop,"$install\ProjectManager.exe") {
        if (Test-Path -LiteralPath $path) { throw "Unexpected leftover: $path" }
    }
}
Write-Output 'Upgrade, reinstall, shortcut and data preservation checks passed. Demo data retained.'
