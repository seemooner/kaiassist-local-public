$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$check = (Resolve-Path -LiteralPath (Join-Path $repoRoot 'scripts/check-device-results.ps1')).Path
$blank = Get-Content -LiteralPath (Join-Path $repoRoot 'docs/DEVICE-RESULTS.csv') -Raw -Encoding utf8
$buildDir = Join-Path $repoRoot 'build'
New-Item -ItemType Directory -Force -Path $buildDir | Out-Null
$file = Join-Path $buildDir ("fixture-"+[guid]::NewGuid()+".csv")
$shellExe = (Get-Process -Id $PID).Path
function Test-ResultsFixture([string]$Csv,[bool]$ShouldPass,[switch]$Template,[switch]$OptionalMic) {
    Set-Content -LiteralPath $file -Value $Csv -NoNewline -Encoding utf8
    $ok = $true
    try { & $check -Path $file -Template:$Template -RequirePass:(!$Template) -OptionalMic:$OptionalMic | Out-Null }
    catch { $ok = $false }
    if ($ok -ne $ShouldPass) { throw 'Unexpected fixture result' }
}
try {
    Test-ResultsFixture $blank $true -Template
    Test-ResultsFixture $blank $false
    $pass = $blank.Replace('Unrun','Pass')
    Test-ResultsFixture $pass $false -Template
    Test-ResultsFixture $pass $true
    $boundary = $pass.Replace('PWR-01,Pass','PWR-01,Fail')
    foreach ($group in 'MIC','CIR','VOI') {
        $boundary = $boundary.Replace("$group-01,Pass","$group-01,Fail").Replace("$group-02,Pass","$group-02,Fail")
    }
    Test-ResultsFixture $boundary $true
    foreach ($id in 'PWR-02','VOI-03','MIC-03','CIR-03','R-11') {
        Test-ResultsFixture ($boundary.Replace("$id,Pass","$id,Fail")) $false
    }
    foreach ($bad in 'PWR-02,Pass','PWR-21,Pass','PWR-01,Blocked','PWR-01,Unrun','PWR-01,Pass,extra','PWR-01,pass') {
        Test-ResultsFixture ($pass.Replace('PWR-01,Pass',$bad)) $false
    }
    $optMic = $pass
    foreach ($i in 1..20) { $optMic = $optMic.Replace(('MIC-{0:00},Pass' -f $i),('MIC-{0:00},Unrun' -f $i)) }
    Test-ResultsFixture $optMic $false
    Test-ResultsFixture $optMic $true -OptionalMic
    Test-ResultsFixture ($optMic.Replace('MIC-01,Unrun','MIC-01,Blocked')) $true -OptionalMic
    Test-ResultsFixture ($optMic.Replace('MIC-01,Unrun','MIC-01,Pass')) $false -OptionalMic
    Test-ResultsFixture ($optMic.Replace('MIC-01,Unrun','MIC-01,Fail')) $false -OptionalMic

    $defaultGroups = @(& $check -Template)
    if ($defaultGroups.Count -ne 5 -or @($defaultGroups | Where-Object { $_.Result -cne 'Incomplete' }).Count -ne 0) {
        throw 'Default -Template check did not report 5 Incomplete groups'
    }
    $reqDefaultOk = $true
    try { & $check -RequirePass | Out-Null } catch { $reqDefaultOk = $false }
    if ($reqDefaultOk) { throw 'Default -RequirePass unexpectedly succeeded on blank template' }
    $emptyOk = $true
    try { & $check -Path '' -Template | Out-Null } catch { $emptyOk = $false }
    if ($emptyOk) { throw 'Explicit empty -Path unexpectedly succeeded' }
    $wsOk = $true
    try { & $check -Path '   ' -Template | Out-Null } catch { $wsOk = $false }
    if ($wsOk) { throw 'Explicit whitespace -Path unexpectedly succeeded' }

    foreach ($cwd in $repoRoot, $env:TEMP) {
        Push-Location -LiteralPath $cwd
        try {
            $prevEap = $ErrorActionPreference
            $ErrorActionPreference = 'Continue'
            try {
                $out = @(& $shellExe -NoProfile -ExecutionPolicy Bypass -File $check -Template 2>&1)
                $code = $LASTEXITCODE
            } finally {
                $ErrorActionPreference = $prevEap
            }
            $text = ($out -join "`n") -replace '\x1b\[[0-9;?]*[ -/]*[@-~]', ''
            if ($code -ne 0) { throw "Subprocess -File -Template failed from $cwd ($code): $text" }
            foreach ($g in 'PWR','VOI','MIC','CIR','R') {
                if ($text -notmatch "(?s)Group\s*:\s*$g\b.*?Result\s*:\s*Incomplete") {
                    throw "Subprocess -File -Template missing Incomplete for $g from $cwd"
                }
            }
            $prevEap = $ErrorActionPreference
            $ErrorActionPreference = 'Continue'
            try {
                $reqOut = @(& $shellExe -NoProfile -ExecutionPolicy Bypass -File $check -RequirePass 2>&1)
                $reqCode = $LASTEXITCODE
                $escapedCheck = $check.Replace("'", "''")
                $emptyOut = @(& $shellExe -NoProfile -ExecutionPolicy Bypass -Command "& '$escapedCheck' -Path '' -Template" 2>&1)
                $emptyCode = $LASTEXITCODE
            } finally {
                $ErrorActionPreference = $prevEap
            }
            $reqText = ($reqOut -join "`n") -replace '\x1b\[[0-9;?]*[ -/]*[@-~]', ''
            if ($reqCode -eq 0 -or $reqText -notmatch 'Device acceptance incomplete or failed') {
                throw "Subprocess -File -RequirePass did not fail as expected from $cwd ($reqCode): $reqText"
            }
            $emptyText = ($emptyOut -join "`n") -replace '\x1b\[[0-9;?]*[ -/]*[@-~]', ''
            if ($emptyCode -eq 0 -or $emptyText -notmatch 'Path cannot be empty') {
                throw "Subprocess empty -Path did not fail as expected from $cwd ($emptyCode): $emptyText"
            }
        } finally {
            Pop-Location
        }
    }
    $global:LASTEXITCODE = 0
    Write-Output 'Device results: 21 synthetic fixtures + default-path checks passed'
} finally {
    if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file -Force }
}
