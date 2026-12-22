## 13.28 — resultados da auditoria estática do menu Download (21-12-2026)

### Execução da auditoria
- Workflow `.github/workflows/mc210-full-download-menu-audit.yml`: run `50899343673`; job `157115483459`; **success** em todos os passos, incluindo extracção do APK, descodificação de recursos, análise DEX e publicação do artefacto.
- Artefacto `mc210-full-download-menu-audit`: ID `17480566633`; SHA-256 do ZIP `2bf2f35db4e9bfc732f8065e3366e40c2c58e79f388b7eeee8e409da66d6bbdf`.
- O artefacto contém XMLs descodificados e índices/métodos DEX. A auditoria confirma que os recursos oficiais distinguem o menu de acções SD do menu de acções Cloud.

### Identificação de menus relevantes
- O recurso `layout_sd_itemmore_action_pad.xml` contém um menu contextual SD com `tv_download`, texto `@string/memory_download` (**Download**), e `tv_change_type`, texto `@string/correct_event_type`.
- O recurso `layout_cloud_itemmore_action_pad.xml` também contém um item `tv_download`, mas pertence ao menu contextual Cloud e não deve ser confundido com o menu SD.
- O recurso `layout_playback_more_action_menu(_pad).xml` é outro menu, de opções gerais de Reprodução (filtro, selecção/edição em lote e guardar automaticamente no telefone); não é, por si só, prova de que a opção Download do evento SD foi accionada.
- A existência do item SD `tv_download` é uma correspondência forte com a acção pretendida, mas ainda não identifica o listener concreto nem prova que o item inicia a exportação integral para `DCIM/Halo/`.

### Pistas de fluxo e limitações
- O APK contém a actividade comum `PlaybackBabyCamActivity`, fragments separados para `sd_playback` e `cloud_playback`, e um menu contextual SD próprio.
- A análise DEX localizou `SdPlaybackMainBabyCamFragment` e `SdPlaybackPlayerBabyCamFragment`; confirmou também handlers distintos para acções gerais, Cloud e SD.
- A pesquisa automática ainda não isolou o callback que liga `tv_download` do menu SD ao gestor de exportação `Lwn/s` / broker `Lnc1/b`. Não inferir essa ligação apenas porque ambos existem no APK.
- Não está provado se o item SD exporta o evento inteiro, se abre uma confirmação intermédia, se depende de selecção prévia, ou se publica pelo mesmo fluxo do clip manual.
- Não há teste real do menu Download no Pixel nesta fase.

### Próximos passos técnicos
1. Continuar a análise DEX a partir da inflação de `layout_sd_itemmore_action_pad`, localizar o listener/adapter que recebe `tv_download` e seguir as chamadas até ao ViewModel/gestor.
2. Determinar o estado de elegibilidade do item `tv_download` para a MC210 e se o menu é apresentado na lista SD ou no leitor individual.
3. Confirmar se a acção chama o motor SD de transferência integral já mapeado (`GetDownload` → sessão/socket → demux → MP4) ou outro pipeline.
4. Só depois preparar diagnóstico Accessibility limitado ao menu SD e ao evento correcto. Não usar coordenadas, não clicar no item Cloud e não voltar a accionar `tool_clip` como substituto.
5. Fazer teste manual controlado no Pixel, se necessário, e verificar o MP4 final em `DCIM/Halo/`; manter o observador read-only e não duplicar ficheiros.

### Estado
- A auditoria de recursos confirmou a existência de uma opção **Download** específica no menu contextual SD.
- O callback e a ligação ao motor de exportação ainda não foram provados.
- Nenhuma nova APK foi produzida; a 0.11.5 continua sem demonstrar exportação automática.
- A arquitectura final mantém-se a integração directa do motor oficial SD, sujeita à validação do caminho real e aos limites de redistribuição do código/binários.


## 13.29 — análise aprofundada do run 50901795672 (21-12-2026)

### Execução e artefacto
- Run 50901795672, commit analisado a1e627e4a078ec7701e0ce9c33002f83504f3a7f: job 157123875448, completed / success.
- Todos os passos concluídos: checkout, verificação/extracção do APK oficial, descodificação de recursos, análise de recursos e handlers DEX e publicação do artefacto.
- Artefacto mc210-full-download-menu-audit, ID 17479694794, ZIP SHA-256 385aa83b5a770f2d56b0376b95d393f846b2b17e6c401ce62bfa4f9a83d0c5ab.
- Ficheiros examinados: dex-download-menu-index.json, dex-download-menu-methods.txt, dex-sd-download-callgraph.txt, relevant-resource-xml.txt e resource-hits.txt.

### Confirmações DEX
- SdPlayBackSnapshotNewViAdapter.n2(SnapshotBean, int) constrói o menu contextual SD.
- Quando J1(SnapshotBean) devolve true, o método acrescenta a acção memory_download (Download) e associa-lhe um listener gk/m0, instanciado com o adapter e o SnapshotBean do evento.
- O mesmo menu acrescenta separadamente correct_event_type e common_delete; não são a acção Download.
- O adapter de tablet PadSdPlayBackSnapshotNewViAdapter.l2(...) replica a estrutura: cria a acção memory_download e associa-lhe o listener sdvideo.view.o4. Isto confirma um callback específico da acção contextual SD, mas não revela ainda o corpo do listener na extracção disponível.
- J1(SnapshotBean) aplica condições de elegibilidade com base no estado do adapter e em propriedades do SnapshotBean (q() e, quando aplicável, f()). A simples existência do menu não garante que Download esteja disponível para todos os eventos/câmaras.
- Os recursos confirmam tv_download no layout_sd_itemmore_action_pad; o ID visual não deve ser confundido com o item Cloud com o mesmo texto.

### Relação com o motor SD — o que está e não está provado
- O artefacto contém PlayBackClipViewModel.x2(SnapshotBean). Esse método cria um Liy0/a a partir do SnapshotBean, acrescenta parâmetros do dispositivo/stream e chama Lwn/s.h(Liy0/a). Em caso de aceitação, publica o estado de início de download.
- Lwn/s.h(...) é o gestor/broker de tarefas de exportação SD já mapeado; a cadeia de transporte e muxing termina no pipeline de download SD e geração MP4.
- Foi também inspeccionado o handler SdPlaybackControlBabyCamFragment$f.c(SnapshotBean): após verificações de elegibilidade, limite e duplicação (Lwn/s.t), chama PlayBackClipViewModel.x2(SnapshotBean). Isto prova que este caminho de interface usa o gestor SD.
- Limite importante: não foi encontrada no artefacto uma referência de chamada directa de gk/m0 para PlayBackClipViewModel.x2, Lwn/s.h ou Lwn/s.G. O corpo de gk/m0 não consta da extracção focalizada. Por isso, não atribuir ainda ao item tv_download exactamente esse percurso, nem afirmar que o menu descarrega o evento integral. O handler de clip e o callback do menu são caminhos que podem ser distintos.
- PlayBackClipViewModel.x2 recebe um SnapshotBean com intervalo temporal. A sua utilização isolada não demonstra se o intervalo corresponde ao evento completo ou a um clip seleccionado; é necessário seguir a origem e os campos de início/fim do SnapshotBean fornecido ao callback do menu.

### Próxima investigação
1. Extrair do DEX oficial a classe concreta gk/m0 e a classe de callback equivalente sdvideo.view.o4, sem filtro por palavras-chave, incluindo construtores e métodos onClick.
2. Seguir os métodos chamados pelo callback até ao destino real; comparar com PlayBackClipViewModel.x2 e Lwn/s.h.
3. Determinar como o SnapshotBean é construído para o menu: timestamps, duração, canais, tipo de evento e eventual selecção de faixa. Confirmar se representa o evento integral.
4. Inspeccionar a condição J1 para a MC210 e confirmar o estado de elegibilidade na gravação concreta.
5. Só depois alterar a automação Accessibility para o menu contextual SD. A sequência deve confirmar leitor/lista SD e evento correcto, abrir o overflow da linha correspondente, seleccionar tv_download e observar o resultado; nunca usar coordenadas nem aceitar o menu Cloud.
6. Manter a verificação read-only de DCIM/Halo. Só considerar sucesso quando surgir o MP4 final, com tamanho estável e reprodução válida.

### Estado após run 50901795672
- Confirmado: menu contextual SD, condição de elegibilidade, item Download e listener específico gk/m0; caminho de exportação SD PlayBackClipViewModel.x2 → Lwn/s.h está mapeado noutro handler de reprodução.
- Ainda por provar: ligação do callback gk/m0 ao gestor, semântica integral do evento, aplicabilidade à MC210 e exportação end-to-end.
- Nenhuma alteração à aplicação e nenhuma APK nova nesta etapa. A versão 0.11.5 continua sem exportação automática demonstrada.


### Auditoria complementar de callbacks — em preparação
- Foi alargado o workflow de auditoria para extrair integralmente as classes do pacote obfuscado gk/, o callback equivalente sdvideo.view.o4 e todos os métodos que referenciam os listeners, PlayBackClipViewModel.x2 ou Lwn/s.h.
- Os novos relatórios previstos são dex-download-callback-classes.txt e dex-download-callback-references.txt.
- A execução será desencadeada pela actualização desta documentação. Até o novo artefacto estar disponível, o callback gk/m0 permanece por resolver.


### Resultados das extracções complementares — runs 50909039155 e 50909075919
- Ambos os runs terminaram **success** e publicaram artefactos completos (cerca de 10 MB cada).
- O artefacto confirmou que o callback de tablet `com.tplink.camera.tmp.playback.sdvideo.view.o4.onClick` apenas delega para `PadSdPlayBackSnapshotNewViAdapter.d0(adapter, SnapshotBean, view)`. O corpo de `d0` ainda não foi isolado no relatório.
- No adapter de telefone, `SdPlayBackSnapshotNewViAdapter.n2(SnapshotBean,int)` instancia explicitamente `gk/m0` para o item `memory_download`. O listener `gk/m0` não surgiu nos ficheiros de extracção complementar, apesar da referência DEX, pelo que o relatório anterior não permite inferir o comportamento do seu `onClick`.
- O caminho genérico de exportação permanece confirmado: o handler de outro percurso de playback constrói `Liy0/a`, chama `Lwn/s.h(Liy0/a)`, e o gestor publica o resultado SD e remove o SnapshotBean pendente após sucesso. Isto não prova que o callback do menu contextual use o mesmo percurso.
- Foi corrigido o workflow para uma extracção dirigida e exacta de `Lgk/m0;`, `SdPlayBackSnapshotNewViAdapter` e `PadSdPlayBackSnapshotNewViAdapter`, incluindo todos os métodos e helpers `d0`. O novo relatório previsto é `dex-exact-sd-download-callbacks.txt`.
- A automatização da aplicação continua inalterada; sem prova do callback e da semântica integral, não se gera APK.



## 13.30 — callback concreto do menu SD Download (21-12-2026)

### Run 50915255382
- Run 50915255382, commit 86105c2d3b6df2aafdf81ea242a3b644b376b3c2, job 157169946430: completed / success.
- Artefacto mc210-full-download-menu-audit, ID 17487646463, ZIP SHA-256 1008ea9b624aec0d08788e6c1faf33b99446534062dae508d9199de89ed2cbb1.
- O relatório exacto contém agora o corpo integral de `Lgk/m0`, `SdPlayBackSnapshotNewViAdapter` e `PadSdPlayBackSnapshotNewViAdapter`.

