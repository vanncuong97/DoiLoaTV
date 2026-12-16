# Windows PowerShell 5.1+ with a JDK (17 recommended) and Android SDK 35+.
# .\Build-Portable.ps1 builds a locally signed APK for a fresh install.
# .\Build-Portable.ps1 -KeyStorePath C:\keys\release.jks -KeyAlias release
# Supply DOILOA_KEYSTORE_PASSWORD and, if different, DOILOA_KEY_PASSWORD
# through the environment. Only the original signer can update an installed app.
[CmdletBinding()]
param(
    [string]$SdkRoot,
    [string]$KeyStorePath,
    [string]$KeyAlias
)

$ErrorActionPreference = 'Stop'

function Invoke-PortableTool([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "$(Split-Path -Leaf $Program) failed with exit code $LASTEXITCODE."
    }
}

function Find-PortableSdk {
    $roots = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, "$env:LOCALAPPDATA\Android\Sdk")
    if ($SdkRoot) { $roots = @($SdkRoot) }
    foreach ($root in $roots) {
        if (!$root -or !(Test-Path -LiteralPath "$root\platforms" -PathType Container) -or
                !(Test-Path -LiteralPath "$root\build-tools" -PathType Container)) { continue }
        $platform = Get-ChildItem -Directory -LiteralPath "$root\platforms" |
            Where-Object { $_.Name -match '^android-(\d+)$' -and [int]$Matches[1] -ge 35 -and
                (Test-Path -LiteralPath "$($_.FullName)\android.jar" -PathType Leaf) } |
            Sort-Object { [int]$_.Name.Substring(8) } | Select-Object -First 1
        if (!$platform) { continue }
        $versions = Get-ChildItem -Directory -LiteralPath "$root\build-tools" |
            Where-Object { $_.Name -match '^\d+\.\d+\.\d+$' -and [version]$_.Name -ge [version]'35.0.0' } |
            Sort-Object { [version]$_.Name }
        foreach ($version in $versions) {
            $missing = 'aapt.exe','aapt2.exe','d8.bat','zipalign.exe','apksigner.bat' |
                Where-Object { !(Test-Path -LiteralPath (Join-Path $version.FullName $_) -PathType Leaf) }
            if (!$missing) {
                return @{ Android = "$($platform.FullName)\android.jar"; Tools = $version.FullName }
            }
        }
    }
    throw 'Install Android SDK Platform 35 and Build Tools 35.0.0 or newer, then set ANDROID_HOME or pass -SdkRoot.'
}

$sdk = Find-PortableSdk
$tools = $sdk.Tools
$android = $sdk.Android
function Find-JdkTool([string]$Name) {
    if (!$env:JAVA_HOME) { return (Get-Command $Name -CommandType Application -ErrorAction Stop).Source }
    $path = Join-Path $env:JAVA_HOME "bin\$Name"
    if (!(Test-Path -LiteralPath $path -PathType Leaf)) { throw "Check JAVA_HOME. Missing $path." }
    return $path
}

$javac = Find-JdkTool 'javac.exe'
$external = ![string]::IsNullOrWhiteSpace($KeyStorePath)
if ($external) {
    $keystore = (Get-Item -LiteralPath $KeyStorePath -Force).FullName
    if (!(Test-Path -LiteralPath $keystore -PathType Leaf)) { throw 'Expected a keystore file.' }
    if (!$env:DOILOA_KEYSTORE_PASSWORD) { throw 'Set DOILOA_KEYSTORE_PASSWORD before signing.' }
    $storePass = 'env:DOILOA_KEYSTORE_PASSWORD'
    $keyPass = if ($env:DOILOA_KEY_PASSWORD) { 'env:DOILOA_KEY_PASSWORD' } else { $storePass }
    $outputName = 'DoiLoaTV-signed.apk'
} else {
    if ($KeyAlias) { throw '-KeyAlias requires -KeyStorePath.' }
    $keytool = Find-JdkTool 'keytool.exe'
    $outputName = 'DoiLoaTV-debug.apk'
}

