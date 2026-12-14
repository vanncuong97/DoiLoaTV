$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$out = Join-Path $root 'build\voicetest'
[void](New-Item -ItemType Directory -Path $out -Force)
& javac --release 8 -encoding UTF-8 -Xlint:-options -d $out "$root\src\Protocol.java" "$root\src\VoiceCommands.java" "$root\src\VoiceGate.java" "$root\src\PlateGuard.java" "$root\src\VoiceFeedback.java" "$PSScriptRoot\VoiceTest.java"
if ($LASTEXITCODE -ne 0) { throw "Could not compile voice tests" }
& java -cp $out vn.cuong.doiloa.VoiceTest
if ($LASTEXITCODE -ne 0) { throw "Voice tests failed" }
