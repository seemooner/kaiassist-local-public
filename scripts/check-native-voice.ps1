[CmdletBinding()]
param([string]$Path = '',
      [switch]$Template, [switch]$RequirePass)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
if (-not $PSBoundParameters.ContainsKey('Path')) {
    $Path = Join-Path (Split-Path -Parent $PSScriptRoot) 'docs/NATIVE-VOICE.csv'
}
if ([string]::IsNullOrWhiteSpace($Path)) { throw 'Path cannot be empty' }
$lines = @(Get-Content -LiteralPath $Path -Encoding utf8)
if ($lines.Count -ne 21 -or $lines[0] -cne 'case_id,status') { throw 'Expected a two-column header and 20 native voice cases' }
$states = @{}
foreach ($line in $lines[1..20]) {
    if ($line -cnotmatch '^NATIVE-(PWR|VOI)-(0[1-9]|10),(Pass|Fail|Blocked|Unrun)$') { throw 'Invalid native voice case or status' }
    $id,$status = $line.Split(',')
    if ($states.ContainsKey($id)) { throw 'Duplicate native voice case' }
    if ($Template -and $status -cne 'Unrun') { throw 'Repository template must be blank' }
    $states[$id] = $status
}
$groups = foreach ($group in 'NATIVE-PWR','NATIVE-VOI') {
    $counts = @{Pass=0;Fail=0;Blocked=0;Unrun=0}
    foreach ($i in 1..10) {
        $id = '{0}-{1:00}' -f $group,$i
        if (!$states.ContainsKey($id)) { throw "Missing expected case $id" }
        $counts[$states[$id]]++
    }
    $result = if ($counts.Blocked + $counts.Unrun) {'Incomplete'}
        elseif ($counts.Pass -lt 10) {'Fail'} else {'Pass'}
    [pscustomobject]@{Group=$group; Pass=$counts.Pass; Fail=$counts.Fail; Blocked=$counts.Blocked
        Unrun=$counts.Unrun; Required=10; Result=$result}
}
$groups
if ($RequirePass -and @($groups | Where-Object Result -ne 'Pass').Count) { throw 'Native voice acceptance incomplete or failed' }