$build = Join-Path $PSScriptRoot 'build\portable'
New-Item -ItemType Directory -Force -Path $build | Out-Null
$jobName = 'work-' + [guid]::NewGuid().ToString('N')
$stage = New-Item -ItemType Directory -Path (Join-Path $build $jobName)
$previousPassword = $env:DOILOA_PORTABLE_DEV_PASSWORD
Push-Location -LiteralPath $stage.FullName
try {
    New-Item -ItemType Directory -Path 'generated' | Out-Null
    Invoke-PortableTool "$tools\aapt2.exe" @('compile','--dir',"$PSScriptRoot\res",'-o','resources.zip')
    Invoke-PortableTool "$tools\aapt2.exe" @('link','-I',$android,'--manifest',"$PSScriptRoot\AndroidManifest.xml",
        '--java','generated','-o','raw.apk','resources.zip')
    New-Item -ItemType Directory -Path 'classes' | Out-Null
    $sources = @(Get-ChildItem -LiteralPath @("$PSScriptRoot\src", 'generated') -Recurse -File -Filter '*.java' |
        Select-Object -ExpandProperty FullName)
    Invoke-PortableTool $javac (@('-encoding','UTF-8','--release','8','-Xlint:-options',
        '-classpath',$android,'-d','classes') + $sources)
    # A single input archive keeps the D8 batch invocation short, even in deep checkouts.
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::CreateFromDirectory("$($stage.FullName)\classes", "$($stage.FullName)\classes.jar")
    Invoke-PortableTool "$tools\d8.bat" @('--min-api','28','--lib',$android,'--output','.','classes.jar')
    Invoke-PortableTool "$tools\aapt.exe" @('add','raw.apk','classes.dex')
    Invoke-PortableTool "$tools\zipalign.exe" @('-f','4','raw.apk','aligned.apk')

    if (!$external) {
        # Keep the development key and its per-user DPAPI secret together under ignored build/.
        $development = Join-Path $build 'development'
        $keystore = Join-Path $development 'debug.p12'
        $KeyAlias = 'doiloa-dev'
        if (!(Test-Path -LiteralPath $development)) {
            $newKey = New-Item -ItemType Directory -Path 'development'
            $env:DOILOA_PORTABLE_DEV_PASSWORD = [guid]::NewGuid().ToString('N')
            ConvertTo-SecureString $env:DOILOA_PORTABLE_DEV_PASSWORD -AsPlainText -Force |
                ConvertFrom-SecureString | Set-Content -LiteralPath "$($newKey.FullName)\password.dpapi" -Encoding ASCII
            Invoke-PortableTool $keytool @('-genkeypair','-storetype','PKCS12',
                '-keystore',"$($newKey.FullName)\debug.p12",'-alias',$KeyAlias,
                '-storepass:env','DOILOA_PORTABLE_DEV_PASSWORD','-keypass:env','DOILOA_PORTABLE_DEV_PASSWORD',
                '-keyalg','RSA','-keysize','3072','-validity','10000','-dname','CN=DoiLoaTV Development')
            [IO.Directory]::Move($newKey.FullName, $development)
        }
        $secret = ConvertTo-SecureString (Get-Content -LiteralPath "$development\password.dpapi")
        $env:DOILOA_PORTABLE_DEV_PASSWORD = [Net.NetworkCredential]::new('', $secret).Password
        $storePass = 'env:DOILOA_PORTABLE_DEV_PASSWORD'
        $keyPass = $storePass
    }

    $signArgs = @('sign','--ks',$keystore,'--ks-pass',$storePass,'--key-pass',$keyPass)
    if ($KeyAlias) { $signArgs += @('--ks-key-alias',$KeyAlias) }
    Invoke-PortableTool "$tools\apksigner.bat" ($signArgs + @('--v4-signing-enabled','false',
        '--out',$outputName,'aligned.apk'))
    Invoke-PortableTool "$tools\apksigner.bat" @('verify',$outputName)
    $outputPath = Join-Path $build $outputName
    Move-Item -LiteralPath $outputName -Destination $outputPath -Force
    Write-Output "Verified APK: $outputPath"
} finally {
    $env:DOILOA_PORTABLE_DEV_PASSWORD = $previousPassword
    Pop-Location
    if ($stage.Parent.FullName -eq $build -and $stage.Name -eq $jobName) {
        Remove-Item -LiteralPath $stage.FullName -Recurse -Force
    }
}
