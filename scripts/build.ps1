param([string]$Sdk=$env:ANDROID_HOME,[int]$Platform=34)
$ErrorActionPreference='Stop'
Set-StrictMode -Version Latest
Set-Location "$PSScriptRoot/.."
if (!$Sdk) { throw 'Supply -Sdk or ANDROID_HOME' }
$tools="$Sdk/build-tools/35.0.0"
$api="$Sdk/platforms/android-$Platform/android.jar"
if (!(Test-Path $api)) {throw "Missing $api"}
function Invoke-BuildStep($exe) {
    & $exe @args
    if ($LASTEXITCODE) {throw "$exe failed ($LASTEXITCODE)"}
}
& ./scripts/check.ps1
$out="build/$([guid]::NewGuid())"
New-Item -ItemType Directory "$out/classes","$out/dex" | Out-Null
$deps=@(& ./scripts/deps.ps1)
$classpath=(@($api,"build/deps/annotation.jar")+$deps) -join [IO.Path]::PathSeparator
$files=@(Get-ChildItem app/src -Recurse -Filter *.java | Select-Object -ExpandProperty FullName)
Invoke-BuildStep javac --release 11 -encoding UTF-8 -classpath $classpath -d "$out/classes" @files
Invoke-BuildStep jar cf "$out/code.jar" -C "$out/classes" .
Invoke-BuildStep java -cp "$tools/lib/d8.jar" com.android.tools.r8.D8 --min-api 30 --lib $api --output "$out/dex" "$out/code.jar" @deps
Invoke-BuildStep "$tools/aapt2.exe" compile --dir app/res -o "$out/res.zip"
Invoke-BuildStep "$tools/aapt2.exe" link "$out/res.zip" -A app/assets -I $api --manifest app/AndroidManifest.xml -o "$out/raw.apk"
Invoke-BuildStep jar uf "$out/raw.apk" -C "$out/dex" classes.dex
Invoke-BuildStep "$tools/zipalign.exe" -f 4 "$out/raw.apk" "$out/unsigned.apk"
Invoke-BuildStep "$tools/zipalign.exe" -c 4 "$out/unsigned.apk"
$report = @(Invoke-BuildStep "$tools/aapt.exe" dump permissions "$out/unsigned.apk")
$report
[xml]$source = Get-Content -LiteralPath app/AndroidManifest.xml -Raw -Encoding utf8
$expected = @($source.SelectNodes('/manifest/uses-permission') | ForEach-Object {
    $_.GetAttribute('name','http://schemas.android.com/apk/res/android')
})
$packaged = @(foreach ($line in $report) {
    if ($line -cmatch "^uses-permission: name='([^']+)'$") { $Matches[1] }
    elseif ($line -cne 'package: io.github.seemooner.kaiassistlocal') { throw 'Unexpected APK permission output' }
})
if (!$packaged.Count -or @(Compare-Object $expected $packaged -CaseSensitive).Count) {
    throw 'APK permissions differ from validated manifest'
}
Write-Output "$out/unsigned.apk"
