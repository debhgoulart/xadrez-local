<#
.SYNOPSIS
    Packaging script for Windows (app-image / msi / exe) using jlink + jpackage (Java 21 + JavaFX 21 jmods).
.DESCRIPTION
    Set $env:PATH_TO_FX_JMODS to an extracted OpenJFX 21 jmods directory before running.
    Note: --type msi or exe requires WiX Toolset 3.x+ installed on Windows; app-image works without WiX.
#>
param(
    [ValidateSet("app-image", "msi", "exe")]
    [string]$PackageType = "app-image",
    [string]$AppVersion = "0.1.0",
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$PathToFxJmods = $env:PATH_TO_FX_JMODS
)

$ErrorActionPreference = "Stop"

if ([string]::IsNullOrWhiteSpace($PathToFxJmods) -or -not (Test-Path $PathToFxJmods)) {
    Write-Error "PATH_TO_FX_JMODS must point to an extracted OpenJFX 21 jmods directory (download from https://gluonhq.com/products/javafx/)."
    exit 1
}

if ([string]::IsNullOrWhiteSpace($JavaHome) -or -not (Test-Path "$JavaHome\bin\jpackage.exe")) {
    Write-Error "Set JAVA_HOME to a valid JDK 21 installation containing jlink.exe and jpackage.exe."
    exit 1
}

$RootDir = (Resolve-Path "$PSScriptRoot\..\..").Path
Set-Location $RootDir

& mvn -q clean package
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$RuntimeDir = "$RootDir\target\runtime-image"
$InputDir   = "$RootDir\target\jpackage-input"
$DestDir    = "$RootDir\target\installer-windows"

Remove-Item -Recurse -Force $RuntimeDir, $InputDir, $DestDir -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $InputDir, $DestDir | Out-Null

$MainJarFile = Get-ChildItem "$RootDir\target\chesslan-*.jar" | Select-Object -First 1
Copy-Item $MainJarFile.FullName $InputDir
Copy-Item "$RootDir\target\libs\*.jar" $InputDir

& "$JavaHome\bin\jlink.exe" `
    --module-path "$PathToFxJmods;$JavaHome\jmods" `
    --add-modules "java.base,java.sql,java.logging,java.desktop,java.naming,jdk.crypto.ec,javafx.controls,javafx.fxml" `
    --output $RuntimeDir `
    --strip-debug `
    --no-man-pages `
    --no-header-files `
    --compress=2
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$jpackageArgs = @(
    "--type", $PackageType,
    "--name", "ChessLAN",
    "--app-version", $AppVersion,
    "--vendor", "ChessLAN",
    "--description", "Multiplayer LAN Chess Desktop Application",
    "--runtime-image", $RuntimeDir,
    "--input", $InputDir,
    "--main-jar", $MainJarFile.Name,
    "--main-class", "com.chesslan.app.ChessLanLauncher",
    "--dest", $DestDir
)

if (Test-Path "$RootDir\packaging\icons\chesslan.ico") {
    $jpackageArgs += @("--icon", "$RootDir\packaging\icons\chesslan.ico")
}
if ($PackageType -ne "app-image") {
    $jpackageArgs += @("--win-dir-chooser", "--win-menu", "--win-shortcut")
}

& "$JavaHome\bin\jpackage.exe" @jpackageArgs
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host "Windows package generated in: $DestDir"
