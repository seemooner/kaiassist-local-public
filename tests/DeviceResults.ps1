$ErrorActionPreference = 'Stop'
$check = "$PSScriptRoot/../scripts/check-device-results.ps1"
$blank = Get-Content "$PSScriptRoot/../docs/DEVICE-RESULTS.csv" -Raw
$file = Join-Path "$PSScriptRoot/../build" ("fixture-"+[guid]::NewGuid()+".csv")
function Test-ResultsFixture([string]$Csv,[bool]$ShouldPass,[switch]$Template,[switch]$OptionalMic) {
    Set-Content -LiteralPath $file -Value $Csv -NoNewline
    $ok = $true
    try { & $check -Path $file -Template:$Template -RequirePass:(!$Template) -OptionalMic:$OptionalMic | Out-Null }
    catch { $ok = $false }
    if ($ok -ne $ShouldPass) { throw 'Unexpected fixture result' }
}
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
Write-Output 'Device results: 21 synthetic fixtures passed'
