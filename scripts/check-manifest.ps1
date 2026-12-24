param([string] $ManifestXml, [string] $BridgeXml)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$android = 'http://schemas.android.com/apk/res/android'
$pkg = 'io.github.seemooner.kaiassistlocal'

function Read-SafeXml([string] $Text) {
    $settings = [System.Xml.XmlReaderSettings]::new()
    $settings.DtdProcessing = [System.Xml.DtdProcessing]::Prohibit
    $settings.XmlResolver = $null
    $settings.MaxCharactersInDocument = 1048576
    $inputText = [IO.StringReader]::new($Text)
    $reader = [System.Xml.XmlReader]::Create($inputText, $settings)
    try {
        $doc = [System.Xml.XmlDocument]::new()
        $doc.XmlResolver = $null
        $doc.Load($reader)
        return $doc.DocumentElement
    } finally {
        $reader.Dispose()
        $inputText.Dispose()
    }
}

function Require([bool] $Ok, [string] $Rule) {
    if (-not $Ok) { throw "Manifest check failed: $Rule" }
}

function Check-Set([string[]] $Actual, [string[]] $Expected, [string] $Rule) {
    $seen = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
    foreach ($value in $Actual) { Require ($seen.Add($value)) $Rule }
    Require ($seen.SetEquals($Expected)) $Rule
}

try {
    $root = Split-Path -Parent $PSScriptRoot
    if (-not $PSBoundParameters.ContainsKey('ManifestXml')) {
        $ManifestXml = [IO.File]::ReadAllText((Join-Path $root 'app/AndroidManifest.xml'))
    }
    if (-not $PSBoundParameters.ContainsKey('BridgeXml')) {
        $BridgeXml = [IO.File]::ReadAllText((Join-Path $root 'app/res/xml/bridge.xml'))
    }
    $manifest = Read-SafeXml $ManifestXml
    $bridge = Read-SafeXml $BridgeXml
} catch { throw 'Manifest check failed: unreadable or malformed XML' }

Require ($manifest.LocalName -ceq 'manifest' -and $manifest.NamespaceURI -ceq '' -and
    $manifest.GetAttribute('package') -ceq $pkg) 'manifest root'
Require ($bridge.LocalName -ceq 'accessibility-service' -and $bridge.NamespaceURI -ceq '') 'bridge root'
$apps = $manifest.SelectNodes('application')
Require ($apps.Count -eq 1) 'application count'
$app = $apps.Item(0)
foreach ($flag in 'allowBackup', 'usesCleartextTraffic') {
    Require ($app.GetAttribute($flag, $android) -ceq 'false') $flag
}
foreach ($name in 'debuggable','testOnly','sharedUserId') {
    Require (-not $app.HasAttribute($name,$android) -and -not $manifest.HasAttribute($name,$android)) 'application isolation'
}
Require ($manifest.SelectNodes('instrumentation').Count -eq 0) 'instrumentation'
$sdks = $manifest.SelectNodes('uses-sdk')
Require ($sdks.Count -eq 1 -and
    $sdks.Item(0).GetAttribute('minSdkVersion', $android) -ceq '30' -and
    $sdks.Item(0).GetAttribute('targetSdkVersion', $android) -ceq '34' -and
    $sdks.Item(0).Attributes.Count -eq 2 -and
    $sdks.Item(0).SelectNodes('*').Count -eq 0) 'uses-sdk'
$expectedQueries = @(
    'com.google.android.googlequicksearchbox', 'com.openai.chatgpt', 'com.vivo.vtouch',
    'moe.shizuku.privileged.api', 'com.google.android.apps.bard', 'com.bbk.launcher2',
    'com.follow.clash'
)
$qNodes = $manifest.SelectNodes('queries')
Require ($qNodes.Count -eq 1) 'queries allowlist'
$qPkgs = @(foreach ($child in $qNodes.Item(0).SelectNodes('*')) {
    Require ($child.LocalName -ceq 'package' -and $child.NamespaceURI -ceq '' -and
        $child.Attributes.Count -eq 1 -and $child.SelectNodes('*').Count -eq 0) 'queries allowlist'
    $child.GetAttribute('name', $android)
})
Check-Set $qPkgs $expectedQueries 'queries allowlist'
Require (-not $app.HasAttribute('networkSecurityConfig', $android)) 'network override'
Require (-not $app.HasAttribute('permission', $android)) 'application permission'

$permissions = @(
    'moe.shizuku.manager.permission.API_V23'
    'android.permission.FOREGROUND_SERVICE'
    'android.permission.FOREGROUND_SERVICE_SPECIAL_USE'
    'android.permission.POST_NOTIFICATIONS'
    'android.permission.ACCESS_NETWORK_STATE'
)
$declared = @(foreach ($node in $manifest.SelectNodes("*[starts-with(local-name(),'uses-permission') or starts-with(local-name(),'permission')]")) {
    Require ($node.LocalName -ceq 'uses-permission' -and $node.NamespaceURI -ceq '' -and
        $node.Attributes.Count -eq 1) 'permission form'
    $node.GetAttribute('name', $android)
})
Check-Set $declared $permissions 'permission list'

