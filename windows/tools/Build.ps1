param([Parameter(Mandatory)][string]$Work)
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
Set-Location "$PSScriptRoot/../.."
$Work=[IO.Path]::GetFullPath($Work)
$null=New-Item -ItemType Directory -Force $Work
$exe=Join-Path $Work WaxyTV.v0.5.19.exe
if(Test-Path $exe){throw 'EXE déjà présent'}
rtk proxy dotnet publish windows/App -c Release -o "$Work/app"
rtk proxy curl.exe -fsSL 'https://go.microsoft.com/fwlink/p/?LinkId=2124703' -o "$Work/WebView2.exe"
$auth=Get-AuthenticodeSignature "$Work/WebView2.exe"
if($auth.Status -ne 'Valid' -or $auth.SignerCertificate.Subject -notlike 'CN=Microsoft Corporation,*'){throw 'WebView2'}
rtk proxy curl.exe -fsSL https://raw.githubusercontent.com/spdx/license-list-data/main/text/LGPL-2.1-or-later.txt -o "$Work/LGPL.txt"
rtk proxy python windows/tools/Pack.py $Work
rtk proxy dotnet publish windows/Setup -c Release -o "$Work/setup" "-p:Payload=$Work/app.zip"
Copy-Item "$Work/setup/WaxyTV.Setup.exe" $exe
$sig=& "$PSScriptRoot/Sign.ps1" -File $exe
$sha=(Get-FileHash $exe).Hash.ToLowerInvariant()
$notes=Get-Content windows/RELEASE_NOTES.md | ForEach-Object {$_.Substring(2)}
[ordered]@{versionName='0.5.19';platform='windows-x64';installerUrl='https://github.com/Howaitorufu/WaxyTV/releases/download/v0.5.19-windows/WaxyTV.v0.5.19.exe';size=(Get-Item $exe).Length;sha256=$sha;signature=$sig;releaseNotes=$notes} | ConvertTo-Json | Set-Content "$Work/latest-windows.json" -Encoding utf8NoBOM
Get-FileHash $exe
