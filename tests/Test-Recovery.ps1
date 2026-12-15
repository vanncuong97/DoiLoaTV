$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$out = Join-Path $root ('build\control-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $out | Out-Null
# Compile the production controller with an in-memory Android facade, queue, and fake clock.
$control = Get-Content -LiteralPath "$root\src\AudioControl.java" -Raw -Encoding UTF8
$control = $control -replace '(?m)^import (android\.|java\.util\.concurrent\.(?:ExecutorService|Executors);).*$', ''
$control.Replace('android.util.Log.', 'Log.').Replace('android.os.SystemClock.elapsedRealtime()', 'Handler.now') |
    Set-Content -LiteralPath "$out\AudioControl.java" -Encoding utf8NoBOM
$files = @('AccessSetup','Protocol','RouteSupport','Recovery','VoiceFeedback') | ForEach-Object { "$root\src\$_.java" }
javac --release 8 -encoding UTF-8 -Xlint:-options -d $out $files "$out\AudioControl.java" "$PSScriptRoot\RecoveryTest.java"
if ($LASTEXITCODE) { throw 'Controller compilation failed' }
java -cp $out vn.cuong.doiloa.RecoveryTest
if ($LASTEXITCODE) { throw 'Recovery tests failed' }