# type, normalized class, exported, permission (empty = absent)
$expected = @(
    'provider:PhotoProvider:false:'
    'activity:ShareActivity:true:'
    'activity:HomeActivity:true:'
    'activity:DoublePower:true:'
    'activity:AssistantShortcut:true:'
    'activity:BridgeSettings:false:'
    'activity:CircleSettingsActivity:false:'
    'activity:BlockedAppsActivity:false:'
    'activity:CircleDemoActivity:false:'
    'activity:CircleRequest:false:'
    'activity:BatteryPanel:false:'
    'activity:BadgePanel:false:'
    'activity:PrivacyPanel:false:'
    'activity:SystemPanel:false:'
    'service:BridgeMonitor:false:'
    'service:BadgeListener:false:android.permission.BIND_NOTIFICATION_LISTENER_SERVICE'
    'service:BridgeService:true:android.permission.BIND_ACCESSIBILITY_SERVICE'
    'service:CircleTile:true:android.permission.BIND_QUICK_SETTINGS_TILE'
    'service:MasterTile:true:android.permission.BIND_QUICK_SETTINGS_TILE'
    'provider:BridgeProvider:true:android.permission.INTERACT_ACROSS_USERS_FULL'
)
$actual = @(foreach ($node in $app.SelectNodes('activity|activity-alias|service|provider|receiver')) {
    $name = $node.GetAttribute('name', $android)
    if ($name.StartsWith('.', [StringComparison]::Ordinal)) { $name = $pkg + $name }
    elseif (-not $name.Contains('.')) { $name = "$pkg.$name" }
    Require ($name.StartsWith("$pkg.", [StringComparison]::Ordinal)) 'component package'
    $short = $name.Substring($pkg.Length + 1)
    $exported = $node.GetAttribute('exported', $android)
    $permission = $node.GetAttribute('permission', $android)
    Require ($short -cmatch '^[A-Za-z]+$' -and $exported -cin @('true', 'false')) 'component fields'
    if ($node.LocalName -ceq 'activity' -and $exported -ceq 'false') {
        Require ($node.SelectNodes('intent-filter').Count -eq 0) 'private activity intent-filter'
    }
    if ($short -ceq 'DoublePower') {
        Require ($node.GetAttribute('enabled', $android) -ceq 'false') 'DoublePower enabled'
    }
    if ($short -ceq 'PhotoProvider') {
        Require ($node.GetAttribute('authorities',$android) -ceq "$pkg.photo" -and
            $node.GetAttribute('grantUriPermissions',$android) -ceq 'true' -and
            $node.Attributes.Count -eq 4 -and $node.SelectNodes('*').Count -eq 0) 'photo access'
    }
    if ($short -ceq 'BridgeProvider') {
        Require ($node.GetAttribute('authorities', $android) -ceq "$pkg.shizuku" -and
            $node.GetAttribute('multiprocess', $android) -ceq 'false' -and
            -not $node.HasAttribute('readPermission', $android) -and
            -not $node.HasAttribute('writePermission', $android) -and
            -not $node.HasAttribute('grantUriPermissions', $android) -and
            $node.SelectNodes('path-permission|grant-uri-permission').Count -eq 0) 'provider access'
    }
    if ($short -ceq 'BridgeMonitor') {
        $props = $node.SelectNodes('property')
        Require ($node.GetAttribute('foregroundServiceType', $android) -ceq 'specialUse' -and
            $props.Count -eq 1 -and
            $props.Item(0).GetAttribute('name', $android) -ceq 'android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE' -and
            -not [string]::IsNullOrWhiteSpace($props.Item(0).GetAttribute('value', $android))) 'monitor fgs'
    }
    if ($short -ceq 'BridgeService') {
        $meta = $node.SelectNodes('meta-data')
        Require ($meta.Count -eq 1 -and $meta.Item(0).GetAttribute('name', $android) -ceq 'android.accessibilityservice' -and
            $meta.Item(0).GetAttribute('resource', $android) -ceq '@xml/bridge' -and
            -not $meta.Item(0).HasAttribute('value', $android)) 'bridge binding'
    }
    '{0}:{1}:{2}:{3}' -f $node.LocalName, $short, $exported, $permission
})
Check-Set $actual $expected 'component exports and protections'

$packages = @(
    'com.vivo.vtouch', 'com.vivo.ai.copilot', 'com.vivo.agent', 'com.vivo.ai.base.copilot',
    'com.vivo.ai.copilot.shortcut.component', 'com.google.android.googlequicksearchbox',
    'com.google.android.apps.bard'
)
$events = @('typeWindowStateChanged', 'typeWindowContentChanged')
Check-Set ($bridge.GetAttribute('packageNames', $android).Split(',')) $packages 'package allowlist'
Check-Set ($bridge.GetAttribute('accessibilityEventTypes', $android).Split('|')) $events 'event allowlist'
Require ($bridge.GetAttribute('canTakeScreenshot', $android) -ceq 'false') 'screenshot capability'
foreach ($attribute in $bridge.Attributes) {
    if ($attribute.NamespaceURI -ceq $android) {
        Require ($attribute.LocalName -cin @('packageNames','accessibilityEventTypes','accessibilityFeedbackType',
                'notificationTimeout','canRetrieveWindowContent','canTakeScreenshot')) 'unexpected accessibility capability'
    }
}
Require ($bridge.GetAttribute('canRetrieveWindowContent',$android) -ceq 'true') 'bridge window capability'
Write-Output 'Manifest checks passed: 5 permissions, 20 components, 7 packages, 2 events.'
