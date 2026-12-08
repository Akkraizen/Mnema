$ErrorActionPreference = 'Stop'

Set-Location (Join-Path $PSScriptRoot '..')

$gradleArgs = @('checkArchitecture', 'jvmTest', 'test') + $args
$hasSdkDir = (Test-Path 'local.properties') -and (Select-String -Path 'local.properties' -Pattern '^sdk\.dir=' -Quiet)

if (-not $env:ANDROID_HOME -and -not $env:ANDROID_SDK_ROOT -and -not $hasSdkDir) {
    Write-Host 'Android SDK not found: checking shared and server modules only.'
    $gradleArgs = @('-Pmnema.serverOnly=true') + $gradleArgs
}

if (-not (Get-Command npm -ErrorAction SilentlyContinue)) {
    Write-Host 'npm not found: building the desktop app without the bundled browser extension.'
    $gradleArgs = @('-Pmnema.withoutBrowserExtension=true') + $gradleArgs
}

& .\gradlew.bat @gradleArgs
exit $LASTEXITCODE
