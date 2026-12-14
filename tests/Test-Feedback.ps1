$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot -Parent
$out=Join-Path $root 'build\feedback'
New-Item -ItemType Directory -Path $out -Force | Out-Null
javac --release 8 -encoding UTF-8 -Xlint:-options -d $out "$root\src\Protocol.java" "$root\src\Feedback.java" "$PSScriptRoot\FeedbackTest.java"
if($LASTEXITCODE){throw 'compile failed'}
java -cp $out vn.cuong.doiloa.FeedbackTest
if($LASTEXITCODE){throw 'feedback failed'}
