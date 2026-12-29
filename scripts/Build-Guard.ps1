function Clear-BuildJarOutputs([string]$Libs) {
    if ([IO.Directory]::Exists($Libs)) {
        foreach ($jar in [IO.Directory]::GetFiles($Libs, '*.jar')) { [IO.File]::Delete($jar) }
    }
}

function Open-TargetBuildLock([string]$Name) {
    if ($Name -notmatch '^(fabric|forge|neoforge)-[\d.x]+(-client)?$') {
        throw "Invalid target name: $Name"
    }
    $key = $Name
    if ($script:SharedNeoForgeResolver -and $Name -like 'neoforge-26.4.x*') {
        $key = 'neoforge-26.4.x'
    }
    $locks = Join-Path $Root 'logs'
    [void][IO.Directory]::CreateDirectory($locks)
    try {
        return [IO.File]::Open((Join-Path $locks "$key.lock"), 'OpenOrCreate', 'ReadWrite', 'None')
    } catch [IO.IOException] {
        throw "Could not lock $Name. Check for another build using the target or its resolver. $($_.Exception.Message)"
    }
}

function Invoke-GuardedTargetBuild([string]$Name, [string]$Project, [scriptblock]$Build) {
    $lock = Open-TargetBuildLock $Name
    $previousHome = $env:GRADLE_USER_HOME
    $libs = Join-Path $Project 'build\libs'
    $backup = Join-Path $Root "logs\previous-$Name-$([guid]::NewGuid().ToString('N'))"
    $moved = @()
    $started = $false
    $succeeded = $false
    try {
        if ([IO.Directory]::Exists($libs)) {
            foreach ($jar in [IO.Directory]::GetFiles($libs, '*.jar')) {
                [void][IO.Directory]::CreateDirectory($backup)
                $nameOnly = [IO.Path]::GetFileName($jar)
                [IO.File]::Move($jar, (Join-Path $backup $nameOnly))
                $moved += $nameOnly
            }
        }

        # A previous build's output cannot be mistaken for this invocation's artifact.
        $env:GRADLE_USER_HOME = Join-Path $Root ".gradle-user-home\$Name"
        $started = $true
        & $Build
        $succeeded = $true
    } finally {
        try {
            if (!$succeeded -and $started -and [IO.Directory]::Exists($libs)) {
                Clear-BuildJarOutputs $libs
            }
            foreach ($nameOnly in $moved) {
                $saved = Join-Path $backup $nameOnly
                if ($succeeded) {
                    [IO.File]::Delete($saved)
                } else {
                    [void][IO.Directory]::CreateDirectory($libs)
                    [IO.File]::Move($saved, (Join-Path $libs $nameOnly))
                }
            }
            if ([IO.Directory]::Exists($backup)) { [IO.Directory]::Delete($backup) }
        } finally {
            $env:GRADLE_USER_HOME = $previousHome
            $lock.Dispose()
        }
    }
}

function Copy-BuildArtifact([string]$Source, [string]$Destination) {
    if ([IO.FileInfo]::new($Source).Length -eq 0) { throw "Empty artifact: $Source" }
    $staged = "$Destination.$([guid]::NewGuid().ToString('N')).tmp"
    try {
        [IO.File]::Copy($Source, $staged)
        if ([IO.File]::Exists($Destination)) {
            [IO.File]::Replace($staged, $Destination, [NullString]::Value)
        } else {
            [IO.File]::Move($staged, $Destination)
        }
    } finally {
        if ([IO.File]::Exists($staged)) { [IO.File]::Delete($staged) }
    }
}

function Invoke-BuildLauncher([string]$Launcher, [string[]]$Arguments, [scriptblock]$Print = { param($line) Write-Host $line }) {
    $start = New-Object Diagnostics.ProcessStartInfo
    $start.FileName = $env:ComSpec
    $start.Arguments = '/d /v:off /s /c ""%MINECRAFT_BUILD_LAUNCHER%" {0} 2>&1"' -f ($Arguments -join ' ')
    $start.EnvironmentVariables['MINECRAFT_BUILD_LAUNCHER'] = $Launcher
    $start.WorkingDirectory = (Get-Location).ProviderPath
    $start.UseShellExecute = $false
    $start.RedirectStandardOutput = $true
    $process = [Diagnostics.Process]::Start($start)
    try {
        while ($null -ne ($line = $process.StandardOutput.ReadLine())) { & $Print $line }
        $process.WaitForExit()
        return $process.ExitCode
    } finally {
        $process.Dispose()
    }
}
