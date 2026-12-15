$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot -Parent
$out=Join-Path $root 'build\feedback'
New-Item -ItemType Directory -Path $out -Force | Out-Null
# Standalone unit tests have no aapt build. The real resource names are checked below.
$ids = @('using_tv','using_optical','changed_tv','changed_optical')
# These hashes bind the four confirmed Vietnamese Google recordings to their roles.
$expected=@{
    using_tv='faead11c8e8440f1fca6cb7f896c3002a99a43799f402a7fa8fac1bd15e5ce6f'
    using_optical='1b8b07288f135b647d3fcf508aa962099e171680cad3f421b50a57f922878444'
    changed_tv='2075bb9231129904a7347eeff243720fd3f45e9230cbd3d8d93f58fd229db49a'
    changed_optical='a9a50e01d5a837cd2712f5bd2fa0419a2acc3bd3d6254751ab49bce785740816'
}
$fields = foreach ($id in $ids) {
    $file = "$root\res\raw\$id.ogg"
    if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $expected[$id]) {
        throw "Unexpected recording for $id"
    }
    $data = [IO.File]::ReadAllBytes($file)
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
