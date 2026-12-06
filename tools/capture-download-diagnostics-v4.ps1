# MC210 Alert - sanitized diagnostics v4
# Windows PowerShell 5.1; ADB at C:\adb\adb.exe
# Filters to the MERCUSYS app PID. This is not packet capture.

$ErrorActionPreference = "Stop"
$adb = "C:\adb\adb.exe"
if (-not (Test-Path -LiteralPath $adb)) { throw "ADB nao encontrado." }

$devices = @(& $adb devices 2>$null)
$authorized = @($devices | Where-Object { $_ -match "^\s*\S+\s+device\s*$" })
if ($authorized.Count -ne 1) { throw "Esperado exactamente um dispositivo autorizado." }

$pidText = (& $adb shell pidof com.mercusys.halo 2>$null | Out-String).Trim()
if ($LASTEXITCODE -ne 0 -or $pidText -notmatch '^\d+$') { throw "PID da app MERCUSYS nao encontrado. Abre a app." }
$appPid = [int]$pidText

Write-Host "ADB: OK; app MERCUSYS activa (PID ocultado)."
Write-Host "A limpar o buffer logcat..."
& $adb logcat -c 2>$null
if ($LASTEXITCODE -ne 0) { throw "Falha ao limpar logcat." }

Write-Host ""
Write-Host "Inicia UMA descarga Playback da MC210 atraves de dados moveis."
Write-Host "Quando terminar, regressa aqui e prime ENTER."
[void](Read-Host "A aguardar")

Write-Host "A recolher apenas registos do processo MERCUSYS..."
$raw = @(& $adb logcat --pid=$appPid -d -v brief 2>$null)
if ($LASTEXITCODE -ne 0) { throw "Filtro por PID nao suportado; nenhum relatorio criado." }

$patterns = [ordered]@{
  DOWNLOAD = '(?i)\b(download|record.?download|playback.?clip)\b'
  STREAM = '(?i)\b(stream|video.?data|demux|mpeg|mp2t)\b'
  CONNECTIVITY = '(?i)\b(p2p|relay|upnp|nat.?type)\b'
  SECURITY = '(?i)\b(digest|key.?exchange|encrypt|decrypt|hmac|cipher|tls|ssl)\b'
  SESSION = '(?i)\b(session.?id|session.?start|session.?stop|stream.?status)\b'
}
$counts = @{}
foreach ($k in $patterns.Keys) { $counts[$k] = 0 }
$headers = @{}
$headerNames = @('X-Key-Exchange','X-If-Encrypt','X-Data-Hmac','X-Nonce','X-Data-Sequence','X-Data-Received','X-Data-PTS','X-Session-Id','X-Data-Window-Size')
foreach ($h in $headerNames) { $headers[$h] = $false }
$terms = @('P2P','RELAY','UPNP','LOCAL','TCP','TLS','PSK','QUIC','HTTP/3')
$foundTerms = @{}
foreach ($t in $terms) { $foundTerms[$t] = $false }
$http = @{}
foreach ($c in @(200,206,400,401,403,404,408,429,500,502,503,504)) { $http[[string]$c] = 0 }
$finished = 0
$errors = 0

foreach ($line in $raw) {
  foreach ($k in $patterns.Keys) { if ($line -match $patterns[$k]) { $counts[$k]++ } }
  foreach ($h in $headerNames) { if ($line.IndexOf($h,[StringComparison]::OrdinalIgnoreCase) -ge 0) { $headers[$h] = $true } }
  foreach ($t in $terms) { if ($line -match ('(?i)' + [regex]::Escape($t))) { $foundTerms[$t] = $true } }
  if ($line -match '(?i)\bHTTP/\d(?:\.\d)?\s+(200|206|400|401|403|404|408|429|500|502|503|504)\b') { $http[[string]$Matches[1]]++ }
  if ($line -match '(?i)\b(finished|download.?complete|completed successfully)\b') { $finished++ }
  if ($line -match '(?i)\b(failed|failure|timeout|exception|error)\b') { $errors++ }
}

$r = New-Object System.Collections.Generic.List[string]
$r.Add('MC210 Alert - relatorio sanitizado v4 (processo MERCUSYS)')
$r.Add("Data local: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')")
$r.Add("Registos analisados: $($raw.Count)")
$r.Add('')
$r.Add('Categorias:')
foreach ($k in $patterns.Keys) { $r.Add("  ${k}: $($counts[$k])") }
$r.Add('')
$r.Add('Presenca textual de cabecalhos (valores nunca recolhidos):')
foreach ($h in $headerNames) { $s = if ($headers[$h]) { 'OBSERVADO' } else { 'NAO OBSERVADO' }; $r.Add("  ${h}: $s") }
$r.Add('')
$r.Add('Termos encontrados (nao provam negociacao ou via efectiva):')
foreach ($t in $terms) { $s = if ($foundTerms[$t]) { 'OBSERVADO' } else { 'NAO OBSERVADO' }; $r.Add("  ${t}: $s") }
$r.Add('')
$r.Add('Codigos HTTP explicitamente registados:')
$any = $false
foreach ($c in $http.Keys) { if ($http[$c] -gt 0) { $r.Add("  ${c}: $($http[$c])"); $any = $true } }
if (-not $any) { $r.Add('  Nenhum observado.') }
$r.Add('')
$r.Add("Indicadores genericos de conclusao: $finished")
$r.Add("Indicadores genericos de erro: $errors")
$r.Add('')
$r.Add('LIMITES:')
$r.Add('- Apenas mensagens do PID principal; processos auxiliares podem ficar de fora.')
$r.Add('- Logcat nao e captura de pacotes nem inspecciona directamente sockets.')
$r.Add('- Indicadores textuais nao provam negociacao de transporte ou cabecalhos.')
$r.Add('- Ausencia significa apenas nao observado nos registos filtrados.')
$r.Add('- Mensagens originais, identificadores e valores nao foram guardados.')

$outPath = Join-Path (Get-Location) 'mc210-download-diagnostics-v4.txt'
$r | Set-Content -LiteralPath $outPath -Encoding ASCII
Write-Host ''
Write-Host "Relatorio sanitizado criado: $outPath"
Write-Host 'Nenhuma mensagem original foi escrita.'
Get-Content -LiteralPath $outPath
