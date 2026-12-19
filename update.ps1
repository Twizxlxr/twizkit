<#
.SYNOPSIS
Updates TwizKit to a new Minecraft version: sets the version, builds, runs the full test and (optionally) installs it.

.EXAMPLE
.\update.ps1
Updates to the newest Minecraft snapshot or release, builds and tests.

.EXAMPLE
.\update.ps1 26.5-snapshot-2 -Install
Updates to that version, builds, tests and puts the jar in the Modrinth instance.

.EXAMPLE
.\update.ps1 -Install -Instance "Fabric 26.5"
Same, into a different Modrinth instance.
#>
param(
    [Parameter(Position = 0)]
    [string]$Version,
    [switch]$Install,
    [string]$Instance = "Fabric 26.4",
    [switch]$SkipTest
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
# cmd and gradlew use the process folder, which Set-Location does not change
[Environment]::CurrentDirectory = $PSScriptRoot
New-Item -ItemType Directory -Force build | Out-Null

function Say($text, $color = "Gray") { Write-Host $text -ForegroundColor $color }
# Runs a Gradle task with all its output in a log file; $LASTEXITCODE says whether it worked.
function Invoke-Gradle($task, $logFile) {
    cmd /c "call `"$PSScriptRoot\gradlew.bat`" $task --console=plain > `"$logFile`" 2>&1"
}
function Get-Prop($name) {
    $line = Get-Content gradle.properties | Where-Object { $_ -match "^$name=" } | Select-Object -First 1
    if ($line) { $line.Substring($name.Length + 1).Trim() } else { $null }
}
function Set-Prop($name, $value) {
    $lines = Get-Content gradle.properties | ForEach-Object { if ($_ -match "^$name=") { "$name=$value" } else { $_ } }
    [IO.File]::WriteAllLines((Join-Path $PSScriptRoot "gradle.properties"), [string[]]$lines, (New-Object Text.UTF8Encoding $false))
}

# ---- 1. Pick the versions ----
$oldVersion = Get-Prop "minecraft_version"
if (-not $Version) {
    Say "Looking up the newest Minecraft version..."
    $manifest = Invoke-RestMethod "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
    $Version = $manifest.latest.snapshot
}
Say "Minecraft: $oldVersion -> $Version" "Cyan"

try {
    $fabricGames = Invoke-RestMethod "https://meta.fabricmc.net/v2/versions/game"
    # Windows PowerShell 5.1 hands back a JSON list as one object: assigning it first splits it up
    if (-not ($fabricGames | Where-Object { $_.version -eq $Version })) {
        Say "Note: Fabric doesn't list $Version yet. The build may fail until it does (usually within hours of a release)." "Yellow"
    }
    $loaders = Invoke-RestMethod "https://meta.fabricmc.net/v2/versions/loader"
    $loader = ($loaders | Where-Object { $_.stable } | Select-Object -First 1).version
    $oldLoader = Get-Prop "loader_version"
    if ($loader -and $loader -ne $oldLoader) {
        Say "Fabric Loader: $oldLoader -> $loader" "Cyan"
        Set-Prop "loader_version" $loader
    }
} catch {
    Say "Couldn't reach Fabric's servers, keeping the current Fabric Loader version." "Yellow"
}
Set-Prop "minecraft_version" $Version

# ---- 2. Build ----
Say "Building..."
Get-ChildItem build\libs\twizkit-*.jar -ErrorAction SilentlyContinue | Remove-Item
Invoke-Gradle "build" "build\update-build.log"
if ($LASTEXITCODE -ne 0) {
    Say "`nBUILD FAILED. Minecraft changed something TwizKit's code uses." "Red"
    $errors = Select-String -Path build\update-build.log -Pattern "error:" -Context 0, 2 | Select-Object -First 15
    if ($errors) {
        $errors | ForEach-Object { Say ($_.Line -replace '^.*[\\/]src[\\/]main[\\/]java[\\/]', '') "White"; $_.Context.PostContext | ForEach-Object { Say "    $_" } }
    } else {
        Get-Content build\update-build.log -Tail 25 | ForEach-Object { Say $_ }
    }
    Say "`nFull log: build\update-build.log" "Gray"
    Say "Ask Claude to fix these, or go back with:  .\update.ps1 $oldVersion" "Yellow"
    exit 1
}
$jar = Get-ChildItem build\libs\twizkit-*.jar | Where-Object { $_.Name -notlike "*-sources.jar" } | Sort-Object LastWriteTime -Descending | Select-Object -First 1
Say "Built $($jar.Name)" "Green"

# ---- 3. Full test ----
$testOk = $true
if (-not $SkipTest) {
    Say "Running the full test. A test game window opens and closes by itself (about 2 minutes)..."
    $crashesBefore = @(Get-ChildItem run\crash-reports -ErrorAction SilentlyContinue).Count
    Invoke-Gradle "runAudit" "build\update-test.log"
    $log = Get-Content build\update-test.log
    $broken = $log | Select-String "AUDIT HOOK BROKEN (.*)" | ForEach-Object { $_.Matches[0].Groups[1].Value }
    $failed = $log | Select-String "SELFTEST (.*)-> FAIL" | ForEach-Object { $_.Matches[0].Groups[1].Value }
    $passed = @($log | Select-String "-> PASS").Count
    $finished = [bool]($log | Select-String "AUDIT SCREENS DRAWN")
    $crashed = @(Get-ChildItem run\crash-reports -ErrorAction SilentlyContinue).Count -gt $crashesBefore

    if ($broken) {
        $testOk = $false
        Say "`nThese hooks no longer fit (TwizKit turns their features off instead of crashing):" "Yellow"
        $broken | ForEach-Object { Say "  - $_" "White" }
    } elseif ($log | Select-String "AUDIT PASSED") {
        Say "All hooks attached." "Green"
    }
    if ($failed) {
        $testOk = $false
        Say "`nSelf-tests that failed:" "Yellow"
        $failed | ForEach-Object { Say "  - $_" "White" }
    }
    if ($crashed -or -not $finished) {
        $testOk = $false
        Say "`nThe test game crashed or stopped early. See run\crash-reports and build\update-test.log." "Red"
    }
    Say "$passed self-tests passed. Screenshots of every feature: run\screenshots\audit\screenshots"
}

# ---- 4. Install ----
if ($Install) {
    $mods = Join-Path $env:APPDATA "ModrinthApp\profiles\$Instance\mods"
    $running = @(Get-CimInstance Win32_Process -Filter "Name='javaw.exe'" | Where-Object { $_.CommandLine -like "*ModrinthApp*" }).Count -gt 0
    if (-not (Test-Path $mods)) {
        Say "`nNot installed: there's no Modrinth instance called '$Instance'. Use -Instance ""Name""." "Red"
    } elseif ($running) {
        Say "`nNot installed: Minecraft is running. Close it and run this again with -Install -SkipTest." "Yellow"
    } else {
        Get-ChildItem $mods -Filter "twizkit-*.jar" | Remove-Item
        Copy-Item $jar.FullName $mods
        Say "`nInstalled $($jar.Name) into '$Instance'." "Green"
    }
}

if ($testOk) {
    Say "`nDone: TwizKit works on Minecraft $Version." "Green"
} else {
    Say "`nTwizKit builds for $Version, but some features are off (see above). It's safe to play; ask Claude to fix the rest." "Yellow"
}
