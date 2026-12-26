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

# Official Google Android SDK archives pinned against repository2-3.xml SHA-1.
# Sha256 is strictly enforced whenever populated; printed on download for pinning.
$catalog = @{
    'build-tools;35.0.0' = @{
        Url = 'https://dl.google.com/android/repository/build-tools_r35_windows.zip'
        File = 'build-tools_r35_windows.zip'
        Sha1 = 'af059bb67cf7786f45ee0db85e2d24985df1b4b6'
        Sha256 = ''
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
        Sha256 = ''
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

function Assert-ArchiveHashes([string]$Path, [hashtable]$Pkg) {
    $sha1 = (Get-FileHash -LiteralPath $Path -Algorithm SHA1).Hash.ToLowerInvariant()
    $sha256 = (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash.ToUpperInvariant()
    if ($sha1 -cne $Pkg.Sha1.ToLowerInvariant()) {
        throw "SHA-1 mismatch for $($Pkg.File): got $sha1, expected $($Pkg.Sha1)"
    }
    if (-not [string]::IsNullOrEmpty($Pkg.Sha256) -and $sha256 -cne $Pkg.Sha256.ToUpperInvariant()) {
        throw "SHA-256 mismatch for $($Pkg.File): got $sha256, expected $($Pkg.Sha256)"
    }
    Write-Host "Verified archive $($Pkg.File): SHA1=$sha1 SHA256=$sha256"
}

function Get-VerifiedArchive([hashtable]$Pkg) {
    New-Item -ItemType Directory -Force -Path $cacheRoot | Out-Null
    $dest = Join-Path $cacheRoot $Pkg.File
    $downloaded = $false
    if (-not (Test-Path -LiteralPath $dest -PathType Leaf)) {
        $tmp = "$dest.tmp"
        if (Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp -Force }
        try {
            Write-Host "Downloading $($Pkg.File) from Google repository..."
            Invoke-WebRequest -Uri $Pkg.Url -OutFile $tmp -UseBasicParsing -TimeoutSec 300
            Assert-ArchiveHashes $tmp $Pkg
            Move-Item -LiteralPath $tmp -Destination $dest -Force
            $downloaded = $true
        } catch {
            if (Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp -Force }
            throw
        }
    } else {
        Assert-ArchiveHashes $dest $Pkg
    }
    return @{ Path = $dest; Downloaded = $downloaded }
}

function Test-SafeZipPath([string]$RawName) {
    if ([string]::IsNullOrEmpty($RawName)) { throw 'Empty zip entry name' }
    if ($RawName -match '[\x00-\x1F\x7F"<>|]') { throw "Unsafe control or illegal character in zip entry: $RawName" }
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
    }
    return $norm
}

function Expand-SafePackage([string]$ArchivePath, [string]$TargetDir, [string[]]$RequiredFiles) {
    $tmpRoot = Join-Path $Sdk '.bootstrap-tmp'
    $staging = Join-Path $tmpRoot ([guid]::NewGuid().ToString())
    New-Item -ItemType Directory -Force -Path $staging | Out-Null
    $stagingFull = [IO.Path]::GetFullPath($staging)
    if (-not $stagingFull.EndsWith([IO.Path]::DirectorySeparatorChar)) {
        $stagingFull += [IO.Path]::DirectorySeparatorChar
    }
    try {
        $zip = [IO.Compression.ZipFile]::OpenRead($ArchivePath)
        try {
            $entries = $zip.get_Entries()
            if ($null -eq $entries -or $entries.Count -eq 0) {
                throw "Archive contains no entries: $ArchivePath"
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
                throw "Expected exactly 1 top-level directory in $ArchivePath, found $($roots.Count): $(@($roots) -join ', ')"
            }
            $prefix = (@($roots)[0]) + '/'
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
                    [IO.Compression.ZipFileExtensions]::ExtractToFile($item.Entry, $dest, $true)
                }
            }
        } finally {
            $zip.Dispose()
        }
        if (-not (Test-PackageReady $staging $RequiredFiles)) {
            throw "Extracted package missing required files in $TargetDir"
        }
        $targetParent = Split-Path -Parent $TargetDir
        New-Item -ItemType Directory -Force -Path $targetParent | Out-Null
        if (Test-Path -LiteralPath $TargetDir) {
            Remove-Item -LiteralPath $TargetDir -Recurse -Force
        }
        Move-Item -LiteralPath $staging -Destination $TargetDir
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

New-Item -ItemType Directory -Force -Path $Sdk | Out-Null
foreach ($id in $requested) {
    $pkg = $catalog[$id]
    $targetDir = Join-Path $Sdk $pkg.TargetRel
    if (Test-PackageReady $targetDir $pkg.Required) {
        Write-Output "SDK component ready (existing): $id"
        continue
    }
    $archive = Get-VerifiedArchive $pkg
    try {
        Expand-SafePackage $archive.Path $targetDir $pkg.Required
        Write-Output "SDK component installed: $id"
    } finally {
        if (-not $KeepArchives -and $archive.Downloaded -and (Test-Path -LiteralPath $archive.Path)) {
            Remove-Item -LiteralPath $archive.Path -Force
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
