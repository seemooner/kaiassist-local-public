[CmdletBinding()]
param(
    [string]$Sdk = $env:ANDROID_HOME,
    [int]$Platform = 34
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

if ([string]::IsNullOrWhiteSpace($Sdk)) {
    $Sdk = $env:ANDROID_SDK_ROOT
}
if ([string]::IsNullOrWhiteSpace($Sdk)) { throw 'Supply -Sdk, ANDROID_HOME, or ANDROID_SDK_ROOT' }
if (-not (Test-Path -LiteralPath $Sdk -PathType Container)) { throw "Missing SDK directory: $Sdk" }
$Sdk = (Resolve-Path -LiteralPath $Sdk).ProviderPath
$aapt2 = Join-Path $Sdk 'build-tools/35.0.0/aapt2.exe'
$apiJar = Join-Path $Sdk "platforms/android-$Platform/android.jar"
if (-not (Test-Path -LiteralPath $aapt2 -PathType Leaf)) { throw "Missing tool: $aapt2" }
if (-not (Test-Path -LiteralPath $apiJar -PathType Leaf)) { throw "Missing platform jar: $apiJar" }

$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).ProviderPath
$shellExe = if ($PSVersionTable.PSEdition -eq 'Core') { 'pwsh' } else { 'powershell' }
$work = Join-Path $repoRoot ("build/build-negative-tests/$([guid]::NewGuid())")
$count = 0

function Clear-BuildOutputs([string]$Root) {
    $b = Join-Path $Root 'build'
    if (-not (Test-Path -LiteralPath $b -PathType Container)) { return }
    foreach ($child in Get-ChildItem -LiteralPath $b -Force) {
        if ($child.Name -cne 'deps') {
            Remove-Item -LiteralPath $child.FullName -Recurse -Force
        }
    }
}

function Invoke-NegativeCase([string]$Label, [scriptblock]$Mutate, [scriptblock]$Restore, [string[]]$ExpectedPatterns) {
    try {
        & $Mutate
        $prevPref = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        try {
            $lines = @(& $shellExe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $work 'scripts/build.ps1') -Sdk $Sdk -Platform $Platform 2>&1)
            $exitCode = $LASTEXITCODE
        } finally {
            $ErrorActionPreference = $prevPref
        }
        $text = (($lines | ForEach-Object { "$_" }) -join "`n") -replace '\x1b\[[0-9;?]*[ -/]*[@-~]', ''
        if ($exitCode -eq 0) {
            throw "Negative case '$Label' unexpectedly succeeded (exit 0): $text"
        }
        foreach ($pattern in $ExpectedPatterns) {
            if ($text -notmatch $pattern) {
                throw "Negative case '$Label' failed with unexpected output (missing '$pattern'): $text"
            }
        }
        Write-Output "Rejected (expected): $Label"
        $script:count++
    } finally {
        & $Restore
        Clear-BuildOutputs $work
    }
}

