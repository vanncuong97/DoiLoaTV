$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$android = "$env:LOCALAPPDATA\Android\Sdk\platforms\android-35\android.jar"
$out = Join-Path $root ("build\route-" + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $out | Out-Null
javac --release 8 -encoding UTF-8 -Xlint:-options -classpath $android -d $out "$root\src\AudioEngine.java" "$root\src\RouteSupport.java" "$root\src\Protocol.java" "$PSScriptRoot\RoutingTest.java"
if ($LASTEXITCODE) { throw 'compile' }
java -cp "$out;$android" vn.cuong.doiloa.RoutingTest
if ($LASTEXITCODE) { throw 'test' }
