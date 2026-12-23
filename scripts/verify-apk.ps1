[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$Apk,
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$CompareUnsigned,
    [string]$ExpectedCertSha256,
    [switch]$AllowUnsigned
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
if ($ExpectedCertSha256) {
    if ($AllowUnsigned) {
        throw 'Cannot combine -ExpectedCertSha256 with -AllowUnsigned'
    }
    $ExpectedCertSha256 = $ExpectedCertSha256.Trim().ToLowerInvariant()
    if ($ExpectedCertSha256 -cnotmatch '^[0-9a-f]{64}$') {
        throw 'Invalid -ExpectedCertSha256: expected 64 hex chars'
    }
}
if (!$Sdk) { throw 'Supply -Sdk or ANDROID_HOME' }
if (!(Test-Path -LiteralPath $Apk -PathType Leaf)) { throw "Missing APK: $Apk" }
$Apk = (Resolve-Path -LiteralPath $Apk).ProviderPath
if ($CompareUnsigned) {
    if (!(Test-Path -LiteralPath $CompareUnsigned -PathType Leaf)) { throw "Missing CompareUnsigned APK: $CompareUnsigned" }
    $CompareUnsigned = (Resolve-Path -LiteralPath $CompareUnsigned).ProviderPath
}
$tools = Join-Path $Sdk 'build-tools/35.0.0'
$zipalign = Join-Path $tools 'zipalign.exe'
$aapt = Join-Path $tools 'aapt.exe'
$apksignerJar = Join-Path $tools 'lib/apksigner.jar'
foreach ($bin in @($zipalign, $aapt)) {
    if (!(Test-Path -LiteralPath $bin -PathType Leaf)) { throw "Missing tool: $bin" }
}
if (!$AllowUnsigned -and !(Test-Path -LiteralPath $apksignerJar -PathType Leaf)) {
    throw "Missing tool: $apksignerJar"
}

& $zipalign -c 4 $Apk | Out-Null
if ($LASTEXITCODE -ne 0) { throw "zipalign check failed ($LASTEXITCODE)" }

$manifestPath = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../app/AndroidManifest.xml')).ProviderPath
[xml]$source = Get-Content -LiteralPath $manifestPath -Raw -Encoding utf8
$androidNs = 'http://schemas.android.com/apk/res/android'
$expectedPkg = $source.DocumentElement.GetAttribute('package')
$expectedCode = $source.DocumentElement.GetAttribute('versionCode', $androidNs)
$expectedName = $source.DocumentElement.GetAttribute('versionName', $androidNs)
$usesSdk = $source.SelectSingleNode('/manifest/uses-sdk')
if (!$usesSdk) { throw 'Missing uses-sdk in manifest' }
$expectedMinSdk = $usesSdk.GetAttribute('minSdkVersion', $androidNs)
$expectedTargetSdk = $usesSdk.GetAttribute('targetSdkVersion', $androidNs)
$expectedPerms = @($source.SelectNodes('/manifest/uses-permission') | ForEach-Object {
    $_.GetAttribute('name', $androidNs)
})

$permReport = @(& $aapt dump permissions $Apk)
if ($LASTEXITCODE -ne 0) { throw "aapt dump permissions failed ($LASTEXITCODE)" }
$packagedPerms = @(foreach ($line in $permReport) {
    if ($line -cmatch "^uses-permission: name='([^']+)'$") { $Matches[1] }
    elseif ($line -cne "package: $expectedPkg") { throw "Unexpected APK permission output: $line" }
})
foreach ($forbidden in 'android.permission.INTERNET','android.permission.RECORD_AUDIO','android.permission.REQUEST_INSTALL_PACKAGES') {
    if ($packagedPerms -ccontains $forbidden) { throw "Forbidden permission present: $forbidden" }
}
if (!$packagedPerms.Count -or (Compare-Object $expectedPerms $packagedPerms -CaseSensitive)) {
    throw 'APK permissions differ from validated manifest'
}

$badging = @(& $aapt dump badging $Apk)
if ($LASTEXITCODE -ne 0) { throw "aapt dump badging failed ($LASTEXITCODE)" }
$pkgLine = @($badging | Where-Object { $_ -cmatch '^package:' })
if ($pkgLine.Count -ne 1 -or $pkgLine[0] -cnotmatch "^package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'") {
    throw 'Unable to parse package badging line'
}
if ($Matches[1] -cne $expectedPkg -or $Matches[2] -cne $expectedCode -or $Matches[3] -cne $expectedName) {
    throw "APK identity mismatch: got $($Matches[1]) $($Matches[3]) ($($Matches[2])), expected $expectedPkg $expectedName ($expectedCode)"
}
if ($badging -ccontains 'application-debuggable') {
    throw 'Debuggable APK is not allowed'
}
if (@($badging | Where-Object { $_ -cmatch '^(testOnly=|application-testOnly)' }).Count) {
    throw 'testOnly APK is not allowed'
}
$sdkLine = @($badging | Where-Object { $_ -cmatch "^sdkVersion:'$expectedMinSdk'$" })
$targetLine = @($badging | Where-Object { $_ -cmatch "^targetSdkVersion:'$expectedTargetSdk'$" })
if ($sdkLine.Count -ne 1 -or $targetLine.Count -ne 1) {
    throw "APK SDK version mismatch: expected minSdk=$expectedMinSdk targetSdk=$expectedTargetSdk"
}

$sigStatus = 'unsigned allowed'
if (!$AllowUnsigned) {
    $prevPref = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $sigLines = @(& java -jar $apksignerJar verify --min-sdk-version $expectedMinSdk --verbose --print-certs $Apk 2>&1)
        $sigExit = $LASTEXITCODE
    } finally { $ErrorActionPreference = $prevPref }
    if ($sigExit -ne 0) {
        $detail = ($sigLines | Select-Object -First 8) -join '; '
        throw "apksigner verify failed ($sigExit): $detail"
    }
    $warnings = @($sigLines | Where-Object { "$_" -cmatch '^WARNING:' })
    if ($warnings.Count) {
        throw "apksigner reported warnings: $($warnings -join '; ')"
    }
    $dnLines = @($sigLines | Where-Object { "$_" -cmatch '^Signer #[0-9]+ certificate DN:' })
    if (!$dnLines.Count) {
        throw 'apksigner output missing certificate DN'
    }
    if (@($dnLines | Where-Object { "$_" -match '(^|[,\s])CN=Android Debug(,|$)' }).Count) {
        throw 'Debug-signed APK is not allowed'
    }
    $sigStatus = 'signature verified'
    if ($ExpectedCertSha256) {
        $shaMatches = @(foreach ($line in $sigLines) {
            if ("$line" -cmatch '^Signer #[0-9]+ certificate SHA-256 digest:\s*([0-9a-fA-F]{64})$') {
                $Matches[1].ToLowerInvariant()
            }
        })
        if ($shaMatches.Count -ne 1) {
            throw "Expected exactly 1 signer SHA-256 digest, got $($shaMatches.Count)"
        }
        if ($shaMatches[0] -cne $ExpectedCertSha256) {
            throw "APK certificate SHA-256 mismatch: got $($shaMatches[0])"
        }
        $sigStatus = 'signature & cert pin verified'
    }
}

