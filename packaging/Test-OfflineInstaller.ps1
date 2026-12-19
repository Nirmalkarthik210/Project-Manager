[CmdletBinding()]
param([Parameter(Mandatory)][string]$Msi,[Parameter(Mandatory)][string]$Image,[string]$PreviousMsi)
$ErrorActionPreference='Stop'
function Invoke-InstallerMethod($Object,[string]$Name,[object[]]$Parameters=@()) {
    $Object.GetType().InvokeMember($Name,'InvokeMethod',$null,$Object,$Parameters)
}
function Read-InstallerTable([string]$Sql,$Database=$db) {
    $view=Invoke-InstallerMethod $Database OpenView @($Sql)
    [void](Invoke-InstallerMethod $view Execute)
    while ($null -ne ($record=Invoke-InstallerMethod $view Fetch)) { $record }
}
function Get-InstallerValue($Row,[int]$Index) { $Row.GetType().InvokeMember('StringData','GetProperty',$null,$Row,@($Index)) }
$engine=New-Object -ComObject WindowsInstaller.Installer
$db=Invoke-InstallerMethod $engine OpenDatabase @((Resolve-Path -LiteralPath $Msi).Path,0)
function Get-PackageIdentity($Database) {
    $identity=@{}
    foreach ($row in (Read-InstallerTable 'SELECT * FROM `Property`' $Database)) {
        $identity[(Get-InstallerValue $row 1)]=Get-InstallerValue $row 2
    }
    foreach ($key in 'ProductCode','UpgradeCode','ProductVersion') {
        if (!$identity[$key]) { throw "Missing $key" }
    }
    return $identity
}
$current=Get-PackageIdentity $db
if ($PreviousMsi) {
    $previousDb=Invoke-InstallerMethod $engine OpenDatabase @((Resolve-Path -LiteralPath $PreviousMsi).Path,0)
    $previous=Get-PackageIdentity $previousDb
    if ($previous.UpgradeCode -ne $current.UpgradeCode) { throw 'Installer families differ.' }
    if ([version]$current.ProductVersion -le [version]$previous.ProductVersion) {
        throw "Upgrade requires a higher product version. Previous $($previous.ProductVersion), candidate $($current.ProductVersion)."
    }
    if ($previous.ProductCode -eq $current.ProductCode) { throw 'Major upgrade requires a new product code.' }
}
$rules=@{}
foreach ($row in (Read-InstallerTable 'SELECT * FROM `Upgrade`')) {
    if ((Get-InstallerValue $row 1) -ne $current.UpgradeCode) { throw 'Unexpected upgrade family' }
    $rules[(Get-InstallerValue $row 7)]=$row
}
if (!$rules.OLDERPRODUCTS -or !$rules.NEWERPRODUCTS -or
    (Get-InstallerValue $rules.OLDERPRODUCTS 3) -ne $current.ProductVersion -or
    (Get-InstallerValue $rules.NEWERPRODUCTS 2) -ne $current.ProductVersion -or
    (Get-InstallerValue $rules.OLDERPRODUCTS 5) -ne '256' -or
    (Get-InstallerValue $rules.NEWERPRODUCTS 5) -ne '2') { throw 'Unexpected upgrade boundaries' }
$sequence=@{}
foreach ($row in (Read-InstallerTable 'SELECT * FROM `InstallExecuteSequence`')) {
    $sequence[(Get-InstallerValue $row 1)]=[int](Get-InstallerValue $row 3)
}
$last=0
foreach ($action in 'FindRelatedProducts','LaunchConditions','InstallInitialize','RemoveExistingProducts','ProcessComponents','RemoveShortcuts','RemoveFiles','InstallFiles','CreateShortcuts','InstallFinalize') {
    if ($sequence[$action] -le $last) { throw "Missing or out-of-order installer action $action" }
    $last=$sequence[$action]
}
Write-Output "Verified upgrade boundaries and installation action order for $($current.ProductVersion)."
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
if ($dirs['INSTALLDIR'][1] -ne 'ProjectManager' -or $dirs['INSTALLDIR'][0] -ne 'Programs' -or
    $dirs['Programs'][1] -ne 'Programs' -or $dirs['Programs'][0] -ne 'LocalAppDataFolder') {throw 'Unexpected per-user destination'}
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
    $info=[Diagnostics.FileVersionInfo]::GetVersionInfo((Join-Path $root $relative))
    if ($info.FileVersion) {
        $expected=[version]::new($info.FileMajorPart,$info.FileMinorPart,$info.FileBuildPart,$info.FilePrivatePart)
        if ((Get-InstallerValue $row 5) -ne $expected.ToString()) { throw "Missing or incorrect MSI version for $relative" }
    }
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