### O que o callback faz realmente
- `Lgk/m0.onClick(View)` recupera o adapter e o `SnapshotBean` guardado no construtor e chama `SdPlayBackSnapshotNewViAdapter.l0(adapter, SnapshotBean, view)`.
- `l0(...)` delega para `Y1(SnapshotBean, View)`.
- `Y1(...)` não chama directamente `PlayBackClipViewModel.x2`, `Lwn/s.h` nem o broker de exportação. Invoca apenas o callback de interface `SdPlayBackSnapshotNewViAdapter$a.c(SnapshotBean)`, se esse callback existir.
- O callback tablet `o4.onClick` segue o mesmo padrão: delega para `PadSdPlayBackSnapshotNewViAdapter.d0`, que chama `W1`; `W1` invoca igualmente `SdPlayBackSnapshotNewViAdapter$a.c(SnapshotBean)`.
- Portanto, os dois listeners confirmam que a acção Download entrega o SnapshotBean a um callback externo do adapter. A implementação concreta do callback é que contém a decisão efectiva de exportação e ainda não foi isolada.
- O método `PlayBackClipViewModel.x2` não surge no relatório exacto por não pertencer às três classes alvo. O facto de existir noutro handler não prova que seja chamado pelo callback do menu.

### Próximo passo
- Foi acrescentada ao workflow uma extracção de todas as classes que implementam `SdPlayBackSnapshotNewViAdapter$a` e de todos os callsites de `c(SnapshotBean)`.
- Run lançado: 50917413481, commit 838645834d96a9df7e0167f5ac4f544054c373b9, job 157177273114. No momento desta actualização, o job está em execução.
- O novo artefacto deverá permitir localizar a implementação concreta e seguir a chamada até ao gestor SD. Se o interface descriptor não for devolvido pelo parser, será necessário ajustar a descoberta por referências DEX.
- Nenhuma alteração à aplicação e nenhuma APK nova. A 0.11.5 continua sem demonstrar exportação automática; não accionar novamente `tool_clip` como substituto do Download integral.



## 13.31 — ligação confirmada entre SD Download e o motor oficial (22-12-2026)

### Callback concreto — run 50917413481
- Run 50917413481, commit 838645834d96a9df7e0167f5ac4f544054c373b9, job 157177273114: completed / success.
- Artefacto `mc210-full-download-menu-audit`, ID 17487738339, ZIP SHA-256 823d44ec49413a69e3ac53698010a8568f1bcab77354cb668b45705227edc2cb.
- O relatório de métodos já continha os corpos completos de `SdPlayBackSnapshotNewViAdapter.n2`, `PlayBackControlNewViFragment$e.c(SnapshotBean)`, `PadPlayBackControlNewViFragment$a.c(SnapshotBean)` e `PlayBackClipViewModel.x2(SnapshotBean)`. A extracção dirigida dos implementadores foi incompleta por uma limitação no reconhecimento de metadados de interfaces; a leitura dos corpos DEX e dos callsites directos permitiu, ainda assim, estabelecer a cadeia real.

