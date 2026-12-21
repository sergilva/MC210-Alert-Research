

## 12.92 — seguimento do gestor de downloads SD e interface de transporte (18-12-2026)

### Reanálise dos corpos já extraídos em 50399850926
- O método `Lwn/s.h(Liy0/a;)Z` não é apenas uma validação. Obtém um objecto `Lpc1/i0` através do método privado `j(Liy0/a;)`, verifica duplicados na colecção de downloads, associa LiveData/callbacks ao bean, guarda o `VideoInfo` no bean e chama a interface `Lpc1/j0.h(Lpc1/i0; Lpc1/a;)`.
- Depois de aceitar o pedido, regista o bean no mapa activo, publica um evento interno e chama `F(Liy0/a;)`, que persiste o `SnapshotBean` na base de dados GreenDAO.
- O método `Lwn/s.G(Context, SnapshotBean)` repõe um pedido pendente a partir da base de dados: reconstrói parâmetros, recupera `VideoInfo`, associa callbacks e volta a chamar `Lpc1/j0.h(...)`. Isto evidencia suporte de recuperação/reinício de downloads pendentes.
- O método `Lwn/s.u(Liy0/b;)` recebe resultados do gestor de transferência, trata o estado do pedido, calcula/associa o caminho final através de um helper privado `E(...)`, actualiza o bean, remove registos persistidos quando aplicável e publica o resultado para a UI. A implementação de `E(...)` e a origem exacta do ficheiro ainda carecem de extracção directa.
- `Liy0/a.onStart()` actualiza o estado observável do bean e consulta `VodMediaAPI.getVodDownloadConnectType(deviceId)`; regista a categoria de ligação usada. `Liy0/a.a(path,bytes)` assinala conclusão, actualiza o estado e envia o resultado ao callback. `Liy0/a.c(Exception)` assinala falha e notifica o callback. Estes métodos são callbacks/estado do download, não o transporte propriamente dito.
- A interface `Lpc1/j0` é, portanto, a fronteira imediata entre o gestor `VideoDownloadManager` e o motor que recebe `VideoInfo` + bean de download. O motor concreto ainda não foi identificado nesta análise.

