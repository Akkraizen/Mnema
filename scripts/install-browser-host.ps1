param(
    [switch]$Demo,
    [switch]$Uninstall,
    [string]$DataDirectory = (Join-Path $env:APPDATA "Mnema"),
    [string]$HostDirectory = (Join-Path $env:LOCALAPPDATA "Mnema\browser-host"),
    [string]$ChromiumExtensionId = ""
)

$ErrorActionPreference = "Stop"
$hostName = "dev.akkraizen.mnema"
$extensionId = "mnema@akkraizen.dev"
$registryKey = "HKCU:\Software\Mozilla\NativeMessagingHosts\$hostName"
$chromiumKeys = @(
    "HKCU:\Software\Google\Chrome\NativeMessagingHosts\$hostName",
    "HKCU:\Software\Microsoft\Edge\NativeMessagingHosts\$hostName"
)
$repository = Split-Path -Parent $PSScriptRoot

if ($ChromiumExtensionId -and $ChromiumExtensionId -notmatch '^[a-p]{32}$') {
    throw "The Chrome or Edge extension id is 32 letters from a to p, as shown on the extensions page."
}

if ($Uninstall) {
    if (Test-Path $registryKey) { Remove-Item $registryKey -Force }
    foreach ($key in $chromiumKeys) { if (Test-Path $key) { Remove-Item $key -Force } }
    if (Test-Path $HostDirectory) { Remove-Item $HostDirectory -Recurse -Force }
    Write-Host "The Mnema browser host is removed."
    exit 0
}

if ($Demo) {
    $DataDirectory = Join-Path $repository "client\app\desktop\build\demo-vault"
}

$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin\java.exe" } else { (Get-Command java -ErrorAction Stop).Source }
if (-not (Test-Path $java)) { throw "Java was not found. Set JAVA_HOME to a JDK 25 installation." }

$built = Join-Path $repository "client\app\browser-host\build\install\mnema-browser-host\lib"
if (-not (Test-Path $built)) { throw "Build the host first: .\gradlew :client:app:browser-host:installDist" }

New-Item -ItemType Directory -Force (Join-Path $HostDirectory "lib") | Out-Null
Copy-Item (Join-Path $built "*") (Join-Path $HostDirectory "lib") -Force

$socket = Join-Path $DataDirectory "browser.sock"
$launcher = Join-Path $HostDirectory "mnema-browser-host.bat"
$classpath = Join-Path $HostDirectory "lib\*"
$lines = @(
    "@echo off",
    "`"$java`" --enable-native-access=ALL-UNNAMED -cp `"$classpath`" dev.akkraizen.mnema.app.browserhost.BrowserHostKt `"$socket`" %*"
)
Set-Content -Path $launcher -Value $lines -Encoding ascii

$manifestPath = Join-Path $HostDirectory "$hostName.json"
$manifest = [ordered]@{
    name = $hostName
    description = "Mnema password manager"
    path = $launcher
    type = "stdio"
    allowed_extensions = @($extensionId)
}
[System.IO.File]::WriteAllText($manifestPath, ($manifest | ConvertTo-Json), (New-Object System.Text.UTF8Encoding($false)))

New-Item -Path $registryKey -Force | Out-Null
Set-ItemProperty -Path $registryKey -Name "(default)" -Value $manifestPath

Write-Host "The Mnema browser host is installed for Firefox."

if ($ChromiumExtensionId) {
    $chromiumManifestPath = Join-Path $HostDirectory "$hostName.chromium.json"
    $chromiumManifest = [ordered]@{
        name = $hostName
        description = "Mnema password manager"
        path = $launcher
        type = "stdio"
        allowed_origins = @("chrome-extension://$ChromiumExtensionId/")
    }
    [System.IO.File]::WriteAllText($chromiumManifestPath, ($chromiumManifest | ConvertTo-Json), (New-Object System.Text.UTF8Encoding($false)))
    foreach ($key in $chromiumKeys) {
        New-Item -Path $key -Force | Out-Null
        Set-ItemProperty -Path $key -Name "(default)" -Value $chromiumManifestPath
    }
    Write-Host "The Mnema browser host is installed for Chrome and Edge, extension $ChromiumExtensionId."
}
Write-Host "Vault data directory: $DataDirectory"
