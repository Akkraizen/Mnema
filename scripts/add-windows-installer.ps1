param(
    [string]$Release = (Join-Path $PSScriptRoot '..\build\release')
)

$ErrorActionPreference = 'Stop'

$root = Resolve-Path (Join-Path $PSScriptRoot '..')
$buildScript = Get-Content (Join-Path $root 'build.gradle.kts') -Raw
$match = [regex]::Match($buildScript, '(?m)^\s*version\s*=\s*"([^"-]+)')
if (-not $match.Success) { throw 'No version found in build.gradle.kts.' }
$version = $match.Groups[1].Value

$installer = Join-Path $root "client\app\desktop\build\compose\binaries\main\installer\Mnema-windows-$version.exe"
if (-not (Test-Path $installer)) { throw "No installer for $version. Run ./gradlew :client:app:desktop:packageWindowsInstaller first." }
if (-not (Test-Path $Release)) { New-Item -ItemType Directory -Force $Release | Out-Null }

Copy-Item $installer $Release -Force

$lines = Get-ChildItem $Release -File |
    Where-Object { $_.Name -notin @('SHA256SUMS', 'SHA256SUMS.sig') } |
    Sort-Object Name |
    ForEach-Object { '{0}  {1}' -f (Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant(), $_.Name }
[IO.File]::WriteAllText((Join-Path $Release 'SHA256SUMS'), (($lines -join "`n") + "`n"))

$signature = Join-Path $Release 'SHA256SUMS.sig'
if (Test-Path $signature) { Remove-Item $signature }
Write-Output "Added Mnema-windows-$version.exe to $Release and rewrote SHA256SUMS. Sign it with scripts/sign-release.ps1."
