$ErrorActionPreference = 'Stop'

$source = 'https://api.2fa.directory/v3/tfa.json'
$target = Join-Path $PSScriptRoot '..\client\core\graph\src\commonMain\kotlin\dev\akkraizen\mnema\core\graph\audit\TwoFactorDirectorySnapshot.kt'
$codes = @{ 'totp' = 't'; 'u2f' = 'u'; 'custom-hardware' = 'h'; 'sms' = 's'; 'call' = 'c'; 'email' = 'e'; 'custom-software' = 'a' }

$sites = Invoke-RestMethod -Uri $source
$entries = [System.Collections.Generic.SortedDictionary[string, string]]::new([System.StringComparer]::Ordinal)
foreach ($site in $sites) {
    $details = $site[1]
    $methods = -join (($details.tfa | ForEach-Object { $codes[$_] } | Where-Object { $_ }) | Sort-Object -Unique)
    if (-not $methods) { continue }
    $domains = @($details.domain) + @($details.'additional-domains' | Where-Object { $_ })
    foreach ($domain in $domains) {
        $name = $domain.ToLowerInvariant()
        if ($name -notmatch '^[a-z0-9.-]+\.[a-z0-9-]+$') { continue }
        $entries[$name] = $methods
    }
}

$parts = [System.Collections.Generic.List[string]]::new()
$current = [System.Text.StringBuilder]::new()
foreach ($entry in $entries.GetEnumerator()) {
    $text = "$($entry.Key)=$($entry.Value)"
    if ($current.Length + $text.Length + 1 -gt 60000) {
        $parts.Add($current.ToString())
        $current.Clear() | Out-Null
    }
    if ($current.Length -gt 0) { $current.Append(' ') | Out-Null }
    $current.Append($text) | Out-Null
}
if ($current.Length -gt 0) { $parts.Add($current.ToString()) }

$date = (Get-Date).ToUniversalTime().ToString('yyyy-MM-dd')
$lines = [System.Collections.Generic.List[string]]::new()
$lines.Add('package dev.akkraizen.mnema.core.graph.audit')
$lines.Add('')
$lines.Add('object TwoFactorDirectorySnapshot {')
$lines.Add("    const val SOURCE = `"$source, $date`"")
$lines.Add('')
$lines.Add('    val entries: Sequence<String>')
$lines.Add('        get() = PARTS.asSequence().flatMap { it.splitToSequence('' '') }.filter(String::isNotEmpty)')
$lines.Add('')
if ($parts.Count -eq 0) {
    $lines.Add('    private val PARTS = listOf<String>()')
} else {
    $lines.Add('    private val PARTS = listOf(')
    for ($i = 0; $i -lt $parts.Count; $i++) { $lines.Add("        PART_$i,") }
    $lines.Add('    )')
    for ($i = 0; $i -lt $parts.Count; $i++) {
        $lines.Add('')
        $lines.Add("    private const val PART_$i = `"$($parts[$i])`"")
    }
}
$lines.Add('}')

$utf8 = [System.Text.UTF8Encoding]::new($false)
[System.IO.File]::WriteAllText((Resolve-Path $target), (($lines -join "`n") + "`n"), $utf8)
Write-Output "$($entries.Count) domains written to $target"
