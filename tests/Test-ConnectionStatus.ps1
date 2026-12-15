$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$out = Join-Path $root 'build\connectionstatus'
New-Item -ItemType Directory -Path $out -Force | Out-Null
$sources = @("$root\src\Protocol.java", "$root\src\RouteSupport.java", "$root\src\ConnectionStatus.java", "$PSScriptRoot\ConnectionStatusTest.java")
javac --release 8 -encoding UTF-8 -Xlint:-options -d $out $sources
if ($LASTEXITCODE) { throw 'Connection status test compilation failed' }
java -cp $out vn.cuong.doiloa.ConnectionStatusTest
if ($LASTEXITCODE) { throw 'Connection status tests failed' }
