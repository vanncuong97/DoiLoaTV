# Read-only checks on the 4.0-preview3 Android source tree. No SDK or device needed.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
[xml]$manifest = Get-Content -LiteralPath "$root\AndroidManifest.xml" -Raw -Encoding UTF8
$android = 'http://schemas.android.com/apk/res/android'
$ns = [Xml.XmlNamespaceManager]::new($manifest.NameTable)
$ns.AddNamespace('a', $android)

function Assert-ManifestCount([string]$Path, [int]$Expected) {
    $actual = $manifest.SelectNodes($Path, $ns).Count
    if ($actual -ne $Expected) {
        throw "Expected $Expected match(es), got $actual for $Path"
    }
}

Assert-ManifestCount "/manifest[@package='vn.cuong.doiloa' and @a:versionName='4.0-preview3' and @a:versionCode='4']" 1
Assert-ManifestCount "/manifest/uses-sdk[@a:minSdkVersion='28' and @a:targetSdkVersion='34']" 1
if((Get-Content "$root\Build-Portable.ps1" -Raw) -notmatch "'--min-api','28'" -or
   ((Test-Path "$root\Build.ps1") -and (Get-Content "$root\Build.ps1" -Raw) -notmatch '--min-api 28 ')){
    throw 'Dex must target API 28 in both builds.'
}
Assert-ManifestCount "/manifest/application[@a:label='@string/app']" 1
Assert-ManifestCount "/manifest/application/service[@a:name='.VoiceService' and @a:label='@string/app']" 1
[xml]$strings = Get-Content -LiteralPath "$root\res\values\strings.xml" -Raw -Encoding UTF8
if ($strings.SelectSingleNode("/resources/string[@name='app']").InnerText -cne 'Audio Switch') {
    throw 'Launcher and accessibility service must share the Audio Switch name.'
}
Assert-ManifestCount '/manifest/application/service' 1
$service = "/manifest/application/service[@a:name='.VoiceService' and @a:exported='true' and @a:permission='android.permission.BIND_ACCESSIBILITY_SERVICE']"
Assert-ManifestCount "$service/intent-filter/action[@a:name='android.accessibilityservice.AccessibilityService']" 1
Assert-ManifestCount "$service/meta-data[@a:name='android.accessibilityservice' and @a:resource='@xml/voice']" 1

[xml]$voice = Get-Content -LiteralPath "$root\res\xml\voice.xml" -Raw -Encoding UTF8
$config = $voice.DocumentElement
$flags = $config.GetAttribute('accessibilityFlags', $android) -split '\|'
if ($config.LocalName -cne 'accessibility-service' -or
    $config.GetAttribute('canRequestFilterKeyEvents', $android) -cne 'true' -or
    $flags -cnotcontains 'flagRequestFilterKeyEvents') {
    throw 'VoiceService must request and support filtering remote key events.'
}
if ($config.GetAttribute('packageNames', $android) -cne 'com.google.android.katniss') {
    throw 'VoiceService events must be scoped to the TV Assistant.'
}

# Only Assistant command recognition still needs visibility of another package.
Assert-ManifestCount '/manifest/queries/*' 1
Assert-ManifestCount "/manifest/queries/package[@a:name='com.google.android.katniss']" 1
$code=Get-ChildItem -Path "$root\src\*.java" | Get-Content -Encoding UTF8
if ($code -match 'Giọng 7|android\.speech\.tts|com\.google\.android\.tts|GoogleReader') {
    throw 'Speech must be independent of system TTS.'
}
if (-not ($code -cmatch '"Đọc thông báo"')) {throw 'Expected plain reading switch label'}
if ((Get-ChildItem -Path "$root\res\raw\*.ogg").Count -ne 4) {throw 'Expected four recordings'}

# Device identity is for the diagnostic screen only. Never use it for routing or ADB.
$logic=Get-ChildItem -Path "$root\src\*.java" | Where-Object { $_.Name -ne 'MainActivity.java' } | Get-Content -Encoding UTF8
if($logic -match 'MiTV-MOEU0|ladybird|ULBMIXM|Build\.(MODEL|DEVICE|PRODUCT|BOARD|HARDWARE|VERSION\.INCREMENTAL)') {
    throw 'Remove device and firmware allowlists from audio and ADB code.'
}

# Only INTERNET may be requested. This also covers uses-permission-sdk-23,
# QUERY_ALL_PACKAGES, POST_NOTIFICATIONS, RECORD_AUDIO and WRITE_SECURE_SETTINGS.
Assert-ManifestCount "/manifest/*[starts-with(local-name(), 'uses-permission')]" 1
Assert-ManifestCount "/manifest/uses-permission[@a:name='android.permission.INTERNET']" 1
Assert-ManifestCount "/manifest/uses-feature[@a:name='android.hardware.microphone']" 0
Assert-ManifestCount '/manifest/application/provider' 0
Assert-ManifestCount '/manifest/application/receiver' 1
Assert-ManifestCount "/manifest/application/receiver[@a:name='.ControlReceiver' and @a:exported='true' and @a:permission='android.permission.DUMP']" 1

# Check packaged resources, including renamed key files carrying PEM or keystore headers.
foreach ($directory in 'res', 'assets') {
    $path = Join-Path $root $directory
    if (!(Test-Path -LiteralPath $path)) { continue }
    foreach ($file in Get-ChildItem -LiteralPath $path -File -Force -Recurse) {
        if ($file.Name -match '\.(jks|bks|keystore|p12|pfx|pk8|pem|key|der|dpapi)$|^adbkey(\.|$)') {
            throw "Unexpected key file in application resources: $($file.Name)"
        }
        $bytes = [IO.File]::ReadAllBytes($file.FullName)
        $text = [Text.Encoding]::ASCII.GetString($bytes)
        $prefix = [BitConverter]::ToString($bytes, 0, [Math]::Min(12, $bytes.Length))
        if ($text -match '-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----' -or
            $prefix -match '^(FE-ED-FE-ED|CE-CE-CE-CE|30-82-..-..-02-01-03-30|01-00-00-00-D0-8C-9D-DF)') {
            throw "Possible private key or protected signing data in $($file.Name)"
        }
    }
}

Assert-ManifestCount "/manifest/application[@a:icon='@drawable/icon' and @a:banner='@drawable/banner']" 1
Assert-ManifestCount "/manifest/application/activity[@a:name='.MainActivity' and @a:banner='@drawable/banner']" 1
Add-Type -AssemblyName System.Drawing
function Assert-ImageSize([string]$Name, [int]$Width, [int]$Height) {
    $image = [Drawing.Image]::FromFile("$root\res\drawable-nodpi\$Name.png")
    try {
        if ($image.Width -ne $Width -or $image.Height -ne $Height) {
            throw "$Name.png should be $Width x $Height, got $($image.Width) x $($image.Height)."
        }
    } finally {
        $image.Dispose()
    }
}
Assert-ImageSize 'banner' 960 540
Assert-ImageSize 'icon' 512 512
Write-Output 'Structure 4.0-preview3 passed: VoiceService, visibility, permissions, receiver, resources, banner and icon.'
