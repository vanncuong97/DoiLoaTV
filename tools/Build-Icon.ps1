using namespace System.Windows
using namespace System.Windows.Media
using namespace System.Windows.Media.Imaging

# Render the paths and diagonal gradient of the approved 128-unit logo on Windows.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName PresentationCore, WindowsBase
[xml]$svg = Get-Content -LiteralPath "$PSScriptRoot\DoiLoa-01.svg" -Raw -Encoding UTF8
$stops = $svg.svg.defs.linearGradient.stop
$tile = [LinearGradientBrush]::new(
    [ColorConverter]::ConvertFromString($stops[0].'stop-color'),
    [ColorConverter]::ConvertFromString($stops[1].'stop-color'),
    [Point]::new(0,0), [Point]::new(1,1))
$visual = [DrawingVisual]::new()
$dc = $visual.RenderOpen()
$dc.PushTransform([ScaleTransform]::new(4,4))
foreach ($path in $svg.svg.path) {
    $brush = switch ($path.fill) {
        'url(#tile)' { $tile }
        'none'       { $null }
        default      { [SolidColorBrush]::new([ColorConverter]::ConvertFromString($path.fill)) }
    }
    $pen = $null
    if ($path.stroke) {
        $ink = [SolidColorBrush]::new([ColorConverter]::ConvertFromString($path.stroke))
        $pen = [Pen]::new($ink, [double]$path.'stroke-width')
        $pen.StartLineCap = 'Round'
        $pen.EndLineCap = 'Round'
        $pen.LineJoin = 'Round'
    }
    $dc.DrawGeometry($brush, $pen, [Geometry]::Parse('F1 ' + $path.d))
}
$dc.Pop()
$dc.Close()

# Supersample at 3x to keep the outline and arrowheads smooth.
$bitmap = [RenderTargetBitmap]::new(1536,1536,288,288,[PixelFormats]::Pbgra32)
[RenderOptions]::SetBitmapScalingMode($visual, [BitmapScalingMode]::HighQuality)
$bitmap.Render($visual)
$icon = [TransformedBitmap]::new($bitmap, [ScaleTransform]::new(1.0/3,1.0/3))
$encoder = [PngBitmapEncoder]::new()
$encoder.Frames.Add([BitmapFrame]::Create($icon))
$stream = [IO.File]::Create("$PSScriptRoot\..\res\drawable-nodpi\icon.png")
try { $encoder.Save($stream) } finally { $stream.Dispose() }
