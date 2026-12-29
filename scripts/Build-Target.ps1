param(
 [Parameter(Mandatory=$true)][string]$Target,
 [Parameter(Mandatory=$true)][string]$GradleVersion,
 [Parameter(Mandatory=$true)][int]$JavaVersion,
 [string]$LogPath,
 [switch]$Clean
)
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
. (Join-Path $PSScriptRoot 'Build-Guard.ps1')
function Invoke-PlacableBuild {
$project=Join-Path $root "versions\$Target"
if (!(Test-Path (Join-Path $project 'build.gradle'))) { throw "Missing project: $project" }
$globalGradleDir = 'C:\Gradle'
$logsDir = Join-Path $root 'logs'
New-Item -ItemType Directory -Force -Path $logsDir | Out-Null
$distDir = Join-Path $root 'dist'
New-Item -ItemType Directory -Force -Path $distDir | Out-Null
if ([string]::IsNullOrWhiteSpace($LogPath)) {
 $LogPath = Join-Path $logsDir ("build-{0}-{1}.log" -f $Target,(Get-Date -Format 'yyyyMMdd-HHmmss'))
}
$transcriptStarted = $false
try {
 Start-Transcript -Path $LogPath -Force | Out-Null
 $transcriptStarted = $true
} catch {
 Write-Warning "Could not create build transcript: $($_.Exception.Message)"
}
function Get-JavaMajor([string]$candidate) {
 # Read the JDK metadata rather than running `java -version`. On Windows
 # PowerShell 5.1, Java writes its version to stderr, and 2>&1 converts
 # that harmless output into a NativeCommandError under Stop preference.
 if ([string]::IsNullOrWhiteSpace($candidate)) { return 0 }
 $candidate=$candidate.Trim('"').TrimEnd('\')
 $javaExe=Join-Path $candidate 'bin\java.exe'
 $javacExe=Join-Path $candidate 'bin\javac.exe'
 $release=Join-Path $candidate 'release'
 if (!(Test-Path -LiteralPath $javaExe -PathType Leaf) -or !(Test-Path -LiteralPath $javacExe -PathType Leaf)) { return 0 }
 if (Test-Path -LiteralPath $release -PathType Leaf) {
  $entry=Get-Content -LiteralPath $release | Where-Object { $_ -match '^JAVA_VERSION=' } | Select-Object -First 1
  if ($entry -match '^JAVA_VERSION="?(?:1\.)?(\d+)') { return [int]$Matches[1] }
 }
 # For uncommon JDKs without a release file, use a process API to read
 # stderr as ordinary text (no PowerShell NativeCommandError conversion).
 try {
  $psi=New-Object System.Diagnostics.ProcessStartInfo
  $psi.FileName=$javaExe
  $psi.Arguments='-version'
  $psi.UseShellExecute=$false
  $psi.RedirectStandardError=$true
  $psi.RedirectStandardOutput=$true
  $psi.CreateNoWindow=$true
  $process=[System.Diagnostics.Process]::Start($psi)
  $versionText=$process.StandardError.ReadToEnd()+$process.StandardOutput.ReadToEnd()
  $process.WaitForExit()
  $process.Dispose()
  if ($versionText -match '(?:version |openjdk )"?(?:1\.)?(\d+)') { return [int]$Matches[1] }
 } catch { return 0 }
 return 0
}
# JAVA17_HOME/JAVA21_HOME/JAVA25_HOME override; otherwise search installed JDK directories.
$candidates=New-Object System.Collections.Generic.List[string]
foreach($path in @([Environment]::GetEnvironmentVariable("JAVA${JavaVersion}_HOME"), $env:JAVA_HOME)) { if($path){$candidates.Add($path)} }
foreach($base in @('C:\Program Files\Java','C:\Program Files\Eclipse Adoptium','C:\Program Files\Microsoft','C:\Program Files\BellSoft','C:\Program Files\Amazon Corretto','C:\Program Files\Zulu','C:\Program Files\Microsoft\jdk-25', "$env:USERPROFILE\.jdks")) {
 if(Test-Path $base){
  $candidates.Add($base)
  Get-ChildItem $base -Directory -ErrorAction SilentlyContinue | ForEach-Object { $candidates.Add($_.FullName) }
 }
}
$jdk=$null
foreach($candidate in $candidates){if((Get-JavaMajor $candidate) -eq $JavaVersion){$jdk=$candidate;break}}
if(!$jdk){
 Write-Host "No JDK $JavaVersion installation was found for $Target." -ForegroundColor Yellow
 Write-Host "This is not a Gradle compilation failure. Install a JDK $JavaVersion (not just a JRE)."
 Write-Host "Or set JAVA${JavaVersion}_HOME to its installation folder (containing release and bin\javac.exe)."
 throw "Missing Java $JavaVersion JDK for $Target. Current JAVA_HOME: $env:JAVA_HOME"
}
if ($Target -eq 'fabric-1.20.1') {
 $java17=$null
 $toolchainCandidates=@([Environment]::GetEnvironmentVariable('JAVA17_HOME')) + @($candidates)
 foreach($candidate in $toolchainCandidates){if((Get-JavaMajor $candidate) -eq 17){$java17=$candidate;break}}
 if(!$java17){throw 'Fabric 1.20.1 requires a Java 17 JDK for compilation alongside the Java 21 Gradle JVM. Set JAVA17_HOME.'}
 # Gradle toolchain discovery also supports this explicit environment variable.
 $env:JAVA17_HOME=$java17
}
$env:JAVA_HOME=$jdk
$env:PATH=(Join-Path $jdk 'bin')+';'+$env:PATH
Write-Host "Using Java $JavaVersion at $jdk"
# Resolve installed global Gradle distributions exactly as Jukebox360 does.
# No Gradle wrapper or distribution downloads are attempted.
$gradleDir = Join-Path $globalGradleDir "gradle-$GradleVersion"
$gradleCmd = Join-Path $gradleDir 'bin\gradle.bat'
if (!(Test-Path -LiteralPath $gradleCmd -PathType Leaf)) {
 Write-Host "Global Gradle $GradleVersion is missing: $gradleCmd" -ForegroundColor Red
 Write-Host "This build intentionally never downloads Gradle. Check C:\Gradle or the version mapping in Build-One.bat." -ForegroundColor Yellow
 throw "Missing installed Gradle $GradleVersion for $Target."
}
Write-Host "Using global Gradle $GradleVersion from $gradleDir" -ForegroundColor DarkGray
$previousGradleHome = $env:GRADLE_USER_HOME
$gradleUserHome = $env:GRADLE_USER_HOME
New-Item -ItemType Directory -Force -Path $gradleUserHome | Out-Null
$env:GRADLE_USER_HOME = $gradleUserHome
Push-Location $project
try {
 Write-Host "=== $Target | Java $JavaVersion | Gradle $GradleVersion ===" -ForegroundColor Cyan
 Write-Host "Log: $LogPath" -ForegroundColor DarkGray
 $gradleArgs = @('--console=plain', '--no-daemon', '--no-watch-fs')
 if ($Clean) { $gradleArgs += 'clean' }
 $gradleArgs += 'build'
 # Route native output through cmd.exe (avoids PowerShell 5.1's false errors
 # on programs writing ordinary diagnostics to stderr), preserving exit code.
 Write-Host "Running: $gradleCmd $gradleArgs"
 $gradleExit = Invoke-BuildLauncher $gradleCmd $gradleArgs
 if ($gradleExit -ne 0) { throw "Gradle build exited with $gradleExit for $Target. See $LogPath" }
 $expectedName = switch ($Target) {
  'forge-1.20.1'     { 'PlacablePlants-Expanded-Forge-1.20.1-v1.2.2.jar' }
  'neoforge-1.21.1'  { 'PlacablePlants-Expanded-NeoForge-1.21.1-v1.2.2.jar' }
  'neoforge-26.1.x'  { 'PlacablePlants-Expanded-NeoForge-26.1.x-v1.2.2.jar' }
  'neoforge-26.2.x'  { 'PlacablePlants-Expanded-NeoForge-26.2.x-v1.2.2.jar' }
  'neoforge-26.3.x'  { 'PlacablePlants-Expanded-NeoForge-26.3.x-v1.2.2.jar' }
  'fabric-1.20.1' { 'PlacablePlants-Expanded-Fabric-1.20.1-v1.2.2.jar' }
  'fabric-1.21.1' { 'PlacablePlants-Expanded-Fabric-1.21.1-v1.2.2.jar' }
  'fabric-26.1.x' { 'PlacablePlants-Expanded-Fabric-26.1.x-v1.2.2.jar' }
  'fabric-26.2.x' { 'PlacablePlants-Expanded-Fabric-26.2.x-v1.2.2.jar' }
  'fabric-26.3.x' { 'PlacablePlants-Expanded-Fabric-26.3.x-v1.2.2.jar' }
  'neoforge-26.4.x' { 'PlacablePlants-Expanded-NeoForge-26.4.x-v1.2.2.jar' }
  'fabric-26.4.x' { 'PlacablePlants-Expanded-Fabric-26.4.x-v1.2.2.jar' }
  default { throw "Unknown build target: $Target" }
 }
 $jars = @(Get-ChildItem (Join-Path $project 'build\libs') -Filter $expectedName -File -ErrorAction SilentlyContinue)
 if ($jars.Count -ne 1) { throw "Expected one distributable JAR $expectedName; found $($jars.Count)." }
 Copy-BuildArtifact $jars[0].FullName (Join-Path $distDir $expectedName)
 Write-Host "Collected: $expectedName" -ForegroundColor Green
} finally {
 Pop-Location
 if ($null -eq $previousGradleHome) { Remove-Item Env:GRADLE_USER_HOME -ErrorAction SilentlyContinue }
 else { $env:GRADLE_USER_HOME=$previousGradleHome }
 if ($transcriptStarted) { try { Stop-Transcript | Out-Null } catch {} }
}

}
Invoke-GuardedTargetBuild $Target (Join-Path $Root "versions\$Target") { Invoke-PlacableBuild }
