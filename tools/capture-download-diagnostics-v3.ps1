# MC210 Alert - sanitized diagnostics v3
# Windows PowerShell 5.1; ADB at C:\adb\adb.exe
#
# IMPORTANT:
# - Raw logcat output is held only in this process memory.
# - No raw log line, message, tag, IP, host, device ID, session ID, credential,
#   token, cookie, key, MAC address, or payload is written to disk or displayed.
# - This is log inspection, NOT packet capture. It cannot see socket traffic or
#   HTTP headers unless the MERCUSYS app itself writes corresponding indicators
#   to Android logs.

$ErrorActionPreference = "Stop"
$adb = "C:\adb\adb.exe"

if (-not (Test-Path -LiteralPath $adb)) {
    throw "ADB nao encontrado em C:\adb\adb.exe."
}

# Check that exactly one authorized device is connected without displaying its ID.
$deviceLines = @(& $adb devices 2>$null)
if ($LASTEXITCODE -ne 0) { throw "Falha ao consultar dispositivos ADB." }
$authorized = @($deviceLines | Where-Object { $_ -match "^\s*\S+\s+device\s*$" })
if ($authorized.Count -ne 1) {
    throw "Esperado exactamente um dispositivo autorizado. Confirma adb devices antes de continuar."
}

Write-Host "Dispositivo ADB autorizado: OK"
Write-Host "A limpar apenas o buffer de registos Android (logcat)..."
& $adb logcat -c 2>$null
if ($LASTEXITCODE -ne 0) { throw "Nao foi possivel limpar o buffer logcat." }

Write-Host ""
Write-Host "No Pixel, confirma que o Wi-Fi continua desligado e os dados moveis activos."
Write-Host "Na app MERCUSYS, inicia UMA descarga de Playback da MC210."
Write-Host "Espera que a descarga termine e regressa aqui."
[void](Read-Host "Quando terminar, prime ENTER")

Write-Host "A recolher registos para analise local e sanitizada..."
$rawLines = @(& $adb logcat -d -v brief 2>$null)
if ($LASTEXITCODE -ne 0) { throw "Falha ao ler logcat." }

# Only aggregate fixed, non-sensitive indicators. Never retain or emit source lines.
$patterns = [ordered]@{
    "DOWNLOAD"      = "(?i)\b(download|record.?download|playback.?clip)\b"
    "STREAM"        = "(?i)\b(stream|video.?data|demux|mpeg|mp2t)\b"
    "CONNECTIVITY"  = "(?i)\b(p2p|relay|upnp|nat.?type)\b"
    "SECURITY"      = "(?i)\b(digest|key.?exchange|encrypt|decrypt|hmac|cipher|tls|ssl)\b"
    "SESSION"       = "(?i)\b(session.?id|session.?start|session.?stop|stream.?status)\b"
    "MERCUSYS_APP"  = "(?i)\b(mercusys|tp.?link)\b"
}
$categoryCounts = @{}
foreach ($name in $patterns.Keys) { $categoryCounts[$name] = 0 }

foreach ($line in $rawLines) {
    foreach ($name in $patterns.Keys) {
        if ($line -match $patterns[$name]) { $categoryCounts[$name]++ }
    }
}

# Presence only: header values are deliberately never extracted.
$headerNames = @(
    "X-Key-Exchange",
    "X-If-Encrypt",
    "X-Data-Hmac",
    "X-Nonce",
    "X-Data-Sequence",
    "X-Data-Received",
    "X-Data-PTS",
    "X-Session-Id",
    "X-Data-Window-Size"
)
$headerPresence = @{}
foreach ($header in $headerNames) { $headerPresence[$header] = $false }

# Connection/protocol words are weak log indicators, not proof of the selected path.
$connectionTerms = @("P2P", "RELAY", "UPNP", "LOCAL")
$connectionPresence = @{}
foreach ($term in $connectionTerms) { $connectionPresence[$term] = $false }
$protocolTerms = @("TCP", "TLS", "PSK", "QUIC", "HTTP/3")
$protocolPresence = @{}
foreach ($term in $protocolTerms) { $protocolPresence[$term] = $false }

