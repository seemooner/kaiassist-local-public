# Exercise the production script in a private directory, without any network or installed SDK.
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
Add-Type -AssemblyName System.IO.Compression.FileSystem
$source = Get-Content -LiteralPath "$PSScriptRoot/../scripts/bootstrap-sdk.ps1" -Raw -Encoding utf8
$work = Join-Path ([IO.Path]::GetTempPath()) ("kaiassist-sdk-test-" + [guid]::NewGuid())
$scriptFile = Join-Path $work 'bootstrap-sdk.ps1'
$cache = Join-Path $work 'archives'
$fixture = Join-Path $work 'fixture.zip'
$requests = @{ Downloads = 0; FailOnce = $false }

function Invoke-WebRequest([string]$Uri, [string]$OutFile, [switch]$UseBasicParsing, [int]$TimeoutSec) {
    $requests.Downloads++
    if ($requests.FailOnce) {
        $requests.FailOnce = $false
        throw 'Transient network failure'
    }
    Copy-Item -LiteralPath $fixture -Destination $OutFile
}

function Expect-Rejection([string]$Label, [string]$ScriptText, [string]$Expected, [string]$TargetCache = $cache) {
    [IO.File]::WriteAllText($scriptFile, $ScriptText)
    $target = Join-Path $work $Label
    try {
        & $scriptFile -Sdk $target -CacheDir $TargetCache -KeepArchives | Out-Null
    } catch {
        if ($_.Exception.Message -notmatch $Expected) {
            throw "Unexpected error for ${Label}: $($_.Exception.Message) (expected $Expected)"
        }
        Write-Output "Rejected: $Label"
        return
    }
    throw "Unexpected SDK acceptance: $Label"
}

function New-CustomArchive([string]$ZipPath, [string[]]$EntryNames) {
    if (Test-Path -LiteralPath $ZipPath) { Remove-Item -LiteralPath $ZipPath -Force }
    $zip = [IO.Compression.ZipFile]::Open($ZipPath, [IO.Compression.ZipArchiveMode]::Create)
    try {
        foreach ($name in $EntryNames) {
            $entry = $zip.CreateEntry($name)
            $stream = $entry.Open()
            try {
                $bytes = [Text.Encoding]::UTF8.GetBytes('fixture')
                $stream.Write($bytes, 0, $bytes.Length)
            } finally {
                $stream.Dispose()
            }
        }
    } finally {
        $zip.Dispose()
    }
}

function Get-PinnedScript([string]$BaseScript, [string]$ZipPath) {
    $pinned = $BaseScript
    foreach ($algo in 'Sha1','Sha256') {
        $hash = (Get-FileHash -LiteralPath $ZipPath -Algorithm $algo).Hash
        $pattern = "$algo = '[0-9a-fA-F]{$($hash.Length)}'"
        if ([regex]::Matches($BaseScript, $pattern).Count -ne 3) { throw "Expected three $algo pins" }
        $pinned = $pinned -replace $pattern, "$algo = '$hash'"
    }
    return $pinned
}

