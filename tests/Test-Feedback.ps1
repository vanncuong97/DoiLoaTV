$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot -Parent
$out=Join-Path $root 'build\feedback'
New-Item -ItemType Directory -Path $out -Force | Out-Null
# Standalone unit tests have no aapt build. The real resource names are checked below.
$ids = @('using_tv','using_optical','changed_tv','changed_optical')
$fields = foreach ($id in $ids) {
    $data = [IO.File]::ReadAllBytes("$root\res\raw\$id.ogg")
    if ($data.Length -lt 5000 -or [Text.Encoding]::ASCII.GetString($data,0,4) -cne 'OggS') {
        throw "Invalid prompt $id"
    }
    "static final int $id = $([array]::IndexOf($ids,$id)+1);"
}
"package vn.cuong.doiloa; class R { static class raw { $($fields -join ' ') } }" |
    Set-Content -LiteralPath "$out\R.java" -Encoding utf8NoBOM
javac --release 8 -encoding UTF-8 -Xlint:-options -d $out "$out\R.java" "$root\src\Protocol.java" "$root\src\Feedback.java" "$PSScriptRoot\FeedbackTest.java"
if($LASTEXITCODE){throw 'compile failed'}
java -cp $out vn.cuong.doiloa.FeedbackTest
if($LASTEXITCODE){throw 'feedback failed'}