### Cadeia de execução confirmada
1. `SdPlayBackSnapshotNewViAdapter.n2(SnapshotBean, int)` constrói o menu contextual SD. Quando `J1(SnapshotBean)` permite, acrescenta `memory_download` e cria `Lgk/m0(adapter, SnapshotBean)`.
2. `Lgk/m0.onClick` encaminha o SnapshotBean para `SdPlayBackSnapshotNewViAdapter$a.c(SnapshotBean)).
3. Os callbacks concretos instalados pelos ecrãs de Reprodução são:
   - telefone: `PlayBackControlNewViFragment$e.c(SnapshotBean)`;
   - tablet: `PadPlayBackControlNewViFragment$a.c(SnapshotBean)`.
4. Ambos calculam/verificam o estado do evento, consultam `Lwn/s.t(SnapshotBean)` para evitar uma transferência já existente e, quando a verificação de elegibilidade/avisos permite, chamam `PlayBackClipViewModel.x2(SnapshotBean)`.
5. `PlayBackClipViewModel.x2` constrói `Liy0/a` a partir do próprio SnapshotBean, acrescenta os parâmetros do dispositivo/stream e chama `Lwn/s.h(Liy0/a)`. Quando o gestor aceita o pedido, a ViewModel publica o estado de início de download.
6. O gestor `Lwn/s` é o broker SD já dissecado: pedido GetDownload, sessão/socket de transferência, recepção de media, demux e geração MP4, seguida da gestão/publicação do ficheiro.

### Semântica do Download
- O callback recebe o SnapshotBean associado à linha escolhida e passa esse objecto, sem criar um intervalo manual de tesoura, para `PlayBackClipViewModel.x2`. A ViewModel usa os tempos do próprio SnapshotBean e encapsula-o no pedido oficial.
- Isto confirma que o item **Download** usa o motor SD oficial para descarregar o registo seleccionado; não é o fluxo `tool_clip` nem uma exportação HLS Cloud.
- A confirmação da duração exacta do ficheiro final e da sua integridade continua a exigir um teste real. A análise estática não substitui a validação de que o MP4 produzido corresponde à gravação integral pretendida.

### Localização do botão de três pontos
- O método `PlayBackControlNewViFragment$a.i()` encontra `iv_more` na primeira linha visível do RecyclerView e constrói o helper de menu contextual com o adapter SD.
- O menu contextual é construído por `SdPlayBackSnapshotNewViAdapter.n2`; a opção Download é elegível apenas quando `J1(SnapshotBean)` devolve true.
- O botão de três pontos a automatizar deve ser o `iv_more` da linha do evento SD correcto, e não um overflow genérico do leitor, o menu Cloud ou a tesoura `tool_clip`.
- Próximo passo na app: diagnóstico Accessibility read-only para identificar `iv_more`, a linha/evento correspondente e o item `memory_download` no menu. Só depois ligar o clique ao gestor e aguardar confirmação do MP4 em `DCIM/Halo`.

### Estado e limites
- **Confirmado por análise DEX:** o menu SD Download chama `PlayBackClipViewModel.x2` e daí `Lwn/s.h`, nos callbacks de telefone e tablet.
- **Ainda não confirmado no Pixel:** a árvore Accessibility do overflow SD e a associação inequívoca da linha ao evento da notificação; a execução efectiva do pedido; o MP4 integral, reproduzível e publicado em `DCIM/Halo`.
- Não foi alterada a aplicação nem produzida APK nesta etapa. A 0.11.5 continua sem exportação automática demonstrada.
- O workflow de extracção complementar, commit `e63e893539a46ce6e5b46fda9540e0de87795c50`, está a gerar um relatório de fallback para os callbacks e fragments. Esse relatório é complementar; a cadeia de chamadas acima já foi identificada nos métodos DEX do artefacto 17487738339.



## 13.32 — diagnóstico Accessibility do overflow SD (22-12-2026)

### Alteração 0.11.6
- Foi criada a versão de diagnóstico `0.11.6` (`versionCode=17`).
- O serviço Accessibility deixou de accionar `tool_clip`; esse caminho foi desactivado porque abre o editor de recorte e não descarrega a gravação integral.
- A versão 0.11.6 é exclusivamente diagnóstica e read-only: procura `com.mercusys.halo:id/iv_more` e `com.mercusys.halo:id/tv_download`, regista estado/visibilidade/clicabilidade, limites no ecrã e contexto textual limitado dos nós ascendentes da linha.
- Não toca automaticamente no overflow nem na opção Download. Esta contenção evita seleccionar uma linha errada antes de validar a associação ao evento FCM.
- A observação de `DCIM/Halo` continua read-only. Não copia nem move ficheiros.

### Builds
- Run de diagnóstico inicial: 50930934323 (commit efa09489029c09efe7e711c33046b345e429c36e).
- Run com versão 0.11.6: 50930946284 (commit 0c3e7fa1f209311205f0b05df7dbcc2fd9ab7d34).
- Run final após correcção de sanitização do texto Accessibility: 50930971679 (commit e8572279151ae9007ce7ed3b3480026308e23122).
- No momento desta actualização, o run final está em execução; só o artefacto final assinado, se produzido, deve ser usado no Pixel.

### Teste previsto no Pixel
1. Instalar a versão 0.11.6 por cima da existente (`adb install -r`), sem desinstalar nem limpar dados.
2. Confirmar que o serviço Accessibility da MC210 Alert continua activado.
3. Provocar uma detecção e deixar a aplicação oficial abrir a gravação correspondente.
4. O serviço regista a presença de `iv_more` e a hierarquia da linha. Para observar `tv_download`, tocar manualmente uma vez nos três pontos da linha correcta; a versão 0.11.6 não selecciona a opção.
5. Recolher os registos `MC210AutoDownload` e confirmar se o nó `tv_download` aparece, se é visível/clicável e se a linha corresponde ao evento notificado.
6. Só depois preparar a versão que automatiza a sequência overflow → Download. O sucesso final continua dependente de MP4 novo, estável e reproduzível em `DCIM/Halo`.

### Estado
- A ligação estática do menu SD ao gestor oficial de exportação está confirmada na secção 13.31.
- A automatização ainda não foi ligada ao novo overflow. A 0.11.6 não faz downloads e não deve ser apresentada como versão funcional de exportação.


### Resultado final da build 0.11.6
- Run 50930971679, commit `e8572279151ae9007ce7ed3b3480026308e23122`: completed / **success**.
- Debug artifact ID: 17493862562.
- Release assinado artifact ID: 17494445285 (`mc210-alert-release-signed`).
- APK Release SHA-256: `d00db0a2e3ac729bf3bdf68af1957cc9eea7352a1863f29ccecd80a1ddd4654a`.
- Build Debug e Release assinado concluídos com sucesso. A build inicial 50930934323 falhou devido a literais de caracteres mal escapados; a correcção foi aplicada no commit `e857227...` e validada pelo run final acima.
- A APK 0.11.6 está pronta para diagnóstico no Pixel; não executa cliques automáticos e não descarrega gravações.


## 13.33 — diagnóstico da janela contextual SD (22-12-2026)

### Resultado do teste real da versão 0.11.6 no Pixel
- O utilizador limpou o logcat antes do teste e recolheu os registos MC210AutoDownload.
- Às 01:06:28, a hierarquia Accessibility expôs quatro controlos com ID com.mercusys.halo:id/iv_more.
- O primeiro estava dentro de uma linha cl_item com descrição «Tempo de acionamento do evento: 01:05:07, Duração: 1 minuto 12 segundos, Deteção». O controlo estava visível, activado e clicável.
- O utilizador confirmou que tocou manualmente nesse primeiro botão.
- Às 01:06:36, a janela activa passou de windowId=2945 para windowId=2946; na nova janela não foram encontrados iv_more nem tv_download.
- A mudança de janela é compatível com a abertura de um menu contextual, mas os registos da 0.11.6 não mostram a árvore dessa janela. Não se pode concluir que tv_download esteja ausente nem que o pedido de download tenha sido executado.
- A linha das 01:05:07 é a primeira candidata à associação com a detecção; a correspondência final deve continuar a ser validada com o timestamp da notificação FCM.

### Alteração 0.11.7 — diagnóstico read-only da árvore da janela
- versionCode=18, versionName=0.11.7.
- Quando a janela MERCUSYS não contém iv_more nem tv_download, o serviço passa a registar uma árvore Accessibility limitada a 100 nós e profundidade máxima 7.
- Cada nó inclui ID de recurso, classe, texto/descrição, visibilidade, estado enabled/clickable e limites no ecrã.
- O relatório inclui o windowId, permitindo distinguir a lista SD da janela contextual.
- Os separadores de linha são agora emitidos como quebras de linha reais, para facilitar a leitura do logcat.
- Mantém-se a política read-only: a versão 0.11.7 não toca no overflow nem na opção Download, não inicia transferências e não altera ficheiros em DCIM/Halo.
- Objectivo do próximo teste: tocar manualmente no overflow da linha da detecção e recolher a árvore da nova janela para identificar o item Download e o seu estado de clicabilidade.

### Estado
- **Confirmado no Pixel:** os quatro iv_more são expostos por Accessibility; a primeira linha tem timestamp e duração legíveis; o toque manual provoca a mudança para uma nova janela.
- **Ainda por confirmar:** a árvore da janela contextual, a presença/ID exacto da acção Download, a associação definitiva da linha à notificação e qualquer MP4 exportado.
- Não activar cliques automáticos antes de a árvore do menu ser identificada e validada.


### Resultado da build 0.11.7
- Run GitHub Actions: 50942262662 — completed / success.
- Job build: 157261031074 — todos os passos concluídos com sucesso, incluindo Build Debug APK e Build signed release APK.
- Artefacto Release assinado: 17497149080 (mc210-alert-release-signed).
- APK extraído e verificado no runtime: app-release.apk, 44 480 bytes.
- SHA-256 do APK: 1934d8c1499ce8acd37012132ea706bfe413f177219e40b6c440f7a0e68786f3.
- Artefacto Debug: 17498202673.
- A versão 0.11.7 mantém-se exclusivamente diagnóstica e read-only; não executa cliques nem inicia downloads.


## 13.34 — árvore real do menu contextual e automatização SD Download 0.11.8 (22-12-2026)

### Resultado do teste real 0.11.7 no Pixel
- O PendingIntent oficial foi enviado após 65 000 ms e a MERCUSYS abriu a Reprodução.
- A janela inicial mostrou o leitor e, depois de carregar a lista SD, foram expostos quatro controlos `iv_more`.
- Cada `iv_more` estava dentro de uma linha `cl_item` e a descrição da linha incluía o timestamp e a duração do evento. Exemplo observado: `01:35:01`, duração 1 minuto e 9 segundos.
- O utilizador tocou manualmente no overflow da primeira linha. A janela activa mudou para `windowId=3059`.
- A árvore da nova janela mostrou `design_bottom_sheet` e:
  - `com.mercusys.halo:id/tv_action1`, texto **Download**, visível, enabled e clickable;
  - `tv_action2`, texto **Apagar**;
  - `tv_action_bottom`, texto **Cancelar**.
- A identificação do item Download integral está agora confirmada na árvore Accessibility real do Pixel. O ID correcto no menu contextual observado é `tv_action1`, não `tv_download` (este último pertence ao layout SD/tablet e não foi exposto nesta janela).
- O menu observado é o bottom sheet da janela contextual SD. A presença conjunta de `design_bottom_sheet` e `tv_action1=Download` é usada como gate; a automatização não selecciona Apagar nem Cancelar.

### Alteração 0.11.8
- `versionCode=19`, `versionName=0.11.8`.
- A automação procura a linha SD cujo texto de acessibilidade contém «Tempo de acionamento do evento: HH:mm:ss».
- O timestamp da linha tem de coincidir exactamente com o timestamp do evento FCM pendente, convertido para hora local do dispositivo. Se não existir exactamente uma linha correspondente, não é executado qualquer clique.
- Só depois de accionar o `iv_more` da linha correspondente é aceite a opção `tv_action1` com texto exacto **Download**, dentro de uma janela que também expõe `design_bottom_sheet`.
- A opção tem de estar visível, enabled e clickable. A acção é executada directamente no nó Accessibility; não são usadas coordenadas.
- O fluxo `tool_clip` permanece desactivado. Não é utilizado o editor de recorte.
- Depois de o Android aceitar `ACTION_CLICK` no item Download, a aplicação regista o evento como submetido e solicita uma nova leitura do MediaStore. O observador de `DCIM/Halo/` continua read-only.
- A aceitação de `ACTION_CLICK` prova apenas que o pedido foi enviado à interface oficial; não prova que o motor SD aceitou a transferência, nem que o MP4 foi criado.
- Se o timestamp não corresponder ou houver ambiguidade, não há clique. O utilizador pode então recolher o log para análise.

### Validação pendente
1. Compilar e assinar a 0.11.8 no GitHub Actions.
2. Instalar por cima da versão existente com `adb install -r`, sem desinstalar nem limpar dados.
3. Provocar uma detecção nova e aguardar a navegação oficial.
4. Confirmar no log a linha FCM correspondente, o clique no overflow, a identificação `tv_action1=Download` e a aceitação do clique.
5. Confirmar que surge um MP4 novo em `DCIM/Halo/`, com tamanho estável e reprodução integral.
- Até ao teste real, a 0.11.8 é uma build candidata de automatização, não uma exportação end-to-end validada.


### Resultado de compilação 0.11.8
- Run principal com versão 0.11.8: `50946528358`, commit `0e50a727027034d6a5212c9bbe9c95aae0b5416b`, job `157275252149`: completed / success.
- Build Debug APK e Release APK assinado concluídos com sucesso.
- Artefacto Release assinado: `mc210-alert-release-signed`, ID `17499981975`.
- Artefacto Debug: ID `17499482876`.
- ZIP Release descarregado e extraído; APK verificado em `/mnt/data/mc210-alert-0.11.8/app-release.apk`, 45 300 bytes.
- SHA-256 APK Release: `2c9c7eab505e4859ca8eb62f81bf78f181f8ee164b7d60070ad4c10cde12e8a9`.
- A segunda execução `50946517655` também terminou success, mas a versão a instalar é a do run `50946528358`, que foi desencadeado pelo commit de bump para `versionName=0.11.8`, `versionCode=19`.
- Estado: build assinada disponível; falta teste real no Pixel. A compilação não prova que o motor SD aceite a tarefa nem que o MP4 integral seja criado.



## 13.35 — resultado do teste 0.11.8 e diagnóstico da hierarquia das linhas SD (22-12-2026)

### Teste real no Pixel
- O utilizador provocou uma detecção e forneceu os registos de 01:50.
- O PendingIntent oficial foi enviado após 65 000 ms e a janela MERCUSYS foi aberta.
- O evento FCM pendente tinha timestamp local esperado **01:49:02**.
- A janela activa expôs quatro controlos `iv_more`, mas todas as pesquisas devolveram `matching_rows=0`; não foi aberto qualquer menu contextual e não foi accionada a opção Download.
- A versão 0.11.8 comportou-se de forma conservadora: não clicou numa linha sem correspondência exacta. Não há evidência de que o motor SD tenha sido invocado nem de qualquer MP4 criado neste teste.

### Revisão do código 0.11.8
- A correspondência compara o timestamp esperado apenas com o `contentDescription` do pai imediato de cada `iv_more`.
- A expressão regular exige literalmente `Tempo de acionamento do evento: HH:mm:ss`.
- Os registos fornecidos não incluem as descrições reais das quatro linhas; por isso, não permitem distinguir entre diferença de hierarquia, texto/formatação ou divergência temporal entre FCM e a linha SD.
- Não se deve introduzir tolerância temporal nem escolher a primeira linha sem evidência: isso pode descarregar a gravação errada.

### Alteração 0.11.9 — diagnóstico read-only
- `versionCode=20`, `versionName=0.11.9`.
- Para cada `iv_more` encontrado, o serviço regista uma árvore Accessibility limitada do próprio controlo e do respectivo pai, incluindo IDs, classes, texto, descrições, estados e limites.
- O objectivo é observar a descrição real da linha e localizar o timestamp sem pressupor que esteja no pai imediato.
- A lógica de correspondência e de cliques não foi alargada: o overflow só poderá ser accionado se continuar a existir exactamente uma correspondência temporal segura; o item Download continua condicionado à janela contextual verificada.
- A versão é diagnóstica e não deve ser considerada uma correcção funcional até novo teste no Pixel.


### Resultado da build 0.11.9
- GitHub Actions run `50948881637`, commit `3e68d6ce5b57d1ddebe79267c306784f3e49a9ea`: completed / success.
- Job `157283042871`: todos os passos concluídos com sucesso, incluindo Build Debug APK e Build signed release APK.
- Release assinado: artefacto `17502180356`, nome `mc210-alert-release-signed`.
- SHA-256 do ZIP do artefacto, conforme metadados do GitHub: `71cf7e081e5b6d61b43797fca48cd764432ce2e92f237ad0d47551ce7f56e32b`.
- APK extraído e verificado no runtime em `/mnt/data/mc210-alert-0.11.9-release/app-release.apk`, 45 520 bytes.
- SHA-256 do APK: `f73805ffb2d0680f7700745ae5cc142cd5692346766813688cb728b71cf1194a`.
- Build concluída; teste real no Pixel ainda pendente. A versão 0.11.9 permanece diagnóstica e não executa exportação automática sem correspondência exacta.


## 13.36 — correlação temporal por intervalo SD (22-12-2026)

### Resultado do teste real 0.11.9 no Pixel
- O PendingIntent oficial foi enviado após 65 000 ms.
- A notificação FCM tinha timestamp local esperado **01:57:29**.
- A primeira linha SD tinha início **01:57:20** e duração **01:12**; o instante FCM ocorre 9 segundos depois do início e, portanto, dentro do intervalo anunciado pela gravação.
- As outras linhas visíveis começavam às 01:48:55, 01:44:13 e 01:42:51. Nenhuma corresponde ao intervalo do evento FCM.
- A 0.11.9 exigia igualdade exacta entre a hora FCM e a hora de início da linha. Por isso devolveu zero correspondências e, correctamente, não abriu qualquer menu nem iniciou uma exportação.
- O diagnóstico mostrou também que a duração está disponível no nó filho `tv_time_pic` (por exemplo, `01:12`), enquanto o início está na descrição do nó `cl_item`.

### Alteração 0.11.10
- A correspondência deixa de exigir igualdade exacta entre o timestamp FCM e o início da gravação.
- Para cada linha SD, a app lê o início `HH:mm:ss` da descrição `cl_item` e a duração do nó `tv_time_pic`.
- Constrói o instante de início na data local mais próxima do evento FCM e verifica se o timestamp FCM está dentro do intervalo inclusivo `[início, início + duração]`.
- O overflow só é accionado quando existe exactamente uma linha cujo intervalo contém o instante FCM e cujo controlo continua visível, enabled e clickable.
- Se a duração não estiver disponível, o formato não for reconhecido, ou houver zero/múltiplas correspondências, não há clique.
- A opção **Download** continua limitada ao bottom sheet verificado (`design_bottom_sheet` + `tv_action1` com texto exacto Download). Não se usa `tool_clip`, coordenadas, nem o menu Cloud.
- Corrigida a quebra de linha do relatório de hierarquia (`PARENT TREE`).
- O observador de `DCIM/Halo/` continua exclusivamente read-only; não copia, move ou altera ficheiros.

### Validação pendente
1. Confirmar build assinada da 0.11.10.
2. Instalar por cima da versão existente com `adb install -r`, sem desinstalar nem limpar dados.
3. Provocar uma detecção nova e verificar no log que a linha correcta apresenta `contains_fcm_event=true`, `matching_rows=1`, seguida do clique no overflow e do menu Download.
4. Confirmar a aceitação do pedido pelo motor SD e a criação de um MP4 novo, estável e reproduzível em `DCIM/Halo/`.

### Estado
- A regra de associação por intervalo está implementada no código-fonte, mas ainda não foi compilada nem testada no Pixel.
- A 0.11.10 é uma candidata de automatização; não declarar exportação automática funcional até à validação end-to-end.


### Resultado da build 0.11.10
- GitHub Actions run `50950819880`, commit `8e121777b7e691708dced1dac9af4ba4eabeae59`: completed / success.
- Job `157289462356`: todos os passos concluídos com sucesso, incluindo Build Debug APK e Build signed release APK.
- Artefacto Release assinado: `17502447404`, nome `mc210-alert-release-signed`.
- Artefacto Debug: `17501303767`.
- APK Release descarregado e extraído no runtime: `/mnt/data/mc210-alert-0.11.10-release/app-release.apk`, 46 228 bytes.
- SHA-256 APK Release: `7f3e578c114a65ab9d69013f28c440e30c1ec8d38052e930205886899dbfcde5`.
- Run e artefactos confirmam a compilação assinada; ainda falta instalar e testar no Pixel.
- Link local de entrega: `sandbox:/mnt/data/mc210-alert-0.11.10-release/app-release.apk`.



## 13.37 — teste 0.11.10 e polling do menu contextual SD (22-12-2026)

### Resultado real no Pixel
- FCM esperado: **02:10:47**.
- A linha SD candidata começa às **02:10:40**, tem duração de **69 segundos** e contém o instante FCM ao segundo 7.
- As outras três linhas visíveis foram correctamente excluídas.
- Resultado: `contains_fcm_event=true`, `matching_rows=1`.
- A versão 0.11.10 executou `ACTION_CLICK` no `iv_more` da única linha correspondente e registou «OVERFLOW SD da linha FCM 02:10:47 accionado».
- Este teste valida a associação FCM → intervalo SD → overflow correcto.

### Lacuna identificada
- Os registos fornecidos terminam ainda com a janela de reprodução original (`windowId=3301`), sem árvore do bottom sheet e sem `tv_action1=Download`.
- A segunda leitura ocorreu imediatamente após a primeira e voltou a encontrar a lista SD. O código tinha um throttle global de 1,8 s; eventos Accessibility próximos podiam ser descartados por esse throttle sem nova tentativa programada.
- Portanto, o clique no overflow foi aceite pela Accessibility, mas o teste não demonstra que o menu contextual tenha sido observado nem que a opção Download tenha sido accionada.

### Alteração 0.11.11
- `versionCode=22`, `versionName=0.11.11`.
- Após `ACTION_CLICK` aceite no overflow da linha única correspondente, a app inicia polling explícito do menu contextual, independentemente da recepção de novos eventos Accessibility.
- O polling começa após 250 ms e repete a leitura a cada 300 ms, até 20 tentativas (janela máxima aproximada de 6 segundos).
- Durante este polling, o throttle normal de 1,8 s é contornado. A lógica de selecção permanece restrita a `design_bottom_sheet` + `tv_action1` com texto exacto «Download», visível, enabled e clickable.
- O overflow não é novamente accionado enquanto o mesmo evento estiver marcado como aberto. O polling termina quando o Download é aceite, quando o evento deixa de estar pendente, ou após timeout; no timeout, o evento permanece pendente e não se selecciona qualquer outra acção.
- O observador `DCIM/Halo` continua read-only. Não há cópia, movimento ou alteração de ficheiros.
- A alteração não prova ainda exportação end-to-end: falta confirmar no Pixel a janela contextual, a aceitação do Download pelo motor SD e o MP4 integral, estável e reproduzível.

### Commits e build
- Implementação do polling: `9a866013fc29c545bdffcabbf53f5102d7ae1520`.
- Bump de versão: `dc49900fa71f096a551e04ed4b44501649373d38`.
- Ajuste de comentário para identificar a versão: `831001e7d2fc4f5284b04c2a8483852008b3fd07`.
- GitHub Actions run associado ao commit do bump: `50952041834`, run number 147; no momento desta actualização estava em execução.
- A versão 0.11.11 só deve ser instalada depois de confirmar que o run final construiu e assinou o APK correspondente ao commit `dc49900...`.


### Resultado da build 0.11.11
- Run `50952041834`, job `157293560850`: **completed / success**.
- Os passos Build debug APK, Upload debug APK, Prepare release signing key, Build signed release APK e Upload signed release APK terminaram todos com sucesso.
- Commit de origem do run: `dc49900fa71f096a551e04ed4b44501649373d38`.
- Artefacto Release assinado: ID `17501473738`, nome `mc210-alert-release-signed`, 43 721 bytes.
- Artefacto Debug: ID `17501159368`.
- APK Release descarregado e extraído no runtime: `/mnt/data/mc210-alert-0.11.11-release/app-release.apk`, 46 784 bytes; contém `classes.dex`.
- SHA-256 APK: `a1563271366185d93c05d8bf881407303fdb3436595465bf635aa4876e743482`.
- A versão 0.11.11 está compilada e assinada. Ainda não foi testada no Pixel; o polling do menu e a exportação integral permanecem por validar em execução real.

## 13.38 — confirmação de conclusão do MP4 e testes end-to-end 0.11.11 (22-12-2026)

### Validação real no Pixel 10 Pro
- O utilizador confirmou dois testes consecutivos bem-sucedidos da exportação automática através da versão 0.11.11.
- Em ambos os testes surgiu um MP4 novo em `DCIM/Halo/`, integral, estável e reproduzível.
- No segundo teste, a notificação FCM correspondia a **02:26:56**. A linha SD seleccionada começava às **02:26:48**, tinha duração de **72 segundos** e continha o instante FCM ao segundo 8.
- As outras três linhas SD foram correctamente excluídas; resultado `matching_rows=1`.
- O overflow da linha correspondente foi aceite, o bottom sheet foi identificado na janela `windowId=3387`, e `tv_action1=Download` foi aceite pela Accessibility.
- O registo confirmou a criação posterior do ficheiro `1797906488946_0.mp4` em `DCIM/Halo/`, mas a primeira leitura do MediaStore indicou `bytes=0`. O utilizador confirmou posteriormente que o ficheiro terminou integral, estável e reproduzível.
- Conclusão: a versão 0.11.11 demonstrou exportação automática end-to-end em dois testes reais. O primeiro registo de tamanho zero é uma observação prematura, não uma falha da transferência.

### Alteração 0.11.12 — confirmação de estabilidade do MP4
- `versionCode=23`, `versionName=0.11.12`.
- O observador continua exclusivamente read-only e limitado a `DCIM/Halo/`; não copia, move, renomeia, apaga nem republica ficheiros.
- O inventário inicial de ficheiros preexistentes passa a ser persistido em SharedPreferences, para não confundir uma exportação em curso com um ficheiro antigo após reinício do processo.
- Um novo identificador MediaStore deixa de ser marcado como concluído na primeira detecção.
- Se o tamanho for zero, o observador regista que a exportação ainda está em curso e mantém o identificador pendente.
- Para confirmar conclusão, exige tamanho positivo e igual em **três observações consecutivas**.
- Enquanto houver candidatos incompletos, agenda novas leituras MediaStore a cada 2,5 segundos, até ao limite de observação de 120 segundos por candidato.
- Se o ficheiro não estabilizar dentro desse limite, regista um aviso e não o declara concluído.
- Só depois da estabilidade o ID é adicionado ao conjunto persistente de ficheiros vistos e é emitido o registo `EXPORTAÇÃO CONCLUÍDA`, com tamanho final e número de leituras estáveis.
- A sequência comprovada de selecção FCM/SD, overflow e `tv_action1=Download` não foi alterada.

### Validação pendente da 0.11.12
- A alteração de observação está implementada no código e aguarda build assinada e teste no Pixel.
- O teste deverá mostrar primeiro `NOVO MP4 DETECTADO` (possivelmente com zero bytes), depois leituras de estabilidade e finalmente `EXPORTAÇÃO CONCLUÍDA`.
- A 0.11.12 não deve ser considerada validada em execução real até esse último registo ser observado no Pixel.



## 13.39 — referência funcional consolidada: 0.11.11 (22-12-2026)

### Baseline funcional
- A versão **0.11.11** fica identificada como referência funcional de exportação automática end-to-end.
- Build de referência: GitHub Actions run `50952041834`, commit de versão `dc49900fa71f096a551e04ed4b44501649373d38`, artefacto Release assinado `17501473738`.
- SHA-256 do APK Release: `a1563271366185d93c05d8bf881407303fdb3436595465bf635aa4876e743482`.
- O utilizador confirmou dois testes reais consecutivos no Pixel 10 Pro: em ambos foi criado um MP4 novo em `DCIM/Halo/`, integral, estável e reproduzível.
- O segundo teste confirmou FCM 02:26:56 → linha SD iniciada 02:26:48, duração 72 s, offset 8 s → uma única correspondência → overflow da linha correcta → bottom sheet `windowId=3387` → `tv_action1=Download` aceite → MP4 novo detectado.
- Esta versão deve permanecer como baseline de regressão. Não substituir nem reescrever a sequência FCM/intervalo SD/overflow/Download sem testes comparativos.
- O comportamento com o ecrã bloqueado **não está ainda validado**. Não inferir esse resultado a partir dos testes com o dispositivo desbloqueado.

## 13.40 — confirmação de estabilidade MP4: 0.11.12 (22-12-2026)

### Alteração
- Versão `0.11.12`, `versionCode=23`; alteração confinada a `MercusysMediaImporter`.
- A sequência de automatização SD da 0.11.11 foi preservada; a lógica de correlação FCM, selecção da linha, overflow e escolha de Download não foi alterada.
- Um novo ID MediaStore é acompanhado como candidato e não marcado como concluído na primeira detecção.
- Tamanho zero mantém o candidato pendente; tamanho positivo e inalterado em três observações consecutivas confirma estabilidade.
- O observador agenda leituras adicionais a cada 2,5 s enquanto existirem candidatos pendentes, com limite de 120 s. Um candidato que exceda o limite não é declarado concluído.
- O observador permanece read-only em `DCIM/Halo/`: não copia, move, renomeia, apaga nem republica ficheiros.
- O inventário inicial de IDs preexistentes é persistido para evitar confundir ficheiros antigos com novas exportações após reinício.

### Build
- GitHub Actions run `50955351446`, commit `fdf87a24a656f2d081be072117c1679af3106454`: completed / success.
- Job `157304557029`: Build Debug APK, upload Debug, preparação da chave, Build signed Release APK e upload Release concluídos com sucesso.
- Artefacto Release assinado: `17503647999`, nome `mc210-alert-release-signed`.
- SHA-256 do ZIP do artefacto: `ef7007ff81a1234b560f8d6ed69153365fd94b9855c737b6cd9dd83ff1777dc7`.
- APK extraído e verificado: `app-release.apk`, 48 340 bytes; SHA-256 `a0c6fb0b73711a61cb92bbe2a8f81be44a44226322c6cd44c60c53463f7a86f7`.
- A build está concluída e assinada; a confirmação de estabilidade ainda precisa de teste real no Pixel.

### Plano de validação com ecrã bloqueado
1. Instalar a 0.11.12 por cima da versão existente com `adb install -r app-release.apk`; não desinstalar nem limpar dados.
2. Confirmar que o acesso às notificações e o serviço de Acessibilidade permanecem activados.
3. Com o Pixel desbloqueado, executar `adb logcat -c` e, em seguida, bloquear o ecrã pelo botão de energia.
4. Provocar uma detecção real e não tocar no telefone nem na notificação durante pelo menos 90 s.
5. Desbloquear apenas depois desse período e recolher: `adb logcat -d -v time -s MC210Alert:I MC210AutoDownload:I MC210ExportObserver:I`.
6. Confirmar que a notificação foi recebida enquanto bloqueado, que o PendingIntent oficial foi enviado, que o menu SD/Download foi accionado e que o MP4 foi confirmado com três leituras estáveis.
7. Verificar manualmente que o MP4 final é integral e reproduzível. Repetir pelo menos uma vez.

### Limites da validação
- A build/compilação não simula Keyguard, Doze, restrições de Activity launch nem políticas do Android no Pixel; o teste de ecrã bloqueado tem obrigatoriamente de ser executado no dispositivo real.
- Um teste bloqueado só conta como sucesso se a exportação ocorrer sem interacção do utilizador durante o período de bloqueio. Se a MERCUSYS/Android bloquear a abertura da Activity, registar a falha sem contornar o Keyguard nem automatizar desbloqueio.
- A 0.11.12 não deve ser promovida a referência funcional antes de passar os testes bloqueados e a confirmação estável do MP4.


## 13.41 — retoma de exportação após atraso do Keyguard: 0.11.13 (22-12-2026)

### Diagnóstico do teste bloqueado
- No teste com a 0.11.12, a MERCUSYS só abriu quando o utilizador desbloqueou o Pixel, cerca de três minutos após a deteção.
- A recolha Accessibility observou uma janela MERCUSYS, mas ainda sem linhas SD nem controlos de overflow.
- A auditoria do código identificou um limite de 120 segundos para o estado `KEY_PENDING`, contado a partir do envio do PendingIntent oficial (65 segundos depois da deteção).
- Assim, quando o Android adiou a abertura da Activity até ao desbloqueio, o evento podia expirar antes de a interface de reprodução ficar disponível. Esta é uma causa concreta e compatível com a cronologia; o teste não prova que seja a única restrição.

### Alterações 0.11.13
- `versionCode=24`, `versionName=0.11.13`.
- A janela do evento pendente passa de 120 segundos para 15 minutos, permitindo que a Activity oficial seja adiada pelo Keyguard e que a interface seja inspeccionada depois do desbloqueio.
- O limite do agendamento ainda não enviado mantém-se separado em 120 segundos. Se o processo morrer antes de enviar o PendingIntent original, a aplicação não inventa nem reconstrói uma acção oficial.
- Quando o serviço de Acessibilidade se liga/religa, recupera o estado pendente persistido em SharedPreferences e agenda uma inspecção da janela MERCUSYS.
- Os eventos Accessibility da MERCUSYS continuam a desencadear novas inspecções enquanto o evento estiver pendente.
- Não se tenta desbloquear o dispositivo, contornar o Keyguard, iniciar uma Activity alternativa, nem accionar controlos fora da interface MERCUSYS.
- A correlação FCM → intervalo SD, a regra de correspondência única, o overflow da linha, o menu contextual Download e o observador read-only de `DCIM/Halo/` permanecem inalterados.

### Validação pendente
1. Confirmar build Release assinada da 0.11.13.
2. Instalar por cima da versão existente com `adb install -r`, sem desinstalar nem limpar dados.
3. Repetir teste com ecrã bloqueado, sem tocar no Pixel durante pelo menos 4 minutos após a deteção.
4. Confirmar no log que o evento permanece pendente após 120 segundos, que a Activity abre após desbloqueio e que a linha SD correspondente é identificada de forma inequívoca.
5. Confirmar menu Download, novo MP4 em `DCIM/Halo/`, três leituras consecutivas de tamanho estável e reprodução integral.
6. Repetir o teste. A 0.11.13 não é considerada validada com ecrã bloqueado até passar estes testes reais.

### Commits
- Aumento da janela persistente: `a37aeb682afbff43e57ab722d94c95c036eb7d71`.
- Retoma de inspecção ao ligar o serviço: `cca4c3e861d81852cb49a9a59a4d167cb2911c19`.
- Bump de versão: `6783e9a7b4b73214d6086a91da45667788fee5d0`.


### Build 0.11.13
- GitHub Actions Run `51017489752`, commit `6783e9a7b4b73214d6086a91da45667788fee5d0`: completed/success.
- Job `157508851987`: Build Debug APK, upload Debug, preparação da chave, Build signed Release APK e upload Release concluídos com sucesso.
- Release artefacto `17530085227`, `mc210-alert-release-signed`.
- APK extraído e verificado em `/mnt/data/mc210-alert-0.11.13-release/app-release.apk`, 48 600 bytes.
- SHA-256 APK: `91f41639938d020a165bad0fa24cbcba085ab011efa7609ca3a59a1f55c143ab`.
- Build concluída; teste real no Pixel ainda pendente. Não promover a baseline até validar a retoma após Keyguard e a confirmação estável do MP4.


## 13.42 — mudança de arquitectura: exportação SD sem interface MERCUSYS (22-12-2026)

### Decisão
- A interface MERCUSYS deixa de ser considerada requisito da arquitectura-alvo. O teste com Pixel bloqueado mostrou que a Activity oficial não abre em tempo útil; sem a Activity de Reprodução, a ponte Accessibility não consegue seleccionar a linha SD nem accionar Download.
- O percurso UI (PendingIntent → Activity MERCUSYS → Accessibility → overflow → Download) fica apenas como fallback de compatibilidade e baseline de regressão. Não é a solução de funcionamento bloqueado.
- A arquitectura-alvo passa a invocar directamente o motor oficial SD, sem iniciar Activity da MERCUSYS:
  FCM → fila persistente de eventos → resolução do dispositivo/câmara e intervalo SD → selector oficial de motor → sessão de download → recepção de stream → demux TS → MediaMuxer → publicação MediaStore em DCIM/Halo.
- A exportação só é considerada concluída após callback de sucesso, MP4 válido, tamanho estável e reprodução integral. Não basta aceitar o pedido.

### Factos técnicos já identificados
- O percurso oficial SD é distinto do CloudVideo/HLS. A UI de clip chama PlaybackClipPlayViewModel.b2()/z2(), que constrói SnapshotBean e delega em wn/s.h().
- O gestor wn/s.h() associa VideoInfo/callbacks e invoca Lpc1/j0.h(); a factory Lpc1/g0 escolhe Lpc1/j ou Lpc1/f0 segundo as capacidades reais da câmara.
- A transferência usa o broker Lnc1/b, sessões Loc1/a, preparação GetDownload em Lk41/i0.z0(), e caminho de socket/HTTP em Lrc1/b → Leb1/a. O stream é entregue ao pipeline de demux/writer Lwc1/b → Lzc1/e → Lt71/a (MediaMuxer).
- A gestão final passa por wn/s.u()/E() e os helpers de publicação do armazenamento. O motor não é setDownloadPlayback, tool_video nem o downloader CloudVideo HLS.
- O selector de motor não deve ser forçado: a MC210 não consta da allowlist DualShot observada e as flags/capacidades do SDK têm de ser obtidas em runtime.
- A autenticação AccountV2 e catálogo de dispositivos já validados não equivalem a uma sessão SD pronta. Falta integrar a inicialização do contexto oficial, a identidade interna do dispositivo, os parâmetros de stream e a negociação de ligação.
- Não existe ainda prova de que o SDK/binários sejam redistribuíveis autonomamente. A integração deve respeitar licenças e termos; não copiar indiscriminadamente código proprietário nem contornar autenticação.

### Trabalho iniciado
- Adicionado .github/workflows/mc210-sd-engine-integration-audit.yml para calcular a superfície de dependências transitivas das classes do motor SD directamente a partir do APKM oficial, incluindo métodos nativos, referências externas e bibliotecas .so.
- Workflow adicionado no commit 610c53c99798d6a1264eedbb5148b7f03f225fca; push para a branch activa deverá iniciar a auditoria.
- O relatório do workflow será usado para decidir o menor conjunto de componentes que pode ser integrado e identificar dependências Android, nativas, de contexto, autenticação e inicialização.
- Ainda não foi incorporado qualquer binário proprietário na MC210 Alert e ainda não existe implementação executável do motor directo. A alteração do workflow é auditoria, não exportação.

### Plano de implementação por etapas
1. Fechar a auditoria de dependências e separar componentes SDK reutilizáveis de estado/UI global da MERCUSYS.
2. Criar uma interface interna MercusysSdExportEngine com contrato de pedido, callbacks de progresso/conclusão/erro/cancelamento e destino, sem dependência de Activity.
3. Construir uma PoC isolada para exportação manual de um intervalo SD conhecido, sem FCM nem UI MERCUSYS.
4. Validar o motor no Pixel desbloqueado e bloqueado; confirmar MP4 integral, estabilidade e publicação em DCIM/Halo.
5. Só depois ligar a fila persistente FCM → resolução inequívoca do clip → engine. Manter a ponte Accessibility 0.11.11 como fallback até à equivalência funcional.
6. Investigar licença/distribuição do SDK e necessidade de bibliotecas nativas antes de incluir dependências na aplicação.

### Critérios de aceitação
- Nenhuma Activity ou interface MERCUSYS necessária para a exportação.
- Correlação inequívoca FCM → câmara → intervalo SD.
- Selector oficial de motor e parâmetros obtidos sem valores inventados.
- Transferência e callbacks de conclusão confirmados.
- MP4 integral, válido, estável e reproduzível em DCIM/Halo.
- Execução em segundo plano com ecrã bloqueado, recuperação após morte do processo e deduplicação.
- Falhas explícitas e recuperáveis; nunca marcar como concluído um pedido apenas aceite.


### 13.43 — auditoria de dependências refinada (22-12-2026)
- A primeira execução da auditoria, Run `51022475931`, terminou com sucesso e confirmou 21 das 22 classes-alvo no APKM oficial. `VideoInfo` não foi encontrado com esse descriptor exacto; a classe pode ter nome/descriptor diferente ou estar representada por outro DTO.
- O primeiro relatório calculou uma closure de 82 167 classes e gerou artefactos excessivamente grandes. Esse número não deve ser interpretado como dependência real do motor: a extracção inicial incluiu referências de tipos de instruções e não apenas chamadas directas.
- O workflow foi corrigido no commit `05296a3435034b0c943f1e1c4752c99420838c3d` para produzir um grafo focado de chamadas directas, referências inversas/callers, campos, métodos nativos e classes externas chamadas pelas classes-alvo.
- Nova execução: Run `51075510522`, em curso no momento da actualização. O relatório anterior permanece diagnóstico preliminar e não é base suficiente para seleccionar classes a incorporar.
- Não foram adicionadas dependências do SDK à aplicação nem criada uma implementação de exportação que não esteja sustentada pela análise. A próxima decisão depende do relatório focado.



## 13.44 — grafo de chamadas refinado e classificação de componentes sem Activity (22-12-2026)

### Resultado da auditoria
- Workflow: `.github/workflows/mc210-sd-engine-integration-audit.yml`.
- Run `51075510522`, commit de origem `05296a3435034b0c943f1e1c4752c99420838c3d`: completed / success.
- Job `157706788314`: verificação do APKM, extracção dos DEX, instalação do parser DEX, construção do grafo focado e upload do relatório concluídos com sucesso.
- Artefacto `17554252558`, `mc210-native-sd-engine-focused-audit`, ZIP SHA-256 `4dffd82258ed2f3d808aa6daec3b319c373dda00843634a24adc725fea1d68da`.
- Relatório contém `sd-engine-focused-call-graph.json` e `sd-engine-focused-call-graph.txt`.
- O grafo inclui 20 classes-alvo, todas encontradas (`20/20`), em APKM com 142 818 classes definidas. Não foram detectados métodos nativos nas 20 classes-alvo. Foram identificadas 55 classes directamente referenciadas fora do conjunto-alvo; «externas» significa externas às 20 classes-alvo, não necessariamente externas ao APK.
- O relatório inclui chamadas directas, métodos/fields, referências inversas e callers. Não é uma closure completa de todas as dependências transitivas; não interpretar as 55 classes como lista final de dependências de build.

### Grafo funcional confirmado
1. Fachada/gestor de exportações: `Lwn/s`.
2. Factory/selector: `Lpc1/g0.h(Lpc1/i0, Lpc1/a)`; consulta `Lh31/c.G(deviceId)` e escolhe `Lpc1/j` ou `Lpc1/f0`. Não forçar qualquer ramo.
3. Workers SD: `Lpc1/j` e `Lpc1/f0`; ambos recebem `Lpc1/i0`, criam sink `Lwc1/b` e encaminham o fluxo para o broker.
4. Broker/sessão: `Lnc1/b` gere sessões por câmara e executor; `Loc1/a` prepara e executa o pedido chamando `Lcb1/t1.t1(...)`.
5. Pedido/protocolo: `Lcb1/t1` constrói o pedido GetDownload e gere comandos/respostas; `Lk41/i0` integra a preparação dos parâmetros e controlo do stream.
6. Transporte: `Lrc1/b` executa a negociação e ligação; `Leb1/a` implementa socket TCP, leitura/escrita e protocolo HTTP.
7. Media: `Lpc1/f0`/ `Lpc1/j` entregam dados ao sink `Lwc1/b`; este usa `Lzc1/e` para demux/processamento e `Lt71/a` para `MediaMuxer`.
8. Resultado/publicação: `Liy0/a` e `Liy0/b` transportam estado/resultado; `Lwn/s.u()/E()` integra o resultado no gestor de downloads e publicação final.

### Componentes que não exigem Activity por desenho
- `Lpc1/i0`: DTO/parâmetros do pedido SD.
- `Lpc1/a` e `Lpc1/h0`: contratos de callback/controlo usados pelo worker.
- `Lpc1/g0`: factory e coordenação dos workers; não tem referência directa a Activity, mas consulta estado/capacidade global em `Lh31/c`.
- `Lpc1/j` e `Lpc1/f0`: workers de transferência; não têm referência directa a Activity no grafo focado.
- `Lnc1/b` e `Loc1/a`: broker e sessão assíncrona; não têm referência directa a Activity.
- `Lrc1/b` e `Leb1/a`: negociação e transporte socket; não têm referência directa a Activity.
- `Lwc1/b`, `Lzc1/e` e `Lt71/a`: pipeline de stream, demux e escrita MP4; não têm referência directa a Activity.
- Estes componentes são candidatos a execução em serviço/worker de background. «Sem referência directa a Activity» não prova que sejam autónomos: ainda precisam de runtime, classes, estado, autenticação e dependências da plataforma oficial.

### Componentes que não devem ser transplantados como ponto de entrada
- `Lwn/s` é chamado por 19 classes distintas, incluindo `PlaybackClipPlayViewModel`, `PlayBackClipViewModel`, fragments de playback, Activities e gestores de downloads. Tem 51 referências inversas no grafo.
- A fachada acede a `TPBaseDeviceContext`, `TPIoTClientManager`, repositórios de playback/câmara, GreenDAO/SnapshotBean, LiveData e utilitários globais; também gere estado e publicação da app. Embora não dependa necessariamente de Activity em cada método, depende fortemente do contexto inicializado pela aplicação oficial.
- `Lcb1/t1` é um serviço central partilhado: 197 referências inversas, de 64 classes chamadoras. Não é um downloader isolado. Reutilizá-lo exige inicialização correcta do runtime IoT/stream, dependências e estado de sessão; não criar um singleton paralelo nem assumir que o construtor basta.
- `Lk41/i0` também é amplamente partilhada (112 referências inversas, 33 classes chamadoras). Deve ser tratada como parte do protocolo/runtime comum, não como API autónoma.
- `Liy0/a` contém callbacks de estado/erro e referências a Firebase/analytics; `Liy0/b` é resultado interno. Não os adoptar como contrato público da MC210 Alert. Definir DTOs/callbacks próprios e fazer um adaptador na fronteira.
- A ausência de Activity nos workers não elimina dependências de `WifiCameraParam`, `TPMediaDevice`, `BaseConnection`, parâmetros de áudio/stream, DeviceClient e contexto IoT.

### Decisão de reutilização
- **Candidato a reutilização prioritária:** pipeline de recepção/demux/MP4 (`Lwc1/b` → `Lzc1/e` → `Lt71/a`), depois transporte (`Lrc1/b` → `Leb1/a`), por serem as camadas mais próximas de componentes técnicos e não mostrarem referências directas a Activity.
- **Reutilização condicionada:** factory/workers/broker/sessão (`Lpc1/g0`, `Lpc1/j`, `Lpc1/f0`, `Lnc1/b`, `Loc1/a`). Dependem de `Lh31/c`, `Lcb1/t1`, configuração e contexto global.
- **Não usar como API de entrada independente:** `Lwn/s`. Usar a análise da sua lógica de validação/publicação como referência e substituir a fachada por uma camada própria.
- **Não instanciar directamente** `Lpc1/j` ou `Lpc1/f0`: a factory oficial `Lpc1/g0` selecciona o ramo a partir da capacidade real da câmara. O selector e os dados de runtime têm de ser preservados.
- Nenhuma destas conclusões prova ainda que a MC210 possa exportar com a app oficial encerrada ou que o runtime seja redistribuível. A auditoria é estática e não prova comportamento de execução, compatibilidade binária, licenciamento ou sucesso de transferência.

### Próximo passo técnico
1. Auditar a inicialização do runtime que alimenta `Lh31/c`, `TPIoTClientManager`, `TPMediaDevice` e `BaseConnection`, identificando quais os componentes que podem ser inicializados legalmente e com segurança dentro da MC210 Alert.
2. Seguir os callsites de `Lwn/s.h()` até à criação de `Lpc1/i0` e obtenção de `WifiCameraParam`, `deviceId`, channel, stream/audio config e intervalos; separar valores derivados de contexto oficial de valores persistidos pela nossa app.
3. Verificar no APKM a origem e dependências transitivas de cada pacote, incluindo classes comuns, recursos, manifest, providers/services e bibliotecas nativas. O facto de as 20 classes-alvo não terem métodos nativos não exclui bibliotecas nativas em dependências.
4. Criar uma interface própria `MercusysSdExportEngine` com DTO de pedido e callbacks próprios. Implementar primeiro adaptadores de runtime/selector e pipeline, sem Activity e sem ligar ainda a FCM.
5. A primeira PoC deve aceitar um intervalo SD conhecido e produzir MP4 reproduzível em armazenamento privado; só depois implementar a publicação em `DCIM/Halo/` e ligar a fila persistente.
6. Manter a versão 0.11.11 como fallback de regressão; não alterar a automatização de UI até a PoC directa passar testes end-to-end.



## 13.45 — proveniência do runtime e dos parâmetros SD: resultados preliminares (22-12-2026)

### Evidência adicional recuperada das auditorias DEX anteriores
- A factory `Lpc1/g0.h(Lpc1/i0,Lpc1/a)` não escolhe o motor apenas pelo modelo. Consulta `WifiCameraParam.isDualShotCamera()` e `Lh31/c.G(deviceId)`; esta última consulta um registo global `Lh31/b.a` através da interface `Lh31/a.d(deviceId)`. Se qualquer condição relevante indicar DualShot, ou se a consulta global assim o determinar, o ramo é `Lpc1/f0`; caso contrário, `Lpc1/j`. A escolha deve permanecer na factory oficial.
- `Lh31/c.G(deviceId)` chama `Lh31/c.p(deviceId)`; esta só devolve `TPMediaDevice` se o singleton global `Lh31/b.a` estiver inicializado. Não é uma função de classificação autónoma nem uma allowlist que possamos reproduzir com segurança.
- `PlaybackClipPlayViewModel.z2(SnapshotBean)` constrói `Liy0/a` com os tempos, dados de evento, identificador e `WifiCameraParam`, e entrega-o a `Lwn/s.h()`. O código analisado preenche `deviceId`, MAC e `deviceType` através de `EnumDeviceType.TAPO_CAMERA`; este é o comportamento do APK partilhado e não deve ser copiado como valor literal para MC210 Alert sem validar o enum/identidade MERCUSYS em runtime.
- `Lwn/s.j(Liy0/a)` transforma o DTO interno em `Lpc1/i0`: device ID, channel, start/end, flags, parâmetros auxiliares e `WifiCameraParam`. Isto confirma que o pedido SD necessita de mais do que timestamp e device ID.
- `Lwn/s.l(deviceId)` e `Lwn/s.m(deviceId)` chamam `TPIoTClientManager.T1(deviceId)`, obtêm `TPCameraDeviceContext.getCameraDevice()` e lêem modelo/nome do dispositivo. O gestor de downloads não cria por si o contexto.
- `TPIoTClientManager.T1(deviceId)` obtém primeiro o singleton `TPIoTClientManager` do contentor global de dependências (`fx0/a.h()` + `qt/f.a(...)`) e depois chama `W4(deviceId)`. Portanto, o acesso por ID depende do runtime DI e do mapa de dispositivos já carregado.
- `TPIoTClientManager.l4()` constrói uma lista de `MediaDevice` a partir dos dispositivos `ALCameraDevice` que já estão no mapa interno, exclui subdispositivos Dual Lens e chama `MediaDeviceAPI.loadDeviceIntoSDK(list)`. `F4()` usa `MediaDeviceAPI.refreshDeviceList(...)`.
- `TPIoTClientManager.w1(ALCameraDevice)` mapeia o estado real da câmara para `MediaDevice`: device ID, modelo, MAC, tipo, IP local, P2P, channel, AppServer URL, capacidades de firmware/componentes e flags de playback. `MediaDeviceAPI.createTpMediaDevice()` converte depois para `TPMediaDevice`, usado pelo selector de motor.
- Conclusão: o AccountV2 `getDeviceListByPage` que já validámos não fornece, isoladamente, o objecto `ALCameraDevice` completo nem o estado `CameraComponent`/capabilities/connection usado pelo motor. Não construir `TPMediaDevice`, `ALCameraDevice` ou `WifiCameraParam` sintéticos com campos inventados.

### Implicações de arquitectura
- A chamada `TPIoTClientManager.T1(deviceId)` é uma consulta ao contexto já existente, não um bootstrap. A dependência mais importante é o contentor global e o fluxo de descoberta/sincronização que preenche o mapa de dispositivos.
- A próxima auditoria tem de seguir a inicialização de `fx0/a`/ `qt/f`, o método `TPIoTClientManager.W4`, o povoamento do mapa interno e a inicialização de `MediaDeviceAPI`, incluindo componentes declarados no AndroidManifest e providers de startup.
- Até se provar que esse runtime pode ser inicializado de forma suportada na MC210 Alert, não é seguro avançar para invocar `Lpc1/g0`/broker: a factory pode seleccionar incorrectamente o worker ou a sessão pode não ter contexto de dispositivo/ligação.
- A arquitectura própria deve receber um identificador interno validado e um DTO de evento, mas obter `ALCameraDevice`, `CameraComponent`, `WifiCameraParam` e capacidades por uma fonte oficial/runtime validada. A conta AccountV2 e a lista REST são uma fonte de identidade/catálogo, não substituem o runtime IoT.

### Auditorias em curso
- Commit `ea15d90c9a573f9d4672bbe291ab4db7df51abd0`: workflow `.github/workflows/mc210-sd-runtime-bootstrap-audit.yml`, Run `51082656690`. Segue chamadas de bootstrap, identidade da câmara e proveniência dos parâmetros GetDownload.
- Commit `59426f4135e206ebb24e5550153c8da444fc50b2`: workflow `.github/workflows/mc210-sd-global-runtime-init-audit.yml`, Run `51082894598`. Segue contentor DI, Application/providers e arranque global.
- Ambas as análises são estáticas e não fazem login, pedidos de rede, ligações à câmara nem transferências de media.
- Ainda não foi criada uma implementação de engine nem incluído SDK/binário proprietário na aplicação.



### 13.45.1 — auditoria de proveniência concluída (22-12-2026)
- Run `51082656690`, job `157731605508`: success.
- Artefacto `17557676136`, `mc210-sd-runtime-bootstrap-audit`; SHA-256 do ZIP `d2f899a0a216bf65b615a32bbedd4794ad95bce6f3c8d34d42f0e6083ff249aa`.
- O grafo desta execução percorreu os 17 DEX do APKM e encontrou 15 das 20 classes-alvo. As cinco não encontradas não devem ser tratadas como ausentes do pacote sem confirmar splits; a auditoria global seguinte foi corrigida para extrair todos os APKs/splits.
- Confirmado: `TPIoTClientManager.T1(deviceId)` obtém o gestor no contentor DI global através de `fx0/a.h()` e `qt/f.a(...)`, seguindo para `W4(deviceId)`.
- `W4` consulta primeiro o mapa interno de contextos e o mapa de dispositivos. Se já existir `ALCameraDevice`, associa-o ao contexto; caso contrário pode criar um `TPCameraDeviceContext` vazio a partir do ID e do contentor. Esse contexto vazio não prova que a câmara esteja pronta para download.
- `TPIoTClientManager.l4()` constrói `MediaDevice` a partir dos dispositivos `ALCameraDevice` existentes no mapa e chama `MediaDeviceAPI.loadDeviceIntoSDK()`. `F4()` constrói/actualiza a lista e chama `MediaDeviceAPI.refreshDeviceList()`.
- `w1(ALCameraDevice)` mapeia propriedades do dispositivo real, incluindo identidade, modelo, estado P2P/local, channel, AppServer URL e capacidades de `CameraComponent`. A conversão `createTpMediaDevice()` copia estes campos para o DTO consumido pelo SDK media.
- A factory SD consulta `Lh31/c.G(deviceId)`, que consulta o registo global `Lh31/b.a`; sem esse registo, a classificação não tem resultado. Não reproduzir esta decisão com flags inventadas.
- Manifest base identificado: package `com.mercusys.halo`; Application `com.tplink.mercusys.component.core.lifecycle.AppContext`; inclui AndroidX Startup, Firebase providers e serviços de arranque da app. A análise inicial de lifecycle não seguiu a hierarquia indirecta de `AppContext`; a auditoria foi ampliada para incluir explicitamente a Application e todos os splits.
- Segunda auditoria global corrigida: Run `51083286260` (extracção de todos os APKs/splits), em execução no momento desta actualização. A versão mais recente do workflow também inclui `AppContext`, `AppStartUpTaskExecutor`, AndroidX AppInitializer e classes DI.
- Commit documental desta actualização: a seguir ao resultado da auditoria all-splits. Nenhum código de motor foi ainda incorporado; não existe APK de integração directa.


### 13.45.2 — arranque global e preparação do runtime IoT: auditorias all-splits concluídas (22-12-2026)

#### Execuções
- Run `51083286260`, commit `8221ddb869d8cea6524b71359ea1210a121543a3`: completed / success; job `157733742147`.
- Artefacto `17555709396`, `mc210-sd-global-runtime-init-audit`; SHA-256 ZIP `6a5e079fcddb7d12746aeb2b5cae5fecd8e9f8dc016b7b11387b52b533e6710a`.
- Run `51083423769`, commit `73373ed98fde801e25f253d46969837b93a33f1b`: completed / success; job `157734219773`.
- Artefacto `17558051155`, `mc210-sd-global-runtime-init-audit`; SHA-256 ZIP `aad27bff51fa51c4a2810d6cf705910f40d8eea16919391e5ba358c62a2df075`.
- A segunda execução extraiu 33 APKs e 17 DEX do APKM; encontrou 9/9 classes-alvo desta auditoria, 423 métodos nessas classes e 1 309 métodos chamadores/callsites relevantes. A análise é estática: não executou o runtime nem contactou a câmara.

#### Inicialização Android e contentor de dependências
- O Manifest confirma `com.tplink.mercusys.component.core.lifecycle.AppContext` como Application. `attachBaseContext()` chama MultiDex e inicialização de ambiente; `onCreate()` chama a inicialização de serviços/base, estabelece a instância global e executa `AppContext.l()`.
- `AppContext.l()` prepara serviços e estado global, inicializa preferências e componentes, configura URLs/serviços e chama `vq1/a$a.l(Application)`. O método `AppContext.i()` consulta a conta actual no contentor e, se existir conta válida, obtém `MeshNetworkManager` do contentor para executar a sincronização associada.
- O inicializador `com.tplink.libbaseui.base.core.AppContext$CloudEnvironmentInitTask.run()` constrói a configuração cloud, configura o ambiente de serviços IoT, chama `fx0/a.o(...)` para inicializar o contentor global e, em seguida, resolve `TPIoTClientManager` através de `fx0/a.h()` + `qt/f.a(...)`. Este é o ponto de bootstrap DI confirmado para o gestor IoT.
- `AppStartUpTaskExecutor` é um `AppJobIntentService`: `j(Context)` agenda o serviço e `h(Intent)` obtém a lista de tarefas de `AppStartUpTaskRegistry.b(Context)` e executa-as num executor. A análise ainda não estabeleceu que tarefa concreta deste registry carrega a MC210, nem que este serviço seja o único caminho de inicialização do gestor IoT. Não o confundir com o bootstrap DI acima.
- AndroidX Startup `InitializationProvider` chama `AppInitializer.discoverAndInitialize()`; a presença do provider não prova que, isoladamente, inicialize o runtime SD completo.

#### Como o mapa de dispositivos é preparado
- `TPIoTClientManager` é criado pelo contentor com mapas internos vazios. O construtor instancia os mapas e os repositórios; não carrega por si uma câmara.
- `TPIoTClientManager.w4()` restaura cache local da conta e reconstrói dispositivos internos, incluindo `ALCameraDevice`, colocando-os no mapa de dispositivos e criando contextos. Este caminho exige a conta cloud/contexto oficial e os dados de cache próprios do SDK.
- `TPIoTClientManager.W2(...)` verifica o utilizador cloud, chama `w4()`, percorre o mapa de dispositivos restaurados e chama `T4(device)` para preparar contextos. Marca depois o estado de lista preparada.
- `TPIoTClientManager.F4()` percorre os dispositivos do mapa, converte câmaras elegíveis através de `w1(ALCameraDevice)` e chama `MediaDeviceAPI.loadDeviceIntoSDK()`; também actualiza listas/capacidades auxiliares. `l4()` executa a carga de dispositivos de media a partir do mapa já existente. Estes métodos não criam a lista inicial de câmaras do nada.
- `TPIoTClientManager.d4(...)`/ `f4(...)` formam parte do caminho de refresh da lista cloud por tipos de dispositivo. O método `X3(...)` constrói opções de refresh que incluem os enums de câmaras MERCUSYS e Tapo; portanto, o SDK tem um caminho genérico para sincronizar tipos MERCUSYS, mas isso não prova que o nosso DTO AccountV2 seja suficiente para o alimentar.
- O callback `vq1/a$a.n(discoverDevicesMap)` chama `TPIoTClientManager.V3(discoverDevicesMap)`, identificado como caminho de descoberta/login local TDP. É uma via adicional de descoberta, não um substituto demonstrado para a sincronização cloud da câmara MC210.
- `w1(ALCameraDevice)` transporta para `MediaDevice` os campos reais do dispositivo e as capacidades de `CameraComponent`; `MediaDeviceAPI.createTpMediaDevice()` converte-os para o objecto usado pelo selector do motor SD. Não construir versões sintéticas destes objectos.

#### Consequência para a integração sem Activity
- O bootstrap DI e as classes de transporte, broker, demux e MediaMuxer não mostram dependência directa de Activity no grafo focado. Isso mantém viável, em princípio, um serviço de exportação sem UI.
- Porém, o runtime necessário não é apenas `TPIoTClientManager.T1(deviceId)`: requer contentor cloud correctamente configurado, conta/contexto, dados de dispositivo carregados, `TPCameraDeviceContext`, `ALCameraDevice`, `CameraComponent`, `MediaDeviceAPI` e registo global consumido pela factory SD.
- A conta autenticada e o catálogo REST AccountV2 já validados pela MC210 Alert não fornecem por si só o conjunto completo de objectos/capacidades. O runtime oficial tem de obter esses dados por uma via compatível e validada.
- Não se deve copiar o bootstrap completo da MERCUSYS nem arrancar serviços indiscriminadamente. O próximo passo é isolar a menor sequência suportada de inicialização e sincronização, avaliar dependências/licença e confirmar quais os componentes que podem ser reutilizados sem importar a Application inteira.

#### Correcção de estado da secção 13.45.1
- À data desta actualização, Run `51083286260` já terminou com sucesso; deixou de estar em execução.
- A versão mais completa que inclui explicitamente `AppContext`, `AppStartUpTaskExecutor`, AndroidX Startup e análise all-splits é Run `51083423769`, commit `73373ed98fde801e25f253d46969837b93a33f1b`. O Run `51083286260` corresponde à versão all-splits anterior, commit `8221ddb869d8cea6524b71359ea1210a121543a3`.

#### Próxima auditoria dirigida
1. Seguir os callsites de `vq1/a$a.l(Application)`, o ciclo de vida de `TPHomeLoadingManager.D(...)` e o método `TPIoTClientManager.W2(...)`, identificando quem chama a preparação inicial da lista.
2. Extrair os implementadores concretos das tarefas `AppStartUpTaskRegistry` e verificar se algum inicia o runtime de câmara, sem assumir que o JobIntentService é necessário.
3. Seguir `d4/f4` até à resposta cloud e à construção de `ALCameraDevice`, isolando a fonte de dados e a transformação específica MERCUSYS.
4. Só depois preparar uma PoC de runtime em processo próprio, com verificação explícita de conta, device context, MediaDevice e selector; ainda sem invocar a transferência SD.
5. Preservar a 0.11.11/0.11.12 como baseline funcional da ponte UI e observação de MP4; nenhuma alteração de exportação UI deve ser feita nesta fase.

**Estado:** bootstrap DI global identificado e fluxo de preparação de dispositivos parcialmente mapeado. A sequência mínima, suportada e autónoma para carregar a MC210 ainda não está fechada. Não existe implementação `MercusysSdExportEngine`, APK de integração directa ou prova de exportação SD com a Activity MERCUSYS ausente.


### 13.45.3 — rastreio dirigido da preparação da lista de dispositivos (22-12-2026)
- Foi criado o workflow `.github/workflows/mc210-sd-device-population-audit.yml` para extrair a implementação de `vq1/a$a`, `TPHomeLoadingManager`, `AppStartUpTaskRegistry`, tarefas de arranque e métodos de sincronização/população de `TPIoTClientManager`.
- Run `51100725498`, job `157794881480`: em execução; extracção dos APKs/DEX concluída, análise dirigida em curso.
- Run `51100780376`, job `157795072870`: execução duplicada do workflow, ainda em checkout no último estado observado.
- O workflow global foi também ampliado com o mesmo rastreio dirigido: Run `51100836320`, job `157795271253`; extracção concluída e análise global em curso.
- Os três runs ainda não tinham publicado artefactos nem resultados finais no momento desta actualização. Não assumir sucesso nem inferir conclusões a partir de resultados parciais.
- O objectivo é fechar a origem dos dados de `ALCameraDevice` e identificar a sequência mínima de inicialização suportada, antes de qualquer invocação do motor SD. Nenhum código de exportação foi alterado e nenhuma APK nova foi produzida.


### 13.45.4 — auditorias dirigidas concluídas: tarefas de arranque e sincronização cloud (22-12-2026)

#### Runs e artefactos
- Run `51100725498`, commit `f5a801c9921e72e81ace639f721a754e8ce8e584`: success; job `157794881480`; artefacto `17566090964`, digest `sha256:823b0a328e41e26031426d986410b4d154182535bb69dca2b9bc4f36c14a08f3`.
- Run duplicado `51100780376`, commit `cfd580ac17203893559a4ade5da82d9ca33fd634`: success; job `157795072870`; artefacto `17565626861`. Resultados equivalentes.
- Run global ampliado `51100836320`, commit `8c758c491f1ce068bacda3a0abaf312dbc2f1119`: success; job `157795271253`; artefacto `17565976371`, digest `sha256:ceb40d10dad15ae8249087df02d47f17b6b8d42d39d93e1a52dd8d6c11d9268c`.
- Auditoria dirigida encontrou 8/8 classes-alvo, 421 métodos-alvo, 36 callsites relevantes e quatro implementadores da interface de tarefas de arranque.

#### O que ficou demonstrado
- `AppStartUpTaskExecutor.h(Intent)` obtém a lista de `AppStartUpTaskRegistry.b(Context)` e executa as tarefas em executor. A classe Registry devolve uma lista lazy através de uma classe anónima.
- Foram identificadas quatro classes que implementam a interface de tarefa: `com.tplink.hellotp.service.appstartuptaskexecutor.a`, `b`, `com.tplink.hellotp.service.c` e `d`. O relatório desta auditoria ainda não extraiu os métodos dessas quatro classes; não atribuir responsabilidades a nenhuma delas sem a análise seguinte.
- `TPHomeLoadingManager` obtém `TCAccountRepository` e `TPIoTClientManager` do contentor de dependências. O seu fluxo de home/conta consulta o estado de login e, quando a conectividade está disponível, invoca o caminho de refresh/discovery.
- `TPIoTClientManager` contém caminhos explícitos para sincronização cloud e descoberta TDP. `d4/f4` recebem opções de refresh; `X3` constrói o percurso de refresh; `V3` recebe o mapa descoberto por TDP. `L3(TCDeviceBean)` e `M3(ThingDevice)` são conversores de modelos cloud para dispositivos internos; `T4/U4` preparam contextos; `w1(ALCameraDevice)` converte para MediaDevice.
- O método `vq1/a$a.n(discoverDevicesMap)` obtém o gestor global e chama `TPIoTClientManager.V3`; é um caminho de descoberta local. Não prova, por si só, a população cloud da MC210.
- A sequência de alto nível fica mais estreita: bootstrap DI → contexto de conta válido → refresh cloud / cache de dispositivos → conversão para BaseALIoTDevice e ALCameraDevice → contexto de câmara → MediaDeviceAPI → selector SD. Ainda falta estabelecer a sequência exacta, os pré-requisitos de conta/cache e os tipos MERCUSYS efectivos.
- A análise foi estática; não executou código proprietário, não iniciou sessão, não contactou a MC210 e não testou o motor.

#### Próxima etapa
- Auditar os quatro implementadores de startup e o corpo integral de `TPHomeLoadingManager.D/K/T/U`, `TPIoTClientManager.d4/f4/X3/L3/M3/T4/U4/w1`, além dos callsites externos que os invocam.
- Seguir os DTOs de refresh até aos métodos cloud concretos e identificar onde são construídos `ALCameraDevice` e `CameraComponent` para o tipo MERCUSYS.
- Com essa prova, decidir se é viável inicializar só o subconjunto de runtime em processo próprio ou se a alternativa mais segura é incorporar módulos oficiais distribuíveis. Não copiar nem redistribuir código/binários proprietários sem avaliar licença.
- Nenhuma alteração à exportação 0.11.11/0.11.12; nenhuma APK de motor autónomo gerada nesta etapa.


### 13.45.5 — auditoria da sequência mínima e do menu de exportação (22-12-2026)

#### Runs concluídos
- Run `51104053321`, commit `4e7936cc9727ee908c0dafdee69fcb673bad3bfe`: success; job `157806593911`; artefacto `17564908622`, digest `sha256:0755a8c3ad4179080da7d68db8178d79a7ceea9b8ded11cce2a3cd7800750436`.
- Run `51104005948`, commit `e01efba6974cf85cbb7d8bffa24e0a69f10433a7`: success; job `157806423675`; artefacto `17565369032`, digest `sha256:114884396c71e5c7923c7374f772b9d13f77a1210bcaa11bf658518ce332547d`.

#### Sequência de arranque — conclusões adicionais
- A lista concreta criada por `AppStartUpTaskRegistry$1` contém apenas duas tarefas: `appstartuptaskexecutor.a` e `appstartuptaskexecutor.b`.
- A tarefa `a` chama `wu/a.g()`, depois de obter `wu/c` do contentor e construir `w70/a`; a tarefa `b` só trata de iluminação/efeitos. Nenhuma das duas é, por si, a sequência de sincronização/população da MC210.
- As classes `com.tplink.hellotp.service.c` e `d` são wrappers de callbacks de autenticação Hello IoT que chamam `service.e$a.b/a`; não pertencem à lista lazy das duas tarefas acima.
- O fluxo de home é mais relevante: `TPHomeLoadingManager.K(...)` chama `TPIoTClientManager.v4(account, ...)`; os métodos `D/T/U` encaminham para `B5/C5` e os respectivos callbacks. A sequência deve ser analisada a partir destes métodos e não presumida a partir do serviço genérico de startup.
- `TPIoTClientManager.M3(ThingDevice)` instancia `ALCameraDevice` quando `ThingDevice.isCameraObject()` é verdadeiro. `L3(TCDeviceBean)` é o outro conversor cloud relevante. `w4()` restaura cache e, no ramo de câmaras, instancia `ALCameraDevice(CameraDeviceCache)`, coloca-o no mapa e cria `TPCameraDeviceContext` por `U4()`.
- `w1(ALCameraDevice)` converte o objecto real em `MediaDevice`; não é um construtor de dispositivo nem substitui o contexto.
- O caminho estático aponta para dois pontos de origem possíveis para a PoC: conversão de resposta cloud através de `L3/M3`, ou restauração do cache oficial através de `w4`. Ainda não se demonstrou qual é o percurso efectivo da MC210 nesta conta, nem que os dados AccountV2 próprios da MC210 possam alimentar directamente esses DTOs.
- O relatório confirmou 10/10 classes-alvo, 622 métodos e 34 callsites na extracção focada. É análise estática, sem inicialização runtime.

#### Menu de exportação — confirmação
- O adaptador SD `SdPlayBackSnapshotNewViAdapter.n2(SnapshotBean, position)` constrói o menu contextual e só adiciona a opção Download quando `J1(SnapshotBean)` devolve verdadeiro.
- A apresentação do menu usa `BottomActionSheet`, exige `FragmentActivity` e o respectivo `FragmentManager`. A interface do menu é, portanto, dependente de Activity.
- O item Download recebe um listener próprio (`gk/m0` no adaptador SD principal); o menu não é o motor de transporte. Isto reforça a separação entre UI e motor SD já identificada.
- O relatório não prova que o listener possa ser chamado isoladamente sem construir os objectos de runtime necessários. A integração autónoma deve invocar a camada de pedido/exportação, não reproduzir a BottomActionSheet.
- O segundo layout/adaptador de tablet contém a mesma estrutura de opção Download, com listener próprio.

#### Próxima etapa iniciada
- Criado workflow `.github/workflows/mc210-sd-cloud-population-deep-audit.yml` para rastrear os métodos `v4/B5/C5/d4/e4/f4/L3/M3/T4/U4/w1/W2/w4`, os seus chamadores e os DTOs de dispositivo. Commit `d9cc6da2faa9edbc287e44d7ab1e6c2aef23c2c5`.
- A PoC autónoma continua bloqueada até estabelecer uma fonte legítima e completa de `ALCameraDevice`, `CameraComponent` e contexto IoT. Não criar objectos sintéticos a partir do catálogo REST.
- Nenhuma alteração à exportação 0.11.11/0.11.12 e nenhuma APK de motor autónomo nesta etapa.


### 13.45.6 — resultado da auditoria profunda de população cloud (22-12-2026)

- Run `51105473303`, commit `d9cc6da2faa9edbc287e44d7ab1e6c2aef23c2c5`: success; job `157811606259`; artefacto `17568150164`, digest `sha256:c959f5b00211c1de6760576601ffe83de7302a3b6a6817ebb5785452ed40ceb3`.
- Cobertura: 8/8 classes, 744 métodos e 42 callsites relevantes.

#### Fluxo cloud demonstrado estaticamente
- `TPHomeLoadingManager.K(...)` chama `TPIoTClientManager.v4(account, ...)`; a sequência de refresh passa por `X3`, que constrói `DeviceListRefreshOptions` e escolhe `e4` ou `d4` conforme o estado interno.
- `d4` obtém a conta através de `TCAccountRepository.H0()`, encadeia `E5(account, ...)`, estado Wi-Fi/BLE e o callback `j0`.
- `e4` coordena várias operações assíncronas: `L1`, `j4`, `S4`, `G1` e callbacks internos, antes de executar a fase de sincronização.
- `f4(DeviceListRefreshOptions)` parte do mapa de dispositivos existente e delega a consulta por famílias/tipos a `g4(deviceTypes, refreshInfo)`. Não é um construtor de dispositivos.
- `S2(...)` reconcilia listas cloud de `ThingDevice`, `TCDeviceBean` e dados locais/TDP. Converte os modelos através de `L3(TCDeviceBean)` e `M3(ThingDevice)`, associa os modelos correspondentes e actualiza o mapa de dispositivos.
- `M3` cria `ALCameraDevice` quando `ThingDevice.isCameraObject()` é verdadeiro. `L3` é o conversor da família `TCDeviceBean`. A elegibilidade e os dados completos dependem dos modelos cloud originais; não se pode construir uma câmara válida só a partir do catálogo REST AccountV2.
- `w4()` restaura cache local da conta. Para câmaras, instancia `ALCameraDevice(CameraDeviceCache)`, insere o objecto no mapa e chama `U4(ALCameraDevice)`.
- `T4(BaseALIoTDevice)` selecciona o tipo de contexto e, para `ALCameraDevice`, constrói `TPCameraDeviceContext` associado ao `TCAccountContext`. `U4` encaminha para `V4(ALCameraDevice, accountContext)` e regista o contexto.
- `W2` chama `w4()` e depois `T4()` para os dispositivos restaurados. Este é um caminho concreto de reconstrução a partir da cache oficial.
- `w1(ALCameraDevice)` continua a ser a conversão para `MediaDevice`; não cria o objecto nem as suas capacidades.
- A auditoria não prova que a MC210 da conta esteja presente na cache local nem que o refresh cloud possa ser reproduzido sem o contentor e os repositórios oficiais. A execução foi exclusivamente estática.

#### Consequência arquitectural
- Existem agora duas fontes oficiais identificadas para o objecto de câmara: resposta cloud reconciliada (`S2 → L3/M3`) e cache persistida (`w4 → CameraDeviceCache → ALCameraDevice`).
- A cache parece o caminho de menor custo para uma primeira PoC, mas requer o formato e as preferências oficiais, além do contexto de conta e contentor DI. Não se deve ler nem fabricar os registos de cache por tentativa.
- O caminho cloud requer a cadeia de repositórios e os DTOs completos. O catálogo AccountV2 já validado não substitui `ThingDevice`/ `TCDeviceBean`.
- Próximo trabalho: identificar o endpoint e DTO exactos por trás de `g4`, confirmar se a MC210 aparece como `ThingDevice` ou `TCDeviceBean`, e mapear a construção de `CameraDeviceCache` e `CameraComponent`. Só depois escolher a menor via legítima de inicialização.
- Nenhum código de motor autónomo nem APK foi criado; 0.11.11/0.11.12 mantêm-se inalteradas.
