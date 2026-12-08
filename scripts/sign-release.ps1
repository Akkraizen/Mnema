param(
    [Parameter(Mandatory = $true)][string]$Key,
    [string]$Release = (Join-Path $PSScriptRoot '..\build\release')
)

$ErrorActionPreference = 'Stop'

$sums = Join-Path $Release 'SHA256SUMS'
if (-not (Test-Path $sums)) { throw "No SHA256SUMS in $Release. Run scripts/release.sh first." }

$signature = "$sums.sig"
if (Test-Path $signature) { Remove-Item $signature }
& ssh-keygen -Y sign -f $Key -n mnema-release $sums
if ($LASTEXITCODE -ne 0) { throw 'ssh-keygen could not sign SHA256SUMS.' }
Write-Output "Signed: $signature"
