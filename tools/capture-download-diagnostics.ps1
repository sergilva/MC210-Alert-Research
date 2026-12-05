# Captura segura de diagnóstico do download MERCUSYS
# Requer ADB e um Pixel ligado por USB com depuração USB autorizada.
# Não guarda linhas brutas do logcat: só emite estados e códigos não secretos.

$ErrorActionPreference = "Stop"
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
if (-not (Test-Path $adb)) {
    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($cmd) { $adb = $cmd.Source }
}
if (-not (Test-Path $adb)) {
    throw "ADB não encontrado. Instala/indica o Android SDK Platform-Tools."
}

& $adb devices
if ($LASTEXITCODE -ne 0) { throw "Falha ao executar adb devices." }

Write-Host ""
Write-Host "1. A limpar o logcat."
& $adb logcat -c
if ($LASTEXITCODE -ne 0) { throw "Não foi possível limpar o logcat." }

Write-Host ""
Write-Host "2. Abre a MERCUSYS e efectua UM download Playback da MC210 por dados móveis."
Write-Host "3. Depois de o download terminar (ou falhar), regressa aqui e prime ENTER."
[void](Read-Host)

$raw = & $adb logcat -d -v time
if ($LASTEXITCODE -ne 0) { throw "Falha ao ler logcat." }

$out = New-Object System.Collections.Generic.List[string]
$out.Add("MC210 Alert - diagnóstico sanitizado de download")
$out.Add("Data local: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')")
$out.Add("Nota: não foram guardadas linhas brutas nem credenciais.")
$out.Add("")

foreach ($line in $raw) {
    # Estas mensagens incluem NatBean/endereços; guardar apenas o resultado,
    # nunca a linha original nem os detalhes do endpoint.
    if ($line -match '(?i)Video Download P2P creates successfully') { $out.Add("Gestor de ligação: P2P estabelecido."); continue }
    if ($line -match '(?i)Video Download Relay creates successfully') { $out.Add("Gestor de ligação: Relay estabelecido."); continue }
    if ($line -match '(?i)Video Download P2P creates failed') { $out.Add("Gestor de ligação: tentativa P2P falhou."); continue }
    if ($line -match '(?i)Video Download Relay creates failed') { $out.Add("Gestor de ligação: tentativa Relay falhou."); continue }

    # Não mostrar linhas que possam conter credenciais, tokens, nonces, chaves,
    # respostas Digest, endereços de rede ou identificadores de dispositivo.
    if ($line -match '(?i)password|passwd|authorization|www-authenticate|digest:|x-token|token=|nonce|salt|aes.?key|aes.?iv|hmac|psk|mac[:=]|device.?id|natbean|https?://|\b\d{1,3}(?:\.\d{1,3}){3}\b') {
        # Algumas linhas contêm um estado útil e também dados secretos; extrair
        # apenas os campos numéricos/booleanos conhecidos.
        if ($line -match '(?i)code\s+(\d+)\s+contype\s+(\d+)\s+isUseLAT:\s*(true|false)\s+isEncryptV3:\s*(true|false)') {
            $out.Add("Resposta stream: HTTP=$($Matches[1]); connectionType=$($Matches[2]); LAT=$($Matches[3]); EncryptV3=$($Matches[4])")
        }
        continue
    }

    if ($line -match '(?i)Video Download P2P creates successfully') { $out.Add("Gestor de ligação: P2P estabelecido."); continue }
    if ($line -match '(?i)Video Download Relay creates successfully') { $out.Add("Gestor de ligação: Relay estabelecido."); continue }
    if ($line -match '(?i)Video Download P2P creates failed') { $out.Add("Gestor de ligação: tentativa P2P falhou."); continue }
    if ($line -match '(?i)Video Download Relay creates failed') { $out.Add("Gestor de ligação: tentativa Relay falhou."); continue }

    if ($line -match '(?i)code\s+(\d+)\s+contype\s+(\d+)\s+isUseLAT:\s*(true|false)\s+isEncryptV3:\s*(true|false)') {
        $out.Add("Resposta stream: HTTP=$($Matches[1]); connectionType=$($Matches[2]); LAT=$($Matches[3]); EncryptV3=$($Matches[4])")
        continue
    }
    if ($line -match '(?i)Video Download Stream.*(success|failed|error)|Video Download Stream.*(成功|失败|异常)') {
        if ($line -match '(?i)(success|成功)') { $out.Add("Video stream: ligação estabelecida.") }
        elseif ($line -match '(?i)(failed|失败)') { $out.Add("Video stream: ligação falhou.") }
        else { $out.Add("Video stream: ocorreu uma excepção.") }
        continue
    }
    if ($line -match '(?i)VideoDataFetch.*(failed|finish|start)') {
        if ($line -match '(?i)failed') { $out.Add("Recepção de vídeo: erro.") }
        elseif ($line -match '(?i)finish') { $out.Add("Recepção de vídeo: terminou.") }
        else { $out.Add("Recepção de vídeo: iniciada.") }
        continue
    }
    if ($line -match '(?i)stream_status.*finished') { $out.Add("Estado do stream: finished."); continue }
}

if ($out.Count -le 4) {
    $out.Add("Não foram encontrados eventos de diagnóstico reconhecíveis.")
    $out.Add("Possível causa: a versão instalada não emite estes logs no nível activo.")
}
$path = Join-Path (Get-Location) "mc210-download-diagnostics.txt"
$out | Set-Content -Path $path -Encoding UTF8
Write-Host ""
Write-Host "Relatório sanitizado criado: $path"
Write-Host ""
Get-Content $path
