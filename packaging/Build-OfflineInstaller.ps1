# Build an offline, per-user Windows Installer database from a jpackage app image.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Image,
    [Parameter(Mandatory)][string]$Output,
    [string]$PreviousMsi,
    [ValidatePattern('^[A-Fa-f0-9]{40}$')][string]$SigningThumbprint,
    [uri]$TimestampServer
)
$ErrorActionPreference='Stop'
if ($SigningThumbprint) {
    $cert=Get-ChildItem Cert:\CurrentUser\My,Cert:\LocalMachine\My -CodeSigningCert |
        Where-Object { $_.Thumbprint -eq $SigningThumbprint -and $_.HasPrivateKey -and
            $_.NotBefore -le (Get-Date) -and $_.NotAfter -gt (Get-Date) } | Select-Object -First 1
    if (!$cert -or !$cert.Verify()) { throw 'A trusted, valid code-signing certificate with its private key is required.' }
    if (!$TimestampServer -or $TimestampServer.Scheme -ne 'https') { throw 'Provide an HTTPS timestamp server for signing.' }
} elseif ($TimestampServer) { throw 'Specify the signing certificate thumbprint.' }
function Set-PackageSignature([string]$Path) {
    if (!$SigningThumbprint) { return }
    $signature=Set-AuthenticodeSignature -LiteralPath $Path -Certificate $cert -HashAlgorithm SHA256 -TimestampServer $TimestampServer.AbsoluteUri
    $verified=Get-AuthenticodeSignature -LiteralPath $Path
    if ($signature.Status -ne 'Valid' -or $verified.Status -ne 'Valid' -or
        $verified.SignerCertificate.Thumbprint -ne $SigningThumbprint -or !$verified.TimeStamperCertificate) {
        throw "Signing or timestamp verification failed for $Path"
    }
}
$root=(Resolve-Path -LiteralPath $Image).Path
$version='1.0.4'
$title='Project Manager'
$upgrade='{8FCD7F98-14AC-4361-8893-0FFD606A26A9}'
$icon=(Resolve-Path -LiteralPath "$PSScriptRoot\..\src\main\resources\icons\project.ico").Path
foreach ($required in 'ProjectManager.exe','app\ProjectManager.cfg',"app\project-manager-$version.jar",'runtime\bin\server\jvm.dll') {
    if (!(Test-Path -LiteralPath (Join-Path $root $required) -PathType Leaf)) { throw "Missing $required" }
}
$destination=(New-Item -ItemType Directory -Path $Output -Force).FullName
$base=Join-Path $destination "ProjectManager-$version"
if ((Test-Path "$base.msi") -or (Test-Path "$base.exe")) { throw "Choose an output directory without an existing installer." }
$work=(New-Item -ItemType Directory -Path (Join-Path $destination ("work-"+[guid]::NewGuid().ToString('N')))).FullName
$files=@(Get-ChildItem -LiteralPath $root -Recurse -File -Force | Sort-Object FullName)
if ($files.Count -gt 32000 -or ($files | Where-Object { $_.Extension -in '.db','.log','.lck' -or $_.Attributes -band [IO.FileAttributes]::ReparsePoint })) { throw 'Unexpected app image contents.' }
$directives=@(
    '.OPTION EXPLICIT','.Set CabinetNameTemplate=payload.cab','.Set DiskDirectoryTemplate=.',
    '.Set Cabinet=on','.Set Compress=on','.Set CompressionType=MSZIP','.Set MaxDiskSize=0',
    '.Set MaxCabinetSize=0'
)
for ($n=0;$n -lt $files.Count;$n++) { $directives+='"'+$files[$n].FullName+'" F'+($n+1) }
$directives | Set-Content -LiteralPath "$work\payload.ddf" -Encoding Default
Push-Location -LiteralPath $work
try {
    & "$env:WINDIR\System32\makecab.exe" /F payload.ddf > cabinet.log
    if ($LASTEXITCODE -ne 0) { Get-Content cabinet.log -Tail 8; throw 'Cabinet creation failed.' }
} finally { Pop-Location }

