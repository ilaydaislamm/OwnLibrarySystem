$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$out = Join-Path $root "out"
$connectorDir = "C:\Program Files\MySQL\mysql-connector-j-9.6.0"
$jar = Get-ChildItem -Path $connectorDir -Filter "mysql-connector-j*.jar" | Select-Object -First 1
if (-not $jar) { Write-Error "MySQL connector bulunamadı: $connectorDir" }

New-Item -ItemType Directory -Force -Path $out | Out-Null
$src = Get-ChildItem (Join-Path $root "src") -Filter "*.java" | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -d $out -cp $jar.FullName @src
Set-Location $root
java -cp "$out;$($jar.FullName)" ApiServer
