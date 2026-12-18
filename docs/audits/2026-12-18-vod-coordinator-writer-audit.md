# MC210 — resultados da auditoria VOD coordinator/writer (18-12-2026)

## Execução
- Workflow: `.github/workflows/mc210-vod-coordinator-writer-audit.yml`
- Run principal: `50390289224`, success.
- Reexecução após primeira revisão do workflow: `50390329647`, success.
- Artefacto analisado: `mc210-vod-coordinator-writer-audit`, ID `17267569794`.
- SHA-256 do ZIP: `1d4ea06b13b1e31393092a8e8d1597159342e30e80deba191cdb34d82655bd0e`.
- O relatório contém 487 métodos seleccionados; a selecção inclui chamadas genéricas de I/O, pelo que a ocorrência de FileOutputStream/MediaStore não equivale a escrita de vídeo.
- Análise estática do APKM MERCUSYS 2.4.931; não foi feito pedido à câmara nem à cloud.

## Coordenador de relay: entrada ainda por fechar
- `Lga1/a.a(model, string, int, boolean)` instancia `Lha1/f0` quando o argumento inteiro de tipo de cliente é 1. Este argumento não é o streamType.
- Os métodos `Lga1/c.c(...)` e `Lga1/c.d(...)` chamam `Lga1/a.a(...)`; o primeiro passa literalmente 2 como tipo de cliente, pelo que não selecciona `Lha1/f0`. O segundo encaminha um parâmetro recebido pelo chamador, cujo valor efectivo ainda não foi provado.
- `Lha1/f0.p(device, streamType, resolution)` encaminha o streamType para a configuração de ligação. O único chamador directo observado no artefacto é o bridge sintético `Lha1/r.accept`, que chama `Lha1/f0.P`; o bridge delega numa função Kotlin guardada, pelo que é necessário seguir a origem dessa lambda e o caller de `Lga1/c.d`.
- `Lha1/f0.g0()` tem ramos distintos para PLAYBACK, DOWNLOAD e DOWNLOAD_VOD. O ramo DOWNLOAD_VOD não usa os metadados de playback (vodTime/eventType/faceIds/trajStartTime/playType).
- `CameraRelayHelper.buildHttpRequestParamV2` reconhece DOWNLOAD_VOD e constrói o RequestUrlParam do tipo video.

## Writers encontrados: distinguir vídeo de imagens e outros dados
- A busca global encontra muitas utilizações de FileOutputStream, RandomAccessFile e MediaStore que pertencem a bibliotecas, persistência de preferências, thumbnails, imagens, logs ou dados de teste. Não se pode classificá-las como writers de vídeo.
- As referências MediaMuxer encontradas no DEX não foram ligadas, nesta execução, a uma implementação MediaCollector nem ao fluxo DOWNLOAD_VOD.
- `Lcom/tplink/camera/tmp/viewmodel/download/a.q(...)` e `s(...)` apenas geram nomes `Growth_Records_<timestamp>.mp4` e `Moments_<timestamp>.mp4`. São nomes para exportação de clips de momentos/crescimento; não constituem prova de gravação do VOD de segurança.
- `VideoPlayerFragment.Je()` é um downloader concreto de CloudVideo: lê `CloudVideoV2`, a primeira `PartCloudVideoSecure`, M3U8, URI e chave de descodificação; instancia `Lhy0/b` e inicia a tarefa de download HLS com nome derivado de EventLocalTime e extensão MP4. Esta é uma cadeia real de exportação CloudVideo/HLS, distinta da cadeia P2P/relay DOWNLOAD_VOD.
- A cadeia HLS só é aplicável se a gravação da MC210 estiver efectivamente disponível como CloudVideo e o bootstrap CloudVideo conseguir resolver/obter os endpoints. O teste DNS do utilizador mostrou que os hostnames CloudVideo investigados não resolvem na rede actual; não se deve assumir que a via HLS funcione neste cenário.

## MediaCollector e playback SD/CVR
- O inventário anterior encontrou apenas um collector de reprodução concreto (`Lp20/a`) e um adaptador-base (`Lmw/f`); o collector de reprodução entrega blocos à camada de renderização, não a um writer persistente.
- Os callers de `TPStreamingContext.setMediaCollector` nas classes CVR instalam esse collector de renderização. Não há evidência que os ligue a DOWNLOAD_VOD.
- A UI SD playback e o mecanismo de exportação SD ainda não foram ligados a este coordenador.

## Conclusão
Existem duas arquitecturas separadas que não devem ser misturadas:
1. CloudVideo/HLS: a app contém um downloader real que descodifica/compõe segmentos HLS e gera MP4.
2. P2P/relay VOD: a app contém um streamType DOWNLOAD_VOD e um coordenador que prepara a ligação; ainda não foi identificado o chamador efectivo, collector de download ou writer associado.

A existência de nomes MP4 ou de classes que escrevem ficheiros não fecha a cadeia P2P/SD. Não foi demonstrado download integral automático de gravações SD da MC210.

## Próxima auditoria
1. Seguir os callsites de `Lga1/c.d(...)` e descobrir o valor de tipo de cliente e a origem da lambda `Lha1/r`.
2. Procurar os chamadores de `Lha1/f0.P`, `Lha1/f0.p` e todos os caminhos que atribuem o valor enum DOWNLOAD_VOD.
3. Identificar os métodos da UI SD playback que iniciam exportação/transferência e correlacioná-los com `setDownloadPlayback`, `getPlaybackInfo` e o relay coordinator.
4. Encontrar o consumidor dos blocos de `MediaData` no fluxo DOWNLOAD_VOD e qualquer writer ou muxer ligado a esse consumidor.
5. Manter a baseline MC210 Alert 0.6.0 e os fluxos de autenticação/notificações intactos.
