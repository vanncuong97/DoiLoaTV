$ErrorActionPreference='Stop'
$root=Split-Path -Parent $PSScriptRoot
$android="$env:LOCALAPPDATA\Android\Sdk\platforms\android-35\android.jar"
$out=Join-Path $root 'build\soundtest'
New-Item -ItemType Directory -Path $out -Force | Out-Null
javac --release 8 -encoding UTF-8 -Xlint:-options -classpath $android -d $out "$root\src\Chime.java" "$root\src\Protocol.java" "$PSScriptRoot\ChimeTest.java"
if ($LASTEXITCODE) {throw "compile"}
java -cp "$out;$android" vn.cuong.doiloa.ChimeTest "$out\AmBao.wav"
if ($LASTEXITCODE) {throw "test"}
