$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$root = Split-Path -Parent $PSScriptRoot
$validator = Join-Path $root 'scripts/check-manifest.ps1'
$script:android = 'http://schemas.android.com/apk/res/android'
$manifest = [IO.File]::ReadAllText((Join-Path $root 'app/AndroidManifest.xml'))
$bridge = [IO.File]::ReadAllText((Join-Path $root 'app/res/xml/bridge.xml'))
$script:rejected = 0

function Assert-Rejected([string] $Name, [string] $ManifestXml, [string] $BridgeXml) {
    try {
        & $validator -ManifestXml $ManifestXml -BridgeXml $BridgeXml | Out-Null
    } catch {
        if (-not $_.Exception.Message.StartsWith('Manifest check failed:', [StringComparison]::Ordinal)) {
            throw "Unexpected error in fixture: $Name"
        }
        if ($_.Exception.Message.Contains('SYNTHETIC_MARKER')) {
            throw "Fixture content leaked: $Name"
        }
        $script:rejected++
        Write-Output "Rejected: $Name"
        return
    }
    throw "Regression accepted: $Name"
}

function Reject-Attribute([string] $Name, [bool] $InManifest, [string] $XPath,
        [string] $Attr, [AllowNull()][string] $Value, [switch] $Remove) {
    if ($InManifest) { [xml] $doc = $manifest } else { [xml] $doc = $bridge }
    $ns = [System.Xml.XmlNamespaceManager]::new($doc.NameTable)
    $ns.AddNamespace('a', $script:android)
    $node = $doc.SelectSingleNode($XPath, $ns)
    if ($null -eq $node) { throw "Fixture target missing: $Name" }
    if ($Remove) { $node.RemoveAttribute($Attr, $script:android) }
    else { [void] $node.SetAttribute($Attr, $script:android, $Value) }
    if ($InManifest) { Assert-Rejected $Name $doc.OuterXml $bridge }
    else { Assert-Rejected $Name $manifest $doc.OuterXml }
}

