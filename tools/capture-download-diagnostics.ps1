# Safe diagnostics for a MERCUSYS playback download.
# ASCII-only source for compatibility with Windows PowerShell 5.1.
# Raw logcat lines are never written to the report.

$ErrorActionPreference = "Stop"

$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
if (-not (Test-Path -LiteralPath $adb)) {
    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($null -ne $cmd) {
        $adb = $cmd.Source
    }
}
if (-not (Test-Path -LiteralPath $adb)) {
    throw "ADB not found. Install Android SDK Platform-Tools or add adb to PATH."
}

Write-Host ""
Write-Host "Connected Android devices:"
& $adb devices
if ($LASTEXITCODE -ne 0) {
    throw "adb devices failed."
}

Write-Host ""
Write-Host "Clearing Android logcat..."
& $adb logcat -c
if ($LASTEXITCODE -ne 0) {
    throw "Could not clear logcat."
}

Write-Host ""
Write-Host "Now open MERCUSYS and complete ONE MC210 Playback clip download using mobile data."
Write-Host "When the download has completed (or failed), return here and press ENTER."
[void](Read-Host)

$raw = & $adb logcat -d -v time
if ($LASTEXITCODE -ne 0) {
    throw "Could not read logcat."
}

$out = New-Object System.Collections.Generic.List[string]
$out.Add("MC210 Alert - sanitized download diagnostics")
$out.Add("Local time: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')")
$out.Add("Raw log lines and credentials are not included.")
$out.Add("")

# Extract only fixed, non-sensitive status messages. Do not output source lines.
foreach ($line in $raw) {
    if ($line -match '(?i)Video Download P2P creates successfully') {
        $out.Add("Connection manager: P2P established.")
        continue
    }
    if ($line -match '(?i)Video Download Relay creates successfully') {
        $out.Add("Connection manager: Relay established.")
        continue
    }
    if ($line -match '(?i)Video Download P2P creates failed') {
        $out.Add("Connection manager: P2P attempt failed.")
        continue
    }
    if ($line -match '(?i)Video Download Relay creates failed') {
        $out.Add("Connection manager: Relay attempt failed.")
        continue
    }

    # This log format includes a numeric status and connection type.
    # Capture only those four validated scalar fields.
    if ($line -match '(?i)code\s+(\d+)\s+contype\s+(\d+)\s+isUseLAT:\s*(true|false)\s+isEncryptV3:\s*(true|false)') {
        $out.Add("Stream response: code=$($Matches[1]); connectionType=$($Matches[2]); LAT=$($Matches[3]); EncryptV3=$($Matches[4])")
        continue
    }

    if ($line -match '(?i)Video Download Stream.*success') {
        $out.Add("Video stream: connection established.")
        continue
    }
    if ($line -match '(?i)Video Download Stream.*failed|Video Download Stream.*error') {
        $out.Add("Video stream: connection failed or returned an error.")
        continue
    }
    if ($line -match '(?i)VideoDataFetch.*failed') {
        $out.Add("Video receive: error.")
        continue
    }
    if ($line -match '(?i)VideoDataFetch.*finish') {
        $out.Add("Video receive: finished.")
        continue
    }
    if ($line -match '(?i)VideoDataFetch.*start') {
        $out.Add("Video receive: started.")
        continue
    }
    if ($line -match '(?i)stream_status.*finished') {
        $out.Add("Stream status: finished.")
        continue
    }
}

if ($out.Count -le 4) {
    $out.Add("No recognized diagnostic events were found.")
    $out.Add("The app may not emit these messages at the current log level.")
}

$reportPath = Join-Path (Get-Location) "mc210-download-diagnostics.txt"
$out | Set-Content -LiteralPath $reportPath -Encoding ASCII

Write-Host ""
Write-Host "Sanitized report created:"
Write-Host $reportPath
Write-Host ""
Get-Content -LiteralPath $reportPath
