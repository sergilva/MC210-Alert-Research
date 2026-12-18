

## 12.91 — análise do callgraph de exportação de clips SD (18-12-2026)

### Execução e artefacto
- Workflow `mc210-sd-clip-export-callgraph-audit.yml`, run `50399850926`: **success**; job `155499186178`, todos os passos concluídos.
- Commit analisado: `3e3efb07bccc0ec4dbf41db266291939b3b1c130`.
- Artefacto ID `17272493044`, `mc210-sd-clip-export-callgraph-audit.zip`; SHA-256 `ddc78ab70a1e930b360db3a8b93471838ac3e5b5d5184bb2f258745fc7f6bf70`.
- 17 DEX e 819.073 métodos analisados; 293 classes exactas, 4.514 métodos exactos, 11.327 métodos seleccionados e 11.754 callsites.
- Artefacto descarregado e extraído. Ficheiros principais: `clip-audit.txt`, `clip-exact-classes.json`, `clip-selected-methods.json`, `clip-callsites.json` e `clip-summary.json`.

### Ramo UI `tool_clip`
- Em `SdPlaybackPlayerBabyCamFragment.Jf(View)`, o botão `tool_clip` chama `PlayBackControlViewModel.h8()`.
- Depois verifica `com.tplink.libtapocameraapi.utils.h.N(deviceId, selectedEvents)`. Se a validação passa, chama `SdPlaybackPlayerBabyCamFragment.Fg()`; caso contrário, apresenta `play_back_download_video_only_local`.
- Isto confirma uma condição de elegibilidade/localidade antes de abrir o fluxo de clip. A auditoria ainda não extraiu o corpo da função utilitária `h.N(...)`, pelo que não se deve afirmar que a condição seja exclusivamente Wi-Fi/LAN ou que determine por si só o transporte.
- `PlayBackControlViewModel.h8()` consulta estado/contexto do dispositivo e executa verificações assíncronas através de `TPIoTClientManager`; não chama directamente `VodMediaAPI.startRecord/stopRecord`, `SetDownloadPlayback` nem um writer de ficheiro.
- `SdPlaybackPlayerBabyCamFragment.Fg()` prepara uma cadeia Rx assíncrona, mas as lambdas/callbacks concretas (`z7`, `a8`, `b8`) não foram exportadas pelo filtro desta execução. Assim, ainda não está fechado o que a acção apresenta nem a chamada subsequente.

### ViewModel de reprodução de clips
- Foi identificada a classe `PlaybackClipPlayViewModel`, distinta de `PlaybackVodViewModel`.
- A classe contém callbacks de reprodução VOD e callbacks de gravação (`recordStart`, `recordProgress`, `recordStop`, `recordSuccess`, `recordFailed`), bem como chamadas de playback através de `VodMediaAPI.startVodStreamDisplay(...)`.
- O método `b2()` constrói um `SnapshotBean` com intervalo temporal, identificador de utilizador e identificador do player/dispositivo, e chama `z2(SnapshotBean)`.
- `z2()` valida se o dispositivo é elegível para clip local, impõe um limite de 10 itens já existentes e prepara um objecto `iy0/a` com metadados do clip, duração e parâmetros de câmara. Depois chama `wn/s.h(iy0/a)`; em caso de aceitação, publica a mensagem `play_back_clip_start_download`.
- Esta é a pista mais concreta desta execução: existe um serviço/helper próprio de download de clips, separado do writer MP4 manual do playback. Contudo, o corpo de `wn/s.h(...)`, a implementação de `iy0/a` e o destino final dos bytes não foram exportados; a mensagem de início não prova que o download tenha terminado nem identifica o transporte.
- O método `onSnapshotComplete(...)` é um callback de captura de imagem e não deve ser confundido com a exportação do clip de vídeo.

### Relação com Linkie VideoOnDemand e DOWNLOAD_VOD
- O APK contém a implementação Linkie `VideoOnDemandCameraImpl.setDownloadPlayback(...)`, que envia o comando `set_download_playback` com `user_id`, `player_id` e `start_time` para a câmara.
- O APK também contém `getPlaybackInfo` e os respectivos DTOs de estado/capacidade SD.
- Porém, nos callsites exportados nesta execução, não foi encontrado um chamador da aplicação para `setDownloadPlayback` nem uma ligação demonstrada entre o ramo `tool_clip` e `STREAM_TYPE_DOWNLOAD_VOD`. A existência da implementação Linkie não prova que seja usada pelo botão.
- O callgraph anterior de `DOWNLOAD_VOD` continua sem caller efectivo identificado e sem MediaCollector/writer associado a esse tipo de stream. Não ligar artificialmente essa via ao helper `wn/s`.

### Conclusão
- **Confirmado:** o botão `tool_clip` é independente da gravação manual `tool_video`; passa por validações próprias e existe um `PlaybackClipPlayViewModel` com um helper de download de clips (`wn/s.h`).
- **Confirmado:** o pedido de clip é preparado com metadados temporais e parâmetros do dispositivo; há controlo de limite de 10 itens.
- **Não confirmado:** implementação do helper, origem dos bytes, transporte (HTTP/P2P/relay), utilização de `SetDownloadPlayback` ou `DOWNLOAD_VOD`, formato e destino do ficheiro, callback final e possibilidade de executar remotamente sem playback.
- **Não demonstrado:** download automático após FCM ou exportação integral de uma gravação MC210 sem intervenção.

### Próxima auditoria focada
1. Exportar integralmente `wn/s`, `iy0/a`, respectivas interfaces/superclasses e todas as classes que implementam os seus contratos.
2. Extrair os corpos das lambdas `z7`, `a8`, `b8` e dos callbacks criados por `PlayBackControlViewModel.h8()`.
3. Seguir `wn/s.h(iy0/a)` até ao pedido de rede/câmara, recepção de dados, writer e callback de conclusão.
4. Extrair `com.tplink.libtapocameraapi.utils.h.N(...)` para determinar exactamente a condição local/remota.
5. Procurar os callers reais de `setDownloadPlayback` e o valor de stream type entregue à factory do coordenador `Lha1/f0`; só associar essas vias ao clip se o grafo demonstrar a ligação.

Análise estática apenas: nenhum pedido foi enviado à câmara/cloud e nenhum comando mutável foi executado. Não houve alterações ao APK/app nem à baseline funcional MC210 Alert 0.6.0; autenticação e FCM permanecem intactos.