### Auditoria do motor de transferência
- Workflow criado: `.github/workflows/mc210-sd-clip-download-engine-audit.yml`.
- Commit inicial: `ab6ba0b9daff8a0dd7aee6933f4885e680c8b8ce`; a primeira execução `50401109185` falhou por erro de sintaxe no resumo Python (parêntese em falta), depois da verificação do APKM e extracção dos 17 DEX. Não produziu artefacto.
- Correcção do workflow: commit `db1caa0c32ecd1ff2f5d51822c5a9d412d28afe3`; a execução corrigida `50401124481` estava **in_progress** na última consulta, na etapa de análise dos corpos DEX. Job `155503560425`.
- A auditoria recolhe a interface `Lpc1/j0`, todos os seus implementadores, classes que guardam referências a essa interface, implementadores de `Lpc1/a`, corpos completos de `Lwn/s`, `Liy0/a`, `Liy0/b`, `Lpc1/i0`, `Lpc1/j0` e classes de playback, além dos callsites para APIs de transporte e escrita de ficheiros.
- [Acompanhar a execução corrigida](https://github.com/sergilva/MC210-Alert-Research/actions/runs/50401124481).

### Estado provisório e próximos critérios
- **Confirmado por análise estática:** o pedido de clip é entregue a uma interface de motor de download; o gestor mantém estado, persistência e recuperação de pedidos; há callbacks de início, progresso/conclusão e erro.
- **Ainda não confirmado:** implementador concreto de `Lpc1/j0`, protocolo/endpoint, se usa SD/P2P/relay ou HTTP, formato dos bytes, writer e destino final do vídeo.
- Próximo passo: analisar implementadores e respectivas dependências, seguir a implementação de `Lpc1/j0.h(...)` até ao transporte e writer, e seguir o callback final até ao path/MediaStore. Só então decidir se o motor pode ser reutilizado de forma autónoma após FCM.
- Análise estática apenas; sem pedidos à câmara/cloud. Baseline 0.6.0, autenticação e FCM não foram alterados.


## 12.93 — identificação das implementações concretas do motor de clips (18-12-2026)

### Run 50401124481
- Workflow `mc210-sd-clip-download-engine-audit.yml`: **success**; job `155503560425`.
- Commit analisado: `db1caa0c32ecd1ff2f5d51822c5a9d412d28afe3`.
- Artefacto ID `17272148598`, `mc210-sd-clip-download-engine-audit.zip`; SHA-256 `808dc84b323dfbd78c4f8d1e64068bff74e6b47c02470680b5b6805f745b937e`.
- 17 DEX, 819.073 métodos analisados, 10 classes-alvo, 387 métodos integrais, 1.530 métodos seleccionados e 2.199 callsites.

### Factory do motor de transferência
- A única classe encontrada a implementar `Lpc1/j0` é `Lpc1/g0`.
- `Lwn/s` é o único utilizador de campo da interface `Lpc1/j0` e chama `Lpc1/j0.h(Lpc1/i0; Lpc1/a;)`.
- `Lpc1/g0.h()` instancia o motor concreto:
  - `Lpc1/j` se `WifiCameraParam.isDualShotCamera()` for falso e `h31/c.G(deviceId)` for verdadeiro;
  - caso contrário, `Lpc1/f0`.
- Ambos são registados num mapa por pedido e recebem o callback `Lpc1/a`. O gestor pode encaminhar alteração de estado, cancelar e libertar motores activos.
- Esta factory é evidência directa de duas implementações concretas do motor, mas a auditoria não exportou ainda todos os corpos de `Lpc1/f0` e `Lpc1/j`; só métodos seleccionados por tokens. A lógica efectiva de ligação/transferência não ficou fechada.

### Preparação interna das implementações
- Os construtores de `Lpc1/f0` e `Lpc1/j` criam `com.tplink.libtpdemux.tsdemux.b` e registam-se como listener/callback do demuxer.
- `Lpc1/f0` cria também um sink `Lwc1/b` (implementação `Lad1/b`) e configura callbacks de progresso/erro/início.
- Os callbacks internos `f0$a` e `j$a` encaminham início, progresso e falha para o callback `Lpc1/a`; os métodos `N/H` encaminham conclusão com caminho e duração.
- Isto sugere uma pipeline de descodificação/demux e gravação, mas não permite concluir que ambos os motores usem o mesmo writer nem que o caminho de `Lpc1/f0` seja o da câmara MC210 concreta.
- A auditoria seleccionada identificou métodos de estado/cancelamento e callbacks, mas não exportou os métodos que efectuam o pedido de ligação e consomem os bytes. Não confundir a presença do demuxer com prova de transporte ou de ficheiro final.

### Auditoria seguinte em execução
- Workflow criado: `.github/workflows/mc210-sd-clip-transfer-engine-audit.yml`.
- Commit do workflow: `ae7132ff56d4dfa4f4536b6c444e6b290bd96c8f`; commit de trigger: `220548773cbb141307fb81cc78758ea5ea68a987`.
- Run `50402113625`, job `155506972116`, terminou **success**.
- O novo workflow exporta todos os métodos de `Lpc1/f0`, `Lpc1/j`, interfaces/callbacks, implementadores dos contratos de media e classes de dependência directa com relevância para stream, demux, ficheiros e rede.
- [Acompanhar a execução 50402113625](https://github.com/sergilva/MC210-Alert-Research/actions/runs/50402113625).

### Conclusão e limites
- **Confirmado:** o gestor de downloads chega a uma factory concreta e escolhe um de dois motores; ambos inicializam um demuxer TS e callbacks de progresso/conclusão/erro.
- **Ainda não confirmado:** qual dos motores é escolhido pela MC210 Hall, como se obtém o URL/ligação, como chegam os bytes, se há P2P/relay ou HTTP, qual o writer final, path/URI de saída e formato integral.
- A auditoria seguinte fechou os corpos dos motores, confirmou a passagem dos blocos de media pelo demultiplexador e sink, e ligou o callback final ao gestor de downloads. Permanecem por fechar a implementação do broker de ligação e a origem exacta dos bytes.
- Análise estática apenas; sem pedidos à câmara/cloud. Baseline 0.6.0, autenticação e FCM permanecem inalterados.


## 12.94 — auditoria integral dos motores de transferência de clips SD (18-12-2026)

### Execução e artefacto
- Workflow: `.github/workflows/mc210-sd-clip-transfer-engine-audit.yml`.
- Run `50402113625`, job `155506972116`: **success**.
- Commit analisado: `ae7132ff56d4dfa4f4536b6c444e6b290bd96c8f`.
- Artefacto ID `17273600857`, `mc210-sd-clip-transfer-engine-audit.zip`.
- SHA-256 do artefacto: `f070a489fe060a668652c8d31a7cd9d2f84ce77a5f967ad5d42f35f9ba66d625`.
- O relatório analisou 17 DEX / 819.073 métodos, exportou 1.376 métodos integrais, 55 classes-alvo, 122 métodos de dependências directas e 3.719 callsites.

### Ligação entre o pedido SD e os motores concretos
- `Lwn/s.h(Liy0/a;)Z` constrói `Lpc1/i0` através de `Lwn/s.j(...)`, associa callbacks/estado ao bean de download e chama `Lpc1/j0.h(Lpc1/i0; Lpc1/a;)`.
- `Lpc1/g0` é o único implementador encontrado para `Lpc1/j0`. O método `h(...)` instancia:
  - `Lpc1/j` quando a câmara não é DualShot e o predicado `h31/c.G(deviceId)` é verdadeiro;
  - `Lpc1/f0` nos restantes casos.
- A factory regista motor e callback por pedido e encaminha a chamada para `Lpc1/w.b(callback)`.
- Assim, o ramo `tool_clip` chega efectivamente a um motor de transferência concreto. Não é o mecanismo `tool_video` de gravação manual do stream em reprodução.

### Recepção e processamento dos blocos de media
- Ambos os motores `Lpc1/f0` e `Lpc1/j` instanciam `com.tplink.libtpdemux.tsdemux.b` e registam-se como listener do demultiplexador TS.
- Em `Lpc1/f0`, o callback interno `f0$a.c(...)` encaminha blocos binários para a lógica do motor; `F/G` alimentam o demultiplexador através de `H([B,I)`. O callback de media resultante chega a `I(StreamMediaData)`.
- `Lpc1/f0.I(...)` encaminha vídeo e áudio AAC para o sink `Lad1/b.b(StreamMediaData)`. Para áudio Opus, descodifica os frames e encaminha os dados convertidos; também trata áudio G.711.
- `Lpc1/j` tem uma pipeline equivalente de demultiplexação, com encaminhamento por programa para sinks `Lad1/b`; os blocos de media são encaminhados através do seu callback de stream.
- O único implementador encontrado de `Lad1/b` no APK é `Lwc1/b`. A ligação entre o motor `f0` e esse sink é directa no construtor; o motor `j` mantém sinks associados aos programas de media.
- Isto confirma a cadeia interna de processamento de dados de media para o motor de exportação. Não identifica, por si só, o transporte de rede que fornece os bytes.

### Broker de ligação e lacuna de transporte
- `Lpc1/f0.b(Lpc1/a;)` chama `Lnc1/b.b().g(Lpc1/i0; Lpc1/h0;)` para iniciar/retomar a ligação com os parâmetros do pedido e callback.
- A implementação `Lnc1/b` não foi exportada nesta execução; surge como dependência invocada, mas os seus métodos não constam do conjunto de corpos integrais. Por isso, ainda não é possível afirmar se a transferência usa P2P, relay, HTTP ou uma combinação, nem qual a sequência de obtenção de URL/credenciais.
- A análise anterior identificou `STREAM_TYPE_DOWNLOAD_VOD` na camada P2P/relay, mas ainda não existe ligação demonstrada entre esse ramo e este motor `Lpc1/f0/Lpc1/j`. Não equiparar os dois apenas por ambos envolverem VOD.

### Callback final e destino
- `Lwn/s.u(Liy0/b;)` recebe o resultado do motor, obtém o caminho final calculado por `Lwn/s.E(...)`, actualiza o bean, remove o registo persistido quando aplicável e publica o resultado para a UI.
- A implementação de `Lwn/s.E(...)` contém a lógica de resolução do dispositivo/câmara e encaminha o resultado para helpers de gestão de ficheiros; o path final é transportado no objecto de resultado `Liy0/b`.
- Esta execução confirma que o motor entrega um resultado associado a um ficheiro/path e que o gestor de downloads o publica à UI. Não foi ainda demonstrado nesta auditoria que o ficheiro seja sempre MP4 integral, nem o destino físico definitivo após eventuais movimentos/renomeações.
- A pipeline `Lwc1/b`/ `Lzc1/e` já analisada anteriormente escreve MP4 em `getExternalFilesDir(null)/memory/tmp/` para gravação manual VOD. Não assumir que esse path é também o destino do clip SD: a associação concreta do sink ao ramo `tool_clip` e o caminho de finalização devem ser confirmados no seguimento.

### Conclusão e próximo passo
- **Confirmado por análise estática:** `tool_clip` → `Lwn/s.h` → `Lpc1/g0` → `Lpc1/f0` ou `Lpc1/j`; os motores recebem/processam blocos de media através de demultiplexação TS e sinks; o gestor recebe um resultado com path e notifica a UI.
- **Ainda por confirmar:** corpo do broker `Lnc1/b`, fonte e protocolo dos bytes, ramo de transporte seleccionado pela MC210, implementação exacta do sink/writer para o clip SD e path físico final.
- Próxima auditoria: exportar integralmente `Lnc1/b` e as suas dependências de ligação, seguir os callbacks `Lpc1/h0` até à origem dos blocos, e seguir `Lwc1/b`/sink até ao resultado `Liy0/b` e path final. Comparar a selecção de motor com o modelo MC210, sem expor identificadores da câmara.
- Análise estática apenas; não foram enviados pedidos à câmara/cloud. Baseline 0.6.0, autenticação e FCM permanecem inalterados.


## 12.95 — auditoria do broker de ligação dos clips SD (18-12-2026)

- Workflow `.github/workflows/mc210-sd-clip-connection-broker-audit.yml`.
- Run `50403222817`, job `155510748459`: **success**.
- Commit analisado: `3e39cc057c62dd7678db249f22e60620524e7d56`.
- Artefacto ID `17274370746`, `mc210-sd-clip-connection-broker-audit.zip`; SHA-256 `5972bdd099714f0cdec911a1c6f7a435f4f9958a913aef204241d38b1f52138c`.
- Resultado: 17 DEX / 819.073 métodos analisados, 67 classes-alvo, 1.407 métodos integrais, 30.752 callsites.
- `Lnc1/b` é um gestor de sessões por identificador de câmara. Mantém um mapa de sessões `Loc1/a`, cria-as sob sincronização e executa cada sessão num `ExecutorService` com thread pool; `g(Lpc1/i0,Lpc1/h0)` cria/reutiliza a sessão e encaminha os parâmetros/callback; `a(Lpc1/i0)` actualiza uma sessão; `e(String)` remove e termina uma sessão.
- `Lpc1/f0.b(Lpc1/a)` regista o callback do motor e, quando a ligação ainda não está activa, chama `Lnc1/b.g(pedido, callback)`. Assim, o motor de clip delega a fase de ligação numa sessão assíncrona.
- `Lpc1/f0` recebe blocos binários no callback `Lpc1/f0$a.c(int,[B,boolean,long)`, encaminha-os para o motor e alimenta o demultiplexador TS. Após demultiplexação, `I(StreamMediaData)` encaminha áudio/vídeo para o sink `Lad1/b`.
- O artefacto identifica `Loc1/a` como dependência directa de `Lnc1/b`, mas não exportou os seus corpos: o filtro de dependências seleccionou apenas cinco classes de media por palavras-chave e omitiu o broker concreto. Também não exportou o corpo de `Lnc1/a` (interface/callback de configuração).
- Consequentemente, esta execução **não identifica ainda** o protocolo de rede, a obtenção de URL/relay, nem a origem dos bytes. A referência anterior a `STREAM_TYPE_DOWNLOAD_VOD` continua sem ligação demonstrada a este motor.
- Próximo passo: extrair todos os métodos de `Loc1/a`, `Lnc1/a`, classes de callback e dependências directas de rede/transportes, seguindo a cadeia de `Callable.call()` até ao callback `Lpc1/h0` e à entrega dos blocos `byte[]`.
- Análise estática; sem pedidos à câmara/cloud. Baseline 0.6.0 e autenticação/FCM não foram alterados.


## 12.96 — sessão assíncrona de download SD e fronteira do broker de transferência (18-12-2026)

### Execução e artefacto
- Workflow: `.github/workflows/mc210-sd-clip-session-transport-audit.yml`.
- Run `50403701357`, job `155512378093`: **success**; todas as etapas concluídas.
- Commit analisado: `0e26138b6bd4f737749f605ec30612eb7376a195`.
- Artefacto ID `17272789771`, `mc210-sd-clip-session-transport-audit.zip`; SHA-256 `aa11fdc15b26fa11aa9c71d1f41d785aa0f77ed30b1aa14e33e229943f65460e`.
- Resultado: 17 DEX / 819.073 métodos analisados, 16 classes-alvo, 190 métodos integrais, 26 referências directas de sessão e 28.939 callsites.

### Ciclo da sessão e fila de clips
- `Lnc1/b` cria uma sessão `Loc1/a` por câmara e submete o respectivo `Callable` a um `ExecutorService`. A sessão mantém uma fila de pedidos `Loc1/b`, estado de cancelamento, contador de operações pendentes e callbacks `Lpc1/h0`.
- `Loc1/a.e()` é o ciclo de execução da sessão. Aguarda pedidos, selecciona o primeiro pedido activo e chama `Lcb1/t1.t1(...)` com os parâmetros da câmara, identificador do vídeo, parâmetros de stream, tempos, configuração de áudio e callback de sessão.
- Os métodos `Loc1/a.d(...)`, `a(...)` e `b(...)` representam, respectivamente, início, conclusão e falha do download; a conclusão/falha é encaminhada aos callbacks dos pedidos que correspondem ao identificador do vídeo. A sessão gere repetição/fila e termina quando deixa de haver trabalho.
- `Loc1/a.c(...,[B,...)` recebe blocos binários e encaminha-os para `Lpc1/h0.c(...,[B,...)` do pedido correspondente. Isto fecha a ligação entre a sessão de transporte e o callback do motor de clip que já tínhamos identificado em `Lpc1/f0`.
- O caminho de cancelamento remove pedidos da fila e acorda a thread de sessão; o encerramento cancela o `Future` e notifica os monitores. A gestão é assíncrona e por câmara.

### Nova fronteira por abrir
- A chamada de transferência efectiva está concentrada em `Lcb1/t1.t1(...)`. Esta auditoria não exportou os corpos integrais de `Lcb1/t1` nem dos seus chamadores/dependências de rede; por isso, **a origem dos bytes, protocolo, obtenção de URL/relay e credenciais continuam por identificar**.
- A presença de `byte[]` no callback confirma entrega de blocos ao motor, mas não permite concluir se são recebidos por P2P, relay, HTTP ou outro transporte, nem se correspondem ao ramo `STREAM_TYPE_DOWNLOAD_VOD`.
- O ficheiro final e o writer continuam a ser geridos a jusante pelo motor/demux e pelo gestor de downloads. Esta auditoria não prova formato/duração integral nem path final.

### Auditoria seguinte lançada
- Novo workflow: `.github/workflows/mc210-sd-clip-transfer-broker-audit.yml`.
- Commit de criação: `45231ab24d711aa6f80459dce1272bf66876bb01`.
- O workflow extrai todos os métodos de `Lcb1/t1`, todos os métodos que o invocam, dependências directas de transporte/media, classes internas e callsites de rede, relay, sockets, MQTT, callbacks e escrita de ficheiros.
- Aguardar a execução automática do push e seguir a cadeia até à origem dos bytes e ao writer.

### Conclusão e limites
- **Confirmado por análise estática:** o pedido `tool_clip` chega a uma sessão de download assíncrona por câmara; a sessão chama um broker central `Lcb1/t1`; blocos binários são encaminhados por callback para o motor de demux/exportação; conclusão e falha são notificadas ao gestor.
- **Ainda não confirmado:** protocolo e endpoint, caminho P2P/relay/HTTP, credenciais, associação ao ramo `STREAM_TYPE_DOWNLOAD_VOD`, writer específico de clip SD, formato integral e destino final.
- Análise estática apenas; sem pedidos à câmara/cloud. Baseline 0.6.0, autenticação e FCM permanecem inalterados.


## 12.97 — transporte efectivo do motor SD: GetDownload e HTTP sobre socket TCP (18-12-2026)

### Execução
- Workflow: `.github/workflows/mc210-sd-clip-transfer-broker-audit.yml`.
- Run `50404327083`, job `155514490392`: **success**.
- Commit analisado: `45231ab24d711aa6f80459dce1272bf66876bb01`.
- Artefacto ID `17273773051`, `mc210-sd-clip-transfer-broker-audit.zip`; SHA-256 `47a9ce645153678e612e96ccc81afda0d87f47fe3b622b02c665c94afc498807`.
- A extracção gerou 17 DEX / 819.073 métodos analisados e 47.564 callsites. O filtro de dependências expandiu indevidamente para 107.304 classes / 416.446 métodos; os resultados abaixo foram confirmados por inspecção dos corpos/callsites específicos, mas a dimensão excessiva do artefacto impede tratá-lo como uma auditoria selectiva limpa. A próxima execução usará uma lista fechada de classes.

### Ligação ao pedido GetDownload
- `Loc1/a.e()` chama `Lcb1/t1.t1(...)` com os parâmetros do clip SD.
- `Lcb1/t1.t1(...)` cria/reutiliza o estado de download, verifica a sessão de stream e chama `Lk41/i0.z0(...)`.
- `Lk41/i0.z0(...)` constrói explicitamente `GetDownloadParams` e `GetDownloadRequest`, definindo canal, streams, identificador de câmara, clientId, mediaType, startTime, endTime, eventType e AudioConfig; envia o pedido pela camada `StreamControlRequest` e espera `GetDownloadResponse`.
- `Lcb1/t1.Q1(...)`/callbacks associados validam o resultado e guardam o `sessionId` devolvido em `GetDownloadResponse`. O pedido GetDownload e a sessão são, portanto, parte do caminho real do motor SD, não apenas DTOs órfãos.
- O método `Lcb1/t1.f1(...)` regista o fluxo como `StatStreamType.DOWNLOAD_VIDEO` e prepara a configuração da ligação.

### Transporte de media após a negociação
- `Lcb1/t1` cria `Lrc1/b` como `Callable`, configurando-o com `IP`, porta, tipo de ligação, intervalo temporal, sessão e callbacks.
- `Lrc1/b.h0()` prepara a sessão de media e instancia o cliente `Leb1/a` com o endereço e a porta da ligação seleccionada. A camada usa credenciais locais do dispositivo e executa a negociação de autenticação/digest antes de iniciar o stream.
- `Leb1/a` cria explicitamente `java.net.Socket`, liga ao IP/porta recebidos, obtém InputStream/OutputStream e mantém uma sessão TCP.
- O cliente constrói pedidos HTTP para o caminho `/stream`, incluindo operações GET/POST, cabeçalhos e payload multipart; a resposta inclui negociação de autenticação e mecanismo de key exchange. A classe mantém buffers de entrada/saída e fila de mensagens, pelo que não se trata do endpoint HTTPS CloudVideo/HLS.
- O tipo de ligação e os dados de IP/porta vêm do objecto `BaseConnection`, que também expõe ConnectionType e estatísticas separadas para P2P, relay e UPnP. A análise confirma suporte a essas modalidades, mas **não determina qual foi seleccionada no caso da MC210 Hall**.
- A negociação GetDownload devolve `sessionId`; a ligação TCP/HTTP local ao dispositivo é a via de media subsequente. Não confundir o pedido de controlo GetDownload com os bytes do vídeo: são fases distintas.

### Limites que permanecem
- A auditoria confirma o protocolo de transferência local (socket TCP + HTTP `/stream`) e a negociação GetDownload; ainda falta fechar o ciclo de leitura dos blocos, a sua entrega exacta ao callback `Lpc1/f0` e a ligação ao writer/path final.
- Não foi demonstrado que a ligação concreta da MC210 use P2P, relay ou UPnP; também não foi testado tráfego real no Pixel.
- Não foi ainda demonstrado por teste que o clip exportado seja integral, reproduzível e duradouro em armazenamento público.

### Próxima auditoria
- Criar uma extracção selectiva com lista fechada de classes: `Lrc1/b`, `Leb1/a`, `Lrc1/c`, `Lrc1/a`, `Lrc1/d`, `Lcb1/t1`, `Lk41/i0`, `Lpc1/f0`, `Lpc1/j`, `Lwc1/b`, `Lzc1/e`, `Lt71/a`, `Lwn/s` e `Liy0/b`.
- Seguir leitura de bytes/frames e callbacks, confirmar o writer usado pelo motor de clip SD e descobrir path final/renomeação/MediaStore.
- Análise estática apenas; sem pedidos à câmara/cloud. Baseline 0.6.0, autenticação e FCM permanecem inalterados.


### Seguimento selectivo lançado
- Workflow: `.github/workflows/mc210-sd-clip-media-reader-writer-audit.yml`.
- Commit: `618d0a7b7c6d2ff4282890388f48c0b42c9cea63`.
- Run: `50405113750`, job `155517163514`; estado na última consulta: **in_progress**, ainda em checkout.
- Esta versão corrige a expansão excessiva da auditoria anterior: limita a extracção a classes de transporte, controlo, motor de clip e writer identificadas, sem expandir indiscriminadamente implementadores de interfaces.
- Objectivo: fechar a leitura dos blocos no cliente TCP, o callback até ao motor de clip e o writer/path específico da exportação SD.


## 12.98 — leitura TCP, callback de media e writer MP4 do clip SD (18-12-2026)

### Execução selectiva
- Workflow: `.github/workflows/mc210-sd-clip-media-reader-writer-audit.yml`.
- Run `50405113750`, job `155517163514`: **success**.
- Commit analisado: `618d0a7b7c6d2ff4282890388f48c0b42c9cea63`.
- Artefacto ID `17274289500`, `mc210-sd-clip-media-reader-writer-audit.zip`.
- SHA-256: `0702c69bc843cf61e124db4318744bc99aca9600a981d96393a69cbd936b80b0`.
- Resultado: 17 DEX / 819.073 métodos analisados, 37 classes-alvo, 705 métodos integrais e 8.981 callsites. A lista de classes foi fechada, evitando a expansão excessiva do run anterior.

### Leitura dos bytes no transporte TCP
- `Leb1/a` é o cliente HTTP sobre socket TCP já identificado. O método `C(int)` lê dados binários através de `DataInputStream.read(byte[], offset, length)`, actualiza buffers e respeita os limites de leitura/conteúdo; `D()` e `l()` lêem linhas/cabeçalhos HTTP, e `E/Q` escrevem pedidos e payloads na saída.
- A classe mantém socket, InputStream, OutputStream, buffers de entrada/saída e fila de mensagens. Isto fecha a leitura de bytes no cliente TCP, para além da mera existência do socket.
- `Lrc1/b.h0()` é o `Callable` da sessão de download; constrói e executa a sessão de media com o cliente `Leb1/a`, usando os parâmetros de ligação e autenticação local negociados pelo broker `Lcb1/t1`.
- O caminho continua separado da API CloudVideo/HLS. A modalidade P2P/relay/UPnP é determinada pelos parâmetros de ligação recebidos; não foi possível provar estaticamente qual a modalidade seleccionada no caso concreto da MC210 Hall.

### Motor, sink e writer
- O motor `Lpc1/f0` encaminha os blocos recebidos para o demultiplexador TS e entrega os objectos `StreamMediaData` ao sink `Lwc1/b` (implementador de `Lad1/b`).
- `Lwc1/b` instancia `Lzc1/e` e encaminha-lhe os blocos de áudio/vídeo através de `b/c(StreamMediaData...)`; o sink gere início, drenagem, flush e destruição do pipeline.
- `Lzc1/e` processa as faixas de media e a classe `Lt71/a` usa `android.media.MediaMuxer`, `addTrack`, `writeSampleData`, `stop` e `release`. A saída é MP4 muxado, não concatenação directa de pacotes TS.
- O método de finalização `Lzc1/e.w()` cria o ficheiro MP4 em `getExternalFilesDir(null)/memory/tmp/<timestamp>.mp4`, reporta progresso e comunica o resultado ao callback do sink.
- A associação do sink `Lwc1/b` ao motor `Lpc1/f0` foi observada no construtor do motor nas auditorias anteriores. Assim, a cadeia de exportação SD chega a um writer MP4 real.
- O caminho em `memory/tmp` é armazenamento específico da aplicação, não uma localização pública duradoura. Ainda falta seguir a promoção/movimentação feita pelo gestor `Lwn/s` e confirmar se o ficheiro temporário é preservado, renomeado ou copiado para a pasta final indicada ao utilizador.

### Estado da prova e próximo passo
- **Confirmado por análise estática:** negociação `GetDownload` → sessão por câmara → socket TCP/HTTP `/stream` → leitura de bytes → callback do motor → demultiplexação TS → sink → MP4 via `MediaMuxer`.
- **Ainda não confirmado:** modalidade de ligação efectivamente usada pela MC210, integridade/duração integral do clip, promoção do MP4 temporário para destino final, persistência após limpeza da aplicação e funcionamento end-to-end no Pixel.
- Próxima auditoria: seguir os métodos de finalização do sink e do gestor `Lwn/s`, incluindo o helper de path, cópia/rename, MediaStore, permissões e limpeza de temporários; identificar também o selector de motor aplicável ao modelo MC210 sem expor identificadores.
- Análise estática apenas; sem pedidos à câmara/cloud. Baseline 0.6.0, autenticação e FCM permanecem inalterados.


### Seguimento da promoção do ficheiro SD lançado
- Workflow criado: `.github/workflows/mc210-sd-clip-final-path-audit.yml`.
- Commit: `a86b25ec153149758973bbda8fca534810f4c3f1`.
- Run: `50405771949`, estado inicial **queued**.
- A auditoria foca `Lwn/s.E/u`, helpers de path e gestão de ficheiros, referências a MediaStore/ContentResolver, rename/copy, permissões e limpeza de temporários. Não executa pedidos à câmara/cloud.


## 12.99 — promoção do MP4 SD e gestão do caminho final (18-12-2026)

### Auditoria do caminho final
- Workflow `.github/workflows/mc210-sd-clip-final-path-audit.yml`.
- Run `50405771949`, job `155519461198`: **success**.
- Commit analisado: `a86b25ec153149758973bbda8fca534810f4c3f1`.
- Artefacto ID `17275635388`, `mc210-sd-clip-final-path-audit`.
- SHA-256 do ZIP: `e4accd8a6178ce304948bd168e2656ad2e6091828210aa75a3cfa2e0508d30f8`.
- 17 DEX / 819.073 métodos, 19 classes-alvo, 339 métodos integrais, 942 métodos com operações de ficheiro e 193 strings relevantes.

### Fluxo de conclusão e caminho final
- `Liy0/a.a(String,long)` é o callback de conclusão do motor de transferência: actualiza o estado para concluído e envia `Liy0/b` ao callback `Ljy0/c`, incluindo o caminho do ficheiro produzido.
- `Lwn/s.u(Liy0/b)` recebe o resultado. Para sucesso, chama `Lwn/s.E(...)`, guarda o caminho devolvido em `DownloadResult.fileUri`, associa o resultado ao pedido activo e actualiza o estado do histórico.
- `Lwn/s.E(deviceId,WifiCameraParam,sourcePath,destinationSeed)` valida e normaliza o path, consulta o modelo/câmara, e encaminha para helpers de gestão de ficheiros; o ramo de gravação SD usa a categoria `FileMemoryInfo.FileCategory.RECORD_VIDEO` e `Lzk/a.n(...)`.
- `Lwn/s.u()` regista o sucesso na categoria SDCard e elimina o `SnapshotBean` pendente da base de dados. O resultado é publicado para a UI como download concluído.
- A evidência confirma uma etapa de promoção/gestão do path para além do MP4 temporário, mas os corpos completos de `Lr71/g`, `Lzk/a` e `Ldu0/e` não foram incluídos no artefacto desta execução. Não atribuir ainda um caminho público exacto nem presumir DCIM/Movies.
- Os métodos de integração MediaStore encontrados no artefacto pertencem a ecrãs de memórias/imagens e não demonstram que o clip SD exportado use MediaStore.

### Próximo passo
- Workflow `.github/workflows/mc210-sd-clip-final-destination-helper-audit.yml`, commit `2ac79b13edd64d1a21c9888b9f81d03855273f0c`, criado para exportar os corpos integrais de `Lr71/g`, `Lzk/a`, `Ldu0/e` e respectivos callsites.
- Objectivo: identificar o destino físico exacto, política de cópia/rename, indexação/DB e possibilidade de encaminhar o resultado para `DCIM/MC210` sem depender de permissões de armazenamento legado.
- Nenhum pedido à câmara/cloud. Baseline 0.6.0, autenticação e FCM permanecem inalterados.


## 13.00 — destino público do clip SD: DCIM/Halo e cópia para MediaStore (18-12-2026)

### Execução e artefacto
- Workflow: `.github/workflows/mc210-sd-clip-final-destination-helper-audit.yml`.
- Run `50406309982`, job `155521348841`: **success**; todas as etapas concluídas.
- Commit analisado: `2ac79b13edd64d1a21c9888b9f81d03855273f0c`.
- Artefacto ID `17274148470`, `mc210-sd-clip-final-destination-helper-audit.zip`.
- SHA-256: `bf19dc9e945af606749a5b4445b53f232e780b81e531b49d77aa7bd150fb1b5a`.
- 17 DEX / 819.073 métodos analisados; o artefacto contém os corpos integrais dos helpers de destino e callsites.

### Destino e promoção confirmados
- `Lzk/a.n(..., FileCategory.RECORD_VIDEO)` prepara metadados da câmara e encaminha a gravação para `Lr71/g.O(...)`.
- O helper `Lr71/g.Y(sourcePath, fileName, ...)` constrói o destino público sob `Environment.DIRECTORY_DCIM/Halo/`, isto é, **DCIM/Halo/**. Não é `DCIM/MC210`.
- Em Android com MediaStore moderno, o helper cria um registo em `MediaStore.Video.Media.EXTERNAL_CONTENT_URI` com `_display_name`, `relative_path = DCIM/Halo`, `mime_type = video/*` e, quando disponível, duração. Abre o descritor de ficheiro e copia os bytes do MP4 temporário para o destino MediaStore em blocos; fecha e faz flush dos streams.
- O método `Lr71/g.Z(...)` é o caminho análogo para imagens, em `DCIM/Halo`, e não deve ser confundido com o ramo de vídeo.
- O helper `Lr71/g.K(sourcePath,destinationDirectory)` também implementa uma promoção por `File.renameTo()`, devolvendo o path absoluto apenas se o rename tiver sucesso; caso contrário devolve string vazia. Este helper não é, por si só, prova de que o ramo SD use sempre rename.
- `Lr71/g.J(context,uri)` envia broadcast `MEDIA_SCANNER_SCAN_FILE` para indexação de um URI; não é necessário assumir que este broadcast é usado no ramo moderno de vídeo.
- A existência do destino é verificada antes da criação/cópia, prevenindo uma segunda criação para o mesmo nome nesse helper. A auditoria não demonstra, contudo, uma política geral de deduplicação por hash nem validação pós-cópia por tamanho/hash.
- O método de cópia observado lê o comprimento do ficheiro de origem e transfere blocos até ao EOF, mas a análise estática não prova que o destino seja validado byte-a-byte nem que a entrada MediaStore seja eliminada em caso de falha parcial.

### Implicação para MC210 Alert
- Está agora identificado o destino público utilizado pela app oficial para clips SD: **DCIM/Halo/**, com MediaStore em Android moderno.
- Para o nosso requisito, podemos reutilizar a sequência conceptual de promoção: manter o MP4 temporário privado até estar fechado e validado; depois inserir no MediaStore com `RELATIVE_PATH=DCIM/MC210`, MIME `video/mp4`, nome estável e `IS_PENDING=1`; copiar; verificar tamanho/duração e só então publicar `IS_PENDING=0`. Em falha, apagar o registo pendente e preservar diagnóstico sem deixar um vídeo parcial visível.
- A implementação MERCUSYS usa a pasta genérica Halo. Não alterar a app oficial nem a baseline 0.6.0; a nossa app deve usar a pasta MC210 própria e armazenamento público persistente.
- **Ainda não provado:** se o helper `Lr71/g.Y` é sempre invocado pelo ramo SD para todas as versões Android/modelos; a modalidade P2P/relay/UPnP efectivamente escolhida pela MC210; e integridade/duração de um clip real no Pixel.
- Esta execução foi análise estática do APKM; não enviou pedidos à câmara/cloud e não modificou APK ou credenciais.

### Próximo passo técnico
- Fechar o caminho de selecção do motor para o modelo MC210 e confirmar o chamador exacto que encaminha `Lwn/s.E(...)` para `Lzk/a.n(...)`/ `Lr71/g.O(...)`.
- Em paralelo, auditar a semântica de nomes e a condição de ficheiro já existente, para desenhar uma deduplicação robusta e transaccional em `DCIM/MC210`.
- Só depois avançar para a implementação autónoma no MC210 Alert e um teste end-to-end controlado no Pixel. A baseline funcional 0.6.0, autenticação e FCM permanecem inalteradas.


## 13.01 — selecção condicional do motor de exportação SD (18-12-2026)

### Auditoria do selector
- Workflow: `.github/workflows/mc210-sd-clip-engine-selection-audit.yml`.
- Run: `50407739226`; conclusão **success**.
- Commit analisado: `a38dd1f3e256daa42d7e6712678087eae733c1d9`.
- Artefacto ID: `17274734687`; SHA-256: `d66f588e362cfdfc6f041a331a55b0052ff475debc578879c09314aaecb7b70f`.
- `Lwn/s` instancia `Lpc1/g0`, a factory que selecciona o motor por câmara em `Lpc1/g0.h(Lpc1/i0,Lpc1/a)`.
- O selector lê `WifiCameraParam.isDualShotCamera()`. Se for verdadeiro, escolhe `Lpc1/f0`. Se for falso, consulta `Lh31/c.G(deviceId)`; quando esta função devolve verdadeiro, escolhe `Lpc1/j`; caso contrário escolhe `Lpc1/f0`.
- `Lh31/c.G` consulta o registo `TPMediaDevice` e devolve verdadeiro quando o respectivo dispositivo está marcado como DualShot. Assim, os dois indicadores podem divergir e não é correcto inferir o motor apenas pelo nome/modelo comercial.
- O artefacto confirma a lógica da factory e o seu chamador, mas não contém evidência runtime dos dois flags para a MC210 da conta. **O motor efectivo da MC210 Hall permanece por confirmar.**
- Não confundir esta escolha com o tipo de transporte P2P/relay/UPnP; são decisões diferentes.

### Próxima auditoria lançada
- Workflow: `.github/workflows/mc210-sd-clip-runtime-capability-audit.yml`.
- Objectivo: seguir a origem dos dois indicadores DualShot, os setters/populadores de `WifiCameraParam` e `TPMediaDevice`, e eventuais tabelas de capacidades associadas ao modelo MC210.
- Análise estática apenas; sem pedidos à câmara/cloud. Nenhuma alteração à APK, credenciais, baseline 0.6.0, autenticação ou FCM.


## 13.02 — origem dos indicadores DualShot e limites da auditoria estática (18-12-2026)

### Run 50408602436
- Workflow: `.github/workflows/mc210-sd-clip-runtime-capability-audit.yml`.
- Conclusão: **success**; artefacto ID `17276930318`, SHA-256 `5b64487ec0f982a98ae9dd4b92c451d7bf99001adfab8af5f070c959357b95e5`.
- A factory `Lpc1/g0.h()` foi confirmada: se `WifiCameraParam.isDualShotCamera()` for true, escolhe `Lpc1/f0`; se for false, consulta `Lh31/c.G(deviceId)`; se G for true escolhe `Lpc1/j`, caso contrário `Lpc1/f0`.
- `Lh31/c.G(deviceId)` consulta `Lh31/c.p(deviceId)`, obtém `TPMediaDevice` do provider `Lt31/b.b` e lê `isDualShotCamera()`. Não é uma classificação estática por nome/modelo no selector.
- O construtor de `Lpc1/f0` também usa `Lh31/c.X(...)`, mas essa chamada é para configurar o demux/writer e não deve ser confundida com a decisão de factory.
- A auditoria exportou o getter/setter do campo, mas não fechou os callsites que populam `TPMediaDevice` nem a origem do `WifiCameraParam` entregue ao motor. Não existe ainda evidência runtime dos flags da MC210 Hall.
- Conclusão: o motor efectivo continua indeterminado; não assumir que MC210 é ou não DualShot com base no nome comercial.

### Próximo passo
- Workflow `.github/workflows/mc210-sd-clip-dualshot-registry-audit.yml`, criado para seguir `Lh31/c.p`, o provider `Lt31/a`, e todos os callsites de `setDualShotCamera`/ `setIsDualShotCamera`.
- Análise estática apenas, sem tráfego à câmara/cloud. Baseline 0.6.0, autenticação e FCM preservadas.



## 13.03 — callsites de DualShot e origem ainda não resolvida do registo (18-12-2026)

### Execução
- Workflow: `.github/workflows/mc210-sd-clip-dualshot-registry-audit.yml`.
- Run `50409034076`: **success**; job `155530500838`.
- Commit: `f8b3928d642824d6f3c2ad2ba17f04f3a7e8624c`.
- Artefacto ID `17277205061`, `mc210-sd-clip-dualshot-registry-audit.zip`.
- SHA-256: `ed8cf3b1adeb6a60f068a6d84dd04e8d4dfaa149c4093b45973dc29cbf97476c`.
- Extraído em `/mnt/data/mc210-dualshot-registry/`; análise estática dos 17 DEX, sem tráfego de rede/dispositivo.

### Callers que alimentam WifiCameraParam
- Na preparação do playback em `PlaybackBabyCamActivity`, a app cria `WifiCameraParam` e chama `PlayBackControlViewModel.A6()`; o booleano devolvido é escrito por `setIsDualShotCamera()`.
- A variante `TapoPadPlaybackAndDownloadActivity` usa igualmente `PlayBackControlViewModel.A6()` para preencher o campo.
- No pedido de exportação SD, `PlayBackClipViewModel.y2(SnapshotBean,...)` chama `SnapshotBean.w()` e passa o resultado para `WifiCameraParam.setIsDualShotCamera()`.
- Portanto, o flag do pedido de clip é derivado do próprio `SnapshotBean`; o flag de playback é derivado do estado do `PlayBackControlViewModel`. Ainda não se provou a origem inicial nem a persistência desses dois valores.

### Registo TPMediaDevice
- `Lh31/c.p(deviceId)` consulta o provider estático `Lh31/b.a`, interface `Lh31/a`, método `d(deviceId)`, devolvendo o `TPMediaDevice`.
- `Lh31/c.G(deviceId)` lê directamente `TPMediaDevice.isDualShotCamera()`.
- O DEX contém o getter e setter `TPMediaDevice.setDualShotCamera()`, mas a auditoria não encontrou callsites directos do setter. Isto sugere que o campo poderá ser preenchido por serialização/reflexão ou por uma camada de provider não coberta; não é prova de qual mecanismo.
- A factory continua a ter dois indicadores que podem divergir: o valor embutido no `WifiCameraParam` e o valor consultado no registo `TPMediaDevice`. Não inferir o motor efectivo da MC210 Hall.

### Próximo passo
- Auditar o corpo de `PlayBackControlViewModel.A6()`, a criação/população de `SnapshotBean` e o caminho de persistência/serialização do `TPMediaDevice`.
- Enumerar implementadores de `Lh31/a` e a origem de `Lt31/a`/provider, incluindo eventuais conversores Gson/Moshi/Room/JSON que possam preencher `isDualShotCamera` sem invocar o setter em bytecode.
- Objectivo: determinar se os dois flags são derivados de capabilities remotas/modelo ou de estado da sessão e, se possível, identificar o motor efectivo da MC210 sem divulgar identificadores.
- Baseline 0.6.0, autenticação, token cifrado e FCM permanecem inalterados.


### Seguimento lançado — proveniência dos flags DualShot
- Workflow: `.github/workflows/mc210-sd-clip-dualshot-provenance-audit.yml`.
- Commit: `7c51ba0992d3c602be5296f838f6cdab179a11d9`.
- Run: `50409809327`, estado **queued** na última consulta.
- A auditoria segue `PlayBackControlViewModel.A6()`, `SnapshotBean.w()`, implementadores do provider `Lh31/a`, acesso directo ao campo `isDualShotCamera` e potenciais mecanismos de serialização/reflexão.
- O objectivo é fechar a proveniência dos dois flags sem assumir a classificação DualShot da MC210. Análise estática apenas; sem pedidos à câmara/cloud.


## 13.04 — proveniência efectiva do registo DualShot (18-12-2026)

### Run 50409809327
- Workflow: `.github/workflows/mc210-sd-clip-dualshot-provenance-audit.yml`.
- Conclusão: **success**; job `155533091844`.
- Artefacto ID `17275788134`, SHA-256 `94d8ca526185f682c7dec9656e16d82983f117a701be6671c32a1fa167b36850`.
- APKM verificado pelo SHA-256 conhecido; análise estática dos 17 DEX, sem pedidos à câmara/cloud.

### Descoberta importante: o setter existe num caminho normal de conversão
- A auditoria anterior não encontrou o setter porque a classe chamadora não estava na lista de métodos exportados. O caller efectivo é `MediaDeviceAPI.createTpMediaDevice(MediaDevice)`.
- Este método cria um `TPMediaDevice` e copia sucessivamente os campos do DTO `MediaDevice` para o bean interno. Para DualShot, chama `MediaDevice.isDualShotCamera()` e passa o booleano a `TPMediaDevice.setDualShotCamera()`.
- Logo, não é necessário invocar o setter por reflexão: o indicador do registo é copiado explicitamente de um DTO `MediaDevice`.
- O provider `Lh31/a` tem um implementador concreto identificado: `Lcb1/v1$a`. O método `Lh31/c.p(deviceId)` consulta esse provider para obter o `TPMediaDevice`.
- Isto fecha a transformação DTO → bean e o provider usado pelo selector, mas ainda não fecha a origem do DTO `MediaDevice` nem prova o valor recebido para a MC210 Hall.

### Indicador passado no pedido de exportação
- `SnapshotBean.w()` não lê uma flag booleana dedicada: devolve verdadeiro quando o mapa interno `SnapshotBean.s` não é nulo.
- `PlayBackClipViewModel.y2(SnapshotBean,...)` passa esse resultado a `WifiCameraParam.setIsDualShotCamera()`.
- Portanto, neste callsite o valor é um indicador da presença do mapa de eventos/canais no SnapshotBean, não uma leitura directa do campo `TPMediaDevice.isDualShotCamera`. Não assumir que os dois valores são equivalentes.
- No playback, `PlayBackControlViewModel.A6()` devolve directamente o campo interno `w5`; a origem e a semântica de `w5` ainda não estão fechadas.

### Próximo passo
- Auditar o corpo do implementador `Lcb1/v1$a`, a criação/carregamento do DTO `MediaDevice` e os seus campos DualShot.
- Seguir todas as escritas de `PlayBackControlViewModel.w5` e a construção/população do mapa `SnapshotBean.s`.
- Determinar se o indicador do pedido de clip é realmente um selector de motor compatível com DualShot ou apenas uma proxy para a estrutura do clip. Até essa prova, não escolher uma implementação de motor para a MC210 com base apenas neste booleano.
- Baseline 0.6.0, autenticação, token cifrado e FCM permanecem inalterados.


### Seguimento selectivo lançado — origem do DTO e semântica dos flags
- Workflow: `.github/workflows/mc210-sd-clip-dualshot-source-audit.yml`.
- Commit: `f55cf5d04a608a7b1709dd8a216fe0271837234e`.
- Run: `50410296587`, estado **queued**.
- A auditoria exportará os métodos do implementador concreto `Lcb1/v1$a`, o conversor `MediaDeviceAPI.createTpMediaDevice`, o DTO `MediaDevice`, as escritas do campo `PlayBackControlViewModel.w5` e a construção do mapa `SnapshotBean.s`.
- Objectivo: fechar a proveniência do indicador de capacidade e determinar a semântica real do indicador do clip. Análise estática apenas; sem pedidos à câmara/cloud.


## 13.05 — proveniência do DTO, flags de playback e mapa de eventos (18-12-2026)

### Execução e artefacto
- Workflow: `.github/workflows/mc210-sd-clip-dualshot-source-audit.yml`.
- Run `50410296587`: **success**; job `155534744203`.
- Commit analisado: `f55cf5d04a608a7b1709dd8a216fe0271837234e`.
- Artefacto ID `17275928304`, `mc210-sd-clip-dualshot-source-audit.zip`; SHA-256 `8149ecefa02bf30130cb721fc941244248e16a0857e2146f78eda76313d4ca61`.
- Análise estática dos 17 DEX; sem pedidos à câmara/cloud.

### Proveniência do registo DualShot
- `Lcb1/v1$a.d(deviceId)` consulta directamente `TPStreamConnectionManager.a(deviceId)` e devolve o `TPMediaDevice` registado.
- `MediaDeviceAPI.realRefreshDeviceList(List, callback)` recebe uma lista de DTOs `MediaDevice`, converte cada elemento através de `createTpMediaDevice(MediaDevice)` e entrega os beans convertidos a `MediaDeviceListRepository.refreshDeviceList(...)`.
- `createTpMediaDevice` copia explicitamente `MediaDevice.isDualShotCamera()` para `TPMediaDevice.setDualShotCamera(...)`, juntamente com as restantes capacidades do DTO.
- A cadeia de conversão e consulta do selector está fechada. **Continua por identificar quem fornece a lista original de DTOs e qual o valor concreto do campo para a MC210 Hall.** Não inferir o motor a partir do modelo comercial.

### Semântica de PlayBackControlViewModel.w5
- O construtor inicializa `w5` através de `jt0/a.e(context)`; o método `A6()` limita-se a devolver o campo.
- Existe um setter `W8(boolean)`. Os únicos callers encontrados nesta auditoria são `TapoPadPlaybackAndDownloadActivity.dc()` e `PlaybackBabyCamActivity.kd()`.
- Ambos calculam o valor a partir de duas verificações sobre strings de identificação/modelo, através de `x81/a.o(...)` e `x81/a.n(...)`; a lógica interna desses helpers ainda não foi exportada. Logo, o valor não pode ser interpretado como uma leitura directa do registo `TPMediaDevice.isDualShotCamera()`.
- O construtor inicial e os dois callers do setter constituem fontes distintas de atribuição; a semântica de `jt0/a.e` e dos helpers `x81/a` permanece por fechar.

### Semântica e população de SnapshotBean.s
- O construtor completo de `SnapshotBean` recebe o mapa como argumento e atribui-o ao campo `s`.
- `SnapshotBean.z(Map)` normaliza os valores de `ChnEvent` em entradas `ChnEventBean`, guardando hora de início, informação de eventos e identificador do ficheiro.
- `SnapshotBean.D(channel,eventValue)` actualiza uma entrada do mapa; `E(Map)` substitui directamente o mapa; `w()` apenas testa se o mapa é não nulo.
- A auditoria confirma que `SnapshotBean.w()` é um indicador estrutural de existência de dados de eventos/canais. Não é equivalente, por definição, ao campo DualShot do dispositivo.
- A origem dos dados que chegam ao construtor/`z(Map)`, e a razão funcional para o mapa ser usado como flag no `WifiCameraParam` do pedido de clip, ainda carecem de seguimento.

### Conclusão e próxima auditoria
- **Fechado:** DTO `MediaDevice` → `TPMediaDevice` → provider `Lcb1/v1$a` → consulta de capacidade pelo selector.
- **Não fechado:** origem da lista de DTOs; valor runtime da capacidade para a MC210; semântica dos helpers `jt0/a.e` e `x81/a.o/n`; origem do mapa de eventos e ligação funcional ao selector.
- Próximo passo: auditar os callers de `MediaDeviceAPI.refreshDeviceList/loadDeviceIntoSDK`, o produtor da lista de `MediaDevice`, os corpos de `jt0/a.e` e `x81/a.o/n`, e os callers de `SnapshotBean.z/constructors` que recebem eventos de playback SD. Em paralelo, procurar um método seguro de observar os flags reais da MC210 sem expor identificadores nem alterar a configuração.
- Baseline 0.6.0, autenticação, token cifrado e FCM permanecem inalterados. Nenhuma operação mutável CloudVideo foi executada.


## 13.06 — proveniência efectiva dos flags de capacidade e eventos (18-12-2026)

### Execução
- Workflow: `.github/workflows/mc210-sd-clip-capability-event-provenance-audit.yml`.
- Runs duplicados por dois commits consecutivos: `50410879886` e `50410850820`; ambos **success**.
- Run analisado: `50410879886`, job `155536720908`.
- Artefacto ID `17277855035`, `mc210-sd-clip-capability-event-provenance-audit.zip`.
- Análise estática dos 17 DEX; sem pedidos à câmara/cloud.

### Proveniência do DTO MediaDevice — nova ligação fechada
- `TPIoTClientManager.w1(ALCameraDevice)` constrói o DTO `MediaDevice) a partir do bean `ALCameraDevice`.
- O método copia explicitamente `ALCameraDevice.isDualShotCamera()` para `MediaDevice.setDualShotCamera()`.
- `MediaDeviceAPI.realRefreshDeviceList()` converte depois esse DTO em `TPMediaDevice`; o selector consulta o bean registado via provider `Lcb1/v1$a`.
- O método `TPIoTClientManager.F4()` constrói a lista de dispositivos e chama `MediaDeviceAPI.refreshDeviceList()`; a auditoria mostra também `l4()` a chamar `loadDeviceIntoSDK()`.
- Assim, a proveniência estática está fechada até ao campo `ALCameraDevice.isDualShotCamera()`. **Ainda não está identificado o endpoint/mapper que popula esse campo nem o seu valor runtime para a MC210 Hall.** Não inferir que é true ou false.

### Mapa de eventos no clip
- `PlayBackControlViewModel.b7()` recebe `SnapshotPlaybackItem.getChnEvents()` e passa o mapa ao construtor completo de `SnapshotBean`.
- `PlayBackBaseRepository.n2(Map, timestamp)` constrói objectos `ChnEvent` a partir de entradas de mapa, e os métodos de validação/consulta de `SnapshotPlaybackItem` também consomem `getChnEvents()`.
- Isto identifica o produtor imediato do mapa usado no `SnapshotBean): dados de eventos associados ao item de playback, não uma flag de capacidade DualShot.
- `SnapshotBean.w()` continua a testar apenas se o mapa é não nulo. O seu uso como argumento de `WifiCameraParam.setIsDualShotCamera()` no pedido de exportação é, portanto, um selector estrutural que não pode ser equiparado ao registo real de capacidade.
- O valor de `PlayBackControlViewModel.w5` continua separado: os helpers `jt0/a.e` e `x81/a.o/n` ainda precisam de ser interpretados.

### Próximo passo
- Seguir a origem de `ALCameraDevice.isDualShotCamera()`: parsing/DTO da resposta de dispositivos e atribuição do campo.
- Seguir os helpers de `w5` e a forma como `F4/l4` são alimentados, sem assumir valores para a MC210.
- Em paralelo, passar da auditoria estática do motor de exportação para um plano de teste runtime controlado do botão `tool_clip` na app oficial, com recolha apenas de metadados não sensíveis (estado, duração, tamanho, MIME/codec e destino), sem capturar credenciais ou identificadores.
- Não alterar a app baseline nem efectuar operações mutáveis cloud.


## 13.07 — regra de capacidade DualShot e selector de playback (18-12-2026)

### Execução
- Workflow: `.github/workflows/mc210-sd-clip-device-capability-population-audit.yml`.
- Run `50411430207`: **success**; job `155538567593`.
- Artefacto ID `17277002592`, `mc210-sd-clip-device-capability-population-audit.zip`.
- APKM verificado pelo SHA-256 de referência; análise estática dos 17 DEX, sem pedidos à câmara/cloud.

### Nova regra encontrada na construção de MediaDevice
- `TPIoTClientManager.w1(ALCameraDevice)` copia a capacidade DualShot de `ALCameraDevice.isDualShotCamera()` para `MediaDevice.setDualShotCamera()`.
- A mesma rotina contém uma segunda regra: consulta `CameraComponent.hasComponent(DUAL_CAM)`; quando o componente não existe, avalia o modelo através de `pd1/c.t(model)` e pode definir o indicador DualShot a partir desse resultado.
- Portanto, o valor final não é necessariamente apenas um campo de resposta cloud: há lógica local de compatibilidade baseada no componente e no modelo.
- A lista de refresh também exclui câmaras marcadas `isCameraDualLensSub()` antes de chamar `w1()`.
- Ainda não exportámos o corpo de `pd1/c.t`, o parser que preenche `ALCameraDevice` a partir de `TCDeviceBean`/resposta de dispositivos, nem o valor efectivo para MC210. Não concluir que a MC210 activa este ramo.

### Semântica de PlayBackControlViewModel.w5
- `PlayBackControlViewModel.A6()` devolve directamente `w5`; `W8(boolean)` é o setter.
- Os dois callers relevantes, `TapoPadPlaybackAndDownloadActivity.dc()` e `PlaybackBabyCamActivity.kd()`, calculam o valor com `x81/a.o(String)` e, condicionalmente, `x81/a.n(String)`.
- `x81/a.n(deviceId)` consulta o `ALCameraDevice` registado e devolve exactamente `isDualShotCamera()`. Assim, o valor de playback está relacionado com a capacidade real do bean registado, ao contrário do booleano estrutural baseado em `SnapshotBean.w()`.
- `jt0/a.e(Context)` apenas testa a direcção RTL da configuração Android; a sua utilização no construtor do ViewModel serve a formatação/localização, não é a origem de `w5`.
- O corpo de `x81/a.o` e a combinação completa dos dois predicados ainda precisam de ser documentados antes de replicar o selector.

### Próximo passo
- Exportar `pd1/c`, `TCDeviceBean`, `DeviceInfoResult`, `ThingDevice`, `CameraComponent` e os construtores/parsers de `ALCameraDevice` para fechar a origem do modelo, componente e flag.
- Exportar integralmente `x81/a.o`, `x81/a.n` e os callsites, e confirmar a regra exacta de `w5`.
- Depois, validar o motor escolhido para a MC210 com observação runtime não sensível; não injectar nem alterar flags no processo oficial.
- Baseline 0.6.0 e autenticação/FCM permanecem inalterados; nenhuma operação mutável cloud foi executada.


## 13.08 — regra efectiva do selector DualShot de playback (18-12-2026)

### Execução
- Workflow: `.github/workflows/mc210-sd-clip-dualshot-model-predicate-audit.yml`.
- Run `50411992626`: **success**; job `155540500124`.
- Artefacto ID `17277033023`, `mc210-sd-clip-dualshot-model-predicate-audit.zip`.
- Análise estática dos 17 DEX; sem pedidos à câmara/cloud.

### Selector do playback
- `x81/a.o(model)` delega em `pd1/c.t(model)`.
- `pd1/c.t` normaliza o modelo através de `pd1/c.d`: remove o sufixo após hífen, parênteses ou espaço, conforme o primeiro formato encontrado; depois verifica pertença numa lista estática `pd1/b$a.c`.
- `x81/a.n(deviceId)` consulta o `ALCameraDevice` registado e devolve `isDualShotCamera()`.
- Em `PlaybackBabyCamActivity.kd()` e `TapoPadPlaybackAndDownloadActivity.dc()`, o valor atribuído a `PlayBackControlViewModel.w5` é a disjunção lógica dos dois predicados: modelo na allowlist **OU** flag DualShot do bean.
- `jt0/a.e(Context)` é apenas a verificação de layout RTL; não participa no selector.
- `CameraComponent.hasComponent(type)` não é mera presença: obtém a versão do componente e chama `ComponentType.isTargetComponentVersionAPPSupport(version)`.
- O conversor alternativo `Lh80/h.g(BaseALIoTDevice)` constrói o indicador de MediaDevice a partir de `hasComponent(DUAL_CAM)` e, quando aplicável, da allowlist de modelos.
- A allowlist concreta `pd1/b$a.c` e a presença de MC210 nela ficam para a auditoria seguinte. Não atribuir ainda um valor DualShot à Hall.

### Proveniência cloud/modelo
- `TCDeviceBean(DeviceInfoResult)` copia o modelo, hardware, tipo e metadados gerais do DTO de dispositivo; não copia qualquer campo DualShot.
- O caminho de capability é portanto derivado do bean de câmara, dos componentes e da allowlist local, não de um booleano directo do endpoint de catálogo AccountV2 já validado.

## 13.09 — integração opt-in da exportação automática na app (18-12-2026)

### Alterações de código
- Versão incrementada para `0.11.1`, `versionCode=12`.
- `AndroidManifest.xml`: registado `MercusysDownloadAutomationService` como AccessibilityService, com configuração restrita ao pacote `com.mercusys.halo`; declaradas permissões de leitura de vídeo para Android moderno e legado.
- `MercusysNotificationListener`: após reconhecer e deduplicar um evento, chama `MercusysDownloadAutomation.launchPlaybackIfEnabled()`, reutilizando apenas o PendingIntent oficial da notificação MERCUSYS.
- `MercusysDownloadAutomationService`: inicia o observador de MediaStore enquanto está activo e procura o botão `tool_clip` apenas no leitor de evento identificado pelos IDs de duração/comprimento e toolbar.
- `MercusysMediaImporter`: observa exportações oficiais em `DCIM/Halo/`, aguarda estabilidade, verifica tamanho e estrutura MP4 plausível e copia para `DCIM/MC210/` usando MediaStore com `IS_PENDING` até à validação.
- `MainActivity`: acrescentados controlos explícitos para activar Acessibilidade e conceder acesso a vídeos; apresenta o estado de ambos. Ao conceder a permissão, executa também uma varredura inicial.
- A Acessibilidade é opt-in e o Android mantém controlo sobre a possibilidade de abrir Activities a partir de background. A chamada ao PendingIntent é uma tentativa, não uma garantia de abertura.

### Builds
- Build inicial do serviço `50412200194`: compilação Java concluída; build Release interrompido em `lintVitalAnalyzeRelease` por HTTP 429 do Maven Central ao resolver dependências do lint. O artefacto Debug foi publicado (ID `17277362470`).
- Build completo `50412266955`, commit `f1e046ec6707e7cc8efbe278df5fa941c3728702`: **success**. Artefactos Debug `17277449073` e Release assinado `17277333180`.
- SHA-256 do APK Debug desse build: `dde95024d5bcca3cc93c57c9d33ea770c33fafa46abd56a60e44f3123ddabdb4`.
- Foi corrigido o texto do cabeçalho da Activity para mostrar `0.11.1`; commit `f6a4f60395a83ee95ea2d64e5d6a5b233b90d320`. Build correspondente `50412515370` estava queued na última verificação.
- Os builds anteriores não alteram a baseline validada 0.6.0; a versão 0.11.1 ainda carece de teste real no Pixel.

### Validação pendente no Pixel
1. Confirmar que a app apresenta o serviço de Acessibilidade e que o utilizador o consegue activar.
2. Conceder acesso a vídeos e confirmar estado autorizado.
3. Com o ecrã bloqueado e a app MERCUSYS fora dos recentes, gerar um evento real.
4. Verificar separadamente: recepção FCM, tentativa de abertura do PendingIntent, entrada no leitor de evento, accionamento de `tool_clip`, aparecimento de MP4 em `DCIM/Halo/` e cópia validada para `DCIM/MC210/`.
5. Registar duração e tamanho do MP4 e confirmar reprodução integral. Não considerar o clique em `tool_clip` ou a cópia isolada como prova de sucesso end-to-end.


## 13.10 — allowlist DualShot e gate de versão do componente (18-12-2026)

### Execução
- Workflow: `.github/workflows/mc210-sd-clip-dualshot-allowlist-audit.yml`.
- Run `50412417318`: **success**; job `155541942911`.
- Artefacto ID `17278500159`, `mc210-sd-clip-dualshot-allowlist-audit.zip`.
- Análise estática dos 17 DEX; sem pedidos à câmara/cloud.

### Resultado definitivo da allowlist estática
- A lista `pd1/b$a.c`, usada por `pd1/c.t(model)`, contém apenas os modelos `C545D`, `C645D`, `C840`, `C240D` e `C246D`.
- **MC210 não consta da allowlist.** Assim, o fallback de modelo `x81/a.o(model)` é falso para a identificação literal `MC210`; não existe suporte para inferir DualShot apenas pelo nome comercial.
- O método `pd1/c.d` normaliza o identificador antes da comparação; mesmo após a normalização, `MC210` não corresponde a nenhum dos cinco elementos.
- `ComponentType.DUAL_CAM` tem nome de componente `dualCam` e lista de versões suportadas pela app igual a **[1]**. `CameraComponent.hasComponent(DUAL_CAM)` só devolve verdadeiro se a lista contiver uma versão aceite por esta regra.
- Consequência: para a MC210, a via de capacidade só pode ser considerada activa se o bean/componente runtime expuser `dualCam` na versão 1. Não há evidência estática de que a Hall o faça.

### Implicação para o motor de exportação
- Não fixar um selector de motor com base na allowlist: MC210 não é um modelo DualShot reconhecido por essa via.
- O parâmetro booleano estrutural criado a partir de `SnapshotBean.w()` no pedido `tool_clip` continua a ser um caminho separado; não equivale à capacidade real `ALCameraDevice.isDualShotCamera()`.
- A escolha segura permanece a lógica oficial do SDK, alimentada pelos dados reais de componente/câmara. A app MC210 Alert não deve forçar flags nem escolher directamente entre `Lpc1/f0` e `Lpc1/j`.

### Próximo passo
- Encerrar a investigação estática do selector. O dado que falta é runtime: presença/versão de `dualCam` na MC210 Hall e resultado efectivo da exportação SD.
- Prioridade passa a ser o teste end-to-end da versão MC210 Alert 0.11.1 no Pixel, sem alterações de configuração da câmara/cloud.


## 13.11 — build final 0.11.1 assinado (18-12-2026)

- Build workflow: `50412610547`, **success**; commit `8f325d8fea6b6a5cd77cc8b5500b31a480efc1bc`.
- Artefactos: Debug ID `17276828832`; Release assinado ID `17276629119`.
- APK Release final: `app-release.apk`, 43 KB.
- SHA-256: `8082c62c58518396612cdc00b6619679d61d676e183fa8ab68be773a979ec376`.
- Verificação do artefacto: contém versão `0.11.1`, classe `MercusysDownloadAutomationService`, referência `DCIM/MC210/` e manifesto compilado com serviço de Acessibilidade e permissões de leitura de vídeo.
- O build anterior `50412200194` e o build `50412259508` falharam apenas na tarefa `lintVitalAnalyzeRelease` devido a HTTP 429 do Maven Central; os respectivos APKs Debug foram publicados. O build final completo passou e produziu Release assinado.
- Estado funcional: **compilado e assinado; ainda não validado em execução no Pixel**. Não afirmar que o PendingIntent consegue abrir a MERCUSYS em background nem que o MP4 final foi transferido até ao teste real.


## 13.12 — remoção da cópia local e observador read-only (20-12-2026)

### Feedback do teste real 0.11.1
- O utilizador confirmou que a MC210 Alert recebeu notificações reais de movimento e pessoa.
- Não foi observado qualquer novo ficheiro em `DCIM/Halo/`; por isso, não há evidência de que o comando de exportação `tool_clip` tenha concluído uma transferência.
- O utilizador esclareceu que copiar um ficheiro já exportado pela MERCUSYS de `DCIM/Halo/` para `DCIM/MC210/` é redundante e não corresponde ao objectivo do projecto.

### Alteração aplicada em 0.11.2
- `MercusysMediaImporter` foi convertido num observador exclusivamente de leitura de `DCIM/Halo/`.
- Removidas todas as operações de criação de ficheiros, cópia de streams, validação por duplicação, publicação MediaStore e escrita em `DCIM/MC210/`.
- O observador regista um inventário inicial e assinala apenas novos vídeos posteriormente publicados em `DCIM/Halo/`; não altera nem elimina ficheiros MERCUSYS.
- O acesso a vídeos mantém-se apenas para observar o resultado da exportação oficial.
- Incrementado versionCode para 13 e versionName para 0.11.2.

### Estado funcional e diagnóstico pendente
- A recepção das notificações está confirmada.
- O teste não confirmou a abertura automática do leitor de evento, o clique em `tool_clip`, nem a criação de um MP4 em `DCIM/Halo/`.
- A sequência actual só procura `tool_clip` depois de receber eventos de Acessibilidade da MERCUSYS e enquanto existe um evento pendente. Se o Android bloquear o PendingIntent ou se o leitor não expuser os IDs esperados, o clique não acontece.
- A próxima validação deve distinguir, através de logs, a tentativa de lançamento, a recepção de eventos de janela MERCUSYS, a detecção do leitor de evento, a localização do botão e o resultado de `ACTION_CLICK`.
- Não declarar exportação bem-sucedida sem novo ficheiro observado em `DCIM/Halo/` e validação independente do vídeo.


## 13.13 — build e artefacto Release 0.11.2 (20-12-2026)

### Correcções de compilação
- Os três builds iniciais da alteração 0.11.2 falharam em compilação Java (assembleDebug): primeiro por referência a initialScan não estática a partir de contexto estático; depois por inicialização de scanRunnable antes da atribuição do contexto app.
- Correcções: initialScan passou a static volatile; scanRunnable passou a ser inicializado no construtor depois de app = context.getApplicationContext().
- Runs de validação: 50683618013 (commit bd00859fe9a48a76ce5887d01c29218843cf03f1) e 50683634273 (commit 20e64ece13bb2f9d0ed28ba657df9d21360759c0), ambos success. O segundo é o build mais recente da branch.

### Artefactos e validação
- Run final: 50683634273; job 156394652574, todas as etapas concluídas com sucesso, incluindo Build debug APK, Prepare release signing key, Build signed release APK e upload.
- Artefactos: Debug ID 17388863798; Release assinado ID 17388877639 (não expirados; expiração indicada pelo GitHub: 20-03-2027).
- APK Release: app-release.apk, 42.100 bytes; SHA-256 735ad3aa0189666b20dd057965aae5d49a403571f22d45fd6aa7dbb7a32b2c3a.
- O ZIP do artefacto foi descarregado e extraído; o APK contém DEX com as classes MercusysDownloadAutomationService, MercusysMediaImporter e MercusysNotificationListener, a identificação com.mercusys.halo:id/tool_clip e a lógica de observação de DCIM/Halo/.
- O Gradle da branch confirma versionCode=13 e versionName=0.11.2. O manifesto fonte mantém o serviço de Acessibilidade, o listener de notificações e as permissões de leitura de vídeo.
- Revisão do código fonte de MercusysMediaImporter: observação exclusivamente de leitura; não cria, copia, move, renomeia, elimina nem republica ficheiros. Não existe destino de escrita DCIM/MC210/ no fluxo actual.

### Estado
- 0.11.2 compilada e artefacto Release assinado produzido pelo workflow. A validação estática do artefacto e do código fonte foi concluída; não substitui verificação de instalação/assinatura no Pixel nem o teste end-to-end.
- O utilizador deve instalar por cima da versão existente, sem desinstalar nem limpar dados, para preservar sessão e preferências. Se o Android indicar conflito de assinatura, parar e reportar a mensagem exacta.
- Teste seguinte no Pixel: confirmar que a versão apresentada é 0.11.2; confirmar Acessibilidade activa e acesso a vídeos autorizado; gerar uma detecção e observar separadamente abertura da MERCUSYS, eventos de Acessibilidade, detecção e clique em tool_clip, e novo MP4 em DCIM/Halo/. A app apenas observa a exportação oficial; não cria cópias.


## 13.14 — teste real 0.11.2: PendingIntent abre feed em directo (20-12-2026)

### Resultado comunicado pelo utilizador
- A câmara gerou uma detecção de movimento.
- A MC210 Alert recebeu a notificação oficial MERCUSYS.
- A acção automática abriu a aplicação MERCUSYS, mas o ecrã apresentado foi o feed em directo.
- Não foi iniciado qualquer download e não foi observado novo MP4 em `DCIM/Halo/`.
- O utilizador não confirmou que o leitor de evento tenha sido aberto nem que `tool_clip` tenha sido localizado/accionado.

### Diagnóstico do código 0.11.2
- `MercusysNotificationListener` obtém apenas `source.contentIntent` e passa-o a `MercusysDownloadAutomation.launchPlaybackIfEnabled()`.
- `launchPlaybackIfEnabled()` persiste o evento pendente e envia esse PendingIntent oficial; não constrói um intent de reprodução, não fornece uma rota de playback e não consulta outro campo/action da notificação.
- `MercusysDownloadAutomationService` só procura `tool_clip` quando encontra simultaneamente os IDs `record_duration` ou `record_length` e `toolbar_in_bottom` no ecrã activo.
- Não existe navegação implementada do feed em directo para a gravação SD correspondente ao evento.
- Logo, o comportamento observado é compatível com a implementação actual: a abertura da MERCUSYS ocorreu, mas a navegação para o leitor de evento não aconteceu. O clique em `tool_clip` foi correctamente bloqueado pelo gate de segurança, que impede accionar controlos de clips no feed em directo.

### Conclusão
- **Falha confirmada antes do início do download:** o fluxo não alcançou o leitor de evento nem demonstrou a invocação do comando oficial `tool_clip`.
- Não é possível concluir que o motor de download SD falhou; não há evidência de que tenha sido chamado.
- Não enfraquecer o gate de segurança nem clicar num controlo homónimo no feed em directo.
- A próxima etapa de engenharia é auditar o conteúdo completo da notificação oficial (extras, actions e metadados não sensíveis do PendingIntent) e o encaminhamento interno da MERCUSYS para a reprodução do evento. Determinar se o PendingIntent varia por tipo de evento/estado da app e identificar uma rota oficial suportada para abrir a gravação SD correspondente.
- Instrumentar separadamente: recepção/deduplicação do evento; presença e envio do PendingIntent; nome da Activity/ecrã MERCUSYS activo; IDs de nós visíveis; detecção do leitor; localização e resultado do clique em `tool_clip`; novo item MediaStore em `DCIM/Halo/`.
- Não recolher nem registar tokens, MAC, OEM ID, deviceId, URLs temporários ou conteúdo privado. Não declarar exportação bem-sucedida sem MP4 novo em `DCIM/Halo/` e validação independente.


## 13.15 — auditoria da implementação PendingIntent 0.11.2 (20-12-2026)

### Código da MC210 Alert inspeccionado
- `MercusysNotificationListener.onNotificationPosted()` lê título/texto e classifica evento; obtém apenas `source.contentIntent` como acção original.
- `MercusysDownloadAutomation.launchPlaybackIfEnabled()` persiste epoch do evento e envia esse PendingIntent. Não define explicitamente Activity, action, data URI, extras ou destino de reprodução.
- A utilização de `ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED` em Android 14+ pede autorização de lançamento em background, mas não altera o destino encapsulado no PendingIntent.
- O serviço de Acessibilidade só prossegue quando recebe eventos de janela/conteúdo da MERCUSYS e encontra IDs de duração/comprimento e toolbar do leitor de evento.
- O feed em directo não satisfaz o gate; por isso, o serviço não acciona `tool_clip`. Esta é uma salvaguarda deliberada, não uma falha do motor SD.

### Próxima auditoria estática
- Criado workflow `.github/workflows/mc210-notification-to-playback-entry-audit.yml` para localizar, no APK oficial 2.4.931, todos os callsites de `setContentIntent`, `PendingIntent.getActivity/getActivities/getBroadcast`, `addAction`, construção de intents, extras e Activities de notificação/playback.
- Commit do workflow: `a132f6b2a3a6ba42d9c330e8ac8f3dcf6c132017`.
- Run GitHub Actions `50691715326`: estado **queued** na última consulta; ainda sem resultados nem conclusões.
- Não afirmar que existe deep link directo até inspeccionar o PendingIntent e a lógica interna que consome os extras.

### Critérios para a alteração seguinte
- Identificar se a notificação inclui identificador de dispositivo, hora, tipo de evento, record index, event ID ou outra referência que permita consulta determinística.
- Seguir o destino real do PendingIntent e os respectivos consumidores até ao pedido de lista/consulta de eventos SD.
- Se o PendingIntent oficial só abrir o feed, implementar a navegação através de APIs internas suportadas pela app apenas após identificar os parâmetros e o contrato; não fabricar extras nem escolher a gravação apenas por proximidade temporal sem validar dispositivo e evento.
- Manter o gate de segurança de `tool_clip` limitado ao leitor de evento. Registar o ecrã activo e o resultado de cada etapa, sem recolher credenciais ou identificadores sensíveis.


## 13.16 — primeira descoberta da rota interna de notificação para reprodução SD (20-12-2026)

### Auditoria concluída
- Workflow: `.github/workflows/mc210-notification-to-playback-entry-audit.yml`.
- Run `50691715326`: **success**; job `156420318055`.
- Artefacto ID `17392856938`, `mc210-notification-to-playback-entry-audit.zip`; SHA-256 `767dba1c0786834fb0987f61a2b82fdc2d178ca41fd645b81b6e1b701f1134f7`.
- Foram extraídos os contextos smali do APKM oficial 2.4.931 e a declaração de Activities do manifesto.

### Descobertas confirmadas
- O código FCM em `TapoFirebaseMessagingService` constrói um Intent para a notificação de evento com extras provenientes de `CloudMessageBean`, incluindo `time`, `deviceId`, `uuid` e `hasCloudVideo`; também surgem `msgId` e outros campos noutros ramos de notificação.
- O Intent é encapsulado num `PendingIntent.getActivity(...)` e associado à notificação com `setContentIntent(...)`. A implementação actual da MC210 Alert recebe este PendingIntent, mas não lê nem reutiliza os extras.
- O manifesto declara `com.tplink.iot.view.notification.NotificationClickHandleEventActivity` como Activity.
- Em `NotificationUtils` foi localizada uma via de tratamento de clique de notificação que:
  - distingue câmaras que não suportam reprodução SD e as encaminha para live view;
  - reconhece `DetectEventState`;
  - usa `NotificationMsgAttachmentBean.getChnId()`;
  - contém os extras `EXTRA_KEY_IS_SD_PLAYBACK`, `EXTRA_KEY_DEVICE_ID` e `record_time`;
  - regista explicitamente o fluxo de tratamento em `NotificationClickHandleEventActivity`.
- Esta é a primeira evidência estática directa de que a MERCUSYS possui um caminho de navegação de notificação para playback SD, em vez de depender sempre do feed live.

### Limites da evidência
- Os contextos exportados não fecham ainda a Activity exacta que recebe o PendingIntent FCM de deteção, nem a transformação entre `CloudMessageBean`, `NotificationMsgAttachmentBean`, `DetectEventState` e os argumentos da navegação.
- A presença de `uuid` no Intent FCM não prova que seja o identificador do clip SD; pode pertencer a outro subsistema.
- Não se deve fabricar um Intent nem copiar extras por tentativa. É necessário identificar o contrato completo e a origem dos dados de evento/attachment.
- Nenhuma alteração da app foi feita com base nesta pista; nenhum pedido à câmara/cloud foi executado.

### Auditoria de seguimento
- Criado workflow `.github/workflows/mc210-notification-playback-route-deep-audit.yml`.
- Commit do workflow: `b54442f61272d05f7e710212c717793c2978f397`.
- O workflow extrai os métodos integrais relevantes de `TapoFirebaseMessagingService`, `NotificationUtils` e `NotificationClickHandleEventActivity`, incluindo classes internas, e a declaração da Activity no manifesto.
- Próximo passo: analisar o artefacto desta execução, reconstruir o encadeamento FCM → Intent → Activity → lookup de evento SD → abertura do leitor. Só depois implementar a rota exacta na MC210 Alert, mantendo o gate de `tool_clip` e a observação read-only de `DCIM/Halo/`.


### Precisão adicional sobre a Activity do PendingIntent FCM
- A leitura do contexto smali de `TapoFirebaseMessagingService` confirma que o PendingIntent de notificação FCM de evento é construído explicitamente para `com.tplink.iot.view.notification.NotificationClickActivity`, não directamente para `NotificationClickHandleEventActivity`.
- A Activity `NotificationClickHandleEventActivity` aparece como parte do encaminhamento interno especializado em notificações de câmara, mas ainda não está provado se é iniciada directamente por `NotificationClickActivity`, por um router intermédio ou apenas em determinados tipos de evento.
- Assim, o destino inicial real do PendingIntent é agora conhecido; falta seguir o consumidor dos extras na `NotificationClickActivity` até à navegação SD. A auditoria focada deve incluir também essa classe e o modelo `CloudMessageBean`.


## 13.17 — auditoria aprofundada do construtor de Intent de notificação (20-12-2026)

### Auditoria concluída
- Workflow: `.github/workflows/mc210-notification-playback-route-deep-audit.yml`.
- Run `50693078210`: **success**; job `156424575858`.
- Artefacto ID `17393117668`, `mc210-notification-playback-route-deep-audit.zip`.
- SHA-256 do artefacto: `32e0b8a6fa409e81089b1df5d3d7a256bc62596f8d206274c51dd9e957de9b98`.
- O artefacto contém os métodos integrais relevantes de `TapoFirebaseMessagingService`, `NotificationUtils` e `NotificationClickHandleEventActivity`, incluindo classes internas.

### Nova ligação encontrada
- No caminho em que a app está em primeiro plano, o callback de clique de notificação em `TapoFirebaseMessagingService` chama `com.tplink.iot.view.notification.a2.b(Activity, CloudMessageBean)` para obter o Intent de destino.
- Se o método devolver Intent, a app inicia-o com `Activity.startActivity(intent)`; se devolver null, não inicia navegação.
- Isto identifica o construtor central do Intent, ainda não exportado na auditoria anterior.
- O método recebe o DTO integral `CloudMessageBean`; portanto, a navegação não depende apenas do texto/título da notificação, mas de dados estruturados da mensagem.
- A classe `NotificationClickHandleEventActivity` continua a conter a lógica de encaminhamento especializado de notificações de câmara, incluindo o caminho SD identificado na secção 13.16.

### Limitações
- O artefacto não contém o ficheiro smali de `a2` nem a classe `NotificationClickActivity`; a tentativa de exportação por nomes directos não as capturou.
- Ainda não está fechado o conteúdo de `a2.b`, o ramo de notificação em background, nem o encadeamento entre `NotificationClickActivity` e `NotificationClickHandleEventActivity`.
- Não implementar navegação por tentativa nem assumir que os campos FCM `time`, `deviceId`, `uuid` são suficientes para reproduzir o contrato de navegação SD.

### Auditoria seguinte
- Criado workflow `.github/workflows/mc210-notification-intent-builder-audit.yml`.
- Commit `28f40f4c238f6f1a112f9657db8d2405060aa6d6`.
- Run `50693905738` foi criado e estava `queued` na última consulta.
- Objectivo: localizar por referência de classe e callsites o construtor `a2.b`, a Activity `NotificationClickActivity`, o DTO `CloudMessageBean` e as ligações a `NotificationClickHandleEventActivity`; extrair métodos integrais e a declaração relevante do manifesto.
- Próximo passo: analisar esse artefacto; reconstruir separadamente os ramos app foreground/background e só então alterar o PendingIntent ou a navegação da MC210 Alert.



## 13.18 — auditoria integral do construtor de Intent e consumidor da notificação (20-12-2026)

### Auditoria concluída
- Workflow: `.github/workflows/mc210-notification-intent-builder-audit.yml`.
- Run `50693905738`: **success**; job `156427198407`.
- Artefacto ID `17393507299`, `mc210-notification-intent-builder-audit.zip`; SHA-256 `e21062a9452e18a15785f46e0f85f9cee83f4c0fa43b2a87a00daabf6722dbe4`.
- Artefacto descarregado e extraído no ambiente de trabalho em `/mnt/data/mc210-notification-intent-builder-audit/`.
- Foram obtidos os ficheiros smali integrais de `a2`, `NotificationClickActivity`, `NotificationClickHandleEventActivity`, `NotificationUtils`, `CloudMessageBean` e referências/callgraph.

### Contrato confirmado do ramo genérico Tapo
- `NotificationClickActivity.aa()` lê o Intent recebido, reconstrói um `CloudMessageBean` através de `U9(Intent)` e exige `messageType` não vazio.
- A reconstrução lê, entre outros, os campos `msgId`, `title`, `content`, `msgType`, `time`, `deviceId`, `alias`, `uuid`, `hasCloudVideo`, `chnId`, `record_id` e outros metadados opcionais.
- `NotificationClickActivity.S9(Activity, CloudMessageBean)` distingue o estado da aplicação:
  - com a aplicação considerada viva, chama `a2.b(Activity, CloudMessageBean)`; se receber Intent, inicia-o; se receber null, não navega;
  - com a aplicação não viva, chama `X9(Context, CloudMessageBean)`, que prepara o arranque da aplicação e conserva a mensagem para processamento posterior.
- `a2.b` cria um Intent explícito e selecciona a Activity conforme o ordinal de `EnumMsgSubscribeType`. Alguns ramos encaminham para `NotificationClickHandleEventActivity`; outros para Activities diferentes ou devolvem null.
- Em ramos específicos, o builder transporta `fcm_device_id`, `fcm_event_time`, `fcm_robot_record_index` e outros campos. Não é correcto assumir que todos os tipos de notificação usam o mesmo ramo ou extras.
- A classe `NotificationClickHandleEventActivity` tem uma via de reprodução CloudVideo: o método `We(...)` chama `TapoPlaybackAndDownloadActivity.ld(...)`. Esta via não prova, por si só, a abertura de playback SD.

### Rota SD encontrada em NotificationUtils — distinção importante
- O método `NotificationUtils.P1(...)` contém uma rota explícita para uma notificação cujo estado é `DetectEventState`.
- Se `isEventFinish()` e `isVideoReady()` forem verdadeiros, cria a navegação de playback através de `CamRouterUtil` e acrescenta:
  - `EXTRA_KEY_DEVICE_ID` com o dispositivo do attachment;
  - `EXTRA_KEY_IS_SD_PLAYBACK=true`;
  - `record_time` com o timestamp do evento.
- Se o evento ainda não estiver concluído/pronto, ou se o dispositivo não suportar playback SD, encaminha para live view.
- Esta implementação demonstra que existe um contrato oficial de navegação SD baseado em estado do evento e attachment; **não demonstra ainda que o clique FCM de movimento/pessoa chega a este método**. A ligação entre o ramo FCM, o attachment, a consulta de estado e `P1` permanece por provar.
- Não reutilizar `a2.b` nem chamar `NotificationClickHandleEventActivity` cegamente: o ramo de CloudVideo e o ramo de playback SD são distintos.

### Conclusão técnica
- A causa da falha 0.11.2 continua localizada antes do leitor: o PendingIntent recebido pela MC210 Alert abre o feed live e a implementação actual não traduz a notificação para o contrato de navegação SD.
- A auditoria fecha a reconstrução do DTO e a separação foreground/background do ramo genérico, mas não fecha a Activity específica do componente MERCUSYS nem a ligação FCM → `NotificationUtils.P1`.
- Não foi alterado código da app nem gerada APK nesta auditoria. O gate de `tool_clip` e o observador read-only de `DCIM/Halo/` permanecem inalterados.

## 13.19 — auditoria da Activity de notificação do componente MERCUSYS (20-12-2026)

- Criado workflow `.github/workflows/mc210-mercusys-component-notification-route-audit.yml`.
- Commit: `fbe03a02d535abb8410893becb29e0afd08490dd`.
- Run GitHub Actions: `50695127439`.
- Objectivo: inspeccionar especificamente `com.tplink.mercusys.component.notification.view.NotificationClickActivity`, as classes do mesmo componente, o router Tapo `NotificationClickActivity`, o modelo `CloudMessageBean`, `EnumMsgSubscribeType` e os callsites de PendingIntent/FCM.
- Estado na última consulta: **in_progress**; job `156431055176`, ainda no checkout. Não há artefacto nem resultado técnico desta auditoria até à conclusão do job.
- Próximo passo: analisar o artefacto; identificar a Activity que o PendingIntent de evento abre realmente no ramo MERCUSYS, mapear os valores concretos de `msgType` para o selector `a2.b` e seguir o ramo de arranque a frio. Só depois determinar se é possível construir, a partir dos campos recebidos pela MC210 Alert, uma navegação oficial e determinística para playback SD.



## 13.20 — causa temporal do encaminhamento FCM para live view (20-12-2026)

### Rota oficial reconstruída
- O PendingIntent de notificações de câmara é encaminhado para a Activity de clique de notificação. No ramo de eventos de câmara, a lógica genérica converte a mensagem para `CloudMessageBean` e encaminha para `NotificationClickHandleEventActivity`.
- Para `CAMERA_MOTION` e `CAMERA_PERSON_DETECTED`, o selector `a2.b(Activity, CloudMessageBean)` escolhe `NotificationClickHandleEventActivity` e o helper `a2.g(Intent, CloudMessageBean)` acrescenta:
  - `fcm_device_id`;
  - `fcm_event_time`;
  - `fcm_uuid`;
  - `fcm_has_cloud_video`;
  - `msg_id`;
  - metadados opcionais como `chn_id`, `ext_data`, identificadores de hub/NVR.
- `NotificationClickHandleEventActivity.onCreate()` lê estes extras, converte `fcm_device_id` para MD5, interpreta `fcm_event_time` como epoch seconds (a comparação posterior divide `System.currentTimeMillis()` por 1000) e chama o processamento do evento.
- Para câmaras, `handleNotificationEvent` chega a `cf(device, msgType)`; quando não se trata de uma excepção de bateria, chama `Md(device, msgType)`.

### Política temporal que explica o teste 0.11.2
- `Md(device, msgType)` reconhece explicitamente `MOTION`, `PERSON_DETECTED` e vários outros tipos de evento.
- Antes de consultar gravação, calcula a diferença entre a hora actual e o timestamp FCM. Se a diferença absoluta for inferior a **15 segundos**, abre a vista live através de `bf(deviceIdMD5)` e termina o processamento.
- Se o evento tiver mais de 15 segundos:
  - quando `uuid` é válido e `fcm_has_cloud_video=true`, segue o caminho CloudVideo;
  - caso contrário, chama `qe(device, msgType, true)` para consultar o estado SD.
- `qe` obtém um segundo limite, `sdCardPlaybackLimitTime`, através de `Lll/a0.l0(deviceIdMD5)`. Para os tipos de evento de movimento/pessoa, se a idade do evento ainda for inferior a esse limite, ou se a condição adicional `NotificationUtils.a3(agentHubId, extData)` se verificar, volta a abrir live view.
- Só fora dessas condições prossegue a consulta de `CommonCameraRepository`/estado do cartão SD e respectivos callbacks.
- A causa do resultado observado na 0.11.2 é, portanto, compatível com a própria política oficial: a automatização lançou a notificação imediatamente e a MERCUSYS encaminhou intencionalmente um evento muito recente para live view. O botão `tool_clip` não foi alcançado.

### Consequências de engenharia
- Não basta atrasar 15 segundos: há um segundo limite por dispositivo, ainda por resolver estaticamente, e uma condição adicional relacionada com hub/extData.
- Não se deve fixar um atraso arbitrário nem assumir que o ramo posterior à consulta SD abre sempre o leitor correcto.
- O caminho mais seguro é reproduzir a política temporal oficial, preservar todos os campos da mensagem FCM e só prosseguir para `tool_clip` quando a Activity mostrar efectivamente o leitor SD e a gravação corresponder à câmara e ao timestamp do evento.
- A rota `NotificationUtils.P1(...DetectEventState...)` identificada em auditoria anterior é uma via distinta de navegação a partir de mensagens/attachments do centro de notificações; não é prova de que o PendingIntent FCM a invoque.
- Não houve alteração de código da MC210 Alert nem build nesta fase.

### Auditoria de seguimento
- Criado workflow `.github/workflows/mc210-notification-sd-playback-timing-audit.yml`.
- Commit: `6d7b7bcbebcc630087ddb0e5737353f47289d8d5`.
- Objectivo: determinar o valor/origem de `sdCardPlaybackLimitTime`, a condição `NotificationUtils.a3` e o comportamento dos callbacks da consulta SD, incluindo o destino final.
- Na última consulta ainda não existia uma execução GitHub Actions associada ao commit; o workflow está presente na branch, mas não há resultados desta auditoria.



### Precisão sobre as duas Activities de clique
- A Activity `com.tplink.mercusys.component.notification.view.NotificationClickActivity` existe no APK e tem um parser próprio de `NotificationMessageBean`; a auditoria não encontrou referência directa a esta classe nos callsites FCM `setContentIntent` analisados.
- O construtor de notificações FCM de eventos de câmara exportado em `TapoFirebaseMessagingService` cria explicitamente o PendingIntent para `com.tplink.iot.view.notification.NotificationClickActivity`, com extras `msgType`, `msgId`, `time`, `deviceId`, `uuid` e `hasCloudVideo`.
- Para o fluxo de deteção MC210, a rota que está efectivamente sustentada pela evidência estática é, portanto: FCM PendingIntent → `com.tplink.iot.view.notification.NotificationClickActivity` → `a2.b` → `NotificationClickHandleEventActivity` → política `Md/qe`. A Activity do componente MERCUSYS não deve ser escolhida como destino alternativo sem nova evidência.


## 13.21 — valor efectivo do limite SD e callbacks da rota FCM (20-12-2026)

### Auditoria concluída
- Workflow: `.github/workflows/mc210-notification-sd-playback-timing-audit.yml`.
- Run `50696137120`, job `156434232564`: **success**; todas as etapas concluídas.
- Commit analisado: `6d7b7bcbebcc630087ddb0e5737353f47289d8d5`.
- Artefacto ID `17393763474`, `mc210-notification-sd-playback-timing-audit.zip`.
- SHA-256: `3bc6518543fddeed1c4c3326e286de80ab8eba9b1bfdc0ee5cff131e8af8d3bd`.
- O artefacto foi descarregado e inspeccionado em `/mnt/data/mc210-notification-sd-playback-timing-audit/`.

### Limite secundário resolvido
- A classe `ll/a0`, método `l0(deviceIdMD5)`, devolve um limite em segundos:
  - **15 segundos** quando `b1(deviceIdMD5)` ou `R1(deviceIdMD5)` é verdadeiro;
  - **60 segundos** nos restantes casos.
- `b1` consulta o `CameraComponent` da câmara e devolve verdadeiro quando existe o componente `BATTERY`.
- `R1` consulta o mesmo `CameraComponent` e devolve verdadeiro quando `isSupportPlaybackV6()` é verdadeiro.
- Assim, o segundo limite é **15 s para câmaras com componente BATTERY ou com Playback V6; 60 s para as restantes**. Não é uma preferência configurável nem um valor arbitrário.
- `NotificationClickHandleEventActivity.Fd(deviceIdMD5)` compara a idade do evento, em segundos, com esse limite e devolve verdadeiro apenas quando a idade é estritamente superior ao limite.
- O método que consulta o estado SD usa esta condição para decidir se pode prosseguir para playback; a resposta de estado SD e as restantes condições continuam a determinar o destino final.

### Condição adicional de hub
- `NotificationUtils.a3(agentHubId, extData)` devolve verdadeiro quando `extData` está vazio e `a2.d(agentHubId)` também é verdadeiro.
- `a2.d` cria `z81/f(agentHubId)` e devolve a negação de `z81/f.b()`. A semântica interna de `z81/f.b()` não foi exportada nesta auditoria; por isso, ainda não se pode afirmar quando esta condição adicional se aplica à MC210 autónoma.
- Quando a condição `a3` se verifica, a rota pode continuar a preferir live view mesmo depois de ultrapassado o limite temporal. Não remover nem contornar esta salvaguarda por tentativa.

### Implicações para a MC210 Alert
- Um atraso fixo de 15 segundos não é suficiente. Um atraso superior a 60 segundos ultrapassaria ambos os limites temporais conhecidos, mas **não garante** playback SD: continuam a existir a condição `a3`, o estado real do cartão SD, a disponibilidade do evento e o ramo CloudVideo quando `uuid`/ `hasCloudVideo` o determinam.
- A MC210 Alert deve preservar o PendingIntent e todos os dados oficiais da mensagem; não deve construir um Intent incompleto nem forçar flags de capacidade.
- Não avançar para `tool_clip` sem confirmar que a MERCUSYS abriu o leitor SD correspondente ao evento e à câmara. O observador de `DCIM/Halo/` continua estritamente read-only.
- **Não foi alterado código nem produzida APK nesta auditoria.** Não existe ainda prova end-to-end de exportação automática.

### Seguimento necessário
- Auditar `z81/f.b()` e os respectivos dados de entrada para fechar a condição `a3`, sem expor identificadores da câmara.
- Depois, decidir se a estratégia mais segura é aguardar além do limite máximo conhecido e deixar a MERCUSYS aplicar a sua própria lógica, ou se existe uma rota oficial que consulta directamente o estado do evento.
- Qualquer alteração deve manter o gate de leitor SD, o clique exclusivo em `tool_clip` e a confirmação de novo MP4 em `DCIM/Halo/`.


### Auditoria complementar da condição de hub
- Workflow criado: `.github/workflows/mc210-notification-hub-gate-audit.yml`.
- Commit: `d4965552f2624f874cee72156174def2e5875ddf`.
- Run `50697330071`, job `156438056406`: **in_progress** na etapa de checkout, sem resultados técnicos ainda.
- Objectivo: exportar `z81/f`, os seus chamadores e a lógica que determina se `agentHubId` activa a excepção de live view; confirmar também a origem dos campos de hub/extData no caminho FCM.


## 13.22 — semântica efectiva do gate `agentHubId/extData` (21-12-2026)

### Auditoria concluída
- Workflow: `.github/workflows/mc210-notification-hub-gate-audit.yml`.
- Run `50697330071`, job `156438056406`: **success**.
- Commit analisado: `d4965552f2624f874cee72156174def2e5875ddf`.
- Artefacto ID `17394249421`, SHA-256 `7054cbed768148f3c4508705b9125d9a2b63ae7ce5a0facd527729393180a82f`; descarregado e inspeccionado em `/mnt/data/mc210-notification-hub-gate-audit/`.

### Semântica de `NotificationUtils.a3`
- A rota FCM copia separadamente `agent_hub_device_id` e `ext_data` do `CloudMessageBean` para o Intent; `NotificationClickHandleEventActivity` lê esses extras em campos distintos.
- No ramo SD de `qe`, `NotificationUtils.a3(agentHubId, extData)` recebe precisamente esses dois campos.
- `a3` só pode devolver true quando `extData` é nulo/vazio e `a2.d(agentHubId)` devolve true.
- `a2.d` instancia `z81.f` (`ExtDataResolver`) passando-lhe o valor de `agentHubId`, e devolve a negação de `z81.f.b()`.
- `ExtDataResolver` divide a cadeia recebida por `;`, interpreta cada elemento `chave=valor` e só altera o estado `vod_status` se encontrar essa chave. O estado começa em true e só permanece true se o valor for exactamente `"1"`.
- Portanto, para um `agentHubId` normal (identificador simples, sem pares `chave=valor`), o parser não encontra `vod_status`, mantém o valor predefinido true e `a2.d` devolve false. Se `extData` for não vazio, `a3` também devolve false sem analisar o identificador.
- A excepção só se activa com `extData` vazio e um valor no campo `agent_hub_device_id` que, contra a semântica nominal do campo, contenha dados parseáveis com `vod_status` diferente de `1`. Não há evidência de que isso ocorra na notificação de uma MC210 autónoma.
- A auditoria estática não revela o valor concreto dos campos enviados pelo backend para a câmara Hall; essa confirmação exigiria telemetria segura em runtime. Não registar nem publicar IDs reais.

### Consequência para o agendamento
- Para deteções CAMERA_MOTION/PERSON_DETECTED, o primeiro ramo live-view termina aos 15 s. O limite SD secundário é 15 s para BATTERY/Playback V6 e 60 s para as restantes câmaras.
- A excepção `a3` não é um bloqueio geral por existir um hub; depende da combinação acima.
- Um lançamento automático após **65 segundos** excede ambos os limites temporais conhecidos, mas continua a ser apenas uma estratégia de entrada. O PendingIntent oficial conserva a decisão da MERCUSYS, incluindo o ramo CloudVideo se `hasCloudVideo`/UUID o determinarem.
- O serviço de Acessibilidade deve continuar a exigir o leitor de evento SD e toolbar, e só então accionar `tool_clip`. Não alargar o selector a live view ou a qualquer ecrã genérico.
- O utilizador continua a receber a notificação espelhada imediatamente; apenas o lançamento automático do PendingIntent oficial é diferido. Um toque manual do utilizador mantém a acção oficial original.
- Não se deve apresentar o atraso como garantia de exportação. Falta validar no Pixel que a rota diferida abre o leitor SD da gravação exacta e que a exportação gera um novo MP4 em `DCIM/Halo/`.

### Estado
- Auditoria da condição de hub concluída; sem evidência de que bloqueie a MC210 autónoma quando `agentHubId` é um identificador normal.
- Próxima implementação proposta: diferir o envio automático do PendingIntent oficial em 65 s, manter o gate de leitor e o observador read-only, actualizar a versão e executar build/validação.


## 13.23 — implementação 0.11.3: lançamento diferido da rota oficial (21-12-2026)

### Alterações de código
- `MercusysDownloadAutomation` deixa de enviar imediatamente o PendingIntent original. Agenda o envio no Handler principal após **65.000 ms**, ultrapassando o maior limite temporal SD conhecido (60 s) e também o ramo live-view inicial (15 s).
- O PendingIntent é o mesmo objecto fornecido pela notificação MERCUSYS; a MC210 Alert não constrói Intent próprio nem remove/substitui os extras oficiais. A decisão final entre CloudVideo, playback SD ou outro ramo continua a pertencer à MERCUSYS.
- O estado `KEY_PENDING` só passa a true no momento do envio diferido, para impedir que alterações de interface anteriores ao lançamento accionem prematuramente `tool_clip`.
- Mantida deduplicação por epoch e exclusão de segundo evento enquanto existe um agendamento/exportação em curso. Agendamentos antigos são limpos após 120 s; o PendingIntent não é enviado tardiamente após expirar.
- A notificação espelhada da MC210 Alert continua imediata e mantém o PendingIntent original para toque manual. Só a tentativa automática é diferida.
- O serviço de Acessibilidade mantém intactos os gates de IDs do leitor de evento e toolbar; não se altera a pesquisa/clique em `tool_clip`.
- `MercusysMediaImporter` mantém-se observador read-only de `DCIM/Halo/`; não copia, move, renomeia ou elimina ficheiros.
- `MainActivity` passa a mostrar a versão instalada através de PackageManager, evitando nova discrepância entre cabeçalho e definições Android; o texto de estado explica a espera de 65 s e a permissão de vídeo descreve a observação de `DCIM/Halo`, não cópia.
- Versão incrementada para `versionCode=14`, `versionName=0.11.3`.

### Limitações conhecidas
- O agendamento de 65 s é em memória (Handler). Se o processo da MC210 Alert for terminado pelo Android antes do disparo, o PendingIntent não é recuperado; o estado persistido expira e não é reproduzido tardiamente. É uma tentativa best-effort, não um agendamento durável.
- A auditoria estática não revela os valores reais de `agent_hub_device_id`, `ext_data` ou `hasCloudVideo` recebidos para a Hall. A navegação oficial pode, portanto, continuar a escolher CloudVideo ou outro destino; o gate da Acessibilidade deve impedir qualquer clique fora do leitor de evento.
- A build 0.11.3 ainda tem de compilar e ser inspeccionada. Mesmo com build success, só o teste real no Pixel pode validar: espera, abertura da gravação SD correspondente, clique `tool_clip`, MP4 novo em `DCIM/Halo/`.


### Build 0.11.3 — concluída
- Run GitHub Actions `50698901436`: **success**; Debug e Release concluídos.
- Commit de build: `f9c28e9aa21ba6ef2cfb5490c11ef9cc63209280` (inclui a recuperação de estado após recriação do processo).
- Artefacto Release assinado: ID `17396035542`, `mc210-alert-release-signed`.
- Artefacto Debug: ID `17395287877`.
- APK Release descarregado e validado em `/mnt/data/mc210-alert-0.11.3-final/app-release.apk`.
- Tamanho: 43.080 bytes.
- SHA-256: `600311def22e8a8e2cf91b208f43697b3b24403edf59dedf1deb3f55e9c72f95`.
- Manifesto binário confirma `versionName=0.11.3`, pacote `org.mc210alert.poc`, Activity principal, NotificationListenerService e AccessibilityService.
- DEX confirma a presença do atraso de 65.000 ms e da limpeza de agendamentos perdidos após recriação do processo.
- A etapa `Build signed release APK` e a publicação do artefacto terminaram com sucesso. O APK foi gerado pela configuração Release assinada do workflow.
- O commit posterior `10a55e575a83414dffdd97938d90e9a02ca4d886` só acrescenta comentário no Gradle para identificar a finalidade da versão; não altera código nem configuração funcional.
- **Não testado no Pixel.** A versão 0.11.3 está compilada; a exportação automática continua por validar em condições reais.


## 13.24 — diagnóstico da interface de Reprodução após teste 0.11.3 (21-12-2026)

### Resultado real no Pixel
- O utilizador confirmou que a 0.11.3 abre a aplicação MERCUSYS em Reprodução e reproduz a gravação correspondente ao evento.
- Não surge qualquer ficheiro novo em `DCIM/Halo/`.
- Isto confirma a entrada na rota de Reprodução, mas **não confirma** que o serviço de Acessibilidade tenha reconhecido o leitor de evento, encontrado `tool_clip` ou accionado o gestor oficial de clips.
- Não classificar ainda o problema como falha do motor SD: a cadeia de execução pode estar a parar antes do clique.

### Alterações de diagnóstico preparadas para 0.11.4
- O serviço passa a registar, enquanto existe evento pendente, a janela activa, a classe da raiz, a presença dos IDs `record_duration`, `record_length` e `toolbar_in_bottom`, e a quantidade/visibilidade/estado/clicabilidade de `tool_clip`.
- Passa também a inspeccionar as janelas interactivas pertencentes exclusivamente a `com.mercusys.halo`, além da janela activa. A configuração de Acessibilidade activa `flagRetrieveInteractiveWindows`.
- Mantém-se a salvaguarda: só executa `ACTION_CLICK` quando encontra pelo menos um dos IDs de duração/comprimento, a toolbar e um `tool_clip` visível e activo. Não clica em live view nem em controlos genéricos.
- O objectivo desta versão é distinguir inequivocamente: raiz indisponível; janela/ID não reconhecido; botão ausente/inactivo; clique recusado; ou clique aceite pelo Android.
- Versão de diagnóstico proposta: `0.11.4`, `versionCode=15`.

### Critério do próximo teste
- Depois de instalar a build de diagnóstico, provocar uma única deteção e deixar a MERCUSYS abrir Reprodução.
- Recolher os registos `MC210AutoDownload` do Android (por exemplo, através de `adb logcat -s MC210AutoDownload:I`) e verificar se aparece a linha de clique aceite.
- Se o botão for accionado, seguir a resposta do gestor de clips e a publicação do MP4 em `DCIM/Halo/`; se os IDs não forem encontrados, corrigir o reconhecimento com base na hierarquia real observada, sem adivinhar IDs nem alargar o clique.
- A observação de `DCIM/Halo/` continua read-only. Não se copia, move, renomeia ou elimina qualquer ficheiro.
- **A exportação automática continua não demonstrada.** Esta alteração de diagnóstico não é apresentada como correcção funcional.


## 13.25 — diagnóstico real 0.11.4 e correcção do gate Accessibility (21-12-2026)

### Resultado do teste no Pixel 10 Pro
- O PendingIntent oficial foi enviado após 65.000 ms.
- A janela MERCUSYS evoluiu para o leitor de reprodução: a toolbar ficou visível e foi encontrado exactamente um nó `tool_clip`.
- Às 18:45:33, `tool_clip` estava visível e clicável, mas ainda desactivado.
- Às 18:45:38, o mesmo nó passou a `visible=true`, `enabled=true`, `clickable=true`, com `toolbar=true`.
- Em todas as observações, `record_duration=false` e `record_length=false`.
- O gate da 0.11.4 exigia `record_duration || record_length`; por isso rejeitou o leitor mesmo no instante em que o botão estava pronto. Não existe registo de tentativa de `ACTION_CLICK`; não se pode atribuir a falha ao gestor SD nem ao motor de exportação.
- Poucos segundos depois, a árvore deixou de expor toolbar e `tool_clip`, pelo que a janela útil para o clique foi curta.

### Correcção aplicada
- Removida a dependência dos IDs `record_duration` e `record_length`, que não são publicados na árvore Accessibility desta versão da MERCUSYS.
- O gate mantém quatro condições estritas: raiz do pacote oficial MERCUSYS, toolbar de reprodução visível, exactamente um nó `tool_clip`, e esse nó visível, enabled e clickable.
- O clique só é tentado no nó `tool_clip` que satisfaz todas as condições; a rotina existente continua a procurar um ancestral clicável até cinco níveis e só marca o evento como clicado se `performAction(ACTION_CLICK)` devolver sucesso.
- Foi acrescentado log explícito quando o gate recusa o clique.
- A mudança não altera autenticação, navegação, PendingIntent, motor de exportação, nem a pasta de destino `DCIM/Halo/`.
- Commit de código: `d12d9957313ce5f42c35d6a8f2cbcf9a0f487818`.
- Estado: correcção de código submetida; aguarda build e novo teste real no Pixel. A exportação automática continua por demonstrar.


## 13.26 — build 0.11.5 e decisão de arquitectura: integração directa do motor SD (21-12-2026)

### Build 0.11.5
- Workflow GitHub Actions: run `50873239307`; job `build`: **success**.
- Artefacto Release assinado: ID `17468569724`, `mc210-alert-release-signed`.
- APK extraído de `app-release.apk`; SHA-256: `c67b9643c15420f0279b454777d150d6adab6dbcec4480bf60f10f26d45f7a89`.
- O DEX inclui a correcção do gate: já não exige `record_duration` ou `record_length`; exige a toolbar e exactamente um `tool_clip` visível, activo e clicável, e só regista o evento quando `ACTION_CLICK` é aceite.
- Build concluída não equivale a teste no Pixel. A 0.11.5 ainda precisa de validação real do clique e da criação de um MP4 novo em `DCIM/Halo/`.

### Decisão de arquitectura aprovada
- O utilizador aprovou como solução final a integração directa do motor oficial de exportação SD da MERCUSYS na MC210 Alert.
- A integração directa passa a ser a arquitectura-alvo; a automação por Accessibility/`ACTION_CLICK` na 0.11.5 é tratada como ponte de validação e contingência, não como dependência estrutural da solução final.
- Reutilizar apenas os componentes oficiais estritamente necessários ao ciclo SD: preparação do pedido/intervalo, selecção de motor por capacidades reais do dispositivo, broker de sessão, negociação GetDownload, transporte de media, demultiplexação, sink/writer MP4, callback de conclusão e promoção do ficheiro para o destino público.
- Não forçar selecção de motor nem flags de capacidade; manter a selecção oficial baseada no modelo e nas capacidades efectivas da MC210.
- Não incorporar a UI MERCUSYS como requisito, nem simular toques por coordenadas. A aplicação deverá correlacionar a notificação oficial com o evento SD correcto e invocar o motor através de uma camada isolada.
- Preservar a autenticação e os identificadores internos em armazenamento seguro; nunca registar tokens, credenciais, MAC, OEM ID, deviceId ou parâmetros temporários de sessão.
- O destino final mantém-se `DCIM/Halo/`; não copiar para `DCIM/MC210/`, não duplicar, mover ou modificar ficheiros já exportados pela MERCUSYS.
- A integração deve respeitar as licenças e os limites de redistribuição do SDK/binário oficial. Antes de portar classes internas, avaliar se existe API pública/SDK distribuível; se não existir, preferir uma ponte mínima e isolada, sem copiar indiscriminadamente código proprietário.
- Critérios de aceitação: evento correcto correlacionado; pedido SD aceite; transferência concluída; MP4 válido, integral e reproduzível; ficheiro publicado em `DCIM/Halo/`; funcionamento em segundo plano/ecrã bloqueado; recuperação segura de falhas e deduplicação.

### Plano técnico imediato
1. Mapear as classes e interfaces mínimas do motor SD e as dependências transitivas, com inventário de APIs públicas, classes internas, permissões e componentes Android.
2. Determinar como a MC210 é classificada pelo selector oficial e quais os parâmetros/capacidades reais necessários, sem assumir antecipadamente `Lpc1/f0` ou `Lpc1/j`.
3. Definir uma camada `MercusysSdExportEngine` independente da UI, com adaptadores para autenticação, pedido, sessão, callbacks, cancelamento e destino de ficheiro.
4. Implementar primeiro uma prova de conceito controlada que exporte um clip escolhido explicitamente; só depois ligar a correlação automática FCM → evento SD → exportação.
5. Manter Accessibility como fallback temporário até a integração directa passar os mesmos testes end-to-end; depois remover a dependência da UI se a via directa for estável.

### Estado
- A arquitectura foi aprovada; a integração directa ainda não foi implementada nem testada.
- A build 0.11.5 está concluída, mas aguarda teste real no Pixel.
- **Não declarar a exportação automática funcional** até existir um MP4 novo, integral e reproduzível em `DCIM/Halo/`.


## 13.27 — resultado do teste 0.11.5 e correcção do alvo de exportação (21-12-2026)

### Resultado comunicado pelo utilizador
- O teste chegou ao ecrã da MERCUSYS aberto pelo ícone de tesoura no vídeo reproduzido.
- Esse ecrã é o fluxo de criação de um excerto (*Clip*); para concluir seria ainda necessário seleccionar um intervalo e tocar em **Clip & Descarregar**.
- Não foi criado qualquer MP4 em `DCIM/Halo/`.
- Portanto, o teste 0.11.5 **não demonstrou exportação**, embora tenha demonstrado que o `ACTION_CLICK` no controlo `tool_clip` foi aceite e abriu o fluxo de clip.

### Novo alvo funcional
- O utilizador identifica como fluxo preferido o menu de três pontos à direita do vídeo reproduzido, seguido da opção **Download**.
- Objectivo: descarregar a gravação/evento integral, sem recorte manual, desde que a opção oficial efectivamente exporte o vídeo completo.
- Esta interpretação ainda carece de confirmação por inspecção do listener/menu e de um teste manual controlado na aplicação MERCUSYS. Não assumir que o menu é sempre visível, que a opção está disponível para todos os eventos, ou que o resultado é necessariamente um único MP4 integral.

### Próxima auditoria obrigatória antes de nova build
1. Inspeccionar a hierarquia Accessibility do leitor e identificar o ID do botão de overflow (três pontos), o menu/popup e o ID/texto/handler da opção **Download**.
2. Seguir estaticamente o listener dessa opção no APKM 2.4.931 até ao método de exportação; determinar se chama o gestor de downloads SD já mapeado, um downloader diferente, ou uma exportação CloudVideo.
3. Confirmar se a acção exporta a gravação completa e como o gestor reporta conclusão, falha e destino.
4. Substituir a automação de `tool_clip` por uma sequência estritamente limitada ao leitor de evento correcto: abrir overflow, aguardar menu, seleccionar Download; não clicar em itens por coordenadas nem em menus de contexto não identificados.
5. Manter observação read-only de `DCIM/Halo/`; não copiar nem mover ficheiros. Só marcar o evento como concluído após confirmação observável do MP4 final.
6. Fazer build apenas depois de os identificadores e a sequência estarem confirmados por análise estática e/ou diagnóstico de Accessibility. Testar no Pixel com evento real.

### Estado
- `tool_clip` está agora classificado como fluxo de recorte, não como acção de download integral.
- A versão 0.11.5 não deve ser considerada funcional para exportação automática.
- A arquitectura-alvo continua a ser a integração directa do motor oficial de exportação SD; a automação do menu **Download** é uma ponte de validação/contingência, não substitui essa integração.


### Auditoria estática dedicada iniciada
- Foi criado o workflow `.github/workflows/mc210-full-download-menu-audit.yml` para analisar especificamente o menu de exportação integral da MERCUSYS 2.4.931.
- O workflow extrai os recursos XML completos relevantes (menus, layouts, strings e IDs) e métodos DEX que referenciam Download, overflow/menu e controlos de reprodução; verifica previamente o SHA-256 conhecido do APKM.
- Commit do workflow: `3f6a15835d45b5b3e881d9e806a12295abda9ec9`.
- Run: `50899343673`; job `157115483459`; estado na última consulta: **queued**.
- Artefacto esperado: `mc210-full-download-menu-audit`. Ainda não há resultados desta auditoria e nenhuma nova APK foi produzida.
