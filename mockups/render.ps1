Add-Type -AssemblyName PresentationCore,PresentationFramework,WindowsBase
$doc = [xml](Get-Content -Raw -Encoding UTF8 (Join-Path $PSScriptRoot 'inclusivacceso.svg'))
$visual = [System.Windows.Media.DrawingVisual]::new()
$dc = $visual.RenderOpen()
function Brush-For([string]$value) {
    if (!$value -or $value -eq 'none') { return $null }
    if ($value.StartsWith('url')) { $value = '#dcebe2' }
    return [System.Windows.Media.BrushConverter]::new().ConvertFromString($value)
}
function Draw-Element($node) {
    $push = 0
    $transform = $node.GetAttribute('transform')
    if ($transform -match 'translate\(([\d.]+) ([\d.]+)\)') {
        $dc.PushTransform([System.Windows.Media.TranslateTransform]::new([double]$Matches[1],[double]$Matches[2])); $push++
    }
    if ($transform -match 'scale\(([\d.]+)\)') {
        $dc.PushTransform([System.Windows.Media.ScaleTransform]::new([double]$Matches[1],[double]$Matches[1])); $push++
    }
    if ($node.GetAttribute('clip-path') -eq 'url(#mapclip)') {
        $dc.PushClip([System.Windows.Media.RectangleGeometry]::new([System.Windows.Rect]::new(20,142,344,145),15,15)); $push++
    }
    $fill = Brush-For ($node.GetAttribute('fill'))
    $stroke = Brush-For ($node.GetAttribute('stroke'))
    $pen = $null
    if ($stroke) {
        $width = 1
        if ($node.HasAttribute('stroke-width')) { $width = [double]$node.GetAttribute('stroke-width') }
        $pen = [System.Windows.Media.Pen]::new($stroke,$width)
        $pen.StartLineCap = 'Round'; $pen.EndLineCap = 'Round'; $pen.LineJoin = 'Round'
    }
    switch ($node.LocalName) {
        'g' { foreach ($child in $node.ChildNodes) { if ($child -is [System.Xml.XmlElement]) { Draw-Element $child } } }
        'rect' {
            $r = [double]$node.GetAttribute('rx')
            $dc.DrawRoundedRectangle($fill,$pen,[System.Windows.Rect]::new([double]$node.GetAttribute('x'),[double]$node.GetAttribute('y'),[double]$node.GetAttribute('width'),[double]$node.GetAttribute('height')),$r,$r)
        }
        'circle' {
            $r = [double]$node.GetAttribute('r')
            $dc.DrawEllipse($fill,$pen,[System.Windows.Point]::new([double]$node.GetAttribute('cx'),[double]$node.GetAttribute('cy')),$r,$r)
        }
        'path' { $dc.DrawGeometry($fill,$pen,[System.Windows.Media.Geometry]::Parse($node.GetAttribute('d'))) }
        'text' {
            $weight = [System.Windows.FontWeights]::Normal
            if ([double]$node.GetAttribute('font-weight') -ge 600) { $weight = [System.Windows.FontWeights]::Bold }
            $font = [System.Windows.Media.Typeface]::new([System.Windows.Media.FontFamily]::new('Arial'),[System.Windows.FontStyles]::Normal,$weight,[System.Windows.FontStretches]::Normal)
            $t = [System.Windows.Media.FormattedText]::new($node.InnerText,[Globalization.CultureInfo]::InvariantCulture,[System.Windows.FlowDirection]::LeftToRight,$font,[double]$node.GetAttribute('font-size'),$fill,1.0)
            $x = [double]$node.GetAttribute('x')
            if ($node.GetAttribute('text-anchor') -eq 'middle') { $x -= $t.Width / 2 }
            $dc.DrawText($t,[System.Windows.Point]::new($x,([double]$node.GetAttribute('y') - $t.Baseline)))
        }
    }
    for ($i=0; $i -lt $push; $i++) { $dc.Pop() }
}
Draw-Element $doc.DocumentElement.ChildNodes.Item(1)
$dc.Close()
$bitmap = [System.Windows.Media.Imaging.RenderTargetBitmap]::new(1440,900,96,96,[System.Windows.Media.PixelFormats]::Pbgra32)
$bitmap.Render($visual)
$encoder = [System.Windows.Media.Imaging.PngBitmapEncoder]::new()
$encoder.Frames.Add([System.Windows.Media.Imaging.BitmapFrame]::Create($bitmap))
$stream = [IO.File]::Create((Join-Path $PSScriptRoot 'inclusivacceso.png'))
try { $encoder.Save($stream) } finally { $stream.Dispose() }