if (-not (Test-Path -LiteralPath $validator -PathType Leaf)) {
    throw 'Missing scripts/check-manifest.ps1'
}
& $validator -ManifestXml $manifest -BridgeXml $bridge | Out-Null
$extra = $manifest.Replace('</manifest>', '<uses-permission android:name="android.permission.INTERNET"/></manifest>')
Assert-Rejected 'added permission' $extra $bridge
$extra = $manifest.Replace('</manifest>', '<uses-permission-sdk-23 android:name="android.permission.INTERNET"/></manifest>')
Assert-Rejected 'added SDK-specific permission' $extra $bridge
$extra = $manifest.Replace('</application>', '<activity-alias android:name=".Alias" android:targetActivity=".PrivacyPanel" android:exported="true"/></application>')
Assert-Rejected 'added exported activity alias' $extra $bridge
Reject-Attribute 'private settings exported' $true '/manifest/application/activity[@a:name=".BridgeSettings"]' 'exported' 'true'
Reject-Attribute 'private privacy page missing explicit exported' $true '/manifest/application/activity[@a:name=".PrivacyPanel"]' 'exported' '' -Remove
Reject-Attribute 'accessibility binding permission removed' $true '/manifest/application/service[@a:name=".BridgeService"]' 'permission' '' -Remove
Reject-Attribute 'quick settings binding permission removed' $true '/manifest/application/service[@a:name=".CircleTile"]' 'permission' '' -Remove
Reject-Attribute 'provider protection removed' $true '/manifest/application/provider[@a:name=".BridgeProvider"]' 'permission' '' -Remove
Reject-Attribute 'DoublePower enabled' $true '/manifest/application/activity[@a:name=".DoublePower"]' 'enabled' 'true'
Reject-Attribute 'bridge metadata redirected' $true '/manifest/application/service[@a:name=".BridgeService"]/meta-data' 'resource' '@xml/unknown'
Reject-Attribute 'backup enabled' $true '/manifest/application' 'allowBackup' 'true'
Reject-Attribute 'cleartext enabled' $true '/manifest/application' 'usesCleartextTraffic' 'true'
Reject-Attribute 'screenshot enabled' $false '/accessibility-service' 'canTakeScreenshot' 'true'
Reject-Attribute 'screenshot bound missing' $false '/accessibility-service' 'canTakeScreenshot' '' -Remove
Reject-Attribute 'package allowlist removed' $false '/accessibility-service' 'packageNames' '' -Remove
$extra = $bridge.Replace('com.google.android.apps.bard"', 'com.google.android.apps.bard,com.example.other"')
Assert-Rejected 'extra accessibility package' $manifest $extra
$extra = $bridge.Replace('typeWindowContentChanged"', 'typeWindowContentChanged|typeViewTextChanged"')
Assert-Rejected 'extra accessibility event' $manifest $extra
Reject-Attribute 'all accessibility events' $false '/accessibility-service' 'accessibilityEventTypes' 'typeAllMask'
Assert-Rejected 'malformed XML' '<manifest SYNTHETIC_MARKER' $bridge
Assert-Rejected 'DTD is forbidden' ('<!DOCTYPE manifest>' + $manifest) $bridge
Reject-Attribute 'debugging enabled' $true '/manifest/application' 'debuggable' 'true'
Reject-Attribute 'gesture injection capability' $false '/accessibility-service' 'canPerformGestures' 'true'
Reject-Attribute 'key filtering capability' $false '/accessibility-service' 'canRequestFilterKeyEvents' 'true'
Reject-Attribute 'window access removed' $false '/accessibility-service' 'canRetrieveWindowContent' 'false'
Reject-Attribute 'minSdkVersion lowered' $true '/manifest/uses-sdk' 'minSdkVersion' '29'
Reject-Attribute 'targetSdkVersion changed' $true '/manifest/uses-sdk' 'targetSdkVersion' '33'
$extra = $manifest.Replace('</queries>', '<package android:name="com.example.extra"/></queries>')
Assert-Rejected 'extra queries package' $extra $bridge
$extra = $manifest.Replace('</queries>', '<intent><action android:name="android.intent.action.MAIN"/></intent></queries>')
Assert-Rejected 'broad queries intent' $extra $bridge
Reject-Attribute 'BridgeProvider authority changed' $true '/manifest/application/provider[@a:name=".BridgeProvider"]' 'authorities' 'other.shizuku'
Reject-Attribute 'BridgeProvider multiprocess enabled' $true '/manifest/application/provider[@a:name=".BridgeProvider"]' 'multiprocess' 'true'
Reject-Attribute 'BridgeMonitor foregroundServiceType changed' $true '/manifest/application/service[@a:name=".BridgeMonitor"]' 'foregroundServiceType' 'mediaProjection'
Reject-Attribute 'CircleSettingsActivity exported' $true '/manifest/application/activity[@a:name=".CircleSettingsActivity"]' 'exported' 'true'
Reject-Attribute 'BlockedAppsActivity exported' $true '/manifest/application/activity[@a:name=".BlockedAppsActivity"]' 'exported' 'true'
Reject-Attribute 'CircleDemoActivity exported' $true '/manifest/application/activity[@a:name=".CircleDemoActivity"]' 'exported' 'true'
$extra = $manifest.Replace('<activity android:name=".BlockedAppsActivity" android:exported="false"/>',
    '<activity android:name=".BlockedAppsActivity" android:exported="false"><intent-filter><action android:name="android.intent.action.MAIN"/></intent-filter></activity>')
Assert-Rejected 'BlockedAppsActivity intent-filter added' $extra $bridge
Reject-Attribute 'ToolsActivity exported' $true '/manifest/application/activity[@a:name=".ToolsActivity"]' 'exported' 'true'
Reject-Attribute 'SettingsActivity exported' $true '/manifest/application/activity[@a:name=".SettingsActivity"]' 'exported' 'true'
Reject-Attribute 'RecoveryActivity exported' $true '/manifest/application/activity[@a:name=".RecoveryActivity"]' 'exported' 'true'
$extra = $manifest.Replace('<activity android:name=".SettingsActivity" android:exported="false"/>',
    '<activity android:name=".SettingsActivity" android:exported="false"><intent-filter><action android:name="android.intent.action.MAIN"/></intent-filter></activity>')
Assert-Rejected 'SettingsActivity intent-filter added' $extra $bridge
Write-Output "ManifestChecks: 1 baseline passed; $script:rejected mutations rejected"
