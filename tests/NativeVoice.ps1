$ErrorActionPreference = 'Stop'
$check = "$PSScriptRoot/../scripts/check-native-voice.ps1"
$blank = Get-Content -LiteralPath "$PSScriptRoot/../docs/NATIVE-VOICE.csv" -Raw -Encoding utf8
$buildDir = Join-Path $PSScriptRoot '../build'
New-Item -ItemType Directory -Force -Path $buildDir | Out-Null
$file = Join-Path $buildDir ("fixture-nv-"+[guid]::NewGuid()+".csv")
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
    Write-Output 'Native voice results: 15 synthetic fixtures passed'
} finally {
    if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file -Force }
}
