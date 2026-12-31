#requires -Version 7.5
$ErrorActionPreference='Stop'
$tool=Join-Path $PSScriptRoot 'Suggestions.ps1'
$file=[IO.Path]::GetTempFileName()
try {
 [IO.File]::WriteAllText($file,'{"schemaVersion":1,"updatedAt":"2026-01-01T00:00:00Z","sites":[]}')
 $null=& $tool Add -Path $file -Name Test -Url https://a.test -Id one -Order 2
 $null=& $tool Add -Path $file -Name Second -Url https://b.test -Id two -Order 1
 $items=@(& $tool List -Path $file)
 if($items[0].id -ne 'two'){throw 'Tri'}
 $hash=(Get-FileHash $file).Hash
 foreach($bad in @(@{Url='javascript:alert(1)'},@{Url='http://a.test'},@{Url='https://A.test:443/'},@{Url='https://a.test';Id='one'},@{Url='https://user@a.test'})){
  $rejected=$false
  try{$null=& $tool Add -Name Test -Path $file @bad}catch{$rejected=$true}
  if(!$rejected -or (Get-FileHash $file).Hash -ne $hash){throw 'Validation'}
 }
 $items=@(& $tool Edit -Path $file -Id one -Order 0 -Name Modifié -Category Tests)
 if($items[0].id -ne 'one' -or $items[0].name -ne 'Modifié'){throw 'Modification'}
 $items=@(& $tool Disable -Path $file -Id one)
 if($items[0].enabled){throw 'Désactivation'}
 $items=@(& $tool Enable -Path $file -Id one)
 if(!$items[0].enabled){throw 'Réactivation'}
 $null=& $tool Remove -Path $file -Id one
 $null=& $tool Remove -Path $file -Id two
 & $tool Check -Path $file
 if(@(& $tool List -Path $file).Count){throw 'Retrait'}
 'OK'
}finally{[IO.File]::Delete($file)}