$httpCounts = @{}
foreach ($code in @(200, 206, 400, 401, 403, 404, 408, 429, 500, 502, 503, 504)) {
    $httpCounts[[string]$code] = 0
}
$finishedCount = 0
$errorCount = 0
$lineCount = $rawLines.Count

foreach ($line in $rawLines) {
    foreach ($header in $headerNames) {
        if ($line.IndexOf($header, [StringComparison]::OrdinalIgnoreCase) -ge 0) {
            $headerPresence[$header] = $true
        }
    }
    foreach ($term in $connectionTerms) {
        if ($line -match ("(?i)\b" + [regex]::Escape($term) + "\b")) {
            $connectionPresence[$term] = $true
        }
    }
    foreach ($term in $protocolTerms) {
        if ($line -match ("(?i)" + [regex]::Escape($term))) {
            $protocolPresence[$term] = $true
        }
    }
    if ($line -match "(?i)\bHTTP/\d(?:\.\d)?\s+(200|206|400|401|403|404|408|429|500|502|503|504)\b") {
        $code = [string]$Matches[1]
        $httpCounts[$code]++
    }
    if ($line -match "(?i)\b(finished|download.?complete|completed successfully)\b") { $finishedCount++ }
    if ($line -match "(?i)\b(failed|failure|timeout|exception|error)\b") { $errorCount++ }
}

$report = New-Object System.Collections.Generic.List[string]
$report.Add("MC210 Alert - relatorio sanitizado de diagnostico v3")
$report.Add("Data local da captura: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')")
$report.Add("Linhas de logcat analisadas: $lineCount")
$report.Add("")
$report.Add("Contagens por categoria (indicadores de log, nao eventos de rede comprovados):")
foreach ($name in $patterns.Keys) {
    $report.Add(("  {0}: {1}" -f $name, $categoryCounts[$name]))
}
$report.Add("")
$report.Add("Cabecalhos: apenas presenca textual observada nos logs; valores nunca recolhidos:")
foreach ($header in $headerNames) {
    $state = if ($headerPresence[$header]) { "OBSERVADO" } else { "NAO OBSERVADO" }
    $report.Add(("  {0}: {1}" -f $header, $state))
}
$report.Add("")
$report.Add("Termos de ligacao encontrados nos logs (nao confirmam a via efectivamente usada):")
foreach ($term in $connectionTerms) {
    $state = if ($connectionPresence[$term]) { "OBSERVADO" } else { "NAO OBSERVADO" }
    $report.Add(("  {0}: {1}" -f $term, $state))
}
$report.Add("")
$report.Add("Termos de transporte/protocolo encontrados nos logs (nao confirmam negociacao):")
foreach ($term in $protocolTerms) {
    $state = if ($protocolPresence[$term]) { "OBSERVADO" } else { "NAO OBSERVADO" }
    $report.Add(("  {0}: {1}" -f $term, $state))
}
$report.Add("")
$report.Add("Codigos HTTP explicitamente registados:")
$anyHttp = $false
foreach ($code in $httpCounts.Keys) {
    if ($httpCounts[$code] -gt 0) {
        $report.Add(("  {0}: {1}" -f $code, $httpCounts[$code]))
        $anyHttp = $true
    }
}
if (-not $anyHttp) { $report.Add("  Nenhum dos codigos seleccionados foi observado.") }
$report.Add("")
$report.Add("Indicadores de conclusao encontrados: $finishedCount")
$report.Add("Indicadores de erro encontrados: $errorCount")
$report.Add("")
$report.Add("LIMITES:")
$report.Add("- Logcat nao e captura de pacotes e nao inspecciona directamente sockets.")
$report.Add("- A ausencia de um indicador significa apenas que nao foi observado nos logs.")
$report.Add("- Nao foram guardadas mensagens originais, identificadores ou valores de cabecalhos.")

$reportPath = Join-Path (Get-Location) "mc210-download-diagnostics-v3.txt"
$report | Set-Content -LiteralPath $reportPath -Encoding ASCII
Write-Host ""
Write-Host "Relatorio sanitizado criado: $reportPath"
Write-Host "Nao foi escrito qualquer log bruto."
Write-Host ""
Get-Content -LiteralPath $reportPath
