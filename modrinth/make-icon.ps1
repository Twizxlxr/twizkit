# Draws TwizKit's icon as 64x64 pixel art, scaled up 8x to 512x512 with hard pixel edges.
param([string]$Out = (Join-Path $PSScriptRoot "icon.png"))
Add-Type -AssemblyName System.Drawing

$N = 64
$S = 8
$bmp = New-Object System.Drawing.Bitmap ($N * $S), ($N * $S)
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.Clear([System.Drawing.Color]::Transparent)

function Px($x, $y, $r, $gr, $b, $a = 255) {
    $brush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb($a, $r, $gr, $b))
    $g.FillRectangle($brush, $x * $S, $y * $S, $S, $S)
    $brush.Dispose()
}
function Lerp($a, $b, $t) { [int][Math]::Round($a + ($b - $a) * $t) }

# rounded dark square, slightly lighter at the top (like the loading screens)
$radius = 9
for ($y = 0; $y -lt $N; $y++) {
    for ($x = 0; $x -lt $N; $x++) {
        $dx = [Math]::Max(0, [Math]::Max($radius - $x, $x - ($N - 1 - $radius)))
        $dy = [Math]::Max(0, [Math]::Max($radius - $y, $y - ($N - 1 - $radius)))
        $d = [Math]::Sqrt($dx * $dx + $dy * $dy)
        if ($d -gt $radius) { continue }
        $t = $y / ($N - 1)
        $edge = $d -gt $radius - 1.6 -or $x -lt 1 -or $y -lt 1 -or $x -gt $N - 2 -or $y -gt $N - 2
        if ($edge) {
            Px $x $y (Lerp 0x55 0x3A $t) (Lerp 0x6A 0x45 $t) (Lerp 0x9A 0x6E $t)
        } else {
            Px $x $y (Lerp 0x22 0x10 $t) (Lerp 0x26 0x12 $t) (Lerp 0x30 0x16 $t)
        }
    }
}

# soft glow band behind the letters
for ($y = 14; $y -lt 46; $y++) {
    $a = [int](40 * (1 - [Math]::Abs($y - 30) / 16.0))
    for ($x = 3; $x -lt $N - 3; $x++) { if ($a -gt 0) { Px $x $y 0x8F 0xB3 0xE8 $a } }
}

$T = @("#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#..")
$K = @("#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#")
$scale = 4
$top = 15
$leftT = 10
$leftK = 34

function Glyph($rows, $left, $shadow) {
    for ($r = 0; $r -lt 7; $r++) {
        for ($c = 0; $c -lt 5; $c++) {
            if ($rows[$r][$c] -ne '#') { continue }
            for ($yy = 0; $yy -lt $scale; $yy++) {
                for ($xx = 0; $xx -lt $scale; $xx++) {
                    $x = $left + $c * $scale + $xx
                    $y = $top + $r * $scale + $yy
                    if ($shadow) {
                        Px ($x + 2) ($y + 2) 0x0A 0x0B 0x10
                    } else {
                        # gradient: blue (top left) to violet (bottom right), lit along the top edges
                        $t = (($x - 10) + ($y - 15)) / 70.0
                        $above = $r -gt 0 -and $rows[$r - 1][$c] -eq '#'
                        $light = if ($yy -eq 0 -and -not $above) { 34 } else { 0 }
                        Px $x $y ([Math]::Min(255, (Lerp 0x8F 0xB4 $t) + $light)) ([Math]::Min(255, (Lerp 0xB3 0x9C $t) + $light)) ([Math]::Min(255, (Lerp 0xE8 0xF0 $t) + $light))
                    }
                }
            }
        }
    }
}
Glyph $T $leftT $true
Glyph $K $leftK $true
Glyph $T $leftT $false
Glyph $K $leftK $false

# the loading-bar line under the letters, with a shimmer
$barY = 49
for ($x = 10; $x -lt 54; $x++) {
    $t = ($x - 10) / 43.0
    Px $x $barY (Lerp 0x8F 0xB4 $t) (Lerp 0xB3 0x9C $t) (Lerp 0xE8 0xF0 $t)
    Px $x ($barY + 1) (Lerp 0x8F 0xB4 $t) (Lerp 0xB3 0x9C $t) (Lerp 0xE8 0xF0 $t) 90
}
foreach ($x in 30..33) { Px $x $barY 0xFF 0xFF 0xFF 200 }

# a small sparkle, top right
$cx = 54; $cy = 9
Px $cx $cy 0xFF 0xFF 0xFF
foreach ($o in 1..2) {
    $a = if ($o -eq 1) { 230 } else { 120 }
    Px ($cx + $o) $cy 0xC9 0xD8 0xFF $a; Px ($cx - $o) $cy 0xC9 0xD8 0xFF $a
    Px $cx ($cy + $o) 0xC9 0xD8 0xFF $a; Px $cx ($cy - $o) 0xC9 0xD8 0xFF $a
}

$bmp.Save($Out, [System.Drawing.Imaging.ImageFormat]::Png)
$g.Dispose()
$bmp.Dispose()
"saved $Out"
