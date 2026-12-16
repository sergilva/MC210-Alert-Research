# MC210 Alert 0.8.0 — ponte de automatização do download oficial

Data: 2026-12-16  
Branch: `feature/automatic-download-reconstruction-0.8.0`

## Objectivo

A 0.8.0 deixa de tentar reconstruir o transporte autenticado da MERCUSYS. A aplicação reutiliza a acção original da notificação para abrir a reprodução oficial e, apenas no leitor de gravações de eventos, acciona o controlo de download existente na interface da MERCUSYS. A transferência continua a ser executada pelo próprio processo oficial.

## Evidência do APK MERCUSYS 2.4.931

O workflow `MC210 official download UI resource audit`, run [49825989966](https://github.com/sergilva/MC210-Alert-Research/actions/runs/49825989966), concluiu com sucesso e confirmou:

- `fragment_face_tracking_video_player.xml` inclui `layout_tracking_playback_toolbar_bottom.xml`.
- Esse toolbar contém o controlo `@id/tool_clip`, apresentado com `@drawable/ic_download_arrow`.
- O leitor contém também os IDs `record_duration` e `record_length`, que permitem distinguir o leitor de eventos de outros ecrãs.
- O percurso de código previamente analisado associa a acção de download do leitor `PlaybackHubFaceTrackingActivity` a `PlayBackClipViewModel.y2(SnapshotBean, deviceId)`, que constrói o `DownloadBean` e invoca `VideoDownloadManager.h(DownloadBean)`.

O botão é, portanto, um ponto de entrada real do fluxo oficial; não é uma Activity pública nem uma API externa.

## Implementação

- `MercusysNotificationListener` reutiliza o `contentIntent` original da notificação e só tenta iniciar a automatização quando o serviço de Acessibilidade está explicitamente activado.
- `MercusysDownloadAutomation` regista o evento pendente, evita duplicações motion/person com o mesmo timestamp e envia o `PendingIntent` original. Em Android 14+, fornece o modo de background activity launch do lado do remetente.
- `MercusysDownloadAutomationService` está limitado no XML ao pacote `com.mercusys.halo`. Procura em simultâneo `tool_clip`, `toolbar_in_bottom` e os marcadores `record_duration` ou `record_length`; não clica no controlo homónimo de outras páginas.
- A janela de correlação da interface expira após 120 segundos.
- Mantém-se o importador de media já existente: quando a MERCUSYS publicar o MP4 em `DCIM/Halo`, este será copiado para `DCIM/MC210`.

Não são lidas credenciais, tokens, cookies, chaves ou ficheiros privados da MERCUSYS. Não existe implementação independente de Digest, AES/HKDF, HMAC, P2P ou Relay nesta versão.

## Build verificado

- GitHub Actions run [49827432474](https://github.com/sergilva/MC210-Alert-Research/actions/runs/49827432474): conclusão `success`.
- APK de depuração: artifact `17015705024`.
- APK assinado: artifact `17015115988`.
- SHA-256 do APK assinado extraído: `b6eaf88591522dd2efec2d38d80781c0f3cc091ab33b2f1a6a203ea8020dbafc`.
- SHA-256 do certificado de assinatura: `62f24cae9101794c44c5aebce8d9da5de0c720b1f39ca349312f35bd9c6e529e`. O certificado foi comparado com o APK assinado 0.7.0 e é exactamente igual; a actualização sobre a instalação assinada anterior é compatível.
- `classes.dex` do APK assinado contém a implementação `MercusysDownloadAutomation`, `MercusysDownloadAutomationService` e os IDs do leitor utilizados na selecção do controlo.

## Limites que carecem de validação no Pixel

Esta é uma ponte baseada na interface oficial, não uma API suportada pela MERCUSYS. O Android pode bloquear a abertura da Activity a partir de segundo plano. Em Android 15+ o criador de um `PendingIntent` também tem de delegar privilégios de background launch para que estes possam ser usados; a MC210 Alert não controla a forma como a MERCUSYS criou o token. A interface de Acessibilidade não ultrapassa o ecrã de bloqueio seguro e necessita de uma janela da MERCUSYS acessível.

Consequentemente, a compilação não prova por si só que o download arrancará com o Pixel bloqueado ou com o ecrã desligado. O teste funcional tem de confirmar no dispositivo: (1) abertura automática da gravação, (2) clique em `tool_clip`, (3) início do download oficial, (4) criação do MP4 em `DCIM/Halo`, (5) cópia para `DCIM/MC210`.

## Configuração/teste

1. Instalar o APK 0.8.0 assinado.
2. Conceder acesso às notificações e activar a autorização de Acessibilidade da MC210 Alert.
3. Conceder `READ_MEDIA_VIDEO` para a importação final.
4. Com o Pixel desbloqueado, provocar uma detecção e observar se a MERCUSYS abre a reprodução e se o leitor acciona o download.
5. Confirmar o MP4 em `DCIM/Halo` e o resultado em `DCIM/MC210`.

Para diagnóstico: `adb logcat -s MC210AutoDownload MC210AlertPoC`.

## Estado

Código compilado e APK 0.8.0 assinado produzido. A funcionalidade de ponta-a-ponta ainda não está validada no Pixel. A versão 0.6.0 e a branch 0.7.0 não foram alteradas.
