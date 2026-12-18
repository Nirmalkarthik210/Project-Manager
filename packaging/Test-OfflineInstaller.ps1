[CmdletBinding()]
param([Parameter(Mandatory)][string]$Msi,[Parameter(Mandatory)][string]$Image)
$ErrorActionPreference='Stop'
function Invoke-InstallerMethod($Object,[string]$Name,[object[]]$Parameters=@()) {
    $Object.GetType().InvokeMember($Name,'InvokeMethod',$null,$Object,$Parameters)
}
function Read-InstallerTable([string]$Sql) {
    $view=Invoke-InstallerMethod $db OpenView @($Sql)
    [void](Invoke-InstallerMethod $view Execute)
    while ($null -ne ($record=Invoke-InstallerMethod $view Fetch)) { $record }
}
function Get-InstallerValue($Row,[int]$Index) { $Row.GetType().InvokeMember('StringData','GetProperty',$null,$Row,@($Index)) }
$engine=New-Object -ComObject WindowsInstaller.Installer
$db=Invoke-InstallerMethod $engine OpenDatabase @((Resolve-Path -LiteralPath $Msi).Path,0)
$stream=Read-InstallerTable "SELECT ``Data`` FROM ``_Streams`` WHERE ``Name``='payload.cab'"
$work=New-Item -ItemType Directory -Path (Join-Path (Split-Path (Resolve-Path -LiteralPath $Msi).Path) ('verify-'+[guid]::NewGuid().ToString('N')))
$cab=Join-Path $work.FullName 'payload.cab'
$out=[IO.File]::Create($cab)
try {
    $encoding=[Text.Encoding]::GetEncoding(28591)
    do {
        $chunk=$stream.GetType().InvokeMember('ReadStream','InvokeMethod',$null,$stream,@(1,1048576,1))
        if ($chunk.Length -gt 0) {
            $bytes=$encoding.GetBytes($chunk)
            $out.Write($bytes,0,$bytes.Length)
        }
    } while ($chunk.Length -gt 0)
} finally { $out.Dispose() }
& "$env:WINDIR\System32\expand.exe" '-F:*' $cab $work.FullName | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Cabinet extraction failed.' }
$root=(Resolve-Path -LiteralPath $Image).Path
$dirs=@{}
foreach ($row in (Read-InstallerTable 'SELECT * FROM `Directory`')) {
    $dirs[(Get-InstallerValue $row 1)]=@((Get-InstallerValue $row 2),(Get-InstallerValue $row 3).Split('|')[-1])
}
if ($dirs['INSTALLDIR'][1] -ne 'ProjectManager' -or $dirs['Programs'][0] -ne 'LocalAppDataFolder') {throw 'Unexpected per-user destination'}
$components=@{}
foreach ($row in (Read-InstallerTable 'SELECT * FROM `Component`')) {
    $components[(Get-InstallerValue $row 1)]=Get-InstallerValue $row 3
}
$checked=@{}
foreach ($row in (Read-InstallerTable 'SELECT * FROM `File`')) {
    $id=Get-InstallerValue $row 1
    $folder=$components[(Get-InstallerValue $row 2)]
    $relative=(Get-InstallerValue $row 3).Split('|')[-1]
    while ($folder -ne 'INSTALLDIR') {
        if (!$folder -or !$dirs.ContainsKey($folder)) { throw "Invalid file directory for $id" }
        $relative=Join-Path $dirs[$folder][1] $relative
        $folder=$dirs[$folder][0]
    }
    if ($checked.ContainsKey($relative)) { throw "Duplicate $relative" }
    $checked[$relative]=$true
    $hash=(Get-FileHash -LiteralPath (Join-Path $root $relative)).Hash
    if ($hash -ne (Get-FileHash -LiteralPath (Join-Path $work.FullName $id)).Hash) {throw "File mismatch $relative"}
}
if ($checked.Count -ne @(Get-ChildItem -LiteralPath $root -File -Recurse -Force).Count) { throw 'File count differs' }
$links=@(Read-InstallerTable 'SELECT * FROM `Shortcut`')
if ($links.Count -ne 2) { throw 'Expected two shortcuts' }
foreach ($row in $links) {
    if ((Get-InstallerValue $row 5) -ne '[INSTALLDIR]ProjectManager.exe') { throw 'Invalid shortcut' }
}
Write-Output "Verified $($checked.Count) installed file paths and SHA-256 hashes, and both shortcut targets."
