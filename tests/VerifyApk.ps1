[CmdletBinding()]
param(
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Apk,
    [int]$Platform = 34
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

if (!$Sdk) { throw 'Supply -Sdk or ANDROID_HOME' }
if (!(Test-Path -LiteralPath $Sdk -PathType Container)) { throw "Missing SDK directory: $Sdk" }
$Sdk = (Resolve-Path -LiteralPath $Sdk).ProviderPath
$zipalign = Join-Path $Sdk 'build-tools/35.0.0/zipalign.exe'
if (!(Test-Path -LiteralPath $zipalign -PathType Leaf)) { throw "Missing tool: $zipalign" }

$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).ProviderPath
$verify = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../scripts/verify-apk.ps1')).ProviderPath
$buildScript = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../scripts/build.ps1')).ProviderPath

$runId = [guid]::NewGuid().ToString()
$work = Join-Path $repoRoot ("build/verify-apk-tests/$runId")
$ownedBuildDir = $null
$count = 0

function Add-TextEntry([IO.Compression.ZipArchive]$Zip, [string]$EntryName, [string]$Content,
                       [IO.Compression.CompressionLevel]$Level = [IO.Compression.CompressionLevel]::Optimal) {
    $entry = $Zip.CreateEntry($EntryName, $Level)
    $stream = $entry.Open()
    try {
        $bytes = [Text.Encoding]::UTF8.GetBytes($Content)
        $stream.Write($bytes, 0, $bytes.Length)
    } finally {
        $stream.Dispose()
    }
}

function New-MutatedApk([string]$Source, [string]$Name, [scriptblock]$Mutate, [switch]$SkipAlign) {
    $raw = Join-Path $work "$Name.raw.apk"
    $aligned = Join-Path $work "$Name.apk"
    Copy-Item -LiteralPath $Source -Destination $raw -Force
    $zip = $null
    try {
        $zip = [IO.Compression.ZipFile]::Open($raw, [IO.Compression.ZipArchiveMode]::Update)
        & $Mutate $zip
    } finally {
        if ($null -ne $zip) { $zip.Dispose() }
    }
    if ($SkipAlign) {
        return $raw
    }
    & $zipalign -f 4 $raw $aligned | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "zipalign failed for fixture '$Name' ($LASTEXITCODE)" }
    return $aligned
}

function Assert-VerifyApk([hashtable]$Params, [bool]$ShouldPass, [string]$ExpectedPattern, [string]$Label) {
    $passed = $false
    $text = ''
    try {
        $lines = @(& $verify @Params)
        $text = ($lines -join "`n")
        $passed = $true
    } catch {
        $text = $_.Exception.Message
        $passed = $false
    }
    if ($passed -ne $ShouldPass) {
        throw "Fixture '$Label' unexpected outcome: passed=$passed, expected=$ShouldPass, detail=$text"
    }
    if ($text -cnotmatch $ExpectedPattern) {
        throw "Fixture '$Label' output mismatch: expected pattern '$ExpectedPattern', got '$text'"
    }
    $script:count++
}

