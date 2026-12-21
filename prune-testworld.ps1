<#
.SYNOPSIS
Removes every chunk outside the test world's border, so the save only holds the built areas.
Run after "gradlew runTestWorld". Reads the border from build\testworld.log.
#>
param([string]$World = (Join-Path $PSScriptRoot "run\saves\TwizKit Test World"))
$ErrorActionPreference = "Stop"
$line = Select-String -Path (Join-Path $PSScriptRoot "build\testworld.log") -Pattern "TESTWORLD BORDER (-?\d+) (-?\d+) (\d+)" | Select-Object -Last 1
if (-not $line) { throw "No border found in build\testworld.log" }
$cx = [int]$line.Matches[0].Groups[1].Value; $cz = [int]$line.Matches[0].Groups[2].Value; $size = [int]$line.Matches[0].Groups[3].Value
# chunks that touch the border square (plus one chunk of margin)
$minX = [Math]::Floor(($cx - $size / 2) / 16) - 1; $maxX = [Math]::Floor(($cx + $size / 2) / 16) + 1
$minZ = [Math]::Floor(($cz - $size / 2) / 16) - 1; $maxZ = [Math]::Floor(($cz + $size / 2) / 16) + 1
"Keeping chunks x $minX..$maxX, z $minZ..$maxZ"
$before = (Get-ChildItem $World -Recurse -File | Measure-Object Length -Sum).Sum
$removed = 0
foreach ($folder in "dimensions\minecraft\overworld\region", "dimensions\minecraft\overworld\entities", "dimensions\minecraft\overworld\poi", "region", "entities", "poi") {
    $dir = Join-Path $World $folder
    if (-not (Test-Path $dir)) { continue }
    foreach ($file in Get-ChildItem $dir -Filter "r.*.mca") {
        $parts = $file.BaseName.Split('.')
        $rx = [int]$parts[1]; $rz = [int]$parts[2]
        if ($rx * 32 + 31 -lt $minX -or $rx * 32 -gt $maxX -or $rz * 32 + 31 -lt $minZ -or $rz * 32 -gt $maxZ) {
            Remove-Item $file.FullName; $removed++; continue
        }
        # inside a kept region: forget each chunk outside the border (location and timestamp entries in the header)
        $bytes = [IO.File]::ReadAllBytes($file.FullName)
        if ($bytes.Length -lt 8192) { continue }
        $changed = $false
        for ($i = 0; $i -lt 1024; $i++) {
            $chunkX = $rx * 32 + ($i % 32); $chunkZ = $rz * 32 + [Math]::Floor($i / 32)
            $inside = $chunkX -ge $minX -and $chunkX -le $maxX -and $chunkZ -ge $minZ -and $chunkZ -le $maxZ
            if (-not $inside -and ($bytes[$i * 4] -ne 0 -or $bytes[$i * 4 + 1] -ne 0 -or $bytes[$i * 4 + 2] -ne 0)) {
                for ($b = 0; $b -lt 4; $b++) { $bytes[$i * 4 + $b] = 0; $bytes[4096 + $i * 4 + $b] = 0 }
                $changed = $true
            }
        }
        # repack: copy only the chunks still listed into a fresh file, so the removed ones free their space
        $out = New-Object System.IO.MemoryStream
        $header = New-Object byte[] 8192
        $out.Write($header, 0, 8192)
        $next = 2
        for ($i = 0; $i -lt 1024; $i++) {
            $offset = ([int]$bytes[$i * 4] -shl 16) -bor ([int]$bytes[$i * 4 + 1] -shl 8) -bor [int]$bytes[$i * 4 + 2]
            $count = [int]$bytes[$i * 4 + 3]
            if ($offset -lt 2 -or $count -eq 0 -or ($offset + $count) * 4096 -gt $bytes.Length) { continue }
            $out.Write($bytes, $offset * 4096, $count * 4096)
            $header[$i * 4] = [byte](($next -shr 16) -band 255)
            $header[$i * 4 + 1] = [byte](($next -shr 8) -band 255)
            $header[$i * 4 + 2] = [byte]($next -band 255)
            $header[$i * 4 + 3] = [byte]$count
            for ($b = 0; $b -lt 4; $b++) { $header[4096 + $i * 4 + $b] = $bytes[4096 + $i * 4 + $b] }
            $next += $count
        }
        if ($next -eq 2) {
            Remove-Item $file.FullName
            $removed++
        } else {
            $result = $out.ToArray()
            [Array]::Copy($header, 0, $result, 0, 8192)
            [IO.File]::WriteAllBytes($file.FullName, $result)
        }
    }
}
# the Nether and End are made fresh if you ever go there
foreach ($dim in "DIM-1", "DIM1", "dimensions\minecraft\the_nether", "dimensions\minecraft\the_end") {
    $path = Join-Path $World $dim
    if (Test-Path $path) { Remove-Item $path -Recurse -Force }
}
$after = (Get-ChildItem $World -Recurse -File | Measure-Object Length -Sum).Sum
"Removed $removed region files outside the border. {0:N1} MB -> {1:N1} MB" -f ($before / 1MB), ($after / 1MB)
