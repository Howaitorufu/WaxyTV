#requires -Version 7.5
[CmdletBinding()]
param(
 [ValidateSet('List','Check','Add','Edit','Enable','Disable','Remove')] [string]$Action='List',
 [string]$Id,[string]$Name,[string]$Url,[string]$Description,[string]$Category,
 [ValidateRange(0,1000000)][int]$Order,
 [string]$Path=(Join-Path $PSScriptRoot '../waxystreamfree-sites.json')
)
$ErrorActionPreference='Stop'
$Path=[IO.Path]::GetFullPath($Path)
$utf8=[Text.UTF8Encoding]::new($false,$true)
function Test-Fields($Item,[string[]]$Allowed) {
 $keys=[Collections.Generic.HashSet[string]]::new()
 foreach($property in $Item.EnumerateObject()){
  if($property.Name -cnotin $Allowed -or !$keys.Add($property.Name)){throw 'Champ inconnu ou répété'}
 }
}
function Test-Text($Value,[int]$Limit) {
 if($Value -isnot [string] -or !$Value.Length -or $Value.Length -gt $Limit -or $Value.Trim() -cne $Value -or $Value -match '\p{Cc}'){throw 'Texte invalide'}
}
function Read-Catalog([string]$Json) {
 if($utf8.GetByteCount($Json) -gt 262144){throw 'Taille supérieure à 256 Kio'}
 $doc=[Text.Json.JsonDocument]::Parse($Json,[Text.Json.JsonDocumentOptions]::new())
 try{
  $root=$doc.RootElement
  Test-Fields $root @('schemaVersion','updatedAt','sites')
  if($root.GetProperty('schemaVersion').GetInt32() -ne 1 -or $root.GetProperty('sites').GetArrayLength() -gt 100){throw 'Version ou taille incorrecte'}
  $null=[DateTime]::ParseExact($root.GetProperty('updatedAt').GetString(),"yyyy-MM-dd'T'HH:mm:ss'Z'",[Globalization.CultureInfo]::InvariantCulture)
  $ids=[Collections.Generic.HashSet[string]]::new()
  $urls=[Collections.Generic.HashSet[string]]::new()
  foreach($entry in $root.GetProperty('sites').EnumerateArray()){
   Test-Fields $entry @('id','name','url','order','enabled','description','category')
   $key=$entry.GetProperty('id').GetString()
   if(!$key -or $key -cnotmatch '\A[a-z0-9][a-z0-9_-]{0,63}\z' -or !$ids.Add($key)){throw 'Identifiant invalide ou répété'}
   Test-Text $entry.GetProperty('name').GetString() 60
   $address=$entry.GetProperty('url').GetString()
   Test-Text $address 2048
   if($address -cnotmatch '^https://[a-zA-Z0-9.-]+(:[0-9]+)?([/?#]|$)' -or ![Uri]::IsWellFormedUriString($address,[UriKind]::Absolute)){throw 'URL HTTPS publique requise'}
   $uri=[Uri]$address
   if($uri.Port -lt 1 -or $uri.UserInfo -or $uri.HostNameType -eq 'Basic' -or !$urls.Add($uri.AbsoluteUri)){throw 'URL invalide ou répétée'}
   $rank=$entry.GetProperty('order').GetInt32()
   if($rank -lt 0 -or $rank -gt 1000000){throw 'Ordre invalide'}
   $null=$entry.GetProperty('enabled').GetBoolean()
   foreach($field in $entry.EnumerateObject()){
    if($field.Name -eq 'description'){Test-Text $field.Value.GetString() 300}
    if($field.Name -eq 'category'){Test-Text $field.Value.GetString() 60}
   }
  }
 }finally{$doc.Dispose()}
 return ($Json | ConvertFrom-Json -AsHashtable -DateKind String)
}
$raw=$utf8.GetString([IO.File]::ReadAllBytes($Path))
$data=Read-Catalog $raw
if($Action -eq 'Check'){return}
if($Action -eq 'List'){$data.sites | Sort-Object order,id;return}
$item=$data.sites | Where-Object { $_.id -ceq $Id }
if($Action -eq 'Add'){
 if($item){throw 'Identifiant déjà présent'}
 if(!$Id){$Id=[guid]::NewGuid().ToString('N')}
 $item=[ordered]@{id=$Id;name=$Name;url=$Url;order=$Order;enabled=$true}
 $data.sites=@($data.sites)+@($item)
}elseif(!$item){throw 'Identifiant introuvable'}
switch($Action){
 'Remove' {$data.sites=@($data.sites | Where-Object { $_.id -cne $Id })}
 'Enable' {$item.enabled=$true}
 'Disable' {$item.enabled=$false}
 default {
  foreach($key in 'name','url','description','category','order'){
   if($PSBoundParameters.ContainsKey($key)){
    if($key -in 'description','category' -and !$PSBoundParameters[$key]){$item.Remove($key)}
    else{$item[$key]=$PSBoundParameters[$key]}
   }
  }
 }
}
$data.updatedAt=[DateTime]::UtcNow.ToString("yyyy-MM-dd'T'HH:mm:ss'Z'",[Globalization.CultureInfo]::InvariantCulture)
$json=($data | ConvertTo-Json -Depth 6)+[Environment]::NewLine
$null=Read-Catalog $json
$tmp=$Path+'.'+[guid]::NewGuid().ToString('N')
try{
 [IO.File]::WriteAllText($tmp,$json,$utf8)
 if($utf8.GetString([IO.File]::ReadAllBytes($Path)) -cne $raw){throw 'Le fichier a changé'}
 [IO.File]::Move($tmp,$Path,$true)
}finally{[IO.File]::Delete($tmp)}
$data.sites | Sort-Object order,id
