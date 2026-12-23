# Maven Central dev.rikka.shizuku 13.1.5 (MIT). Only extract classes from verified archives.
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
Add-Type -AssemblyName System.IO.Compression.FileSystem
function Get-VerifiedArtifact([string]$Url, [string]$Dest, [string]$ExpectedSha256) {
    if (!(Test-Path -LiteralPath $Dest -PathType Leaf)) {
        $tmp = "$Dest.tmp"
        if (Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp -Force }
        try {
            Invoke-WebRequest -Uri $Url -OutFile $tmp -UseBasicParsing -TimeoutSec 60
            $tmpHash = (Get-FileHash -LiteralPath $tmp -Algorithm SHA256).Hash
            if ($tmpHash -cne $ExpectedSha256) {
                throw "Unexpected SHA-256 for downloaded artifact: $Dest"
            }
            Move-Item -LiteralPath $tmp -Destination $Dest -Force
        } catch {
            if (Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp -Force }
            throw
        }
    }
    $hash = (Get-FileHash -LiteralPath $Dest -Algorithm SHA256).Hash
    if ($hash -cne $ExpectedSha256) {
        throw "Unexpected SHA-256 for cached artifact: $Dest"
    }
}
$hashes = @{
    api='4DEF9BDE498EF8626614C2FC5DB9AF4749C86F16F6C33E3F5658D35E70BAB59B'
    provider='B0F18CD9812464EC171C53CAC93A819FE411718A3965C311F01EB4DE265381B3'
    aidl='33FE7191CDD69FCB66D649264F3B0C47ACB2F3D6343AFC05B98DBBFF6F221963'
    shared='4659642C9339BE0A26E9C65BB8648F7AD6D8F4A465F557993CCBC78802381635'
}
$dir=Join-Path $PSScriptRoot '../build/deps'
New-Item -Force -ItemType Directory -Path $dir | Out-Null
foreach ($name in ($hashes.Keys | Sort-Object)) {
    $archive="$dir/$name.aar"
    Get-VerifiedArtifact "https://repo.maven.apache.org/maven2/dev/rikka/shizuku/$name/13.1.5/$name-13.1.5.aar" $archive $hashes[$name]
    $zip=[IO.Compression.ZipFile]::OpenRead($archive)
    try {
        $entry=$zip.GetEntry('classes.jar')
        if ($null -eq $entry) { throw "Missing classes.jar in $name AAR" }
        $dest="$dir/$name.jar"
        [IO.Compression.ZipFileExtensions]::ExtractToFile($entry,$dest,$true)
        $dest
    } finally { $zip.Dispose() }
}

# AndroidX annotation 1.3.0 (Apache-2.0), compile-only, not shipped in the APK.
$annotations="$dir/annotation.jar"
Get-VerifiedArtifact 'https://dl.google.com/dl/android/maven2/androidx/annotation/annotation/1.3.0/annotation-1.3.0.jar' $annotations '97DC45AFEFE3A1E421DA42B8B6E9F90491477C45FC6178203E3A5E8A05EE8553'