$sigEntryPattern = '\AMETA-INF/(MANIFEST\.MF|[A-Za-z0-9_.-]+\.(SF|RSA|DSA|EC)|com/android/stamp-cert-sha256)\z'
function Get-EntryHashes([string]$ZipPath) {
    $map = [System.Collections.Generic.Dictionary[string,string]]::new([System.StringComparer]::Ordinal)
    $zip = $null
    $sha = $null
    try {
        $zip = [IO.Compression.ZipFile]::OpenRead($ZipPath)
        # Call get_Entries() directly: PS 5.1 ETS swallows exceptions from property getters and yields $null.
        try {
            $entries = $zip.get_Entries()
        } catch {
            if ($_.Exception -is [ArgumentException] -or $_.Exception.InnerException -is [ArgumentException]) {
                throw "Unsafe ZIP entry name: $($_.Exception.Message)"
            }
            throw
        }
        if ($null -eq $entries -or $entries.Count -eq 0) {
            throw 'ZIP archive has no readable entries'
        }
        $sha = [System.Security.Cryptography.SHA256]::Create()
        foreach ($entry in $entries) {
            $name = $entry.FullName
            if (!$name -or $name.StartsWith('/', [StringComparison]::Ordinal) -or $name.Contains('\') -or
                $name.Contains(':') -or $name.Contains('//') -or $name -cmatch '[\x00-\x1F\x7F"<>|]' -or
                $name -cmatch '(\A|/)\.\.?(/|\z)') {
                throw "Unsafe ZIP entry name: $name"
            }
            if ($map.ContainsKey($name)) {
                throw "Duplicate ZIP entry detected: $name"
            }
            $stream = $entry.Open()
            try {
                $hash = [BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-', '')
                $map.Add($name, $hash)
            } finally { $stream.Dispose() }
        }
    } finally {
        if ($null -ne $sha) { $sha.Dispose() }
        if ($null -ne $zip) { $zip.Dispose() }
    }
    if ($map.Count -eq 0) {
        throw 'ZIP archive has no readable entries'
    }
    return ,$map
}

$targetMap = Get-EntryHashes $Apk
$compareStatus = "$($targetMap.Count) entries validated (no unsigned comparison)"
if ($CompareUnsigned) {
    $baseMap = Get-EntryHashes $CompareUnsigned
    $matched = 0
    foreach ($name in $baseMap.Keys) {
        if ($name -cmatch $sigEntryPattern) { continue }
        if (!$targetMap.ContainsKey($name)) {
            throw "Missing entry vs unsigned APK: $name"
        }
        if ($targetMap[$name] -cne $baseMap[$name]) {
            throw "Entry mismatch vs unsigned APK: $name"
        }
        $matched++
    }
    foreach ($name in $targetMap.Keys) {
        if ($name -cmatch $sigEntryPattern) { continue }
        if (!$baseMap.ContainsKey($name)) {
            throw "Unexpected extra entry in APK: $name"
        }
    }
    if (!$matched) {
        throw 'No non-signature entries matched unsigned APK'
    }
    $compareStatus = "$matched entries matched (ordinal, no duplicates)"
}

Write-Output "APK verification passed: $expectedName ($expectedCode), $($packagedPerms.Count) permissions matched, zipalign ok, $sigStatus, $compareStatus"
