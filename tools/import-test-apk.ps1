[CmdletBinding(DefaultParameterSetName='Actions')]
param(
 [Parameter(Mandatory,ParameterSetName='Actions')][long]$RunId,
 [Parameter(Mandatory,ParameterSetName='Zip')][string]$Archive,
 [Parameter(Mandatory)][ValidatePattern('^[0-9a-fA-F]{64}$')][string]$Sha256
)
$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot -Parent
$config=Get-Content -LiteralPath (Join-Path $root 'app/build.gradle') -Raw
if($config -notmatch "versionName\s+'(\d+\.\d+\.\d+)'"){throw 'Version absente'}
$name="WaxyTV-v$($Matches[1])"
$dist=Join-Path $root 'dist'
New-Item -ItemType Directory -Force -Path $dist | Out-Null
$target=Join-Path $dist "$name.apk"
if(Test-Path -LiteralPath $target){
 if((Get-FileHash -LiteralPath $target).Hash -eq $Sha256){return $target}
 throw "Un autre APK existe déjà dans $target"
}
$stage=Join-Path $dist ([guid]::NewGuid().ToString())
New-Item -ItemType Directory -Path $stage | Out-Null
$apk=Join-Path $stage "$name.apk"
try {
 if($PSCmdlet.ParameterSetName -eq 'Zip'){
  $zip=[IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $Archive).Path)
  try {
   $entry=$zip.GetEntry("$name.apk")
   if(!$entry -or $entry.Length -gt 256MB){throw 'APK inattendu'}
   [IO.Compression.ZipFileExtensions]::ExtractToFile($entry,$apk)
  } finally {$zip.Dispose()}
 } else {
  rtk proxy gh run download $RunId --repo Howaitorufu/WaxyTV --name $name --dir $stage
  if($LASTEXITCODE){throw 'Téléchargement Actions impossible'}
 }
 if((Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash -ne $Sha256){throw 'SHA-256 incorrect'}
 $sdk=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{Join-Path $env:LOCALAPPDATA 'Android/Sdk'}
 $aapt=Get-ChildItem "$sdk/build-tools/*/aapt.exe" | Sort-Object FullName -Descending | Select-Object -First 1
 if(!$aapt){throw 'Android Build Tools absents'}
 rtk proxy python (Join-Path $PSScriptRoot 'verify_apk.py') $apk $aapt.FullName
 if($LASTEXITCODE){throw 'Contrôle APK refusé'}
 rtk proxy java -jar (Join-Path $aapt.DirectoryName 'lib/apksigner.jar') verify $apk
 if($LASTEXITCODE){throw 'Signature invalide'}
 [IO.File]::Move($apk,$target)
 $target
} finally {
 if(Test-Path -LiteralPath $apk){Remove-Item -LiteralPath $apk}
 if(!(Get-ChildItem -LiteralPath $stage -Force)){Remove-Item -LiteralPath $stage}
}
