param([string]$Stage="stable",[switch]$CleanBuild)
$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force dist | Out-Null
if(!(Test-Path .gradle/debug.jks)){throw "Clé de mise à jour absente"}
$env:JAVA_HOME="$HOME/.jdks/jbr-17.0.14"
$env:ANDROID_HOME="$env:LOCALAPPDATA/Android/Sdk"
$env:ANDROID_USER_HOME="$pwd/.gradle/android"
$env:GRADLE_USER_HOME="$pwd/.gradle/home"
$env:GRADLE_RO_DEP_CACHE="$HOME/.gradle/caches"
$gradle=(Get-ChildItem ~/.gradle/wrapper/dists -Filter gradle.bat -Recurse | Select-Object -First 1).FullName

$log="dist/check-$Stage.log"
$tasks=@("testPlatformDebugUnitTest","assemblePlatformDebug")
if($CleanBuild){$tasks=@("clean")+$tasks}
& $gradle --offline -PlocalDesignStore=true '-PdebugKeyFile=.gradle/debug.jks' -I tools/windows-zipfs.gradle @tasks -x kaptPlatformDebugUnitTestKotlin *> $log
if($LASTEXITCODE){Select-String '^e:|failed|^> Could|^\* What|^A problem' $log | Select-Object -First 12; Get-Content $log -Tail 18; exit 1}
$apk="app/build/verified/outputs/apk/platform/debug/app-platform-debug.apk"
$b="$env:ANDROID_HOME/build-tools/36.0.0"
$bad=& "$b/aapt.exe" dump badging $apk
if(!($bad -contains "sdkVersion:'23'") -or !($bad -match '^leanback-launchable') -or ($bad -match '^native-code') -or !($bad -match "name='fr.waxy.iptv'")){throw "Manifest/ABI"}
$cert=& "$b/apksigner.bat" verify --print-certs $apk
if($LASTEXITCODE -or !($cert -match 'b0acb86e02ea9beeedd3f4c4e032ce3894d6c3b8b4a8d9242ad6b91d9b900fa7')){throw "Signature"}
& "$b/zipalign.exe" -c 4 $apk
if($LASTEXITCODE){throw "Alignment"}
$tests=Get-ChildItem app/build/verified/test-results/testPlatformDebugUnitTest/*.xml | ForEach-Object {([xml](Get-Content $_ -Raw)).testsuite}
$count=($tests | Measure-Object tests -Sum).Sum
if($count -lt 74){throw "Tests manquants"}
"$Stage OK $count tests SDK23 TV signature ABI" | Tee-Object -FilePath $log -Append
python tools/verify_apk.py $apk
if($LASTEXITCODE){throw "APK"}
foreach($check in @("check_publish","check_recent","check_migration")){
 python "tools/$check.py"
 if($LASTEXITCODE){throw $check}
}
python tools/check_indicators.py $apk
if($LASTEXITCODE){throw "Indicateurs"}
if($Stage -eq 'stable'){
 python tools/prepare_update.py $apk --tools $b --test-only
 if($LASTEXITCODE){throw "Canal de test"}
}
