# Use a fresh -Sdk for each run. Only ZIPs in -CacheDir may be reused.
[CmdletBinding()]
param(
    [string]$Sdk = $env:ANDROID_HOME,
    [int[]]$Platforms = @(34, 36),
    [string]$CacheDir = '',
    [switch]$KeepArchives
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$ProgressPreference = 'SilentlyContinue'
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

if ([string]::IsNullOrWhiteSpace($Sdk)) {
    $Sdk = $env:ANDROID_SDK_ROOT
}
if ([string]::IsNullOrWhiteSpace($Sdk)) {
    throw 'Supply -Sdk, ANDROID_HOME, or ANDROID_SDK_ROOT'
}
$Sdk = [IO.Path]::GetFullPath($Sdk)

$selectedPlatforms = [Collections.Generic.List[int]]::new()
foreach ($p in $Platforms) {
    if ($p -notin @(34, 36)) {
        throw "Unsupported platform API level: $p (allowed: 34, 36)"
    }
    if (-not $selectedPlatforms.Contains($p)) {
        $selectedPlatforms.Add($p)
    }
}
if ($selectedPlatforms.Count -eq 0) {
    throw 'At least one platform must be requested (34 or 36)'
}

$defaultCache = Join-Path $Sdk '.bootstrap-cache'
$usingDefaultCache = [string]::IsNullOrWhiteSpace($CacheDir)
$cacheRoot = if ($usingDefaultCache) { $defaultCache } else { [IO.Path]::GetFullPath($CacheDir) }
$maxArchiveEntries = 25000
$maxExtractedBytes = [int64]536870912
$maxDownloadAttempts = 3

# Official Google Android SDK archives pinned against repository2-3.xml SHA-1.
# SHA-256 is pinned separately. Both digests are mandatory, including on cache hits.
$catalog = @{
    'build-tools;35.0.0' = @{
        Url = 'https://dl.google.com/android/repository/build-tools_r35_windows.zip'
        File = 'build-tools_r35_windows.zip'
        Sha1 = 'af059bb67cf7786f45ee0db85e2d24985df1b4b6'
        Sha256 = '5753C679A1B90BCF6FBC9945A2CE39DFB9E74F1DF0831A1E1866AE5B594326F0'
        TargetRel = 'build-tools/35.0.0'
        Required = @('aapt2.exe', 'aapt.exe', 'zipalign.exe', 'lib/d8.jar', 'lib/apksigner.jar')
    }
    'platforms;android-34' = @{
        Url = 'https://dl.google.com/android/repository/platform-34-ext7_r03.zip'
        File = 'platform-34-ext7_r03.zip'
        Sha1 = '1f2e9478d6a7601425ceaa553311dc43191f103d'
        Sha256 = '16FDB74C55E59AE3EF52DEF135AEC713508467BD56D7DABCD8C9BE31FA8B20F3'
        TargetRel = 'platforms/android-34'
        Required = @('android.jar')
    }
    'platforms;android-36' = @{
        Url = 'https://dl.google.com/android/repository/platform-36_r02.zip'
        File = 'platform-36_r02.zip'
        Sha1 = '2c1a80dd4d9f7d0e6dd336ec603d9b5c55a6f576'
        Sha256 = '37607369A28C5B640B3A7998868D45898EBCB777565A0E85F9ACF36F29631D2E'
        TargetRel = 'platforms/android-36'
        Required = @('android.jar')
    }
}

function Test-PackageReady([string]$BaseDir, [string[]]$RequiredFiles) {
    if (-not (Test-Path -LiteralPath $BaseDir -PathType Container)) { return $false }
    foreach ($rel in $RequiredFiles) {
        $full = Join-Path $BaseDir $rel
        if (-not (Test-Path -LiteralPath $full -PathType Leaf)) { return $false }
        if ((Get-Item -LiteralPath $full).Length -le 0) { return $false }
    }
    return $true
}

function Assert-ArchiveHashes([IO.Stream]$Stream, [hashtable]$Pkg) {
    $sha1 = (Get-FileHash -InputStream $Stream -Algorithm SHA1).Hash
    if ($sha1 -ine $Pkg.Sha1) {
        throw "SHA-1 mismatch for $($Pkg.File): got $sha1, expected $($Pkg.Sha1)"
    }
    $Stream.Position = 0
    $sha256 = (Get-FileHash -InputStream $Stream -Algorithm SHA256).Hash
    if ($sha256 -ine $Pkg.Sha256) {
        throw "SHA-256 mismatch for $($Pkg.File): got $sha256, expected $($Pkg.Sha256)"
    }
    $Stream.Position = 0
    Write-Host "Verified archive $($Pkg.File): SHA1=$sha1 SHA256=$sha256"
}

function Test-SafeZipPath([string]$RawName) {
    if ([string]::IsNullOrEmpty($RawName)) { throw 'Empty zip entry name' }
    if ($RawName -match '[\x00-\x1F\x7F"<>|*?]') { throw "Unsafe control or illegal character in zip entry: $RawName" }
    $norm = $RawName -replace '\\', '/'
    if ($norm.StartsWith('/', [StringComparison]::Ordinal) -or $norm.Contains(':') -or $norm.Contains('//')) {
        throw "Unsafe zip entry path: $RawName"
    }
    $trimmed = $norm.TrimEnd('/')
    if ([string]::IsNullOrEmpty($trimmed)) { throw "Invalid zip entry path: $RawName" }
    foreach ($seg in $trimmed.Split('/')) {
        if ($seg -ceq '' -or $seg -ceq '.' -or $seg -ceq '..') {
            throw "Unsafe zip entry segment in path: $RawName"
        }
        if ($seg.EndsWith('.', [StringComparison]::Ordinal) -or $seg.EndsWith(' ', [StringComparison]::Ordinal)) {
            throw "Unsafe trailing dot or space in zip entry segment: $RawName"
        }
        $base = $seg.Split('.')[0]
        if ($base -match '^(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])$') {
            throw "Unsafe zip entry segment (reserved Windows device name): $RawName"
        }
    }
    return $norm
}

function Copy-BoundedEntry([IO.Compression.ZipArchiveEntry]$Entry, [string]$DestPath, [ref][int64]$TotalBytes, [int64]$LimitBytes, [string]$EntryLabel) {
    if ($Entry.Length -lt 0 -or ($TotalBytes.Value + $Entry.Length) -gt $LimitBytes) {
        throw "Archive extracted size exceeds limit ($LimitBytes bytes) at entry: $EntryLabel"
    }
    $buf = [byte[]]::new(65536)
    $inStream = $Entry.Open()
    try {
        $outStream = [IO.File]::Create($DestPath)
        try {
            while (($read = $inStream.Read($buf, 0, $buf.Length)) -gt 0) {
                $TotalBytes.Value += $read
                if ($TotalBytes.Value -gt $LimitBytes) {
                    throw "Archive extracted size exceeds limit ($LimitBytes bytes) while extracting: $EntryLabel"
                }
                $outStream.Write($buf, 0, $read)
            }
        } finally {
            $outStream.Dispose()
        }
    } finally {
        $inStream.Dispose()
    }
}

function Expand-SafePackage([IO.Stream]$Stream, [string]$TargetDir, [hashtable]$Pkg) {
    # Verify and extract the very same open file, never reopen a cache path after checking it.
    Assert-ArchiveHashes $Stream $Pkg
    $tmpRoot = Join-Path $Sdk '.bootstrap-tmp'
    $staging = Join-Path $tmpRoot ([guid]::NewGuid().ToString())
    New-Item -ItemType Directory -Force -Path $staging | Out-Null
    $stagingFull = [IO.Path]::GetFullPath($staging)
    if (-not $stagingFull.EndsWith([IO.Path]::DirectorySeparatorChar)) {
        $stagingFull += [IO.Path]::DirectorySeparatorChar
    }
    try {
        $zip = [IO.Compression.ZipArchive]::new($Stream, [IO.Compression.ZipArchiveMode]::Read, $true)
        try {
            $entries = $zip.get_Entries()
            if ($null -eq $entries -or $entries.Count -eq 0) {
                throw "Archive contains no entries: $($Pkg.File)"
            }
            if ($entries.Count -gt $maxArchiveEntries) {
                throw "Archive entry count exceeds limit ($maxArchiveEntries): $($entries.Count) in $($Pkg.File)"
            }
            $roots = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
            $validated = [Collections.Generic.List[hashtable]]::new()
            foreach ($entry in $entries) {
                $norm = Test-SafeZipPath $entry.FullName
                $root = $norm.Split('/')[0]
                [void]$roots.Add($root)
                $validated.Add(@{ Entry = $entry; Norm = $norm })
            }
            if ($roots.Count -ne 1) {
                throw "Expected exactly 1 top-level directory in $($Pkg.File), found $($roots.Count): $(@($roots) -join ', ')"
            }
            $prefix = (@($roots)[0]) + '/'
            $totalBytes = [int64]0
            foreach ($item in $validated) {
                $norm = $item.Norm
                if ($norm -ceq (@($roots)[0]) -or $norm -ceq $prefix) { continue }
                if (-not $norm.StartsWith($prefix, [StringComparison]::Ordinal)) {
                    throw "Entry escaped expected root prefix '$prefix': $norm"
                }
                $rel = $norm.Substring($prefix.Length)
                if ([string]::IsNullOrEmpty($rel)) { continue }
                $isDir = $rel.EndsWith('/', [StringComparison]::Ordinal)
                $relTrimmed = $rel.TrimEnd('/')
                if ([string]::IsNullOrEmpty($relTrimmed)) { continue }
                $dest = [IO.Path]::GetFullPath((Join-Path $staging $relTrimmed))
                if (-not $dest.StartsWith($stagingFull, [StringComparison]::OrdinalIgnoreCase)) {
                    throw "Zip-Slip attempt blocked: $norm"
                }
                if ($isDir) {
                    New-Item -ItemType Directory -Force -Path $dest | Out-Null
                } else {
                    $parent = Split-Path -Parent $dest
                    if (-not (Test-Path -LiteralPath $parent -PathType Container)) {
                        New-Item -ItemType Directory -Force -Path $parent | Out-Null
                    }
                    Copy-BoundedEntry $item.Entry $dest ([ref]$totalBytes) $maxExtractedBytes $norm
                }
            }
        } finally {
            $zip.Dispose()
        }
        if (-not (Test-PackageReady $staging $Pkg.Required)) {
            throw "Extracted package missing required files in $TargetDir"
        }
        $targetParent = Split-Path -Parent $TargetDir
        New-Item -ItemType Directory -Force -Path $targetParent | Out-Null
        # Refuse a target that appeared after preflight, even if it looks complete.
        [IO.Directory]::Move($staging, $TargetDir)
    } finally {
        if (Test-Path -LiteralPath $staging) {
            Remove-Item -LiteralPath $staging -Recurse -Force
        }
        if ((Test-Path -LiteralPath $tmpRoot) -and @(Get-ChildItem -LiteralPath $tmpRoot -Force).Count -eq 0) {
            Remove-Item -LiteralPath $tmpRoot -Force
        }
    }
}

$requested = [Collections.Generic.List[string]]::new()
$requested.Add('build-tools;35.0.0')
foreach ($p in $selectedPlatforms) {
    $requested.Add("platforms;android-$p")
}

foreach ($pkg in $catalog.Values) {
    if ($pkg.Sha1 -notmatch '\A[0-9a-f]{40}\z' -or $pkg.Sha256 -notmatch '\A[0-9a-f]{64}\z') {
        throw "Invalid or missing SDK hash pin for $($pkg.File)"
    }
}
foreach ($id in $requested) {
    if (Test-Path -LiteralPath (Join-Path $Sdk $catalog[$id].TargetRel)) {
        throw "SDK target already exists for $id. Use a fresh -Sdk directory and reuse only -CacheDir."
    }
}

New-Item -ItemType Directory -Force -Path $cacheRoot | Out-Null
foreach ($id in $requested) {
    $pkg = $catalog[$id]
    $targetDir = Join-Path $Sdk $pkg.TargetRel
    $cached = Join-Path $cacheRoot $pkg.File
    $archive = $cached
    $download = -not (Test-Path -LiteralPath $cached -PathType Leaf)
    try {
        if ($download) {
            $archive = "$cached.$([guid]::NewGuid()).tmp"
            for ($attempt = 1; $attempt -le $maxDownloadAttempts; $attempt++) {
                try {
                    Write-Host "Downloading $($pkg.File) from Google repository (attempt $attempt/$maxDownloadAttempts)..."
                    Invoke-WebRequest -Uri $pkg.Url -OutFile $archive -UseBasicParsing -TimeoutSec 300
                    break
                } catch {
                    if (Test-Path -LiteralPath $archive) { Remove-Item -LiteralPath $archive -Force }
                    if ($attempt -ge $maxDownloadAttempts) { throw }
                    Write-Host "Download failed for $($pkg.File) (attempt $attempt/$maxDownloadAttempts): $($_.Exception.Message). Retrying..."
                    Start-Sleep -Seconds (2 * $attempt)
                }
            }
        }
        $stream = [IO.File]::OpenRead($archive)
        try {
            Expand-SafePackage $stream $targetDir $pkg
        } finally {
            $stream.Dispose()
        }
        if ($download -and $KeepArchives) {
            [IO.File]::Move($archive, $cached)
        }
        Write-Output "SDK component installed: $id"
    } finally {
        if ($download -and (Test-Path -LiteralPath $archive)) {
            Remove-Item -LiteralPath $archive -Force
        }
    }
}

if ($usingDefaultCache -and (Test-Path -LiteralPath $cacheRoot) -and @(Get-ChildItem -LiteralPath $cacheRoot -Force).Count -eq 0) {
    Remove-Item -LiteralPath $cacheRoot -Force
}

foreach ($id in $requested) {
    $pkg = $catalog[$id]
    $targetDir = Join-Path $Sdk $pkg.TargetRel
    if (-not (Test-PackageReady $targetDir $pkg.Required)) {
        throw "Final SDK verification failed for $id at $targetDir"
    }
}

Write-Output "Android SDK ready: $Sdk (build-tools 35.0.0; platforms $($selectedPlatforms -join ','))"