try {
    $src = Join-Path $work 'source'
    $files = 'aapt2.exe','aapt.exe','zipalign.exe','lib/d8.jar','lib/apksigner.jar','android.jar'
    foreach ($name in $files) {
        $path = Join-Path $src "package/$name"
        [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($path))
        [IO.File]::WriteAllText($path, 'fixture')
    }
    [IO.Compression.ZipFile]::CreateFromDirectory($src, $fixture)
    # Substitute only the digests in the temporary script. The production catalog must be complete.
    $testSource = $source
    foreach ($algo in 'Sha1','Sha256') {
        $hash = (Get-FileHash -LiteralPath $fixture -Algorithm $algo).Hash
        $pattern = "$algo = '[0-9a-fA-F]{$($hash.Length)}'"
        if ([regex]::Matches($source, $pattern).Count -ne 3) { throw "Expected three $algo pins" }
        $testSource = $testSource -replace $pattern, "$algo = '$hash'"
    }
    [IO.File]::WriteAllText($scriptFile, $testSource)
    foreach ($run in 'cold','warm') {
        & $scriptFile -Sdk "$work/$run" -CacheDir $cache -KeepArchives | Out-Null
        if ($requests.Downloads -ne 3 -or @(Get-ChildItem -LiteralPath $cache -File).Count -ne 3) {
            throw "Unexpected download or cache count on $run"
        }
        foreach ($rel in 'build-tools/35.0.0/aapt2.exe','platforms/android-34/android.jar','platforms/android-36/android.jar') {
            if ([IO.File]::ReadAllText("$work/$run/$rel") -cne 'fixture') { throw "Missing fresh $rel" }
        }
    }

    foreach ($algo in 'Sha1','Sha256') {
        $hash = (Get-FileHash -LiteralPath $fixture -Algorithm $algo).Hash
        Expect-Rejection "empty-$algo" ($testSource.Replace($hash, '')) '^Invalid or missing SDK hash pin'
        $wrong = '0' * $hash.Length
        $expected = if ($algo -eq 'Sha1') { '^SHA-1 mismatch' } else { '^SHA-256 mismatch' }
        Expect-Rejection "wrong-$algo" ($testSource.Replace($hash, $wrong)) $expected
        if (Test-Path -LiteralPath "$work/wrong-$algo/build-tools") { throw 'Installed before verification' }
    }
    $marker = "$work/warm/build-tools/35.0.0/aapt2.exe"
    [IO.File]::WriteAllBytes($marker, [byte[]]@(1))
    Expect-Rejection 'warm' $testSource '^SDK target already exists'
    if ((Get-Item -LiteralPath $marker).Length -ne 1) { throw 'Overwrote existing SDK' }
    [IO.File]::WriteAllText("$cache/build-tools_r35_windows.zip", 'corrupt')
    Expect-Rejection 'bad-cache' $testSource '^SHA-1 mismatch'
    if ($requests.Downloads -ne 3 -or (Test-Path -LiteralPath "$work/bad-cache/build-tools")) {
        throw 'Unexpected redownload or install after cache corruption'
    }

    foreach ($spec in @(
        @{ Label='reserved-device-name'; Entries=@('package/CON.txt'); Expected='reserved Windows device name' },
        @{ Label='wildcard-char'; Entries=@('package/bad?.txt'); Expected='Unsafe' },
        @{ Label='trailing-dot-segment'; Entries=@('package/trail./a.txt'); Expected='Unsafe' },
        @{ Label='multi-root'; Entries=@('rootA/a.txt','rootB/b.txt'); Expected='Expected exactly 1 top-level directory' }
    )) {
        $cDir = Join-Path $work "cache-$($spec.Label)"
        New-Item -ItemType Directory -Force -Path $cDir | Out-Null
        $cZip = Join-Path $cDir 'build-tools_r35_windows.zip'
        New-CustomArchive $cZip $spec.Entries
        $cScript = Get-PinnedScript $source $cZip
        Expect-Rejection $spec.Label $cScript $spec.Expected $cDir
    }

    [IO.File]::Copy($fixture, "$cache/build-tools_r35_windows.zip", $true)
    Expect-Rejection 'entry-limit' ($testSource.Replace('$maxArchiveEntries = 25000', '$maxArchiveEntries = 2')) 'entry count exceeds limit'
    Expect-Rejection 'byte-limit' ($testSource.Replace('$maxExtractedBytes = [int64]536870912', '$maxExtractedBytes = [int64]4')) 'extracted size exceeds limit'

    $retryCache = Join-Path $work 'retry-cache'
    $requests.Downloads = 0
    $requests.FailOnce = $true
    [IO.File]::WriteAllText($scriptFile, $testSource)
    & $scriptFile -Sdk "$work/retry" -Platforms 34 -CacheDir $retryCache -KeepArchives | Out-Null
    if ($requests.Downloads -ne 3) { throw "Expected 3 download attempts (1 transient failure + 2 successes), got $($requests.Downloads)" }
    if (-not (Test-Path -LiteralPath "$work/retry/platforms/android-34/android.jar")) { throw 'Retry did not install platform 34' }
    Write-Output 'Passed: download-retry'

    Write-Output 'BootstrapSdk: cold, warm, and retry installs passed; 12 negative cases rejected'
} finally {
    if (Test-Path -LiteralPath $work) { Remove-Item -LiteralPath $work -Recurse -Force }
}
