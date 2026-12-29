$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$srcIcon = Join-Path $PSScriptRoot "..\..\pc-mauve\installer\assets\mauve-256.png"
$outDir = Join-Path $PSScriptRoot "..\Resources"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

$orig = [System.Drawing.Image]::FromFile($srcIcon)

function Save-ResizedIcon {
  param([string]$name, [int]$size)
  $bmp = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
  $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
  $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
  $g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
  $g.DrawImage($orig, 0, 0, $size, $size)
  $g.Dispose()
  $dest = Join-Path $outDir $name
  $bmp.Save($dest, [System.Drawing.Imaging.ImageFormat]::Png)
  $bmp.Dispose()
}

function Save-LaunchImage {
  param([string]$name, [int]$w, [int]$h, [int]$iconSize)
  $bmp = New-Object System.Drawing.Bitmap($w, $h, [System.Drawing.Imaging.PixelFormat]::Format24bppRgb)
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
  $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
  $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
  $g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
  $bg = [System.Drawing.ColorTranslator]::FromHtml("#140E12")
  $g.Clear($bg)
  $x = [int](($w - $iconSize) / 2)
  $y = [int](($h - $iconSize) / 2)
  $g.DrawImage($orig, $x, $y, $iconSize, $iconSize)
  $g.Dispose()
  $dest = Join-Path $outDir $name
  $bmp.Save($dest, [System.Drawing.Imaging.ImageFormat]::Png)
  $bmp.Dispose()
}

Save-ResizedIcon "Icon-76.png" 76
Save-ResizedIcon "Icon-76@2x.png" 152
Save-ResizedIcon "Icon-40.png" 40
Save-ResizedIcon "Icon-40@2x.png" 80
Save-ResizedIcon "Icon-29.png" 29
Save-ResizedIcon "Icon-29@2x.png" 58

Save-LaunchImage "Default-Portrait~ipad.png" 768 1024 256
Save-LaunchImage "Default-Portrait@2x~ipad.png" 1536 2048 512
Save-LaunchImage "Default-Landscape~ipad.png" 1024 768 256
Save-LaunchImage "Default-Landscape@2x~ipad.png" 2048 1536 512

$orig.Dispose()
Write-Output "Assets generated in $outDir"
