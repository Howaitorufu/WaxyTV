param([Parameter(Mandatory)][string]$Work,[string]$Cache)
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
Set-Location "$PSScriptRoot/../.."
$Work=[IO.Path]::GetFullPath($Work)
$null=New-Item -ItemType Directory -Force $Work
$exe=Join-Path $Work WaxyTV.v0.5.20.exe
if(Test-Path $exe){throw 'EXE déjà présent'}
$restoreArgs=@()
if($Cache){
 $restoreArgs=@("--no-restore")
 if(!(Test-Path windows/App/obj/project.assets.json) -or !(Test-Path windows/Setup/obj/project.assets.json)){throw 'Restauration NuGet préalable requise'}
}
rtk proxy dotnet publish windows/App @restoreArgs -c Release -o "$Work/app"
if($Cache){Copy-Item -LiteralPath (Join-Path $Cache WebView2.exe) -Destination $Work}else{
rtk proxy curl.exe -fsSL 'https://go.microsoft.com/fwlink/p/?LinkId=2124703' -o "$Work/WebView2.exe"
}
$auth=Get-AuthenticodeSignature "$Work/WebView2.exe"
if($auth.Status -ne 'Valid' -or $auth.SignerCertificate.Subject -notlike 'CN=Microsoft Corporation,*'){throw 'WebView2'}
if($Cache){Copy-Item -LiteralPath (Join-Path $Cache LGPL.txt) -Destination $Work}else{
rtk proxy curl.exe -fsSL https://raw.githubusercontent.com/spdx/license-list-data/main/text/LGPL-2.1-or-later.txt -o "$Work/LGPL.txt"
}
rtk proxy python windows/tools/Pack.py $Work
rtk proxy dotnet publish windows/Setup @restoreArgs -c Release -o "$Work/setup" "-p:Payload=$Work/app.zip"
Copy-Item "$Work/setup/WaxyTV.Setup.exe" $exe
$sig=& "$PSScriptRoot/Sign.ps1" -File $exe
$sha=(Get-FileHash $exe).Hash.ToLowerInvariant()
$notes=Get-Content windows/RELEASE_NOTES.md | ForEach-Object {$_.Substring(2)}
[ordered]@{versionName='0.5.20';platform='windows-x64';installerUrl='https://github.com/Howaitorufu/WaxyTV/releases/download/v0.5.20-windows/WaxyTV.v0.5.20.exe';size=(Get-Item $exe).Length;sha256=$sha;signature=$sig;releaseNotes=$notes} | ConvertTo-Json | Set-Content "$Work/latest-windows.json" -Encoding utf8NoBOM
Get-FileHash $exe
