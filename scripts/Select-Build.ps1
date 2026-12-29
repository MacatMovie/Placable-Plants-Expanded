param(
    [Parameter(Position=0)][string]$Selection,
    [switch]$Clean
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$interactive = !$PSBoundParameters.ContainsKey('Selection')
trap {
    Write-Host "Build selector error: $($_.Exception.Message)" -ForegroundColor Red
    if ($interactive) { [void](Read-Host 'Press Enter to close the build selector') }
    exit 1
}

$config = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'build-targets.json') -Raw | ConvertFrom-Json
$loaders = @('Fabric', 'Forge', 'NeoForge')
$letters = 'ABCDEFGHIJKLMNOPRSTUVWXYZ'
$targets = @(
    foreach ($loader in $loaders) {
        $config.Targets | Where-Object Loader -EQ $loader |
            Sort-Object @{Expression = { [version]($_.Minecraft -replace '\.x$', '') }}, Client
    }
)
if (!$targets.Count -or $targets.Count -ne $config.Targets.Count -or $targets.Count -gt $letters.Length) {
    throw 'Define 1 to 25 supported targets in build-targets.json.'
}
$byKey = [ordered]@{}
$byId = @{}
for ($index = 0; $index -lt $targets.Count; $index++) {
    $target = $targets[$index]
    $byKey.Add([string]$letters[$index], $target)
    $byId.Add($target.Id.ToUpperInvariant(), $target)
}

$rule = '=' * [Math]::Max(50, $config.ModName.Length + 19)
if ($interactive) {
    Write-Host $rule
    Write-Host " $($config.ModName) - Build Selector"
    Write-Host $rule
    Write-Host ''
    Write-Host ' [0] Build ALL versions'
    foreach ($loader in $loaders) {
        $keys = @($byKey.Keys | Where-Object { $byKey[$_].Loader -eq $loader })
        if (!$keys.Count) { continue }
        Write-Host ''
        Write-Host " $($loader.ToUpperInvariant())"
        foreach ($key in $keys) {
            $target = $byKey[$key]
            $edition = if ($target.Client) { ' - Client Edition' } else { '' }
            Write-Host " [$key] Minecraft $($target.Minecraft)$edition"
        }
    }
    Write-Host ''
    Write-Host $rule
    Write-Host ' Multiple selections supported (e.g. A B or A, B)'
    Write-Host ' [Q] Exit'
    Write-Host ''
}

while ($true) {
    if ($interactive) { $Selection = Read-Host ' Select build target(s)' }
    if ($null -eq $Selection) { exit 0 }
    $inputKeys = @($Selection.Trim().ToUpperInvariant() -split '[,\s]+')
    if ($inputKeys.Count -eq 1 -and $inputKeys[0] -eq 'Q') { exit 0 }
    if ($inputKeys.Count -eq 1 -and $inputKeys[0] -in @('0', 'ALL')) {
        $selected = $targets
        break
    }

    $invalid = @($inputKeys | Where-Object { !$byKey.Contains($_) -and !$byId.ContainsKey($_) })
    if ($inputKeys.Count -and !$invalid.Count) {
        $selected = @(
            foreach ($key in $inputKeys) {
                if ($byKey.Contains($key)) { $byKey[$key] } else { $byId[$key] }
            }
        ) | Select-Object -Unique -Property Id,Loader,Minecraft,Client,Java,Gradle,Output
        break
    }
    Write-Host 'Choose the displayed target letters, 0 for all, or Q to exit.' -ForegroundColor Yellow
    if (!$interactive) { exit 2 }
}

$logs = Join-Path $root 'logs'
[void][IO.Directory]::CreateDirectory($logs)
$elapsed = [Diagnostics.Stopwatch]::StartNew()
$successful = @()
$failed = @()
foreach ($target in $selected) {
    $label = "$($target.Loader) $($target.Minecraft)"
    if ($target.Client) { $label += ' - Client Edition' }
    $stamp = '{0:yyyyMMdd-HHmmss}-{1}' -f (Get-Date), ([guid]::NewGuid().ToString('N').Substring(0, 8))
    $log = Join-Path $logs "$($target.Id)-$stamp.log"
    Write-Host ''
    Write-Host "Building $label"
    Write-Host "Log: $log"
    $arguments = @('-Target', $target.Id, '-LogPath', $log)
    if ($config.Backend -eq 'Build-Target.ps1') {
        $arguments += @('-GradleVersion', $target.Gradle, '-JavaVersion', $target.Java)
    }
    if ($Clean) { $arguments += '-Clean' }
    & powershell.exe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot $config.Backend) @arguments
    if ($LASTEXITCODE -eq 0) { $successful += $label } else { $failed += $label }
}
$elapsed.Stop()

Write-Host ''
Write-Host $rule
Write-Host "Elapsed: $($elapsed.Elapsed.ToString('hh\:mm\:ss'))"
foreach ($folder in @($selected | ForEach-Object Output | Select-Object -Unique)) {
    Write-Host "Artifact folder: $(Join-Path $root $folder)"
}
Write-Host "Log folder: $logs"
if ($successful.Count) {
    Write-Host "Successful ($($successful.Count))" -ForegroundColor Green
} else {
    Write-Host 'Successful (0)'
}
foreach ($item in $successful) { Write-Host "  $item" }
if ($failed.Count) {
    Write-Host "Failed ($($failed.Count))" -ForegroundColor Red
    foreach ($item in $failed) { Write-Host "  $item" -ForegroundColor Red }
} else {
    Write-Host 'Failed (0)'
}
if ($interactive) { [void](Read-Host 'Press Enter to close the build selector') }
if ($failed.Count) { exit 1 }
exit 0
