[CmdletBinding()]
param([string]$Path = '',
      [switch]$Template, [switch]$RequirePass, [switch]$OptionalMic)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
if (-not $PSBoundParameters.ContainsKey('Path')) {
    $Path = Join-Path (Split-Path -Parent $PSScriptRoot) 'docs/DEVICE-RESULTS.csv'
}
if ([string]::IsNullOrWhiteSpace($Path)) { throw 'Path cannot be empty' }
$limits = [ordered]@{PWR=19; VOI=18; MIC=18; CIR=18; R=14}
$lines = @(Get-Content -LiteralPath $Path -Encoding utf8)
if ($lines.Count -ne 95 -or $lines[0] -cne 'case_id,status') { throw 'Expected a two-column header and 94 cases' }
$states = @{}
foreach ($line in $lines[1..94]) {
    if ($line -cnotmatch '^(PWR|VOI|MIC|CIR|R)-[0-9]{2},(Pass|Fail|Blocked|Unrun)$') { throw 'Invalid case or status' }
    $id,$status = $line.Split(',')
    if ($states.ContainsKey($id)) { throw 'Duplicate case' }
    if ($Template -and $status -cne 'Unrun') { throw 'Repository template must be blank' }
    $states[$id] = $status
}
$groups = foreach ($group in $limits.Keys) {
    $total = if ($group -eq 'R') {14} else {20}
    $counts = @{Pass=0;Fail=0;Blocked=0;Unrun=0}
    foreach ($i in 1..$total) {
        $id = '{0}-{1:00}' -f $group,$i
        if (!$states.ContainsKey($id)) { throw "Missing expected case $id" }
        $counts[$states[$id]]++
    }
    $result = if ($OptionalMic -and $group -eq 'MIC' -and $counts.Fail -eq 0 -and ($counts.Blocked + $counts.Unrun) -eq $total) {'Optional'}
        elseif ($counts.Blocked + $counts.Unrun) {'Incomplete'}
        elseif ($counts.Pass -lt $limits[$group]) {'Fail'} else {'Pass'}
    [pscustomobject]@{Group=$group; Pass=$counts.Pass; Fail=$counts.Fail; Blocked=$counts.Blocked
        Unrun=$counts.Unrun; Required=$limits[$group]; Result=$result}
}
$groups
if ($RequirePass -and @($groups | Where-Object { $_.Result -ne 'Pass' -and !($OptionalMic -and $_.Group -eq 'MIC' -and $_.Result -eq 'Optional') }).Count) {
    throw 'Device acceptance incomplete or failed'
}
