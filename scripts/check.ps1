$ErrorActionPreference='Stop'
Set-StrictMode -Version Latest
Set-Location "$PSScriptRoot/.."
$tests = @(Get-ChildItem tests -Filter '*Test.java' -File | Sort-Object Name)
if (!$tests.Count) { throw "Missing JVM tests" }
$classes = "build/tests/$([guid]::NewGuid())"
$files = @($tests.FullName)
javac --release 11 -encoding UTF-8 -sourcepath app/src -d $classes @files
if ($LASTEXITCODE) { throw "JVM compile failed" }
foreach ($test in $tests) {
    java -ea -cp $classes "io.github.seemooner.kaiassistlocal.$($test.BaseName)"
    if ($LASTEXITCODE) { throw "$($test.Name) failed" }
}
$blocked='kaistudio\.ru|MediaDrm|ANDROID_ID|android\.permission\.(INTERNET|RECORD_AUDIO|REQUEST_INSTALL_PACKAGES)|java\.net\.(Socket|URL|HttpURLConnection|URLConnection|InetAddress)|java\.net\.\*|WebView|DownloadManager|pm disable-user|DexClassLoader|InMemoryDexClassLoader|PathClassLoader|ProcessBuilder|Runtime\.getRuntime\(\)\.exec|Shizuku\.newProcess|ShizukuBinderWrapper|Settings\.(Global|Secure|System)\.put|com\.follow\.clash\.action\.(STOP|TOGGLE)'
$hits=@(Get-ChildItem app -Recurse -File -Include *.java,*.xml | Select-String $blocked)
if ($hits.Count) { $hits; throw "Privacy regression" }
& ./scripts/check-manifest.ps1
& ./tests/ManifestChecks.ps1
& ./scripts/check-device-results.ps1 -Template | Out-Null
& ./tests/DeviceResults.ps1
& ./scripts/check-native-voice.ps1 -Template | Out-Null
& ./tests/NativeVoice.ps1
