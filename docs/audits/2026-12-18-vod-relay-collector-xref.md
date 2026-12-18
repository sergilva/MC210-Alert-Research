# MC210 Alert — auditoria relay/MediaCollector (18-12-2026)

## Execução
- Workflow: `.github/workflows/mc210-vod-relay-collector-xref.yml`
- Commit do workflow: `199c04db33846602862169763548522f3ada7e35`
- Run: `50388372488`; job: `155459411113`; conclusão: success.
- Artefacto: `mc210-vod-relay-collector-xref`, ID `17267466036`.
- SHA-256 do ZIP: `076a9f0a4fe0fc757e60113f418c6c1614fd3a6b1118d296516eda16a0d5e24a`.
- Análise estática do APKM MERCUSYS 2.4.931; nenhuma ligação à câmara ou pedido de rede foi efectuado.

## Inventário integral das implementações MediaCollector
A enumeração DEX encontrou duas classes que declaram implementar directamente `com.tplinkra.camera.network.MediaCollector`:

1. `Lmw/f`: classe-base/adaptador. O método `c(MediaData)` e o método `d(MediaStreamResponse)` são vazios; subclasses encaminham callbacks para o collector instalado no `TPStreamingContext`. Não é um writer.
2. `Lp20/a`: collector usado pela camada de reprodução/renderização. O método `c(MediaData)` chama `Lp20/t.M9(MediaData, boolean)`; os callbacks de estado chamam `T(...)` e `W(...)`. A classe mantém `TextureView`/superfície e inicia/termina reprodução. Não grava o stream em ficheiro.

Os adaptadores `Lmw/b`, `Lmw/e` e `Lmw/j` não declaram novamente a interface, mas encaminham os callbacks recebidos para o collector externo. Os caminhos de renovação Relay, P2P/STUN e UPnP reinstalam o adaptador no `TPStreamingContext`.

## Callers de setMediaCollector
Foram encontrados os seguintes grupos:
- `com.tplink.hellotp.features.device.camera.livestream`: reprodução live.
- `com.tplink.hellotp.features.device.detail.camera.cvr`: caminhos CVR/VOD.
- `Lmw/b`, `Lmw/e`, `Lmw/j`: wrappers/adaptadores de transporte.
- `TPStreamingContext.setMediaCollector`: apenas guarda a referência.

A classe `Lp20/a` é um collector de reprodução ligado à camada de UI; não há evidência nesta auditoria de que seja o collector de exportação/download.

## Relação com STREAM_TYPE_DOWNLOAD_VOD
- `CameraRelayHelper.buildHttpRequestParamV2(...)` reconhece `STREAM_TYPE_DOWNLOAD_VOD`, define o subtipo `video`, calcula o tipo de stream e transporta `customParams`/contexto relay.
- `Lha1/f0.g0()` contém um ramo explícito para `STREAM_TYPE_DOWNLOAD_VOD`, distinto de `STREAM_TYPE_PLAYBACK`. O ramo de PLAYBACK constrói `vodTime`, `eventType`, `faceIds`, `trajStartTime` e `playType`; estes metadados não são reutilizados pelo ramo DOWNLOAD_VOD.
- `Lga1/a.a(...)` instancia `Lha1/f0` quando o parâmetro de tipo de cliente é 1. Esse parâmetro escolhe o coordenador, não o streamType.
- `Lha1/f0.p(device, streamType, resolution)` é o ponto de entrada que recebe o tipo de stream e o encaminha para `ConnectionParam`. Nesta auditoria não foi encontrado um chamador externo de `f0.p` que prove que a aplicação passa `DOWNLOAD_VOD`.
- O inventário de `MediaCollector` não revelou uma implementação que grave os blocos recebidos em ficheiro, nem uma associação do collector de reprodução `Lp20/a` ao fluxo DOWNLOAD_VOD.

## Conclusão
A cadeia de transporte e entrega de blocos continua confirmada, mas esta auditoria fecha uma questão: as implementações MediaCollector encontradas são um adaptador e um collector de reprodução/renderização, não o writer persistente procurado. A existência de DOWNLOAD_VOD no coordenador e no builder de URL não demonstra que o fluxo da UI da MC210 o invoque.

Não foi demonstrado:
- quem passa DOWNLOAD_VOD a `Lha1/f0.p`;
- qual collector recebe os blocos nesse fluxo;
- como os blocos são persistidos ou convertidos para MP4;
- se o fluxo é o mecanismo de exportação de clips SD da MC210;
- download integral em dados móveis.

## Próxima auditoria
1. Seguir os métodos de `Lga1/e` que criam/invocam o contexto `Lha1/f0`, incluindo callbacks e bridges.
2. Procurar no DEX integral todos os callsites de `Lha1/f0.p` e todos os caminhos que atribuem `STREAM_TYPE_DOWNLOAD_VOD`, incluindo enumerações, factories e chamadas indirectas.
3. Identificar os callers de `TPStreamingContext.setMediaCollector` associados a DOWNLOAD_VOD e qualquer writer/MediaMuxer/ficheiro alcançável a partir desses callers.
4. Relacionar esse fluxo com os comandos SD/VideoOnDemand e a acção oficial de guardar/exportar.
5. Manter a baseline MC210 Alert 0.6.0 e o código de autenticação/notificações sem alterações.

