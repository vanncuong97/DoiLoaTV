$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$android = "$env:LOCALAPPDATA\Android\Sdk\platforms\android-35\android.jar"
$out = Join-Path $root ("build\check-" + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $out | Out-Null
# Use a memory-only Socket and a test clock. Never connect to a real device.
$transport = Get-Content -LiteralPath (Join-Path $root 'src\LocalAudio.java') -Raw
$transport.Replace('SystemClock.elapsedRealtime()', 'System.currentTimeMillis()').Replace('Log.w(', 'TransportTest.warning(') | Set-Content -LiteralPath "$out\LocalAudio.java" -Encoding utf8NoBOM
javac --release 8 -encoding UTF-8 -Xlint:-options -classpath $android -d $out "$out\LocalAudio.java" "$root\src\AccessSetup.java" "$root\src\Protocol.java" "$root\src\VoiceCommands.java" "$root\src\FinalQuery.java" "$PSScriptRoot\TransportTest.java"
if ($LASTEXITCODE) { throw 'compile' }
java -cp "$out;$android" vn.cuong.doiloa.TransportTest
if ($LASTEXITCODE) { throw 'test' }