try {
    New-Item -ItemType Directory -Force -Path $work | Out-Null
    if ($Apk) {
        if (!(Test-Path -LiteralPath $Apk -PathType Leaf)) { throw "Missing APK: $Apk" }
        $baseApk = (Resolve-Path -LiteralPath $Apk).ProviderPath
    } else {
        Push-Location -LiteralPath $repoRoot
        try {
            $buildOut = @(& $buildScript -Sdk $Sdk -Platform $Platform)
            if ($LASTEXITCODE -ne 0) { throw "build.ps1 failed ($LASTEXITCODE)" }
        } finally {
            Pop-Location
        }
        $builtLine = "$($buildOut | Select-Object -Last 1)".Trim()
        if (!$builtLine) { throw 'build.ps1 did not emit an APK path' }
        $candidate = if ([IO.Path]::IsPathRooted($builtLine)) { $builtLine } else { Join-Path $repoRoot $builtLine }
        if (!(Test-Path -LiteralPath $candidate -PathType Leaf)) { throw "Built APK not found: $candidate" }
        $baseApk = (Resolve-Path -LiteralPath $candidate).ProviderPath
        $parent = Split-Path -Parent $baseApk
        $buildRoot = (Resolve-Path -LiteralPath (Join-Path $repoRoot 'build')).ProviderPath
        $leafGuid = [guid]::Empty
        if ((Split-Path -Parent $parent) -ieq $buildRoot -and [guid]::TryParse((Split-Path -Leaf $parent), [ref]$leafGuid)) {
            $ownedBuildDir = $parent
        }
    }

    # 1. Positive: unsigned APK with -AllowUnsigned (absolute path)
    Assert-VerifyApk @{ Apk = $baseApk; Sdk = $Sdk; AllowUnsigned = $true } $true 'APK verification passed:.*unsigned allowed, [1-9]\d* entries validated \(no unsigned comparison\)' 'positive-allow-unsigned'

    # 2. Positive: relative paths from $work (diverges from process CurrentDirectory)
    $relCopy = Join-Path $work 'base.apk'
    Copy-Item -LiteralPath $baseApk -Destination $relCopy -Force
    Push-Location -LiteralPath $work
    try {
        Assert-VerifyApk @{ Apk = 'base.apk'; Sdk = $Sdk; CompareUnsigned = 'base.apk'; AllowUnsigned = $true } $true '[1-9]\d* entries matched \(ordinal, no duplicates\)' 'positive-relative-compare'
    } finally {
        Pop-Location
    }

    # 3. Negative: unsigned APK rejected without -AllowUnsigned
    Assert-VerifyApk @{ Apk = $baseApk; Sdk = $Sdk } $false 'apksigner verify failed' 'negative-unsigned-rejected'

    # 3b. Negative: invalid -ExpectedCertSha256 format rejected
    Assert-VerifyApk @{ Apk = $baseApk; Sdk = $Sdk; ExpectedCertSha256 = 'not-a-sha' } $false 'Invalid -ExpectedCertSha256' 'negative-invalid-cert-pin'

    # 3c. Negative: -ExpectedCertSha256 cannot be combined with -AllowUnsigned
    Assert-VerifyApk @{ Apk = $baseApk; Sdk = $Sdk; AllowUnsigned = $true; ExpectedCertSha256 = ('a' * 64) } $false 'Cannot combine -ExpectedCertSha256 with -AllowUnsigned' 'negative-pin-with-allow-unsigned'

    # 4. Negative: missing -Apk path
    $missingApk = Join-Path $work 'does-not-exist.apk'
    Assert-VerifyApk @{ Apk = $missingApk; Sdk = $Sdk; AllowUnsigned = $true } $false 'Missing APK:' 'negative-missing-apk'

    # 5. Negative: missing -CompareUnsigned path
    Assert-VerifyApk @{ Apk = $baseApk; Sdk = $Sdk; CompareUnsigned = $missingApk; AllowUnsigned = $true } $false 'Missing CompareUnsigned APK:' 'negative-missing-compare'

    # 6. Negative: tampered entry content
    $tampered = New-MutatedApk $baseApk 'tampered' {
        param($zip)
        $old = $zip.GetEntry('assets/Shizuku-LICENSE.txt')
        if ($null -eq $old) { throw 'Expected assets/Shizuku-LICENSE.txt in base APK' }
        $old.Delete()
        Add-TextEntry $zip 'assets/Shizuku-LICENSE.txt' 'tampered'
    }
    Assert-VerifyApk @{ Apk = $tampered; Sdk = $Sdk; CompareUnsigned = $baseApk; AllowUnsigned = $true } $false 'Entry mismatch vs unsigned APK: assets/Shizuku-LICENSE\.txt' 'negative-tampered-entry'

    # 7. Negative: missing entry vs unsigned APK
    $missingEntry = New-MutatedApk $baseApk 'missing-entry' {
        param($zip)
        $old = $zip.GetEntry('assets/Shizuku-LICENSE.txt')
        if ($null -eq $old) { throw 'Expected assets/Shizuku-LICENSE.txt in base APK' }
        $old.Delete()
    }
    Assert-VerifyApk @{ Apk = $missingEntry; Sdk = $Sdk; CompareUnsigned = $baseApk; AllowUnsigned = $true } $false 'Missing entry vs unsigned APK: assets/Shizuku-LICENSE\.txt' 'negative-missing-entry'

    # 8. Negative: unexpected extra non-META-INF entry
    $extraEntry = New-MutatedApk $baseApk 'extra-entry' {
        param($zip)
        Add-TextEntry $zip 'assets/injected.txt' 'x'
    }
    Assert-VerifyApk @{ Apk = $extraEntry; Sdk = $Sdk; CompareUnsigned = $baseApk; AllowUnsigned = $true } $false 'Unexpected extra entry in APK: assets/injected\.txt' 'negative-extra-entry'

    # 9. Negative: unexpected extra non-signature META-INF entry
    $extraMeta = New-MutatedApk $baseApk 'extra-meta' {
        param($zip)
        Add-TextEntry $zip 'META-INF/evil.txt' 'x'
    }
    Assert-VerifyApk @{ Apk = $extraMeta; Sdk = $Sdk; CompareUnsigned = $baseApk; AllowUnsigned = $true } $false 'Unexpected extra entry in APK: META-INF/evil\.txt' 'negative-extra-meta'

    # 10. Positive: valid uppercase JAR signature entries exempted
    $validSigNames = New-MutatedApk $baseApk 'valid-sig-names' {
        param($zip)
        Add-TextEntry $zip 'META-INF/MANIFEST.MF' 'Manifest-Version: 1.0'
        Add-TextEntry $zip 'META-INF/CERT.SF' 'Signature-Version: 1.0'
        Add-TextEntry $zip 'META-INF/CERT.RSA' 'placeholder'
    }
    Assert-VerifyApk @{ Apk = $validSigNames; Sdk = $Sdk; CompareUnsigned = $baseApk; AllowUnsigned = $true } $true '[1-9]\d* entries matched \(ordinal, no duplicates\)' 'positive-jar-sig-exempt'

    # 11. Negative: lowercase signature-lookalike entry rejected (case-sensitive)
    $lowerSig = New-MutatedApk $baseApk 'lower-sig' {
        param($zip)
        Add-TextEntry $zip 'META-INF/cert.sf' 'Signature-Version: 1.0'
    }
    Assert-VerifyApk @{ Apk = $lowerSig; Sdk = $Sdk; CompareUnsigned = $baseApk; AllowUnsigned = $true } $false 'Unexpected extra entry in APK: META-INF/cert\.sf' 'negative-lowercase-sig'

    # 12a. Negative: duplicate ZIP entry in -Apk (standalone, rejected by aapt or Get-EntryHashes)
    $duplicate = New-MutatedApk $baseApk 'duplicate' {
        param($zip)
        Add-TextEntry $zip 'assets/Shizuku-LICENSE.txt' 'dup'
    }
    Assert-VerifyApk @{ Apk = $duplicate; Sdk = $Sdk; AllowUnsigned = $true } $false '(Duplicate ZIP entry detected: assets/Shizuku-LICENSE\.txt|aapt dump permissions failed \(1\))' 'negative-duplicate-entry-apk'

    # 12b. Negative: duplicate ZIP entry in -CompareUnsigned (reaches Get-EntryHashes directly)
    Assert-VerifyApk @{ Apk = $baseApk; Sdk = $Sdk; CompareUnsigned = $duplicate; AllowUnsigned = $true } $false 'Duplicate ZIP entry detected: assets/Shizuku-LICENSE\.txt' 'negative-duplicate-entry-compare'

    # 13a. Negative: unsafe ZIP entry name containing parent traversal (..) standalone
    $unsafeDotDot = New-MutatedApk $baseApk 'unsafe-dotdot' {
        param($zip)
        Add-TextEntry $zip '../escape.txt' 'x'
    }
    Assert-VerifyApk @{ Apk = $unsafeDotDot; Sdk = $Sdk; AllowUnsigned = $true } $false 'Unsafe ZIP entry name:' 'negative-unsafe-dotdot-standalone'

    # 13b. Negative: unsafe ZIP entry name containing backslash (\) standalone
    $unsafeBackslash = New-MutatedApk $baseApk 'unsafe-backslash' {
        param($zip)
        Add-TextEntry $zip 'assets\back.txt' 'x'
    }
    Assert-VerifyApk @{ Apk = $unsafeBackslash; Sdk = $Sdk; AllowUnsigned = $true } $false 'Unsafe ZIP entry name:' 'negative-unsafe-backslash-standalone'

    # 13c. Negative: unsafe ZIP entry name with leading slash (/) standalone
    $unsafeLeadingSlash = New-MutatedApk $baseApk 'unsafe-leading-slash' {
        param($zip)
        Add-TextEntry $zip '/leading.txt' 'x'
    }
    Assert-VerifyApk @{ Apk = $unsafeLeadingSlash; Sdk = $Sdk; AllowUnsigned = $true } $false 'Unsafe ZIP entry name:' 'negative-unsafe-leading-slash-standalone'

    # 13d. Negative: unsafe ZIP entry name containing colon (:) standalone
    $unsafeColon = New-MutatedApk $baseApk 'unsafe-colon' {
        param($zip)
        Add-TextEntry $zip 'assets/bad:name.txt' 'x'
    }
    Assert-VerifyApk @{ Apk = $unsafeColon; Sdk = $Sdk; AllowUnsigned = $true } $false 'Unsafe ZIP entry name:' 'negative-unsafe-colon-standalone'

    # 13e. Negative: unsafe ZIP entry name in -CompareUnsigned
    Assert-VerifyApk @{ Apk = $baseApk; Sdk = $Sdk; CompareUnsigned = $unsafeDotDot; AllowUnsigned = $true } $false 'Unsafe ZIP entry name:' 'negative-unsafe-compare'

    function Patch-EntryByte([string]$SourceApk, [string]$OutName, [string]$Marker, [byte]$FromByte, [byte]$ToByte) {
        $patched = Join-Path $work "$OutName.apk"
        $bytes = [IO.File]::ReadAllBytes($SourceApk)
        $needle = [Text.Encoding]::ASCII.GetBytes($Marker)
        $hits = 0
        for ($i = 0; $i -le ($bytes.Length - $needle.Length); $i++) {
            $match = $true
            for ($j = 0; $j -lt $needle.Length; $j++) {
                if ($bytes[$i + $j] -ne $needle[$j]) { $match = $false; break }
            }
            if ($match) {
                $offset = [Array]::IndexOf($needle, $FromByte)
                if ($offset -lt 0) { throw "Marker '$Marker' missing byte $FromByte" }
                $bytes[$i + $offset] = $ToByte
                $hits++
                $i += $needle.Length - 1
            }
        }
        if ($hits -lt 2) { throw "Expected local+central header hits for '$Marker', got $hits" }
        [IO.File]::WriteAllBytes($patched, $bytes)
        return $patched
    }

    # 13f. Negative: raw-byte LF (0x0A) in ZIP entry name (catches PS 5.1 get_Entries bypass & regex $)
    $ctrlBaseLf = New-MutatedApk $baseApk 'ctrl-lf-base' {
        param($zip)
        Add-TextEntry $zip 'assets/ctrlX.txt' 'x'
    }
    $unsafeLf = Patch-EntryByte $ctrlBaseLf 'unsafe-ctrl-lf' 'assets/ctrlX.txt' 0x58 0x0A
    Assert-VerifyApk @{ Apk = $unsafeLf; Sdk = $Sdk; AllowUnsigned = $true } $false 'Unsafe ZIP entry name:' 'negative-unsafe-ctrl-lf-standalone'

    # 13g. Negative: raw-byte NUL (0x00) in -Apk (rejected by aapt or get_Entries)
    $ctrlBaseNul = New-MutatedApk $baseApk 'ctrl-nul-base' {
        param($zip)
        Add-TextEntry $zip 'assets/ctrlY.txt' 'x'
    }
    $unsafeNul = Patch-EntryByte $ctrlBaseNul 'unsafe-ctrl-nul' 'assets/ctrlY.txt' 0x59 0x00
    Assert-VerifyApk @{ Apk = $unsafeNul; Sdk = $Sdk; AllowUnsigned = $true } $false '(Unsafe ZIP entry name:|aapt dump permissions failed \(1\))' 'negative-unsafe-ctrl-nul-apk'

    # 13h. Negative: raw-byte NUL (0x00) in -CompareUnsigned (reaches get_Entries directly)
    Assert-VerifyApk @{ Apk = $baseApk; Sdk = $Sdk; CompareUnsigned = $unsafeNul; AllowUnsigned = $true } $false 'Unsafe ZIP entry name:' 'negative-unsafe-ctrl-nul-compare'

    # 13i. Negative: single-dot segment (./) standalone
    $unsafeDotSeg = New-MutatedApk $baseApk 'unsafe-dot-seg' {
        param($zip)
        Add-TextEntry $zip 'assets/./a.txt' 'x'
    }
    Assert-VerifyApk @{ Apk = $unsafeDotSeg; Sdk = $Sdk; AllowUnsigned = $true } $false 'Unsafe ZIP entry name:' 'negative-unsafe-dot-segment-standalone'

    # 13j. Negative: empty path segment (//) standalone
    $unsafeDoubleSlash = New-MutatedApk $baseApk 'unsafe-double-slash' {
        param($zip)
        Add-TextEntry $zip 'assets//a.txt' 'x'
    }
    Assert-VerifyApk @{ Apk = $unsafeDoubleSlash; Sdk = $Sdk; AllowUnsigned = $true } $false 'Unsafe ZIP entry name:' 'negative-unsafe-double-slash-standalone'

    # 14. Negative: unaligned true STORED (METHOD=0) entries rejected by zipalign
    # Note: .NET Framework 4.8 ZipArchive writes DEFLATE (METHOD=8) even for NoCompression; use jar u0Mf.
    $unaligned = Join-Path $work 'unaligned.apk'
    Copy-Item -LiteralPath $baseApk -Destination $unaligned -Force
    $storeDir = Join-Path $work 'store-entries'
    New-Item -ItemType Directory -Force -Path $storeDir | Out-Null
    [IO.File]::WriteAllBytes((Join-Path $storeDir 'a'), [Text.Encoding]::ASCII.GetBytes('1'))
    [IO.File]::WriteAllBytes((Join-Path $storeDir 'ab'), [Text.Encoding]::ASCII.GetBytes('2'))
    & jar u0Mf $unaligned -C $storeDir a -C $storeDir ab
    if ($LASTEXITCODE -ne 0) { throw "jar u0Mf failed for fixture 'negative-unaligned' ($LASTEXITCODE)" }
    Assert-VerifyApk @{ Apk = $unaligned; Sdk = $Sdk; AllowUnsigned = $true } $false 'zipalign check failed' 'negative-unaligned'

    $global:LASTEXITCODE = 0
    Write-Output "VerifyApk tests: $count fixtures passed"
} finally {
    if (Test-Path -LiteralPath $work) {
        Remove-Item -LiteralPath $work -Recurse -Force
    }
    if ($ownedBuildDir -and (Test-Path -LiteralPath $ownedBuildDir)) {
        Remove-Item -LiteralPath $ownedBuildDir -Recurse -Force
    }
}
