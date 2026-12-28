param([string]$File,[switch]$Initialize)
$ErrorActionPreference='Stop'
$name='WaxyTV.Windows.Release.1'
$pub="$PSScriptRoot/../../windows/App/release.pem"
if($Initialize -and !(Test-Path $pub) -and ![Security.Cryptography.CngKey]::Exists($name)){
 $p=[Security.Cryptography.CngKeyCreationParameters]::new()
 $p.KeyUsage=[Security.Cryptography.CngKeyUsages]::Signing
 $p.ExportPolicy=[Security.Cryptography.CngExportPolicies]::None
 $key=[Security.Cryptography.CngKey]::Create([Security.Cryptography.CngAlgorithm]::ECDsaP256,$name,$p)
}else{$key=[Security.Cryptography.CngKey]::Open($name)}
$ec=[Security.Cryptography.ECDsaCng]::new($key)
if($Initialize -and !(Test-Path $pub)){[IO.File]::WriteAllText($pub,$ec.ExportSubjectPublicKeyInfoPem())}
if((Get-Content $pub -Raw).Trim() -ne $ec.ExportSubjectPublicKeyInfoPem().Trim()){throw 'Clé différente'}
if($File){
 $digest=[Convert]::FromHexString((Get-FileHash $File).Hash)
 $sig=$ec.SignHash($digest)
 if(!$ec.VerifyHash($digest,$sig)){throw 'Signature invalide'}
 [Convert]::ToBase64String($sig)
}
