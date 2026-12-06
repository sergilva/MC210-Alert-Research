# Safe diagnostics for a MERCUSYS playback download.
# ASCII-only source for Windows PowerShell 5.1.
# Never writes raw log messages, credentials, addresses, or device identifiers.

$ErrorActionPreference = "Stop"
$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
if (-not (Test-Path -LiteralPath $adb)) {
    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($null -ne $cmd) { $adb = $cmd.Source }
}
if (-not (Test-Path -LiteralPath $adb)) {
    throw "ADB not found. Install Android SDK Platform-Tools or add adb to PATH."
}

Write-Host "Connected Android devices:"
& $adb devices
if ($LASTEXITCODE -ne 0) { throw "adb devices failed." }

Write-Host "Clearing logcat..."
& $adb logcat -c
if ($LASTEXITCODE -ne 0) { throw "Could not clear logcat." }

Write-Host ""
Write-Host "Open MERCUSYS and complete ONE MC210 Playback download using mobile data."
Write-Host "When it finishes, return here and press ENTER."
[void](Read-Host)

$raw = & $adb logcat -d -v brief
if ($LASTEXITCODE -ne 0) { throw "Could not read logcat." }

$out = New-Object System.Collections.Generic.List[string]
$out.Add("MC210 Alert - sanitized download diagnostics v2")
$out.Add("Local time: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')")
$out.Add("Only event categories and log tags are included; raw messages are excluded.")
$out.Add("")

$counts = @{}
$tags = @{}
foreach ($line in $raw) {
    $category = $null
    if ($line -match '(?i)download|record.?download|playback.?clip') { $category = "DOWNLOAD" }
    elseif ($line -match '(?i)stream|video.?data|demux|mpeg|mp2t') { $category = "STREAM" }
    elseif ($line -match '(?i)p2p|relay|nat.?type|natbean|upnp') { $category = "CONNECTIVITY" }
    elseif ($line -match '(?i)session.?id|session.?start|session.?stop') { $category = "SESSION" }
    elseif ($line -match '(?i)digest|key.?exchange|encrypt|decrypt|hmac|cipher|sslclient|tls') { $category = "SECURITY" }
    elseif ($line -match '(?i)mercusys|tp.?link|tapo') { $category = "APP_MARKER" }

    if ($null -eq $category) { continue }

    $tag = "unknown"
    if ($line -match '^[VDIWEF]/([^(\s]+)\(') { $tag = $Matches[1] }
    $key = "$category|$tag"
    if (-not $counts.ContainsKey($key)) { $counts[$key] = 0 }
    $counts[$key]++
    $tags[$tag] = $true
}

foreach ($key in ($counts.Keys | Sort-Object)) {
    $parts = $key.Split('|')
    $out.Add("$($parts[0]) ; tag=$($parts[1]) ; matching_lines=$($counts[$key])")
}

$out.Add("")
$out.Add("Distinct matching tags: $($tags.Count)")
if ($counts.Count -eq 0) {
    $out.Add("No matching diagnostic categories found in the current logcat buffer.")
    $out.Add("This does not prove that the app has no logs; messages may be disabled or use other terms.")
}

$reportPath = Join-Path (Get-Location) "mc210-download-diagnostics-v2.txt"
$out | Set-Content -LiteralPath $reportPath -Encoding ASCII
Write-Host ""
Write-Host "Sanitized report created: $reportPath"
Get-Content -LiteralPath $reportPath
