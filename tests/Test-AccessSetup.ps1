$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$out = Join-Path $root 'build\access'
New-Item -ItemType Directory -Path $out -Force | Out-Null
javac --release 8 -encoding UTF-8 -Xlint:-options -d $out "$root\src\AccessSetup.java" "$PSScriptRoot\AccessSetupTest.java"
if ($LASTEXITCODE) { throw 'Access setup tests did not compile' }
java -cp $out vn.cuong.doiloa.AccessSetupTest
if ($LASTEXITCODE) { throw 'Access setup tests failed' }
$entry = Get-ChildItem -Path "$root\src\*.java" | Select-String -SimpleMatch 'AudioControl.activateAccess('
if (@($entry).Count -ne 1 -or $entry.Filename -ne 'MainActivity.java') { throw 'Setup must be local to the main activity' }
if (Select-String -LiteralPath "$root\src\ControlReceiver.java" -Pattern 'AccessSetup|activateAccess|LocalAudio.activate') { throw 'Unexpected setup entry point' }
