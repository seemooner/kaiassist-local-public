$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$check = (Resolve-Path -LiteralPath (Join-Path $repoRoot 'scripts/check-native-voice.ps1')).Path
$blank = Get-Content -LiteralPath (Join-Path $repoRoot 'docs/NATIVE-VOICE.csv') -Raw -Encoding utf8
$buildDir = Join-Path $repoRoot 'build'
New-Item -ItemType Directory -Force -Path $buildDir | Out-Null
$file = Join-Path $buildDir ("fixture-nv-"+[guid]::NewGuid()+".csv")
$shellExe = (Get-Process -Id $PID).Path
function Test-NativeVoiceFixture([string]$Csv,[bool]$ShouldPass,[switch]$Template) {
    Set-Content -LiteralPath $file -Value $Csv -NoNewline -Encoding utf8
    $ok = $true
    try { & $check -Path $file -Template:$Template -RequirePass:(!$Template) | Out-Null }
    catch { $ok = $false }
    if ($ok -ne $ShouldPass) { throw 'Unexpected native voice fixture result' }
}
try {
    Test-NativeVoiceFixture $blank $true -Template
    Test-NativeVoiceFixture $blank $false
    $pass = $blank.Replace('Unrun','Pass')
    Test-NativeVoiceFixture $pass $true
    Test-NativeVoiceFixture $pass $false -Template
    foreach ($bad in 'Fail','Blocked','Unrun') {
        Test-NativeVoiceFixture ($pass.Replace('NATIVE-PWR-01,Pass',"NATIVE-PWR-01,$bad")) $false
        Test-NativeVoiceFixture ($pass.Replace('NATIVE-VOI-10,Pass',"NATIVE-VOI-10,$bad")) $false
    }
    Test-NativeVoiceFixture ($pass.Replace('NATIVE-PWR-01,Pass','NATIVE-PWR-02,Pass')) $false
    Test-NativeVoiceFixture ($pass.Replace('NATIVE-PWR-01,Pass','NATIVE-PWR-11,Pass')) $false
    Test-NativeVoiceFixture ($pass.Replace('NATIVE-PWR-01,Pass','NATIVE-PWR-01,Pass,extra')) $false
    Test-NativeVoiceFixture ($pass.Replace('NATIVE-PWR-01,Pass','NATIVE-PWR-01,pass')) $false
    Test-NativeVoiceFixture ($pass.Replace('NATIVE-PWR-01,Pass','PWR-01,Pass')) $false

    $defaultGroups = @(& $check -Template)
    if ($defaultGroups.Count -ne 2 -or @($defaultGroups | Where-Object { $_.Result -cne 'Incomplete' }).Count -ne 0) {
        throw 'Default -Template check did not report 2 Incomplete groups'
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
            foreach ($g in 'NATIVE-PWR','NATIVE-VOI') {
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
            if ($reqCode -eq 0 -or $reqText -notmatch 'Native voice acceptance incomplete or failed') {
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
    Write-Output 'Native voice results: 15 synthetic fixtures + default-path checks passed'
} finally {
    if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file -Force }
}