try {
    New-Item -ItemType Directory -Force -Path (Join-Path $work 'docs') | Out-Null
    foreach ($dir in 'app', 'scripts', 'tests') {
        Copy-Item -LiteralPath (Join-Path $repoRoot $dir) -Destination (Join-Path $work $dir) -Recurse -Force
    }
    foreach ($csv in 'docs/DEVICE-RESULTS.csv', 'docs/NATIVE-VOICE.csv') {
        Copy-Item -LiteralPath (Join-Path $repoRoot $csv) -Destination (Join-Path $work $csv) -Force
    }
    $cachedDeps = Join-Path $repoRoot 'build/deps'
    if (Test-Path -LiteralPath $cachedDeps -PathType Container) {
        New-Item -ItemType Directory -Force -Path (Join-Path $work 'build') | Out-Null
        Copy-Item -LiteralPath $cachedDeps -Destination (Join-Path $work 'build/deps') -Recurse -Force
    }

    $manifestPath = Join-Path $work 'app/AndroidManifest.xml'
    $manifestOrig = [IO.File]::ReadAllText($manifestPath, [Text.UTF8Encoding]::new($false))
    $bridgePath = Join-Path $work 'app/res/xml/bridge.xml'
    $bridgeOrig = [IO.File]::ReadAllText($bridgePath, [Text.UTF8Encoding]::new($false))
    $brokenResPath = Join-Path $work 'app/res/values/broken_ci_negative.xml'
    $brokenJavaPath = Join-Path $work 'app/src/io/github/seemooner/kaiassistlocal/BrokenCiNegative.java'

    # 0. Positive baseline build on the unmodified isolated copy
    $prevPref = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $baseLines = @(& $shellExe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $work 'scripts/build.ps1') -Sdk $Sdk -Platform $Platform 2>&1)
        $baseExit = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $prevPref
    }
    $baseText = (($baseLines | ForEach-Object { "$_" }) -join "`n") -replace '\x1b\[[0-9;?]*[ -/]*[@-~]', ''
    if ($baseExit -ne 0) {
        throw "Baseline build failed on unmodified copy (exit $baseExit): $baseText"
    }
    $baseApks = @($baseLines | ForEach-Object { "$_".Trim() } | Where-Object { $_ -cmatch '^build/[0-9a-fA-F-]+/unsigned\.apk$' })
    if ($baseApks.Count -ne 1 -or -not (Test-Path -LiteralPath (Join-Path $work $baseApks[0]) -PathType Leaf)) {
        throw "Baseline build did not emit exactly one unsigned.apk (matched $($baseApks.Count)): $baseText"
    }
    Clear-BuildOutputs $work
    Write-Output "Baseline build passed (platform $Platform)"

    # 1. Extra INTERNET permission must fail check/manifest gates
    Invoke-NegativeCase 'extra-internet-permission' {
        $mut = $manifestOrig -replace '<application', "<uses-permission android:name=`"android.permission.INTERNET`"/>`n    <application"
        if ($mut -ceq $manifestOrig) { throw 'Failed to mutate manifest' }
        [IO.File]::WriteAllText($manifestPath, $mut, [Text.UTF8Encoding]::new($false))
    } {
        [IO.File]::WriteAllText($manifestPath, $manifestOrig, [Text.UTF8Encoding]::new($false))
    } @('Privacy regression', 'android\.permission\.INTERNET')

    # 2. Enabling canTakeScreenshot must fail manifest capability check
    Invoke-NegativeCase 'screenshot-capability-enabled' {
        $mut = $bridgeOrig.Replace('android:canTakeScreenshot="false"', 'android:canTakeScreenshot="true"')
        if ($mut -ceq $bridgeOrig) { throw 'Failed to mutate bridge.xml' }
        [IO.File]::WriteAllText($bridgePath, $mut, [Text.UTF8Encoding]::new($false))
    } {
        [IO.File]::WriteAllText($bridgePath, $bridgeOrig, [Text.UTF8Encoding]::new($false))
    } @('Manifest check failed: screenshot capability')

    # 3. Malformed resource XML must fail aapt2 compile
    Invoke-NegativeCase 'broken-resource-xml' {
        New-Item -ItemType Directory -Force -Path (Split-Path -Parent $brokenResPath) | Out-Null
        [IO.File]::WriteAllText($brokenResPath, '<resources><string name="broken">unclosed</resources>', [Text.UTF8Encoding]::new($false))
    } {
        if (Test-Path -LiteralPath $brokenResPath) { Remove-Item -LiteralPath $brokenResPath -Force }
    } @('broken_ci_negative\.xml', 'aapt2\.exe failed')

    # 4. Invalid Java source must fail javac compilation
    Invoke-NegativeCase 'broken-java-source' {
        [IO.File]::WriteAllText($brokenJavaPath, "package io.github.seemooner.kaiassistlocal;`nclass BrokenCiNegative { invalid syntax }`n", [Text.UTF8Encoding]::new($false))
    } {
        if (Test-Path -LiteralPath $brokenJavaPath) { Remove-Item -LiteralPath $brokenJavaPath -Force }
    } @('BrokenCiNegative\.java', 'javac failed')

    if ($count -ne 4) { throw "Expected 4 negative cases, executed $count" }
    Write-Output "BuildNegative tests: 1 baseline passed; $count negative cases rejected (platform $Platform)"
} finally {
    if (Test-Path -LiteralPath $work) {
        Remove-Item -LiteralPath $work -Recurse -Force
    }
    $parentDir = Join-Path $repoRoot 'build/build-negative-tests'
    if ((Test-Path -LiteralPath $parentDir) -and @(Get-ChildItem -LiteralPath $parentDir -Force).Count -eq 0) {
        Remove-Item -LiteralPath $parentDir -Force
    }
}
