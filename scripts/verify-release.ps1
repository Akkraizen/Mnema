param(
    [string]$Release = (Join-Path $PSScriptRoot '..\build\release')
)

$ErrorActionPreference = 'Stop'

$signers = Join-Path $PSScriptRoot '..\release\allowed_signers'
$sums = Join-Path $Release 'SHA256SUMS'

$arguments = @('-Y', 'verify', '-f', "`"$signers`"", '-I', 'release@mnema', '-n', 'mnema-release', '-s', "`"$sums.sig`"")
$check = Start-Process ssh-keygen -ArgumentList $arguments -RedirectStandardInput $sums -NoNewWindow -Wait -PassThru
if ($check.ExitCode -ne 0) { throw 'The signature of SHA256SUMS does not verify.' }

foreach ($line in Get-Content $sums) {
    $expected, $name = $line -split '\s+\*?', 2
    $actual = (Get-FileHash -Algorithm SHA256 (Join-Path $Release $name)).Hash.ToLowerInvariant()
    if ($actual -ne $expected) { throw "Checksum mismatch: $name" }
    Write-Output "${name}: OK"
}