function Invoke-InstallerMethod($Object,[string]$Name,[object[]]$Parameters=@()) {
    $Object.GetType().InvokeMember($Name,'InvokeMethod',$null,$Object,$Parameters)
}
function Set-InstallerField($Object,[string]$Name,[int]$Index,$Value) {
    $Object.GetType().InvokeMember($Name,'SetProperty',$null,$Object,@($Index,$Value))
}
function New-InstallerGuid([string]$Name) {
    $hash=[Security.Cryptography.SHA256]::Create().ComputeHash([Text.Encoding]::UTF8.GetBytes("$upgrade/$Name"))
    $hash[7]=($hash[7] -band 15) -bor 128
    $hash[8]=($hash[8] -band 63) -bor 128
    ([guid]::new([byte[]]$hash[0..15])).ToString('B').ToUpperInvariant()
}
$engine=New-Object -ComObject WindowsInstaller.Installer
$db=Invoke-InstallerMethod $engine OpenDatabase @("$work\package.msi",3)
$views=@{}
function New-InstallerTable([string]$Name,[string]$Definition,[string]$Key) {
    $fields=@($Definition.Split(',') | ForEach-Object { $parts=$_.Trim().Split(' ',2); '`'+$parts[0]+'` '+$parts[1] })
    $keys=($Key.Split(',') | ForEach-Object { '`'+$_+'`' }) -join ','
    $sql='CREATE TABLE `'+$Name+'` ('+($fields -join ',')+' PRIMARY KEY '+$keys+')'
    $view=Invoke-InstallerMethod $db OpenView @($sql)
    Invoke-InstallerMethod $view Execute
    Invoke-InstallerMethod $view Close
    $columns=($fields | ForEach-Object { $_.Split(' ')[0] }) -join ','
    $sql='INSERT INTO `'+$Name+'` ('+$columns+') VALUES ('+((@('?')*$fields.Count) -join ',')+')'
    $views[$Name]=Invoke-InstallerMethod $db OpenView @($sql)
}
function Add-InstallerRow([string]$Table,[object[]]$Values) {
    $row=Invoke-InstallerMethod $engine CreateRecord @($Values.Count)
    for ($i=0;$i -lt $Values.Count;$i++) {
        $v=$Values[$i]
        if ($null -eq $v) { continue }
        if ($v -is [IO.FileInfo]) { Invoke-InstallerMethod $row SetStream @(($i+1),$v.FullName) }
        elseif ($v -is [int]) { Set-InstallerField $row IntegerData ($i+1) $v }
        else { Set-InstallerField $row StringData ($i+1) ([string]$v) }
    }
    if ($Table -eq '_Streams') {
        $view=Invoke-InstallerMethod $db OpenView @('INSERT INTO `_Streams` (`Name`,`Data`) VALUES (?,?)')
    } else { $view=$views[$Table] }
    Invoke-InstallerMethod $view Execute @($row)
    Invoke-InstallerMethod $view Close
    [void][Runtime.InteropServices.Marshal]::FinalReleaseComObject($row)
}
New-InstallerTable Property 'Property CHAR(72) NOT NULL,Value CHAR(0) NOT NULL LOCALIZABLE' Property
New-InstallerTable Directory 'Directory CHAR(72) NOT NULL,Directory_Parent CHAR(72),DefaultDir CHAR(255) NOT NULL LOCALIZABLE' Directory
New-InstallerTable Feature 'Feature CHAR(38) NOT NULL,Feature_Parent CHAR(38),Title CHAR(64) LOCALIZABLE,Description CHAR(255) LOCALIZABLE,Display SHORT,Level SHORT NOT NULL,Directory_ CHAR(72),Attributes SHORT NOT NULL' Feature
New-InstallerTable Component 'Component CHAR(72) NOT NULL,ComponentId CHAR(38),Directory_ CHAR(72) NOT NULL,Attributes SHORT NOT NULL,Condition CHAR(255),KeyPath CHAR(72)' Component
New-InstallerTable FeatureComponents 'Feature_ CHAR(38) NOT NULL,Component_ CHAR(72) NOT NULL' 'Feature_,Component_'
New-InstallerTable File 'File CHAR(72) NOT NULL,Component_ CHAR(72) NOT NULL,FileName CHAR(255) NOT NULL LOCALIZABLE,FileSize LONG NOT NULL,Version CHAR(72),Language CHAR(20),Attributes SHORT,Sequence SHORT NOT NULL' File
New-InstallerTable Media 'DiskId SHORT NOT NULL,LastSequence SHORT NOT NULL,DiskPrompt CHAR(64) LOCALIZABLE,Cabinet CHAR(255),VolumeLabel CHAR(32),Source CHAR(72)' DiskId
New-InstallerTable Registry 'Registry CHAR(72) NOT NULL,Root SHORT NOT NULL,Key CHAR(255) NOT NULL LOCALIZABLE,Name CHAR(255) LOCALIZABLE,Value CHAR(0) LOCALIZABLE,Component_ CHAR(72) NOT NULL' Registry
New-InstallerTable Shortcut 'Shortcut CHAR(72) NOT NULL,Directory_ CHAR(72) NOT NULL,Name CHAR(128) NOT NULL LOCALIZABLE,Component_ CHAR(72) NOT NULL,Target CHAR(72) NOT NULL,Arguments CHAR(255),Description CHAR(255) LOCALIZABLE,Hotkey SHORT,Icon_ CHAR(72),IconIndex SHORT,ShowCmd SHORT,WkDir CHAR(72)' Shortcut
New-InstallerTable Icon 'Name CHAR(72) NOT NULL,Data OBJECT NOT NULL' Name
New-InstallerTable Upgrade 'UpgradeCode CHAR(38) NOT NULL,VersionMin CHAR(20),VersionMax CHAR(20),Language CHAR(255),Attributes LONG NOT NULL,Remove CHAR(255),ActionProperty CHAR(72) NOT NULL' 'UpgradeCode,VersionMin,VersionMax,Language,Attributes'
New-InstallerTable LaunchCondition 'Condition CHAR(255) NOT NULL,Description CHAR(255) NOT NULL LOCALIZABLE' Condition
foreach ($table in 'InstallExecuteSequence','InstallUISequence','AdminExecuteSequence','AdminUISequence') {
    New-InstallerTable $table 'Action CHAR(72) NOT NULL,Condition CHAR(255),Sequence SHORT' Action
}
$props=@{
    ProductCode=(New-InstallerGuid "product/$version"); ProductName=$title; Manufacturer='Project Manager'
    ProductLanguage='1033'; ProductVersion=$version; UpgradeCode=$upgrade; INSTALLLEVEL='1'
    ARPPRODUCTICON='project.ico'; ARPNOMODIFY='1'; SecureCustomProperties='OLDERPRODUCTS;NEWERPRODUCTS'
}
foreach ($entry in $props.GetEnumerator()) { Add-InstallerRow Property @($entry.Key,$entry.Value) }
Add-InstallerRow Icon @('project.ico',(Get-Item -LiteralPath $icon))
Add-InstallerRow Upgrade @($upgrade,'0.0.0',$version,$null,256,$null,'OLDERPRODUCTS')
Add-InstallerRow Upgrade @($upgrade,$version,$null,$null,2,$null,'NEWERPRODUCTS')
Add-InstallerRow LaunchCondition @('Installed OR (VersionNT64 AND NOT NEWERPRODUCTS)','Requires 64-bit Windows and no newer Project Manager installation.')
Add-InstallerRow Directory @('TARGETDIR',$null,'SourceDir')
foreach ($dir in 'LocalAppDataFolder','DesktopFolder','ProgramMenuFolder') { Add-InstallerRow Directory @($dir,'TARGETDIR','.') }
Add-InstallerRow Directory @('Programs','LocalAppDataFolder','Programs')
Add-InstallerRow Directory @('INSTALLDIR','Programs','PROJMG~1|ProjectManager')
Add-InstallerRow Feature @('Main',$null,$title,$null,1,1,'INSTALLDIR',0)
Add-InstallerRow Feature @('Desktop',$null,'Desktop shortcut',$null,2,2,$null,0)
$directories=@{ $root='INSTALLDIR' }
foreach ($folder in (Get-ChildItem -LiteralPath $root -Directory -Force -Recurse | Sort-Object FullName)) {
    $id='D'+$directories.Count
    Add-InstallerRow Directory @($id,$directories[$folder.Parent.FullName],($id+'|'+$folder.Name))
    $directories[$folder.FullName]=$id
}
for ($n=0;$n -lt $files.Count;$n++) {
    $file=$files[$n]
    $id='F'+($n+1)
    $relative=$file.FullName.Substring($root.Length+1)
    Add-InstallerRow Component @($id,(New-InstallerGuid $relative),$directories[$file.DirectoryName],256,$null,$id)
    Add-InstallerRow FeatureComponents @('Main',$id)
    # MSI compares key file versions before it removes the previous product.
    $info=$file.VersionInfo
    $fileVersion=if ($info.FileVersion) {
        @($info.FileMajorPart,$info.FileMinorPart,$info.FileBuildPart,$info.FilePrivatePart) -join '.'
    }
    Add-InstallerRow File @($id,$id,($id+'|'+$file.Name),[int]$file.Length,$fileVersion,$null,16384,($n+1))
}
foreach ($where in 'DesktopFolder','ProgramMenuFolder') {
    $feature=if ($where -eq 'DesktopFolder') {'Desktop'} else {'Main'}
    $id='Link'+$feature
    Add-InstallerRow Component @($id,(New-InstallerGuid $id),$where,260,$null,$id)
    Add-InstallerRow FeatureComponents @($feature,$id)
    Add-InstallerRow Registry @($id,1,'Software\ProjectManager\Shortcuts',$feature,$version,$id)
    Add-InstallerRow Shortcut @($id,$where,'PROJMG~1|Project Manager',$id,'[INSTALLDIR]ProjectManager.exe',$null,$title,$null,$null,$null,1,'INSTALLDIR')
}
Add-InstallerRow Media @(1,$files.Count,$null,'#payload.cab',$null,$null)
Add-InstallerRow _Streams @('payload.cab',(Get-Item -LiteralPath "$work\payload.cab"))
$sequences=@{
    InstallExecuteSequence='FindRelatedProducts:25 LaunchConditions:100 CostInitialize:800 FileCost:900 CostFinalize:1000 InstallValidate:1400 InstallInitialize:1500 RemoveExistingProducts:1501 ProcessComponents:1600 UnpublishFeatures:1800 RemoveRegistryValues:2600 RemoveShortcuts:3200 RemoveFiles:3500 InstallFiles:4000 CreateShortcuts:4500 WriteRegistryValues:5000 RegisterUser:6000 RegisterProduct:6100 PublishFeatures:6300 PublishProduct:6400 InstallFinalize:6600'
    InstallUISequence='FindRelatedProducts:25 LaunchConditions:100 CostInitialize:800 FileCost:900 CostFinalize:1000 ExecuteAction:1300'
    AdminExecuteSequence='CostInitialize:800 FileCost:900 CostFinalize:1000 InstallValidate:1400 InstallInitialize:1500 InstallAdminPackage:3900 InstallFiles:4000 InstallFinalize:6600'
    AdminUISequence='CostInitialize:800 FileCost:900 CostFinalize:1000 ExecuteAction:1300'
}
foreach ($sequence in $sequences.GetEnumerator()) {
    foreach ($pair in $sequence.Value.Split(' ')) {
        $action,$order=$pair.Split(':')
        $condition=if ($action -in 'FindRelatedProducts','RemoveExistingProducts') {'NOT Installed'} else {$null}
        Add-InstallerRow $sequence.Key @($action,$condition,[int]$order)
    }
}
$summary=$db.GetType().InvokeMember('SummaryInformation','GetProperty',$null,$db,@(12))
foreach ($entry in @{2='Installation Database';3=$title;4='Project Manager';7='x64;1033';9=[guid]::NewGuid().ToString('B').ToUpperInvariant();14=500;15=10;18='Project Manager packaging'}.GetEnumerator()) {
    Set-InstallerField $summary Property $entry.Key $entry.Value
}
Invoke-InstallerMethod $summary Persist
Invoke-InstallerMethod $db Commit
Copy-Item -LiteralPath "$work\package.msi" -Destination "$base.msi"
Set-PackageSignature "$base.msi"
Write-Output "$base.msi"
& "$PSScriptRoot\Test-OfflineInstaller.ps1" -Msi "$base.msi" -Image $root -PreviousMsi $PreviousMsi
$compiler=Join-Path $env:WINDIR 'Microsoft.NET\Framework64\v4.0.30319\csc.exe'
Set-Content -LiteralPath "$work\ProductCode.txt" -Value (New-InstallerGuid "product/$version") -Encoding Ascii -NoNewline
& $compiler /nologo /target:winexe /platform:x64 /optimize+ "/win32icon:$icon" "/out:$base.exe" "/resource:$base.msi,ProjectManager.msi" "/resource:$work\ProductCode.txt,ProductCode" /reference:System.Windows.Forms.dll /reference:System.Drawing.dll "$PSScriptRoot\Setup.cs"
if ($LASTEXITCODE -ne 0) { throw 'Setup compilation failed.' }
Set-PackageSignature "$base.exe"
$digest=(Get-FileHash -LiteralPath "$base.msi").Hash
$check=Start-Process -FilePath "$base.exe" -ArgumentList @('--verify',$digest) -WindowStyle Hidden -PassThru -Wait
if ($check.ExitCode -ne 0) { throw 'Embedded Windows Installer payload verification failed.' }
Write-Output "Verified $base.exe"
