

### 13.45.8 — extracção ampliada de lambda, API e DTOs (22-12-2026)

- O workflow `.github/workflows/mc210-sd-repository-lambda-audit.yml` foi ampliado para incluir todo o pacote obfuscado `i81/`, a interface `ThingApi`, DTOs Thing, parâmetros/resultados de lista, modelos `TCDeviceBean` e classes de resposta cloud.
- Commit da alteração do workflow: `0ca2785e8ac9f7a9dda187b666bd7dd95426c281`.
- Novo run: `51128901690`, job `157894065256`; no último estado consultado, estava em `in_progress`; checkout e verificação/extracção do APKM concluídos, passo de extracção DEX/API/DTO/lambdas em execução. Ainda sem resultado nem artefacto. Não assumir sucesso.
- Objectivo: obter o corpo de `Li81/o`, fechar a transformação de `deviceTypes` e `refreshInfo`, e ligar `ThingApi.getThingList` aos DTOs e à reconciliação em `TPIoTClientManager`.
- **Documento único para retoma:** `docs/PROJECT_STATUS_2026-12-17.md`. Todo o contexto necessário para retomar o projecto deve ficar neste ficheiro: decisões, arquitectura, resultados, limitações, IDs dos runs/artefactos, estado da aplicação e próxima acção concreta. Não criar relatórios autónomos de progresso que fragmentem o histórico.
- Nenhuma alteração ao código de exportação, nenhuma APK nova e nenhuma execução do motor SD autónomo.


### 13.45.9 — análise do run 51128901690: API, DTOs e lambdas (22-12-2026)

**Execução e artefacto**
- Run 51128901690, job 157894065256: completed/success; checkout, verificação/extracção do APKM, análise DEX e upload concluídos.
- Commit analisado: 0ca2785e8ac9f7a9dda187b666bd7dd95426c281.
- Artefacto mc210-sd-repository-api-dto-lambda-callgraph, ID 17577006483, ZIP SHA-256 b457182854e39251310bf462adaa0ad6971cfb3ad11779a678dc6bc306eeab5f.
- Conteúdo: JSON e TXT com 3 640 métodos extraídos. Auditoria estática DEX; não executou a app nem qualquer pedido cloud.

**Resultado principal — a lambda em falta não é a origem dos dispositivos**
- TPIoTClientManager.g4(List deviceTypes, List refreshInfo) chama A2(deviceTypes), que transforma a lista numa sequência Rx, e aplica o predicado Li81/o.test(...).
- Li81/o guarda a segunda lista e chama TPIoTClientManager.y(refreshInfo, BaseALIoTDevice).
- y(...) compara BaseALIoTDevice.getEnumDeviceType() com os elementos da lista; lista nula significa aceitar, lista vazia rejeitar, caso contrário exige contains(enumDeviceType).
- Portanto, Li81/o é filtro de tipos de dispositivos já materializados. Não consulta ThingApi, não transforma DTO cloud e não cria a MC210. A pista anterior foi agora resolvida e deixa de ser uma lacuna.

**Origem cloud e paginação**
- ThingCloudRepository.L1(ThingListPageParams, String, boolean) constrói a cadeia assíncrona de consulta; a lambda ThingCloudRepository$v prepara o pedido a partir dos parâmetros de página, identificador de conta/contexto e flag booleana.
- A lambda interna ThingCloudRepository$v$a obtém a instância de ThingApi do próprio repositório e chama:
  getThingList(String accountOrContext, int page, int pageSize, String filter, boolean flagA, boolean flagB, boolean flagC).
- Os três booleanos finais são obtidos de ThingCloudRepository.q0(), ThingCloudRepository.r0() e do campo v.c; o seu significado funcional ainda não está estabelecido. Não lhes atribuir semântica por inferência.
- R0(...) e U0(...) usam L1 e agregam páginas/listas através de lambdas. Esta é a via de listagem Thing cloud já identificada; a análise presente não prova ainda quais os valores de parâmetros que o fluxo real de refresh fornece nem a resposta efectiva para a MC210.
- O método da interface ThingApi.getThingList está identificado por callsite e assinatura; a extracção não devolveu a implementação Retrofit/annotations necessária para fixar aqui o URL HTTP, método e nomes dos parâmetros.

**Conversão em objecto de câmara**
- TPIoTClientManager.M3(ThingDevice) verifica ThingDevice.isCameraObject() e, quando verdadeiro, constrói ALCameraDevice(ThingDevice).
- O caminho paralelo L3(TCDeviceBean) faz a mesma selecção por TCDeviceBean.isCameraObject() e constrói ALCameraDevice(TCDeviceBean).
- S2(...) reconcilia dados Thing cloud, dados TC cloud e mapa de dispositivos existentes; converte por M3/L3 quando necessário, actualiza entradas existentes e trata a informação de descoberta local. A criação do objecto de câmara é assim uma consequência da sincronização oficial, não da lista REST AccountV2.
- A conclusão anterior mantém-se: o catálogo AccountV2 validado (MC210 presente) não substitui os DTOs completos ThingDevice/TCDeviceBean, nem o contexto oficial e as capacidades da câmara exigidos pelo motor SD.

**Implicações para a arquitectura**
- A auditoria fecha a pergunta sobre Li81/o: não é um mecanismo para injectar a câmara; filtra o resultado de uma sequência de refresh já preparada.
- A integração directa precisa de uma via suportada para obter ThingDevice/resposta completa de getThingList, deixar o SDK efectuar a conversão oficial M3, e completar a reconciliação/contexto. Não fabricar ThingDevice, ALCameraDevice, capacidades, flags ou registos globais.
- A chamada depende do repositório e do contexto de conta do SDK. Reproduzir apenas a assinatura HTTP sem os DTOs, credenciais/contexto e inicialização oficial não equivale a inicializar o runtime SD.
- Próxima investigação focada: (1) seguir ThingCloudRepository.L1/R0/U0 até à chamada real do refresh TPIoTClientManager.g4/f4; (2) obter a implementação Retrofit de ThingApi.getThingList e os DTOs de resposta ThingListPageResult/ThingDevice; (3) identificar como a resposta específica MERCUSYS popula CameraBasicInfo/CameraComponent e o registo usado pela factory SD; (4) avaliar se estes módulos SDK são distribuíveis/licenciados para integração numa app independente.
- Não houve alterações ao motor de exportação, APK nova, nem teste runtime/Pixel. O fluxo Accessibility 0.11.11 continua a ser fallback comprovado, e a integração directa SD permanece por implementar.

**Documento de retoma**
- Esta secção foi acrescentada ao presente documento-mestre. Não foi criado relatório autónomo; o ficheiro docs/PROJECT_STATUS_2026-12-17.md continua a ser a fonte única de retoma.


### 13.45.10 — correcção da auditoria 51128901690 e nova extracção Retrofit (22-12-2026)

**Verificação directa do artefacto 51128901690**
- Run 51128901690/job 157894065256 terminou completed/success. Artefacto 17577006483, ZIP SHA-256 b457182854e39251310bf462adaa0ad6971cfb3ad11779a678dc6bc306eeab5f.
- O JSON do artefacto contém exactamente 3 640 métodos. A análise directa confirmou os corpos de ThingCloudRepository, ThingDevice, TPIoTClientManager e modelos de câmara.
- Correcção de âmbito: o extractor anterior só guardava métodos com bytecode (code != None). Por isso, não incluiu declarações abstractas de interfaces, incluindo os métodos de ThingApi, e não podia mostrar anotações Retrofit. Não é correcto dizer que a auditoria anterior fechou a descrição HTTP de getThingList.
- Confirmado no bytecode: ThingDevice.<init>(ThingInfo) guarda ThingInfo; ThingDevice.isCameraObject() verifica sucessivamente isTapoCamera, isCameraHub, isDoorbell, isTapoNVRorChannel e isMerCamera. TPIoTClientManager.M3(ThingDevice) instancia ALCameraDevice quando isCameraObject() é verdadeiro.
- Confirmado no caminho de reconciliação S2: ThingDevice é usado para procurar/criar o modelo BaseALIoTDevice; a conversão pode chamar M3; a reconciliação associa ThingDevice e TCDeviceBean ao modelo interno. Isto reforça que a via Thing cloud é relevante para câmaras MERCUSYS.
- CameraBasicInfo expõe getCameraComponent()/setCameraComponent(); ALCameraDevice(CameraDeviceCache) recupera CameraBasicInfo da cache. Esta auditoria não demonstra como a resposta Thing cloud preenche CameraBasicInfo nem prova que a resposta getThingList contenha CameraComponent.
- O método ThingApi.getThingList foi identificado por callsite e assinatura no grafo anterior, mas a interface não foi incluída no JSON porque é abstracta. URL, verbo, anotações e parâmetros HTTP continuam por confirmar.

**Nova auditoria correctiva**
- Criado workflow .github/workflows/mc210-sd-retrofit-thingapi-audit.yml, commit dbb491047ba034ebf866f89ed7b6b6db7dade4cc.
- O extractor agora inclui métodos abstractos sem bytecode, tenta recolher anotações de classes/métodos, procura todas as classes ThingApi/API cloud e DTOs Thing/Camera, e extrai constantes de strings relevantes.
- Run 51135320544, job 157916543709; estado inicial queued. Artefacto esperado: mc210-sd-thingapi-retrofit-dto-audit.
- Esta execução ainda não terminou; não assumir que a leitura de annotations do Androguard funciona até validar os logs e JSON.

**Próxima acção**
- Aguardar run 51135320544; inspeccionar primeiro job/logs, depois artefacto JSON.
- Se as anotações não forem expostas, fazer extracção DEX ao nível de encoded annotations (ou usar baksmali/apktool) para obter Retrofit @GET/@POST, @Path/@Query/@Body e endpoint.
- Em paralelo, seguir o caminho real de preenchimento de CameraBasicInfo/CameraComponent para ALCameraDevice(ThingDevice), sem fabricar modelos ou capacidades.
- Continuar a manter este PROJECT_STATUS como único documento-mestre. Não criar relatórios autónomos.
- Sem alterações ao motor SD, sem APK nova e sem teste runtime/Pixel nesta etapa.

- Actualização de estado (22-12-2026 18:20 UTC): run 51135320544/job 157916543709 passou a in_progress; checkout concluído, verificação/extracção do APKM em execução. Ainda sem artefacto.


### 13.45.11 — auditoria Retrofit corrigida e descompilação JADX (22-12-2026)

**Run 51135320544 — extracção DEX incluindo métodos abstractos**
- Estado: completed/success; job 157916543709.
- Artefacto 17579342154, nome mc210-sd-thingapi-retrofit-dto-audit, ZIP SHA-256 2adebf8b0a7f20ec29377cb3af69191b27f3cd4d9342650a066214d7eee394d7.
- Extracção: 108 classes, 1 812 métodos (inclui abstractos) e 53 538 strings relevantes.
- ThingApi foi agora efectivamente incluída como interface abstracta. Método confirmado: getThingList(String, int, int, String, boolean, boolean, boolean), retorno Rx wrapper tv1/r.
- A tentativa Androguard de ler annotations devolveu null para os métodos; por isso não revelou @GET/@POST, @Query/@Body ou path. A auditoria cumpriu a extracção de assinaturas mas não resolveu ainda o contrato HTTP.
- ThingInfo é DTO de propriedades gerais de dispositivo, com campos/getters como activeStatus, appServerUrl, category, deviceModel, deviceName, deviceType, cloudGatewayUrl/V2, edgeAppServerUrl, fw/hw IDs e versões, localAccessToken, MAC, model, nickname, region, role, status, thingModelId e thingName, entre outros. Não imprimir valores reais ou identificadores.
- Foram identificadas ThingComponent, ThingConnectInfo, ThingDetail e ThingComponentResult no pacote thing/common/result; a presença das classes não prova ainda quais são incorporadas em ThingListPageResult nem se transportam CameraComponent.
- ThingDevice e o seu construtor a partir de ThingInfo permanecem a ponte de modelo cloud já analisada. Não ficou demonstrado nesta auditoria que ThingInfo por si só inclua CameraBasicInfo/CameraComponent.

**Run 51138985856 — descompilação JADX**
- Criado workflow .github/workflows/mc210-sd-thingapi-jadx-audit.yml, commit 4e2de1f59c8f18548d2d463ffb7597aa3c28965e.
- Run 51138985856, job 157929321299; estado inicial queued.
- Objectivo: descompilar cada split APK com JADX, recolher ThingApi.java, anotações Retrofit e relações entre getThingList e DTOs de resposta. Artefacto esperado mc210-sd-thingapi-jadx-audit.
- Ainda não há resultado; confirmar estado e logs antes de interpretar.

**Estado e decisão**
- A existência do método getThingList está confirmada; endpoint, verbo, nomes dos parâmetros e DTO concreto de resposta continuam por apurar.
- Não enviar pedidos experimentais à API Thing nem alterar dados da conta; limitar a investigação a análise estática até compreender o contrato e a legitimidade de utilização.
- A próxima etapa, após JADX, é mapear o DTO de resposta até ThingDevice/CameraBasicInfo/CameraComponent e o runtime de câmara. Se JADX não expuser annotations, extrair encoded annotations directamente dos DEX com baksmali/smali.
- Documento-mestre único actualizado; sem novo relatório autónomo.
- Sem alteração ao motor SD, sem APK nova e sem teste runtime/Pixel.


### 13.45.12 — auditoria JADX: contrato HTTP de ThingApi confirmado (22-12-2026)

**Execução e artefacto**
- Workflow: `.github/workflows/mc210-sd-thingapi-jadx-audit.yml`.
- Commit do workflow: `4e2de1f59c8f18548d2d463ffb7597aa3c28965e`.
- Run `51138985856`, job `157929321299`: completed/success; todos os passos, incluindo descompilação JADX e upload, concluídos.
- Artefacto `mc210-sd-thingapi-jadx-audit`, ID `17579828985`, ZIP SHA-256 `fbecbcedd63e9bdb186e5d8a0c4545aa060e064a92abc20c83da93b14fa22462`.
- O artefacto contém `thingapi-focused.txt` (fontes JADX e pesquisa dirigida). Análise estática; não foram feitos pedidos à cloud nem execução runtime.
- O artefacto foi descarregado e inspeccionado localmente; o resultado abaixo deriva do ficheiro descompilado, não de uma chamada real ao endpoint.

**Contrato Retrofit agora confirmado**
- `ThingApi.getThingList(...)`: `@GET("{url}/v2/things")`; parâmetros `url` (Path encoded), `page`, `pageSize`, `deviceTypes`, `includePcDevice`, `includeKasaShareDevices`, `includeMatterDevice` (Query); resposta `PageListResult<ThingInfo>`.
- `ThingApi.getThingComponent(url, thingName)`: `@GET("{url}/v1/things/{thingName}/components")`; `url` e `thingName` são Path; resposta `ThingComponentResult`.
- `ThingApi.getThingDetail(url, thingName)`: `@GET("{url}/v1/things/{thingName}/details")`; `url` e `thingName` são Path; resposta `ThingDetail`.
- A resposta de `getThingList` é uma lista paginada de `ThingInfo`; não há evidência nesta extracção de que o DTO ThingInfo contenha directamente `CameraBasicInfo` ou `CameraComponent`.
- A interface separa explicitamente metadados/lista de dispositivo dos pedidos de componentes e detalhes. Isto aponta para uma sequência potencial de população mais rica: listar ThingInfo, obter componentes/detalhes quando necessário, converter para ThingDevice e só depois materializar ALCameraDevice/contexto. A sequência concreta de chamadas e o mapeamento de componentes ainda não estão demonstrados.
- A enumeração de nomes de ficheiros no artefacto anterior não incluía o conteúdo integral de todos os DTOs; por isso, não concluir ainda que ThingComponentResult/ThingDetail contêm CameraComponent, nem que basta chamar estes endpoints para construir o contexto de câmara.

**Impacto na viabilidade**
- A via Thing cloud tem uma superfície HTTP identificável e é mais promissora do que depender da cache privada da aplicação oficial, que continua inacessível a uma app independente por isolamento UID.
- Porém, reproduzir manualmente três GETs não é equivalente a executar o pipeline oficial: continuam por apurar URL/região apropriada, autenticação/interceptors, paginação/filtros usados pelo refresh, DTOs específicos MERCUSYS, conversão ThingInfo→ThingDevice, enriquecimento por componentes/detalhes, capacidades e registo global requerido pela factory SD.
- Não enviar ainda pedidos de teste à API Thing nem assumir que a conta tem permissões/capacidades necessárias. A autenticação AccountV2 validada não prova por si só que o token/contexto ThingApi está correctamente preparado.

**Próxima auditoria focada**
- Criar uma auditoria JADX de conteúdo integral para `ThingInfo`, `ThingDevice`, `ThingComponentResult`, `ThingComponent`, `ThingDetail`, `CameraBasicInfo` e `CameraComponent`, incluindo getters/setters e campos serializados.
- Procurar callsites concretos de `getThingComponent` e `getThingDetail` em `ThingCloudRepository`/repositórios de câmara, e seguir a transformação para `CameraBasicInfo` e `ALCameraDevice`.
- Identificar se o refresh de câmaras MERCUSYS usa estes endpoints ou uma rota específica/serviço de enriquecimento; não inferir a partir da existência das interfaces.
- Só depois decidir se é possível implementar um adaptador Thing cloud suportado e um PoC do motor SD sem importar a Application inteira.
- Sem alterações ao código da app, sem APK nova, sem execução do motor SD e sem teste Pixel nesta etapa. O fallback Accessibility 0.11.11 mantém-se comprovado, mas não é promovido a arquitectura final.


### 13.45.13 — origem oficial de CameraComponent identificada (22-12-2026)

**Execução e artefacto**
- Workflow `.github/workflows/mc210-sd-camera-component-origin-audit.yml`, commit `3f17a66b66eca08c3ad5c25fa277082a6944852c`.
- Run `51140474800`, job `157934533395`: completed/success; verificação APKM, JADX de todos os splits, recolha de DTOs/callsites e upload concluídos.
- Artefacto `mc210-sd-camera-component-origin-audit`, ID `17582961584`, SHA-256 ZIP `37263fbec0be9634d5c60495d182b0b74675efbfd21d51cf1c9763bee2849794`; ficheiro `camera-component-origin.txt` (51 816 linhas, ~6,8 MB).
- Análise estática de fontes JADX; não houve pedido à cloud, execução da app, nem teste no Pixel.

**DTOs e limites de cada endpoint**
- `ThingInfo` contém metadados Thing (identidade/nome, modelo, tipo, URLs de serviço, região, firmware/hardware, estado, etc.), mas não tem campo `CameraBasicInfo` nem `CameraComponent`.
- `ThingDetail` é igualmente metadados gerais (tipo/categoria/modelo, versões, MAC/IP, onboarding, etc.); não contém `CameraBasicInfo` nem `CameraComponent`.
- `ThingComponentResult` contém `component_list`, uma lista de `ThingComponent`; cada elemento tem apenas `id` e `ver_code`. Portanto, o endpoint `/v1/things/{thingName}/components` não devolve directamente o modelo CameraComponent da camada de câmara.
- `CameraComponent` é outro modelo: recebe uma lista de `ComponentBean` (campo serializado `app_component_list`) e expõe as capacidades da câmara (incluindo suporte de playback e outras funções). Não confundir `ThingComponent` com `ComponentBean`/CameraComponent.

**Descoberta principal — conversão oficial em CommonCameraRepository**
- `CommonCameraRepository.H3()` primeiro consulta o `ALCameraDevice` do `TPCameraDeviceContext`. Se já existir `CameraComponent`, devolve resultado vazio/concluído sem novo pedido.
- Se faltar, obtém `ThingCloudRepository`, lê `TPCameraDeviceContext.getThingUrl()` e `getThingName()`, chama `ThingCloudRepository.C1(url, thingName)` (que delega em `ThingApi.getThingComponent`), e encadeia callbacks.
- `CommonCameraRepository.S1(ThingComponentResult)` percorre `component_list`; para cada `ThingComponent` cria `ComponentBean(id, verCode)`; constrói `CameraComponent(ArrayList<ComponentBean>)`.
- A transformação é portanto explícita e oficial: `ThingComponentResult → ThingComponent(id,verCode) → ComponentBean → CameraComponent`.
- O modelo é associado através do setter `ALCameraDevice.setCameraComponent(CameraComponent)`, que encaminha para `CameraBasicInfo.setCameraComponent`. O setter mostrado no DEX apenas atribui o campo; não inventa capacidades.
- O método `CommonCameraRepository.H3()` confirma que a URL Thing e o thingName vêm do contexto oficial da câmara. Isto reforça que a obtenção do componente é possível sem a cache local de CameraDeviceCache, desde que já exista um TPCameraDeviceContext válido e ThingCloudRepository configurado.
- Também foi encontrado um caminho alternativo de enriquecimento: callback baseado em `HomePageDeviceInfo` lê `deviceInfo`, `lastAlarmInfo` e `componentInfo`, e pode aplicar directamente `ALCameraDevice.setCameraComponent`. Não foi demonstrado que seja o caminho normal da MC210; manter como pista secundária.

**O que isto resolve e o que não resolve**
- Resolvida a origem de `CameraComponent`: o SDK pode derivá-lo do endpoint Thing components através de CommonCameraRepository.H3/S1; não é necessário inventar flags nem ler cache privada para obter este modelo, desde que o contexto esteja válido.
- `ThingInfo` continua a ser a origem dos dados gerais que permitem criar `ThingDevice`; `TPIoTClientManager.M3(ThingDevice)` é o conversor oficial para `ALCameraDevice` quando `isCameraObject()` é verdadeiro.
- A auditoria ainda não prova que o objecto `ALCameraDevice(ThingDevice)` isolado já tenha os campos e contexto necessários para o motor SD, nem que `H3()` seja invocado automaticamente no arranque/refresh para a MC210.
- Também não prova que o motor SD aceite um contexto criado fora do contentor oficial, nem que a Thing API possa ser chamada apenas com o token AccountV2 actualmente guardado pela MC210 Alert.
- A cache privada da MERCUSYS continua inacessível a uma app independente; não tentar ler ficheiros/preferências de outro UID.

**Próxima investigação concreta**
- Extrair integralmente `CommonCameraRepository.java`, `ALCameraDevice.java`, `TPCameraDeviceContext.java`, `TPIoTClientManager` (métodos M3/T4/U4/V4), e o construtor/provider de `ThingCloudRepository`.
- Mapear quem invoca `H3()`, como é criado o repositório, de onde recebe o `ThingApi` autenticado, e quais os campos de contexto obrigatórios.
- Confirmar como `TPCameraDeviceContext` obtém `thingUrl`, `thingName`, `deviceId`, `WifiCameraParam` e o objecto `ALCameraDevice`; separar campos vindos de ThingInfo dos vindos de TCDeviceBean/cache/TDP.
- Depois desenhar PoC de runtime oficial mínimo: inicializar contentor/repositórios suportados, carregar ThingInfo da MC210, converter com M3, construir contexto por caminho oficial, obter CameraComponent via H3 e só então pedir um clip SD de teste.
- Não implementar manualmente um `TPCameraDeviceContext` incompleto nem forçar capacidades/factory.
- Documento-mestre actualizado como fonte única. Sem APK nova, sem alteração ao fallback 0.11.11 e sem teste runtime/Pixel nesta etapa.


**Auditoria de seguimento — contexto e wiring (22-12-2026)**
- Workflow criado: `.github/workflows/mc210-sd-camera-runtime-context-audit.yml`, commit `cb5b2d5f9a8937bc14ade33f04f279e9cd72cefe`.
- Run `51141864493`, job `157939406235`: queued no último poll; ainda sem checkout/artefacto. Não assumir execução concluída.
- Extracção prevista: fontes integrais de `ALCameraDevice`, `TPCameraDeviceContext`, `CameraDeviceCache`, `TPIoTClientManager`, `ThingCloudRepository`, `ThingApi`, `ThingInfo`, `ThingDevice`, `CameraBasicInfo`; callsites de construção de contexto, M3/T4/U4/V4, invocação H3, criação do repositório e interceptors de autenticação.
- Próxima acção imediata: consultar run `51141864493`, descarregar artefacto quando concluído e fechar a origem de `thingUrl/thingName`, autenticação ThingApi e requisitos mínimos de `TPCameraDeviceContext`.


### 13.45.14 — runtime context da câmara e wiring do ThingCloudRepository (22-12-2026)

**Execução e artefacto**
- Workflow: `.github/workflows/mc210-sd-camera-runtime-context-audit.yml`.
- Commit do workflow: `cb5b2d5f9a8937bc14ade33f04f279e9cd72cefe`.
- Run `51141864493`, job `157939406235`: completed/success; checkout, verificação/extracção do APKM, JADX dos splits, extracção do contexto/runtime e upload concluídos.
- Artefacto `mc210-sd-camera-runtime-context-audit`, ID `17581898835`, ZIP SHA-256 `b84d1bdafbbc43218754398cb8a2ce7df2d422839ee69f97f62bd3c36333787c`.
- Conteúdo: `runtime-context-audit.txt`, 9 253 567 bytes. Artefacto descarregado e inspeccionado. Análise estática JADX; não houve execução do SDK, pedidos Thing API nem teste no Pixel.

**ALCameraDevice — construtores e completude**
- Existem construtores oficiais para `TCDeviceBean`, `ThingDevice`, `CameraDeviceCache` e `TDPCameraDevice`.
- `ALCameraDevice(ThingDevice)` guarda essencialmente o ThingDevice, inicializa estado interno base e objectos auxiliares; não cria por si só `CameraBasicInfo`, `CameraComponent`, dados TDP nem credenciais LAT.
- `ALCameraDevice(TCDeviceBean)` guarda o modelo cloud TC; também não demonstra, isoladamente, que todos os campos específicos de câmara estejam enriquecidos.
- `ALCameraDevice(CameraDeviceCache)` é substancialmente mais completo: recupera `TCDeviceBean`, `CameraBasicInfo`, `ThingDevice`, estado, TTL, dados LAT, dados de canal, capacidades H.265/privacidade e WebRTC. Esta é a razão técnica para não substituir a cache por um objecto fabricado/incompleto.
- O construtor ThingDevice é uma porta legítima para começar a materialização, mas não é prova de prontidão para o motor SD.

**TPCameraDeviceContext e registo global**
- `TPCameraDeviceContext(lt.b, ALCameraDevice)` associa o contexto de conta e o objecto ALCameraDevice; define `deviceIdMD5` a partir do dispositivo e guarda o objecto como `iotDevice`.
- `TPIoTClientManager.U4(ALCameraDevice)` delega em `V4(device, accountContext)`.
- `V4` reutiliza contexto existente quando aplicável e actualiza o respectivo IoTDevice; caso contrário cria TPCameraDeviceContext com o contexto de conta e regista-o no mapa global de contextos. Depois chama `G5(context)`.
- `W4(deviceId)` procura o contexto e o dispositivo nos mapas internos; se necessário pode criar contexto sem dispositivo, ou com ALCameraDevice existente. Portanto, `TPIoTClientManager.T1(deviceId)` não garante por si só um contexto completo: o resultado depende da população prévia dos mapas.
- A factory e o broker SD continuam dependentes do registo global oficial e das capacidades/modelos associados; criar directamente um contexto com um `ALCameraDevice(ThingDevice)` não reproduz automaticamente a sincronização oficial.

**ThingCloudRepository — origem e dependências**
- O construtor `ThingCloudRepository(h90.a)` recebe o cliente HTTP/Retrofit oficial. Obtém `ThingApi`, `MatterThingApi`, `InfraredApi`, `AsyncApi`, `RobotThingApi` e `AccountApi` a partir de `h90.a.u()`; resolve ainda `MqttRepository`, `IoTJwtManager` e `IoTEdgeRegionTransfer` através do contentor DI.
- Isto confirma que não basta instanciar ThingCloudRepository com uma URL: precisa do cliente oficial configurado e do contentor de dependências que fornece os restantes serviços.
- O construtor não recebe directamente um token String; a autenticação e a configuração de URL vivem no cliente HTTP/Retrofit e nos serviços/contextos que o alimentam. A auditoria presente não fechou ainda a cadeia de criação de `h90.a`, os interceptors concretos usados por ThingApi, nem a compatibilidade do token AccountV2 já persistido pela MC210 Alert.
- O acesso estático `TPIoTClientManager.T1(deviceId)` resolve o manager a partir de `fx0.a.h()` e do contentor `qt.f`; é mais uma confirmação de que o runtime espera o ambiente DI oficial.

**Implicação para a arquitectura**
- A auditoria confirma que há uma sequência de construção oficial e que o contexto não é apenas um POJO isolado: precisa de `lt.b` (contexto de conta), ALCameraDevice completo, registo nos mapas globais e dependências cloud/IoT configuradas.
- O caminho Thing cloud continua promissor: ThingInfo → ThingDevice → ALCameraDevice; Thing components → CameraComponent via CommonCameraRepository.H3/S1; contexto oficial via TPIoTClientManager.U4/V4. Porém, ainda não está demonstrado que estes passos, executados numa app independente, produzam todos os dados e registos necessários à factory SD.
- Não tentar ler a cache privada da MERCUSYS, não fabricar CameraBasicInfo/capacidades, não construir um `lt.b` artificial e não forçar flags do selector SD.
- A auditoria também não altera a conclusão sobre o sandbox Android: a app independente não pode ler os ficheiros/preferências privadas de `com.mercusys.halo`.

**Próxima investigação concreta**
1. Seguir os callsites completos de `CommonCameraRepository.H3()`: identificar quem o invoca no fluxo real de câmara, se é chamado depois de `M3/U4`, e como é obtido o CommonCameraRepository do contentor.
2. Seguir a criação de `h90.a` e o grafo de DI de `ThingCloudRepository`: URL/base URL, interceptors, autenticação, conta/contexto e eventual dependência de IoTJwtManager. Não expor tokens nem valores de instância.
3. Auditar o contrato e os campos de `ThingDevice`, `CameraBasicInfo`, `WifiCameraParam` e `CameraLATInfo` para determinar quais podem ser legitimamente preenchidos por ThingInfo/Thing components e quais exigem TCDeviceBean, cache ou TDP.
4. Identificar a sequência oficial de refresh que popula `TPIoTClientManager` e cria o `lt.b` activo; determinar se pode ser usada através de SDK/API distribuível e licenciado numa app independente.
5. Só depois preparar uma PoC mínima e isolada do motor SD, inicialmente com selecção manual do clip e validação de MP4. Não ligar ainda o FCM nem alterar o fallback 0.11.11.

**Estado do projecto**
- O fallback Accessibility 0.11.11 continua a ter dois testes end-to-end consecutivos bem-sucedidos, mas depende da UI MERCUSYS e não resolve a exigência de funcionamento com o Pixel bloqueado.
- A integração directa do motor SD permanece não implementada e não testada.
- Sem APK nova, sem alteração ao fallback, sem pedidos mutáveis à cloud e sem teste runtime/Pixel nesta etapa.
- Este resultado e as próximas acções ficam registados neste documento-mestre único.


### 13.45.15 — auditoria dirigida da autenticação Thing API e wiring de repositórios (22-12-2026)

- Criado workflow `.github/workflows/mc210-sd-thing-runtime-auth-wiring-audit.yml`.
- Commit: `264b39b8ad9aa012c2066b460e1fa7ee78bc60c0`.
- Run `51153139253`: estado `queued` no momento do registo; ainda sem job/logs/artefacto. **Não assumir que arrancou ou terminou.**
- Artefacto esperado: `mc210-sd-thing-runtime-auth-wiring-audit`.
- Objectivo: extrair fontes e callsites completos do CommonCameraRepository/ThingCloudRepository, origem de `h90.a`, criação do ThingApi, interceptors e autenticação, inicialização DI e relação entre Thing components, CameraComponent e o runtime de câmara.
- O workflow usa exclusivamente o APKM MERCUSYS 2.4.931 já verificado por SHA-256 e JADX; não executa pedidos cloud nem altera dados da conta.
- Próxima acção: consultar run `51153139253`; quando terminar, descarregar e inspeccionar o artefacto, validar as classes/callsites e registar resultados neste documento-mestre.
- O commit documental imediatamente anterior foi `2a6e7546877d6d0fd19738e2940ede1b1ff553bc`, que acrescentou a secção 13.45.14. A nova secção regista apenas o workflow e o seu estado inicial; não antecipa resultados.


### 13.45.16 — resultado da auditoria Thing runtime/auth (22-12-2026)

**Execução**
- Workflow `.github/workflows/mc210-sd-thing-runtime-auth-wiring-audit.yml`.
- Run `51153139253`, job `157978650852`: completed/success; todos os passos, incluindo extracção e upload, concluídos.
- Artefacto `17586139561`, `mc210-sd-thing-runtime-auth-wiring-audit`, ZIP SHA-256 `3ea1155e63919fc12d02da14238664b14cbb5335642ae86807824cbf45c023d2`.
- Relatório `thing-runtime-auth-wiring-audit.txt`, 23 590 048 bytes / 194 733 linhas. Análise estática JADX, sem chamadas cloud nem execução do SDK.
**CloudEnvironmentInitTask / cliente cloud**- `CloudEnvironmentInitTask.run()` prepara `lt.a` a partir do contexto de conta `lt.b` e dos parâmetros de ambiente cloud; aplica configuração de ambiente, pinning e interceptors, constrói parâmetros de serviço e chama `fx0.a.o(accountContext, cloudEnvironment, appServerBaseUrl, serviceIds)`.
- Só depois resolve `h90.a` por `fx0.a.h()` e obtém `TPIoTClientManager` através do contentor `qt.f`.
- Isto confirma que o cliente HTTP usado pelo ThingApi é parte de um ambiente cloud inicializado com `lt.b`, não um Retrofit autónomo configurável apenas com token e URL.
- O relatório contém referências aos interceptors de base e à configuração, mas não permite ainda fechar, sem ambiguidade, a implementação concreta de cada interceptor do ThingApi nem provar que a sessão AccountV2 criada pela MC210 Alert pode alimentar este contentor.
- Não copiar cabeçalhos, pins ou valores de configuração sensíveis para a documentação operacional; manter apenas os nomes dos mecanismos.

**ThingCloudRepository**
- O construtor recebe `h90.a`; através de `h90.a.u()` obtém a instância Retrofit/serviços e resolve `ThingApi`, `MatterThingApi`, `InfraredApi`, `AsyncApi`, `RobotThingApi` e `AccountApi`.
- Resolve adicionalmente `MqttRepository`, `IoTJwtManager` e `IoTEdgeRegionTransfer` pelo contentor DI.
- `C1(url,thingName)` chama `ThingApi.getThingComponent(url,thingName)` e aplica o scheduler cloud. A rota e o contrato do endpoint já tinham sido confirmados na secção 13.45.12.
- O modelo de autenticação Thing API não pode ser inferido do login AccountV2 isoladamente. A cadeia depende do cliente HTTP construído no bootstrap e do contexto de conta oficial.

**CommonCameraRepository**
- O construtor recebe um `TPCameraDeviceContext`, extrai o `TCAccountContext` (`lt.b`), resolve `TCDeviceRepository` no contentor associado à conta e obtém `FirmwareManager` no mesmo contexto.
- Portanto, mesmo a obtenção de CameraComponent através do repositório pressupõe contexto oficial válido e contentor de conta inicializado.
- O caminho genérico de sincronização de componentes usa contexto Thing (thingUrl/thingName) e repositório base; ainda não foi isolado um callsite de aplicação que demonstre quando a MC210 passa por esse enriquecimento no fluxo de arranque. Não assumir que a simples construção de ALCameraDevice o invoca automaticamente.

**Conclusão técnica actualizada**
- A sequência mínima não é apenas ThingInfo → ALCameraDevice → TPCameraDeviceContext. Inclui: bootstrap cloud com `lt.b`; configuração oficial de ambiente e cliente `h90.a`; DI de repositórios; obtenção de ThingInfo/Thing components; enriquecimento de dados específicos da câmara; registo do contexto no TPIoTClientManager; preparação do MediaDevice/WifiCameraParam e do selector SD.
- A integração directa continua tecnicamente plausível, mas a app independente não tem ainda uma via suportada demonstrada para criar/reutilizar o contentor e a sessão cloud oficiais. O token AccountV2 já validado não é prova de equivalência com o estado `TCAccountContext`.
- Não ler cache privada, não construir manualmente `lt.b`, não inventar interceptors, nem importar indiscriminadamente código proprietário.

**Auditoria complementar lançada**
- O workflow foi alargado para extrair fontes integrais de `fx0.a`, classes de ambiente `lt.a/lt.b`, `CameraThingBaseRepository` e `AbstractThingRepository`, além de CommonCameraRepository e providers.
- Commit: `234fbdb3eccde9eee12ae5241f93acb48001c5bc`.
- A execução correspondente deve ser consultada antes de se considerar o wiring fechado; esta secção não antecipa os resultados da auditoria complementar.

**Próximo passo**
- Inspeccionar a execução do commit `234fbdb3eccde9eee12ae5241f93acb48001c5bc` e fechar: construção de `lt.b`, provider `fx0.a`, configuração do cliente HTTP, autenticação efectiva do ThingApi e origem do contexto de conta.
- Depois, avaliar se existe SDK/API oficialmente distribuível ou se a única via sustentável requer integração licenciada com os módulos oficiais. Só então desenhar a PoC do motor SD sem UI.


### 13.45.17 — estado da aplicação independente e limites de integração (22-12-2026)

- Inspeccionados `mc210-alert-poc/app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts` e `app/src/main/AndroidManifest.xml` no HEAD da branch.
- A aplicação independente usa AGP 8.7.3, Java 17, minSdk 26, targetSdk 35 e applicationId próprio `org.mc210alert.poc`. O build.gradle.kts da app não declara dependências AndroidX/TP-Link/MERCUSYS nem módulos SDK externos.
- A versão declarada no HEAD inspeccionado é `0.11.13` (versionCode 24). Isto é apenas o estado do código no repositório; não confirma a versão instalada no Pixel nem altera os resultados de teste 0.11.11 registados anteriormente.
- O Manifest declara a app independente, o NotificationListenerService e o AccessibilityService; não usa `com.mercusys.halo` como Application nem partilha o UID/sandbox da app oficial.
- Consequência: a integração directa do motor SD não pode ser feita simplesmente chamando classes da MERCUSYS por nome. É necessário identificar uma distribuição/SDK legalmente utilizável, dependências transitivas, Application/bootstrap e compatibilidade de runtime. O APKM de investigação é referência de análise, não dependência Gradle nem autorização de redistribuição.
- Não foram alterados build files, Manifest, serviços, versão, fallback ou APK. Nenhuma dependência proprietária foi adicionada.

**Auditoria complementar em curso**
- Run `51155690518`, job `157987548220`, commit `234fbdb3eccde9eee12ae5241f93acb48001c5bc`.
- Estado no último poll: checkout e verificação do APKM concluídos; JADX ainda em execução; extracção e artefacto pendentes.
- Objectivo: incluir fontes integrais de `fx0.a`, classes de ambiente de conta, repositórios base e providers para fechar o grafo de bootstrap/auth. Não antecipar resultados.


### 13.45.18 — resultado da auditoria complementar do bootstrap, contexto de conta e repositórios (22-12-2026)

**Execução e integridade**
- Workflow: `.github/workflows/mc210-sd-thing-runtime-auth-wiring-audit.yml`.
- Commit auditado: `234fbdb3eccde9eee12ae5241f93acb48001c5bc`.
- Run `51155690518`, job `157987548220`: completed/success; checkout, verificação do APKM, JADX, extracção e upload concluídos.
- Artefacto `mc210-sd-thing-runtime-auth-wiring-audit`, ID `17587498823`, ZIP SHA-256 `92fab17d28c987f5b615138a520ee459ce4096928766c34db9f0cb7b38798007`.
- Relatório `thing-runtime-auth-wiring-audit.txt`, 41 174 288 bytes. Descarregado e inspeccionado. Análise estática JADX; sem execução do SDK, pedidos Thing API ou teste no Pixel.

**Criação do contexto oficial de conta**
- `lt.b` é o `TCAccountContext`. O construtor recebe um `TCAccountBean` e `lt.a` (CloudEnvironmentParams); não recebe uma String de token isolada.
- O construtor configura o token no componente interno de autenticação e completa o mapa de app-server a partir dos parâmetros cloud, se necessário.
- O gestor global `b81.a` mantém contextos por utilizador. O método `l(InterfaceC0047a)` instala um provider oficial de configuração/conta; se já existir conta persistida, cria/obtém o contexto a partir desse `TCAccountBean`. Caso contrário, cria contexto sem conta autenticada e mantém também um contexto de teste.
- `b81.a.d(TCAccountBean)` constrói `lt.b` usando a configuração cloud fornecida pelo provider; `b81.a.i()` devolve o contexto activo ou o contexto base. O `TCAccountBean` activo é portanto parte essencial da identidade e estado cloud oficial.
- `AppContext.CloudEnvironmentInitTask` recebe um `lt.b` já existente. Copia os parâmetros de ambiente desse contexto para `lt.a`, configura pinning/interceptors e serviços cloud, chama `fx0.a.o(lt.b, lt.a, appServerBaseUrl, serviceIds)`, e só depois resolve o cliente `h90.a` e o `TPIoTClientManager` pelo contentor DI.
- O fluxo de inicialização não fabrica uma sessão a partir de um token arbitrário: pressupõe que o provider de conta já tenha produzido um `TCAccountBean` coerente com a configuração cloud da app.

**Provider HTTP e autenticação**
- `fx0.a` é o provider global `TPAppCloudContext`. Mantém o ambiente cloud, a configuração de serviços e clientes `h90.a` por conta; `h90.a` é construído com `TCAccountBean`, `lt.a`, URL base e parâmetros de serviços.
- `fx0.a.o(...)` instala a configuração global e cria clientes de base; quando recebe um `lt.b` com conta, resolve também o cliente dessa conta. `fx0.a.h()` devolve o cliente activo (ou o cliente de base, conforme o estado).
- `ThingCloudRepository` obtém ThingApi/serviços do Retrofit contido em `h90.a`, e os seus repositórios associados são resolvidos pelo contentor da conta. Não há evidência de uma configuração pública/suportada para injectar apenas o token AccountV2 e obter o mesmo runtime.
- A auditoria identificou a cadeia de contexto/provider, mas não demonstrou uma conversão suportada de `AccountV2`/token cifrado da MC210 Alert para `TCAccountBean` com os campos, endpoints e estado necessários. Não inferir equivalência entre os dois modelos de sessão.

**CameraThingBaseRepository e enriquecimento da câmara**
- `CameraThingBaseRepository(TPCameraDeviceContext)` extrai o contexto de conta do contexto da câmara, resolve `ThingCloudRepository` e `MqttRepository` no contentor associado a essa conta e cria o helper de subscrição/estado da câmara.
- `CommonCameraRepository.H3()` primeiro verifica se o `ALCameraDevice` do contexto já tem `CameraComponent`. Se não tiver, usa `ThingCloudRepository.C1(thingUrl, thingName)`; o callback transforma a resposta oficial `ThingComponentResult` numa lista de `ComponentBean` e num `CameraComponent`, e aplica-a ao `ALCameraDevice`.
- Isto fecha a origem de CameraComponent e confirma que o enriquecimento pode vir da Thing API sem ler a cache privada, mas apenas depois de existir um `TPCameraDeviceContext` e um repositório cloud válidos.
- A presença de `H3()` não prova que o método seja invocado automaticamente para a MC210 no fluxo de arranque, nem que um contexto criado fora do runtime oficial contenha todos os campos necessários ao selector SD.

**Conclusão e decisão de arquitectura**
- A auditoria fecha a cadeia estrutural: provider de conta → `TCAccountBean` → `lt.b` → bootstrap cloud `lt.a`/`fx0.a` → cliente `h90.a`/Retrofit → DI de repositórios → `TPCameraDeviceContext` → enriquecimento `CameraComponent` → registo global e runtime SD.
- Não fecha a ponte de autenticação: a MC210 Alert tem login AccountV2 validado, mas ainda não há prova de que possa criar legitimamente o `TCAccountBean`/contexto oficial ou inicializar o mesmo cliente cloud com suporte. A app independente também não tem o provider oficial, o bootstrap Application nem os módulos SDK no Gradle.
- A arquitectura directa continua tecnicamente plausível no interior do runtime MERCUSYS, mas a integração numa app independente não está demonstrada nem pronta para implementação. O APKM de engenharia continua a ser material de análise, não um SDK redistribuível nem autorização para incorporar código/binários.
- Não copiar classes ou módulos proprietários para a app, não tentar ler a sandbox privada, não fabricar `TCAccountBean`/`lt.b` incompletos, não reutilizar tokens fora do contrato oficial e não contornar autenticação/certificados.
- Não houve alterações à aplicação, Gradle, Manifest, serviços, versão, fallback ou APK; não houve pedidos cloud nem operações mutáveis.

**Próximo passo técnico**
1. Identificar, na documentação pública/contratual da TP-Link/MERCUSYS ou por contacto com o fornecedor, se existe SDK Android oficial e redistribuível que exponha o runtime de câmaras, Thing API e exportação SD, incluindo dependências e condições de licença.
2. Em paralelo, auditar a origem exacta do provider `b81.a.InterfaceC0047a` e a integração do login oficial com `TCAccountBean`, sem copiar dados privados nem credenciais. O objectivo é perceber se há API de sessão suportada, não reproduzir a implementação privada.
3. Se não existir SDK/API autorizada, não avançar para uma integração baseada em cópia de DEX/classes proprietárias. Reavaliar uma integração licenciada com a MERCUSYS ou manter o fallback Accessibility como opção com limitações explícitas.
4. Só com uma via autorizada e runtime completo preparar PoC isolada do motor SD; primeiro clip seleccionado manualmente, depois FCM→evento SD. Validar MP4 integral, reproduzível e publicação em DCIM/Halo, incluindo Pixel bloqueado.
5. Manter intacto o fallback 0.11.11 e os dois testes end-to-end bem-sucedidos até existir alternativa comprovada.

**Estado global após esta auditoria**
- A pesquisa estática do motor SD está suficientemente detalhada para identificar os componentes e a sequência interna.
- O bloqueio principal deixou de ser descobrir o motor de exportação: é obter legal e tecnicamente o runtime cloud oficial e o contexto de conta/dispositivo completo numa app independente.
- A exportação directa continua NÃO IMPLEMENTADA e NÃO TESTADA no Pixel. Não declarar sucesso.
- Documento-mestre único actualizado; não criar novo relatório autónomo.


### 13.45.19 — seguimento do provider de conta e ponte de login (22-12-2026)

**Execução**
- Workflow: `.github/workflows/mc210-sd-thing-runtime-auth-wiring-audit.yml`.
- Commit auditado: `ba03255e87b9c6f8dc6a35f8ece5624ab83c2336`.
- Run `51157785984`, job `157994777105`: completed/success; todos os passos, incluindo JADX e upload, concluídos.
- Artefacto `mc210-sd-thing-runtime-auth-wiring-audit`, ID `17589887845`, ZIP SHA-256 `52b742565fb0254ecbdab6ced52434e281719f9d0db42326291fb8eac6b5b63e`.
- Relatório `thing-runtime-auth-wiring-audit.txt`, 41 174 414 bytes / 606 533 linhas. Descarregado e inspeccionado. Análise estática JADX; sem execução do SDK ou teste no Pixel.

**Resultado**
- A classe `b81.a` (`TPAppCloudContext`) declara `InterfaceC0047a`, cujo contrato fornece: versão/identificador curto de app, `lt.a` (parâmetros cloud), `TCAccountBean`, tipo de subscrição de mensagens, componentes e lista de serviços.
- `b81.a.l(provider)` regista essa implementação. Se já existir `TCAccountBean` persistido no armazenamento privado oficial, cria/obtém o contexto autenticado; caso contrário cria contexto base sem conta e um contexto de teste a partir do provider.
- A auditoria complementar procurou implementações explícitas da interface, chamadas de registo e construções de `TCAccountBean`. **Não encontrou, no conjunto de fontes extraído, uma implementação concreta inequívoca nem um callsite de registo que permita reconstruir o provider.** A ausência no relatório não prova que o provider não exista: pode ser injectado por módulo/split, gerado por mecanismo de DI, ou não ter sido capturado pela pesquisa estática.
- O método `b81.a.l()` não é, por si só, uma API pública de login. É um ponto interno de instalação de configuração/conta; não há prova de que uma app externa possa chamar ou implementar este contrato de forma suportada.
- Portanto, a auditoria não encontrou ponte suportada de AccountV2 para `TCAccountBean`, nem demonstrou que o token cifrado validado na MC210 Alert possa alimentar o cliente Thing API.

**Decisão**
- Não construir manualmente um `TCAccountBean` a partir do token AccountV2, nem tentar reproduzir o provider privado ou os seus parâmetros. Isso não asseguraria identidade cloud, endpoints, refresh, serviços e autenticação coerentes.
- O caminho tecnicamente defensável passa agora por obter confirmação documental/contratual de um SDK Android distribuível ou uma API de integração da TP-Link/MERCUSYS. Em alternativa, solicitar ao fornecedor um módulo/licença que permita integrar o runtime de câmaras e exportação SD.
- Se o fornecedor não disponibilizar uma interface adequada, a integração directa numa aplicação independente fica sem base suportada; nesse caso manter o fallback Accessibility com a limitação explícita de depender da UI e do estado de desbloqueio.

**Estado**
- Nenhuma alteração à aplicação, Gradle, Manifest, serviços, versão, fallback ou APK.
- Nenhuma operação cloud mutável e nenhum teste no Pixel.
- Exportação directa continua NÃO IMPLEMENTADA e NÃO TESTADA.
- Documento-mestre actualizado; esta é a fonte única de retoma.


### 13.45.20 — avaliação de interfaces públicas e alternativas locais (22-12-2026)

**Documentação oficial MERCUSYS consultada**
- A página oficial da MC210 confirma armazenamento local microSD até 512 GB e suporte RTSP/ONVIF. Isto é compatibilidade de streaming/rede; não equivale a uma API de exportação de gravações SD.
- A FAQ oficial de download de gravações descreve o percurso para eventos SD: telefone ligado à mesma rede Wi-Fi da câmara, Playback → secção SD → seleccionar evento → Download. O artigo ressalva que a disponibilidade varia por modelo, hardware e firmware.
- A FAQ oficial RTSP/ONVIF MERCUSYS descreve câmaras wired compatíveis com RTSP e ONVIF Profile S para NVR/NAS/cliente de terceiros. Profile S cobre streaming; não demonstra acesso a arquivo de gravações SD.
- Não foi encontrada documentação pública oficial que declare a MC210 compatível com ONVIF Profile G (retrieval de gravações armazenadas), nem uma API pública MERCUSYS para listar e descarregar eventos microSD.
- A página TP-Link VIGI OpenAPI documenta operações de download de gravações, mas é uma interface específica de câmaras VIGI com OpenAPI habilitada. Não é compatível por inferência com a MC210 e não deve ser usada como base para implementar o cliente MC210.
- A pesquisa pública não localizou um SDK Android redistribuível para o runtime de câmaras MERCUSYS/MC210. Isto é uma ausência de evidência pública encontrada, não prova de que não exista programa SDK privado/partner.

**Implicação para a arquitectura**
- RTSP/ONVIF Profile S pode, em princípio, fornecer o stream de vídeo em directo a clientes terceiros, mas não satisfaz o requisito de exportar o evento histórico original guardado no microSD.
- O caminho oficial de download SD documentado pela MERCUSYS depende da app e da rede local. Isto reforça a hipótese de que a exportação SD pode usar o transporte local/P2P e não o serviço CloudVideo; contudo, a FAQ não publica o protocolo nem uma API.
- A próxima via técnica de investigação, se não houver SDK licenciado, é isolar o protocolo local de playback/download usado pelo motor SD, distinguindo autenticação local, descoberta/ligação, comando GetDownload, transporte e demux. Qualquer implementação deve respeitar autenticação e autorização do dispositivo, sem contornar mecanismos de segurança.
- Não substituir o motor SD por gravação RTSP do live view: isso não recupera o intervalo histórico exacto e pode perder partes do evento.

**Fontes oficiais**
- MERCUSYS MC210: especificações e compatibilidade RTSP/ONVIF — https://www.mercusys.com/pt/product/smart-camera/mc210/
- MERCUSYS FAQ 1180: exportação de vídeos, incluindo eventos SD na mesma rede Wi-Fi — https://www.mercusys.com/sg/faq-1180/
- MERCUSYS FAQ 1168: RTSP e ONVIF Profile S — https://www.mercusys.com/id/faq-1168/
- TP-Link VIGI OpenAPI (produto distinto, não aplicável à MC210 sem confirmação do fornecedor) — https://www.tp-link.com/us/support/faq/5198/

**Estado**
- A integração directa via runtime SDK permanece sem via pública/suportada demonstrada.
- O protocolo SD local ainda não foi isolado de ponta a ponta numa implementação independente.
- Nenhuma alteração à aplicação ou APK; fallback 0.11.11 preservado.### 13.45.21 — auditoria dirigida do transporte SD local lançada (22-12-2026)- Novo workflow: `.github/workflows/mc210-sd-local-transport-audit.yml`.- Commit: `8c57915999ef50adde404db02f1f3a938f7fe137`.- Run `51159237754`, job `157999814338`: queued no último poll. Ainda sem checkout, análise ou artefacto; não assumir conclusão.- Objectivo: extrair fontes integrais e callsites do motor SD, selector/factory, broker de sessões, pedido GetDownload, ligação/socket, autenticação, BaseConnection e transporte HTTP/stream. Determinar que partes dependem realmente do contexto cloud/DI e que partes dependem de ligação local/P2P à câmara.- O workflow usa o APKM 2.4.931 já verificado pelo SHA-256 registado; apenas análise estática. Não executa pedidos cloud, não altera dados e não gera APK.- A análise pública da secção 13.45.20 sugere que o caminho de download SD é local à rede Wi-Fi e distinto de RTSP/ONVIF Profile S. O novo workflow pretende confirmar no código se o motor SD pode ser separado do bootstrap cloud, sem fabricar contexto nem contornar autenticação.- Foram também desencadeadas execuções automáticas do workflow de auditoria do menu Download devido a commits documentais: Run `51159104527` estava em progresso na descodificação de recursos; Run `51159199866` estava queued. Estes runs são auxiliares e não alteram a conclusão funcional.- Próxima acção: consultar Run `51159237754`, analisar o artefacto, mapear dependências locais e decidir se existe uma PoC independente legítima. Manter fallback 0.11.11 inalterado.### 13.45.22 — resultados da auditoria do transporte SD local e menu Download (22-12-2026)
**Execuções concluídas**
- Workflow `.github/workflows/mc210-sd-local-transport-audit.yml`: Run `51159237754`, commit `8c57915999ef50adde404db02f1f3a938f7fe137`, job `157999814338`: completed/success; extracção e upload concluídos.
- Artefacto `mc210-sd-local-transport-audit`, ID `17590141884`, ZIP SHA-256 `1e93970c1598c5d2ed171f0679be365d0a481369bd271a2e9a8a33f17b24e72f` (relatório de aproximadamente 64,7 MB; 1 025 257 linhas).
- Workflow de menu Download: Runs `51159104527` (job `157999359650`) e `51159199866` (job `157999681429`), ambos completed/success. Artefactos IDs `17589284370` e `17589193862`. Os ficheiros extraídos dos dois ZIPs são byte-a-byte idênticos; são duas execuções redundantes da mesma auditoria, não duas confirmações independentes de comportamento.
- SHA-256 dos ZIPs de menu: `fa18fdaced8357cd6d46b31c1a8d206f846f4555604dd8ab2c02732aa9a1196f` e `2f6f246b0bb5470313b184a635b082be538e0f7e195d28be6620454d53aeefad`.
- Todos os artefactos foram descarregados e inspeccionados. Análise estática JADX/DEX e recursos; sem execução do SDK, pedidos à câmara ou teste no Pixel.

**O que o transporte local confirma**
- O pedido de vídeo SD é representado por `GetDownloadParams`, serializado dentro de `StreamControlRequest`. O payload inclui identificador de câmara, MAC, canais, client ID, intervalo temporal, streams, tipo de evento, player/file IDs e configuração de áudio. Não é um URL de ficheiro cloud nem uma chamada HTTP REST genérica.
- O gestor de streams `cb1.t1` mantém gestores, callbacks, sessões e clientes de controlo por dispositivo. O gestor de stream de imagem `cb1.g0` mostra concretamente a dependência de estado global: resolve `TPMediaDevice` através de `h31.c.p(deviceId)`, consulta estado/capacidades globais, recebe `WifiCameraParam` e uma ligação já estabelecida, e constrói o cliente de controlo com IP/porta, tipo de ligação e nonces de aplicação/dispositivo.
- `BaseConnection` contém IP, porta, tipo de ligação, flag local, estado de pré-ligação, nonces, parâmetros de câmara e metadados de transporte. A classe de ligação de vídeo `rc1.b` estende o cliente de stream/control e usa o caminho de recepção de dados; a negociação de sessão e o transporte não são equivalentes a copiar apenas o método que cria `GetDownloadParams`.
- A cadeia de exportação SD anteriormente mapeada (`TPIoTClientManager`/contexto de câmara → selector/factory → broker de sessões → `GetDownload` → conexão autenticada → blocos de stream → demux → `MediaMuxer` → publicação) mantém dependências do runtime global de dispositivo e do gestor de conexões. O transporte é local/P2P/relay em termos de conexão e não depende de abrir a Activity para transferir os bytes, mas isso não significa que seja autónomo do SDK.
- A auditoria identifica propriedades e contratos de transporte; não determina qual modalidade (LAN directa, P2P ou relay) será seleccionada na MC210 concreta em cada condição de rede. Também não demonstra que o token AccountV2, isoladamente, seja suficiente para estabelecer a ligação ou obter os parâmetros oficiais.

**Menu Download**
- O adaptador `SdPlayBackSnapshotNewViAdapter.n2(SnapshotBean, position)` constrói o bottom sheet contextual e só acrescenta a acção Download quando `J1(SnapshotBean)` devolve verdadeiro. A acção é associada ao callback específico do item, não a um comando genérico do leitor.
- O recurso de interface confirma a acção `memory_download`; os métodos de callback e call graph extraídos apontam para o fluxo oficial de clip SD já descrito nas secções anteriores.
- A auditoria auxiliar não altera o resultado dos testes reais: no Pixel, a automação 0.11.11 já executou overflow → Download com sucesso em dois eventos consecutivos. A auditoria de menu não é novo teste end-to-end nem valida uma implementação independente.

**Conclusão técnica actualizada**
- Há uma distinção importante: o motor de transferência SD não precisa de manter a UI MERCUSYS aberta durante a transferência; porém precisa de uma conexão válida, parâmetros/capacidades de câmara e estado de runtime que, no código oficial, são fornecidos por gestores globais e pelo SDK.
- Portanto, a hipótese de isolar o protocolo local sem qualquer runtime oficial ficou mais fraca. Não é seguro nem tecnicamente fundamentado criar uma implementação própria apenas com o endereço IP, porta e um payload GetDownload: faltariam a obtenção autorizada da conexão, a negociação, os nonces/estado de sessão, o contexto e a selecção correcta do transporte.
- A via preferida continua a ser SDK/API oficial licenciada ou integração suportada pelo fornecedor. Não copiar classes DEX, não fabricar `TPMediaDevice`/`WifiCameraParam`/conexões e não contornar autenticação. O facto de o protocolo ser local não elimina estas dependências.
- O motor oficial continua a ser uma boa arquitectura de destino se obtivermos o runtime distribuível. A camada de aplicação MC210 Alert poderá continuar independente da UI e executar a exportação em serviço Android, sujeito a validação de foreground execution, Doze e bloqueio do Pixel.

**Próximo passo**
1. Fazer uma auditoria final dirigida à origem do objecto de ligação de vídeo (`u91.a`/implementadores e gestor de pré-conexão), à construção/fornecimento de `WifiCameraParam` e à dependência concreta do `TPIoTClientManager` no selector SD. A pergunta é se há uma API de SDK oficial utilizável sem Activity, não se podemos reproduzir o protocolo por engenharia inversa.
2. Preparar em paralelo um pedido técnico à MERCUSYS/TP-Link para SDK Android/partner API que exponha listagem de eventos SD e exportação, incluindo redistribuição e uso em segundo plano.
3. Não iniciar uma implementação de socket/protocolo própria sem contrato de integração e autorização do fornecedor. Preservar o fallback 0.11.11, já validado em dois testes reais.
4. Não alterar versão nem gerar APK nesta etapa. Não houve mudanças ao código da app, nem teste no Pixel.

**Estado**
- Transporte SD local: mapeado estruturalmente, mas não isolado como biblioteca independente.
- Dependência de UI durante a transferência: não é inerente ao transporte; a obtenção do contexto e da conexão oficial continua dependente do runtime SDK.- Integração directa em app independente: NÃO IMPLEMENTADA e NÃO TESTADA.- Exportação pelo fallback 0.11.11: dois testes end-to-end bem-sucedidos anteriormente confirmados pelo utilizador; não confundir com a integração directa.
- Documento-mestre único actualizado; não criar novo relatório autónomo.


### 13.45.23 — auditoria de proveniência da ligação e dos parâmetros da câmara lançada (22-12-2026)

- Novo workflow: `.github/workflows/mc210-sd-connection-provenance-audit.yml`.
- Commit de criação: `e86acb83cacc9a8b1647bb63f27c08f9b3d60000`.
- Objectivo: rastrear os implementadores e fornecedores de `u91.a`/ligações, a origem de `WifiCameraParam`, o contexto `TPMediaDevice` e a dependência do selector SD relativamente ao `TPIoTClientManager`. A pergunta concreta é se existe uma API oficial sem Activity que entregue uma ligação SD autenticada e parâmetros completos.
- A criação inicial do workflow não desencadeou a execução; uma segunda alteração ao próprio workflow activou-a.
- O workflow verifica o SHA-256 do APKM já registado, extrai todos os APK splits e usa JADX. Não executa pedidos à câmara, não modifica dados e não gera APK.
- A auditoria anterior, secção 13.45.22, mostrou que o gestor de stream resolve `TPMediaDevice` a partir do estado global e recebe `WifiCameraParam` e uma ligação já estabelecida, usando IP/porta, tipo de ligação e nonces. Esta nova extracção procura a origem desses objectos, não repetir a análise do payload GetDownload.
- Estado da aplicação mantém-se: nenhuma alteração ao código Android, Gradle, Manifest, serviços, versão ou fallback; integração directa não implementada nem testada no Pixel.

- Activação: commit `c3c6eb967a7bc323f1c83847fb395b7dccdf0235` (alteração do próprio workflow).
- Run criado: `51161820805`, job `158008819736`; estado no último poll: in_progress, checkout em curso. Ainda sem resultado de extracção ou artefacto.
- Um novo run redundante da auditoria de recursos/menu, `51161780544`, também está em progresso devido à actualização documental; não é prioritário, pois os dois runs anteriores produziram artefactos idênticos.



### 13.45.24 — resultados da proveniência da ligação e nova auditoria dos objectos runtime (22-12-2026)

**Execuções e artefactos inspeccionados**
- Run `51161820805`, job `158008819736`: completed/success. Artefacto `mc210-sd-connection-provenance-audit`, ID `17589943549`, ZIP SHA-256 `bf724cce77819b88bfb92a39d0d1ed954dfc91592cb1cac44b5d089c3b096999`; relatório 2 925 466 bytes.
- Auditorias de menu: Runs `51159104527` e `51159199866`, ambos completed/success. Artefactos `17589284370` e `17589193862`; os ficheiros internos são byte-a-byte idênticos, pelo que são execuções redundantes, não confirmações independentes.
- Os três artefactos foram descarregados e inspeccionados. A análise é estática (JADX/DEX); não houve execução do SDK, pedidos à câmara, alteração de conta nem teste no Pixel.

**Resultados de proveniência**
- `BaseConnection` contém o estado efectivo da ligação: tipo, IP, porta, flag local, estado de pré-ligação, nonces app/device, modelo, `WifiCameraParam`, parâmetros comuns e dados de transporte. A classe não cria nem descobre por si própria a ligação; recebe valores preenchidos por componentes de pré-conexão/gestão.
- O caminho de controlo/stream resolve `TPMediaDevice` através de `h31.c.p(deviceId)`, isto é, consulta um registo global por identificador. O objecto multimédia é usado juntamente com `WifiCameraParam` e uma ligação já estabelecida. A auditoria anterior já tinha mostrado que o motor SD depende deste estado global.
- `WifiCameraParam` é um contentor simples com deviceId, MAC, deviceType e flag DualShot. A sua simplicidade estrutural não significa que seja suficiente para exportar: o selector SD e os gestores usam-no em conjunto com o registo de dispositivo e a conexão autenticada.
- Foram encontrados callsites de construção de `WifiCameraParam` em ecrãs/viewmodels de playback. Em particular, `PlaybackClipPlayViewModel` e `PlaybackClipPlayActivity` atribuem explicitamente `EnumDeviceType.TAPO_CAMERA` em caminhos de UI Tapo. **Não reutilizar esses callsites como construtor da MC210** nem inferir que esse deviceType representa a câmara MERCUSYS; é necessário localizar o caminho específico aplicável à MC210.
- O relatório contém callsites de leitura/atribuição de `WifiCameraParam` e consultas globais, mas não fecha a origem final do fornecedor de conexão para a MC210 nem prova uma API pública que entregue `BaseConnection` autenticada sem o runtime oficial.
- Consequentemente, não ficou demonstrado que possamos criar um `BaseConnection` a partir de IP/porta conhecidos, nem que a ligação possa ser obtida sem o gestor de pré-conexão, o estado IoT global e os nonces/negociação oficiais.

**Menu Download — interpretação corrigida**
- `SdPlayBackSnapshotNewViAdapter.n2(SnapshotBean, position)` só inclui a acção Download se o predicado privado `J1(SnapshotBean)` devolver true.
- O item Download recebe um callback específico para o SnapshotBean seleccionado. Isto confirma que a exportação é iniciada no contexto do evento SD individual e não através de um comando genérico do leitor.
- Os dois relatórios DEX de menu são duplicados e não contêm, por si só, a implementação integral de `J1` e do callback associado. Não atribuir ao predicado critérios concretos ainda não lidos. A cadeia de exportação que se segue ao callback continua identificada nas secções anteriores.
- Os dois testes end-to-end anteriores no Pixel continuam a ser a prova funcional do fallback 0.11.11; as auditorias estáticas não constituem novos testes.

**Nova auditoria dirigida**
- Criado workflow `.github/workflows/mc210-sd-runtime-object-origin-audit.yml`, commit `f8ccd5e5a6262da5c6301d422e9b4c67ee2e867a`.
- Objectivo: extrair integralmente `h31/c` (origem de `TPMediaDevice`), os fornecedores/implementadores de conexão e pré-conexão, o selector SD, os viewmodels/adaptadores de playback SD, o predicado `J1` e o callback Download, e todos os callsites de construção de `WifiCameraParam` com contexto suficiente para distinguir MERCUSYS de Tapo.
- O workflow usa o APKM 2.4.931 já verificado, descompila todos os splits e limita-se a análise estática. Não envia pedidos, não altera dados e não gera APK.
- A execução é desencadeada pelo commit do workflow. Run/artefacto ainda por confirmar neste registo; consultar a execução associada ao commit antes de assumir estado.
**Decisão e estado**
- A evidência confirma que o transporte SD pode correr sem Activity durante a transferência, mas não revela ainda uma API independente para construir/obter os objectos oficiais que o motor exige.- Não fabricar `TPMediaDevice`, `WifiCameraParam`, nonces ou `BaseConnection`; não reproduzir o protocolo de ligação por tentativa.
- Não copiar classes DEX proprietárias para a aplicação nem adicionar dependências ao APKM de investigação. A integração suportada continua dependente de SDK/API distribuível/licenciado ou de uma interface formal do fornecedor.
- Nenhuma alteração ao código Android, Gradle, Manifest, serviços, versão ou fallback; nenhuma APK nova. A exportação directa continua NÃO IMPLEMENTADA e NÃO TESTADA.
- O fallback 0.11.11 permanece intacto e com os dois testes reais de exportação anteriormente confirmados pelo utilizador.- Este documento continua a ser o único documento-mestre de retoma; não foi criado relatório autónomo.


- Actualização de execução: commit do workflow `f8ccd5e5a6262da5c6301d422e9b4c67ee2e867a` desencadeou Run `51165498634`, job `158021566450`. No último poll, checkout concluído e verificação/extracção do APKM em curso; JADX e extracção dirigida ainda pendentes. Não há artefacto nem resultado técnico adicional até ao momento.


### 13.45.25 — resultados da auditoria dos objectos runtime e ligação de vídeo SD (22-12-2026)

**Execução e artefacto**
- Workflow `.github/workflows/mc210-sd-runtime-object-origin-audit.yml`, commit `f8ccd5e5a6262da5c6301d422e9b4c67ee2e867a`.
- Run `51165498634`, job `158021566450`: completed/success; todos os passos, incluindo JADX e upload, concluídos.
- Artefacto `mc210-sd-runtime-object-origin-audit`, ID `17593367795`, ZIP SHA-256 `e7d820ebb3d2566aedfc5f741584fd9ff0d24e7b1960e23962d7e57833d60e4a`.
- Relatório `mc210-sd-runtime-object-origin-audit.txt`, 34 802 571 bytes. Artefacto descarregado e inspeccionado. Análise estática JADX; sem execução do SDK, pedidos à câmara ou teste no Pixel.

**TPMediaDevice — registo global**
- `h31.b` é o `MediaDeviceStore`: mantém um provider estático `h31.a`, instalado por `h31.b.a(provider)`.
- `h31.c.p(deviceId)` consulta esse provider e devolve `TPMediaDevice`; se o provider global não estiver instalado, devolve null. As funções de capacidades/modelo recorrem repetidamente a esta consulta.
- A auditoria dirigida não identificou no conjunto extraído um implementador concreto de `h31.a` nem uma chamada inequívoca a `h31.b.a(...)`. Assim, o ponto de extensão é conhecido, mas a implementação e a sua instalação pelo runtime oficial continuam por localizar. Não assumir que basta instanciar `TPMediaDevice` manualmente.

**Ligação de vídeo — distinção importante**
- `rc1.b` é `VideoStreamConnection`, a classe associada a `StatStreamType.DOWNLOAD_VIDEO`; não confundir com `u91.a`/`v91.b`, que pertencem ao subsistema SplendidMoment/Image Download.
- `rc1.b` estende `i41.c`, cria sessão de stream através de `eb1.a`, usa o ID do dispositivo para consultar `TPMediaDevice`, obtém parâmetros de autenticação/localização do runtime e trata mensagens de sessão/stream. O pedido de vídeo não se resume a construir `BaseConnection` com IP/porta.
- `BaseConnection` é um contentor de estado, com IP/porta, tipo de ligação, estado de pré-conexão, nonces, `WifiCameraParam`, modelo, parâmetros comuns e tempos. O seu construtor inicializa apenas parte desse estado; o clone copia um subconjunto. A existência do construtor não representa uma ligação estabelecida.
- `hb1.e0` é `PreConnectionStore`, indexa ligações por tipo, gere estados/erros e consulta novamente `TPMediaDevice`. Isto confirma que o ciclo de vida da ligação depende de um gestor de pré-conexão e de registo global, não de um objecto fabricado isoladamente.
- A classe de stream de vídeo executa a negociação/autenticação e a troca de mensagens da sessão antes de receber o stream. Não reproduzir esta cadeia por tentativa nem preencher nonces/credenciais manualmente.

**WifiCameraParam e tipos de dispositivo**
- Os callsites de `PlaybackClipPlayActivity` e `SdPlayBackSnapshotNewViAdapter` que constam no relatório constroem parâmetros com `EnumDeviceType.TAPO_CAMERA`. São caminhos de UI Tapo e não demonstram o valor correcto para a MC210.
- A presença de vários callsites de construção de `WifiCameraParam` em ecrãs diferentes reforça que a origem deve ser rastreada no contexto do dispositivo e do percurso concreto, e não copiada de uma classe de UI semelhante.
- A consulta global `TPMediaDevice` fornece capacidades e classificação usadas por gestores e selector. O selector SD continua a depender do objecto registado e das flags/capacidades reais.

**Predicado do menu Download**
- O corpo de `SdPlayBackSnapshotNewViAdapter.J1(SnapshotBean)` foi finalmente extraído. Quando `SnapshotBean.q()` é nulo, avalia o campo de estado do adaptador e os métodos de classificação do evento; quando não é nulo, devolve o estado booleano do adaptador. O adapter de tablet tem uma variante mais simples.
- Isto é uma condição de elegibilidade da acção contextual, não a implementação do motor de exportação. A acção continua associada ao SnapshotBean específico.
- Ainda é necessário mapear os campos de SnapshotBean e o estado que inicializa o booleano do adapter para interpretar todos os ramos sem inferência. Não usar J1 como API de exportação.

**Conclusão**
- A auditoria reforça a separação entre UI e motor: o stream Download Video tem a sua própria classe de ligação e não requer, estruturalmente, que a Activity permaneça aberta durante a transferência.
- Contudo, a obtenção de `TPMediaDevice`, `WifiCameraParam`, pré-conexão e sessão autenticada permanece dependente do runtime global. Não foi identificada uma API independente que entregue esses objectos para a MC210.
- A investigação anterior de `ThingInfo`/Thing components não resolve por si só a instalação do provider `h31.a`, a população do `TPMediaDevice` nem o gestor de pré-conexão.
- Não copiar classes DEX, não fabricar provider/contextos/conexões e não reutilizar os parâmetros Tapo como se fossem os da MC210.

**Próxima acção**
- Nova auditoria estreita para localizar, em todos os splits, implementadores e callsites de `h31.a`/`h31.b.a`, origem de `TPMediaDevice` e ligação ao `MediaDeviceAPI`/gestor de pré-conexão; seguir também a inicialização do `WifiCameraParam` a partir do contexto específico MERCUSYS.
- Em paralelo, preparar a solicitação formal à MERCUSYS/TP-Link de SDK/API Android distribuível que exponha dispositivo, conexão autenticada e exportação SD em segundo plano.
- Preservar o fallback 0.11.11 sem alterações.

**Estado**
- Auditoria 51165498634: concluída com sucesso e inspeccionada.
- Integração directa: NÃO IMPLEMENTADA e NÃO TESTADA.
- APK/Gradle/Manifest/fallback: sem alterações.
- Documento-mestre único actualizado.


- Nova auditoria lançada: workflow `.github/workflows/mc210-sd-media-provider-registration-audit.yml`, commit `81f7902b5e5888702f7c7e65225b2908e88e93be`. Vai procurar implementadores/registo de `h31.a`, criação e registo de `TPMediaDevice`, fluxo de `WifiCameraParam` nos caminhos SD, mapeamento de tipo MERCUSYS e entrada no gestor de pré-conexão. O workflow foi criado; o run ainda não apareceu na consulta imediata por commit. Confirmar no próximo poll antes de considerar que iniciou.


- Confirmação de activação: commit `81f7902b5e5888702f7c7e65225b2908e88e93be` desencadeou Run `51167742534`, job `158029335283`; estado queued. Ainda sem checkout, análise ou artefacto.



### 13.45.26 — resultado da auditoria do provider multimédia e registo global (22-12-2026)

**Execução e integridade**
- Workflow: `.github/workflows/mc210-sd-media-provider-registration-audit.yml`.
- Commit do workflow: `81f7902b5e5888702f7c7e65225b2908e88e93be`.
- Run `51167742534`, job `158029335283`: completed/success; checkout, extracção dos splits, análise e upload concluídos.
- Artefacto `mc210-sd-media-provider-registration-audit`, ID `17593549794`; ZIP SHA-256 `6684691cbaee53f3beeaa7b3ac3290f5501d7bf96871754a91d3ff4b10044d4f`.
- Relatório `mc210-sd-media-provider-registration-audit.txt`, 8 300 063 bytes. O ZIP foi descarregado, a soma SHA-256 foi confirmada e o relatório inspeccionado. Análise estática JADX; sem execução do SDK, pedidos à câmara ou teste no Pixel.

**Correcção importante — o implementador de h31.a foi encontrado**
- A auditoria anterior não tinha localizado o provider concreto. Esta extracção encontrou `cb1.v1.a`, classe interna de `cb1.v1`, que implementa `h31.a`.
- `cb1.v1.a()` cria essa implementação e chama explicitamente `h31.b.a(provider)`. Portanto, o mecanismo de instalação do provider não é hipotético: existe um método concreto de registo.
- Os métodos do provider não mantêm um mapa autónomo de dispositivos. Delegam a consulta em `TPStreamConnectionManager.a(deviceId)` e, a partir do `TPMediaDevice` devolvido, expõem capacidades e dados de partilha, incluindo suporte de stream secundário, disponibilidade P2P, credenciais de partilha e suporte de pré-ligação relay para câmaras de bateria.
- Isto fecha a identidade da implementação e a forma de registo, mas não fecha ainda quem chama `cb1.v1.a()`, em que fase do ciclo de vida o faz, nem como `TPStreamConnectionManager` recebe os dispositivos e contextos para a MC210. A pesquisa dirigida não encontrou um callsite inequívoco do método de instalação. Não concluir que o provider esteja disponível numa app independente.

**MediaDeviceAPI — dependência circular/ordem de inicialização**
- `MediaDeviceAPI.realRefreshDeviceList(...)` verifica primeiro `h31.b.f159604a`; se não estiver instalado, devolve `false` sem actualizar a lista.
- Quando existe provider, converte cada `MediaDevice` recebido em `TPMediaDevice`, obtém `MediaDeviceListRepository` do contentor cloud e chama `refreshDeviceList`; este delega em `TPMediaManager.refreshDeviceList`.
- O provider encontrado, por sua vez, resolve dispositivos através de `TPStreamConnectionManager`. A relação entre os dois gestores exige rastrear a inicialização e a sincronização: não é seguro assumir que chamar `MediaDeviceAPI.loadDeviceIntoSDK()` isoladamente inicializa o provider ou popula todos os contextos.
- A conversão `MediaDevice → TPMediaDevice` copia propriedades e capacidades fornecidas pelo objecto de origem; não cria por si só a identidade Thing, a autenticação nem a ligação pré-estabelecida.

**Impacto para a MC210**
- Ficou identificado um caminho oficial de acesso a `TPMediaDevice`: `h31.c` → provider `cb1.v1.a` → `TPStreamConnectionManager`.
- Continua por provar que o fluxo de inicialização `cb1.v1.a()` é executado para a conta/câmara MERCUSYS, que o gestor de streams é povoado com a MC210 e que os dados de ligação necessários estão disponíveis fora da aplicação oficial.
- Os métodos encontrados expõem capacidades genéricas de dispositivos já registados. Não constituem uma API pública de descoberta nem permitem construir um dispositivo válido a partir do catálogo AccountV2.
- A cadeia de exportação SD continua dependente de `TPMediaDevice`, `WifiCameraParam`, gestor de pré-conexão e sessão autenticada. Não fabricar nenhum destes objectos nem invocar os métodos privados por reflexão numa app independente.
- A conclusão anterior é refinada: existe implementador e método de registo concretos; a lacuna desloca-se para o callsite/ciclo de vida de registo e para a população de `TPStreamConnectionManager` com dados oficiais da MC210.

**Próxima acção**
1. Seguir `cb1.v1.a()` para determinar os seus callsites de inicialização, incluindo chamadas indirectas por inicializadores, módulos e tarefas de arranque; mapear a sequência de povoamento de `TPStreamConnectionManager`.
2. Identificar os métodos públicos/SDK de `TPStreamConnectionManager` e a origem do `MediaDevice` específico MERCUSYS, sem extrapolar dos caminhos Tapo.
3. Verificar se existe distribuição/licença oficial dos módulos de media e do runtime necessário. Em paralelo, preparar contacto técnico formal à MERCUSYS/TP-Link para SDK/partner API de exportação SD em segundo plano.
4. Preservar integralmente o fallback 0.11.11 e os dois testes end-to-end confirmados. Não alterar APK, Gradle, Manifest ou versão nesta etapa.

**Estado**
- Provider `h31.a`: implementador e método de registo identificados; callsite e ciclo de vida ainda não identificados.
- População de `TPStreamConnectionManager` para MC210: não demonstrada.
- Integração directa SD: NÃO IMPLEMENTADA e NÃO TESTADA.
- Fallback Accessibility 0.11.11: preservado; dois testes reais bem-sucedidos anteriormente confirmados pelo utilizador.
- Este ficheiro continua a ser o único documento-mestre de retoma.
### 13.45.27 — auditoria do ciclo de vida do gestor de streams lançada (22-12-2026)

- A secção 13.45.26 corrigiu a conclusão anterior: foi encontrado o implementador concreto `cb1.v1.a` de `h31.a`, que é instalado por `cb1.v1.a() → h31.b.a(provider)`.
- Continua por localizar o callsite de instalação e o ciclo de população de `TPStreamConnectionManager`; sem estes elementos não é possível concluir que a MC210 possa ser registada e utilizada pelo motor SD numa app independente.
- Criado workflow `.github/workflows/mc210-sd-stream-manager-lifecycle-audit.yml`, commit `27187a0d461cf48dfbd31089e4626e4e6ff4b159`.
- A auditoria vai extrair as referências globais a `cb1.v1` e `h31.b.a`, a implementação integral de `TPStreamConnectionManager`, os gestores `MediaDeviceAPI`/`MediaDeviceListRepository`/`TPMediaManager`, mutações de lista e callsites em inicializadores/tarefas de arranque. Usa o APKM verificado e JADX; não executa pedidos, não altera dados e não gera APK.
- A primeira consulta ao commit não devolveu ainda runs; confirmar activação e estado antes de considerar que a análise começou.
- Sem alterações ao código Android, Gradle, Manifest, serviços, versão ou fallback. A integração directa SD permanece NÃO IMPLEMENTADA e NÃO TESTADA. O fallback 0.11.11 mantém-se intacto.
- Próxima acção: confirmar o run do commit `27187a0d461cf48dfbd31089e4626e4e6ff4b159`, inspeccionar o artefacto e actualizar este mesmo documento.


- Actualização (22-12-2026 21:58 UTC): o commit `27187a0d461cf48dfbd31089e4626e4e6ff4b159` desencadeou Run `51180442984`, workflow `MC210 SD stream manager lifecycle audit`, estado `queued`. A execução foi localizada; ainda não há resultado técnico nem artefacto.


### 13.45.28 — ciclo de vida do provider e população de TPStreamConnectionManager (22-12-2026)

**Execução**
- Workflow `.github/workflows/mc210-sd-stream-manager-lifecycle-audit.yml`.
- Commit `27187a0d461cf48dfbd31089e4626e4e6ff4b159`; Run `51180442984`; job `158073282863`: completed/success.
- Artefacto `mc210-sd-stream-manager-lifecycle-audit`, ID `17600105414`; ZIP SHA-256 `be494fb5d7a98e52ee59ca3a6b77508ab46d567c48ea422a3dae6debb5228b76`.
- Relatório `mc210-sd-stream-manager-lifecycle-audit.txt`, 153 897 bytes / 1 698 linhas. APKM verificado; análise estática JADX, sem execução do SDK ou teste no Pixel.

**Descoberta decisiva: ponto de instalação do provider**
- `com.tplink.libmediaapi.init.TPMediaKit.initSDK(Application, AppType, boolean, MediaCallBack)` chama, no final da sequência de inicialização, `cb1.v1.a()`.
- `cb1.v1.a()` cria a implementação concreta `h31.a` e instala-a através de `h31.b.a(provider)`.
- Assim, o provider não é apenas uma implementação isolada: o SDK expõe um ponto de entrada público de inicialização que instala o provider.
- A pesquisa no código decompilado não encontrou um callsite de `TPMediaKit.initSDK()` dentro dos splits analisados da aplicação MERCUSYS. Isto não prova que nunca seja invocado por código dinâmico ou externo, mas indica que não devemos assumir que o arranque da app o chama directamente. É necessário perceber se a app usa outro caminho ou se esta API é sobretudo uma entrada para integradores.

**População de TPStreamConnectionManager**
- O gestor mantém mapas internos de `TPMediaDevice`, `TPMediaDeviceContext` e estado auxiliar, inicialmente vazios.
- `refreshDeviceList(List<TPMediaDevice>)` actualiza o mapa de dispositivos, remove os que deixaram de estar presentes e chama a preparação de estado RTC. Os contextos são criados/actualizados quando pedidos, associados ao contexto de conta do gestor.
- `MediaDeviceAPI.loadDeviceIntoSDK(List<MediaDevice>)` e `refreshDeviceList(...)` convertem cada `MediaDevice` em `TPMediaDevice`, copiando identidade, modelo, estado, endpoints, capacidades e parâmetros de partilha; depois delegam em `MediaDeviceListRepository → TPMediaManager → TPStreamConnectionManager.refreshDeviceList()`.
- A conversão não descobre nem autentica dispositivos. Requer que o chamador forneça previamente objectos `MediaDevice` completos e correctos.
- Foi encontrado um callsite em `TPIoTClientManager` que chama `MediaDeviceAPI.refreshDeviceList(...)` durante a actualização da lista de dispositivos. A auditoria focada ainda não prova a origem completa dos objectos passados nesse callsite nem que inclua a MC210.
- O caminho `TPMediaKit.initSDK()` instala o provider; o caminho `MediaDeviceAPI` popula o gestor. São duas etapas distintas e ambas dependem do ambiente cloud/DI do SDK.

**Implicação**
- O SDK contém uma fronteira de integração formalmente exposta: inicialização via `TPMediaKit` e carregamento de dispositivos via `MediaDeviceAPI`.
- Isto é uma pista substancial para avaliar integração suportada, mas não equivale a uma licença de redistribuição, a documentação de SDK público nem à prova de que a MC210 seja representável com dados obtidos apenas por AccountV2.
- A cadeia de exportação SD continua sem integração directa implementada. Não copiar binários/classes proprietários do APKM para a nossa app nem fabricar `MediaDevice`/contextos ou capacidades.

**Auditoria seguinte**
- Criado workflow `.github/workflows/mc210-sd-public-media-sdk-entry-audit.yml`, commit `f0bdd2cad1aede6cf4f17585497edeeef6515111`.
- Vai procurar todas as referências a `TPMediaKit.initSDK`, o contrato de inicialização/configuração, enum `AppType`, origem e construção da lista `MediaDevice` no callsite de `TPIoTClientManager`, e registos no Manifest.
- Objectivo: distinguir uma API de SDK destinada a integradores de um caminho interno usado pela MERCUSYS e determinar os requisitos mínimos de inicialização/população, sem alterar a aplicação.

**Estado**
- Provider: implementação e ponto público de instalação identificados.
- Gestor de streams: mecanismo de população identificado; origem dos objectos MC210 ainda não provada.
- Chamada de `TPMediaKit.initSDK()` na app MERCUSYS: não encontrada na análise estática actual.
- Integração directa SD: NÃO IMPLEMENTADA / NÃO TESTADA.
- Fallback Accessibility 0.11.11: preservado; dois testes end-to-end anteriores confirmados pelo utilizador.

- Estado da auditoria seguinte (22-12-2026 23:24 UTC): Run `51197164064`, job `158130739290`, estado `queued`; ainda sem checkout, análise ou artefacto. Aguardar e inspeccionar antes de retirar conclusões.


### 13.45.29 — resultado da auditoria da entrada pública TPMediaKit e população de MediaDevice (23-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-public-media-sdk-entry-audit.yml`.
- Commit `f0bdd2cad1aede6cf4f17585497edeeef6515111`; Run `51197164064`; job `158130739290`: completed/success, todos os passos concluídos.
- Artefacto `mc210-sd-public-media-sdk-entry-audit`, ID `17607600270`, ZIP SHA-256 `befad5d2f02f2c540a4922a51bb513b882e76cebbcbad8e4d9c44e9a27c245e2`.
- Relatório `mc210-sd-public-media-sdk-entry-audit.txt`, 538 296 bytes. Descarregado e inspeccionado em `/mnt/data/mc210_public_sdk_audit/mc210-sd-public-media-sdk-entry-audit.txt`. Análise estática JADX dos splits APKM; sem execução do SDK, pedidos à câmara/cloud ou teste no Pixel.

**Descoberta principal — chamada real a TPMediaKit**
- A pesquisa global de referências encontrou um callsite de `TPMediaKit.initSDK(Application, AppType, boolean, MediaCallBack)` no código decompilado, em `l90.d`, método de uma tarefa de inicialização interna.
- O callsite passa explicitamente `AppType.MERCUSYS`, obtém a instância `Application` do contexto global e fornece uma implementação concreta `l90.d$e$b` de `MediaCallBack`.
- Portanto, a API pública `TPMediaKit.initSDK` não está apenas declarada: há código da própria distribuição MERCUSYS que a invoca com o tipo MERCUSYS.
- Isto corrige a conclusão da secção 13.45.28, que dizia não ter sido encontrado callsite no código decompilado. O callsite existe e foi localizado nesta auditoria.
- O método `TPMediaKit.initSDK` configura opções de media, regista o callback através de `t31.b.a(Application, callback)`, configura o server URL, executa inicialização interna e, no fim, chama `cb1.v1.a()`, instalando o provider `h31.a` em `h31.b`.
- A classe `t31.b` mantém referências estáticas à Application e ao callback `t31.a`, e inicializa componentes globais do SDK multimédia.
- A auditoria identificou a implementação de callback associada ao callsite, mas não extraiu ainda de forma integral e validada o grafo de registo da tarefa `l90.d` no arranque da app nem o contrato externo completo de todos os métodos do callback.

**Contrato de inicialização — dimensão real**
- `TPMediaKit` é uma classe Java pública e `initSDK` é um método estático público no binário analisado. A API recebe Application, enum AppType, um booleano de configuração e uma implementação de `MediaCallBack`.
- `MediaCallBack` é uma interface extensa, não um callback mínimo. O contrato inclui serviços cloud síncronos/assíncronos, tokens, chaves, identidade, credenciais de media/P2P, parâmetros de stream, capacidades por dispositivo, endpoints, configuração de áudio, localização de cache e estatísticas, entre outros.
- O callback MERCUSYS é implementado pela aplicação e delega várias respostas em gestores/contextos oficiais. Isto indica que a integração pressupõe um conjunto amplo de serviços de aplicação; não basta chamar `initSDK` com um callback vazio nem passar o token AccountV2 isoladamente.
- A extracção dirigida não recuperou o ficheiro fonte da enum `AppType` nem a documentação de distribuição/licenciamento. O valor `MERCUSYS` está confirmado no callsite, mas não se deve inferir que a enum/API seja uma oferta pública licenciada para terceiros.

**População de MediaDevice e ligação ao gestor**
- O callsite de sincronização em `TPIoTClientManager` percorre os dispositivos internos já carregados, selecciona objectos `ALCameraDevice` que satisfazem as condições do fluxo e converte-os através de `w1(ALCameraDevice)` em `MediaDevice`.
- Em seguida chama `MediaDeviceAPI.refreshDeviceList(lista, callback)`; existe também um caminho de recuperação que constrói a lista e chama `MediaDeviceAPI.loadDeviceIntoSDK(lista)`.
- `MediaDeviceAPI.realRefreshDeviceList` exige que o provider global `h31.b` já esteja instalado; se não estiver, devolve `false`. Com provider instalado, converte `MediaDevice` em `TPMediaDevice`, resolve `MediaDeviceListRepository` do contentor cloud e actualiza o gestor multimédia.
- A conversão copia campos fornecidos pelo `MediaDevice`; não cria a identidade cloud, os dados completos de câmara, a autenticação nem a sessão de transporte.
- O fluxo de sincronização demonstra que a camada multimédia é povoada a partir do inventário interno `ALCameraDevice` da aplicação. Não demonstra que o nosso catálogo AccountV2, por si só, consiga construir um `ALCameraDevice` equivalente para a MC210.

**Manifest e ciclo de vida**
- O relatório encontrou o provider AndroidX Startup no Manifest, mas não uma declaração de componente Android independente que constitua, por si só, uma API de integração para terceiros.
- O callsite `l90.d` está associado a inicialização interna; falta confirmar a cadeia completa de dependências/ordenação que garante que Application, ambiente, callback, inventário de câmaras e contexto de conta estão prontos antes do SDK de media.
- Não se deve concluir que a mera invocação isolada de `TPMediaKit.initSDK` seja suficiente numa aplicação externa.

**Conclusão revista**
- A hipótese de uma entrada de inicialização multimédia formal ficou substancialmente reforçada: o APK contém uma classe/método público e o próprio código MERCUSYS chama-o com `AppType.MERCUSYS`.
- O SDK instala o provider global e dispõe de API de carregamento de `MediaDevice`; a aplicação MERCUSYS alimenta-a com objectos derivados do seu inventário `ALCameraDevice`.
- Porém, “public” na visibilidade Java não significa SDK público/redistribuível nem autorização para incorporar os binários. A interface de callback é extensa e acoplada a serviços oficiais; o nosso login AccountV2 validado não equivale a todo esse contrato.
- A lacuna técnica mais importante passa a ser reconstruir, sem copiar código proprietário nem aceder ao sandbox da MERCUSYS, a origem suportada do inventário/contexto e verificar se a TP-Link disponibiliza o SDK multimédia a integradores com licença e documentação.
- Não foi gerado APK, não houve execução do motor SD e não há prova nova de exportação directa em segundo plano.

**Próxima acção**
1. Fazer auditoria estreita ao inicializador `l90.d`: classe hospedeira, registo/ordenação da tarefa, dependências e implementação integral do callback MERCUSYS, omitindo valores sensíveis.2. Extrair o contrato `AppType` e os campos de `MediaDevice` produzidos por `w1(ALCameraDevice)`, comparando-os com o que as APIs oficiais de terceiros realmente fornecem; não inventar campos.
3. Procurar documentação/SDK oficial de integradores e, em paralelo, preparar pedido formal à TP-Link/MERCUSYS para SDK Android redistribuível com suporte de Playback SD/Download em background para MC210.
4. Só avançar para PoC de integração se a disponibilidade/licença do SDK e a origem suportada dos objectos necessários forem confirmadas. Manter Accessibility 0.11.11 como contingência testada.

**Estado**
- Run 51197164064: concluído com sucesso e artefacto inspeccionado.
- Callsite `TPMediaKit.initSDK(..., AppType.MERCUSYS, ...)`: CONFIRMADO no código decompilado.
- Provider `h31.a`: instalação no fim de `initSDK` confirmada.
- Alimentação do gestor por `MediaDeviceAPI`: callsites oficiais confirmados; origem MC210 fora da app oficial ainda não provada.
- SDK distribuível/licença de terceiros: NÃO CONFIRMADO.
- Integração directa SD: NÃO IMPLEMENTADA / NÃO TESTADA.
- Fallback 0.11.11: preservado; dois testes end-to-end anteriormente confirmados pelo utilizador.
- Próximo build APK: não autorizado nem necessário nesta fase.


### 13.45.30 — disponibilidade oficial de SDK e auditoria complementar lançada (23-12-2026)

**Pesquisa em documentação oficial TP-Link/MERCUSYS**
- O portal oficial TP-LINK Developer Platform (https://open.tp-link.com.cn/) declara uma oferta de SDKs Android/iOS/Windows para capacidades de equipamento, incluindo inicialização de câmaras de rede/NVR, preview, playback de gravações e download de gravações. A plataforma também separa explicitamente Cloud Platform, TUMS e Device Capability Open SDK.
- O portal disponibiliza contacto de suporte a developers: `dev-support@tp-link.com.cn`. O portal refere também um formulário de cooperação de projecto. Isto constitui um canal oficial para confirmar elegibilidade, documentação, acesso e licenciamento.
- O portal não identifica na informação pública consultada a MC210, a linha de câmaras domésticas MERCUSYS, nem a compatibilidade do SDK com o fluxo de Playback SD da MC210. Não assumir que o SDK comercial TP-LINK é compatível com este modelo.
- A página oficial da MC210 confirma armazenamento microSD local, RTSP e ONVIF; estes protocolos não demonstram por si só uma API de consulta/download de gravações históricas SD.
- A documentação oficial MERCUSYS para a MC210 mantém o percurso de download de eventos SD dentro da aplicação MERCUSYS e indica ligação à mesma rede Wi-Fi. O portal developer TP-LINK e o fluxo de exportação da MC210 podem pertencer a famílias de produto e protocolos distintos.
- Fontes consultadas:
  - TP-LINK Developer Platform: https://open.tp-link.com.cn/ — SDK de capacidades de dispositivo e funções de download/playback.
  - SDK de capacidades de dispositivo: https://open.tp-link.com.cn/sdk?type=%E8%AE%BE%E5%A4%87%E8%83%BD%E5%8A%9B%E5%BC%80%E放 — página de distribuição/contacto.
  - Produto MC210: https://www.mercusys.com/pt/product/smart-camera/mc210/ — microSD, RTSP e ONVIF.
  - FAQ oficial de exportação SD: https://www.mercusys.com/sg/faq-1180/ — percurso oficial pela app e mesma rede Wi-Fi.
- Decisão: contactar a equipa developer para perguntar explicitamente se existe SDK Android licenciável para aplicações de terceiros, compatível com MERCUSYS MC210 V1, com API de playback SD histórico e download de clip integral em background, sem abrir a UI oficial. Perguntar também se a integração exige TUMS/cloud empresarial, firmware especial, whitelist de modelos ou contrato de parceiro.

**Auditoria complementar em curso**
- Criado workflow `.github/workflows/mc210-sd-media-sdk-initializer-audit.yml`, commit `27a9941edbc3af015d94f489b3d7402396afa792`.
- Run `51314458624`, job `158521718013`: in_progress; checkout iniciado, APKM ainda não verificado/extractado no último poll.
- Objectivo: extrair integralmente o inicializador `l90.d`, a classe concreta de callback, referências e registo da tarefa, definição de `AppType`, e mapeamento completo `ALCameraDevice → MediaDevice`; verificar a ordenação e dependências do runtime sem revelar dados sensíveis.
- A auditoria é estática e não executa pedidos cloud/SD, não modifica dispositivos e não gera APK.

**Estado**
- Oferta oficial de SDK de vídeo/download existe para certos produtos TP-LINK; compatibilidade com MC210/MERCUSYS doméstico NÃO CONFIRMADA.
- Contacto developer oficial identificado: `dev-support@tp-link.com.cn`.
- Callsite `TPMediaKit.initSDK(..., AppType.MERCUSYS, ...)` no APKM confirmado na secção 13.45.29.
- Integração directa SD: NÃO IMPLEMENTADA / NÃO TESTADA.- Fallback Accessibility 0.11.11: preservado; dois testes end-to-end anteriormente confirmados pelo utilizador.

**Nota de rede para o critério de aceitação**
- A FAQ oficial MERCUSYS 1180 diz explicitamente que, para descarregar eventos gravados no cartão SD, o telemóvel deve estar ligado à mesma rede Wi-Fi da câmara. A FAQ 1397 repete a mesma condição para resolver falhas de download de playback SD.
- Esta orientação oficial não prova que todos os caminhos técnicos ou versões de SDK imponham a mesma limitação, mas significa que o requisito de exportar SD apenas por dados móveis NÃO pode ser considerado garantido. O teste PoC deverá separar: (a) telemóvel na mesma LAN/Wi-Fi; (b) telemóvel em dados móveis/remoto; e (c) telemóvel bloqueado/Doze. A arquitectura só cumpre o requisito original de conectividade se o cenário remoto também passar, sem abrir a UI.
- O suporte RTSP/ONVIF publicado para a MC210 é para integração de streaming/terceiros; não deve ser confundido com API de playback histórico ou exportação SD.


### 13.45.31 — correcção: exportação remota SD já testada pelo utilizador (23-12-2026)

**Correcção explícita à secção 13.45.30**
- O utilizador corrigiu a nota anterior: já tinha testado e comunicado numa conversa anterior que a exportação remota das gravações SD da MC210 funciona. Não é necessário que o Pixel esteja ligado à mesma rede Wi-Fi/LAN da câmara.
- A afirmação anterior de que a exportação por dados móveis/remota estava por provar foi incorrecta e fica revogada.
- A FAQ MERCUSYS 1180 descreve o procedimento de suporte com telemóvel na mesma Wi-Fi, mas isso não invalida o teste remoto real já efectuado pelo utilizador. A documentação de suporte não deve sobrepor-se à evidência experimental específica do equipamento/conta.
- Não voltar a apresentar a conectividade remota como incógnita nem impor mesma LAN/Wi-Fi como requisito da arquitectura.
- Manter a distinção técnica: a capacidade remota da exportação SD oficial está confirmada pelo utilizador; a integração directa do motor SD na MC210 Alert, sem abrir a UI MERCUSYS e em segundo plano/ecrã bloqueado, continua por implementar/investigar.
- Os dois testes end-to-end automáticos anteriormente confirmados (sequência FCM → gravação SD correspondente → menu oficial Download → MP4 integral em DCIM/Halo) são uma evidência separada e também permanecem válidos.
- Critérios ainda por fechar para a integração directa: inicialização licenciada do SDK, obtenção suportada do contexto/objectos oficiais, autenticação/runtime multimédia e execução da exportação sem dependência da Activity.
- Documento corrigido por instrução expressa do utilizador; não alterar nem rebaixar o facto da exportação remota já testada em futuras análises.


### 13.45.32 — auditoria integral do inicializador multimédia MERCUSYS e mapeamento MediaDevice (23-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-media-sdk-initializer-audit.yml`.
- Commit `27a9941edbc3af015d94f489b3d7402396afa792`; Run `51314458624`; job `158521718013`: completed/success, todos os passos concluídos.
- Artefacto `mc210-sd-media-sdk-initializer-audit`, ID `17655486675`; ZIP SHA-256 `94bcd029b7074d17170ef9cf768c2d3c6c27e2d99d6afe584710260d32cbde3d`.
- Relatório `mc210-sd-media-sdk-initializer-audit.txt`, 974 509 bytes; descarregado e inspeccionado em `/mnt/data/mc210_sdk_init_audit/mc210-sd-media-sdk-initializer-audit.txt`. APKM 2.4.931, todos os splits, JADX. Análise estática; sem execução do SDK, pedidos cloud/SD ou teste no Pixel.

**Cadeia de arranque da tarefa de inicialização**
- A classe `l90.d` é o `TapoAppContext` da distribuição, derivada de `AppContext`.
- No método `l90.d.l(Application, TCAccountContext)`, a app regista uma sequência de tarefas no scheduler interno `gc.f`; entre elas estão as tarefas privadas `l90.d$e`, `l90.d$c`, `l90.d$g`, `l90.d$f` e `l90.d$d`.
- A tarefa `l90.d$e` declara como dependência explícita `AppContext.SPInitTask`. No seu `run()`, configura um helper global e chama `TPMediaKit.initSDK(Application, AppType.MERCUSYS, boolean, l90.d$e$b)`.
- A tarefa `l90.d$f` é a tarefa de restauro da lista de dispositivos em cache; declara dependências `AppEnvironmentInitTask`, `CloudEnvironmentInitTask` e `KasaConfigUtilsInitTask`, e resolve `TPIoTClientManager` a partir do contentor cloud para restaurar a lista.
- A inicialização do SDK multimédia e o restauro/população do inventário de câmaras são tarefas distintas no grafo. Não se deve assumir que a chamada a `initSDK`, isoladamente, carrega a MC210 ou prepara o contexto de conta/transporte. O SDK instala primeiro a infraestrutura global; a lista de dispositivos tem de ser povoada pelo fluxo oficial correspondente.
- A classe `l90.d` é construída e registada pelo gestor `vq1.a`; este integra-a no ciclo de vida do `AppContext`. Não é um componente Android independente que uma app externa possa simplesmente declarar no Manifest.

**Contrato concreto de MediaCallBack**
- Foi extraída a implementação completa `l90.d$e$b`, que implementa `MediaCallBack`. A interface inclui callbacks para tokens cloud/JWT, AccessKey/Secret, chaves AES, credenciais e identidade, URL de servidor/edge/STUN/CIPC/MQTT, informação de stream, parâmetros LAT, credenciais P2P, capacidades por dispositivo, estado local/remoto, parâmetros de áudio, cache, estatísticas, refresh/reset de ligação e operações síncronas/assíncronas.
- O callback não é um simples adaptador para `Application` e token. Delega em vários gestores e repositórios da app e, para capacidades de câmara, consulta `TPIoTClientManager.T1(deviceId)` para obter `TPCameraDeviceContext` e `ALCameraDevice`.
- Exemplos confirmados no callback: `getWebrtcCapability`, `isH265MultiSliceSupport`, `isSupportBypassDtls` e `isSupportLdc` consultam o contexto/dispositivo; `mqttGetUrl` resolve `CommonCameraRepository` através do contexto cloud; `getMediaDeviceLAT`/informação LAT e métodos de autenticação delegam nos gestores oficiais.
- Algumas respostas são constantes/flags de configuração, outras dependem de identidade, credenciais ou contexto cloud. Não implementar stubs genéricos nem devolver valores fictícios: podem permitir que a inicialização aparente sucesso, mas quebrar autenticação, negociação de stream ou segurança.

**Mapeamento completo de BaseALIoTDevice → MediaDevice**
- O método `h80.h.g(BaseALIoTDevice)` constrói o `MediaDevice` a partir do dispositivo já registado no inventário oficial.
- Campos comuns copiados: deviceId, deviceType, indicador local, estado remoto online, estado do hub principal, IP local, MAC, credenciais de partilha, disponibilidade P2P, modelo, papel/partilha, parent device, appServerUrl e suporte IoT cloud.
- Para `ALCameraDevice`, acrescenta channelId quando aplicável e consulta `CameraComponent` para derivar capacidades: vídeo/componente VIDEO, Playback V6, pré-relay, pré-ligação relay, DualShot, câmara de baixo consumo, URL Thing IoT e suporte de stream secundário.
- O método não cria nem descobre estes valores: lê-os do `BaseALIoTDevice`/ `ALCameraDevice` já completo. Logo, a lista AccountV2 que já validámos (id/modelo/alias/tipo/região) não é suficiente para construir legitimamente um `MediaDevice` equivalente.
- Isto fecha a lacuna do formato de saída `ALCameraDevice → MediaDevice`, mas não resolve a origem suportada de todos os campos nem a criação do `TCAccountContext`, `TPCameraDeviceContext`, autenticação multimédia e pré-conexão. A cache privada da MERCUSYS continua inacessível a uma app separada e não deve ser contornada.

**Auditoria complementar do menu Download**
- Workflow `.github/workflows/mc210-full-download-menu-audit.yml`; Run `51314413958`; job `158521571317`: completed/success.
- Artefacto `mc210-full-download-menu-audit`, ID `17654797956`; ZIP SHA-256 `60ef769870e1c5423e5a14578182141ebd038f8e83612017dcc77582b472ace3`.
- Inclui os recursos XML relevantes, índice de métodos, referências/callgraph e classes de callbacks de download. O callsite de menu encaminha a selecção do `SnapshotBean` para o callback da Activity/fragment; o gate `J1(SnapshotBean)` decide se a opção Download é elegível. Não foi descoberta uma API pública autónoma de download fora do motor SD já mapeado. O artefacto reforça que a UI é apenas a entrada para o mesmo fluxo de exportação, não um motor alternativo.

**Conclusão técnica actualizada**
- Está agora confirmado o arranque oficial do `TPMediaKit` com `AppType.MERCUSYS`, a tarefa que o invoca, o callback concreto, a separação entre inicialização do SDK e população do inventário, e os campos transferidos para `MediaDevice`.
- A integração directa não é bloqueada por falta de conhecimento sobre a API de inicialização; é bloqueada pela ausência de um contrato de integração redistribuível/documentado e pela dependência de objectos/runtime oficiais que a nossa app ainda não consegue obter através de uma interface suportada.
- Não copiar classes/binários do APKM, não criar callback incompleto, não fabricar `ALCameraDevice`/ `MediaDevice` e não ler o sandbox privado da MERCUSYS.
- O teste remoto de exportação SD da câmara já confirmado pelo utilizador permanece válido; esta auditoria não altera essa conclusão.
- Não foi gerado APK, não houve chamada ao motor SD e não há prova nova de exportação directa em segundo plano.
**Próximo passo**1. Preparar um pedido técnico formal à TP-Link/MERCUSYS para acesso a SDK Android licenciado/redistribuível compatível com MC210 V1, incluindo Playback SD histórico, download integral sem UI, autenticação cloud, runtime de media/P2P e uso em background com ecrã bloqueado.
2. Pedir especificamente documentação do contrato `TPMediaKit`/`MediaCallBack`, política de distribuição dos artefactos Android, dependências obrigatórias, modelo de `MediaDevice`, mecanismo de provisionamento de `TCAccountContext` e lista de modelos suportados.3. Em paralelo, auditar apenas interfaces/artefactos oficiais publicamente distribuíveis e a elegibilidade da MC210; não avançar para PoC com classes proprietárias extraídas até existir autorização/documentação.
4. Preservar a automação 0.11.11 como fallback testado. Sem alteração de APK/versão nesta fase.
**Estado**- Run `51314458624`: concluído com sucesso; artefacto inspeccionado.
- Run `51314413958`: concluído com sucesso; artefacto inspeccionado.- Inicializador `l90.d$e` → `TPMediaKit.initSDK(..., MERCUSYS, ...)`: CONFIRMADO.
- Callback concreto `l90.d$e$b`: extraído; contrato extenso e dependente do runtime oficial.- Restauro de inventário: tarefa separada, dependente de ambiente cloud e cache.
- Mapeamento `ALCameraDevice → MediaDevice`: campos comuns e capacidades da câmara identificados.- SDK distribuível/licença e suporte MC210: NÃO CONFIRMADOS.
- Integração directa SD: NÃO IMPLEMENTADA / NÃO TESTADA.- Fallback Accessibility 0.11.11: preservado; dois testes end-to-end anteriormente confirmados pelo utilizador.

### 13.45.33 — conclusão da auditoria do transporte de download SD (23-12-2026)
**Execução e integridade**- Workflow `.github/workflows/mc210-sd-local-transport-audit.yml`.
- Commit `8c57915999ef50adde404db02f1f3a938f7fe137`; Run `51159237754`; job `157999814338`: completed/success, todos os passos concluídos.- Artefacto `mc210-sd-local-transport-audit`, ID `17590141884`; ZIP SHA-256 `1e93970c1598c5d2ed171f0679be365d0a481369bd271a2a9e8a33f17b24e72f`.
- Relatório `mc210-sd-local-transport-audit.txt`, 64 699 660 bytes; descarregado e inspeccionado em `/mnt/data/mc210_transport_audit/mc210-sd-local-transport-audit.txt`. APKM 2.4.931, análise estática JADX; sem execução do SDK nem teste de ligação/exportação no Pixel.
**Plano de controlo do pedido**- O método `Lk41/i0.z0(...)` constrói `GetDownloadParams` e `GetDownloadRequest`, incluindo channel(s), media type, intervalo start/end, event type, configuração áudio e outros parâmetros de stream; envolve o pedido num `StreamControlRequest` e aguarda `GetDownloadResponse`.
- O pedido de controlo não transporta, por si só, o MP4 final. A resposta prepara/autoriza o fluxo de dados subsequente, que é tratado por uma sessão de download e pelo cliente de stream.- O método `Lcb1/t1` coordena a preparação/reutilização do estado de download e a associação ao dispositivo e à sessão; o broker e a sessão por câmara continuam a ser parte essencial do ciclo.

**Plano de dados e selecção da ligação**
- `rc1/b` é a implementação `VideoStreamConnection`, explicitamente marcada como `StatStreamType.DOWNLOAD_VIDEO`. Não é um socket autónomo que possa ser instanciado apenas com IP/porta.
- A ligação depende de `TPMediaDevice`, contexto de dispositivo/conta, `WifiCameraParam`, gestor de pré-conexão e estado de autenticação/negociação. O objecto de ligação transporta ainda estado de sessão, nonces, tipo de ligação, IP/porta, parâmetros de stream e estatísticas NAT.
- A stack de ligação contempla estratégias de conectividade local e remota (P2P/relay e mecanismos de pré-conexão/UPnP, conforme capacidades e estado do dispositivo). A auditoria estática não identifica qual foi o transporte efectivo usado no teste remoto já confirmado pelo utilizador, nem permite assumir que a MC210 use sempre uma modalidade específica.
- O transporte de dados e a negociação de ligação estão acoplados ao gestor multimédia e aos providers/contextos globais já identificados. Não há uma API de download autónoma que aceite apenas deviceId, timestamps e credenciais AccountV2.

**Conclusão**
- A auditoria confirma que o download SD é uma operação de duas fases: (1) pedido de controlo `GetDownload` com intervalo/canal/capacidades; (2) sessão de stream `DOWNLOAD_VIDEO` com transporte negociado e recepção dos blocos, seguida de demux TS e composição MP4 pelo motor já documentado.
- A capacidade de exportação remota da MC210 continua confirmada pelo teste do utilizador. A auditoria apenas demonstra que a stack SDK tem mecanismos de ligação remota; não determina qual foi utilizado no equipamento.
- O principal bloqueio para integração directa permanece a obtenção suportada de `TPMediaDevice`, `WifiCameraParam`, contexto de conta, autenticação multimédia e estado de pré-conexão. Não se deve tentar reproduzir manualmente o protocolo/socket nem contornar o isolamento da app oficial.
- Sem APK novo, sem alteração da versão instalada e sem novo teste end-to-end.

**Estado**
- Run `51159237754`: concluído com sucesso; artefacto inspeccionado.
- Pedido `GetDownload` e parâmetros temporais/canal/evento: CONFIRMADOS estaticamente.
- Transporte `DOWNLOAD_VIDEO` e dependência de gestor/contexto/preconexão: CONFIRMADOS estaticamente.
- Modalidade de transporte efectivamente usada pela MC210 no teste remoto: NÃO IDENTIFICADA.
- Integração directa SD: NÃO IMPLEMENTADA / NÃO TESTADA.
- Fallback Accessibility 0.11.11: preservado; dois testes end-to-end anteriormente confirmados pelo utilizador.


### 13.45.34 — delimitação do SDK TP-LINK público face à MC210 doméstica (23-12-2026)

**Fontes oficiais reavaliadas**
- Portal TP-LINK Developer Platform: https://open.tp-link.com.cn/ — descreve Device Capability Open SDK para Android/iOS/Windows, com inicialização, preview, playback, intercomunicação, download de gravações, controlo remoto e configuração de câmaras de rede e NVR.
- Página de SDK do Commercial Cloud: https://open.tp-link.com.cn/sdk?type=%E5%95%86%E7%94%A8%E4%BA%91%E5%B9%B3%E5%8F%B0 — lista Android SDK actualizado em 2026-10-28, mas pertence à área de Commercial Cloud; não é, por si só, a página de distribuição de um SDK para a aplicação doméstica MERCUSYS.
- Documentação TUMS: https://open.tp-link.com.cn/tums/?item=-6 — descreve onboarding empresarial, criação de empresa/projecto/subconta e autenticação de API por AK/SK. O catálogo de tipos inclui SURVEILLANCECAMERA e NETWORKVIDEORECORDER. É um ecossistema de gestão comercial/empresarial, distinto do login MERCUSYS ID/AccountV2 usado pela MC210.
- A página TUMS descreve reprodução através de URLs/relay de plataforma e credenciais de integrador. Não há evidência de que estes endpoints ou credenciais aceitem uma MC210 doméstica.
- A página oficial MC210 identifica-a como câmara doméstica MERCUSYS, Wi-Fi, sem porta Ethernet, com microSD até 512 GB, RTSP e ONVIF. Não anuncia integração TUMS, Device Capability Open SDK nem suporte de inventário comercial.
- Fonte de produto: https://www.mercusys.com/pt/product/smart-camera/mc210/
- A página oficial de suporte TP-LINK descreve a app TP-LINK IoT e cenários de câmaras/NVR profissionais, mas não estabelece compatibilidade com MERCUSYS MC210.
- O contacto developer continua a ser `dev-support@tp-link.com.cn`.

**Conclusão de compatibilidade**
- A existência de um SDK Android para câmaras de rede/NVR é real, mas a evidência pública consultada aponta para um produto de integração comercial, com autenticação AK/SK e gestão empresarial.
- Não se deve confundir o SDK comercial/TUMS com o SDK multimédia privado incluído na app MERCUSYS 2.4.931, nem presumir que um SDK seja compatível com o outro.
- A MC210 não aparece na lista pública de modelos suportados consultada. Isto NÃO prova que seja tecnicamente impossível ou que não exista programa privado para parceiros; significa que a compatibilidade continua por confirmar directamente com a TP-LINK/MERCUSYS.
- A pergunta de suporte deve ser encaminhada explicitamente para a equipa de câmaras domésticas/MERCUSYS, e não apenas para a equipa TUMS/comercial. Pedir confirmação por escrito de suporte MC210 V1 e acesso/licença a um SDK específico para aplicações de terceiros.
- Não descarregar, integrar ou testar artefactos comerciais com a conta pessoal como se fossem SDK MERCUSYS; não criar conta empresarial, provisionar dispositivos ou alterar serviços cloud sem instrução e autorização claras.

**Acção seguinte**
- Actualizar o pedido técnico para separar três hipóteses: (A) SDK doméstico MERCUSYS/Tapo com suporte MC210; (B) SDK multimédia TP-Link distribuível, cuja API é semelhante a TPMediaKit mas com contrato/documentação externa; (C) SDK comercial TUMS/Device Capability Open SDK. Perguntar qual, se algum, suporta a MC210.
- Manter o projecto sem alteração de código até receber resposta ou documentação oficial verificável.


### 13.45.35 — decisão sobre reutilização/cópia de código MERCUSYS e proibição de contactos externos (23-12-2026)

**Decisão expressa do utilizador**
- O utilizador reafirmou que não vamos contactar ninguém: não enviar emails, pedidos de SDK, pedidos de esclarecimento ou solicitações de apoio à TP-Link, MERCUSYS, suporte, developers ou terceiros.
- Fica revogada, para efeitos de próximos passos, qualquer recomendação anterior de contactar dev-support@tp-link.com.cn ou outra equipa. Não voltar a propor contacto externo.
- O utilizador autorizou considerar a cópia de código da MERCUSYS para a MC210 Alert se isso melhorar a robustez. Esta autorização do utilizador permite investigar tecnicamente essa via, mas não equivale a autorização do titular dos direitos de autor nem resolve, por si só, a licença de redistribuição.

**Decisão técnica provisória**
- Não excluir à partida reutilização de componentes oficiais. Comparar três vias:
  1. **Reutilização de binários oficiais**: avaliar se há bibliotecas separáveis e se a sua licença/contrato permite redistribuição e carregamento numa app independente. Não assumir que classes DEX internas do APKM constituem um SDK.
  2. **Transplante mínimo de código**: só considerar depois de mapear a dependência transitiva, inicialização, DI, callbacks, recursos, serviços, JNI e ciclo de vida. Não copiar indiscriminadamente o APK nem um grande conjunto de classes obfuscadas; isso pode produzir uma integração frágil, difícil de actualizar e dependente de estado privado.
  3. **Implementação independente por interoperabilidade**: usar os contratos, formatos e comportamentos necessários identificados na auditoria para implementar adaptadores e componentes próprios, mantendo a separação entre autenticação, inventário, sessão SD, transporte, demux e publicação MP4.
- A melhor solução poderá ser híbrida: reutilizar apenas bibliotecas oficiais efectivamente autónomas e legalmente utilizáveis, e reimplementar as camadas de orquestração/contexto que estão acopladas à aplicação original.
- Não fabricar TCAccountContext, TPCameraDeviceContext, ALCameraDevice, TPMediaDevice, WifiCameraParam, credenciais de media ou providers globais. A integração só será considerada robusta quando estes objectos e serviços tiverem origem verificável e coerente.
- O caminho 0.11.11 (UI/Acessibilidade) mantém-se como fallback testado; não o remover até a integração independente passar os mesmos testes end-to-end.

**Repositório e protecção do código**- O repositório sergilva/MC210-Alert-Research foi confirmado como **público** através da API GitHub.
- Por isso, não publicar no repositório código-fonte decompilado, classes proprietárias transplantadas, bibliotecas extraídas sem licença confirmada, chaves, credenciais ou artefactos proprietários adicionais.- As auditorias no repositório público devem limitar-se a relatórios de nomes de classes, relações, assinaturas/contratos estritamente necessários e resultados técnicos; não devem incluir corpos de código decompilado.
- Qualquer protótipo com código proprietário, caso venha a ser tecnicamente e juridicamente admissível, terá de ficar isolado num ambiente privado/local e não ser enviado para o repositório público. Não assumir que a ausência de publicação torna automaticamente lícita qualquer cópia.

**Enquadramento jurídico a respeitar**
- A Directiva 2009/24/CE, artigos 5.º e 6.º, distingue a observação/estudo do programa e a descompilação estritamente indispensável à interoperabilidade de um programa independente. O artigo 6.º condiciona a excepção a utilizador legítimo, informação não prontamente disponível e limitação às partes necessárias; o n.º 2 restringe a utilização e divulgação da informação obtida.
- Isto não constitui autorização geral para copiar ou redistribuir o código da MERCUSYS. A aplicação concreta depende dos factos, da licença e da legislação nacional aplicável; não emitir uma conclusão jurídica definitiva.
- Fonte primária consultada: https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX%3A32009L0024 (artigos 5.º e 6.º).
- A jurisprudência do TJUE no processo C-13/20 sublinha que a descompilação e a reprodução do código são actos abrangidos pelos direitos exclusivos, e que as excepções têm âmbito limitado. Fonte: https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=celex%3A62020CJ0013.

**Auditoria iniciada**
- Novo workflow: .github/workflows/mc210-sd-code-reuse-closure-audit.yml.
- Commit de criação: 371731e22587626ce3495702995c8dd76a222469.
- Commit de correcção do parser: d2e7e4322978824f701d42ab1512dcbef68a980f.
- Run corrigido: 51346536846, estado queued no momento do registo; o run anterior 51346459995 usou a primeira versão do parser e não deve ser tomado como resultado final.
- Objectivo: calcular uma aproximação da dependência transitiva dos candidatos TPMediaKit, MediaCallBack, inicializador MERCUSYS, factory/gestor SD, sessão de download, demux e providers de media. O relatório conterá nomes de classes e caminhos, não corpos de código.
- Limitações: análise estática de fontes JADX; não prova dependências de runtime e pode não capturar reflexão, JNI, recursos, DI, serviços ou chamadas dinâmicas. Os resultados terão de ser revistos antes de qualquer decisão de transplante.

**Estado**
- Não haverá contacto externo.
- Reutilização/cópia de código oficial: autorizada pelo utilizador como hipótese de trabalho, mas sujeita a avaliação técnica e aos limites de direitos/licença.
- Repositório público: não colocar nele código proprietário decompilado/transplantado.
- Integração directa SD: ainda não implementada nem testada.
- Fallback 0.11.11: preservar.


### 13.45.36 — auditoria adicional da entrada oficial Download e confirmação do seam do motor SD (23-12-2026)

**Execução e integridade**
- Workflow .github/workflows/mc210-full-download-menu-audit.yml.
- Run 51345460541, job 158627233300: completed/success.
- Artefacto mc210-full-download-menu-audit, ID 17667773295; ZIP SHA-256 e8e9e741fa1b3aadfe44cb7ee70fe43c40e66583460d1cbf74db5b94a83520f0.
- Relatório extraído para análise local; APKM 2.4.931, todos os splits, DEX. Análise estática; sem execução do SDK, pedidos à câmara ou teste no Pixel.

**Entrada UI → motor**
- A linha de playback SD constrói a opção de menu Download apenas quando o gate J1(SnapshotBean) devolve true.
- O listener da opção Download encaminha o SnapshotBean para o callback da interface SdPlayBackSnapshotNewViAdapter.a; o callback do fragment/viewmodel chama PlayBackClipViewModel.x2(SnapshotBean).
- PlayBackClipViewModel.x2() valida o estado/limite de downloads (limite observado: 10 itens), constrói um objecto Liy0/a a partir do SnapshotBean, preenche parâmetros derivados do contexto de playback e chama Lwn/s.h(Liy0/a).
- O método x2() obtém WifiCameraParam do PlayBackControlViewModel.v5. Não é um valor independente: é herdado do contexto de playback/câmara já inicializado.
- O caminho analisado confirma que o menu não executa uma segunda implementação de download. É uma porta de entrada para o mesmo motor SD já mapeado.

**Seam interno mais promissor**
- Lwn/s.h(Liy0/a) transforma o pedido em Lpc1/i0 através de Lwn/s.j(...), verifica duplicados na colecção de pedidos activos, associa MediatorLiveData/callbacks, guarda o pedido, chama Lpc1/j0.h(Lpc1/i0,Lpc1/a), regista o estado e persiste o SnapshotBean.
- O construtor de Lwn/s cria a factory Lpc1/g0 e liga o callback/provider Lnc1/a. Isto reforça que a factory/broker são parte da inicialização do gestor, não dependências opcionais que possam ser ignoradas.
- Lwn/s.u(Liy0/b) trata o resultado final: obtém o caminho/resultado do MP4, promove o ficheiro através de Lwn/s.E(...), regista a categoria SDCard e remove o SnapshotBean pendente da base de dados após sucesso.
- O seam técnico de interesse para uma integração sem UI é, portanto, a criação válida de Liy0/a + invocação do gestor Lwn/s.h(...), mas esse pedido tem de transportar um WifiCameraParam real e coerente e o gestor/factory tem de estar inicializado com o runtime oficial.
- Não se deve copiar apenas PlayBackClipViewModel.x2() ou Lwn/s.h() e esperar que funcionem isoladamente. O primeiro depende do contexto de playback e o segundo do broker/factory, do dispositivo multimédia e dos callbacks oficiais.

**Implicação para a decisão de copiar código**
- Esta auditoria torna mais claro que a UI pode ser dispensada: o menu apenas prepara o pedido e invoca o motor. A integração directa não precisa de reproduzir a Activity/Fragment nem o bottom sheet.
- O primeiro candidato a transplante mínimo, se a auditoria de dependências confirmar viabilidade, é a camada de pedido/gestor/factory/transporte/demux/publicação, mantendo a UI MERCUSYS fora do processo.
- A dependência de WifiCameraParam, contexto de conta/dispositivo, provider multimédia, callbacks e serviços globais continua a ser o maior obstáculo. Não foi demonstrado que esses objectos possam ser construídos legitimamente apenas com a sessão AccountV2 já validada.
- O caminho de código deve ser avaliado como um grafo de dependências, não como uma lista de classes que se copiam isoladamente. Não foi copiado nem integrado qualquer código proprietário nesta etapa.

**Estado**
- Run 51345460541: concluído com sucesso; artefacto inspeccionado.
- Entrada Download → PlayBackClipViewModel.x2 → Lwn/s.h → factory Lpc1/g0/Lpc1/j0: CONFIRMADA estaticamente.
- Criação de WifiCameraParam no contexto de playback: CONFIRMADA; origem do objecto depende do contexto oficial.
- Execução autónoma deste seam numa app independente: NÃO TESTADA.
- Integração directa SD: NÃO IMPLEMENTADA.
- Fallback Accessibility 0.11.11: preservar até substituição validada.


### 13.45.37 — resultados das auditorias de dependências e origem do contexto de conta (23-12-2026)

**Auditoria de dependências do código oficial**
- Workflow: .github/workflows/mc210-sd-code-reuse-closure-audit.yml.
- Run 51346673444, concluído com sucesso.
- Artefacto 17668053579, mc210-sd-code-reuse-closure-audit; SHA-256 ZIP 56bb1fca88d34922077bc6ba5796c8340cef09b962c47a2f271102b7b5b0757f.
- APKM oficial 2.4.931, todos os splits, JADX. Análise estática, sem execução do SDK, pedidos à câmara ou teste no Pixel.
- Foram localizados os 22/22 pontos de entrada definidos para o inicializador, callback, factory/gestor SD, sessão, transporte, demux e publicação MP4.
- O relatório gerou uma aproximação de 55 ficheiros-fonte no fecho transitivo.
- **Limitação importante:** a aproximação usa referências de fonte JADX, imports e nomes de tipos. Não é uma dependência transitiva completa nem um grafo DEX validado. Pode subcontar classes alcançadas por reflexão, injecção de dependências, callbacks, serviços, recursos, métodos indirectos e bibliotecas externas. Não usar o número 55 para estimar o transplante final.
- Não foram extraídos nem publicados corpos de código proprietário.

**Auditoria da origem de TCAccountBean e TCAccountContext**
- Workflow: .github/workflows/mc210-tc-account-bean-origin-audit.yml.
- Run 51347140110, concluído com sucesso; artefacto 17673350593, mc210-tc-account-bean-origin-audit; SHA-256 ZIP 38d37713ecee53229b3ff68786ef8969f5227e8393f865efdfbe98fa92001b37.
- APKM 2.4.931, todos os splits, JADX; análise estática.
- TCAccountBean é referenciado em 272 ficheiros-fonte; TCAccountRepository em 63. Isto confirma que o modelo de conta não é uma pequena classe isolada.
- TCAccountRepository recebe lt.b no construtor; lt.b é o TCAccountContext e recebe um TCAccountBean e parâmetros de ambiente cloud.
- b81.a mantém contextos por utilizador e disponibiliza l(InterfaceC0047a) para registar o provider oficial; os métodos de criação do contexto recebem um TCAccountBean.
- CloudEnvironmentInitTask recebe um lt.b existente e inicializa o ambiente cloud. Não é uma conversão de um token AccountV2 para contexto.
- TCAccountRepository.H0() devolve o bean de conta actual; Y1(TCAccountBean) é um ponto de actualização do estado. SP também tem métodos de leitura/escrita do bean persistido.
- O login AccountV2 foi localizado em código de repositório, mas esta auditoria de assinaturas não prova uma conversão automática da sessão AccountV2 independente para o TCAccountBean oficial.
- TCAccountBean não deve ser sintetizado a partir do JSON de AccountV2 sem identificar todos os campos, persistência, invariantes e operações de token/refresh. O contexto lt.b e o ambiente cloud dependem de mais do que um token.

**Nova auditoria de construção/call sites AccountV2 → TCAccountBean**
- Workflow: .github/workflows/mc210-account-bean-construction-audit.yml.
- Commit inicial: b3fec6dece2dda19121042dc0842035ed0bac69b.
- Correcção do parser: commit 267eb7fff52e6f7568d225b97016cef9e21edbec.
- Runs: 51357628190 (primeira versão do parser) e 51357668331 (versão corrigida), ambos em execução no momento deste registo.
- Objectivo: emitir apenas assinaturas de métodos, tipos construídos e nomes de métodos chamados nos pontos que mencionam TCAccountBean, LoginV2Result, LoginV2Params e TCAccountRepository; sem corpos de código.
**Nova auditoria dos callbacks usados pelo motor SD**
- Workflow: .github/workflows/mc210-sd-engine-callback-usage-audit.yml.
- Commit inicial: 972f8799aad8e941695c019c14b6dbfdbf8d7a2b.- Correcção do parser: commit 169e62c9167b4f2a218fade5d45d44a5d7af7474.
- Runs: 51357915103 (primeira versão) e 51357941443 (versão corrigida), em execução no momento deste registo.
- Objectivo: identificar os métodos da interface MediaCallBack efectivamente referenciados pelo conjunto de classes do motor SD e distingui-los dos callbacks que são necessários apenas no bootstrap/preview/streaming. O relatório é um localizador de candidatos, não prova final de chamadas runtime.

**Nova auditoria de identidade do APKM oficial**
- Workflow: .github/workflows/mc210-mercusys-apk-signer-audit.yml.
- Commit: f6bdb1db014016266d6f69236438a9594b7f9a54.
- Run: 51358114658, queued no momento deste registo.- Objectivo: obter fingerprints dos certificados de assinatura dos splits oficiais e confirmar se todos os splits partilham a mesma identidade. Isto é pré-requisito para avaliar, com controlo de integridade, uma eventual experiência de carregamento de classes do pacote MERCUSYS instalado.

**Nova hipótese técnica sob avaliação**
- Antes de copiar classes para dentro da MC210 Alert, avaliar uma prova de conceito limitada de Context.createPackageContext("com.mercusys.halo", CONTEXT_INCLUDE_CODE) e ClassLoader.loadClass(...), sem CONTEXT_IGNORE_SECURITY, sem instanciar classes e sem executar inicializadores.
- O Android documenta CONTEXT_INCLUDE_CODE como forma de carregar classes de outra aplicação, mas pode lançar SecurityException se não for seguro carregar esse pacote no processo chamador. CONTEXT_IGNORE_SECURITY ignora essas restrições e é explicitamente documentado como opção de uso extremo; não será usado por defeito.
- Esta hipótese só avança após verificar a assinatura do APK instalado contra o certificado esperado do APKM oficial, versão e integridade. Mesmo que o classloader carregue classes, isso não prova que o runtime MERCUSYS possa ser inicializado no processo MC210 Alert nem que as dependências/recursos/contextos sejam compatíveis.
- Fonte Android: https://developer.android.com/reference/android/content/Context#createPackageContext(java.lang.String,int).
- Segurança: o carregamento de código de outro pacote pode executar código com a identidade e permissões da app chamadora; deve ser evitado ou protegido por verificação de identidade/integridade. Fonte OWASP MASWE-0049: https://mas.owasp.org/MASWE/MASVS-CODE/MASWE-0049/.

**Decisão técnica actualizada**
- O motor SD e a entrada UI para o motor são distinguíveis. A interface não precisa de ser transplantada.
- O obstáculo principal é a obtenção válida de contexto de conta/dispositivo e dos callbacks de media, não a chamada isolada a Lwn/s.h.
- A melhor sequência continua a ser: (1) fechar a origem do bean de conta; (2) mapear callbacks realmente usados pelo motor SD; (3) verificar identidade/possibilidade de carregar o código oficial; (4) só então construir uma PoC isolada e reversível.
- Não alterar nem remover o fallback 0.11.11. Não declarar integração directa funcional até exportação real end-to-end em segundo plano no Pixel.


### 13.45.38 — desenho da integração directa sem interface e critérios de transplante (23-12-2026)

**Objectivo de implementação**
- A MC210 Alert deverá receber a notificação oficial, identificar a gravação SD correspondente e iniciar o motor de exportação sem abrir Activity/Fragment da MERCUSYS.
- O caminho UI observado é apenas um adaptador: prepara Liy0/a com base no SnapshotBean e chama Lwn/s.h(...). O motor propriamente dito prossegue por factory/broker, GetDownload, sessão DOWNLOAD_VIDEO, socket/relay/P2P conforme capacidades, demux e MediaMuxer.
- Não reproduzir o menu, botão Download, player ou navegação de reprodução na solução final.

**Arquitectura-alvo proposta**
1. MercusysPackageVerifier: confirma pacote instalado, versão e assinatura do APKM oficial. Nunca carregar classes de pacote não verificado.
2. MercusysRuntimeAccess: encapsula eventual acesso por classloader a tipos públicos oficiais. A prova inicial apenas carrega tipos sem os inicializar nem invocar métodos; não usar CONTEXT_IGNORE_SECURITY sem justificação e revisão separada.
3. MercusysAccountContextAdapter: só cria ou obtém TCAccountBean/TCAccountContext por caminho validado; não fabricar o bean a partir de campos parciais AccountV2.
4. MercusysMediaCallbackAdapter: implementa apenas contratos cuja semântica e dependências tenham sido identificadas; callbacks de token, credenciais, P2P, relay, áudio e estatísticas não podem devolver valores fictícios.
5. MercusysDeviceContextAdapter: obtém ALCameraDevice, TPCameraDeviceContext, CameraComponent, TPMediaDevice e WifiCameraParam por uma origem oficial coerente.
6. MercusysSdExportEngine: encapsula factory/broker, criação de pedido, cancelamento, callbacks de progresso/conclusão e recuperação de falhas.
7. MercusysMp4Publisher: valida integridade/duração do MP4 temporário e publica atomicamente em DCIM/Halo; deduplicação por identidade do evento e intervalo.
8. EventCorrelation: correlaciona FCM com SnapshotBean/linha SD e garante que não se exporta o evento errado.

**Regras para escolher entre classloader, binário e transplante de fonte**
- Primeira hipótese: classloader apenas se o Android permitir carregamento seguro do pacote verificado e se o runtime puder ser inicializado sem depender do processo/armazenamento privado da MERCUSYS.
- Segunda hipótese: reutilização de binários oficiais apenas se a cadeia de dependências, recursos e licenças permitir a integração e se não houver colisões de classes/versões.
- Terceira hipótese: transplante mínimo de fonte apenas para componentes indispensáveis, com análise de dependências e sem copiar código que esteja acoplado a DI, contexto privado, serviços ou estado da aplicação original.
- Se a dependência exigir inicializar toda a aplicação MERCUSYS dentro do processo MC210 Alert, não assumir que isso é robusto: duas Application/DI globais, armazenamento privado, providers estáticos, recursos e serviços podem colidir ou ficar inconsistentes.
- Qualquer tentativa deve ser reversível, isolada e manter 0.11.11 como fallback.

**Critérios de aceitação da PoC**
- O classloader só é considerado funcional se conseguir resolver as classes oficiais necessárias e os tipos das suas assinaturas sem LinkageError.
- O bootstrap só é considerado funcional se a conta oficial e o contexto de câmara forem válidos e os callbacks devolverem valores coerentes.
- O motor só é considerado funcional se aceitar um pedido de exportação da MC210, concluir a transferência e produzir MP4 íntegro, reproduzível e duradouro em DCIM/Halo.
- Teste de bloqueio: a exportação deve concluir com o Pixel bloqueado e sem UI MERCUSYS aberta.
- Teste de rede: confirmar funcionamento por dados móveis, respeitando a capacidade remota já testada pelo utilizador.
- Testes de regressão: evento correcto, duplicados, notificações repetidas, falhas de rede, reinício do processo e ficheiro parcial nunca apresentado como exportação concluída.

**Estado**
- Desenho documentado; implementação não iniciada.
- A próxima decisão depende dos relatórios de construção de TCAccountBean, callbacks SD e assinatura do APKM.


### 13.45.39 — identidade criptográfica do APKM e PoC de carregamento seguro (23-12-2026)

**Auditoria de assinatura concluída**
- Workflow: .github/workflows/mc210-mercusys-apk-signer-audit.yml.
- Run 51358278604, concluído com sucesso.
- Artefacto 17674270878, mc210-mercusys-apk-signer-audit; ZIP SHA-256 bf2ce62dc1e58f809276871a70b1a055565a4ed9892819f53425c2f1c2b75bcd.
- APKM oficial 2.4.931, 17 splits extraídos e verificados com apksigner.
- Todos os splits têm o mesmo certificado de assinatura da aplicação: SHA-256 c00b965a21ce41df5ff062dde7783037209a0066723b3c357d260c4d255f1ed0.
- O certificado Source Stamp é diferente e não deve ser confundido com o certificado do APK. O split base não tem assinatura v1, mas valida por v2 e v3; os restantes splits validam por v1, v2 e v3.
- O fingerprint do certificado de assinatura foi fixado na PoC para impedir que a app carregue código de outro pacote com o mesmo nome mas assinatura diferente.

**PoC implementada em MC210 Alert 0.11.14**
- Nova classe: MercusysRuntimeProbe.java.
- Nova entrada de diagnóstico na MainActivity: “Diagnosticar carregamento seguro do SDK MERCUSYS”.
- Manifest declara package visibility para com.mercusys.halo.
- A PoC confirma a versão exacta 2.4.931 e o certificado oficial; só depois tenta createPackageContext com CONTEXT_INCLUDE_CODE.
- Não usa CONTEXT_IGNORE_SECURITY, não instancia Application/classes MERCUSYS, não chama TPMediaKit.initSDK e não executa métodos oficiais.
- Se o Android recusar o carregamento seguro, a PoC regista SecurityException e termina; não tenta contornar a restrição.
- Se o classloader for criado, tenta resolver apenas os tipos TPMediaKit, MediaCallBack, AppContext, l90.d, l90.d$e$b, wn.s e pc1.g0. Para TPMediaKit apenas inspecciona a assinatura de initSDK; não a invoca.
- Esta prova testa somente identidade e disponibilidade das classes no classloader. Não prova que o SDK possa ser inicializado, que os recursos/serviços/DI funcionem, nem que a sessão AccountV2 seja compatível.
- Build versionName 0.11.14, versionCode 25.
- Commits de implementação: 23b313ac605d272fb01ef740ce4b0cb52c5762c2 (classe), f820dba05d72ac51bc3b3ea3c3b74fc099ea4eb3 (package visibility), e57e082fcc5e2fb71dc71808037b31b919311fc0 (UI inicial), d910008c8244e086f9e7d66a4dc445543fcdbbb6 (correcção UI), d8b4cc50ded43ee5e40b19aedd7e29d2e3e746ec (bump 0.11.14), 157bd52315f066e3a2853c8962065555a3788a5a (compatibilidade de assinatura pre-API 28).
- Builds associados aos commits anteriores estão a decorrer; aguardar o build mais recente e confirmar o artefacto antes de instalar/testar.

**Próximo passo após build**
- Instalar 0.11.14 por cima da versão existente apenas se a assinatura do APK MC210 Alert for compatível; não desinstalar nem limpar dados.
- Executar o novo diagnóstico com MERCUSYS 2.4.931 instalada.
- Se CONTEXT_INCLUDE_CODE funcionar, registar classes e assinatura initSDK, mas não executar initSDK até fechar origem de TCAccountBean e callbacks.
- Se resultar em SecurityException, não activar CONTEXT_IGNORE_SECURITY automaticamente. Avaliar transplante binário/fonte mínimo e as respectivas dependências/licença.


### 13.45.40 — ponte AccountV2→TCAccountBean encontrada; auditoria dos callbacks ainda inconclusiva; build 0.11.14 (23-12-2026)

**Descoberta na auditoria de construção de conta**
- Workflow .github/workflows/mc210-account-bean-construction-audit.yml.
- Run 51357668331, concluído com sucesso.
- Artefacto 17673158922, mc210-account-bean-construction-audit; ZIP SHA-256 fe2dcd6c19aca763f8c2d08059b2f4d88792470bd5d975c2021c664cd337e00b.
- A auditoria identificou um método concreto no repositório oficial: com.tplink.libtpnetwork.TPCloudNetwork.repository.TCAccountRepository.b1(String,String,LoginV2Result).
- O método b1 actualiza o TCAccountBean com campos provenientes de LoginV2Result e do contexto de login, incluindo token, refresh token, cloud username, email, password, accountId, accountStatus, appServerUrl/appServerUrlV2, countryCode, nickname, avatar e regTime.
- A mesma auditoria identificou com.tplink.libtpnetwork.Utils.SP.L(), que cria um TCAccountBean a partir do JSON persistido e repõe campos equivalentes. Este é o caminho de recuperação de conta persistida.
- F0(...) constrói LoginV2Params com appType, appVersion, cloudUserName, cloudPassword, platform, refreshTokenNeeded e parâmetros de terminal. O fluxo oficial de login não é apenas a criação de um bean; integra o repositório, o contexto cloud e a persistência.
- Isto corrige a conclusão anterior demasiado ampla de que não havia caminho AccountV2→TCAccountBean identificado. Existe um conversor oficial a partir de LoginV2Result. Ainda não está provado que o JSON devolvido pelo nosso endpoint AccountV2 seja estruturalmente equivalente ao LoginV2Result oficial nem que seja seguro chamar directamente b1 sem a restante inicialização do repositório.
- O método b1 é privado e pertence ao repositório oficial. Não copiar ainda o método isoladamente nem sintetizar o bean até mapear os campos exactos, a origem dos parâmetros de login, a persistência e o contexto de conta.
- A auditoria de mapeamento de campos está a decorrer em runs 51359213005 (primeira versão) e 51359275857 (versão corrigida), workflow .github/workflows/mc210-loginv2-tcaccountbean-mapping-audit.yml. Objectivo: mapear setter→getter e os callsites de b1 sem publicar corpos de código.

**Auditoria de MediaCallBack — resultado e limitação**
- Workflow .github/workflows/mc210-sd-engine-callback-usage-audit.yml.
- Run 51357941443, concluído com sucesso.
- Artefacto 17674690032, mc210-sd-engine-callback-usage-audit; ZIP SHA-256 3c168f2b37757e6867b582c6ba33d39f0cc586fec1e91b48af9e023d9d8c3cc8.
- O relatório encontrou 108 métodos na interface MediaCallBack e 108 overrides no callback oficial l90.d$e$b.
- O localizador de fonte não encontrou referências directas à interface nas raízes Java escolhidas para o motor SD. Isto **não** prova que nenhum callback seja usado: a chamada pode passar por um adapter/provider, outro pacote, reflexão ou JNI.
- Não assumir que os callbacks são nativos apenas com base no resultado zero. Foi criada uma auditoria separada de JNI/bibliotecas nativas para procurar nomes de métodos, símbolos e dependências.

**Auditoria JNI/native em curso**
- Workflow .github/workflows/mc210-native-media-callback-audit.yml.
- Commit inicial e correcção do parser: e4405f91702be24b27f8d35cc9c624e052a6106a e 413e0a30dea8b89621d723826268dda820a30adb.
- A análise extrai bibliotecas .so de todos os splits, verifica símbolos JNI e strings com os nomes dos callbacks, e localiza chamadas Java nativas/reflexivas. Não executa código nativo.

**Build MC210 Alert 0.11.14**
- Run 51358862745, concluído com sucesso.
- Artefacto release assinado: ID 17673307385, mc210-alert-release-signed.
- APK produzido: app-release.apk, SHA-256 8966a6f34aa7483246a85fc16d05273b883428c821e0cdb66405517e9003356a.
- versionName 0.11.14; versionCode 25.
- Inclui MercusysRuntimeProbe: valida versão 2.4.931 e o certificado de assinatura oficial do APKM; tenta apenas CONTEXT_INCLUDE_CODE; não usa CONTEXT_IGNORE_SECURITY, não instancia classes MERCUSYS e não chama initSDK.
- O build é um diagnóstico de classloader, não uma integração do motor SD. Não foi testado no Pixel.

**Teste pendente no Pixel**
- Instalar por cima da versão existente com adb install -r, sem desinstalar a app nem limpar dados, desde que a assinatura de MC210 Alert seja a mesma da instalação actual.
- Abrir MC210 Alert 0.11.14 e tocar em “Diagnosticar carregamento seguro do SDK MERCUSYS”.
- Enviar o texto completo do diagnóstico. Não é necessário iniciar sessão, fornecer password, desbloquear a conta nem efectuar qualquer operação de exportação para este teste.
- Se o Android recusar CONTEXT_INCLUDE_CODE, não activar automaticamente CONTEXT_IGNORE_SECURITY. O resultado será usado para decidir entre transplante mínimo e implementação independente.


### 13.45.41 — auditoria JNI/native lançada e artefacto 0.11.14 validado (23-12-2026)

**Auditoria JNI/native**
- Workflow: .github/workflows/mc210-native-media-callback-audit.yml.
- Commit inicial: e4405f91702be24b27f8d35cc9c624e052a6106a.
- Correcção de regex: 413e0a30dea8b89621d723826268dda820a30adb.
- Runs 51359509108 (primeira versão) e 51359539160 (versão corrigida), em execução no momento deste registo.
- Extrai bibliotecas nativas de todos os splits, enumera DT_NEEDED e símbolos JNI, procura nomes dos 108 callbacks em strings e identifica declarações nativas/reflexivas no código Java.
- A análise é estática e não executa bibliotecas nativas.

**Artefacto 0.11.14**
- Run 51358862745: completed/success.
- Artefacto release assinado 17673307385, nome mc210-alert-release-signed.
- APK extraído e verificado no ambiente de trabalho: /mnt/data/mc210_release_0114/app-release.apk.
- SHA-256: 8966a6f34aa7483246a85fc16d05273b883428c821e0cdb66405517e9003356a.
- Build contém o diagnóstico read-only de classloader. Não é uma versão com integração SD.
- A instalação no Pixel e a execução do diagnóstico continuam pendentes do utilizador.

### 13.45.42 — diagnóstico negativo do classloader e auditoria JNI/native concluída (23-12-2026)

**Resultado do teste real no Pixel 10 Pro — MC210 Alert 0.11.14**
- O utilizador executou o diagnóstico com a MERCUSYS oficial instalada.
- Pacote instalado: confirmado; versão 2.4.931; assinatura do APKM oficial validada; seis splits além do base.
- Resultado: Android recusou o carregamento seguro do código MERCUSYS com SecurityException ao usar CONTEXT_INCLUDE_CODE.
- CONTEXT_IGNORE_SECURITY não foi tentado, conforme a decisão de segurança.
- Conclusão: a via de classloader entre aplicações não está disponível nesta configuração Android. Não insistir em CONTEXT_IGNORE_SECURITY, não tentar contornar o isolamento de pacotes e não fazer a MC210 Alert depender da execução de código da aplicação oficial.
- Isto não invalida a possibilidade de integração selectiva do motor SD. Muda a estratégia: transplante mínimo de componentes necessários, ou reimplementação autónoma compatível, após análise de dependências, contratos e licenças. A autorização do utilizador para copiar código não equivale a autorização para copiar indiscriminadamente toda a aplicação nem para redistribuir componentes proprietários sem avaliar os direitos aplicáveis.
- A versão 0.11.14 continua a ser apenas uma build de diagnóstico; não contém integração directa do motor SD.

**Auditoria JNI/native de MediaCallBack**
- Workflow .github/workflows/mc210-native-media-callback-audit.yml; run 51359539160, job 158675868056, completed/success.
- Artefacto 17675135780, mc210-native-media-callback-audit; SHA-256 ZIP d12d45759e02547ebe864e59dc83fb84dc2df4a763642b66325751c0cdd6eb49.
- APKM oficial 2.4.931 validado e splits extraídos; análise estática de 182 bibliotecas nativas.
- A implementação Java localizada é l90.d; o parser identificou 104 overrides de callbacks (a interface tem 108 métodos na auditoria anterior).
- Nenhuma das 182 bibliotecas continha strings com nomes dos 104 callbacks; não houve correspondência de nomes nem símbolo JNI correspondente. As exportações JNI encontradas pertencem a outras classes/subsistemas (por exemplo, FFmpeg e utilitários), não demonstram uma implementação nativa de MediaCallBack.
- Limitação: ausência de strings/símbolos com os nomes dos callbacks não prova que nunca sejam invocados por JNI/reflexão ou por adapters Java não incluídos na pesquisa. A auditoria é estática e não executou código nativo. Não classificar os callbacks como “nativos” com base neste resultado.
- O resultado reforça que a próxima pesquisa deve seguir os callsites/adapters Java, os pontos de registo do callback e os caminhos de criação de l90.d$e$b, em vez de procurar apenas símbolos JNI.

**Auditoria de mapeamento LoginV2Result → TCAccountBean**
- Workflow .github/workflows/mc210-loginv2-tcaccountbean-mapping-audit.yml.
- Run 51359275857 falhou no passo de emissão do relatório por IndentationError no script Python gerado; a extracção APKM/JADX concluiu, mas não foi criado artefacto. Não usar este run como evidência de mapeamento.
- Correcção aplicada ao workflow no commit f43164c31190da7ad008ca141b0d359b39b50c6d: removido bloco duplicado que causava o erro de indentação e corrigida a comparação do carácter de escape.
- O commit altera o workflow e deverá desencadear nova execução na branch. Aguardar run novo, validar logs e artefacto antes de aceitar o mapeamento campo-a-campo.

**Decisão arquitectural actualizada**
1. Encerrar a hipótese createPackageContext(CONTEXT_INCLUDE_CODE) para o pacote MERCUSYS nesta configuração do Pixel.
2. Não usar CONTEXT_IGNORE_SECURITY.
3. Não tentar inicializar uma segunda Application, DI global ou serviços MERCUSYS dentro do processo MC210 Alert.
4. Prosseguir com auditoria de dependências e contratos do motor SD, privilegiando um núcleo mínimo isolado: pedido GetDownload, sessão/transport, callbacks realmente necessários, demux e publicação MP4.
5. Separar explicitamente o código que pode ser reimplementado com base em contratos observados, o código que pode ser transplantado após análise de licença e o código que permanece dependente de runtime oficial não reproduzível.
6. Manter a exportação Accessibility 0.11.11 como fallback comprovado, sem a confundir com a arquitectura final e sem alterar o caminho que já passou os testes end-to-end.
7. Não criar APK de integração directa nem declarar sucesso até um teste real no Pixel, com ecrã bloqueado, dados móveis e MP4 integral/reproduzível em DCIM/Halo/.

**Próximas acções concretas**
- Confirmar a nova execução do workflow de mapeamento AccountV2→TCAccountBean; se voltar a falhar, corrigir o extractor antes de qualquer inferência.
- Investigar em Java os pontos de registo/criação/uso de MediaCallBack, começando em l90.d$e$b, MediaCallBack e no bootstrap do media SDK; identificar callbacks usados pelo percurso SD e as respectivas origens de valores.
- Gerar um grafo de dependências DEX real do caminho SD, incluindo referências de métodos, campos, interfaces, construtores, reflexão, recursos e bibliotecas externas; não usar apenas imports/JADX como estimativa de transplante.
- Priorizar uma PoC independente que invoque o pedido SD através de contexto de conta/dispositivo coerente, sem UI e sem classloader cruzado. Não fabricar TCAccountBean, ALCameraDevice, TPCameraDeviceContext, WifiCameraParam ou capacidades.
- Continuar a actualizar exclusivamente este documento-mestre como registo de retoma.


**Actualização operacional — nova auditoria de mapeamento**
- Após a correcção do workflow, o commit f43164c31190da7ad008ca141b0d359b39b50c6d desencadeou o run 51393250564 (execução n.º 3), job 158793116973.
- Estado verificado: in_progress; checkout em curso, sem artefacto ainda.
- Aguardar conclusão e validar o relatório antes de concluir o mapeamento AccountV2→TCAccountBean.


### 13.45.43 — run 51393250564 concluído; auditoria de mapeamento v1 inconclusiva e v2 em execução (23-12-2026)

**Resultado do run 51393250564**
- Job 158793116973: completed/success. Os seis passos foram concluídos: checkout, verificação/extracção do APKM, JADX dos splits, emissão do relatório e upload do artefacto.
- Artefacto 17686979648, `mc210-loginv2-tcaccountbean-mapping-audit`; ZIP SHA-256 `68f51a1e5f1af8e2d70ccda92c5999e92018aa4faadb6a430657425db8adeaf3`.
- O relatório confirma que `TCAccountRepository.b1(String,String,LoginV2Result)` é o método oficial que constrói/actualiza o `TCAccountBean` a partir do resultado de login.
- **Limitação importante:** a saída do extractor v1 agrega vários getters numa única associação ao campo `AccountId`. Não fornece um mapeamento fiável setter→argumento e não deve ser usada para sintetizar um bean, nem para afirmar que os campos obrigatórios estão reproduzidos.
- A auditoria v1 não altera a conclusão arquitectural: o conversor oficial existe, mas a sua chamada isolada não prova que o contexto `TCAccountContext`, provider de conta, ambiente cloud e dependências do SDK estejam inicializados.
**Correcção do extractor**
- Workflow `.github/workflows/mc210-loginv2-tcaccountbean-mapping-audit.yml` revisto no commit `432a652735a840066ff6b031a7d0822cb1aa76f3`.- A versão v2 regista cada invocação `setX(...)` separadamente, extrai os getters apenas do argumento dessa chamada, enumera accessors/campos de `TCAccountBean` e procura callsites globais de `b1(...)`.
- Novo run: `51394894618`, job `158798838179`; estado observado na última consulta: `in_progress`, ainda no checkout. Artefacto ainda não disponível. Validar o resultado e o relatório antes de aceitar o mapeamento.
- Não usar a auditoria v1 como fonte de correspondências campo-a-campo.
**Próximos passos**
1. Concluir e inspeccionar o artefacto da auditoria v2; confirmar se a extracção separada por setter produz relações coerentes e callsites concretos.2. Continuar a auditoria Java de `MediaCallBack`, identificando registo, criação de `l90.d$e$b`, adapters e callbacks realmente usados no percurso SD. A auditoria JNI/native não encontrou evidência de implementação nativa por nome.
3. Construir o grafo de dependências do motor SD e determinar que parte pode ser isolada sem inicializar a Application/DI oficial e sem fabricar objectos de conta/dispositivo.
4. Manter a exportação Accessibility 0.11.11 como fallback end-to-end comprovado; não alterar nem criar APK de integração directa sem evidência técnica e teste real.

**Auditoria adicional de MediaCallBack**- Foi criado o workflow `.github/workflows/mc210-media-callback-registration-audit.yml`, commit `7486b87535604db410fed0d73618f3bfd8edcb94`.
- Esta auditoria alarga a pesquisa a todos os ficheiros Java de todos os splits, em vez de limitar a pesquisa às raízes de pacotes usadas na auditoria anterior. Recolhe referências a `MediaCallBack`, `l90.d`, `TPMediaKit` e potenciais métodos de registo/bootstrap, emitindo apenas metadados e linhas sanitizadas.
- O objectivo é localizar adapters, pontos de registo e caminhos de criação de callbacks que a pesquisa JNI e a pesquisa restrita anterior não conseguiram explicar.- A existência de referências textuais não será tratada como prova de chamada real; os candidatos terão de ser confirmados no grafo DEX e no fluxo de execução.
- No momento desta actualização, ainda não foi confirmado um run/artefacto associado ao commit; verificar Actions antes de usar resultados.

### 13.45.44 — auditorias v2 e descoberta do bootstrap Media SDK (23-12-2026)
**Auditoria LoginV2Result → TCAccountBean v2**
- Run `51394894618`, job `158798838179`: completed/success.
- Artefacto `17689237223`, `mc210-loginv2-tcaccountbean-mapping-audit-v2`; SHA-256 `202924fece5bec182442ca371472adbac3c9bc9681abc497ef95f6d523526fdb`.- O relatório v2 confirmou 15 chamadas setter dentro de `TCAccountRepository.b1(String,String,LoginV2Result)`: AccountId, Email, Token, UserName, NickName, RegTime, RefreshToken, AvatarUrl, CountryCode, AppServerUrl, AppServerUrlV2, CloudUserName (duas chamadas), Password e AccountStatus.
- **O mapeamento campo-a-campo continua inconclusivo:** o extractor v2 encontrou as chamadas setter, mas não resolveu os argumentos locais para getters; todos aparecem como `getters=none` e `symbols=none`. Isto não é prova de ausência de dados; é limitação do extractor/JADX. A listagem global de `b1(...)` também contém falsos positivos por colisão com nomes de métodos obfuscados e não deve ser interpretada como call graph.
- Consequência: não construir manualmente o `TCAccountBean`, nem invocar `b1` isoladamente. Próxima auditoria deve preservar o corpo completo sanitizado de `b1`, resolver atribuições locais e identificar a classe/tipo do receiver nos callsites reais.
**Auditoria MediaCallBack — resultado**
- Run `51395077100`, job `158799437599`: completed/success.- Artefacto `17687798990`, `mc210-media-callback-registration-audit`; SHA-256 `32f0d8f0cc3b9916623af92267a30e4aaa6b40268329e72ed941e6460a764c21`.
- Foram examinados 56.597 ficheiros Java decompilados; 8 continham referências aos termos pesquisados.
- A implementação concreta identificada é `l90.d$e$b`, classe interna de `l90.d`, que implementa `com.tplink.libmediaapi.init.apicallback.MediaCallBack`.- A classe `com.tplink.libmediaapi.init.TPMediaKit` expõe `initSDK(Application, AppType, boolean, MediaCallBack)`.
- A classe `vq1.a` contém um campo estático de tipo `l90.d`, referências a `new l90.d` e acesso ao singleton; é um candidato concreto a bootstrap/gestor do media SDK.
- Isto confirma um ponto de integração Java e a existência de callback object concreto, mas não prova que `vq1.a` seja suficiente para inicializar o SDK sem o restante bootstrap da Application/DI, nem que os callbacks necessários ao percurso SD estejam todos disponíveis sem dependências globais.- A auditoria JNI anterior continua válida: não foi encontrada evidência de implementação nativa dos callbacks; a nova pista aponta para a cadeia Java `vq1.a → TPMediaKit.initSDK → l90.d`.

**Nova auditoria de fluxo detalhado**- Criado workflow `.github/workflows/mc210-sdk-bootstrap-callback-flow-audit.yml`, commit `1f0fff9501a90af5710bbc53364c931f0000f6d0`.
- A auditoria extrai corpos de métodos relevantes, com literais e valores sensíveis redigidos, para `vq1/a.java`, `TPMediaKit.java`, `l90/d.java` e `TCAccountRepository.java`; inclui também atribuições locais próximas dos setters de `b1`.
- Objectivo: reconstruir a sequência exacta de inicialização e o dataflow dos campos sem executar o SDK nem publicar segredos.- Run/artefacto ainda por validar no momento desta actualização.

**Decisões**1. Seguir o caminho Java `vq1.a → TPMediaKit.initSDK → l90.d` para identificar pré-condições, parâmetros, callbacks e dependências do motor SD.
2. Não invocar `TPMediaKit.initSDK` nem criar manualmente `l90.d` na MC210 Alert enquanto não se conhecerem as dependências de inicialização e o impacto de uma segunda instância.
3. Corrigir a auditoria de `b1` para dataflow local e callsites tipados; não usar o resultado actual para sintetizar `TCAccountBean`.4. Continuar a isolar o núcleo SD e manter o fallback Accessibility comprovado.


**Actualização operacional da auditoria de fluxo detalhado — 23-12-2026**
- O commit `1f0fff9501a90af5710bbc53364c931f0000f6d0` desencadeou a run `51414664448`, job `158867513569`.
- Estado verificado: `in_progress`; verificação/extracção do APKM concluída com sucesso; JADX ainda a descompilar os splits. O passo de emissão do relatório ainda não começou e não existe artefacto.
- Não interpretar o estado intermédio como resultado. Aguardar o fim do JADX e validar o artefacto antes de concluir o fluxo de inicialização ou o dataflow de `TCAccountRepository.b1`.


### 13.45.45 — bootstrap Media SDK confirmado; dependência do motor SD ainda por provar (23-12-2026)

**Auditoria de fluxo SDK — run 51414664448**
- Workflow `.github/workflows/mc210-sdk-bootstrap-callback-flow-audit.yml`, commit `1f0fff9501a90af5710bbc53364c931f0000f6d0`.
- Run `51414664448`, job `158867513569`: completed/success; APKM verificado, splits descompilados e relatório emitido.
- Artefacto `17695954951`, `mc210-sdk-bootstrap-callback-flow-audit`; ZIP SHA-256 `d217061a10fff0127774fa7918a9541f2b5c44ad4f830fde72cf65050fc3ff3b`.
- Relatório analisado directamente. A auditoria é estática JADX; não executou o SDK.

**Cadeia efectiva de inicialização**
- `vq1.a.c()` consulta o singleton `l90.d`; se ainda não existir, cria `new l90.d()` e guarda-o.
- `l90.d.l(Application, lt.b)` regista várias tarefas no executor de arranque. Entre elas está `l90.d$e`.
- O `run()` de `l90.d$e` obtém a Application global, define `AppType.MERCUSYS`, constrói `l90.d$e$b` e chama efectivamente `TPMediaKit.initSDK(Application, AppType.MERCUSYS, boolean, MediaCallBack)`.
- `TPMediaKit.initSDK` executa inicializações globais de media (configuração, callback wrapper, server URL e inicializadores internos). Portanto, a ligação `l90.d → tarefa l90.d$e → TPMediaKit.initSDK` está agora confirmada por bytecode decompilado, não é apenas uma hipótese baseada em referências de nomes.
- `vq1.a.c()` por si só apenas obtém/cria o gestor `l90.d`; não é correcto tratá-lo como uma chamada autónoma a `initSDK`. A inicialização acontece na tarefa registada por `l90.d.l(...)`.
- O callback concreto passado ao SDK é `l90.d$e$b`, que implementa `MediaCallBack`.

**O que isto ainda não prova**
- O motor SD continua a ter o caminho já reconstruído: `SnapshotBean → Lwn/s → Lpc1/g0 → Lpc1/f0/Lpc1/j → Lnc1/b → Loc1/a → Lcb1/t1 → GetDownload/StreamControlRequest → socket TCP/HTTP /stream → demux TS → MediaMuxer → MP4 temporário → DCIM/Halo`.
- O grafo SD previamente extraído não mostrou `MediaCallBack` ou `TPMediaKit` como callback/chamada directa do motor. A auditoria actual confirma o bootstrap do SDK de media, mas não demonstra que o downloader SD precise dele indirectamente.
- A inicialização oficial depende de Application global, tarefas de arranque, contexto `lt.b`, configuração cloud e estado interno. Não copiar apenas `TPMediaKit.initSDK` nem criar uma segunda Application/DI na MC210 Alert.
- A auditoria de JNI não encontrou evidência de implementação nativa dos callbacks; a cadeia Java agora identificada é a referência primária, mas a necessidade dos callbacks para SD continua por determinar.

**Mapeamento AccountV2 → TCAccountBean**
- O corpo de `TCAccountRepository.b1(String,String,LoginV2Result)` foi finalmente extraído sem ambiguidade:
  - `accountId ← LoginV2Result.getAccountId()`
  - `email ← getEmail()`
  - `token ← getToken()`
  - `userName ← getUsername()`
  - `nickName ← getNickname()`
  - `regTime ← getRegTime()`
  - `refreshToken ← getRefreshToken()`
  - `avatarUrl ← getAvatarUrl()` (fallback literal quando null)
  - `countryCode ← getRegionCode()`
  - `appServerUrl ← getAppServerUrl()`
  - `appServerUrlV2 ← getAppServerUrlV2()`
  - `cloudUserName ← getEmail()` se o username de entrada coincide com o email; caso contrário usa o username de entrada.
  - `password ←` password de entrada; `accountStatus ← ACCOUNT_STATUS_NORMAL`.
- Depois actualiza o `TCAccountContext`, guarda preferências e publica o bean em LiveData. Isto confirma o mapeamento do conversor oficial; não demonstra que a resposta JSON do login AccountV2 da MC210 Alert seja directamente compatível com `LoginV2Result`, nem que chamar este método privado isoladamente inicialize o runtime.

**Nova auditoria de dependências directas**
- Criado workflow `.github/workflows/mc210-sd-engine-media-sdk-dependency-audit.yml`, commit `37747d0aaeaecb58099613396a4db99920a8c89a`.
- O workflow extrai todos os DEX de todos os APK splits, enumera callsites com `TPMediaKit`, `MediaCallBack` e `l90.d`, inspecciona os corpos de métodos das classes do motor SD e recolhe a implementação concreta `l90.d$e$b`.
- Objectivo: confirmar por referências DEX se existe dependência directa entre o motor SD e o bootstrap Media SDK e identificar os pontos de contacto reais. Um resultado sem referências directas não exclui dependências indirectas por DI, reflexão, utilitários partilhados ou estado global.
- Commit desencadeou a run `51417385809`, job `158876834473`; estado consultado: `in_progress`, ainda no checkout, sem artefacto. Aguardar conclusão, validar logs e artefacto antes de aceitar o resultado.

**Decisões e próxima acção**
1. Não inicializar `TPMediaKit` na MC210 Alert nesta fase.
2. Executar e analisar a nova auditoria DEX de dependências directas SD↔Media SDK.
3. Em paralelo, continuar a mapear o runtime mínimo necessário ao motor SD: origem do `TPCameraDeviceContext`, `ALCameraDevice`, `CameraComponent`, `WifiCameraParam`, registo de capacidades e contexto de conta.
4. Não sintetizar `TCAccountBean` com base apenas no login AccountV2; primeiro comparar a resposta real sanitizada com os campos e tipos de `LoginV2Result`.
5. Manter a exportação Accessibility 0.11.11 como fallback end-to-end comprovado. Não alterar essa via nem criar APK de integração directa antes de haver um núcleo SD independente demonstrável e teste real no Pixel.
6. Este documento continua a ser o único ficheiro-mestre de retoma; não criar relatórios autónomos de progresso.


**Correcção necessária da auditoria DEX SD↔Media SDK (23-12-2026)**
- Run inicial `51417385809`, job `158876834473`: completed/success; artefacto `17697389049`, ZIP SHA-256 `480e963e462104ee5f24fc8b3eda6cdffa0d81525875e29ba0de8483ac7eec51`.
- A inspecção do artefacto revelou que o relatório continha `DEX files inspected: 0` e `methods with bytecode: 0`. A extracção dos APK splits ocorreu, mas o filtro de nomes dos ficheiros DEX estava mal escapado e não seleccionou nenhum `classes.dex`.
- **Resultado científico: inconclusivo.** Os zeros de callsites, métodos SD e callbacks são consequência de não ter sido analisado qualquer DEX. Não constituem evidência de ausência de dependência.
- Corrigido o matcher de ficheiros DEX no workflow `.github/workflows/mc210-sd-engine-media-sdk-dependency-audit.yml`, commit `d748b4243c99e0d749cf1fadc1fc23bf1e26b303`: passa a reconhecer explicitamente `classes.dex`, `classes2.dex`, etc.
- A correcção desencadeou a run `51419554260`, job `158884320861`; última consulta: `in_progress`, ainda no checkout, sem artefacto. Validar primeiro que o relatório indica DEX files > 0 e métodos > 0, e só depois interpretar os callsites.
- Não alterar a arquitectura nem concluir que o Media SDK pode ser omitido até a auditoria corrigida produzir resultados reais.


### 13.45.46 — auditoria DEX corrigida: ausência de chamadas directas no motor SD (23-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-engine-media-sdk-dependency-audit.yml`.
- Correcção do filtro DEX: commit `d748b4243c99e0d749cf1fadc1fc23bf1e26b303`.
- Run `51419554260`, job `158884320861`: completed/success; todos os passos concluídos.
- Artefacto `17699636893`, `mc210-sd-engine-media-sdk-dependency-audit`; ZIP SHA-256 `54c70b874cc1ddf5f9c4cdd0178aa0810653a281078d52c72427213a7c5dde77`.
- O ZIP foi descarregado e inspeccionado. O relatório confirma **17 DEX e 819 073 métodos com bytecode**. A auditoria é estática; não executou a MERCUSYS nem o SDK.

**Resultados**
- Foram inspeccionados 1 367 métodos do motor SD nas famílias `Lpc1/`, `Lnc1/`, `Loc1/`, `Lcb1/`, `Lk41/`, `Lrc1/`, `Leb1/`, `Lwc1/`, `Lzc1/`, `Lt71/`, `Lwn/` e `Liy0/`.
- **Zero** desses métodos contém referências directas, por texto de símbolo DEX, a `TPMediaKit`, `MediaCallBack` ou `l90.d`.
- Foram encontrados 289 métodos/callsites relacionados com Media SDK/bootstrap/callback no conjunto da aplicação: 116 na implementação concreta `l90.d$e$b`, 110 no wrapper `TPMediaKit$1`, 15 em `l90.d` e os restantes nos gestores/tarefas de bootstrap e classes auxiliares.
- A implementação `l90.d$e$b` consulta o contexto oficial da câmara através de `TPIoTClientManager.T1(deviceId)` em vários callbacks (por exemplo, estado UPnP, capacidades WebRTC e parâmetros de ligação). A classe é uma ponte ampla entre o Media SDK e o runtime global da aplicação, não apenas um callback de exportação.
- O método `TPMediaKit.initSDK(Application, AppType, boolean, MediaCallBack)` cria o wrapper `TPMediaKit$1`, configura o provider de ambiente/server URL e chama inicializadores internos. O seu papel no bootstrap permanece confirmado pela auditoria anterior.

**Interpretação rigorosa**
- A ausência de referências directas no motor SD é um sinal favorável: não há fundamento para incluir automaticamente `TPMediaKit`/os 116 callbacks no núcleo mínimo de exportação.
- **Não prova independência do runtime global.** O motor pode chegar indirectamente a estado partilhado, DI, contextos de câmara, serviços IoT, configuração de rede, autenticação ou registos globais; chamadas virtuais/reflexão também limitam a análise.
- Não inicializar `TPMediaKit` na MC210 Alert nesta fase; não tentar carregar código da MERCUSYS por classloader entre pacotes, já recusado pelo Android no Pixel; não fabricar `TCAccountBean`, `ALCameraDevice`, `TPCameraDeviceContext`, `CameraComponent` ou flags.
- A primeira execução `51417385809` permanece inválida e não deve ser citada como evidência; a execução válida é `51419554260`.
**Próxima investigação — grafo transitivo do motor SD**
1. Construir grafo DEX de chamadas a partir das classes/métodos SD e seguir os alvos internos até às dependências partilhadas, com profundidade limitada e caminhos explícitos.
2. Marcar especificamente acessos a `TPIoTClientManager`, `TPCameraDeviceContext`, `ALCameraDevice`, `CameraComponent`, `WifiCameraParam`, `TCAccountContext`, providers cloud/IoT, `TPMediaKit` e `l90.d$e$b`.3. Distinguir chamadas estáticas/directas, virtuais/interface, getters de estado global e callbacks. O grafo estático será uma lista de candidatos, não prova de execução.
4. A partir do grafo, identificar o menor conjunto de contratos/runtime que o motor SD exige; só então desenhar uma PoC independente para um clip escolhido manualmente.
5. Manter a exportação Accessibility 0.11.11 intacta como fallback end-to-end comprovado. Não há alteração ao código funcional, APK nova ou teste no Pixel nesta etapa.

**Documento único de retoma**
- Esta secção foi acrescentada ao presente `docs/PROJECT_STATUS_2026-12-17.md`; não criar ficheiro autónomo de progresso.


**Actualização operacional — auditoria transitiva (23-12-2026)**
- O workflow anterior foi ampliado para construir um grafo DEX limitado (profundidade 6, limite 60 000 métodos) a partir das classes do motor SD e procurar caminhos para serviços/runtime partilhados: `TPIoTClientManager`, `TPCameraDeviceContext`, `ALCameraDevice`, `CameraComponent`, `WifiCameraParam`, contexto de conta, `TPMediaKit`, `MediaCallBack`, `AppContext` e providers cloud.
- Commit inicial do grafo: `3cba8ec5d089bccbc5a33eac1617503638d37282`; a primeira expressão regular do parser tinha escape incorrecto. Não aceitar essa execução como resultado.
- Parser corrigido no commit `8e24d03909f86c32652939da647e687c4fc8330a`; a expressão regular foi verificada no ficheiro do workflow e reconhece separadores de espaço nos operandos DEX.
- Run válido esperado: `51421988798`, job `158892661486`; estado na última consulta: `in_progress`, ainda no checkout. A run `51421918228` corresponde ao commit anterior com o parser defeituoso e deve ser ignorada.
- Próxima acção: monitorizar exclusivamente `51421988798`; validar artefacto e contagens, inspeccionar caminhos até aos serviços partilhados e só então actualizar conclusões. A auditoria continua estática e não autoriza por si só inicializar ou transplantar o runtime oficial.


### Auditoria transitiva SD — resultado e correcção metodológica (23-12-2026)

**Execução concluída**
- Run `51421988798`, job `158892661486`: completed/success.
- Artefacto `17699324514`, ZIP SHA-256 `a0deec4ed730d218d8551288e48cde7364ca1a6b4c0dddc90fbe4382d09ddd14`.
- 17 DEX; 819 073 métodos com bytecode; 1 367 métodos do motor SD; 116 métodos em `l90.d$e$b`.
- O JSON de grafo reportou 39 referências directas: 30 a `WifiCameraParam`, 6 a `TPIoTClientManager` e 3 a `ALCameraDevice`. As 9 últimas referências partem de `Lwn/s`, a classe de gestão/publicação de ficheiros; as referências a `WifiCameraParam` surgem em classes de selecção, controlo e pedido de transferência.
- Zero referências directas a `TPMediaKit`/`MediaCallBack` nos métodos SD continua confirmado pela análise de bytecode.

**Limitação descoberta na própria auditoria**
- A primeira versão do grafo inicializava a fila BFS com todos os 1 367 métodos SD e marcava-os logo como visitados. Consequentemente, não podia seguir chamadas internas entre esses métodos e os 39 resultados eram apenas arestas directas (profundidade 1), apesar de o limite anunciado ser 6/8.
- Portanto, a execução é válida para contagens e referências directas, mas **não é uma auditoria transitiva completa**. Não usar os 39 resultados para concluir que as dependências indirectas foram resolvidas.
- A lista `callback_methods` no JSON confirma 116 métodos exactos de `Ll90/d$e$b;`; um número diferente apresentado no texto agregado não deve substituir esta lista estruturada.

**Correcção aplicada**
- Workflow corrigido no commit `d7bd580e4fee74d797175b5db35ee5d72570bab9`.
- A BFS passa a iniciar apenas nas classes-raiz `Lwn/s;` (coordenador/publicador do export) e `Lpc1/g0;` (factory do motor), seguindo chamadas internas por owner/método até profundidade 8, limite 80 000 métodos.
- A versão corrigida ainda não tinha uma run identificada na última consulta à API Actions; não há resultados desta versão. Não assumir que foi executada.
- Próximo passo: confirmar a execução do workflow corrigido; se não tiver sido desencadeado pelo push, fazer nova alteração mínima no próprio workflow para disparar Actions (não reutilizar artefactos antigos como se fossem novos), e validar que o grafo contém caminhos com profundidade superior a 1 quando existam.
- A auditoria permanece estática. Não inicializar `TPMediaKit`, não contornar isolamento Android, não fabricar contexto IoT nem alterar o mecanismo funcional 0.11.11.


**Execução da BFS corrigida**
- O push do workflow corrigido desencadeou a run `51426287008`, job `158907355804`, commit `d7bd580e4fee74d797175b5db35ee5d72570bab9`.
- Última consulta: job `in_progress`, ainda no checkout; os passos de verificação APKM, análise DEX e upload de artefacto estavam pendentes.
- Esta é a primeira execução que pode validar a BFS com raízes limitadas; aguardar o artefacto antes de interpretar profundidade ou dependências.


### 13.45.47 — BFS corrigida executou, mas o parser ainda bloqueava a travessia (23-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-engine-media-sdk-dependency-audit.yml`.
- Commit da BFS com raízes limitadas: `d7bd580e4fee74d797175b5db35ee5d72570bab9`.
- Run `51426287008`, job `158907355804`: completed/success.
- Artefacto `17703435012`, ZIP SHA-256 `f1be3653db7e87657c12b2640533105b947939d5565785398adc1dae5b5a6c3f`; checksum local coincide com o digest publicado pelo GitHub.
- O relatório confirmou 17 DEX e 819 073 métodos; 1 367 métodos do motor SD.

**Resultado e limitação**
- A BFS iniciou nas classes `Lwn/s;` e `Lpc1/g0;`, mas visitou apenas 46 métodos (os métodos das duas classes-raiz); os 11 caminhos reportados para serviços partilhados tinham todos profundidade 1.
- Inspecção do workflow revelou um erro no parser: a regex capturava o nome do método juntamente com o início do descritor, por exemplo `h(Lpc1/i0;`, enquanto o índice interno usa apenas `h`. Assim, as chamadas internas não correspondiam a `method_by_owner_name` e a BFS não avançava para os métodos chamados.
- **Conclusão: a run é válida para as referências directas das classes-raiz, mas não é uma auditoria transitiva.** Não usar os 46 métodos como prova de independência nem os 11 caminhos como grafo completo.

**Correcção aplicada**- Commit `322ed1f7dca641428e3dab408b5c101c9f091746`: primeira alteração do parser, ainda com escape de regex incorrecto.
- Commit `a21feb8bcbb6e014933266337bf4ad26f9b441df`: corrigido o escape; a regex passa a excluir parênteses do nome do método e separar o descritor.
- O novo push deve desencadear outra run. Aguardar o artefacto e validar que o número de métodos visitados excede claramente 46, que existem caminhos com profundidade >1 e que as chamadas internas SD são efectivamente resolvidas.
- O workflow também regista chamadas internas SD não resolvidas para diagnóstico. A análise continua estática e não resolve automaticamente dispatch virtual/interface, reflexão ou callbacks.

**Estado operacional**
- Nenhuma alteração à MC210 Alert nem teste no Pixel nesta etapa.
- Manter intacta a exportação Accessibility 0.11.11, comprovada end-to-end.
- Próxima acção: monitorizar a execução desencadeada pelo commit `a21feb8bcbb6e014933266337bf4ad26f9b441df`; validar primeiro a profundidade real, antes de interpretar dependências do runtime.
- Esta actualização integra o único ficheiro-mestre de retoma; não criar documentação paralela.


### 13.45.48 — BFS transitiva funcional; runtime global e transporte IoT alcançados (23-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-engine-media-sdk-dependency-audit.yml`.
- Commit do parser corrigido: `a21feb8bcbb6e014933266337bf4ad26f9b441df`.
- Run `51428167199`, job `158913810262`: completed/success.
- Artefacto `17702282783`, ZIP SHA-256 `2df61aacab1792514cc95a2f703ceb0b09222045e58475142cc039283cc1761d`; checksum local coincide com o digest publicado pelo GitHub.
- 17 DEX; 819 073 métodos com bytecode; 1 367 métodos do motor SD identificados.
- BFS iniciou nos métodos das classes-raiz `Lwn/s;` e `Lpc1/g0;`, percorreu 1 363 métodos únicos, sem atingir o limite de 80 000; profundidade configurada 8.
- JSON: 85 caminhos para tipos/serviços partilhados, profundidade registada entre 1 e 9; 18 chamadas internas não resolvidas; nenhuma truncagem de caminhos.

**Resultado: dependência transitiva confirmada**
- A BFS agora segue chamadas internas; deixou de ficar limitada às classes-raiz. Há caminhos de profundidade >1 até runtime global, contextos de câmara, serviços cloud e transporte.
- Caminho de publicação de ficheiro:
  `Lwn/s.E(...) → TPIoTClientManager.T1(deviceId) → fx0/a.h()`
  - O export SD não é autónomo relativamente ao contentor global IoT/cloud: a publicação/gestão do ficheiro consulta o contexto oficial da câmara e o provider cloud.
- Caminho de contexto de câmara:
  `TPIoTClientManager.T1(deviceId) → TPIoTClientManager.W4(deviceId) → TPCameraDeviceContext.<init>`.
- Caminho de transporte remoto:
  `Lwn/s.w(deviceId) → PlayBackBaseRepository.J2() → CameraBaseRepository.R() → TPIoTClientManager.S1(deviceId) → contexto/repositório de câmara → IoTRemoteSession`.
  - A cadeia alcança `IoTRemoteSession` e consulta `TPCameraDeviceContext.getThingUrl()`; confirma que o runtime partilhado IoT e o contexto de câmara participam no caminho de transporte.
  - Este caminho é uma referência estática candidata; a BFS não demonstra que cada ramo seja executado em todos os modelos/estados.
- Caminho de export e registo de ficheiro:
  `Lwn/s.E(...) → Lzk/a.n(...) → Lzk/a.a(...) → ALCameraDevice.getDeviceIdMD5()`.
- Foram também encontrados acessos a `ALCameraDevice`, `CameraComponent`, `WifiCameraParam`, getters de identidade/modelo/canal e utilitários de repositório.
- Continua sem surgir chamada directa a `TPMediaKit`/ `MediaCallBack` a partir do motor SD. Isto reforça que o bootstrap Media SDK não deve ser transplantado automaticamente; não exclui dependências partilhadas indirectas ou callbacks não resolvidos.

**Limitações remanescentes da BFS**
- O índice interno ainda associa métodos por `(owner, name)`, não por descritor completo. Métodos sobrecarregados podem gerar arestas candidatas em excesso.
- Chamadas `invoke-interface`/virtuais cujo owner é uma interface não foram resolvidas para implementações concretas. As 18 referências não resolvidas concentram-se em:
  - `Lpc1/j0;`: 10 chamadas (interface do coordenador/callback de export);
  - `Lpc1/w;`: 7 chamadas (interface da factory/motores);
  - `Lnc1/a;`: 1 chamada.
- A profundidade 9 aparece porque o algoritmo regista o alvo de uma chamada emitida por um método à profundidade 8; não significa que tenha enfileirado métodos além do limite 8.
- Os caminhos são evidência estática de bytecode, não prova de execução nem resolução completa de dispatch/reflexão.

**Decisão técnica actualizada**
- O núcleo SD não pode ser transplantado isoladamente sem reconstruir pelo menos os contratos e serviços IoT/cloud que fornecem contexto e transporte.
- Não copiar a Application completa nem inicializar `TPMediaKit` nesta fase. O classloader entre pacotes já foi recusado pelo Android; a integração terá de ser um runtime próprio mínimo, construído apenas com componentes necessários e interfaces/adaptadores controlados.
- A próxima auditoria deve resolver dispatch por interface/virtual:
  1. indexar classes, superclasses e interfaces implementadas;
  2. associar métodos por assinatura completa (nome + descritor), não apenas owner/nome;
  3. resolver `Lpc1/j0;`, `Lpc1/w;` e `Lnc1/a;` para implementações concretas;
  4. voltar a executar BFS desde as raízes e gerar caminhos separados por implementação, sem misturar overloads;
  5. classificar as dependências em indispensáveis ao transporte SD, apenas publicação/MediaStore e caminhos opcionais.
- Após essa resolução, desenhar uma PoC isolada para obter contexto oficial válido da MC210 e efectuar um único pedido SD seleccionado manualmente, sem UI MERCUSYS e sem alterar o fallback 0.11.11.
- Nenhuma alteração à aplicação nem teste no Pixel nesta etapa. Exportação remota da MC210 continua confirmada pelo utilizador; a incógnita é a integração autónoma do motor na nossa app.
- Esta actualização integra o ficheiro-mestre único `docs/PROJECT_STATUS_2026-12-17.md`.


**Nova auditoria de resolução de dispatch — em execução**
- Workflow actualizado no commit `6a8dd8e3e33aeca7c149e602f8cdcef04460128e`.
- O parser passa a separar o descritor completo de cada método e a indexar por `(owner, name, descriptor)`, evitando misturar overloads.
- O extractor recolhe superclass/interfaces de cada classe DEX e tenta resolver `invoke-interface` e `invoke-virtual` para implementações concretas, seguindo herança e interfaces; chamadas static/direct/super usam assinatura exacta.
- Objectivo imediato: resolver as 18 chamadas não resolvidas, sobretudo `Lpc1/j0;`, `Lpc1/w;` e `Lnc1/a;`, e distinguir o motor concreto escolhido pela factory do simples conjunto de implementações possíveis.
- A execução ainda tem de validar que Androguard expõe a hierarquia de classes no formato esperado e que o parser de descritores corresponde aos operandos reais. Não assumir sucesso até inspeccionar o artefacto.


### 13.45.49 — auditoria dispatch: falha no descritor completo e correcção adicional (23-12-2026)

**Run 51429779095 — artefacto inspeccionado**
- Job `158919374348`: completed/success.
- Artefacto `17704495683`, ZIP SHA-256 `f716ebe831f763e08fc50952ea97113159335e8c3e403125c7f11994fdf4a5d1`; checksum local coincide com o digest publicado pelo GitHub.
- 17 DEX e 819 073 métodos; 1 367 métodos do motor SD; 116 métodos callback.
- A BFS visitou apenas 46 métodos, registou 11 caminhos todos de profundidade 1 e deixou 257 chamadas internas por resolver. Logo, a execução GitHub foi tecnicamente bem-sucedida, mas a análise transitiva não passou a validação.
- Causa identificada no parser: a regex capturava apenas a lista de parâmetros `(…)`, excluindo o tipo de retorno do descritor DEX. O índice de métodos usa o descritor completo, por exemplo `(Lwn/s;)V`; por isso, as assinaturas não coincidiam e a BFS não seguia as chamadas internas. A tentativa de dispatch por hierarquia não chegou a ser validada.

**Correcção aplicada**
- Workflow actualizado no commit `56bef7c9a4d1b021dce5b2fe124852f54f4d0689`.
- O parser passa a capturar o descritor completo, incluindo o tipo de retorno, antes de normalizar espaços.
- Foi acrescentado um controlo de qualidade que faz a análise falhar se a BFS visitar menos de 1 000 métodos; impede que um artefacto superficial volte a ser apresentado como auditoria transitiva bem-sucedida.
- O push desencadeou uma nova execução automática. Aguardar run/job e inspeccionar o artefacto, verificando: métodos visitados, profundidade >1, chamadas não resolvidas, classes/interfaces e alvos concretos de `Lpc1/j0;`, `Lpc1/w;` e `Lnc1/a;`.

**Estado**
- A run 51429779095 não deve ser usada como auditoria transitiva; mantém apenas valor para as referências directas das classes-raiz.
- Nenhuma alteração à MC210 Alert, nenhuma APK nova e nenhum teste Pixel.
- Manter o fallback Accessibility 0.11.11 intacto. A integração autónoma SD continua dependente de reconstruir o runtime global IoT/cloud; a exportação remota da MC210 permanece confirmada pelo utilizador.
- Esta secção foi acrescentada ao único documento-mestre de retoma.

- Identificador da execução desencadeada pela correcção: run `51431602808`, job `158925687849`, workflow run number 9. Estado na última consulta: `in_progress`; checkout em execução, extracção/análise/upload pendentes. Não há ainda artefacto nem resultado válido da BFS.

**Actualização operacional da run corrigida (23-12-2026)**- Run `51431602808`, job `158925687849`: continua `in_progress`.
- Checkout e verificação/extracção do APKM oficial concluídos com sucesso; análise DEX em execução; artefacto ainda não publicado.
- Inspecção adicional do workflow no commit `56bef7c9a4d1b021dce5b2fe124852f54f4d0689` confirmou que o parser agora captura `(parâmetros)tipo-de-retorno` e que existe gate de qualidade `visited_methods >= 1000`. A travessia só será aceite depois de validar o JSON e os dispatch targets, não apenas a conclusão do job.


### 13.45.50 — run 51431602808: dispatch amplo atingiu o limite; auditoria selectiva aplicada (23-12-2026)

**Execução e integridade do artefacto**
- Workflow `.github/workflows/mc210-sd-engine-media-sdk-dependency-audit.yml`, commit analisado `56bef7c9a4d1b021dce5b2fe124852f54f4d0689`.
- Run `51431602808`, job `158925687849`: completed/success; todos os passos, incluindo análise DEX e upload, concluídos.
- Artefacto `17709011839`, ZIP SHA-256 `a248af77ea93b0bba3d2906a57e6187c7c91f6f42eba7300a03baee9b78cf7a0`; checksum local coincide com o digest publicado pelo GitHub.
- 17 DEX; 819 073 métodos com bytecode; 1 367 métodos do motor SD; 289 callsites relacionados com Media SDK/callback; 228 métodos callback na contagem desta extracção.

**Resultado e limitação**
- A BFS alcançou 80 000 métodos, exactamente o limite configurado, com 108 625 métodos únicos descobertos/enfileirados, profundidade 8 e 105 caminhos registados para serviços/runtime partilhados.
- O JSON contém 851 chamadas internas por resolver. A fila não estava vazia: a análise ficou truncada pelo limite, embora o workflow tenha terminado com sucesso.
- O gate anterior só verificava `visited >= 1000`, pelo que permitiu publicar um artefacto incompleto. O gate é insuficiente e não valida completude.
- As referências a `Lpc1/j0;` continuam sem implementação resolvida em duas chamadas originadas em `Lwn/s`; `Lpc1/w;` e `Lnc1/a;` não foram resolvidas por dispatch concreto neste resultado.
- Conclusão: esta run é válida para referências estáticas observadas e para demonstrar a explosão causada pelo dispatch global, mas **não é uma auditoria transitiva completa nem permite concluir quais os implementadores concretos das interfaces SD**.

**Correcção metodológica aplicada**
- Commit `818808d83f46f809b55970d7b759f357912b1025`.
- O despacho concreto por hierarquia passa a ser feito apenas para as três interfaces SD críticas `Lpc1/j0;`, `Lpc1/w;` e `Lnc1/a;`. Para outras chamadas virtuais/interface, o grafo conserva o owner declarado como candidato estático, evitando expandir indiscriminadamente colecções, Rx, coroutines e adaptadores de toda a aplicação.
- Chamadas não resolvidas passam a ser contabilizadas apenas quando o owner pertence às famílias SD.
- Novo gate: se a fila ainda tiver elementos quando for atingido o limite de 80 000, a análise termina com erro em vez de publicar silenciosamente um grafo truncado.
- O push desencadeou uma nova execução automática; aguardar o novo run e validar especialmente os implementadores concretos das três interfaces, a dimensão da fila, profundidade e chamadas SD não resolvidas.

**Estado do projecto**
- Nenhuma alteração à aplicação, APK nova ou teste no Pixel nesta etapa.
- Fallback Accessibility 0.11.11 mantém-se intacto e comprovado end-to-end.
- A exportação remota SD da MC210 continua confirmada pelo utilizador; a incógnita é a integração autónoma do motor na MC210 Alert.
- Esta actualização integra o único documento-mestre `docs/PROJECT_STATUS_2026-12-17.md`; não criar relatórios paralelos.


### 13.45.51 — falha da run 51442680118 e validação por implementadores (23-12-2026)

**Identificação da execução**
- Run `51442680118`, workflow SD engine vs Media SDK, job `158963844215`, commit `818808d83f46f809b55970d7b759f357912b1025`: completed/failure.
- Checkout e verificação SHA-256/extracção do APKM concluídos; falhou exclusivamente o passo de análise DEX. Upload foi ignorado.
- Mensagem final exacta: `Transitive traversal validation failed: visited only 502 methods; inspect descriptor parser/dispatch.`
- Não houve erro do APKM, instalação de dependências ou leitura DEX. O controlo de qualidade `visited >= 1000` era inadequado depois de restringir o despacho virtual/interface às três interfaces SD; 502 métodos não demonstram por si só falha do parser, nem validam completude.
- A run `51442714097` terminou success, mas pertence ao workflow distinto `MC210 full recording Download menu audit`; não é a segunda execução da auditoria SD e não valida a BFS.

**Correcção aplicada**
- Commit `05b5ee44559a5aea0ca23eb37a02912fd696b0fa`: substituído o limiar arbitrário por relatório de implementadores concretos das interfaces `Lpc1/j0;`, `Lpc1/w;` e `Lnc1/a;`; mantém gate para fila BFS não vazia e exige pelo menos um implementador encontrado.
- O relatório adicional `mc210-sd-interface-implementors.json` lista classes concretas e métodos que correspondem às assinaturas declaradas nas interfaces.
- Na revisão imediata foi detectado que a primeira versão do relatório pesquisava todos os métodos repetidamente (complexidade excessiva). Corrigido no commit `220b4715ee01c3f33d528bcacdd7a3a8fcc516db`, indexando métodos por classe e assinaturas da interface antes de procurar implementadores.
- A run `51444091211`, run number 11, foi desencadeada pelo commit intermédio `05b5ee4...`; pode executar a versão anterior à optimização. Não aceitar como resultado final sem inspeccionar logs/artefacto. A versão optimizada está no commit `220b4715...`; aguardar confirmação de uma run que tenha esse exacto SHA.
- Não baixar simplesmente o limiar de 1 000 nem tratar uma execução com menos métodos como completa. Validar implementadores encontrados por interface, métodos correspondentes, profundidade dos caminhos, chamadas SD não resolvidas e esgotamento da fila.

**Estado**
- Nenhuma alteração à aplicação, APK nova ou teste no Pixel.
- Fallback Accessibility 0.11.11 permanece intacto e comprovado end-to-end.
- Exportação remota SD da MC210 continua confirmada pelo utilizador; a questão pendente é integração autónoma do motor SD e respectivo runtime.
- Esta actualização integra o único documento-mestre `docs/PROJECT_STATUS_2026-12-17.md`.


### 13.45.52 — run 51444113342: validação anterior insuficiente; correcção de dispatch e publicação (23-12-2026)

**Execuções e integridade**
- Run 51444091211 (commit intermédio `05b5ee44559a5aea0ca23eb37a02912fd696b0fa`) e run 51444113342 (commit optimizado `220b4715ee01c3f33d528bcacdd7a3a8fcc516db`) terminaram completed/success.
- Run 12: job `158968764759`; artefacto `17709972497`; ZIP SHA-256 `88855c9c92225d86c2135acf01701725d7376ab08d2f4f34f0612cff8c80d3dd`. O checksum local coincide com o digest GitHub.
- O artefacto continha apenas três ficheiros: relatório TXT, índice JSON e grafo transitivo JSON. O relatório de implementadores `mc210-sd-interface-implementors.json` tinha sido gerado, mas o padrão de upload `output/mc210-sd-engine-*` excluía-o. Esta falha impedia a inspecção do resultado essencial.

**Resultado efectivo da run 12**
- 17 DEX; 819 073 métodos com bytecode; 1 367 métodos SD; 289 callsites SDK/callback; 116 métodos callback no índice.
- BFS: 502 métodos visitados e 502 enfileirados; profundidade configurada 8; fila esgotada; 55 caminhos para serviços/runtime partilhados; 19 chamadas internas SD não resolvidas.
- A fila esgotada não significa dispatch completo: as chamadas para `Lpc1/j0;`, `Lpc1/w;` e `Lnc1/a;` ainda aparecem entre as 19 não resolvidas. O gate `any(implementor_report.values())` era demasiado fraco: bastava encontrar um implementador para uma interface qualquer, não exigia cobertura efectiva de cada interface.
- Por isso, apesar do job success, **a run 51444113342 não valida a resolução das três interfaces nem deve ser considerada auditoria transitiva funcional completa**. O artefacto continua útil para referências e caminhos estáticos efectivamente observados.

**Correcção aplicada**
- Workflow corrigido no commit `5d91a0ae3ca638acdb2f00c9cc1e3a4408b6e5bd`; conteúdo SHA `449d8fe83e70653acb040a516566271b15cb246a`.
- O dispatch SD agora procura a implementação efectiva também na cadeia de superclasses, evitando perder métodos herdados.
- A validação exige pelo menos uma implementação efectiva para **cada** interface `Lpc1/j0;`, `Lpc1/w;` e `Lnc1/a;`; não basta uma correspondência agregada.
- O relatório de implementadores e um resumo de validação passam a ser incluídos explicitamente no artefacto. O upload agora inclui `mc210-sd-interface-implementors.json` e `mc210-sd-dispatch-validation.json`.
- O commit desencadeou uma nova execução automática. Aguardar o run correspondente ao SHA exacto `5d91a0ae3ca638acdb2f00c9cc1e3a4408b6e5bd`; validar os três contratos, métodos herdados, chamadas não resolvidas e esgotamento da fila antes de aceitar o resultado.

**Estado do projecto**
- Nenhuma alteração à MC210 Alert, nenhuma APK nova e nenhum teste no Pixel nesta etapa.
- Fallback Accessibility 0.11.11 permanece intacto e comprovado end-to-end.
- A exportação remota SD da MC210 continua confirmada pelo utilizador; a incógnita é a integração autónoma do motor SD na nossa app, incluindo runtime de conta, contexto, sessão e transporte.
- Este registo foi acrescentado ao único documento-mestre `docs/PROJECT_STATUS_2026-12-17.md`.


**Execução da correcção (actualização operacional, 23-12-2026)**
- O commit `5d91a0ae3ca638acdb2f00c9cc1e3a4408b6e5bd` desencadeou a run `51446572015`, run number 13, job `158977120175`.
- Estado da última consulta: `in_progress`; setup concluído, checkout em execução, verificação do APKM, análise DEX e upload pendentes.
- Não existe ainda resultado nem artefacto desta versão. A run só será aceite depois de confirmar o SHA, os três relatórios JSON, cobertura efectiva das três interfaces, queue exhaustion e análise das chamadas SD não resolvidas.


### 13.45.53 — run 51446572015 falhou no gate de implementadores; causa provável identificada e correcção aplicada (23-12-2026)

- Run `51446572015`, job `158977120175`: completed/failure. Checkout e validação/extracção dos 17 DEX passaram; falhou apenas o passo de análise DEX; upload foi skipped.
- Erro: `SD dispatch validation failed: no effective concrete implementation for: Lnc1/a;, Lpc1/j0;, Lpc1/w;`.
- Diagnóstico do código: o extractor só acrescentava métodos a `methods` depois de obter `CodeItem`; métodos abstractos de interfaces não têm bytecode e eram descartados. O relatório calculava `iface_sigs` a partir desse índice de métodos executáveis, logo podia obter zero assinaturas para as próprias interfaces. Esta é uma causa concreta e provável do gate falhar, não evidência de ausência de implementadores.
- A hierarquia DEX é lida por `get_superclassname()` e `get_interfaces()`; ainda falta validar os resultados reais por classe. Não assumir que esta foi a única causa.
- Correcção aplicada no workflow no commit `436d4e7aad15bc2c03cbaabacf881c6f4c4f99f7`, conteúdo SHA `19489a58cc0a4f2fe9e98c6e0e31963955c1df3f`:
  - criar índice separado `declared_method_sigs` com todas as assinaturas declaradas, incluindo métodos abstractos sem bytecode;
  - usar esse índice para obter os contratos de cada interface, mantendo o índice executável para dispatch;
  - gerar o resumo JSON antes do gate, com número de assinaturas declaradas, subtipos, implementadores, métodos efectivos e interfaces em falta;
  - executar `upload-artifact` com `if: always()`, para conservar diagnósticos mesmo quando a análise falha.
- Nova run automática associada ao commit `436d4e7...` ainda por consultar. O resultado só será aceite se o relatório demonstrar hierarquia real, assinaturas e implementações concretas, e a BFS terminar sem truncagem.
- Nenhuma alteração à aplicação ou APK; fallback 0.11.11 preservado. Exportação remota SD continua confirmada pelo utilizador.


### 13.45.54 — run 51447842641: interfaces SD resolvidas; normalização dos descritores ainda incompleta (23-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-engine-media-sdk-dependency-audit.yml`, commit analisado `436d4e7aad15bc2c03cbaabacf881c6f4c4f99f7`.- Run `51447842641`, job `158981436473`: completed/success.
- Artefacto `17711178078`, ZIP SHA-256 `5413a26c659ac2837b3b965ae266a72d00574f3155a8a81a49d2aa50af692aeb`; checksum local coincide com o digest publicado.
- Artefacto contém cinco ficheiros, incluindo `mc210-sd-interface-implementors.json` e `mc210-sd-dispatch-validation.json`. Foram inspeccionados os JSON e o grafo.
**Resultado de dispatch**
- 17 DEX; 819 073 métodos com bytecode; 1 367 métodos SD; 289 callsites Media SDK/callback; 116 métodos callback no índice.
- As três interfaces SD têm contratos e implementadores concretos:
  - `Lnc1/a;`: 1 assinatura declarada, 4 classes subtype/implementadoras, 4 métodos efectivos.  - `Lpc1/j0;`: 8 assinaturas declaradas, 1 classe implementadora (`Lpc1/g0;`), 8 métodos efectivos.
  - `Lpc1/w;`: 4 assinaturas declaradas, 2 classes implementadoras (`Lpc1/f0;` e `Lpc1/j;`), 8 métodos efectivos.
- BFS: 502 métodos visitados/enfileirados, profundidade configurada 8, fila esgotada, 55 caminhos para serviços/runtime partilhados e zero caminhos truncados.
- Portanto, o gate das três interfaces está agora satisfeito. Isto valida a descoberta de implementadores e o dispatch destas interfaces, mas não prova por si só completude de todas as chamadas internas.
**19 chamadas SD ainda não resolvidas — causa provável**
- O JSON de grafo lista 19 chamadas internas não resolvidas. Incluem chamadas directas a construtores/métodos SD, por exemplo `Lpc1/i0;.<init>`, `Lwn/s.E`, `Lnc1/b.g`, `Lwc1/b.<init>`, além de chamadas às interfaces já analisadas.
- Ao comparar o parser com os índices, detectou-se uma inconsistência: os descritores lidos de instruções são normalizados removendo espaços, mas `m.get_descriptor()` era guardado sem a mesma normalização em `method_by_sig` e `declared_method_sigs`. O próprio relatório de implementadores mostra descritores com espaços (por exemplo `(Ljava/lang/String; I)V`), enquanto as referências do callsite são normalizadas (`(Ljava/lang/String;I)V`). Isto explica plausivelmente as falhas de correspondência, mas ainda carece de confirmação numa nova run.- Não interpretar as 19 chamadas como ausência real de implementações. Também não as ignorar.

**Correcção aplicada**
- Workflow alterado para normalizar `m.get_descriptor()` com `re.sub(r"\\s+","",...)` tanto no índice de declarações como no registo dos métodos executáveis.- Commit inicial da normalização: `208f48c956808d5a5ab094133e050ab62f993d7f`; continha uma regex duplamente escapada e, por isso, não deve ser usado como versão válida.
- Regex corrigida no commit `60c5b2d6ae90fbe2cc485bf9f174f0be3b46cf0d`; verificação do ficheiro confirmou `re.sub(r"\s+","",...)` nos dois pontos.
- Para garantir uma nova execução da versão corrigida, foi criado commit adicional `0838dd5a3fe7ccd8c8c9b6adaf9665fedd751edd` no próprio workflow, com comentário explicativo. A run 15 `51451298557` está associada ao commit anterior `208f48c...` e deve ser considerada inválida para testar a regex corrigida.
- Aguardar a run desencadeada pelo commit `0838dd5...`; validar o SHA do checkout, o artefacto, as chamadas não resolvidas e a resolução efectiva de overloads.
**Estado do projecto**
- Nenhuma alteração à MC210 Alert, nenhuma APK nova e nenhum teste no Pixel.
- Fallback Accessibility 0.11.11 permanece intacto e comprovado end-to-end.- A exportação remota SD da MC210 continua confirmada pelo utilizador; a incógnita é a integração autónoma do motor SD na nossa app, incluindo runtime de conta, contexto, sessão e transporte.
- Esta secção integra o único documento-mestre `docs/PROJECT_STATUS_2026-12-17.md`.

### 13.45.55 — run 51451372229: grafo SD fechado após normalização de descritores (23-12-2026)

- Workflow `.github/workflows/mc210-sd-engine-media-sdk-dependency-audit.yml`, commit analisado `0838dd5a3fe7ccd8c8c9b6adaf9665fedd751edd`.
- Run `51451372229`, job `158993386838`: completed/success; checkout, validação do APKM, análise DEX e upload concluídos.- APKM oficial verificado por SHA-256 `fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2`.
- Artefacto `17713376566`, ZIP SHA-256 `767fb0a061082077672edc24f106e09b37fcb4421fc144476e153499b6686fea`; checksum local coincide com o digest publicado. Cinco ficheiros presentes.
- A versão corrigida normaliza descritores de métodos tanto na declaração como no índice executável. O resultado confirmou a causa da falha anterior.
**Resultado conclusivo da travessia estática**
- 17 DEX; 819 073 métodos com bytecode; 1 367 métodos SD; 289 callsites SDK/callback; 116 métodos callback contabilizados.
- Implementadores concretos das interfaces:
  - `Lnc1/a;`: 4 implementadores, 4 métodos efectivos.  - `Lpc1/j0;`: 1 implementador (`Lpc1/g0;`), 8 métodos efectivos.
  - `Lpc1/w;`: 2 implementadores (`Lpc1/f0;`, `Lpc1/j;`), 8 métodos efectivos.
- BFS desde `Lwn/s;` e `Lpc1/g0;`: 1 087 métodos visitados/enfileirados, profundidade configurada 8, fila esgotada, 73 caminhos para serviços/runtime partilhados, zero caminhos truncados.
- **Zero chamadas internas SD por resolver; zero interfaces em falta.**- A auditoria anterior 51447842641 tinha 19 chamadas por resolver; a normalização resolveu-as todas. O problema era de correspondência dos descritores DEX, não ausência de implementações.
- O resultado é a auditoria estática transitiva mais completa até agora para as raízes escolhidas. Não equivale a prova de execução runtime nem a prova de que o SDK é legalmente redistribuível.

**Implicações técnicas**- O motor SD e a pipeline Media SDK não mostram chamadas directas a `TPMediaKit`, `MediaCallBack` ou `l90.d` nos métodos percorridos; mantém-se a decisão de não transplantar automaticamente o bootstrap Media SDK.
- O grafo continua a alcançar dependências globais necessárias: `TPIoTClientManager.T1(deviceId)`, `TPCameraDeviceContext`, `fx0/a.h()`, `ALCameraDevice`, `CameraComponent`, `WifiCameraParam`, repositórios de playback/câmara, `IoTRemoteSession` e a camada de transporte.
- A camada de exportação depende de contexto real de câmara, identidade/modelo/canal e configuração de transporte. Não basta construir manualmente `WifiCameraParam` ou chamar isoladamente `Lpc1/g0`.
- A travessia está limitada a profundidade 8 e às raízes escolhidas, embora a fila tenha sido esgotada; não inclui todos os caminhos de arranque da app nem prova de todos os dispatches dinâmicos possíveis.- Nenhuma alteração à aplicação ou APK; fallback Accessibility 0.11.11 permanece intacto.

**Próxima fase aprovada**
- Passar da auditoria geral do motor para uma auditoria focada no bootstrap mínimo do runtime SD: AccountV2/LoginV2Result → `TCAccountBean` → `TCAccountContext` → `TPAppCloudContext`/contentor IoT → `TPIoTClientManager` → `TPCameraDeviceContext`/ `ALCameraDevice`/ `CameraComponent`/ `WifiCameraParam`.- Identificar métodos oficiais concretos, campos obrigatórios, inicializadores, dependências e limites de cada transição; distinguir código reutilizável de serviços que exigem estado oficial.
- Não instanciar nem executar código MERCUSYS via classloader, não usar `CONTEXT_IGNORE_SECURITY`, não ler cache privada, não fabricar bean/contextos.
- Depois desta auditoria, desenhar PoC isolada em branch separada: carregar sessão obtida pelo login já validado, obter contexto válido da MC210 e efectuar um único pedido SD seleccionado manualmente, sem UI MERCUSYS, sem alterar fallback.


### 13.45.56 — follow-up: focused runtime bootstrap audits launched (23-12-2026)

- Após o fecho do grafo SD, foi reactivada a auditoria `.github/workflows/mc210-sd-runtime-minimal-sequence-audit.yml` para reconstruir a sequência de inicialização e população de dispositivos. Commit `79dd06b5b3d47d31e9761cb49c6069160a3b55b3`; run `51453750559`, estado `queued` na última consulta. Ainda sem resultado.
- Foi também actualizado `.github/workflows/mc210-sd-thing-runtime-auth-wiring-audit.yml` para voltar a extrair, numa só auditoria, o wiring Thing API, AccountContext, provider HTTP/auth, construção de `TCAccountBean`, `CloudEnvironmentInitTask` e `TPIoTClientManager`. Commit `6049914010db96f117b63dffacd9c94743df0ad3`. A API de Actions ainda não apresentou uma run correspondente na última consulta; não presumir que tenha arrancado.
- Ambas são auditorias estáticas do APKM oficial 2.4.931, sem executar código MERCUSYS nem aceder à conta real.
- Próximo critério: identificar a sequência mínima suportada de criação do contexto de conta e dispositivo, com separação explícita entre os dados que o nosso login AccountV2 já fornece e os serviços/estado oficial ainda em falta. Não iniciar PoC runtime até essa sequência estar fundamentada em métodos concretos e campos obrigatórios.


### 13.45.57 — runtime bootstrap audits concluídas; sequência de conta e runtime IoT clarificada (23-12-2026)

**Execução e integridade dos artefactos**
- Auditoria .github/workflows/mc210-sd-runtime-minimal-sequence-audit.yml: run 51453750559, job 159001483970, completed/success; commit analisado 79dd06b5b3d47d31e9761cb49c6069160a3b55b3.
- Artefacto 17714300840, mc210-sd-minimal-runtime-sequence-audit, ZIP SHA-256 cdc318195a2783273e89c17667ee20759877b85766ae95a6e43f28676506fbc0. Checksum local coincide com o digest publicado. Cinco ficheiros: relatório TXT, callers JSON, classes-alvo JSON, métodos-alvo JSON e referências de startup registry.
- Auditoria .github/workflows/mc210-sd-thing-runtime-auth-wiring-audit.yml: run 51453762661, job 159001521135, completed/success; commit analisado 6049914010db96f117b63dffacd9c94743df0ad3.
- Artefacto 17714191287, mc210-sd-thing-runtime-auth-wiring-audit, ZIP SHA-256 04b09ed9c854f7ae28b9467f01b4ff913db6a971f7134ef2f440cc016f789cd4. Checksum local coincide com o digest publicado. O ZIP contém o relatório de fontes descompiladas, com 41 158 925 caracteres de texto.
- Ambos os workflows validaram e extraíram o APKM oficial; análise estática apenas, sem executar código MERCUSYS nem aceder à conta real.

**Sequência de inicialização efectivamente observada**
1. O caminho de arranque observado em vq1/a$a.d() obtém o contexto cloud corrente através de fx0/a.h(), extrai o TCAccountBean do TCAccountContext e resolve TPHomeLoadingManager no contentor DI; chama depois TPHomeLoadingManager.D(bean, connectivityStatus, ...).
2. CloudEnvironmentInitTask.run() constrói lt.a (CloudEnvironmentParams), copia para esse objecto os parâmetros do lt.b (TCAccountContext), configura pinning/serviços cloud e chama fx0/a.o(context, cloudParams, appServerUrl, IoTWebServiceIdParams). Em seguida resolve TPIoTClientManager no contentor global.
3. O construtor de lt.b recebe um TCAccountBean e um lt.a; configura o provider HTTP interno com bean.getToken(), completa appServerUrl se necessário e instala o mapa de app servers. O contexto não é equivalente a guardar apenas uma string de token.
4. TPHomeLoadingManager resolve, a partir do mesmo contexto, TCAccountRepository e TPIoTClientManager. A chamada observada recebe o bean e parâmetros de conectividade; não é uma simples instanciação isolada do manager.
5. TPIoTClientManager.w4() restaura cache local por cloud username e reconstrói dispositivos/câmaras e respectivos contextos. Se o cloud username estiver vazio, sai sem restaurar. TPIoTClientManager.l4() percorre os dispositivos já existentes, cria MediaDevice a partir de ALCameraDevice e chama MediaDeviceAPI.loadDeviceIntoSDK(). Logo, l4() não cria a lista de dispositivos; pressupõe que o mapa já esteja povoado.
6. O contexto de câmara TPCameraDeviceContext contém o TCAccountContext e um ALCameraDevice; os getters Thing URL/name/model/gateway delegam no dispositivo. Um contexto criado com bean/contexto mas sem dispositivo real não basta para o motor SD.

**Thing API e capacidades da câmara**
- ThingCloudRepository.C1(url, thingName) delega em ThingApi.getThingComponent(url, thingName); o endpoint fornece ThingComponentResult.
- O caminho da câmara converte a lista component_list em ComponentBean(id, verCode) e cria CameraComponent, posteriormente instalado em ALCameraDevice.
- Isto confirma a origem cloud oficial das capacidades da câmara e que o componente tem de ser obtido a partir de Thing URL/name válidos. O catálogo REST AccountV2 que já validámos (MER.IPCAMERA, MC210, alias Hall, região eu-west-1) não foi demonstrado como fonte directa de todos estes campos.
- A auditoria identifica APIs e métodos, mas não prova que o resultado AccountV2 usado pela MC210 Alert possa ser convertido directamente num ThingDevice/ALCameraDevice com todos os campos exigidos, nem que a sessão AccountV2 já validada seja aceite sem adaptação pelo provider Thing/IoT.

**O que fica estabelecido e o que continua em aberto**
- Está agora demonstrado estaticamente o esqueleto: TCAccountBean → TCAccountContext → configuração cloud/DI fx0/a → TPIoTClientManager → restauração/sincronização de dispositivos → ALCameraDevice + TPCameraDeviceContext + CameraComponent → WifiCameraParam/motor SD.
- A auditoria anterior identificou TCAccountRepository.b1(String,String,LoginV2Result) como conversor oficial de LoginV2Result para TCAccountBean, com setters para token, refresh token, cloud username, accountId, email, password, appServerUrl/appServerUrlV2, countryCode, nickname, avatar, regTime e accountStatus. Este método pertence a com.tplink.libtpnetwork.TPCloudNetwork.repository.TCAccountRepository; não confundir com com.tplink.libcloud.repository.TCAccountRepository que o runtime IoT também resolve.
- Não está provado que a resposta JSON do login AccountV2 da MC210 Alert seja estruturalmente equivalente a LoginV2Result, nem que chamar esse conversor privado sem o fluxo oficial de repositório/contexto/persistência seja seguro ou suficiente.
- Também não está fechado o percurso de população do mapa de dispositivos a partir do catálogo cloud para esta MC210. A restauração local w4() usa cache privada oficial, que não vamos ler directamente; o caminho cloud de refresh/sync e o DTO que produz ALCameraDevice ainda precisam de ser mapeados para a nossa fonte AccountV2.
- A chamada de TPHomeLoadingManager recebe um ConnectivityStatus; há ramos de comportamento que consultam Wi-Fi. Não concluir que o motor SD exija a mesma LAN: a exportação remota SD da MC210 já foi testada e confirmada pelo utilizador. A questão é como criar o contexto e a sessão IoT autónomos sem depender da UI MERCUSYS.
- Nenhuma alteração à aplicação, APK ou teste no Pixel nesta etapa. Fallback Accessibility 0.11.11 permanece intacto.

**Próxima auditoria técnica**
- Seguir os callsites concretos de TPHomeLoadingManager.D/K e os caminhos cloud de TPIoTClientManager.d4/f4/X3, incluindo o DTO de câmara recebido e a conversão para ALCameraDevice.
- Identificar onde a app regista o provider de conta em b81.a, como recupera TCAccountBean e de que forma LoginV2Result é criado/persistido no fluxo real.
- Comparar campo a campo a resposta do login AccountV2 já observada com LoginV2Result, sem expor credenciais, tokens ou identificadores privados.
- Só depois decidir se é viável um adaptador autónomo mínimo para contexto de conta/dispositivo; não invocar métodos privados via classloader, não usar CONTEXT_IGNORE_SECURITY, não ler cache privada e não fabricar objectos SDK.


**Adenda à auditoria do provider de conta e bootstrap MERCUSYS (23-12-2026)**
- A inspecção do código descompilado de b81.a confirma que TPAppCloudContext mantém um provider InterfaceC0047a. O método estático l(InterfaceC0047a) regista esse provider; se existir TCAccountBean persistido, constrói/recupera TCAccountContext através de d(bean). Caso contrário cria um contexto base e um contexto associado ao bean devolvido por InterfaceC0047a.c().
- b81.a.d(bean) só consegue construir o contexto de conta se o provider já estiver registado; se não estiver, o construtor interno a(bean) lança NullPointerException com a mensagem mAppCloudContextProvider must be inited. Isto torna o provider um requisito explícito, não um detalhe opcional.
- O AppContext MERCUSYS chama vq1.a.g(application, b81.a.i(), WelcomeActivity.class) durante onCreate. A implementação vq1.a$a.j(...) assegura a criação do objecto l90.d e chama l90.d.l(application, tcAccountContext); não é, por si só, a chamada b81.a.l(provider).
- O mesmo vq1.a$a expõe métodos que resolvem TPIoTClientManager através de fx0.a.h(), incluindo a descoberta TDP V3. Isso confirma a ponte de runtime global, mas a descoberta TDP não deve ser confundida com a sincronização cloud da MC210.
- A auditoria de fontes não localizou um callsite inequívoco de b81.a.l(InterfaceC0047a) nem uma implementação concreta inequívoca do provider no caminho MERCUSYS analisado. Isto não prova que não exista: pode ser injectado por módulo/reflectividade ou por outro componente não capturado. A sua origem permanece um ponto de investigação obrigatório.
- O bootstrap l90.d é chamado pelo caminho de arranque MERCUSYS, mas o motor SD não tinha referências directas a TPMediaKit/MediaCallBack na auditoria transitiva. Não transplantar automaticamente l90.d nem a pipeline Media SDK de arranque; primeiro separar as responsabilidades e provar quais são realmente necessárias ao pedido SD.
- O código de TPHomeLoadingManager.D/K e TPIoTClientManager.X3 mostra que o refresh da lista de câmaras usa tipos enumerados TAPO_CAMERA, TAPO_DOORBELL, KASA_CAMERA, MER_DOORBELL e MER_CAMERA e parâmetros de conectividade. A nossa enumeração REST MER.IPCAMERA é diferente; não assumir equivalência directa entre enums REST e SDK. O caminho cloud de refresh ainda precisa de revelar a resposta e a conversão exacta para ALCameraDevice.
- Próximo passo refinado: auditoria DEX de todos os callsites de b81.a.l, b81.a.d, vq1.a.g/j, TCAccountRepository.b1 e das classes que constroem InterfaceC0047a; em paralelo, mapear a resposta cloud que alimenta d4/f4/X3 e a conversão para ALCameraDevice. Nenhuma alteração à app/APK nem execução de código MERCUSYS.


### 13.45.58 — auditoria focada de provider e sincronização cloud iniciada (23-12-2026)
- Criado workflow .github/workflows/mc210-account-provider-and-camera-sync-audit.yml, commit 9c4b48a2ccabd8d75663f7f58a37bc0af869a86d.
- A auditoria indexa os 17 DEX e procura callsites directos para b81.a.l/d/i, vq1.a.g e vq1.a$a.j/q, TCAccountRepository.b1, e métodos cloud de TPIoTClientManager (d4/f4/e4/X3/Q2/U4/w4/T4/V3). Identifica também classes que implementam b81.a.InterfaceC0047a e extrai as assinaturas dos métodos/classes relevantes.
- Run automática 51458991957, workflow run number a confirmar, estado queued na última consulta. Ainda sem resultados nem artefacto. Não assumir que os callsites ou implementadores foram encontrados até inspeccionar o JSON e os logs.
- Objectivo: resolver a origem concreta do provider InterfaceC0047a e determinar se o caminho cloud de refresh constrói ALCameraDevice a partir de dados Thing que possamos obter através da sessão AccountV2 validada, sem recorrer à cache privada oficial.
- Nenhuma alteração à aplicação/APK nem teste no Pixel. Fallback Accessibility 0.11.11 preservado.


### 13.45.59 — análise da run 51458991957: falso negativo na detecção do provider e correcção do descritor DEX (23-12-2026)

**Execução, commit e integridade**
- Workflow: `.github/workflows/mc210-account-provider-and-camera-sync-audit.yml`.
- Run `51458991957`, job `159019232346`: `completed/success`; todos os passos, incluindo verificação do APKM, análise DEX e upload do artefacto, concluídos.
- Commit analisado: `9c4b48a2ccabd8d75663f7f58a37bc0af869a86d`.
- APKM oficial 2.4.931 verificado pelo SHA-256 esperado `fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2`; foram extraídos 17 DEX.
- Artefacto `mc210-account-provider-camera-sync-audit`, ID `17715489387`, tamanho 147 673 bytes; SHA-256 do ZIP `29dcd5213ff0537a15e4596de0d58732a09803905d47e70b39d94be19dfb7081`. O checksum foi recalculado localmente e coincide com o digest publicado pelo GitHub.
- Conteúdo do ZIP: `account-provider-camera-sync.json` (1 286 130 bytes) e `account-provider-camera-sync.txt` (632 767 bytes). Ambos foram extraídos e inspeccionados.
- A auditoria é estática DEX. Não executou código MERCUSYS, não acedeu à conta e não testou o runtime no Pixel.

**Resultados quantitativos observados**
- 17 DEX analisados.
- 185 métodos chamadores continham referências aos alvos seleccionados.
- Contagens de referências relevantes: `b81/a.l` 1; `b81/a.d` 3; `b81/a.i` 162; `b81/a.a` 1; `vq1/a.g` 1; `vq1/a$a.j` 1; `vq1/a$a.q` 16; `TCAccountRepository.b1` 1.
- Em `TPIoTClientManager`: `d4` 3, `f4` 1, `e4` 9, `X3` 1, `Q2` 22, `U4` 6, `w4` 2, `T4` 12 e `V3` 1.
- O relatório inicial declarou zero implementadores do provider. **Esse resultado é inválido por erro no próprio filtro da auditoria; não é evidência de ausência de implementação.**

**Erro metodológico identificado — nome DEX da interface**
- O workflow procurava a interface `Lb81/a$InterfaceC0047a;`.
- A classe `Lb81/a;` encontrada no DEX declara, no entanto, o campo `c` com tipo `Lb81/a$a;` e o método `l(Lb81/a$a;)V`. O tipo binário efectivo da interface/provider é, portanto, `Lb81/a$a;`, não o nome simbólico usado no filtro do workflow.
- O relatório de classes confirmou também que `b81/a` tem os campos estáticos/de instância relevantes: singleton `f`, mapa `a`, contextos `b/d/e` e referência de provider `c).
- Como a pesquisa de implementadores comparava igualdade exacta com o descritor errado, o resultado `provider_interface_implementors=0` é um falso negativo provocado pelo extractor.
- Não se deve concluir que a implementação não existe. É necessário repetir a pesquisa com o descritor DEX correcto e incluir a própria interface no inventário para recolher as assinaturas abstractas e os seus métodos.

**O que o bytecode confirma sobre o registo do provider**
- `b81/a.l(Lb81/a$a;)V` guarda o objecto recebido no campo `c`.
- Em seguida lê `TCAccountBean` persistido através de `SP.L()`.
- Se já existir bean, chama `b81/a.d(bean)`, que delega no singleton e no método interno de criação de contexto.
- Se não existir bean, cria dois `TCAccountContext` (`lt.b`): um com bean vazio e parâmetros de ambiente devolvidos por `provider.b()`, e outro com o bean devolvido por `provider.c()` e os mesmos parâmetros de ambiente.
- Isto confirma que o provider não é um mero callback opcional: fornece parâmetros de ambiente e o bean inicial quando ainda não há conta persistida. O caminho de recuperação de conta persistida continua a depender do provider já registado para criar o contexto.
- `vq1/a.g(Application,lt.b,Class)` delega em `vq1/a$a.j(...)`. Esta chamada não é, por si só, a chamada de registo `b81/a.l(provider)`; não confundir o bootstrap de media com o registo do provider cloud.

**Sincronização de câmaras — descoberta adicional**
- `TPIoTClientManager.X3(...)` constrói explicitamente uma lista de tipos SDK: `TAPO_CAMERA`, `TAPO_DOORBELL`, `KASA_CAMERA`, `MER_DOORBELL` e `MER_CAMERA`.
- Cria `DeviceListRefreshOptions` com essa lista e escolhe `e4(...)` ou `d4(...)) segundo o resultado de `c3()`. A análise do método confirma assim o selector de famílias de dispositivo usado pelo caminho de refresh de câmaras.
- Esta enumeração SDK não é a mesma string REST `MER.IPCAMERA` que devolveu a MC210 no catálogo AccountV2. Não assumir equivalência sem mapear a transformação do DTO e do enum.
- Os métodos chamadores observados mostram ainda reconciliação entre listas cloud/Thing e o mapa interno: caminhos de `TPIoTClientManager` percorrem `TCDeviceBean` ou `ThingDevice`, consultam o mapa por identificador normalizado, actualizam dispositivos existentes ou constroem `BaseALIoTDevice`, e chamam `T4(device)` para preparar contexto. Isto é consistente com o grafo de runtime anterior, mas a auditoria actual não fecha, sozinha, a resposta HTTP nem todos os campos necessários para a MC210.

**Correcção aplicada e nova execução**
- Foi corrigido o workflow no commit `f198fc330929fd546daa4f156f142298919a391b`: filtro de implementadores passa a usar `Lb81/a$a;` e o inventário de classes inclui explicitamente essa interface.
- A alteração desencadeia uma nova run automática. O resultado deve ser validado pelo SHA do commit analisado, pelos implementadores concretos encontrados e pelas assinaturas da interface; não basta a conclusão `success` do job.
- A nova auditoria deverá também esclarecer se o provider concreto é uma classe normal, classe anónima/lambda, factory de DI ou componente externo. Se continuar sem implementadores, verificar primeiro se a lista de interfaces da classe é recolhida correctamente e se existem implementações por proxy/reflexão/serviço gerado.

**Decisão técnica e estado**
- A run `51458991957` é válida para os callsites e assinaturas observados, mas inválida para a conclusão sobre o número de implementadores do provider.
- A presença de `b81/a.l(provider)`, a leitura do bean persistido e a construção dos dois contextos `lt.b` são evidência estática relevante.
- Ainda não temos o provider concreto nem uma via demonstrada de inicialização do contexto IoT independente. Não fabricar `TCAccountBean`, `TCAccountContext`, provider, `ThingDevice`, `ALCameraDevice`, capacidades ou `WifiCameraParam`.
- Nenhuma alteração à aplicação MC210 Alert, nenhuma APK nova e nenhum teste no Pixel. O fallback Accessibility 0.11.11 mantém-se intacto e comprovado end-to-end.
- A exportação remota SD da MC210 continua confirmada pelo utilizador; a incógnita é a integração autónoma do motor SD na MC210 Alert.

**Retoma na próxima conversa**
1. Consultar a run automática desencadeada pelo commit acima e confirmar o SHA do checkout.
2. Inspeccionar artefacto JSON/TXT e validar `Lb81/a$a;` (assinaturas, classes que o implementam, chamadas a `b81/a.l` e origem concreta do provider).
3. Seguir `TCAccountRepository.b1(LoginV2Result)` até ao bean/contexto, mas não assumir equivalência do JSON AccountV2 independente.
4. Capturar os corpos DEX de `TPIoTClientManager.d4/e4/f4`, `TPHomeLoadingManager`, repositórios Thing e os DTOs recebidos, para fechar a cadeia cloud → `ThingDevice/TCDeviceBean` → `ALCameraDevice` → `TPCameraDeviceContext` → `WifiCameraParam`.
5. Só depois desenhar uma PoC isolada e reversível do pedido SD. Não tocar no fallback nem produzir APK antes de existir uma sequência fundamentada.



### 13.45.60 — execução da auditoria corrigida do provider (23-12-2026)
- A correcção do descritor DEX foi commitada no workflow em `f198fc330929fd546daa4f156f142298919a391b`.
- A alteração desencadeou a run automática `51466672476`, workflow run #2, workflow “MC210 account provider and camera cloud-sync audit”.
- Estado inicial confirmado pela API GitHub: `queued`; ainda sem job executado, artefacto ou resultado. Não usar como evidência até terminar.- O ficheiro-mestre foi actualizado no commit `462fb10c7374c23492d47ca4ddfad502b9ce801e`; esta adenda regista a identificação da nova run para retoma exacta.

### 13.45.61 — run 51466672476: provider concreto MERCUSYS identificado (23-12-2026)

**Execução e integridade**
- Workflow: `.github/workflows/mc210-account-provider-and-camera-sync-audit.yml`.
- Run `51466672476`, job `159045228399`: completed/success; checkout, validação/extracção APKM, análise DEX e upload concluídos.
- Commit analisado: `f198fc330929fd546daa4f156f142298919a391b`, contendo o filtro corrigido para `Lb81/a$a;`.
- APKM oficial 2.4.931 validado pelo SHA-256 `fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2`; 17 DEX.
- Artefacto `mc210-account-provider-camera-sync-audit`, ID `17718514654`, 147 955 bytes; ZIP SHA-256 `1dce751d8d58f699cb5aae6a647d32cde1237f06a5ad726e866976c0b11d980d`. Checksum local coincide com o digest publicado.
- ZIP contém JSON (1 289 868 bytes) e TXT (632 767 bytes); ambos inspeccionados.
- Análise estática DEX, sem executar código MERCUSYS, sem sessão real e sem teste no Pixel.

**Resultado corrigido do provider**
- 17 DEX, 185 métodos chamadores e 7 classes-alvo no inventário.
- `provider_interface_implementors=1`.
- Única classe concreta encontrada: `Lcom/tplink/mercusys/component/core/lifecycle/k0;`, no `split-0-classes4.dex`.
- Nome Java: `com.tplink.mercusys.component.core.lifecycle.k0`.
- Implementa directamente `Lb81/a$a;`, a interface efectiva que a classe singleton `b81/a` recebe em `b81/a.l(Lb81/a$a;)V`.
- O relatório apresenta os métodos abstractos da interface: `a()S`, `b()Llt/a;`, `c()Lcom/tplink/cloud/context/TCAccountBean;`, `d()Lcom/tplink/libtpnetwork/TPEnum/EnumMsgSubscribeType;`, `e()Ljava/util/List;` e `f()Ljava/util/List;`.
- A classe `k0` implementa todos estes métodos. O método `b()` fornece `lt.a` (parâmetros de ambiente cloud); `c()` fornece `TCAccountBean`. Os restantes métodos fornecem versão/tipo de subscrição/listas de componentes/serviços segundo os contratos da interface. Não assumir ainda o conteúdo exacto de cada valor sem análise dos corpos e respectivos campos.

**Ponto de registo e inicialização**
- O método `k0.u(Context)` contém a chamada `b81/a.l(provider)`.
- Antes do registo, `k0.u` constrói `lt.a` e preenche parâmetros através de métodos do próprio `k0`, utilitários de contexto, `SP.O(Context)`, propriedades de terminal e métodos de `vq1/a$a`.
- A sequência observada termina com `vq1/a$a.k(lt.a)` e, em seguida, `b81/a.l(k0)`.
- Isto identifica o provider e o ponto de registo, mas ainda não identifica com segurança o callsite que invoca `k0.u(Context)` nem o momento exacto relativamente a `Application.attachBaseContext/onCreate`, `CloudEnvironmentInitTask` e bootstrap DI.
- O método `b81/a.l(provider)` confirma que guarda a implementação no campo `c`, recupera o bean persistido via `SP.L()` e constrói contextos `lt.b` a partir do provider. Se não existir bean persistido, chama `provider.b()` e `provider.c()` para construir os dois contextos.

**Relação com login AccountV2**
- O repositório de conta observado é `com.tplink.libtpnetwork.TPCloudNetwork.repository.TCAccountRepository`; o método `p0(...)` chama `b1(username,password,LoginV2Result)` quando a resposta cloud é bem-sucedida.
- O método `b1` continua a ser o conversor oficial LoginV2Result → TCAccountBean já mapeado nas auditorias anteriores.
- A classe provider `k0` não é, por si só, o conversor de login. Ela fornece o contexto/configuração de ambiente e o bean inicial devolvido por `c()`; o repositório de login actualiza a conta através do seu fluxo próprio.
- A nossa sessão AccountV2 validada não deve ser injectada directamente no provider sem confirmar estrutura de LoginV2Result, campos obrigatórios, estado de refresh e persistência. A descoberta do provider remove uma incógnita importante, mas não prova compatibilidade da nossa sessão.

**Sincronização de câmaras — chamadas confirmadas**
- `TPIoTClientManager.X3(...)` cria opções de refresh com os tipos SDK `TAPO_CAMERA`, `TAPO_DOORBELL`, `KASA_CAMERA`, `MER_DOORBELL`, `MER_CAMERA`; consoante `c3()`, chama `e4(...)` ou `d4(...)`.
- O método `HomeMainViewModel.n.e(Long)` contém chamadas aos caminhos `e4(...)) e `d4(...)`, mostrando que o refresh da lista é accionado pelo fluxo da página Home e condicionado pelo estado/opções de refresh.
- Existem ainda callsites de `e4` em ViewModels de dispositivos, hub, relay e homebase. Não são, por si só, prova de que a sincronização cloud seja automaticamente executada no arranque sem o ciclo Home.
- A enumeração SDK continua distinta da enumeração REST `MER.IPCAMERA`; a conversão exacta para `ThingDevice`/`TCDeviceBean`/`ALCameraDevice` ainda precisa de ser fechada.

**Auditoria complementar lançada**
- Novo workflow: `.github/workflows/mc210-provider-lifecycle-wiring-audit.yml`.
- Commit inicial: `c568ecad29a792d58686283c7ddaf9d3039e2e16`.
- Correcção do descritor AppContext: `37f157151390d1f0444f837b5acec959ba681978`.
- Objectivo: mapear os callsites de `k0.u(Context)`, construtores da classe provider, métodos `b()/c()`, `b81/a.l`, `vq1/a$a.k), e as classes/callsites do ciclo de vida AppContext. O relatório limita-se a assinaturas e destinos de invocações, sem publicar corpos de código decompilado.
- A primeira pesquisa de runs para o commit inicial não encontrou execução. O commit correctivo foi feito; a run correspondente ainda tem de ser localizada/confirmada. Não assumir que o workflow já executou.
- O primeiro YAML usava um descritor incorrecto para AppContext; corrigido para `Lcom/tplink/mercusys/component/core/lifecycle/AppContext;`. Validar o caminho real pelo inventário do artefacto quando a run terminar.

**Conclusão e próximos passos**
- Provider oficial: IDENTIFICADO estaticamente (`com.tplink.mercusys.component.core.lifecycle.k0`).
- Interface efectiva: IDENTIFICADA (`b81/a$a`).
- Método de registo: IDENTIFICADO (`k0.u(Context) → b81/a.l(provider)`).
- Origem e sequência de chamada de `k0.u): AINDA POR FECHAR.
- Compatibilidade do nosso AccountV2 com `TCAccountBean`/provider oficial: NÃO PROVADA.
- Conversão de resposta AccountV2 para ThingDevice/ALCameraDevice e contexto: NÃO PROVADA.
- Runtime independente e exportação SD sem UI: NÃO IMPLEMENTADOS/NÃO TESTADOS.
- Não executar provider nem classes MERCUSYS por classloader, não usar `CONTEXT_IGNORE_SECURITY`, não ler cache privada, não fabricar beans/contextos/dispositivos.
- Nenhuma alteração à MC210 Alert ou APK. Fallback Accessibility 0.11.11 preservado e comprovado end-to-end.
- A exportação remota SD da MC210 permanece confirmada pelo utilizador.

**Retoma**
1. Localizar e validar a run do workflow `mc210-provider-lifecycle-wiring-audit.yml` após commit `37f157151390d1f0444f837b5acec959ba681978`.
2. Identificar callsite(s) de `k0.u(Context)`, construtores de `k0`, e se `u(Context)` é chamado pelo Application, startup task, DI ou outro lifecycle component.
3. Mapear campos e semântica de `k0.b()` e `k0.c()` sem expor credenciais/segredos.
4. Seguir o fluxo oficial `LoginV2Result → TCAccountRepository.b1 → persistência SP → TCAccountBean → TCAccountContext` e comparar estruturalmente com a resposta AccountV2 já validada.
5. Seguir `TPIoTClientManager.d4/e4/f4` até ao DTO de resposta e à construção de `BaseALIoTDevice/ALCameraDevice/TPCameraDeviceContext`; determinar a fonte cloud/Thing necessária para a MC210.
6. Só depois desenhar uma PoC isolada e reversível do pedido SD. Não alterar fallback nem produzir APK antes de haver sequência fundamentada.


### 13.45.62 — run de wiring do provider lançada (23-12-2026)
- Após corrigir o descritor de AppContext no workflow `.github/workflows/mc210-provider-lifecycle-wiring-audit.yml`, a API GitHub confirmou a run automática `51468611519`, workflow run #2.
- Commit analisado: `37f157151390d1f0444f837b5acec959ba681978`.
- Estado inicial: `queued`; ainda sem job, artefacto ou resultado. Esta é a run correcta para retomar a auditoria do ciclo de vida do provider.
- Ficheiro-mestre actualizado no commit `6ad43425a2ff4e534ad7b39dc4e83bc59f2680d1`; conteúdo blob `3d50911fe614975ad83f2aac1f016ba26ab9e5be`.


**Actualização de execução — 51468611519**
- Job `159051805595`: `in_progress`.
- Checkout em execução; validação/extracção dos DEX, análise de callsites e upload ainda pendentes.
- Não existem resultados parciais de análise. A próxima conversa deve consultar primeiro esta run/job antes de lançar auditorias duplicadas.


### 13.45.63 — auditoria do ciclo de vida do provider concluída (24-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-provider-lifecycle-wiring-audit.yml`.
- Run `51468611519`, job `159051805595`: `completed/success`; validação/extracção APKM, análise DEX e upload concluídos.
- Commit analisado: `37f157151390d1f0444f837b5acec959ba681978`.
- APKM oficial 2.4.931, 17 DEX; checksum de entrada validado contra `fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2`.
- Artefacto `mc210-provider-lifecycle-wiring-audit`, ID `17720570871`, ZIP SHA-256 `f44c80355bea4ce49005d6e54825eb0bfc8031f630fb41bbd6c916daf91f8404`; checksum local coincide.
- Relatório JSON/TXT inspeccionado. Auditoria estática DEX, sem execução MERCUSYS, pedidos cloud ou teste Pixel.
- Contagens: 17 DEX, 367 registos de classes lifecycle, 6 métodos chamadores; chamadas observadas: k0.<init> 2, k0.u 1, k0.b 2, k0.c 0, b81/a.l 1, vq1/a.g 1, vq1/a$a.k 1, AppContext.l 1.

**Sequência de arranque confirmada**
- Manifest/Android já identificava `AppContext` como Application; esta auditoria confirma no bytecode que `AppContext.onCreate()` chama `AppContext.l()`.
- `AppContext.l()` obtém a instância singleton `k0.s()`, chama `k0.u(Context)`, e mais tarde chama `k0.b()` e `AppContext.o(Context, lt.a)`; executa também `AppContext.i()`.
- `k0.u(Context)` constrói `lt.a` e configura parâmetros a partir de contexto, preferências/utilitários de terminal e métodos de `k0`; chama `vq1/a$a.k(lt.a)` e, imediatamente depois, `b81/a.l(k0)`.
- `b81/a.l(provider)` é portanto efectivamente chamado no caminho normal de `Application.onCreate`, através de `AppContext.l → k0.u`. O provider não depende de login manual nem de abrir Home para ser registado.
- Depois de `AppContext.l()` regressar, `AppContext.onCreate()` chama `b81/a.i()` e `vq1/a.g(Application, lt.b, Class)`. O callsite de `vq1/a.g` está assim depois do registo do provider.
- A auditoria identifica a ordem estática dos callsites, mas não prova execução efectiva no Pixel nem a conclusão assíncrona de tarefas internas.

**O que permanece por fechar**
- A auditoria regista chamadas para `vq1/a$a.k(lt.a)`, mas não extraiu o corpo do método de bootstrap `vq1/a$a.l(Application)`; não atribuir-lhe semântica sem nova extracção.
- O método `vq1/a.g(Application,lt.b,Class)` delega em `vq1/a$a.j(...)`; a sua ligação exacta ao bootstrap de ambiente/media e aos componentes necessários ao SD ainda requer leitura dos corpos.
- `k0.c()` não tem callsites directos no conjunto de invocações pesquisado (zero); isso não significa que devolva null. O método implementa o contrato do provider e pode ser chamado indirectamente por interface dentro de `b81/a.l`; o extractor por referência directa não resolve dispatch virtual.
- `k0.b()` tem dois callsites directos observados: em `AppContext.l()` e `RetrieveAccountViewModel.H2()`. O seu retorno é `lt.a`, parâmetros de ambiente, não o bean de conta.
- Os métodos de interface `k0.a/b/c/d/e/f` e os campos de instância precisam de análise semântica individual para distinguir versão, contexto, TCAccountBean, subscrição e listas. Não inferir os valores apenas pelos descritores.
- O resultado anterior de que `b81/a.l` chama `provider.b()` e `provider.c()` mantém-se baseado na auditoria provider/account-sync anterior; esta run de lifecycle confirma a ligação ao arranque, não reabre os corpos de `b81/a.l`.

**Nova auditoria de seguimento**
- Criado workflow `.github/workflows/mc210-provider-runtime-bootstrap-audit.yml`, commit `82b917ff62164b756af80cb3632048788ae62d13`.
- O workflow recolhe bytecode/instruções dos métodos `k0`, `AppContext`, `b81/a`, `vq1/a`, `vq1/a$a`, `SP.L`, e callsites relacionados, sem publicar corpos Java completos nem valores sensíveis.
- A run automática desencadeada por este commit deve ser localizada e inspeccionada antes de se considerar o bootstrap fechado.
- Próximo objectivo: seguir `vq1/a$a.l(Application)`, `vq1/a$a.k(lt.a)`, `vq1/a$a.j(...)`, `vq1/a.g(...)`, `b81/a.i()` e os métodos do provider até ao `TCAccountContext` e ao contentor IoT. Determinar se o arranque prepara apenas ambiente/cloud ou também inicializa media runtime.
- Nenhuma alteração à MC210 Alert, nenhuma APK nova, nenhuma chamada cloud experimental e nenhum teste no Pixel nesta etapa. Fallback Accessibility 0.11.11 preservado.
- A exportação remota SD da MC210 permanece confirmada pelo utilizador; a integração directa do motor SD continua por implementar/testar.

**Retoma**
1. Consultar a run criada pelo commit `82b917ff62164b756af80cb3632048788ae62d13`; confirmar job, SHA do checkout, artefacto e checksum.
2. Inspeccionar corpos DEX dos métodos bootstrap e os callsites, tendo em atenção dispatch de interface.
3. Fechar origem e estrutura de `TCAccountBean`/contexto, comparando apenas estruturalmente com o fluxo AccountV2 já validado.
4. Prosseguir depois para sincronização cloud Thing → `ThingDevice/ALCameraDevice/TPCameraDeviceContext` → `WifiCameraParam` → factory SD.
5. Não iniciar PoC runtime/APK enquanto a sequência mínima não estiver fundamentada.


### 13.45.64 — auditoria do bootstrap provider/cloud concluída (24-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-provider-runtime-bootstrap-audit.yml`.
- Run `51474151074`, job `159070490442`: completed/success; checkout, validação/extracção APKM, análise DEX e upload concluídos.
- Commit analisado: `82b917ff62164b756af80cb3632048788ae62d13`.
- APKM oficial 2.4.931, 17 DEX; checksum de entrada validado contra `fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2`.
- Artefacto `mc210-provider-runtime-bootstrap-audit`, ID `17721837961`, tamanho 250 135 bytes; SHA-256 ZIP `5297db61123b0f450b3640bfef084a6206cc20c2dcd2312e8ae3fd8b46003535`. Checksum local coincide com o digest GitHub.
- ZIP contém JSON (5 324 700 bytes) e TXT (313 328 bytes); 17 DEX, 8 classes-alvo, 71 métodos e 1 118 callsites no inventário. Relatório extraído e inspeccionado localmente.
- Auditoria estática DEX, sem execução MERCUSYS, sem pedidos cloud e sem teste Pixel.

**Resultados concretos**
- `AppContext.onCreate()` chama `AppContext.l()`; esta sequência já estava confirmada.
- `AppContext.l()` chama `vq1/a$a.l(Application)` antes do provider. O corpo de `vq1/a$a.l` faz apenas a validação de argumento e `com.tplink.libcloud.utils.SP.P2(Context)`: inicializa o armazenamento/preferências da camada libcloud. Não cria por si só o contexto de câmara nem carrega dispositivos.
- `k0.u(Context)` prepara `lt.a` com parâmetros de aplicação/terminal, chama `vq1/a$a.k(lt.a)` e depois `b81/a.l(k0)`.
- `vq1/a$a.k(lt.a)` delega em `Lyw0/a.Z(lt.a)`: aplica a configuração de ambiente cloud global. É uma etapa de configuração, não evidência de pedido de login ou sincronização de dispositivos.
- `k0.c()` cria um novo `TCAccountBean` através do construtor de dois argumentos; não devolve simplesmente a sessão AccountV2 já validada. A auditoria não deve expor nem registar os valores dos argumentos, que podem conter dados de conta.
- `b81/a.l(provider)` guarda o provider, lê a conta persistida via `SP.L()`, cria contexto(s) `lt.b` e, no ramo sem conta persistida, usa `provider.b()` (parâmetros `lt.a`) e `provider.c()` (bean inicial). O corpo confirma dispatch pela interface `b81/a$a`.
- `b81/a.i()` obtém o contexto corrente via método interno `c()`; este é o acesso que o resto da aplicação usa para resolver o `lt.b`.
- Após `AppContext.l()`, `AppContext.onCreate()` chama `b81/a.i()` e `vq1/a.g(Application,lt.b,Class)`; `vq1/a.g` delega em `vq1/a$a.j(Application,lt.b,Class)`. A implementação de `j` não foi incluída no conjunto de métodos-alvo desta auditoria, pelo que o seu corpo permanece por inspeccionar.
- `AppContext.o(Context,lt.a)` constrói configuração `hr1/b` com parâmetros de ambiente e dados de conta (accountId/countryCode) obtidos do contexto `lt.b), e entrega-a a `hr1/d.o(Context,hr1/b)`. O papel completo deste serviço não foi ainda classificado.
- `AppContext.i()` resolve `MeshNetworkManager` a partir do contentor `qt/f.a(lt.b,Class)` usando `b81/a.i()`, e chama `MeshNetworkManager.F1(String)`. O corpo de `F1` e o significado do argumento ainda não foram auditados; não afirmar que esta chamada sincroniza a MC210.
- O método `vq1/a$a.l(Application)` é portanto inicialização de preferências; `vq1/a$a.k(lt.a)` é configuração global de ambiente; o registo provider/contexto é outra etapa; e `vq1/a$a.j(...)` é o próximo ponto de investigação, pois pode ligar o contexto ao runtime IoT/media.

**Implicação para a arquitectura**
- A sequência de bootstrap cloud é mais concreta: preferences → provider/configuração de ambiente → registo do provider e construção de `TCAccountContext` → obtenção de contexto por `b81/a.i()` → contentor DI/serviços.
- Isto não demonstra que o runtime SD esteja inicializado. Não confundir a inicialização de preferências/cloud com carregamento de `TPIoTClientManager`, sincronização Thing, criação de `ALCameraDevice`, obtenção de `TPCameraDeviceContext` ou preenchimento de `WifiCameraParam`.
- A classe `k0.c()` devolve um bean inicial construído a partir de dois argumentos internos; não substituir estes dados por campos inventados nem copiar os argumentos para logs. A compatibilidade com o nosso fluxo AccountV2 continua por provar.
- Não houve alteração da app, APK nova, execução do motor SD ou teste Pixel. Fallback Accessibility 0.11.11 preservado. Exportação remota SD da MC210 continua confirmada pelo utilizador.

**Auditoria seguinte lançada**
- Workflow `.github/workflows/mc210-bootstrap-iot-media-init-audit.yml`, commit `f3ce3c67593d8e0b244ad467fcedc8908d483cae`.
- Run `51481157556`, estado inicial `queued`, commit confirmado.
- A auditoria JADX procura os corpos de `vq1/a$a.j`, bootstrap `l90/d`, `TPMediaKit.initSDK`, `CloudEnvironmentInitTask`, `fx0/a`, e os caminhos `TPIoTClientManager` (w4, X3, F4, l4, d4/e4/f4) e Thing cloud. Vai permitir separar inicialização de media runtime, contentor cloud e sincronização de dispositivos.
- Artefacto esperado: `mc210-bootstrap-iot-media-init-audit`; ainda não existe no momento desta adenda.

**Retoma**
1. Consultar run `51481157556`, validar job/logs/artefacto e checksum.
2. Inspeccionar implementação `vq1/a$a.j` e o caminho `l90/d) / Media SDK, sem tentar executar código oficial fora do processo MERCUSYS.
3. Seguir `CloudEnvironmentInitTask` → `fx0/a) → `TPIoTClientManager`, distinguindo DI de sincronização cloud.
4. Inspeccionar `MeshNetworkManager.F1` e o serviço `hr1/d.o` para determinar se pertencem ao runtime SD ou a funções gerais.
5. Depois fechar o caminho de dispositivos Thing até ao contexto/capacidades da MC210. Não iniciar PoC runtime/APK enquanto a sequência não estiver demonstrada.

### 13.45.65 — auditoria de inicialização Media SDK e seguimento do runtime IoT (24-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-bootstrap-iot-media-init-audit.yml`.
- Run `51481157556`, job `159093783833`: `completed/success`; verificação/extracção APKM, JADX e upload concluídos.
- Commit analisado: `f3ce3c67593d8e0b244ad467fcedc8908d483cae`.
- APKM oficial 2.4.931, 17 DEX; checksum validado contra `fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2`.
- Artefacto `mc210-bootstrap-iot-media-init-audit`, ID `17724584164`, 2 336 980 bytes; SHA-256 ZIP `a840de91e6ad52c83ec795f880b9dedcf0b3b22e13b47f7187a42a0d4d4219e2`. Checksum local coincide com o digest publicado.
- ZIP contém JSON (8 580 966 bytes) e TXT (8 049 495 bytes); 2 223 entradas/métodos pesquisados. Relatório extraído e inspeccionado em `/mnt/data/bootstrap_media_audit/`.
- Auditoria estática JADX; não executou código MERCUSYS, não fez pedidos cloud e não testou o Pixel.

**Descoberta — inicialização explícita do Media SDK**
- A classe `l90.d` é identificada no código descompilado como `TapoAppContext`; a implementação MERCUSYS usa este contexto especializado no arranque da aplicação.
- O método `TapoAppContext.l(Application, lt.b)` chama primeiro `super.l(application, bVar)`, configura módulos e regista tarefas no executor `gc.f`; entre as tarefas registadas está uma tarefa interna que contém a chamada `TPMediaKit.initSDK(AppContext.f109920b, AppType.MERCUSYS, z.d(), new b())`.
- A tarefa prepara ainda `q71.c.b(Application)`, atribui um provider/adapter `x.f185591a = new a()`, e, se `d.this.s()` for verdadeiro, preenche cinco campos de configuração a partir de `h0.INSTANCE`. A condição e o significado desses cinco valores ainda não foram estabelecidos.
- O callback passado a `TPMediaKit.initSDK` implementa `MediaCallBack`, incluindo operações de cifragem/decifragem, serviço HTTP síncrono, estatísticas de relay e gestão de credenciais NVR. Isto mostra que a inicialização não é apenas uma chamada sem dependências: existe um contrato de callback de integração com a aplicação anfitriã.
- O fragmento de fonte obtido nesta auditoria não preservou de forma contínua todo o corpo da classe interna/tarefa e a sua posição exacta na fila `gc.f`. Embora a chamada de inicialização esteja confirmada, ainda não se deve afirmar que a tarefa corre incondicionalmente, em que ordem corre, ou se o Media SDK termina a inicialização antes do primeiro pedido SD.
- A classe `com.tplink.mercusys.component.core.lifecycle.AppContext` delega no contexto especializado `o0`; a auditoria actual não incluiu a fonte integral de `o0`, pelo que a cadeia exacta Application → contexto especializado → tarefa Media SDK ainda carece de confirmação de classe-base e de execução do scheduler.
- A presença de `TPMediaKit.initSDK` no APK não permite chamá-lo directamente de MC210 Alert: o classloader entre pacotes foi recusado pelo Android no Pixel com `SecurityException`. Não contornar o isolamento de aplicações, não usar `CONTEXT_IGNORE_SECURITY`, nem executar classes oficiais fora do processo MERCUSYS.

**CloudEnvironmentInitTask e bootstrap**
- A implementação genérica `CloudEnvironmentInitTask` copia parâmetros do `lt.a` associado ao `TCAccountContext` para a configuração global e inicializa serviços cloud. Mantém-se a distinção: configuração cloud/DI não equivale a inicialização Media SDK, sincronização de dispositivos ou contexto de câmara.
- A auditoria anterior confirmou `AppContext` → provider `k0) → `b81/a.l) → contexto `lt.b) e resolução do contentor IoT. Esta auditoria não demonstra que o bootstrap genérico, isoladamente, materialize a MC210.

**Implicações para a sincronização IoT**
- `TPIoTClientManager.w4()` restaura listas serializadas de dispositivos por utilizador, incluindo a lista de câmaras, para o mapa interno `f135480o`; depende de `cloudUserName` não vazio e de cache local previamente existente.
- `F4()` percorre os dispositivos que já estão nesse mapa; para câmaras `ALCameraDevice), constrói `MediaDevice` via `w1(...)`, detecta `CameraComponent.isSupportRemoteRecordDownload()` e chama tarefas auxiliares. Não cria a lista inicial de câmaras.
- `l4()` também percorre o mapa já povoado, converte câmaras para `MediaDevice` e chama `MediaDeviceAPI.loadDeviceIntoSDK(...)`. Portanto, não resolve por si só a origem cloud dos dispositivos.
- A classe `MeshNetworkManager` tem métodos `e4/f4` que removem/actualizam elementos da sua própria lista de mesh; não devem ser confundidos com `TPIoTClientManager.e4/d4` nem com a sincronização de câmaras.
- O relatório de extracção por pesquisa não trouxe corpos completos e contínuos de todos os métodos de refresh `TPIoTClientManager`; os métodos `d4/e4/f4/X3` e o dispatch de tipos SDK MERCUSYS permanecem por fechar nesta etapa. Não inferir que `MeshNetworkManager.F1` carrega câmaras.

**Nova auditoria de seguimento — fontes integrais**
- Criado workflow `.github/workflows/mc210-media-task-device-sync-audit.yml`, commit `3a52c53163bbde6c07722f7b5dd134c05ef8956e`.
- Run automática `51483555853`, workflow `MC210 Media Task and Device Sync Audit`, evento push; estado observado: `queued`.
- Objectivo: extrair fontes JADX integrais de `l90.d`, `com.tplink.mercusys.component.core.lifecycle.AppContext`, `o0`, `com.tplink.libbaseui.base.core.AppContext`, `TPIoTClientManager`, `MeshNetworkManager`, `ThingCloudRepository`, `CommonCameraRepository` e `MediaDeviceAPI`. Isto permite confirmar a classe-base efectiva, scheduler e ordem das tarefas, e seguir o refresh cloud sem depender de snippets truncados.
- Artefacto esperado: `mc210-media-task-device-sync-audit`. Ainda não existe no momento desta adenda.

**Estado técnico**- Inicialização Media SDK: chamada `TPMediaKit.initSDK(..., AppType.MERCUSYS, ...)` identificada estaticamente; dependências de callback e execução efectiva ainda por confirmar.
- Inicialização cloud/provider: caminho estático de arranque confirmado nas auditorias anteriores.
- Sincronização Thing → `ThingDevice/ALCameraDevice/TPCameraDeviceContext) → `WifiCameraParam`: continua incompleta.
- Motor SD oficial: fluxo interno estático conhecido, mas ainda sem integração independente ou teste runtime.
- Nenhuma alteração à MC210 Alert ou APK nesta etapa. Fallback Accessibility 0.11.11 preservado e comprovado end-to-end. A exportação remota SD da MC210 continua confirmada pelo utilizador.
**Retoma**
1. Consultar run `51483555853`, job, logs, artefacto e checksum.
2. Inspeccionar a fonte integral de `o0` e `l90.d` para confirmar a classe Application efectiva, scheduler, dependências e condição da tarefa Media SDK.
3. Ler o callback `MediaCallBack` e separar contratos obrigatórios dos serviços que não são necessários ao downloader SD.4. Inspeccionar `TPIoTClientManager` integral: refresh cloud `d4/e4/f4), `X3`, `g4), `w4), `F4), `w1), `S2), `M3), `l4); identificar a origem real de `ThingInfo/ThingDevice` e a construção do contexto da MC210.
5. Não iniciar PoC runtime/APK até a sequência mínima estar demonstrada e as dependências/licenças avaliadas.


### 13.45.66 — diagnóstico e correcção da execução falhada da auditoria de fontes integrais (24-12-2026)
**Resultado das duas execuções**
- Run `51481157556` — `MC210 Bootstrap IoT Media Init Audit`: `completed/success`; job `159093783833`; artefacto `17724584164`, SHA-256 `a840de91e6ad52c83ec795f880b9dedcf0b3b22e13b47f7187a42a0d4d4219e2`. Esta execução não falhou.
- Run `51483555853` — `MC210 Media Task and Device Sync Audit`: `completed/failure`; job `159101766141`; sem artefacto.
- Causa exacta, confirmada nos logs: o APKM e os splits foram validados, JADX terminou e o script encontrou/extraiu seis classes. O passo falhou porque o script exigia oito caminhos de pacote exactos para três classes que o JADX colocou noutros packages: `ThingCloudRepository.java`, `CommonCameraRepository.java` e `MediaDeviceAPI.java`. A condição `missing` terminou deliberadamente com exit code 1. Não foi falha de download do APKM, checksum ou execução do JADX.- Classes que o run falhado conseguiu extrair (não publicadas como artefacto por causa do gate): `l90/d.java` (56 121 bytes), MERCUSYS `AppContext.java` (11 539), `o0.java` (1 384), base `AppContext.java` (13 523), `TPIoTClientManager.java` (213 334) e `MeshNetworkManager.java` (100 545). Os hashes constam dos logs da run `51483555853`; não foram promovidos a evidência analisada porque o job falhou antes do upload.
- Diagnóstico: defeito do nosso script de inventário/caminhos, não evidência de ausência das classes nem de falha do APKM.

**Correcção aplicada**
- Workflow corrigido: `.github/workflows/mc210-media-task-device-sync-audit.yml`.- Commit de correcção: `f83dc4f9050ea96c76057568f43bba8f769c80cd`.
- O inventário passa a localizar fontes pelo nome Java e a validar presença, evitando assumir package paths não confirmados. Para `AppContext.java`, filtra os dois packages relevantes (MERCUSYS e libbaseui).
- A correcção não altera APK, aplicação ou runtime; apenas a auditoria estática.
- A nova execução automática deste commit deve ser consultada antes de assumir sucesso. Ainda não há artefacto validado nesta adenda.
**Retoma**
1. Consultar a run desencadeada pelo commit `f83dc4f9050ea96c76057568f43bba8f769c80cd`, job, logs, artefactos e checksum.
2. Confirmar que todas as classes foram extraídas; se alguma continuar ausente, procurar pelo nome da classe no inventário JADX, sem relaxar silenciosamente os gates.
3. Inspeccionar a fonte integral de `l90.d`, `o0`, `AppContext` e `TPIoTClientManager`; resolver os packages reais de ThingCloudRepository, CommonCameraRepository e MediaDeviceAPI.
4. Manter a distinção entre sucesso técnico da auditoria e prova runtime. Não iniciar PoC ou APK nesta fase.
### 13.45.67 — fontes integrais: bootstrap Media SDK e sincronização cloud de câmaras (24-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-media-task-device-sync-audit.yml`.- Correcção do workflow: commit `f83dc4f9050ea96c76057568f43bba8f769c80cd`.
- Run `51487918698`, job `159116219484`: `completed/success`; verificação do APKM, descompilação e extracção por nome Java, e upload concluídos.
- Commit analisado: `f83dc4f9050ea96c76057568f43bba8f769c80cd`.
- Artefacto `mc210-media-task-device-sync-audit`, ID `17728066736`, 1 206 822 bytes; SHA-256 ZIP `99649429d55d143a6b063cd4664609415cded15f58faa2f50d8adee8f7cafff3`. Checksum local coincide com o digest GitHub.
- Foram extraídas as fontes integrais de `l90.d`, Application MERCUSYS e base, `TPIoTClientManager`, `ThingCloudRepository`, `CommonCameraRepository` e `MediaDeviceAPI`. Inspecção local em `/mnt/data/media_sync_audit/`.- Auditoria estática JADX; não executou código MERCUSYS, não fez pedidos cloud e não testou o Pixel.

**Bootstrap real da Application e Media SDK**
- `com.tplink.mercusys.component.core.lifecycle.AppContext` estende `o0`, que por sua vez estende `MultiDexApplication`. O `o0.onCreate()` executa inicialização Hilt e chama `super.onCreate()`; a Application MERCUSYS define depois o seu `onCreate()`.
- A cadeia de arranque estática é: `AppContext.onCreate() → super.onCreate() → AppContext.l() → k0.s().u(Context) → vq1/a$a.k(lt.a) → b81/a.l(k0)`; após `l()`, a Application chama `b81/a.i()` e `vq1/a.g(...)`.- O contexto especializado `l90.d` (TapoAppContext) substitui `AppContext.l(Application,lt.b)`. Chama `super.l`, configura módulos e regista tarefas no executor `gc.f`; entre elas está a tarefa interna `e`, que depende de `SPInitTask` e declara `c() == true`.
- O corpo integral da tarefa `e.run()` prepara `q71.c.b(Application)), instala adapter `x.f185591a`, pode preencher cinco parâmetros condicionais quando `d.this.s()` é verdadeiro e chama `TPMediaKit.initSDK(AppContext.f109920b, AppType.MERCUSYS, z.d(), new b())`. O callback `b` implementa `MediaCallBack`.
- Fica assim fechada a cadeia estática Application → contexto especializado → scheduler → chamada de inicialização Media SDK, incluindo a dependência declarada em `SPInitTask`. Continua sem prova de execução efectiva no Pixel, conclusão assíncrona antes do primeiro pedido SD, ou suficiência isolada da chamada initSDK. O callback e a configuração condicional são dependências reais; não as omitir numa eventual avaliação de portabilidade.
- A tentativa de classloader inter-processos continua recusada pelo Android com `SecurityException`; esta descoberta não altera a decisão de não usar `CONTEXT_IGNORE_SECURITY`, não contornar isolamento e não executar classes MERCUSYS fora do processo oficial.
**Sincronização online e origem dos dispositivos**
- `TPIoTClientManager.X3(...)` constrói `DeviceListRefreshOptions` com `TAPO_CAMERA`, `TAPO_DOORBELL`, `KASA_CAMERA`, `MER_DOORBELL` e `MER_CAMERA`; escolhe `e4` (online) ou `d4` (offline) consoante `c3()`.
- `e4` combina o resultado de `L1()` (Thing cloud), descoberta TDP e estado BLE; depois aplica as lambdas de reconciliação e filtro de tipos. `d4` segue o ramo offline e não é equivalente à sincronização cloud online.
- `L1()` chama `N1()`; `N1()` delega em `f135491z.X0(pd1.a.f184115a)`, o repositório Thing cloud já associado ao gestor. A listagem Thing é assim obtida através do contexto/repositório oficial, não através do catálogo REST AccountV2.
- A conversão estática é explícita: `ThingDevice.isCameraObject()` → `TPIoTClientManager.M3(ThingDevice)` → `new ALCameraDevice(ThingDevice)`. A reconciliação `S2(...)` combina ThingDevice, TCDeviceBean, descoberta TDP e mapa existente; `R5(...)` também associa ThingDevice e cria ALCameraDevice quando necessário, actualiza contexto e chama `E4()/x4()`.- O método `f4(DeviceListRefreshOptions)` não cria dispositivos: filtra objectos que já estão em `f135480o` e passa-os a `g4`, que aplica o filtro de tipos. Não o confundir com o refresh online `e4`.
- `w4()` restaura cache local serializada e chama `E4()`; não substitui `L1()/e4()` nem prova que a cache contenha a MC210.
- `F4()` percorre o mapa já povoado, constrói `MediaDevice` para câmaras por `w1(ALCameraDevice)` e chama `MediaDeviceAPI.refreshDeviceList`. `l4()` também percorre o mapa e chama `MediaDeviceAPI.loadDeviceIntoSDK`. Ambos são a fase de carregamento no Media SDK, não a origem dos dispositivos.
- `MediaDeviceAPI.createTpMediaDevice(MediaDevice)` copia para `TPMediaDevice` os campos essenciais do dispositivo (deviceId, MAC, modelo, estado remoto/local, P2P, appServerUrl, IoT Thing URL, versão, tipo, canal, capacidades e flags de câmara); `loadDeviceIntoSDK` devolve falso se o provider global do Media SDK não estiver disponível e, caso contrário, chama `MediaDeviceListRepository.refreshDeviceList`.
- `CommonCameraRepository.H3()` só pede componentes quando o `ALCameraDevice` ainda não tem `CameraComponent`; usa Thing URL e Thing name do `TPCameraDeviceContext`, chama `ThingCloudRepository.C1`/ThingApi `getThingComponent`, e `S1(ThingComponentResult)` converte cada `ThingComponent(id,ver_code)` em `ComponentBean`, construindo `CameraComponent` e associando-o ao dispositivo.- Esta sequência fecha o desenho estático: Thing cloud → ThingDevice → ALCameraDevice → contexto/capacidades → MediaDevice → TPMediaDevice → Media SDK. Não prova que o nosso token AccountV2, isoladamente, permita reproduzir o contexto oficial, nem que a resposta real da MC210 tenha todas as capacidades necessárias. A conversão não deve ser simulada com campos inventados.

**Conclusões e lacunas**
- A auditoria corrigida eliminou a falha de paths e entregou as fontes necessárias. O bootstrap Media SDK e as fases distintas de sincronização Thing, reconciliação, criação de contexto/capacidades e carregamento Media SDK estão agora ligados por callsites concretos.
- Ainda falta extrair o contrato concreto de `f135491z.X0` e os valores/condições de refresh, a origem e preenchimento de `WifiCameraParam`, o registo global usado por `Lh31/c.G(deviceId)), e a sequência exacta até `PlaybackClipPlayViewModel.z2(SnapshotBean)` para a MC210.- A enumeração SDK `MER_CAMERA` continua distinta do tipo REST AccountV2 `MER.IPCAMERA`; a conversão ocorre no pipeline Thing/SDK, não se pode mapear por simples igualdade de strings.
- Não houve alteração da app, APK nova, execução do motor SD, pedido cloud experimental ou teste Pixel. O fallback Accessibility 0.11.11 permanece intacto e comprovado. A exportação remota SD da MC210 continua confirmada pelo utilizador.

**Próxima etapa**
1. Auditar o contrato de `f135491z.X0`, a classe concreta do repositório Thing e a construção dos parâmetros de paginação/filtro usados por `L1()/N1()`.2. Seguir `TPIoTClientManager.U4/T4/e5` e `w1(ALCameraDevice)` até à construção de `TPCameraDeviceContext`, Thing URL/name, credenciais e `WifiCameraParam`.
3. Identificar o registo global consumido por `Lh31/c.G(deviceId)` e provar como é preenchido para a MC210, sem sintetizar capacidades.
4. Só depois avaliar uma PoC isolada e licenciável do motor SD. Não iniciar runtime/APK enquanto a sequência mínima e dependências não estiverem fundamentadas.
5. Manter este ficheiro como documento único de continuidade; preservar o fallback Accessibility sem alterações.



### 13.45.68 — falha do primeiro extractor SD e correcção dos package paths (24-12-2026)

- Run `51489445131`, job `159121363491`: `completed/failure`. A verificação SHA-256 do APKM passou; a extracção dos APK splits passou; o JADX 1.5.1 terminou a descompilação sem erro fatal. A falha ocorreu exclusivamente no script de selecção de fontes, antes do upload do artefacto.
- Log terminal: `MISSING Lpc1Factory /lpc1/ g0.java`, exit code 2. Não é evidência de ausência da classe nem de falha do APKM/JADX. O script confundiu o descritor DEX `Lpc1/g0;` com um caminho de package `lpc1/`; o nome do package Java correspondente é `pc1` (o prefixo `L` do descritor não faz parte do package). O mesmo erro afectava `Lh31`, `Lk41`, `Liy0` e `Lwn`.
- Correcção aplicada ao workflow `.github/workflows/mc210-sd-context-wifiparam-audit.yml`: hints alterados para `/pc1/`, `/h31/`, `/k41/`, `/iy0/` e `/wn/`; acrescentados contagem e amostra de paths Java para tornar futuros diagnósticos explícitos.
- Commit da correcção: `c32b858819894dc76d730c95081ab85ea5ca1246`.
- Nova execução automática: run `51493124903`, estado inicial `queued` no momento do registo. Ainda sem resultado; não presumir sucesso.
- A execução paralela `51489377774` (`MC210 full recording Download menu audit`) concluiu com sucesso; não é a execução que falhou.
- Sem alterações à aplicação ou APK; nenhum teste Pixel ou pedido cloud foi executado. O fallback Accessibility 0.11.11 mantém-se intacto.

**Próxima acção**
1. Consultar run `51493124903`, job e logs; confirmar que o extractor encontra as classes por package correcto e publica o artefacto.
2. Se surgir novo `MISSING`, corrigir com base nos paths reais registados, não presumir ausência de classes.
3. Verificar checksum do ZIP, inspeccionar fontes integrais e actualizar esta secção com resultados concretos antes de avançar para análise de `WifiCameraParam` e classificação MC210.


### 13.45.69 — auditoria corrigida de SD context e WifiCameraParam (24-12-2026)

**Execução e integridade**
- Workflow: `.github/workflows/mc210-sd-context-wifiparam-audit.yml`.
- Run `51493124903`, job `159133551114`: `completed/success`; todos os passos de verificação APKM, extracção dos APK splits, JADX/extracção das classes e upload concluídos com sucesso.
- Commit analisado: `c32b858819894dc76d730c95081ab85ea5ca1246`.
- Artefacto: `17730464642`, `mc210-sd-context-wifiparam-audit.zip`, 53 003 bytes.
- SHA-256 local e GitHub: `a1cc497e443a9f63fffe906958b8cfe25ed22dc3f69374641f9e2cc79505e64f`.
- ZIP contém inventário e 18 fontes Java: factory/requests `pc1/g0`, `pc1/i0`, `pc1/f0`, `pc1/j`, `pc1/j0`; callbacks `iy0/a`, gestor `wn/s`; media registry `h31/a,b,c`; transporte `k41/i0`; e `ThingDevice`, `MediaDevice`, `TPCameraDeviceContext`, `ALCameraDevice`, `CameraBasicInfo`, `CameraComponent`, `WifiCameraParam`.

**Contrato real do pedido SD e factory**
- `pc1.i0` é o objecto `VideoInfo` que a factory recebe. O construtor exige `deviceIdMD5`, `clientID`, `startTime`, `endTime`, `sampleRate` e `mimeType`; mantém ainda `videoTimeUs` gerado localmente, `mediaType`, `channelID`, `eventType[]`, `programs` e `WifiCameraParam`.
- `pc1.g0.h(VideoInfo, callback)` reutiliza um motor por pedido; se `WifiCameraParam.isDualShotCamera()==false` e `h31.c.G(deviceIdMD5)==false`, instancia `pc1.f0`; caso contrário instancia `pc1.j`. Regista o callback e inicia o motor. A decisão não é uma simples classificação estática do modelo: depende também do registo global Media SDK.
- `h31.c.G(id)` obtém `TPMediaDevice` por `h31.c.p(id)` e lê `isDualShotCamera()`. `p(id)` delega em `h31.b.f159604a.d(id)`. `h31.b.a(callback)` instala o provider global; sem provider ou sem dispositivo, `p(id)` devolve null e `G(id)` é false.
- Consequência: a selecção do motor depende de um `TPMediaDevice` real, registado pelo callback/provider global; não basta conhecer o deviceId/MAC a partir do AccountV2. Não se deve preencher `isDualShotCamera=false` por suposição nem assumir que o ramo `pc1.f0` é correcto sem registo.
- `WifiCameraParam` tem exactamente quatro propriedades: `deviceId`, `mac`, `deviceType`, `isDualShotCamera`. O construtor de três argumentos preenche apenas deviceId/MAC/deviceType; o booleano tem de ser definido separadamente quando necessário.
- `pc1.i0.r(WifiCameraParam)` associa este objecto. A factory consulta-o para a decisão dual-shot; os motores recebem-no no request e o fluxo de promoção de ficheiro também o usa.
- O caminho de conversão do gestor `wn.s.j(iy0.a)` constrói VideoInfo a partir do estado de download. Só quando `iy0.a.v()` (origem/identificador de dispositivo) não é null é que substitui o deviceId por `l71.c.c(v)` e associa `iy0.a.D()` como WifiCameraParam. Assim, a origem do parâmetro é o estado de evento/download preparado antes do pedido; não é gerado automaticamente pelo construtor de VideoInfo.
- `wn.s.h(iy0.a)` prepara callback/LiveData, cria VideoInfo, chama `pc1.g0.h`, regista a tarefa e persiste o SnapshotBean. `wn.s.G(Context,SnapshotBean)` retoma uma tarefa já presente no mapa; não cria uma nova tarefa a partir de um SnapshotBean arbitrário.
- `wn.s.E(...) ` promove o resultado concluído. Para câmaras não abrangidas pelo ramo especial, consulta `TPIoTClientManager.T1(deviceId).getCameraDevice()` e chama helper de gestão com categoria `RECORD_VIDEO`; no ramo especial usa o MAC de `WifiCameraParam`. O callback não é substituto da inicialização do contexto/câmara.

**Contexto da câmara**
- `TPCameraDeviceContext` estende `TPBaseDeviceContext<ALCameraDevice>`; o construtor de dois argumentos recebe `deviceIdMD5` e `TCAccountContext`. O construtor alternativo recebe `TCAccountContext` e `ALCameraDevice`, e copia o deviceIdMD5 e o objecto IoT real.
- O contexto expõe Thing URL, Thing name, Thing Model ID/model, Thing Gateway URL (incluindo V2) e CloudVideo device model. Estes valores derivam do `ALCameraDevice`/contexto real; não são substituíveis pelo alias Hall ou pelo tipo REST.
- `ALCameraDevice` contém `CameraBasicInfo` e metadados de Thing; `CameraComponent` contém capacidades/versões de componentes. O motor SD não depende apenas de um ID: precisa do contexto IoT autenticado e de capacidades reais que são carregadas no pipeline Thing/SDK.
- A auditoria confirma que o selector/factory e os DTOs foram correctamente extraídos. Não confirma ainda a fonte concreta que popula `iy0.a.D()`, o callback `h31.a` no runtime MERCUSYS, nem a criação/registro de `TPMediaDevice` da MC210 antes do pedido.

**Estado e implicações**
- A sequência estática do pedido ficou mais precisa: evento/SnapshotBean → estado `iy0.a` → `VideoInfo` + `WifiCameraParam` → factory `pc1.g0` → motor `pc1.f0` ou `pc1.j` → sessão/transportes → callback → promoção MP4.
- A descoberta decisiva é que `WifiCameraParam` e o registo global `TPMediaDevice` são dependências explícitas da escolha e execução do motor. Criar manualmente um `VideoInfo` com campos adivinhados não constitui uma PoC válida.
- Nenhuma aplicação/APK foi alterada; nenhuma classe MERCUSYS foi executada; não houve pedido cloud nem teste Pixel. O fallback Accessibility 0.11.11 mantém-se intacto. A exportação remota SD da MC210 permanece confirmada pelo utilizador.

**Próxima etapa**
1. Seguir os callsites que constroem `iy0.a` e preenchem `D(WifiCameraParam)`, especialmente `PlaybackClipPlayViewModel.z2(SnapshotBean)` e a construção do estado no fluxo de reprodução.
2. Inspeccionar a implementação concreta do callback/provider `h31.a` registado pelo adapter MERCUSYS (`x.f185591a`) e a forma como `TPMediaDevice` é populado para a MC210.
3. Fechar os parâmetros obrigatórios `clientID`, timestamps, channel, eventType, sampleRate, mimeType e deviceIdMD5 a partir do evento SD real, sem inventar defaults.
4. Só então decidir se é possível instanciar legitimamente o motor dentro da nossa app; manter a fronteira de isolamento Android e não usar classloader inter-apps.


### 13.45.70 — nova auditoria de callsites dos parâmetros e provider Media SDK (24-12-2026)

- Com base nas lacunas da auditoria 13.45.69, foi criado o workflow `.github/workflows/mc210-sd-param-provider-callsite-audit.yml`.
- Objectivo: procurar sistematicamente todos os callsites de `WifiCameraParam`, respectivos construtores/atribuições, `PlaybackClipPlayViewModel`, `MediaDeviceCallBack`, `MediaDeviceListRepository`, `TPMediaDevice` e classes MERCUSYS de arranque/provider; extrair fontes integrais e inventário com SHA-256.
- Commit que adicionou o workflow: `20c06266e62e2ddc61b18c154f34315ce824be8f`.
- Run automática: `51495488940`, job `159141286633`; no momento deste registo estava `in_progress`, com checkout em execução e extracção ainda pendente. Não presumir resultado nem artefacto.
- Este workflow é apenas auditoria estática. Não executa classes MERCUSYS, não acede à conta/câmara, não altera APK e não testa Pixel.
- Próxima acção: consultar run/job/steps/logs; se concluir, descarregar e verificar artefacto, identificar o callsite exacto que constrói `iy0.a` e `WifiCameraParam`, e a implementação concreta do provider global `h31.a`. Se falhar, corrigir o extractor de acordo com os paths/erros observados. Actualizar esta secção com resultado e checksum.


### 13.45.71 — análise dos callsites reais de WifiCameraParam e nova auditoria do registry (24-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-param-provider-callsite-audit.yml`.
- Run `51495488940`, job `159141286633`: `completed/success`.
- Commit analisado: `20c06266e62e2ddc61b18c154f34315ce824be8f`.
- Artefacto `17732261118`, `mc210-sd-param-provider-callsite-audit`, 555 099 bytes.
- SHA-256 verificado localmente: `f75f912e6b2d9571f163ef053a73e0c85012cd994723bb7b83c24d2e97daa0ef`, coincide com digest do GitHub.
- 55 880 fontes Java descompiladas; 85 fontes extraídas.
- Limitação do extractor: os padrões regex para `new WifiCameraParam` e `new TPMediaDevice` foram serializados com escaping excessivo e deram zero ocorrências; a contagem desses padrões não é evidência de ausência. As fontes relevantes foram pesquisadas directamente após extracção.

**Callsite concreto de criação do parâmetro**
- Fonte integral `com/tplink/camera/tmp/viewmodel/play/PlaybackClipPlayViewModel.java`, método `z2(SnapshotBean)`.
- O método verifica primeiro `com.tplink.libtapocameraapi.utils.h.M(deviceId)`; se não passar, publica a mensagem `play_back_clip_not_local_hint` e não inicia exportação.
- Verifica também o limite de 10 downloads; constrói `iy0.a` a partir do `SnapshotBean), preenche identificadores e timestamps de utilizador, hub, início/fim e duração.
- Só se `snapshotBean.q()` não for null é que cria `WifiCameraParam`, preenche `deviceId` com `mDeviceId` (ou null se vazio), `mac` com `mDeviceMac`, `deviceType` com `EnumDeviceType.TAPO_CAMERA.getDeviceType()`, e associa o objecto por `iy0.a.Y(wifiCameraParam)`.
- Não chama `setIsDualShotCamera`; o booleano permanece no default Java `false` neste callsite.
- Depois chama `videoDownloadManager.h(iy0.a)`. Isto confirma que o parâmetro é criado no ViewModel da reprodução/exportação e não no login AccountV2 nem na notificação FCM.
- O uso do enum `TAPO_CAMERA` é o valor literal do SDK comum neste callsite; por si só não prova que a MC210 seja classificada como dispositivo Tapo. Não substituir por `MER_CAMERA` sem demonstrar o mapeamento aceite pelo SDK.
- A validação `h.M(deviceId)` e a mensagem de clip não-local precisam de ser seguidas até à implementação da função; não interpretar o termo "local" como exigência de mesma Wi-Fi. A exportação remota SD da MC210 já foi confirmada empiricamente pelo utilizador.

**Provider/registry: correcção de interpretação**
- `l90.d.e.run()` executa `q71.c.b(Application)`, atribui `x.f185591a = new a()` e chama `TPMediaKit.initSDK(..., new b())`.
- A classe local `a` nessa linha implementa `q71.x.a`, não `h31.a`/MediaDeviceCallBack. A atribuição `x.f185591a` não prova instalação do provider de `h31.b.f159604a`; esta distinção corrige a interpretação demasiado abrangente de auditorias anteriores.
- `h31.a` é a interface `MediaDeviceCallBack`, com métodos para consultar o `TPMediaDevice` e propriedades por device ID.
- `h31.c.G(deviceId)` consulta `h31.b.f159604a`; se o provider estiver ausente, o registo devolve null e a função retorna false. A classe concreta `h31.b` não foi incluída no artefacto e o callsite que instala o provider não ficou identificado.
- `TPMediaKit.initSDK` instala um bridge `t31.a` que encaminha dezenas de callbacks para `MediaCallBack`; o excerto inspeccionado consulta `h31.c.p(deviceId)` para obter `TPMediaDevice`, mas não prova que este bridge instale o provider `h31.a`.
- `MediaDeviceAPI.loadDeviceIntoSDK(List<MediaDevice>)` só prossegue quando `h31.b.f159604a != null`; converte cada `MediaDevice` em `TPMediaDevice`, incluindo MAC, model, device type, channel, capacidades e `dualShotCamera`, e chama `MediaDeviceListRepository.refreshDeviceList` → `TPMediaManager.refreshDeviceList`.
- Assim, existem duas dependências separadas a fechar: instalação do callback/provider `h31.a` e carregamento de `MediaDevice` reais no Media SDK. Não está provado que a chamada de `TPMediaKit.initSDK` por si só satisfaça qualquer uma delas.

**Nova auditoria de seguimento**
- Criado workflow `.github/workflows/mc210-media-device-registry-audit.yml`, commit `c0427ccfb7166a5fbc49b36e3f15bca7dad6af95`.
- Objectivo: extrair obrigatoriamente `h31/b.java`, `q71/x.java`, `t31/b.java`, `TPMediaKit`, `MediaDeviceAPI`, `MediaDeviceListRepository`, `MediaDevice`, `ALCameraDevice`, `TPCameraDeviceContext`, `TPIoTClientManager` e todas as fontes que referenciem o registry ou a conversão de dispositivos.
- No momento desta adenda ainda não foi localizada uma run para este commit; não declarar execução iniciada/concluída. Confirmar se GitHub Actions dispara; se não, provocar novo push controlado alterando o workflow e verificar a run.
- A próxima auditoria deve resolver: implementação de `h31.b`; quem atribui `f159604a`; quem chama `MediaDeviceAPI.loadDeviceIntoSDK`; como a lista Thing/cloud se converte em `MediaDevice`; e se o tipo de dispositivo e o flag dual-shot da MC210 são fornecidos por dados reais.
- Nenhuma app/APK foi alterada ou executada; não houve teste Pixel. O fallback Accessibility 0.11.11 mantém-se intacto.


### 13.45.72 — análise do registry Media SDK e conversão de dispositivos (24-12-2026)

**Execução e integridade**
- Workflow: `.github/workflows/mc210-media-device-registry-audit.yml`.
- Run `51553118155`, job `159329736347`: `completed/success`; checkout, verificação/extracção do APKM, JADX/extracção e upload concluídos.
- Commit analisado: `c0427ccfb7166a5fbc49b36e3f15bca7dad6af95`.
- Artefacto `17754367109`, `mc210-media-device-registry-audit.zip`, 149 034 bytes.
- SHA-256 local/GitHub: `03a5a608632251f82d9e3153f9352d3f9a9d07caf744b95059a173544daac778`.
- ZIP contém 29 ficheiros seleccionados, incluindo fontes integrais de `h31/a,b,c`, `TPMediaKit`, `MediaDeviceAPI`, `MediaDeviceListRepository`, `MediaDevice`, `TPMediaDevice`, `TPIoTClientManager`, `ALCameraDevice`, `WifiCameraParam`, `pc1/g0`, `pc1/i0`, `q71/x` e `t31/b`. Foram descompilados 55 880 ficheiros Java; o artefacto é uma selecção focada, não o conjunto integral das fontes.

**Dois registos globais distintos — lacuna confirmada**
- `t31.b.f191847b` é o provider de runtime Media SDK (`t31.a`), instalado por `TPMediaKit.initSDK(Application, AppType, boolean, MediaCallBack)` através de `t31.b.a(application, new t31.a bridge)`. Este bridge encaminha callbacks de transporte/media para `MediaCallBack`.
- `h31.b.f159604a` é outro provider, da interface `h31.a` (`MediaDeviceCallBack`). A classe `h31.b` apenas mantém a referência estática e expõe `a(h31.a)` para a atribuir.
- A interface `h31.a` tem nove métodos, incluindo consulta de `TPMediaDevice` por device ID (`d(String)`) e outras propriedades/capacidades.
- `h31.c.p(deviceId)` consulta `h31.b.f159604a.d(deviceId)`; sem provider ou sem dispositivo devolve null. `h31.c.G(deviceId)` usa esse resultado para consultar `TPMediaDevice.isDualShotCamera()`; sem registo/dispositivo, G devolve false.
- `TPMediaKit.initSDK` instala `t31.a`, não `h31.a`. A atribuição `q71.x.f185591a = new a()` no arranque MERCUSYS instala ainda uma terceira interface (`q71.x.a`), que apenas fornece um identificador para `BaseALIoTDevice`. Não confundir nenhuma destas interfaces.
- O artefacto não contém um callsite de `h31.b.a(...)` nem uma implementação concreta de `h31.a`. Isto deixa a instalação e origem do provider de dispositivos por resolver; não prova que não exista noutra classe da aplicação. É necessária uma pesquisa global de todas as referências a `h31.b.a`, `h31.b.f159604a` e implementadores de `h31.a` em todos os DEX.
- `MediaDeviceAPI.realRefreshDeviceList` devolve `false` quando `h31.b.f159604a == null`. Com provider presente, converte cada `MediaDevice` em `TPMediaDevice` e chama `MediaDeviceListRepository.refreshDeviceList` → `TPMediaManager.refreshDeviceList`. Tanto `loadDeviceIntoSDK` como `refreshDeviceList` passam por este gate. Portanto, carregar a lista no Media SDK depende também do provider `h31.a`, e não apenas do bridge `t31.a`.

**Conversão Thing/IoT → Media SDK confirmada**
- `TPIoTClientManager.w1(ALCameraDevice)` constrói um `MediaDevice` com deviceId, deviceType, estado local/remoto, IP local, MAC, modelo, P2P, credenciais de partilha, appServerUrl, suporte IoT cloud, Thing URL, versão, parent/subdevice, canal e capacidades.
- O valor `dualShotCamera` é copiado inicialmente de `ALCameraDevice.isDualShotCamera()`; se existir `CameraComponent`, é recalculado a partir de `ComponentType.DUAL_CAM` ou da regra de modelo `pd1.c.t(model)`. Não se deve inventar este valor.
- `MediaDeviceAPI.createTpMediaDevice` copia estes campos para `TPMediaDevice`, incluindo tipo, MAC, modelo, channelId e dualShot.
- `TPIoTClientManager.F4()` percorre o mapa interno de dispositivos; para cada `ALCameraDevice` que não seja dual-lens subdevice, cria `MediaDevice` por `w1` e chama `MediaDeviceAPI.refreshDeviceList`.
- `TPIoTClientManager.l4()` também percorre o mapa já povoado, constrói `MediaDevice` e chama `MediaDeviceAPI.loadDeviceIntoSDK`. Nenhum destes métodos cria a lista inicial de dispositivos.
- `TPIoTClientManager.X3` inclui explicitamente `MER_CAMERA` nas opções de refresh, juntamente com `TAPO_CAMERA`, `TAPO_DOORBELL`, `KASA_CAMERA` e `MER_DOORBELL`. Isto prova que a sincronização oficial considera câmaras MERCUSYS; não prova ainda que a MC210 da conta seja materializada no mapa nem qual o valor efectivo de `getDeviceType()` para essa unidade.
- O catálogo REST AccountV2 usa `MER.IPCAMERA`; não converter esse literal directamente para o enum SDK `MER_CAMERA`. A transformação tem de ocorrer no pipeline Thing/SDK oficial.

**Correcção da factory SD — condição resolvida**
- A fonte integral `pc1/g0.java` resolve a discrepância anterior. A factory instancia `pc1.f0` quando `WifiCameraParam` é null ou não é dual-shot **e** `h31.c.G(deviceIdMD5)` é false.
- Em todos os outros casos (WifiCameraParam dual-shot ou registo `TPMediaDevice` marcado dual-shot), instancia `pc1.j`.
- A escolha depende, portanto, simultaneamente do parâmetro do pedido e do provider global de dispositivos. Não assumir o ramo apenas pelo modelo ou pelo valor default do booleano.
- Esta leitura corrige qualquer resumo anterior que tenha invertido a condição da factory.

**Conclusão técnica**
- Ficou demonstrada a cadeia de conversão e carregamento no Media SDK, e ficou isolada uma dependência adicional que ainda bloqueia a integração autónoma: a implementação/instalação do provider `h31.a`.
- O bootstrap `TPMediaKit.initSDK` sozinho não fecha o runtime SD: é necessário o provider `t31.a`, o provider de dispositivos `h31.a`, uma lista real de `TPMediaDevice`, contexto IoT autenticado e capacidades reais da MC210.
- Não houve execução de classes MERCUSYS, pedido cloud, alteração da aplicação/APK ou teste no Pixel. O fallback Accessibility 0.11.11 mantém-se intacto. A exportação remota SD da MC210 continua confirmada pelo utilizador.

**Próxima investigação concreta**
1. Fazer pesquisa global nos 17 DEX por todos os implementadores de `h31.a`, todas as referências a `h31.b.a(...)` e leituras/escritas de `h31.b.f159604a`; extrair classes/callsites completos, incluindo inicializadores e lambdas.
2. Seguir o callback/provider concreto até à fonte dos seus dados: `TPIoTClientManager`, `ALCameraDevice`, `MediaDevice` ou outra store. Determinar se o provider é instalado no arranque MERCUSYS ou apenas num fluxo específico.
3. Identificar a origem exacta da MC210 no mapa de `TPIoTClientManager`, incluindo tipo SDK efectivo, `CameraComponent`, `WifiCameraParam` e contexto `TPCameraDeviceContext`; não inferir a partir do catálogo AccountV2.
4. Só depois de fechar provider e dispositivo real, avaliar a sequência mínima de inicialização e uma PoC isolada/licenciável do motor SD. Não iniciar runtime/APK com providers ou capacidades fabricados.
5. Manter este ficheiro como único documento-mestre e preservar o fallback Accessibility 0.11.11 sem alterações.


### 13.45.73 — auditoria global do provider MediaDeviceCallBack iniciada (24-12-2026)

**Motivação e correcção de âmbito**
- A inspecção do ZIP da run `51553118155` confirmou que o artefacto publicado contém apenas `media-device-registry-audit.json` com inventário, tamanhos e SHA-256 das 29 fontes seleccionadas; não contém as fontes Java. Logo, as conclusões da secção 13.45.72 sobre o provider derivam da análise focada efectuada nessa etapa, mas o artefacto não permite revalidar os corpos nem provar ausência de implementadores/callsites fora da selecção.
- É necessária pesquisa global em todos os 17 DEX / fontes JADX, não apenas nas classes inicialmente seleccionadas.
- O primeiro workflow global (.github/workflows/mc210-global-media-provider-audit.yml) foi criado no commit `3f3c9ff432143d1df551d9f52f1fdd9c582298d7`, corrigido no commit `04d9b99111d7f4b036b77a7596e206f2f1772cc8` e teve correcção adicional de detecção de interfaces obfuscadas no commit `ae948b945230c870c4575309c4950c78faa6dd1f`.
- Uma primeira versão do scanner usava padrões regex com escaping excessivo; foi substituída por pesquisa de tokens literais, deteção de imports e declarações de implementação. Não usar os resultados das primeiras versões para afirmar ausência de referências ou implementadores.

**Execuções iniciadas**
- Run `51577603234`, job `159411395920`, workflow `MC210 Global MediaDeviceCallBack Registry Audit`, commit `3f3c9ff432143d1df551d9f52f1fdd9c582298d7`: em curso no passo de descompilação/pesquisa.
- Run `51577640367`, job `159411521536`, mesmo workflow, commit `04d9b99111d7f4b036b77a7596e206f2f1772cc8`: em curso no passo de descompilação/pesquisa.
- Run `51577759115`, job `159411919382`, versão corrigida do workflow, commit `ae948b945230c870c4575309c4950c78faa6dd1f`: iniciada/queued e depois em execução; ainda sem resultado no momento desta adenda.
- Run `51577672504`, job `159411630417`, workflow existente `MC210 Media Device Registry and Provider Audit`, commit `b6a85f4030ef33917e465dcf711b8af01f02bd96`: em curso na descompilação; acrescenta um segundo scan global ao workflow já conhecido.
- Em todas estas execuções, checkout e verificação SHA-256 do APKM foram concluídos com sucesso; a descompilação/pesquisa ainda não tinha terminado. Não há artefacto nem conclusão técnica global disponível nesta fase.

**Conteúdo esperado**
- Pesquisa em todas as fontes JADX de `h31.a`, `h31.b`, `f159604a`, `MediaDeviceCallBack`, chamadas de carregamento/refresh do Media SDK e instalações do provider.
- Extracção integral das classes que contêm referências, dos possíveis implementadores, das classes de bootstrap e das classes de conversão; inventário com SHA-256 e relatório de linhas/callsites.
- A pesquisa por interface obfuscada tem de considerar imports (`import h31.a;`) e implementações por nome simples (`implements a`), além de referências qualificadas. Ausência de uma correspondência textual isolada não prova ausência de implementador.

**Próxima acção**
1. Consultar estados, passos e logs das quatro runs; privilegiar a run corrigida `51577759115` e a execução no workflow existente `51577672504`.
2. Quando concluídas, descarregar o artefacto da execução mais completa, verificar SHA-256 e inspeccionar JSON/TXT e todas as fontes extraídas.
3. Resolver com evidência: implementadores concretos de `h31.a`; callsites de `h31.b.a`; quem escreve `f159604a`; origem do `TPMediaDevice`; e se o provider está disponível no ciclo normal de arranque MERCUSYS.
4. Actualizar esta secção com resultados finais antes de iniciar qualquer PoC Android/runtime. Nenhuma APK ou app foi alterada nesta etapa; fallback Accessibility 0.11.11 preservado.


### 13.45.74 — falhas corrigidas e implementação global de h31.a finalmente localizada (24-12-2026)

**Resultado das execuções e causa das falhas**
- Foram verificadas as quatro execuções da auditoria global:
  - Run `51577603234`, job `159411395920`: `completed/failure`.
  - Run `51577640367`, job `159411521536`: `completed/failure`.
  - Run `51577759115`, job `159411919382`: `completed/success`.
  - Run `51577672504`, job `159411630417`: `completed/success`.
- As duas primeiras falharam no passo de pesquisa global, depois de checkout e verificação do APKM terem passado. Os logs mostram erro de compilação de regex Python: `re.PatternError: missing ), unterminated subpattern at position 10`, causado por escaping excessivo no código do scanner. Não foi falha do APKM, do Git LFS, do JADX nem ausência de classes.
- A versão corrigida do workflow foi repetida na run `51577759115` (commit `ae948b945230c870c4575309c4950c78faa6dd1f`) e concluiu com sucesso, incluindo descompilação global, pesquisa e upload. A run `51577672504` também terminou com sucesso e publicou a extracção focada mais o scan global adicional.
- Não se devem usar os relatórios das duas runs falhadas para conclusões técnicas. As duas runs bem-sucedidas substituem-nas.

**Integridade dos artefactos**
- Run `51577759115`: artefacto `17763279608`, `mc210-global-media-provider-audit`, 67 151 bytes; SHA-256 anunciado pelo GitHub e verificado localmente: `796ef794ea1307dfd15e82390fc2c2f0103655867898774d16ebbc4803b00430`.
- Run `51577672504`: artefacto `17764163910`, `mc210-media-device-registry-audit`, 211 768 bytes; SHA-256 anunciado pelo GitHub e verificado localmente: `474943cf109554b8dfbe67fb1d4c7c519702a152b2dd83238856e3a9b787c2ff`.
- Ambos os ZIP foram descarregados, os checksums coincidem e as fontes/relatórios foram extraídos localmente.
- A descompilação global reporta 55 880 ficheiros Java. O artefacto global contém 16 fontes integrais seleccionadas, relatório JSON e TXT; o segundo contém as fontes focadas de registry/conversão e cópia do relatório global. A selecção de fontes é limitada, mas a pesquisa foi executada sobre o conjunto global descompilado.

**Descoberta decisiva: implementador e instalação de h31.a**
- O scan global identificou exactamente um implementador da interface `h31.a`: classe aninhada `cb1.v1$a`, em `cb1/v1.java`, linha 11, declarada como `class a implements h31.a`.
- Identificou também o único callsite directo do setter: `cb1.v1.a()` chama `h31.b.a(new a())` (fonte `cb1/v1.java`, linha 96). Assim, `h31.b.f159604a` é efectivamente instalado por este adapter.
- A classe `cb1.v1$a` implementa os nove métodos da interface. Todos consultam `TPStreamConnectionManager`:
  - `d(deviceId)` devolve `TPStreamConnectionManager.a(deviceId)`, isto é, o `TPMediaDevice` registado para o ID.
  - Os restantes métodos obtêm desse mesmo objecto propriedades reais, incluindo suporte de stream secundário, credenciais de partilha, disponibilidade P2P, suporte de relay, papel de utilizador e estado de existência.
  - Para subdispositivos/canais, o método de credencial pode consultar o dispositivo pai.
- O callsite de instalação não está no arranque MERCUSYS directamente: está no fim de `TPMediaKit.initSDK(Application, AppType, boolean, MediaCallBack)`, na linha 950 de `com/tplink/libmediaapi/init/TPMediaKit.java`, que chama `cb1.v1.a()`.
- A cadeia estática fica, portanto, fechada:
  `l90.d.e.run()` (tarefa de inicialização MERCUSYS previamente identificada) → `TPMediaKit.initSDK(..., AppType.MERCUSYS, ..., MediaCallBack)` → instalação do bridge `t31.a` e configuração do runtime → `cb1.v1.a()` → `h31.b.a(new cb1.v1$a())` → `h31.b.f159604a`.
- Esta descoberta corrige a lacuna registada nas secções 13.45.71–13.45.73: o provider `h31.a` não é a interface `q71.x.a), nem o bridge `t31.a); é um terceiro adapter, registado pelo próprio `TPMediaKit.initSDK`. As três interfaces continuam distintas, mas a inicialização oficial instala agora as duas pontes necessárias (`t31.a` e `h31.a`).

**Origem dos dados consultados pelo provider e condição ainda por fechar**
- `TPStreamConnectionManager` mantém um mapa concorrente de `deviceIdMD5 → TPMediaDevice` e outro de contextos `TPMediaDeviceContext`.
- `TPStreamConnectionManager.refreshDeviceList(List<TPMediaDevice>)` normaliza os IDs e actualiza esse mapa; remove os dispositivos que deixaram de constar da lista.
- `TPMediaManager.refreshDeviceList` delega nesse método.
- `MediaDeviceAPI.realRefreshDeviceList` verifica que `h31.b.f159604a` já está instalado, converte cada `MediaDevice` em `TPMediaDevice` e chama `MediaDeviceListRepository.refreshDeviceList` → `TPMediaManager.refreshDeviceList`.
- `TPIoTClientManager.F4()` e os caminhos de refresh já identificados constroem `MediaDevice` a partir de `ALCameraDevice` real e chamam `MediaDeviceAPI.refreshDeviceList`/ `loadDeviceIntoSDK`. A sequência de dados é, portanto:
  `ALCameraDevice` → `MediaDevice` → `TPMediaDevice` → `TPStreamConnectionManager` → callback `cb1.v1$a` → `h31.c`/factory SD.
- A dependência circular aparente resolve-se pela ordem: primeiro `TPMediaKit.initSDK` instala o callback `h31.a); depois o refresh da lista pode passar o gate de `MediaDeviceAPI` e popular o `TPStreamConnectionManager`; a factory SD consulta então o dispositivo real através do callback.
- Continua por provar em runtime se a tarefa `l90.d.e.run()` terminou com sucesso no Pixel, se o refresh de dispositivos da conta executou e se a MC210 concreta foi inserida no mapa antes de uma exportação SD. A auditoria é estática e não autoriza assumir que a lista esteja populada só por o provider estar instalado.

**Conclusão e próximo passo**
- A lacuna de implementação/instalação do provider `h31.a` está resolvida estaticamente: existe um implementador único e o seu registo ocorre no fim de `TPMediaKit.initSDK`, dentro do bootstrap MERCUSYS já mapeado.
- A próxima lacuna é a ordem/execução real do refresh cloud e a materialização da MC210 como `ALCameraDevice` → `MediaDevice` → `TPMediaDevice` no runtime. É necessário identificar o caminho normal de refresh após inicialização e o estado de prontidão antes de `PlaybackClipPlayViewModel.z2`/pedido SD.
- Não se deve ainda criar providers ou `TPMediaDevice` sintéticos, nem iniciar uma PoC que ignore o bootstrap oficial. Não usar classloader entre apps nem contornar o isolamento Android.
- Nenhuma app/APK foi alterada ou executada; não houve teste Pixel, pedido cloud nem exportação nesta etapa. O fallback Accessibility 0.11.11 permanece intacto.
- O próximo trabalho deve auditar a ligação temporal entre `l90.d.e.run()`, refresh `TPIoTClientManager` (`e4/d4`, `F4/l4`) e a criação do mapa `TPStreamConnectionManager`, com foco na MC210 e sem inferir a partir do catálogo REST.


### 13.45.75 — sequência temporal de inicialização e refresh do Media SDK (24-12-2026; auditoria em curso)

**Evidência estática já confirmada nas fontes integrais**
- O construtor de `TPIoTClientManager` inicializa os mapas internos vazios, resolve `TCAccountRepository` e `ThingCloudRepository` pelo contentor de dependências, regista observadores LiveData e chama `s5()`.
- `s5()` subscreve o subject `f135468h0`; os eventos são enviados por `E4()`. O observador executa `E3()`, que chama `F4()`, com debounce de 120 ms.
- `F4()` percorre o mapa `f135480o`; para cada `ALCameraDevice` que não seja dual-lens subdevice, constrói `MediaDevice` via `w1()`; no fim chama `MediaDeviceAPI.refreshDeviceList(arrayList4,...)`.
- `S2(...)`, que reconcilia dados cloud/Thing/TDP e actualiza o mapa de dispositivos, chama `E4()` no fim. O método `t1(...)` chama `S2(...)` e devolve a lista materializada.
- `e4(...)` é o caminho online: combina `L1()` (Thing/cloud), conectividade Wi-Fi e BLE; o operador `f0` reconcilia os resultados através de `t1()`; o operador `e0` actualiza a lista/estado da família. `d4(...)` é o caminho offline.
- `X3(...)` constrói explicitamente `DeviceListRefreshOptions` para `TAPO_CAMERA`, `TAPO_DOORBELL`, `KASA_CAMERA`, `MER_DOORBELL` e `MER_CAMERA`; escolhe `e4` ou `d4` consoante o estado online/offline.
- A tarefa MERCUSYS `l90.d.e.run()` chama `TPMediaKit.initSDK(..., AppType.MERCUSYS, ...)`; a instalação do provider `h31.a` ocorre no final de `initSDK`. Esta é a fase de inicialização do Media SDK, separada do refresh dos dispositivos.

**Interpretação provisória**
- A sequência interna de dados após refresh estática é: resposta cloud/Thing/TDP → `S2/t1` actualiza `f135480o` com `ALCameraDevice` reais e contextos → `E4` publica evento → `s5/E3` executa `F4` → `w1` converte para `MediaDevice` → `MediaDeviceAPI.refreshDeviceList` → `TPMediaDevice`/ `TPStreamConnectionManager`.
- A instalação de `h31.a` é condição anterior para `MediaDeviceAPI.realRefreshDeviceList` aceitar a lista. A ordem relativa de inicialização e refresh tem de ser garantida pelo lifecycle real; o código estático aqui identificado não prova a execução no Pixel.
- Ainda não está identificado, com fonte integral nesta secção, o ponto de entrada que cria/resolução de `TPIoTClientManager` e chama `X3/e4/d4` no ciclo de vida MERCUSYS sem depender de uma Home Activity. A chamada de `X3`/refresh pelo `HomeMainViewModel` já tinha sido localizada em auditoria anterior, mas falta confirmar todos os callsites e a ordem exacta.

**Auditoria global lançada**
- Workflow: `.github/workflows/mc210-media-refresh-temporal-audit.yml`.
- Commit de criação: `8be3ea4341bcbe06a6c5a993d75c3d891907128b`.
- Run: `51590527598`; job: `159454466158`; no momento desta adenda, checkout e verificação/extracção do APKM concluídos, descompilação global/pesquisa em curso.
- Objectivo: inventariar em todos os 17 DEX as chamadas a `TPIoTClientManager` (`X3/W2/e4/d4/F4/l4/w4)), `MediaDeviceAPI`, `TPMediaManager`, `TPStreamConnectionManager`, `TPMediaKit.initSDK`, `AppStartUpTaskRegistry/Executor`, `CloudEnvironmentInitTask` e `HomeMainViewModel`; extrair as fontes completas dos callsites.
- Ainda sem artefacto/checksum e sem conclusão global nesta fase. Se a run falhar, corrigir pelo erro observado e repetir; não usar ausência textual como prova de ausência de callsite.
- Nenhuma app/APK foi alterada ou executada; sem pedido cloud ou teste Pixel. Fallback Accessibility 0.11.11 preservado.


### 13.45.76 — detalhe síncrono do registo de dispositivos e gate de prontidão (24-12-2026)

- A fonte integral `TPStreamConnectionManager.refreshDeviceList(List<TPMediaDevice>)` confirma que a actualização do mapa de dispositivos é síncrona dentro da chamada: normaliza cada ID, escreve imediatamente em `f137020a` (`deviceIdMD5 → TPMediaDevice`) e remove entradas que deixaram de existir. O método devolve depois um `Single` com os contextos removidos; a escrita do mapa não fica dependente da subscrição desse resultado.
- `TPStreamConnectionManager.a(deviceId)` consulta directamente esse mapa; o adapter `cb1.v1$a.d(deviceId)` chama precisamente este método. Assim, depois de `MediaDeviceAPI.refreshDeviceList` concluir a chamada interna a `TPMediaManager.refreshDeviceList`/ `TPStreamConnectionManager.refreshDeviceList`, o provider passa a conseguir devolver o `TPMediaDevice` registado.
- `MediaDeviceAPI.realRefreshDeviceList` verifica `h31.b.f159604a` antes de converter/submeter a lista. Se o provider ainda não estiver instalado, devolve `false` e não actualiza o mapa. A ordem exigida pelo runtime é: inicialização `TPMediaKit.initSDK` → instalação `h31.a` → refresh IoT → conversão `ALCameraDevice → MediaDevice → TPMediaDevice` → actualização do mapa do stream manager.
- O construtor de `TPIoTClientManager` chama `s5()` depois de resolver os repositórios e registar observadores LiveData. `s5()` subscreve `f135468h0` com debounce de 120 ms; `E4()` publica nesse subject; o callback `E3()` chama `F4()`. `S2(...)`, que reconcilia a resposta de cloud/Thing/TDP no mapa `f135480o`, termina chamando `E4()`. Isto confirma a ligação entre a materialização dos dispositivos e o refresh Media SDK.
- A auditoria global dos callsites continua em execução na run `51590527598`, job `159454466158`; no momento desta adenda, o passo de descompilação/pesquisa ainda não tinha terminado. Sem artefacto ou checksum disponível.
- Conclusão permanece estática: a ordem interna necessária está identificada, mas ainda falta provar o ponto de entrada normal que instancia o gestor e dispara `X3/e4/d4`, bem como se esse caminho corre sem a Home Activity. Nenhuma execução no Pixel, pedido cloud ou exportação foi realizada nesta etapa.

### 13.45.77 — auditoria global da sequência temporal Media SDK ↔ sincronização IoT (24-12-2026)

**Execução, integridade e âmbito**
- Workflow: `.github/workflows/mc210-media-refresh-temporal-audit.yml`.
- Commit analisado: `8be3ea4341bcbe06a6c5a993d75c3d891907128b`.
- Run `51590527598`, job `159454466158`: `completed/success`; todos os passos, incluindo descompilação global, pesquisa e upload, concluídos.
- Artefacto `17768854288`, `mc210-media-refresh-temporal-audit`, 4 278 497 bytes.
- SHA-256 GitHub e verificado localmente: `325b5c7161a5a20a9dace937d5a25bae865a39fadfdb1d66577b0fbba6703e44`.
- ZIP descarregado para `/mnt/data/mc210-media-refresh-temporal-audit.zip`, checksum conferido e extraído em `/mnt/data/mc210_media_refresh_temporal/`.
- O artefacto contém `media-refresh-temporal-audit.json` (1 199 470 bytes), `media-refresh-temporal-audit.txt` (600 717 bytes) e fontes JADX integrais sob `classes/base/sources/`.
- Inventário: 55 880 fontes Java descompiladas, 761 ficheiros seleccionados, 290 ocorrências de chamadas a métodos/nomes pesquisados, 2 callsites de actualização MediaDevice (`refreshDeviceList` e `loadDeviceIntoSDK`) e 12 ocorrências de inicialização. O scan de nomes é amplo; as contagens não devem ser interpretadas como 290 chamadas efectivas a TPIoTClientManager.
- Análise estática dos 17 splits DEX; não executou código MERCUSYS, não fez pedidos cloud, não alterou a app/APK e não testou o Pixel.

**Bootstrap no arranque: duas tarefas distintas**
- A fonte integral `l90/d.java`, método `l(Application, lt.b)`, confirma que o contexto MERCUSYS chama `super.l`, regista cinco tarefas no executor de lifecycle e depois chama `m()` e `b()`.
- A tarefa interna `e` declara dependência de `AppContext.SPInitTask`; executa `q71.c.b(Application)`, atribui o adapter `q71.x.f185591a`, prepara cinco valores adicionais apenas quando `d.this.s()` é verdadeiro e chama `TPMediaKit.initSDK(..., AppType.MERCUSYS, ..., MediaCallBack)`.
- O registo do provider `h31.a` ocorre no final de `TPMediaKit.initSDK`, através de `cb1.v1.a()`, conforme a descoberta da secção 13.45.74. Portanto, o bootstrap Media SDK e os providers oficiais estão integrados na tarefa `e`.
- A tarefa interna `f`, denominada `RestoreCachedDeviceListTask`, declara dependências `AppEnvironmentInitTask`, `CloudEnvironmentInitTask` e `KasaConfigUtilsInitTask`. No `run()`, resolve `TPIoTClientManager`, chama `W2(j.c(), d.this.k())` e depois `c0.e().a()`.
- `TPIoTClientManager.W2(...)` verifica `cloudUserName`; se existir, chama `w4()` para restaurar dados persistidos e percorre os dispositivos já recuperados chamando `T4(...)`. Marca a lista preparada. Não chama `X3`, `e4` ou `d4` e não faz, por si só, a consulta cloud completa que materializa dispositivos novos.
- O método `l90.d.e.run()` e a tarefa `f` são tarefas distintas. Nos métodos de dependência visíveis, ambas dependem de `SPInitTask` indirectamente ou directamente, mas não foi encontrada uma dependência explícita entre `e` (Media SDK init) e `f` (restore cache). Não assumir uma ordem total entre as duas sem auditar o scheduler `gc` ou observar runtime.
- A tarefa de serviço `AppStartUpTaskExecutor`, agendada por `ru.h.l(Application)`, executa apenas as duas acções listadas em `AppStartUpTaskRegistry` (uma tarefa de serviço/feature e uma verificação condicional de feature flag). Não chama `TPIoTClientManager.X3/e4/d4` nem substitui o refresh cloud de dispositivos.

**Ponto de entrada da sincronização cloud**
- O callsite concreto de Home está em `HomeMainViewModel.s5()`: valida a conta corrente, chama `TCAccountRepository.L1()` e depois `TPHomeLoadingManager.D(H0(), j.c(), b2(), true)`.
- `HomeMainViewModel.q9()` chama `s5()`; no código analisado, `q9()` é invocado por `l7()` quando `TPIoTClientManager.l2()` ainda é null. Isto associa esse refresh ao ciclo de preparação do estado Home, e não à tarefa headless `RestoreCachedDeviceListTask`.
- `TPHomeLoadingManager.D(...)` prepara o estado de login cloud e encaminha para a sequência de carregamento Home; a sequência online usa `TPIoTClientManager.e4(...)`, enquanto o ramo offline usa `d4(...)), conforme os estados e conectividade.
- Foi também confirmado um callsite de `TPIoTClientManager.X3(...)` em `CameraPreviewViewModel`, que inicia refresh quando o fluxo de preview é activado. Outros callsites de `e4` encontrados pertencem a ecrãs/fluxos específicos (por exemplo, Camera Hub e definições de dispositivos); não são prova de um refresh global autónomo em background.
- A API `vq1.a.Companion.d()` também encapsula uma chamada a `TPHomeLoadingManager.D(...)`, mas a pesquisa global desta run não estabeleceu um callsite concreto que a invoque. Não assumir que esta função é executada no arranque sem encontrar o seu chamador.
- Resultado: há recuperação automática de cache no arranque, mas a pesquisa cloud que completa/actualiza a lista é accionada pelos fluxos Home/preview e por outros fluxos de UI identificados. Esta auditoria não encontrou um ponto de entrada headless demonstrado que invoque `X3/e4/d4` como parte do arranque normal.

**Sequência de dados e gate Media SDK**
- Após sincronização cloud/Thing/TDP, `TPIoTClientManager.S2/t1` reconcilia e materializa os dispositivos no mapa interno como objectos reais (incluindo `ALCameraDevice` quando os DTOs os classificam como câmaras).
- `S2(...)` publica `E4()`; o subject observado por `s5()` no construtor de `TPIoTClientManager` desencadeia `E3()` após debounce de 120 ms.
- `E3()` chama `F4()`. Este método percorre o mapa, converte câmaras não dual-lens-subdevice por `w1(ALCameraDevice)` e chama `MediaDeviceAPI.refreshDeviceList(...)`. O callsite foi confirmado na fonte integral `TPIoTClientManager.java`, linha 1955.
- O segundo callsite global é `TPIoTClientManager.l4()`, que percorre o mapa já povoado, converte as câmaras e chama `MediaDeviceAPI.loadDeviceIntoSDK(...)` (linha 4468). O callback `MediaCallBack.reloadDeviceFromMemoryToSDK()` de `l90.d` delega em `l4()`; portanto, é um caminho de recarga do que já existe em memória, não de descoberta cloud.
- O mapa `TPStreamConnectionManager` só é actualizado depois da conversão `ALCameraDevice → MediaDevice → TPMediaDevice`. O provider `h31.a` consulta esse mapa. Mantém-se a ordem lógica já documentada: `TPMediaKit.initSDK/provider` → refresh MediaDevice → registo TPMediaDevice → factory/pedido SD.
- A recuperação `W2/w4/T4` pode preparar contextos IoT a partir de cache; se a lista restaurada desencadear eventos de actualização noutro caminho, isso terá de ser confirmado em runtime. O corpo de `W2` analisado não chama directamente `F4` nem `MediaDeviceAPI`; não afirmar que a cache, isoladamente, garante o registo no `TPStreamConnectionManager`.

**Conclusão técnica**
- O bootstrap MERCUSYS inicializa o motor Media SDK e os providers oficiais sem exigir a Home Activity, mas a tarefa de arranque identificada para dispositivos limita-se a restaurar a cache.
- A sincronização cloud que cria/actualiza a lista de dispositivos é observada em pontos de entrada ligados ao Home e a fluxos de preview/definições. Não foi demonstrado um refresh cloud completo headless e independente da UI.
- Existe uma possível janela de ordem entre a tarefa `e` (initSDK/provider) e a tarefa `f` (restore cache), porque não foi encontrada dependência explícita entre ambas. O scheduler e a execução real ainda têm de ser auditados antes de desenhar uma integração.
- A conclusão não é que o motor SD exija necessariamente abrir a Home Activity em todos os cenários; é que o caminho oficial estático actualmente demonstrado para sincronizar a lista cloud é accionado por ViewModels/fluxos de UI, enquanto o caminho de arranque sem UI restaura cache.
- Não houve teste no Pixel nem pedido de exportação nesta etapa. O fallback Accessibility 0.11.11 mantém-se intacto; nenhuma APK foi alterada.

**Próxima investigação concreta**
1. Auditar o scheduler `gc` (dependências, ordem, execução e conclusão das tarefas `e` e `f`) para determinar se `TPMediaKit.initSDK` pode terminar depois de `W2` e como o runtime recupera essa condição.
2. Seguir todos os chamadores de `HomeMainViewModel.l7/q9/s5`, `TPHomeLoadingManager.D`, `vq1.a.Companion.d()` e `CameraPreviewViewModel.X3` para fechar os pontos de entrada reais e eventuais caminhos de background.
3. Determinar se existe um mecanismo suportado de refresh cloud em background no SDK (por exemplo, serviço/receiver/work task) que não dependa de criar HomeMainViewModel; não iniciar uma PoC até localizar esse método e as suas pré-condições.
4. Preservar a distinção entre restaurar cache e sincronizar cloud; não fabricar `ALCameraDevice`, `MediaDevice`, `TPMediaDevice`, `WifiCameraParam` ou capacidades.
5. Manter este ficheiro como único documento-mestre. Sem alterações à APK ou ao fallback Accessibility 0.11.11 nesta etapa.

### 13.45.78 — auditoria dirigida do scheduler de tarefas de arranque (24-12-2026; em curso)

- A leitura das fontes integrais de `AppContext` e `l90.d` mostrou que as tarefas `e` (init Media SDK) e `f` (restore cache) são registadas no executor `gc.f`, mas a classe do scheduler e as regras de ordenação/dependências não ficaram incluídas no artefacto anterior.
- O método base `AppContext.l(Application, lt.b)` cria o executor por `gc.f.h()`, chama `gc.f.e(Application)`, regista tarefas base e chama `m()`. O contexto MERCUSYS acrescenta `e,c,g,f,C0725d` e chama `m()`/ `b()`.
- A tarefa `e` de `l90.d` declara dependência de `SPInitTask`; a tarefa `f` declara dependências de `AppEnvironmentInitTask`, `CloudEnvironmentInitTask` e `KasaConfigUtilsInitTask`. Não foi localizada uma dependência explícita `e → f` ou `f → e`.
- Foi ampliado o workflow `.github/workflows/mc210-media-refresh-temporal-audit.yml` para incluir todas as fontes JADX sob `gc/`, bem como as fontes integrais de `AppContext`, `l90.d` e `AppStartUpTaskExecutor/Registry`.
- Commit da ampliação: `f53e2f598b90324c72236f3a4d67e13b5ce66851`.- Nova run automática: `51602579002`, job `159494725551`; estado consultado: `in_progress`, checkout em curso, sem artefacto ainda.
- Objectivo: confirmar se as classes `gc.f/gc.c/gc.b` estão incluídas no APKM, extrair a implementação do scheduler e determinar se as dependências definem ordenação, concorrência, retries e conclusão das tarefas. A auditoria também deve validar a ordem relativa entre inicialização do Media SDK e restauração da cache.
- Não interpretar a ausência de fontes `gc/` no artefacto anterior como ausência dessas classes na APKM: a primeira auditoria só copiava os 761 ficheiros seleccionados por tokens e não extraía o pacote do scheduler.
- Nenhuma app/APK foi alterada ou executada; sem teste Pixel, pedido cloud ou exportação. Fallback Accessibility 0.11.11 intacto.
- Próxima acção: consultar run/job/steps; quando concluir, descarregar o artefacto, verificar SHA-256 e inspeccionar as fontes `gc/` e o grafo de tarefas. Se o scheduler estiver numa dependência externa não incluída no APKM, registar isso como limitação e seguir o comportamento através dos callsites/callbacks, sem assumir uma ordem.
### 13.45.79 — validação do artefacto ampliado e correcção do selector de scheduler (24-12-2026)

**Artefacto da segunda execução**
- Run `51602579002`, job `159494725551`: `completed/success`.
- Artefacto `17774078660`, 4 439 173 bytes; SHA-256 `329518d564104139f96328992647a0e82cf374e82a466571568ba74728b2cd47`, conferido localmente.
- ZIP extraído em `/mnt/data/mc210_media_refresh_temporal2/`.- O JSON confirma 55 880 fontes Java, 835 fontes seleccionadas, 290 ocorrências de referências a métodos/nomes pesquisados, 2 callsites MediaDevice e 12 ocorrências de inicialização.
- A tentativa de incluir scheduler continuou incompleta por erro no selector: os caminhos relativos são prefixados por `base/sources/`, logo `rel.startswith("gc/")` não seleccionava `base/sources/gc/...`. A ausência de fontes `gc` no ZIP desta execução não demonstra ausência das classes no APKM.
- Correcção: selector agora testa `"/gc/" in rel`, preservando o caminho completo. Commit `596b4a83d0d381cce621091fe2249fba8fb3bd9a`.
- Nova run automática `51608802047`, job `159515594026`; na última consulta encontrava-se `in_progress`, ainda no checkout. Sem artefacto disponível. Aguardar conclusão e validar o novo ZIP antes de interpretar o scheduler.

**Descoberta adicional: callback de reload**- Na fonte integral `TPMediaKit.java`, o adaptador interno que implementa `t31.a` encaminha `reloadDeviceFromMemoryToSDK()` para o `MediaCallBack` passado a `TPMediaKit.initSDK`. Se callback ausente, devolve `false`.
- Na fonte integral `l90/d.java`, o callback MERCUSYS implementa esse método como `TPIoTClientManager.l4()`.
- A pesquisa global desta execução encontrou apenas o override em `l90/d.java` e o forwarding no adaptador `TPMediaKit.java`; não encontrou um chamador Java adicional que permita identificar o gatilho.
- `l4()` percorre o mapa IoT já existente, converte câmaras em `MediaDevice` e chama `MediaDeviceAPI.loadDeviceIntoSDK`. Não inicia sincronização cloud nem cria a lista de dispositivos. Portanto, este callback é uma via de recarga cache/memória, não a solução para materializar a MC210 quando o mapa está vazio.
- A invocação do callback pode ser solicitada pela camada Media SDK/native bridge; a fonte Java analisada não permite afirmar quando ou em que condições o faz. Não assumir que ocorre automaticamente no arranque.
- O caminho de arranque MERCUSYS chama `super.l`, que cria `gc.f` via `gc.f.h()`, regista tarefas base, e depois o contexto `l90.d` regista `e,c,g,f,C0725d`, chamando `m()` e `b()`. Sem fonte do scheduler `gc.f/gc.c`, ainda não se pode inferir ordem, concorrência, retries ou semântica de espera destas chamadas.
**Limites**
- Nenhuma app/APK executada ou alterada; nenhuma chamada cloud nem exportação; sem teste Pixel nesta etapa.
- Fallback Accessibility 0.11.11 intacto.
- Próximo passo: analisar fontes `base/sources/gc/` do artefacto da run `51608802047`; se não existirem, identificar o módulo/split que fornece as classes ou obter a sua implementação por DEX. Depois fechar as regras do scheduler e relacioná-las com a ordem `TPMediaKit.initSDK` ↔ `RestoreCachedDeviceListTask`.

### 13.45.80 — scheduler gc: dependências, concorrência e janela de inicialização Media SDK ↔ cache (24-12-2026)

**Execução, integridade e âmbito**
- Workflow: `.github/workflows/mc210-media-refresh-temporal-audit.yml`.
- Commit analisado: `596b4a83d0d381cce621091fe2249fba8fb3bd9a`.- Run `51608802047`, job `159515594026`: `completed/success`; todos os passos, incluindo descompilação e upload, concluídos.
- Artefacto `17778001388`, `mc210-media-refresh-temporal-audit`, 4 450 877 bytes.
- SHA-256 GitHub e verificado localmente: `f5ccf4a8dee9f3a8fed30eaf6382c22656e16266660d0ed5147ed96bbc9086ff`.
- ZIP descarregado para `/mnt/data/mc210-media-refresh-temporal-audit.zip`, checksum conferido e extraído em `/mnt/data/mc210_media_refresh_temporal3/`.
- O artefacto contém agora as fontes `gc/a.java`, `gc/b.java`, `gc/c.java`, `gc/d.java`, `gc/f.java`, `gc/g.java`, bem como fontes integrais de `AppContext`, `l90/d` e `KasaUIModuleUtils`. A correcção do selector `"/gc/" in rel` resolveu a omissão anterior.
- Análise estática dos 17 splits DEX; não executou código MERCUSYS, não fez pedidos cloud, não alterou a app/APK e não testou o Pixel.
**Semântica efectiva do dispatcher**
- `gc.f` é o `TaskDispatcher`; `gc.c` é a classe-base `Task`; `gc.g` é o `TaskRunnable`; `gc.a` fornece os executores.
- `gc.f.m()` exige a main thread, ordena a lista de tarefas através de `hc.b.c(...)`, cria um `CountDownLatch` para as tarefas que declaram `c() == true`, submete as tarefas assíncronas e executa depois, sequencialmente na main thread, as tarefas que declaram `h() == true`.
- A submissão assíncrona não é uma execução serial. Para cada tarefa com `h() == false`, `gc.f.l()` chama `task.g().submit(new TaskRunnable(...))`. O executor predefinido de `gc.c.g()` é o cached thread pool `gc.a.c()`; algumas tarefas substituem-no explicitamente.
- `gc.g.run()` aplica a prioridade de thread `task.f()`, marca a tarefa como iniciada, espera no latch das dependências com `task.o()`, executa `run()` e, no fim, assinala a conclusão e liberta as tarefas dependentes através de `TaskDispatcher.j()`.- `gc.c.a()` declara as classes de que a tarefa depende. O construtor de `gc.c` cria um `CountDownLatch` com o número dessas dependências. O dispatcher regista os dependentes; quando uma tarefa predecessora termina, chama `i()` em cada dependente, decrementando o respectivo latch. A tarefa dependente só prossegue quando o latch chega a zero.
- `gc.c.c()` não é a flag de execução em main thread: determina se a tarefa conta para o latch de espera global de arranque. `gc.c.h()` determina execução na main thread. `gc.c.f()` é a prioridade de processo; `gc.c.g()` escolhe o executor.
- `gc.f.b()` espera apenas as tarefas contabilizadas por `c() == true`, com timeout `WorkRequest.MIN_BACKOFF_MILLIS` (10 000 ms). Em caso de timeout, regista o timeout e define a flag global de arranque; não cancela nem aguarda indefinidamente as tarefas restantes.
- `gc.g.run()` apanha `Exception` lançada por `task.run()`, regista-a, mas continua para marcar a tarefa como concluída e libertar dependentes. Não existe retry neste dispatcher. Assim, uma dependência pode ser considerada satisfeita mesmo que o seu método `run()` tenha terminado com uma `Exception`; não confundir satisfação do latch com sucesso funcional. A captura não abrange `Error`.
- Se a espera de dependências for interrompida, `gc.c.o()` regista a interrupção e regressa; `gc.g.run()` continua para executar a tarefa. Também aqui não existe cancelamento automático.
- O artefacto inclui `hc.b` (`TaskSortUtils`), que constrói o grafo de dependências e produz uma lista ordenada; a classe auxiliar `hc.a` usada pelo algoritmo de ordenação não foi seleccionada no ZIP. Por isso, não atribuir uma ordem total/tie-break exacta à lista. A garantia relevante para a concorrência vem dos latches de dependência em `gc.c/gc.f/gc.g`, não da posição da tarefa na lista.
**Aplicação ao arranque MERCUSYS**
- A tarefa `l90.d.e` (inicialização Media SDK) declara apenas dependência de `AppContext.SPInitTask`; tem `c() == true), `h() == false), prioridade predefinida 10 e usa o executor cached pool predefinido. No seu `run()`, executa `q71.c.b(Application)`, atribui `q71.x.f185591a`, e chama `TPMediaKit.initSDK(..., AppType.MERCUSYS, ..., MediaCallBack)`. O provider `h31.a` é instalado no fim do `initSDK`, conforme auditorias anteriores.
- A tarefa `l90.d.f` (`RestoreCachedDeviceListTask`) declara dependências `AppEnvironmentInitTask`, `CloudEnvironmentInitTask` e `KasaConfigUtilsInitTask). Não substitui `c()`, `h()) ou `g()`; por herança, `c() == false), `h() == false) e usa o cached pool. O seu `run()` resolve `TPIoTClientManager`, chama `W2(j.c(), d.this.k())) e depois `c0.e().a()`.
- `AppContext.SPInitTask` declara `c() == true) e prioridade -2. `AppEnvironmentInitTask` declara `c() == true). `CloudEnvironmentInitTask` depende de `SPInitTask` e `AppEnvironmentInitTask`, declara `c() == true) e prioridade 0. `KasaConfigUtilsInitTask` depende de `AppEnvironmentInitTask` e `SPInitTask`, declara `c() == true), prioridade -2 e usa o executor fixo `gc.a.b()`.
- O grafo explícito estabelece que `e) pode começar depois de `SPInitTask`; `RestoreCachedDeviceListTask` só pode começar depois de AppEnvironment, CloudEnvironment e KasaConfig terminarem. **Não existe dependência declarada entre `e) (initSDK/provider) e `f) (restore cache).**- Como ambas são submetidas como tarefas assíncronas, a ordenação da lista não cria uma barreira entre elas. A tarefa `e) pode executar em paralelo com AppEnvironment/CloudEnvironment/KasaConfig; a tarefa `f) pode começar logo que as suas três dependências estejam satisfeitas, independentemente de `e) já ter concluído. Logo, o código não garante que o provider `h31.a` esteja instalado antes de `W2()`/recuperação de cache.
- A chamada posterior `gc.f.b()` espera tarefas com `c() == true), incluindo `e), mas `RestoreCachedDeviceListTask` tem `c() == false) e não integra esse latch global. A chamada pode regressar depois de `e) terminar (ou após timeout), sem esperar pela conclusão de `f). As dependências de `f` são barreiras locais; não a tornam parte do latch global.
- Isto confirma uma janela real de concorrência estática entre instalação do provider e recuperação da cache, e confirma que a recuperação pode continuar depois do ponto em que o dispatcher termina a espera global. Não prova que a corrida ocorra no Pixel, nem que `W2()` tente actualizar o Media SDK antes de o provider existir. A ordem efectiva depende do escalonamento e dos tempos de execução.

**Implicações e correcções de interpretação**
- A conclusão da secção 13.45.77 fica agora refinada: não é apenas que faltava conhecer o scheduler; o scheduler foi identificado e **não impõe uma ordem `initSDK → RestoreCachedDeviceListTask`**. A independência é explícita no grafo de dependências e as duas tarefas são assíncronas.- `RestoreCachedDeviceListTask` continua a restaurar cache através de `W2/w4/T4`; não foi demonstrado que faça sync cloud completo `X3/e4/d4), nem que materialize uma lista nova para a MC210.
- O facto de `TPMediaKit.initSDK` ser contado na espera global melhora a probabilidade de o provider estar pronto quando o método de lifecycle regressa, mas não garante que a tarefa `f` tenha terminado nem que um refresh MediaDevice posterior já tenha sido efectuado.
- O dispatcher não fornece retry automático para tarefas que lançam `Exception`; o estado de dependência é libertado mesmo nesses casos. Uma integração independente não deve copiar esta semântica sem registar separadamente sucesso/falha e implementar retries idempotentes.
- O código de ordenação `hc.b` foi obtido, mas a classe auxiliar `hc.a` não está no artefacto seleccionado. Não usar a ordenação impressa/prevista para afirmar uma sequência determinística entre tarefas sem essa classe ou logs runtime.

**Próxima investigação concreta**1. Seguir os callsites reais de `HomeMainViewModel.l7/q9/s5`, `TPHomeLoadingManager.D), `vq1.a.Companion.d()) e `CameraPreviewViewModel.X3), incluindo quem os chama e se algum caminho é iniciado por lifecycle/receiver sem UI.
2. Identificar se a inicialização `TPMediaKit.initSDK) ou o callback `reloadDeviceFromMemoryToSDK()` podem ser usados como barreira suportada antes do refresh IoT; não assumir que o callback é chamado automaticamente.
3. Determinar se existe método oficial headless para sincronizar a MC210 e alimentar `TPIoTClientManager`/Media SDK, ou se o caminho suportado exige o refresh cloud do Home. Só depois desenhar uma PoC mínima.
4. Preservar o fallback Accessibility 0.11.11 e os dois testes end-to-end comprovados. Não executar classes MERCUSYS por classloader, não fabricar providers/dispositivos/parametrização e não criar APK PoC nesta fase.
5. Manter este ficheiro como único documento-mestre. Esta secção regista o artefacto, checksum, regras do scheduler, limitações e ponto exacto de retoma.
**Estado da aplicação**
- Nenhuma alteração à app/APK nesta etapa; nenhuma chamada cloud, exportação ou teste Pixel.
- Fallback Accessibility 0.11.11 intacto. A integração directa do motor SD continua a ser a arquitectura-alvo, ainda sem PoC runtime.


### 13.45.81 — callsites concretos dos refreshes Home e Preview; auditoria global headless em curso (24-12-2026)
**Caminho Home — callsite confirmado**
- Fontes integrais inspeccionadas no artefacto `17778001388`: `HomeFragmentV2.java`, `HomeMainViewModel.java`, `TapoHomeViewModelFactory.java` e `TPHomeLoadingManager.java`.
- `HomeFragmentV2.onCreateView()` cria `HomeMainViewModel` por `ViewModelProvider.get(HomeMainViewModel.class)` (fonte JADX, linha 5438). A factory `TapoHomeViewModelFactory` instancia `new HomeMainViewModel(AppContext.f109920b)`.
- O construtor de `HomeMainViewModel` chama `l7()` depois de resolver o `TPIoTClientManager`. Se `TPIoTClientManager.l2()` devolver null, `l7()` chama `q9()`, que chama `s5()`.
- `s5()` verifica se existe informação de conta válida em memória/cache (`t7())); se existir, chama `TCAccountRepository.L1()` e `TPHomeLoadingManager.D(account, connectivity, ..., true)`.- `TPHomeLoadingManager.D()` define o estado cloud, agenda o fluxo de inicialização e chama `K()`. O caminho online executa `TPIoTClientManager.v4(...)` e depois `x2(connectivity)`; `x2()` inicia a sequência completa de obtenção/reconciliação de dispositivos (cloud/Thing, BLE/TDP), enquanto o ramo offline usa `w2()`. Portanto, o refresh que materializa dispositivos é accionado durante a criação do ViewModel da Home, que por sua vez é criado pelo fragmento de UI.
- `HomeFragmentV2.onCreateView()` é assim um ponto de entrada real e concreto para o refresh cloud, mas depende da criação da Home UI e da validade da conta em cache. Não é um trigger headless demonstrado.

**Caminho Preview — callsite confirmado**
- `TapoCameraPreviewFragment.rg()` obtém `CameraPreviewViewModel`; o método público `b3()` chama `e3(0)`, que agenda imediatamente o refresh e usa `CameraPreviewViewModel.f3()` para invocar `TPIoTClientManager.X3(...)`.
- `TapoCameraPreviewFragment.onResume()` chama `Qf().b3()`; o caminho também é chamado quando o separador volta a ficar visível, após mudança de rede enquanto o fragmento está RESUMED, e por pull-to-refresh. `onPause()` e a mudança para estado oculto cancelam o timer através de `K3()`.
- O refresh Preview é, portanto, igualmente dependente de um ecrã/fragmento activo. O timer/retry associado não transforma o caminho em serviço de arranque headless.

**Utilitário MTAPI e ciclo Application**
- `vq1.a.Companion.d()` existe e chama directamente `TPHomeLoadingManager.D(...)`, mas a pesquisa manual nos 845 ficheiros seleccionados do artefacto não encontrou um chamador dessa função. Isto não é prova de ausência no APK inteiro; aguarda-se o scan global dedicado.
- `com.tplink.mercusys.component.core.lifecycle.AppContext.onCreate()` chama `l()`, depois `vq1.a.g(this, b81.a.i(), WelcomeActivity.class)` e instala outros delegates. O caminho de inicialização da Application configura o contexto e a classe inicial `WelcomeActivity`; não foi identificado nesse método um callsite de `TPHomeLoadingManager.D`, `HomeMainViewModel` ou `TPIoTClientManager.X3/e4/d4`.
- A existência do helper MTAPI não basta para concluir que é chamado no arranque; só um callsite concreto ou execução observada o demonstrará.

**Auditoria global específica lançada**
- Novo workflow: `.github/workflows/mc210-headless-refresh-entrypoint-audit.yml`.
- Commit do workflow: `b787d5de099ca5c7b529a52caa63f7ae39582d73`.
- Run `51643029239`, job `159630132539), nome `MC210 Headless Device Refresh Entrypoint Audit`.
- Estado observado: `in_progress`; checkout em execução, ainda sem artefacto.
- Objectivo: varrer todas as fontes Java descompiladas nos 17 splits, localizar callsites exactos de `TPHomeLoadingManager.D`, `vq1.a.Companion.d()`, construção/obtenção de `HomeMainViewModel`, chamadas `CameraPreviewViewModel.b3/X3`, e eventuais triggers em `BroadcastReceiver`, `JobIntentService`, WorkManager ou tarefas de arranque. O artefacto inclui as fontes completas dos callers relevantes e um inventário de correspondências.
- O scan foi desenhado para evitar interpretar a ausência em fontes seleccionadas como ausência no APK completo. Ainda não há resultado; não assumir sucesso nem ausência de callsites.

**Conclusão provisória**
- Dois caminhos de refresh completos foram ligados a pontos de entrada UI: Home (`HomeFragmentV2 → HomeMainViewModel → TPHomeLoadingManager.D → TPIoTClientManager.x2/w2`) e Preview (`TapoCameraPreviewFragment.onResume → CameraPreviewViewModel.b3 → TPIoTClientManager.X3`).
- O caminho Application arranca o contexto, Media SDK e restauração de cache; a evidência actualmente inspeccionada não mostra que dispare por si só o refresh cloud completo.
- A pergunta de headless não está encerrada até terminar a repetição corrigida `51648492516` e inspeccionar o resultado global. A primeira run `51643029239` falhou por regex mal escapada; ver secção 13.45.82.

**Estado e próxima acção**
- Nenhuma app/APK foi alterada ou executada; nenhuma chamada cloud nem exportação; sem teste Pixel nesta etapa.
- Fallback Accessibility 0.11.11 intacto.
- Próximo passo: acompanhar a run corrigida `51648492516`; descarregar e verificar o artefacto; validar os callsites exactos e triggers headless; acrescentar nova adenda a este mesmo documento.


### 13.45.82 — falha e correcção do scan headless; repetição em curso (24-12-2026)

**Diagnóstico da execução falhada**
- Run original: `51643029239`; job `159630132539`; commit `b787d5de099ca5c7b529a52caa63f7ae39582d73`.
- Estado final: `completed/failure`. Checkout e verificação/extracção APKM passaram; falhou apenas o passo `Decompile and locate every refresh entrypoint`; upload foi ignorado.
- Logs: APKM SHA-256 `fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2` confirmado; JADX 1.5.1 descarregado; a falha ocorreu ao compilar a expressão regular Python, com `re.PatternError: unbalanced parenthesis at position 51`.
- Causa exacta: o YAML guardava escapes duplicados em raw strings Python, por exemplo `\\\\s`, `\\\\)` e `\\\\(`; isto fazia a regex interpretar as barras como literais e desbalanceava o agrupamento. A falha não é causada pela APKM, splits, JADX ou código MERCUSYS.
- O passo de descompilação usa `|| true` por APK; esta tolerância é pré-existente e significa que o relatório deve ser validado também pelo número de fontes e inventário, não apenas pelo exit code.

**Correcção aplicada**
- Workflow: `.github/workflows/mc210-headless-refresh-entrypoint-audit.yml`.
- Todas as sequências de duas barras invertidas no script foram normalizadas para o escape Python pretendido, incluindo padrões regex, normalização de paths e terminadores de linha.
- Commit correctivo: `7577e0e153b7352793b8dc48d0674517a5cd952c`; content SHA do ficheiro workflow `079d9f462f1069f65c279ae054f7db3482c5c300`.
- Verificação antes do commit: a regex principal passou a conter `\\s` (uma barra no source Python) e foi confirmada a ausência do padrão duplicado `\\\\s`.
- Não houve alteração à APK nem aos fontes MERCUSYS.

**Repetição**
- Nova execução automática: run `51648492516`, workflow `MC210 Headless Device Refresh Entrypoint Audit`, run number 2.
- Job `159648322339`.
- Último estado consultado: `in_progress`; checkout em execução, ainda sem conclusão nem artefacto.
- A repetição usa o commit correctivo `7577e0e153b7352793b8dc48d0674517a5cd952c`.
- Não declarar auditoria concluída até o job terminar e o artefacto ser descarregado, verificado por SHA-256 e inspeccionado.

**Estado**
- A falha foi isolada e corrigida; repetição lançada automaticamente pelo push do workflow.
- Sem teste Pixel, execução de código MERCUSYS, pedido cloud ou exportação nesta etapa.
- Fallback Accessibility 0.11.11 intacto.
- Retomar consultando run `51648492516` / job `159648322339`; em sucesso, obter artefacto, verificar checksum, inspeccionar JSON/TXT e fontes, e registar resultados numa nova secção deste mesmo documento.

### 13.45.83 — auditoria global dos pontos de entrada headless: resultado validado (24-12-2026)

**Execução, integridade e cobertura**
- Workflow: `.github/workflows/mc210-headless-refresh-entrypoint-audit.yml`.
- Commit correctivo analisado: `7577e0e153b7352793b8dc48d0674517a5cd952c`.
- Run `51648492516`, job `159648322339`: `completed/success`; todos os passos, incluindo verificação/extracção do APKM, descompilação e upload, concluídos.
- Artefacto `17794470361`, `mc210-headless-refresh-entrypoint-audit`, 4 534 179 bytes.
- SHA-256 do ZIP publicado pelo GitHub e verificado localmente: `3128e940f3af330929b07618a7bef7f1a8c9df19a2d20e81d9307bc55ba9560a`.
- ZIP descarregado para `/mnt/data/mc210-headless-refresh-entrypoint-audit.zip`, checksum coincidente; extraído em `/mnt/data/mc210_headless_audit/`.
- O JSON regista 55 880 ficheiros Java descompilados e 800 fontes seleccionadas, com inventário SHA-256 individual. A APKM foi verificada pelo SHA-256 conhecido e os 17 splits foram extraídos.
- Limite de cobertura: o loop JADX usa `|| true` por APK; por isso, a contagem demonstra o universo que o JADX conseguiu produzir, não prova isoladamente que cada split foi descompilado sem qualquer erro. As classes críticas Home, Preview, Application, MTAPI e startup/headless estão presentes no artefacto.
- Auditoria estática; não executou código MERCUSYS, não fez pedidos cloud, não alterou a app/APK e não testou o Pixel.

**Resultado principal — não foi encontrado refresh cloud completo headless**
- A pesquisa global encontrou apenas um callsite directo de `TPHomeLoadingManager.D(...)`: `vq1/a.java`, linha 120, dentro de `vq1.a.Companion.d()`.
- A classe `vq1.a` é o helper MTAPI. O seu método `Companion.d()` obtém `TPHomeLoadingManager`, a conta cloud corrente e conectividade, e chama `D(..., true)`. O método é funcionalmente um atalho para o mesmo refresh Home, não uma implementação de refresh autónomo independente.
- A pesquisa de referências exactas a `vq1.a.INSTANCE.d()` / `vq1.a.Companion.d()` nos ficheiros seleccionados não encontrou chamador. As referências concretas a `vq1.a.INSTANCE` que foram inspeccionadas chamam outros métodos: `m(RemoteMessage)`, `h()`, `f(...)`, `q(...)`, `r()`, `l(...)`, `k(...)), etc. Não foi demonstrado que o helper `d()` seja invocado por Application, Receiver, JobIntentService, WorkManager ou StartupTask.
- Cuidado com os contadores automáticos do relatório: `mtapi_companion_d` (63), `preview_refresh_b3` (348), `preview_refresh_x3` (233) e `headless_trigger` (212) são pesquisas lexicais demasiado genéricas. Em particular, `a.INSTANCE.d()` apanha métodos `d()` de classes sem relação com MTAPI, e `.b3()`/`.X3()` apanha inúmeros métodos de outros domínios. Estes números não representam 63/348/233/212 chamadas funcionais. A conclusão foi feita pela inspecção das fontes e dos callsites concretos, não pela contagem bruta.
- O caminho Home já estabelecido na secção 13.45.81 mantém-se: `HomeFragmentV2` cria `HomeMainViewModel`; o seu ciclo inicial chama `TPHomeLoadingManager.D()`, que desencadeia o refresh cloud/IoT completo. É um caminho dependente da UI.
- O caminho Preview também permanece dependente do fragmento activo: `TapoCameraPreviewFragment` chama `CameraPreviewViewModel.b3()`, que chama `TPIoTClientManager.X3(...)`. A pesquisa global não revelou um caller headless desse fluxo.

**Componentes headless encontrados — e porque não resolvem a lacuna**
- Existe um executor de tarefas de arranque real: `ru.h.l(Application)` chama `AppStartUpTaskExecutor.j(application)`. O serviço é um `AppJobIntentService` e executa as tarefas de `AppStartUpTaskRegistry.b(context)` num executor em background.
- A registry contém duas tarefas concretas: (1) uma tarefa de configuração de efeitos de iluminação; (2) uma tarefa condicional de configuração de Lighting Effects através de `wr1.a`, `wr1.b` e do repositório `com.tplink.hellotp.domain.lightingeffects.e`. Não chama `TPHomeLoadingManager.D`, `TPIoTClientManager.X3/e4/d4`, `W2` nem a reconciliação de dispositivos. Logo, o executor headless de arranque existe, mas não é um ponto de sync da MC210.
- Foi encontrado `PersonDetectionEnableWorker` (WorkManager), mas a sua função é alterar a configuração de detecção de pessoas num `DeviceContext` fornecido nos dados de entrada e obter a resposta IoT. Não executa descoberta/listagem cloud de câmaras nem refresh do mapa global de dispositivos.
- Os BroadcastReceivers e serviços Firebase/AndroidX detectados incluem componentes de rede, BLE, boot/geofence, notificações, WorkManager e bibliotecas. A existência de um receiver ou worker não prova sincronização IoT. Nos caminhos concretos inspeccionados não foi encontrado um que invoque o refresh cloud completo da MC210.
- O handler Firebase `gm1.f` encaminha certas mensagens para `vq1.a.INSTANCE.m(remoteMessage)`; esse método encaminha para `TapoFirebaseMessagingService`. É processamento de notificações, não o método MTAPI `Companion.d()` nem o refresh Home.
- A inicialização da Application continua a preparar o contexto cloud, inicializar o Media SDK e restaurar cache conforme secções 13.45.64–13.45.80. A restauração `W2/w4/T4` não equivale a uma nova sincronização cloud completa; a auditoria actual não altera essa distinção.

**Conclusão técnica consolidada**
- Até à evidência estática disponível, os caminhos conhecidos que materializam/reconciliam a lista cloud de dispositivos são acionados pela Home ou pelo Preview, ambos dependentes de UI. O helper MTAPI que chama o mesmo gestor Home não tem caller directo identificado.
- Existe trabalho headless no arranque, mas as tarefas concretas inspeccionadas são de iluminação/serviços auxiliares; não constituem um caminho alternativo para povoar `TPIoTClientManager` com a MC210.
- Portanto, não há actualmente fundamento para construir a PoC directa SD assumindo que basta inicializar a Application e esperar que a MC210 apareça no mapa IoT/Media SDK. A lacuna é a obtenção oficial de um `ALCameraDevice`/contexto real da MC210 e o refresh do mapa em modo headless, sem abrir Home/Preview.
- Isto é uma conclusão sobre o código estático auditado, não uma prova matemática de inexistência de qualquer caminho por reflexão, código nativo ou callback externo. Não foram executados testes runtime para observar se algum serviço inicia indirectamente a Home ou se a câmara já está em cache no Pixel.

**Próxima etapa técnica**
1. Fazer auditoria DEX dirigida aos callsites exactos dos métodos `TPHomeLoadingManager.D`, `TPIoTClientManager.X3/e4/d4/x2` e `TPMediaKit.initSDK`, incluindo referências de método, lambdas, reflection strings e manifest components. A auditoria JADX actual é útil para localizar fontes, mas alguns contadores lexicais são demasiado abrangentes.
2. Seguir o executor headless `AppStartUpTaskExecutor` e todos os seus callsites/manifest declarations apenas para fechar se existe algum outro registo de tarefas não visível na registry extraída; não presumir que existe.
3. Avaliar uma alternativa headless suportada para obter ThingInfo/ThingDevice, enriquecer CameraComponent, reconciliar `ALCameraDevice` e carregar `MediaDevice` no provider `h31.a`, sem fabricar modelos nem contornar o isolamento Android.
4. Não iniciar ainda PoC Android/runtime nem sintetizar providers/dispositivos. Não usar classloader para executar código MERCUSYS.
5. Preservar integralmente o fallback Accessibility 0.11.11 e os dois testes end-to-end comprovados. Nenhuma alteração à APK nesta auditoria.

**Estado e documento de retoma**
- Esta adenda foi acrescentada ao presente ficheiro-mestre; não foi criado relatório autónomo.
- Estado actual: integração directa do motor SD continua a ser a arquitectura-alvo, sem PoC runtime; fallback Accessibility 0.11.11 continua comprovado pelos dois testes anteriores.
- Próximo ponto exacto: auditoria DEX dirigida de referências exactas e análise de manifest/callsites do executor headless, antes de qualquer implementação.

### 13.45.84 — nova auditoria DEX/callsites exactos lançada; correcção preventiva das regex (24-12-2026)

**Motivo**
- A auditoria 13.45.83 demonstrou que vários contadores lexicais eram demasiado abrangentes: `.b3()`, `.X3()`, `a.INSTANCE.d()` e `onReceive()` não identificam por si só o domínio funcional nem um trigger de sincronização.
- Para evitar falsos positivos, foi criada uma segunda auditoria focada em chamadas exactas aos métodos de refresh e ao helper MTAPI, no executor de arranque e em classes headless.

**Workflow e correcção**
- Novo workflow: `.github/workflows/mc210-headless-refresh-exact-callsite-audit.yml`.
- Primeiro commit: `cb5f55eae8dc52277565baa76f46c82238725480`; run automática inicial `51650008833`. A inspecção do YAML revelou escapes duplicados nas regex Python.
- Correcção imediata: redução das barras duplicadas no source YAML, incluindo regex, normalização de paths e newlines.
- Commit corrigido: `74fc1aca80cdb834227f4c01ad459bb423aa2aec`; blob SHA do workflow obtido por fetch: `a648b14d0cebf64ae682ab9b59be984f222a33cb`.
- Nova execução automática: run `51650037937`, job `159653471501`, estado `queued` na última consulta. A execução inicial `51650008833` também estava `queued`; não a usar como resultado da versão corrigida.
- O novo workflow volta a verificar o SHA-256 do APKM, extrai os splits e descompila fontes. Procura exacta de `TPHomeLoadingManager.D`, `vq1.a.INSTANCE/Companion.d()`, `AppStartUpTaskExecutor.j()` e chamadas a `TPIoTClientManager.X3/e4/d4/x2/W2`; recolhe também classes que estendem BroadcastReceiver, JobIntentService, AppJobIntentService, Worker, CoroutineWorker ou ListenableWorker e fontes que usam TPIoTClientManager.
- Ainda não existe artefacto nem resultado desta auditoria. Não declarar cobertura nem ausência até o run corrigido concluir, o ZIP ser validado e as fontes inspeccionadas.

**Ponto de retoma**
- Consultar primeiro run `51650037937` / job `159653471501`; validar o estado e os logs. Se sucesso, descarregar o artefacto, verificar SHA-256, inspeccionar JSON/TXT e fontes integrais, e depois actualizar esta secção com resultados.
- Se falhar, obter logs, corrigir o workflow, documentar a falha e aguardar nova run.
- Nenhuma app/APK foi alterada ou executada; não houve pedidos cloud nem teste Pixel. Fallback Accessibility 0.11.11 intacto.

### 13.45.85 — falha inicial diagnosticada, repetição bem-sucedida e auditoria exacta inspeccionada (24-12-2026)

**Resultado das duas execuções**
- Run inicial `51650008833`, job `159653369787`: `completed/failure`.
- Checkout e verificação/extracção do APKM passaram. O SHA-256 do APKM foi confirmado como `fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2`.
- A falha ocorreu no passo de descompilação/análise Python, com `re.PatternError: missing ), unterminated subpattern`. A causa foi escaping duplicado nas regex Python do primeiro commit `cb5f55eae8dc52277565baa76f46c82238725480`; não foi falha do APKM, JADX ou código MERCUSYS.
- O workflow foi corrigido no commit `74fc1aca80cdb834227f4c01ad459bb423aa2aec`; as regex foram normalizadas para escapes Python simples e a repetição automática concluiu com sucesso.
- Run corrigida `51650037937`, job `159653471501`: `completed/success`; todos os passos, incluindo upload do artefacto, passaram.
- Artefacto `17794702324`, `mc210-headless-refresh-exact-callsite-audit`, 1 576 540 bytes.
- SHA-256 do ZIP publicado pelo GitHub e verificado localmente: `86400da6a93f02aba9e47d84891c2102935affa3e73fee4f9162905c34582483`.
- ZIP descarregado para `/mnt/data/mc210-headless-refresh-exact-callsite-audit.zip`, checksum coincidente; extraído em `/mnt/data/mc210_exact_callsite_audit/`.
- O artefacto contém JSON/TXT e 230 fontes seleccionadas. A descompilação produziu 55 880 ficheiros Java. A cobertura por split é a mesma ressalva das auditorias anteriores: o comando JADX é executado com `|| true`, pelo que a contagem não demonstra por si só sucesso integral de cada split.

**Resultados concretos da pesquisa exacta**
- `home_loading_D=1`: único match lexical de `TPHomeLoadingManager.D(...)` é `vq1/a.java:120`, dentro de `vq1.a.Companion.d()`. O corpo obtém o gestor, a conta corrente, conectividade e Application e chama `D(..., true)`.
- `mtapi_d=0`: a pesquisa literal por `vq1.a.INSTANCE.d()` / `vq1.a.Companion.d()` não encontrou callsite textual. Isto não prova ausência de dispatch indirecto/reflexão.
- `startup_executor=1`: `ru/h.java:227` chama `AppStartUpTaskExecutor.j(application)`. O serviço `AppStartUpTaskExecutor` executa em background a lista `AppStartUpTaskRegistry.b(this)` através do executor global.
- `manager_refresh=2` para a regex limitada a nomes de receiver explícitos:
  - `l90/d.java:1107`: `TPIoTClientManager.W2(...)`, restauração da lista cacheada (`RestoreCachedDeviceListTask`), não sync cloud completa;
  - `CameraPreviewViewModel.java:356`: `tpCameraClientManager.X3(...)`, refresh accionado pelo ciclo de Preview.
- A pesquisa ampla produziu 163 ficheiros e 65 declarações/classes de lifecycle, mas estes contadores são deliberadamente considerados inventários com ruído: a regra recolhe nomes de métodos genéricos `x2/e4/d4/X3/W2` em qualquer fonte que mencione TPIoTClientManager e classes de bibliotecas Android/AndroidX, não apenas componentes da aplicação. Não usar os totais como prova de chamadas funcionais ou triggers headless.

**Callsites reais identificados após filtrar e inspeccionar as fontes**
- `HomeMainViewModel.java:846,856`: o refresh da lista chama `TPIoTClientManager.e4(...)` no estado ONLINE e `d4(...)` no estado offline. O método que prepara a cadeia é a tarefa do timer Home (`HomeMainViewModel.n.apply`).
- `HomeMainViewModel.java:1798–1888`: `l7()` chama `q9()` quando o estado de login não está inicializado; `q9()` chama `s5()`; `s5()` valida a conta, actualiza o repositório e chama `this.f106664a.D(..., true)`. O receiver é um campo com nome descompilado/obfuscado, por isso a regex que procurava o identificador literal `TPHomeLoadingManager` não capturou este callsite. Esta inspecção corrige a interpretação demasiado literal do contador `home_loading_D=1`: o callsite Home real existe, mas está expresso através de um campo.
- Outros callsites de `TPIoTClientManager.e4` observados nas fontes seleccionadas pertencem a ViewModels/fluxos funcionais específicos: `HomebaseMigrateViewModel.Y6()`, `HomebaseMirrorScreenViewModel.Z3()`, `CameraHubDetailViewModel.p5()` e `RelaySettingsViewModel.n6()`. Não são pontos de arranque global; dependem dos respectivos fluxos/ecrãs/funcionalidades.
- `CameraPreviewViewModel.f3()` chama `X3()` no timer de refresh da lista de câmaras, ligado ao Preview.
- `vq1.a.Companion.d()` é um helper que chama o gestor Home, mas não foi identificado um caller directo do próprio método. Não confundir o helper com o callsite Home em `HomeMainViewModel.s5()`.

**Conclusão revista**
- Os caminhos de refresh completos identificados continuam ligados a ViewModels e fluxos de UI: Home (`HomeMainViewModel`), Preview e ecrãs específicos de migração, mirror, hub e relay.
- O executor headless de arranque existe, mas a tarefa concreta que a auditoria anterior extraiu da registry não faz refresh de dispositivos; a execução da registry, por si só, não prova sync cloud.
- A restauração `W2` em `RestoreCachedDeviceListTask` continua a ser recuperação de cache e não substitui `e4/d4/X3`.
- Não foi identificado um trigger headless que invoque o refresh cloud completo e materialize a MC210 no mapa IoT/Media SDK. Esta é uma conclusão estática limitada às chamadas e fontes descompiladas; não exclui dispatch dinâmico, reflexão, callbacks externos ou uma câmara já presente em cache no Pixel.
- Correcção de precisão: o scanner de regex não capturou `HomeMainViewModel.s5()` porque o receiver do método `D` é um campo descompilado (`f106664a`), não o nome da classe. O callsite foi confirmado por inspecção da fonte integral, e não pelo contador automático.

**Estado operacional e próximo passo**
- A falha inicial foi corrigida e repetida; a run final é `51650037937` e o artefacto `17794702324`, com checksum acima.
- Documento-mestre actualizado nesta adenda; não foi criado ficheiro de continuidade paralelo.
- Nenhuma app/APK foi alterada ou executada; não houve pedido cloud nem teste Pixel.
- Fallback Accessibility 0.11.11 intacto; os dois testes end-to-end anteriormente confirmados permanecem a única prova funcional da exportação automática.
- Próximo passo técnico: deixar de depender de regex em nomes Java para a análise negativa e fazer uma auditoria DEX de referências de método (method_id/callsite invoke) e de dispatch para `TPHomeLoadingManager.D`, `TPIoTClientManager.e4/d4/X3`, além de mapear os triggers/manifest da registry headless. Só depois avaliar um mecanismo oficial headless para obter/reconciliar o contexto real da MC210. Não iniciar ainda PoC runtime, não sintetizar providers/dispositivos e não executar código MERCUSYS por classloader.


### 13.45.86 — substituição da pesquisa lexical por auditoria DEX method_id/invoke (24-12-2026)

**Objectivo e desenho**
- Criada auditoria directamente sobre os DEX dos 17 APK splits, sem depender de nomes de métodos recuperados por JADX.
- Distingue:
  1. referências de método presentes na tabela DEX \`method_id\`;
  2. instruções Dalvik \`invoke-virtual/super/direct/static/interface\`, respectivas variantes \`/range\`, e \`invoke-polymorphic\` que apontam para esses method IDs;
  3. definições locais dos métodos, extraídas de \`class_data_item\`, para separar método referenciado, método chamado e método implementado.
- Cada callsite regista DEX de origem, método chamador com descriptor completo, PC da instrução, opcode e alvo exacto owner/name/proto.
- Alvos iniciais: \`TPHomeLoadingManager.D\`; \`TPIoTClientManager.X3/e4/d4/x2/W2/F4/l4/w4\`; \`TPMediaKit.initSDK\`; \`AppStartUpTaskExecutor\` e \`AppStartUpTaskRegistry\`.
- O parser percorre as definições/código dos métodos em cada DEX e agrega assinaturas exactas entre splits. Não executa código MERCUSYS nem acede à conta/câmara.
- Limite de interpretação: chamadas indirectas por reflection, JNI, callbacks, method handles/invoke-custom e dispatch dinâmico precisam de análise complementar; \`invoke-custom\` não é contado como method_id callsite. O relatório separa a presença em method_id de um invoke observado.

**Implementação no repositório**
- Script: \`scripts/mc210_dex_method_invoke_audit.py\`.
- Workflow: \`.github/workflows/mc210-dex-method-invoke-audit.yml\`.
- Commit do script: \`987159bdab4eb40e5faedc2140e43494716a6fb5\`.
- Commit do workflow: \`850782ba503d9898f8eda35d39cd1491e2c4faf0\`.
- O workflow verifica o SHA-256 conhecido do APKM, exige os 17 APK splits, percorre todos os ficheiros DEX e publica JSON/TXT com inventário e callsites.
- Correcção do parser antes da execução: commit \`6f8baeeb5cebf0f8115b291b191a8250be52703f\`; corrigido o descodificador ULEB128 e acrescentada descodificação das larguras das instruções Dalvik para não perder sincronização ao percorrer code_item.
- Run automática: \`51653207398\`, workflow \`MC210 DEX Method Reference and Invoke Audit\`; job \`159664101929\`.
- Estado na última consulta: \`in_progress\`, ainda no checkout; os passos de verificação, parsing e upload estavam pendentes. Ainda sem artefacto, checksum ou resultados. Não considerar a auditoria concluída até ao fim do job, validação do artefacto e inspecção dos resultados.
- APKM esperado: SHA-256 \`fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2\`.

**Ponto exacto de retoma**
1. Consultar run \`51653207398\` / job \`159664101929\`.
2. Em sucesso, obter o artefacto \`mc210-dex-method-invoke-audit\`, verificar SHA-256 local, inspeccionar JSON/TXT e confirmar cobertura dos 17 splits/DEX e ausência de erros de parsing.
3. Auditar especialmente cada invoke para os métodos-alvo, cruzar caller/descriptor com classes Home, Preview, Application, startup e componentes manifestados. Se houver referências sem invoke ou método sem code_off, classificá-las explicitamente.
4. Se falhar, obter logs, corrigir o parser/workflow, criar nova run e documentar a repetição.
5. Só depois consolidar se existe ou não um caminho headless real para refresh cloud completo; não usar contagens lexicais como prova negativa.

**Estado operacional**
- Apenas script de auditoria e workflow foram adicionados; nenhuma APK de aplicação foi construída, instalada ou executada.
- Nenhuma classe MERCUSYS foi executada; não houve pedido cloud nem teste Pixel nesta etapa.
- Fallback Accessibility 0.11.11 e os dois testes end-to-end confirmados permanecem intactos.


**Correcção de cobertura — primeira execução**
- Run inicial 51653207398, job 159664101929: falhou no passo de extracção, antes de executar o parser.
- Verificação SHA-256 do APKM: passou (fbd8b8...062a92b2).
- O inventário encontrou 33 entradas .apk no contentor APKM, não 17. A asserção inicial de 17 APKs era incorrecta; os 17 anteriormente referidos dizem respeito aos DEX identificados na análise histórica, não ao número de entradas APK.
- A falha não constitui resultado sobre referências/callsites DEX; não foi gerado artefacto.
- Workflow corrigido no commit 9ccb5935cbc62b9d264a898acfe1d57d1d7748f6: percorre todas as entradas APK, atribui prefixo numérico aos nomes de saída para evitar colisões de basename, regista cada entrada e apenas falha se não encontrar APK algum.
- Nova run automática esperada pelo push deste commit; identificar pelo head_sha 9ccb5935cbc62b9d264a898acfe1d57d1d7748f6 e continuar a partir da verificação/extracção.

**Repetição lançada**
- Run corrigida: `51653334966`, run number 2, job `159664509334`, commit `9ccb5935cbc62b9d264a898acfe1d57d1d7748f6`.
- Estado na última consulta: `in_progress`; o checkout estava em execução. Os passos de extracção e parsing ainda não tinham começado; sem artefacto.


### 13.45.87 — análise do artefacto DEX e correcção do descodificador Dalvik (24-12-2026)

- Primeira execução DEX `51653207398` / job `159664101929`: falhou no gate de contagem APK (esperava 17, encontrou 33). Não produziu resultado.
- Repetição `51653334966` / job `159664509334`: `completed/success`; commit `9ccb5935cbc62b9d264a898acfe1d57d1d7748f6`; 33 entradas APK, 17 DEX, 17 analisados, zero erros de parsing. Artefacto `17795173048`, `mc210-dex-method-invoke-audit`, ZIP SHA-256 `57df8fc0a76c9e4df5d915e3dfdc8c11435cd127938cf8bb6c3b8b328a86f73a`, verificado localmente.
- O relatório inicial revelou os callsites exactos esperados (HomeMainViewModel.s5 → TPHomeLoadingManager.D; HomeMainViewModel$n.e → TPIoTClientManager.e4/d4; CameraPreviewViewModel.f3 → X3; l90.d$f.run → W2; l90.d$e.run → TPMediaKit.initSDK; ru.h.l → AppStartUpTaskExecutor.j). Contudo, a revisão do parser identificou cobertura incompleta das larguras Dalvik: faltavam, entre outras, instruções `move-wide/16`, `move-wide/from16` e certas variantes de 2/3 code units. A sequência podia ficar desalinhada e os resultados não são considerados finais, apesar do job verde.
- Correcção aplicada no script `scripts/mc210_dex_method_invoke_audit.py`, commit `2d30c4ea1a254f578302d7c2fecddeec94bf518d`: tabela de larguras revista para opcodes Dalvik/DEX standard, mantendo tratamento de payloads packed-switch/sparse-switch/array-data e acrescentando validação de limites para cada instrução. Qualquer code_item truncado ou largura inválida passa a falhar explicitamente em vez de gerar callsites silenciosamente incompletos.
- Nova execução automática lançada pelo push do script; localizar pelo `head_sha` `2d30c4ea1a254f578302d7c2fecddeec94bf518d`. Só aceitar resultados após job verde, artefacto íntegro e análise das chamadas.
- O artefacto `17795173048` é diagnóstico preliminar e não deve ser usado para conclusões negativas ou contagens finais.

**Repetição após correcção do parser**
- Run `51655018853`, run number 3, job `159670137077`, commit `2d30c4ea1a254f578302d7c2fecddeec94bf518d`.
- Na última consulta, job ainda `in_progress`, no checkout; os passos de verificação APKM, parsing e upload estavam pendentes. Não existe ainda artefacto nem resultado para validar.
- A execução anterior `51653334966` teve sucesso operacional, mas o seu relatório é preliminar e não deve fundamentar conclusões devido à falha descoberta no mapa de larguras Dalvik.



### 13.45.88 — diagnóstico da falha do parser DEX (24-12-2026)

- Run `51655018853`, job `159670137077`, commit analisado `2d30c4ea1a254f578302d7c2fecddeec94bf518d`: `completed/failure`.
- Verificação SHA-256 do APKM passou; foram extraídas correctamente 33 entradas APK.
- O passo `Parse DEX method_ids and invoke instructions` terminou com `No DEX parsed`; não houve artefacto.
- O script capturava todas as excepções por DEX em `parse_errors`, mas abortava sem as imprimir quando `rows` ficava vazio. Assim, os logs da run não identificam ainda a causa de parsing.
- Correcção diagnóstica no script `scripts/mc210_dex_method_invoke_audit.py`: passa a imprimir número de DEX descobertos/analisados e até 20 excepções individuais antes do gate. Commit `ed292f286e1f3dc9917d562fe39a44ee7da77bd0`; content SHA `400de17e60c108a8efaad5755023847afc07a41a`.
- O push desencadeia uma nova run. A próxima execução é diagnóstica; não aceitar resultados nem inferir ausência de DEX/callsites até identificar e corrigir a excepção real.
- Sem alterações à APK/app, sem execução de código MERCUSYS e sem teste Pixel. Fallback Accessibility 0.11.11 intacto.

**Ponto de retoma**
1. Consultar a run criada pelo commit `ed292f286e1f3dc9917d562fe39a44ee7da77bd0`.
2. Ler os erros por DEX nos logs; corrigir a causa real (não mascarar erros nem reduzir cobertura).
3. Repetir a auditoria sobre os 17 DEX e validar checksum/artefacto, boundaries e cobertura antes de usar os resultados.


### 13.45.89 — diagnóstico e correcção das larguras Dalvik (24-12-2026)

- Run `51656228333`, job `159674156856`, commit `ed292f286e1f3dc9917d562fe39a44ee7da77bd0`: `completed/failure`.
- Verificação do APKM e extracção das 33 entradas APK passaram. O parser encontrou 17 DEX, mas falhou nos 17: `PARSED=0`, `PARSE_ERRORS=17`.
- A instrumentação acrescentada na adenda 13.45.88 revelou larguras inválidas em opcodes aparentemente válidos (0x03, 0x06, 0x09, 0x24, 0x25, 0xfa, 0xfb) e deslocamentos para dados interpretados como opcode 0x00. A causa foi a tabela de larguras Dalvik incompleta/incorrecta: a revisão anterior agrupava incorrectamente alguns opcodes e omitia variantes, incluindo `const-string/jumbo` (0x1b), `invoke-custom` (0xfc/0xfd) e `const-method-handle/type` (0xfe/0xff).
- Corrigida a tabela no script `scripts/mc210_dex_method_invoke_audit.py`, com larguras de 16-bit code units para opcodes standard e DEX 038. Commit `723a353a6e4a1869e6b19279d73b49c8335ef908`; complemento de cobertura para 0x1b/0xfc-0xff no commit `67b59f61188e0e4e1971404e14203384a3254419`, content SHA `ae61672efaa40cd0721608819b0128b2f900ab32`.
- A correcção é ainda provisória até a próxima execução analisar todos os 17 DEX sem erros. Não aceitar apenas o exit code verde; validar inventário, code_item boundaries, invoke targets e artefacto.
- Sem alterações à APK/app, sem execução de código MERCUSYS e sem teste Pixel. Fallback Accessibility 0.11.11 intacto.

**Ponto de retoma**
1. Aguardar/consultar a run automática do commit `67b59f61188e0e4e1971404e14203384a3254419`.
2. Se persistirem erros, usar as novas mensagens por DEX e corrigir sem ignorar code_item.
3. Em sucesso, validar checksum e fazer sanity-check independente do parser antes de usar os resultados para concluir sobre refresh headless.


**Repetições após a correcção**
- Commit intermédio `723a353a6e4a1869e6b19279d73b49c8335ef908`: run `51657115828`, job `159677118116` (foi lançada automaticamente; a tabela ainda não continha as últimas extensões 0x1b/0xfc-0xff).
- Commit completo `67b59f61188e0e4e1971404e14203384a3254419`: run `51657134042`, job `159677178146`; última consulta: `in_progress`, ainda no checkout. Esta é a repetição de referência a validar; não confundir com a run intermédia.
- A adenda 13.45.89 foi complementada com estes IDs; ainda não há artefacto nem resultado final da auditoria.


### 13.45.90 — falha intermédia DEX, validação do parser e correcção da rastreabilidade de callsites (24-12-2026)

**Execução intermédia falhada**
- Run 51657115828, job 159677118116, commit 723a353a6e4a1869e6b19279d73b49c8335ef908: completed/failure.
- APKM verificado; 33 entradas APK extraídas; 17 DEX encontrados.
- Resultado do parser: PARSED=13, PARSE_ERRORS=4. Erros explícitos:
  - classes.dex: opcode 0xfa, largura calculada 4;
  - classes10.dex: opcode 0x18, largura calculada 5;
  - classes3.dex: opcode 0x18, largura calculada 5;
  - classes4.dex: opcode 0x06, largura calculada 3.
- A causa foi a tabela de larguras ainda incompleta na revisão intermédia do script. Esta run não é válida para conclusões de cobertura.

**Repetição após completar a tabela**
- Commit 67b59f61188e0e4e1971404e14203384a3254419, content SHA do script ae61672efaa40cd0721608819b0128b2f900ab32.
- Run 51657134042, job 159677178146: completed/success.
- Artefacto 17797078571, mc210-dex-method-invoke-audit; ZIP SHA-256 69d915d0a11f6eb2fd1236490b8291d2010f7ec86dad18f29f9057e400f6a945, verificado localmente.
- Resultado: 33 APK, 17 DEX, 17 analisados, zero erros de parsing. O relatório contém method_id, invokes e definições para os alvos. O checksum do APKM coincide com o esperado.
- O relatório confirmou, entre outros, HomeMainViewModel.s5() → TPHomeLoadingManager.D, HomeMainViewModel$n.e() → TPIoTClientManager.d4/e4, CameraPreviewViewModel.f3() → X3, l90.d$f.run() → W2, l90.d$e.run() → TPMediaKit.initSDK, e a cadeia do executor de arranque.
- Esta run corrige o problema de larguras que fez falhar a run 5, mas foi submetida a revisão adicional do próprio parser antes de ser considerada definitiva.

**Defeito adicional encontrado na revisão do parser**
- A revisão do código identificou que caller_method_idx era preenchido com a variável idx depois de esta ter sido reutilizada nos ciclos de métodos directos/virtuais da classe. O nome completo do caller no relatório era construído a partir do método correcto, mas o campo numérico podia apontar para outro método da classe.
- Este defeito afectava a rastreabilidade do índice numérico, não a descodificação da instrução nem a identificação textual do caller/target.
- Correcção aplicada em scripts/mc210_dex_method_invoke_audit.py: guardar current_method_idx imediatamente após resolver o método corrente e usar esse valor tanto na definição como no registo do invoke.
- Commit correctivo: 70e0646d52f7ee9d52313218a9f0bff33e68be74; novo content SHA do script f060be57fe3b9aab9a6b222df780270cabca40b6.
- Repetição automática lançada: run 51658657129, job 159682180105, workflow MC210 DEX Method Reference and Invoke Audit. Na última consulta encontrava-se in_progress, ainda no checkout; parsing e upload pendentes. Não declarar esta repetição concluída até confirmar o estado final, artefacto e checksum.

**Limites de validação**
- Run 6 foi validada por contagem integral dos 17 DEX e ausência de erros explícitos, mais inspecção dos alvos e callsites. Não foi ainda feito cross-check independente com uma segunda implementação DEX (baksmali/dexlib2/Androguard); por isso, ausência de erros não equivale a prova formal de conformidade do parser.
- O parser percorre as instruções standard relevantes e regista invokes para method IDs; invoke-custom/call-site IDs e mecanismos indirectos (reflection/JNI/callbacks) exigem análise separada. Não usar os resultados como prova absoluta de ausência de dispatch indirecto.
- Nenhuma app/APK foi alterada ou executada; não houve pedido cloud nem teste Pixel. Fallback Accessibility 0.11.11 intacto.
- Próximo passo: validar a run 51658657129, inspeccionar o novo artefacto e confirmar que os índices caller_method_idx coincidem com o índice method_id do caller e com o método textual. Depois fazer sanity-check independente, se possível, antes de consolidar a conclusão sobre refresh headless.


### 13.45.91 — repetição DEX após correcção de caller_method_idx (24-12-2026)
- Run corrigida 51658657129, job 159682180105, commit 70e0646d52f7ee9d52313218a9f0bff33e68be74: completed/success. Todos os passos, incluindo parsing e upload, concluídos.
- Artefacto 17797472057, mc210-dex-method-invoke-audit; ZIP SHA-256 ccde2c18d445309fe943e001a8de0b2bd87ca8a2236f87261db5980453a96733, verificado localmente.
- Script content SHA: f060be57fe3b9aab9a6b222df780270cabca40b6.
- Resultado: APK_COUNT=33, DEX_COUNT=17, PARSED=17, PARSE_ERRORS=0; 12 assinaturas-alvo e 33 invoke callsites registados.
- A inspecção do JSON confirmou caller_method_idx agora associado ao método indicado no campo caller, incluindo:
  - HomeMainViewModel.s5(): índice 5318 no classes3.dex → TPHomeLoadingManager.D;  - HomeMainViewModel$n.e(): índice 5023 no classes3.dex → TPIoTClientManager.d4/e4;
  - CameraPreviewViewModel.f3(): índice 5273 no classes14.dex → TPIoTClientManager.X3;
  - l90.d$e.run(): índice 58300 no classes13.dex → TPMediaKit.initSDK;
  - l90.d$f.run(): índice 58304 no classes13.dex → TPIoTClientManager.W2;
  - AppStartUpTaskExecutor.h(): índice 29053 no classes15.dex → AppStartUpTaskRegistry.b;
  - ru.h.l(): índice 62444 no classes10.dex → AppStartUpTaskExecutor.j.
- O checksum do APKM no JSON coincide com o SHA-256 de referência. O artefacto local foi extraído e o inventário e todos os callsites-alvo foram inspeccionados.- A correcção não altera a identificação textual dos callsites; corrige a precisão do índice numérico que permite rastrear o método na tabela method_ids do DEX.
- A run 51657134042 continua a ser válida quanto à ausência de erros de parsing e aos callsites textuais, mas a run 51658657129 passa a ser a referência final para os índices caller_method_idx.
- Limite que permanece: não foi efectuado cross-check independente com baksmali/dexlib2/Androguard. A validação foi feita com o parser corrigido, inspecção do JSON e coerência dos callsites conhecidos. A análise não exclui invoke-custom, reflection, JNI, callbacks ou dispatch dinâmico não representado como invoke directo para os method IDs-alvo.
- Conclusão técnica actual não se altera: os invokes directos de refresh cloud completo identificados permanecem associados aos fluxos Home/Preview e ecrãs específicos; o arranque headless identificado chama o executor/registry e a tarefa de restauração W2, não demonstra por si só refresh cloud completo. Não foi demonstrado um trigger headless autónomo que materialize a MC210 no mapa IoT/Media SDK.
- Nenhuma app/APK foi alterada ou executada; não houve pedido cloud nem teste Pixel. Fallback Accessibility 0.11.11 intacto.
- Documento-mestre actualizado no mesmo ficheiro único; esta adenda substitui a run 6 como referência para os índices dos callsites.

### 13.45.92 — início do cross-check independente Smali/Apktool (24-12-2026)

**Objectivo**
- Validar independentemente os callsites extraídos pelo parser DEX próprio, usando Apktool 2.7.0 (desassemblador Smali baseado na stack smali/baksmali), sem reutilizar a tabela de larguras ou o walker de instruções do script mc210_dex_method_invoke_audit.py.
- O cross-check procura invokes Smali para TPHomeLoadingManager.D, TPIoTClientManager.X3/e4/d4/x2/W2/F4/l4/w4, TPMediaKit.initSDK, AppStartUpTaskExecutor.j/h e AppStartUpTaskRegistry.b, preservando classe/método chamador, owner/nome/proto do alvo, ficheiro Smali e linha.
- O gate exige os callsites conhecidos Home, Preview, initSDK, W2 e executor; falha se algum APK com DEX não for desassemblado ou se faltar algum dos callsites esperados.- APKM continua protegido pelo SHA-256 de referência fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2.

**Implementação**
- Script: scripts/mc210_dex_independent_smali_audit.py.
- Workflow: .github/workflows/mc210-dex-independent-smali-audit.yml.
- Apktool instalado pelo runner Ubuntu via apt-get; versão observada nos logs: 2.7.0-dirty.
- Primeiras runs:  - 51660722462, commit 87a5a5646ea007c5d013a70e4057fa7a954c5d4d: falhou no regex Python por escaping duplicado; instalação Apktool e verificação APKM passaram.
  - 51660759446, commit 286b8bcb6e9e477c2608a5f877ec4fbfe7cb9ea4: repetiu o mesmo erro, porque o commit ainda continha a versão do script com escapes duplicados.
  - 51660743629, commit 7ed22f0c6ecf698cb2ffd0b6ed2fd1eddb3539a3: checkout/instalação ainda em curso na última consulta; não usar como referência porque antecede a normalização final do script.
- Correcção adicional: normalizados os escapes de regex e strings newline com exactamente uma barra invertida no source Python; removida a restrição errada que filtrava também a classe chamadora e, assim, excluía Home/Preview. Commit ccca733744815bb1169192806da346ec8d11a9d8, script content SHA b9dd8bcf88fb90b7da862b16d688bc3ada96a53d.
- A versão corrigida foi verificada por leitura do ficheiro no commit: INVOKE, METHOD, classes(\d+)?\.dex e strings newline aparecem com escapes Python simples (uma barra no source), e a condição selecciona o owner do invoke-alvo, não exige que o caller seja uma das classes-alvo.
- Run de referência após a correcção: 51660836396, commit ccca733744815bb1169192806da346ec8d11a9d8; job 159689386584. Na última consulta estava queued, sem passos executados. Não há artefacto nem resultado Smali ainda.
- A run 51660759446 foi falhada por regex; não é resultado sobre a APK ou sobre os callsites. As execuções antigas não devem ser usadas como cross-check.
**Ponto exacto de retoma**
1. Consultar run 51660836396 / job 159689386584 até conclusão.
2. Se falhar, obter logs e corrigir a causa real; não aceitar gate verde sem verificar APK_WITH_DEX, DEX_COUNT, número de ficheiros Smali, erros de desassemblagem e os cinco callsites obrigatórios.
3. Em sucesso, descarregar o artefacto, validar SHA-256 e comparar callers/targets com run DEX 51658657129 / artefacto 17797472057.
4. Se a validação confirmar os callsites, actualizar esta adenda com resultado e concluir o cross-check; se divergirem, resolver cada diferença antes de consolidar a conclusão headless.
**Estado operacional**
- Apenas script e workflow de auditoria foram adicionados; nenhuma APK de aplicação foi construída, instalada ou executada.
- Não houve pedido cloud nem teste Pixel. Fallback Accessibility 0.11.11 intacto.
- Documento-mestre continua a ser o único ficheiro de continuidade.


### 13.45.93 — diagnóstico das falhas do cross-check Smali e repetição corrigida ainda em curso (24-12-2026)
**Falhas confirmadas**
- Run 51660722462, job 159689008443: completed/failure.
- Run 51660743629, job 159689079094: completed/failure.
- Run 51660759446, job 159689131609: completed/failure.
- Nas três, checkout, instalação do Apktool 2.7.0 e verificação SHA-256 do APKM passaram. A etapa de desassemblagem/parsing falhou antes de produzir artefacto.
- Erro comum: re.PatternError: missing ), unterminated subpattern at position 58, na compilação da regex INVOKE em mc210_dex_independent_smali_audit.py.- Logs mostram o padrão runtime com barras invertidas duplicadas (\\s, \\{, \\( ) em raw string Python, fazendo o motor regex tratar parênteses como caracteres literais e deixar um grupo aberto. Portanto, não foi falha da APKM, Apktool, nem evidência de ausência de callsites.

**Correcção aplicada**
- Normalizados todos os escapes duplicados do script para escapes Python normais, preservando regex para whitespace, braces, parênteses e descritores.
- Corrigida também a condição de filtragem: a pesquisa não deve exigir que o caller seja uma das classes-alvo; deve filtrar pelo owner/nome do método invocado, mantendo qualquer classe chamadora.
- Commit com script corrigido: ccca733744815bb1169192806da346ec8d11a9d8; blob SHA b9dd8bcf88fb90b7da862b16d688bc3ada96a53d.
- Leitura do script nesse commit confirma padrões com uma única barra invertida no source Python: INVOKE, METHOD, DEX classes(\\d+)?\\.dex e newline output.
**Repetições após a correcção**
- Run 51660836396, job 159689386584, commit ccca733744815bb1169192806da346ec8d11a9d8: checkout, instalação e SHA APKM concluídos; na última consulta, a etapa de desassemblagem estava in_progress.
- Run 51660846730, job 159689422483, commit d0210ba3a5c17ef7805490e11343855384abdc0e, que contém o mesmo script corrigido: checkout, instalação e SHA APKM concluídos; na última consulta, a etapa de desassemblagem estava in_progress.
- Não há ainda artefacto nem resultado independente. Estas duas runs não devem ser descritas como falhadas: estão em execução na última consulta. A primeira run foi disparada pela correcção; a segunda por alteração do workflow para forçar nova execução, ambas com o mesmo script corrigido.
- Como as duas estão a desassemblar simultaneamente todos os APK splits com DEX, a etapa pode demorar. Não assumir sucesso só porque a etapa está activa.
**Critérios para aceitar o resultado**
1. APK_COUNT=33, DEX_COUNT igual ao inventário real do contentor (17 DEX), e contagem de splits com DEX consistente.
2. Nenhum erro de desassemblagem nos APK com DEX.
3. Contagem não nula de ficheiros Smali e TARGET_INVOKES.
4. Call sites esperados presentes: HomeMainViewModel.s5 → TPHomeLoadingManager.D; CameraPreviewViewModel.f3 → TPIoTClientManager.X3; l90.d$e.run → TPMediaKit.initSDK; l90.d$f.run → TPIoTClientManager.W2; ru.h.l → AppStartUpTaskExecutor.j.
5. Comparação dos callers/targets com run DEX 51658657129, artefacto 17797472057, sem tratar diferenças de formato Smali como divergências semânticas.
**Estado do projecto**
- Nenhuma app/APK foi alterada ou executada; não houve pedido cloud nem teste Pixel. Fallback Accessibility 0.11.11 intacto.
- A conclusão sobre ausência de trigger headless continua provisória até terminar este cross-check; o resultado DEX próprio continua a evidência principal, mas não é substituído por estas execuções falhadas.
- Próximo passo exacto: consultar as runs 51660836396 e 51660846730; obter logs após conclusão; se uma falhar por timeout/desassemblagem, reduzir o trabalho ao conjunto de splits que contêm DEX e usar baksmali disassemble directamente por DEX, evitando o custo de descodificação de recursos do Apktool. Actualizar este mesmo documento com resultado final.


### 13.45.94 — cross-check DEX independente concluído com Apktool/Smali (24-12-2026)
**Execuções anteriores falhadas, agora resolvidas**
- Runs 51660722462, 51660743629 e 51660759446 falharam todas no mesmo ponto: compilação da regex INVOKE com escapes duplicados. O APKM passou checksum e Apktool instalou correctamente; nenhuma destas falhas representa problema no APKM ou ausência de métodos.
- Script corrigido no commit ccca733744815bb1169192806da346ec8d11a9d8, blob SHA b9dd8bcf88fb90b7da862b16d688bc3ada96a53d.
- A versão corrigida passou a execução real, desassemblagem e comparação.

**Run independente A**- Run 51660836396, job 159689386584: completed/success.
- Commit ccca733744815bb1169192806da346ec8d11a9d8.
- Artefacto 17799110673, SHA-256 do ZIP publicado cd71ff7a6720c58ee7852cf905ca267d6bc79a412895c81f996e34b5d9282ade.

**Run independente B — referência de auditoria**
- Run 51660846730, job 159689422483: completed/success.
- Commit d0210ba3a5c17ef7805490e11343855384abdc0e; contém o mesmo script corrigido.- Artefacto 17798746722, mc210-dex-independent-smali-audit.zip.
- SHA-256 GitHub e verificado localmente: cd605f3ab90da24d1f9d4b1917297d06aa2b39deff0faf5107fcca6c3bfc4fdd.
- Apktool 2.7.0-dirty; APKM SHA-256 verificado: fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2.
- Resultado: APK_COUNT=33; APK_WITH_DEX=1; DEX_COUNT=17; SMALI_FILES=142818; DECODE_ERRORS=0; TARGET_INVOKES=33; MISSING_EXPECTED=0.
- Os 17 DEX estão concentrados num APK split com DEX; os restantes 32 splits não continham DEX, o que explica APK_WITH_DEX=1. Não é uma falha de cobertura.
- Os 33 invokes foram identificados com caller owner/método, target owner/nome/proto e linha Smali.

**Comparação independente exacta**
- Run DEX própria de referência: 51658657129, job 159682180105, artefacto 17797472057, ZIP SHA-256 ccde2c18d445309fe943e001a8de0b2bd87ca8a2236f87261db5980453a96733.
- Run DEX própria: 33 invoke sites, 17/17 DEX analisados, zero parse errors.
- Comparação programática dos conjuntos normalizados (caller owner, caller método+proto, target owner, target nome, target proto):
  - 33 callsites DEX;
  - 33 callsites Smali;
  - 0 presentes apenas no DEX;
  - 0 presentes apenas no Smali.
- Correspondência exacta 33/33. Esta validação independente remove a principal dúvida sobre a tabela de larguras e o registo de callsites do parser próprio para os alvos inspeccionados.
- A auditoria independente também confirmou explicitamente:
  - HomeMainViewModel.s5() → TPHomeLoadingManager.D;
  - HomeMainViewModel$n.e() → TPIoTClientManager.e4/d4;
  - CameraPreviewViewModel.f3() → TPIoTClientManager.X3;
  - l90.d$e.run() → TPMediaKit.initSDK;
  - l90.d$f.run() → TPIoTClientManager.W2;
  - ru.h.l() → AppStartUpTaskExecutor.j;
  - AppStartUpTaskExecutor.h() → AppStartUpTaskRegistry.b.
- Também confirma invokes internos do gestor: TPHomeLoadingManager$c.a() → TPIoTClientManager.x2, TPIoTClientManager.X3() → e4/d4, E3() → F4, u4() e W2() → w4. Estes são callsites internos, não demonstram por si só um trigger headless externo.

**Conclusão revista**
- A lista de invokes directos para os alvos auditados está agora corroborada por duas implementações independentes: parser DEX próprio e desassemblagem Apktool/Smali, com igualdade exacta dos 33 callsites.
- Não foi identificado um caller headless autónomo que inicie refresh cloud completo e materialize a MC210 no mapa IoT/Media SDK. Os caminhos externos observados continuam ligados a Home, Preview e ecrãs específicos; o executor de arranque executa a registry de tarefas e a tarefa de restauração W2, que não equivale a sync cloud completo.
- Esta conclusão é forte para os invokes directos presentes nos DEX analisados, mas não exclui reflexão, JNI, callbacks, dispatch externo, código nativo ou lógica de bibliotecas carregadas dinamicamente. Também não prova runtime no Pixel.
- Não houve execução de código MERCUSYS, pedido cloud, alteração da APK nem teste Pixel. Fallback Accessibility 0.11.11 intacto.

**Próximo passo técnico**
- Deixar de investir em novas variantes do parser DEX para os mesmos callsites: cross-check exacto 33/33 está concluído.
- Avançar para identificar, dentro do refresh Home/Thing cloud já confirmado, os dados concretos que criam o ThingDevice/ALCameraDevice para a MC210 e se esse caminho pode ser chamado por um componente headless próprio sem invocar Home UI. Seguir os métodos de construção e reconciliação de ThingDevice, incluindo fonte de Thing URL/Thing Name e o caminho de M3(ThingDevice)/S2/R5, sem sintetizar dispositivos ou providers e sem executar código MERCUSYS.
- Continuar a actualizar exclusivamente este documento-mestre.


### 13.45.95 — auditorias repetidas do menu Download e descoberta do gate de rede (24-12-2026)

**Três execuções completas do mesmo workflow**
- Run 51660944506, job 159689747071: completed/success; artefacto 17797948607; ZIP SHA-256 06444d46079f4c21ca87cf2f9d64f9623b1da95e2d828187d500d92ef114da0f.
- Run 51661127386, job 159690349866: completed/success; artefacto 17799362383; ZIP SHA-256 c602ae1b57c9f3d6b9f748147f86f7c46d0d50657921b0b4c182bc5756b5a66f.
- Run 51661262656, job 159690789102: completed/success; artefacto 17798432604; ZIP SHA-256 3ac43538b392c592c9ce67ff883e1c14c9b57eb28016208f2d6adfc3719ec517.
- As três usaram a mesma APKM oficial, passaram verificação de checksum, extracção, descodificação de recursos e análise DEX. Contagens iguais em todas: 168 métodos exactos adapter/callback; 30 métodos em implementadores da interface; 2 callsites da interface; 370 métodos de fallback; 12 900 ocorrências de recursos, 2 595 XML relevantes, 9 903 métodos DEX seleccionados e 838 métodos focados.
- A terceira execução foi descarregada para /mnt/data/mc210-full-download-menu-audit.zip; SHA-256 local coincide com o digest GitHub. Extraída em /mnt/data/mc210_menu_audit_latest/. As outras duas têm contagens idênticas, mas os seus ZIPs não foram descarregados para comparação byte a byte; os digests diferentes podem resultar de timestamps/metadata do ZIP e não indicam, por si, diferenças de conteúdo.
- Estas três runs foram desencadeadas por commits documentais porque o workflow tinha docs/PROJECT_STATUS_2026-12-17.md na lista on.push.paths. Era trabalho redundante, não três testes independentes. Corrigido: removido o caminho documental do trigger no commit 5a79ca2fbddab021626272d38e137e9e094e4ad9; a auditoria do menu só volta a correr por alteração do próprio workflow ou APKM, ou por dispatch manual. A run 51663084905 é a última execução disparada pela alteração do workflow e não acrescenta uma alteração à APKM.

**Percurso do callback de exportação confirmado**
- Interface SdPlayBackSnapshotNewViAdapter$a tem dois callsites de despacho: c(SnapshotBean) e g(SnapshotBean).
- Foram encontrados três implementadores concretos de c(SnapshotBean):
  - PadPlayBackControlNewViFragment$a;
  - SdPlaybackControlBabyCamFragment$f;
  - PlayBackControlNewViFragment$e.
- Os três implementadores seguem a mesma sequência funcional:
  1. recolhem identificador da câmara e timestamps do SnapshotBean;
  2. registam telemetria do evento (CameraMainFireBaseUtils.H0);
  3. chamam com.tplink.libtapocameraapi.utils.h.M(deviceId);
  4. se o gate falhar, publicam PlaybackMainViewModel.Y (a UI mostra o aviso de clip não local);
  5. passam a verificação de SaveTipsType.PLAYBACK_DOWNLOAD;
  6. consultam Lwn/s.t(SnapshotBean) para detectar transferência já activa para o mesmo device ID e mesmos timestamps de início/fim;
  7. se não existir duplicado, chamam PlayBackClipViewModel.x2(SnapshotBean).
- O helper de duplicados Lwn/s.t() compara device ID, início e fim do clip com as tarefas já activas; evita duas tarefas iguais, não bloqueia outros clips da mesma câmara.
- PlayBackClipViewModel.x2():
  - verifica null e gate h.M(deviceId);
  - verifica limite de 10 downloads;
  - constrói Liy0/a a partir do SnapshotBean;
  - preenche sampleRate/mimeType, programas/áudio, timestamps, channel e outros parâmetros;
  - copia WifiCameraParam do PlayBackControlViewModel.v5;
  - chama Lwn/s.h(Liy0/a).
- Lwn/s.h() constrói VideoInfo (Lpc1/i0), verifica chave duplicada, associa callbacks/LiveData, chama factory Lpc1/j0.h(VideoInfo, callback), regista a tarefa e persiste o estado. É o início do motor SD real, não um pedido CloudVideo.
- Os três callbacks usam a mesma cadeia de download; a diferença principal está na fragment/host e no método de callback usado para actualizações de UI.

**Gate de rede: evidência e limite**
- Recursos da APK 2.4.931 incluem a string play_back_clip_not_local_hint: “Unable to download clips. Your phone is not connected to the same network as your MERCUSYS camera.”
- Os callbacks c(SnapshotBean) chamam h.M(deviceId) imediatamente antes de prosseguir para o download. Quando o gate falha, a UI apresenta esse aviso. Isto associa fortemente h.M à elegibilidade local/rede para o fluxo de menu analisado.
- Não converter esta evidência estática numa afirmação de que a MC210 exige a mesma Wi-Fi/LAN em todos os cenários. O utilizador já confirmou empiricamente exportação remota SD da MC210. A semântica exacta de h.M, o contexto de device ID e o ramo específico MC210 ainda não foram auditados; a mensagem pode aplicar-se a outros modelos/fluxos, ou a um critério de localidade diferente do cenário remoto testado.
- A conclusão correcta neste momento é: o callback do menu da APK contém um gate que, quando falha, mostra uma mensagem sobre mesma rede; ainda não está determinado se esse gate bloqueia a MC210 no cenário remoto já validado pelo utilizador. Não alterar a arquitectura nem exigir mesma rede com base apenas nesta string.

**Nova auditoria focalizada**
- Criado workflow .github/workflows/mc210-download-gate-context-audit.yml, commit 5126bd3eb924ed338a68ea22d58101343a31abb4.
- Run 51663114994, job 159696951453: na última consulta, checkout e extracção dos DEX passaram; etapa de dump dos métodos estava in_progress.
- O workflow recolhe classes integrais com.tplink.libtapocameraapi.utils.h, PlayBackClipViewModel, PlayBackControlViewModel, PlaybackClipPlayViewModel, WifiCameraParam, Liy0/a, Lwn/s, Lpc1/g0, h31/a,b,c, os três callbacks, o adapter e helper de overflow q; recolhe também todos os callsites de h.M.
- Objectivo imediato: determinar a implementação real de h.M, a origem de WifiCameraParam/deviceId no contexto de reprodução, e se o gate é condicionado por modelo/tipo/estado. Não executar código MERCUSYS nem testar pedidos cloud nesta fase.
- A alteração do workflow de menu removeu o trigger documental; futuras actualizações do ficheiro-mestre não devem provocar auditorias repetidas do menu.


## Adenda 13.45.96 — resultado da auditoria do gate de elegibilidade e expansão da análise (24-12-2026)

### Run 51663114994 — Download Gate and Context Audit
- Workflow: `.github/workflows/mc210-download-gate-context-audit.yml`.
- Run `51663114994`, job `159696951453`: `completed/success`; checkout, verificação/extracção DEX, dump e upload concluídos.
- Commit analisado: `5126bd3eb924ed338a68ea22d58101343a31abb4`.
- Artefacto `17799911277`, `mc210-download-gate-context-audit`, 93 813 bytes.
- SHA-256 GitHub e verificado localmente: `9a10124d8111e56d25ea5b28a5381304a380c6e50d0f35e93e723f05c570be63`.
- ZIP descarregado para `/mnt/data/mc210-download-gate-context-audit.zip`, extraído em `/mnt/data/mc210_gate_context/`.
- Inventário: 17 DEX; 16 classes-alvo encontradas; 13 callsites de `h.M(String)`; classes relevantes incluem `h`, `PlayBackClipViewModel`, `PlayBackControlViewModel`, `PlaybackClipPlayViewModel`, `WifiCameraParam`, `Liy0/a`, `Lwn/s`, factory `Lpc1/g0`, provider `h31`, callbacks e adapter.
- Auditoria estática; não executou código MERCUSYS, não fez pedidos cloud, não alterou APK nem testou o Pixel.

### Resultado exacto de `h.M(deviceId)`
- DEX: `classes3.dex`, classe `com.tplink.libtapocameraapi.utils.h`.
- `M(String)` chama sequencialmente:
  1. `r81.g.g(deviceId)`; se falso, devolve false;
  2. `r81.g.o(deviceId)`; se falso, devolve false;
  3. `h.S(deviceId)`; devolve o resultado desta última condição.
- `h.S(String)` chama `com.tplink.libtapocameraapi.utils.b.a()`; se falso, devolve false. Se verdadeiro, consulta `TPIoTClientManager.P1(deviceId)` e passa o dispositivo a `h.R(BaseALIoTDevice)`.
- O corpo integral de `r81.g.g/o`, `utils.b.a` e a semântica integral de `h.R` não estavam incluídos no primeiro artefacto. Assim, a decomposição identifica a cadeia exacta, mas ainda não permite atribuir semântica completa a cada condição.
- Importante: `h.M` não contém uma comparação explícita de SSID, BSSID, IP ou rede local nos seus próprios opcodes. Isso não prova que os helpers chamados não consultem conectividade/localidade; essa análise está pendente.
- Existe método separado `h.G(String,String,...)` que obtém `ALCameraDevice`, lê `CameraComponent.isSupportRemoteRecordDownload()` e devolve essa capacidade. **Este método não é chamado por `h.M` na cadeia inspeccionada.** Não confundir o suporte remoto de exportação com o gate `M`.
- `h.P(BaseALIoTDevice)` verifica tipo `ALCameraDevice`, exclui Hub/NVR/channel e, quando há CameraComponent, consulta `isSupportRecordDownload()`; o seu papel não deve ser confundido com `h.M` sem callsite adicional.
- Os três callbacks do menu continuam a chamar `h.M` antes de criar a tarefa; o caminho alternativo `PlaybackClipPlayViewModel.z2` também chama `h.M`.
- `PlayBackClipViewModel.x2(SnapshotBean)`:
  - obtém deviceId por `h2(SnapshotBean)`;
  - se `h.M` falhar, publica o aviso `PlaybackMainViewModel.Y` e regressa sem criar tarefa;
  - depois verifica limite de 10 downloads;
  - constrói `Liy0/a`, associa dados da gravação, parâmetros de canal/tempo e o `WifiCameraParam` actualmente guardado em `PlayBackControlViewModel.v5`;
  - chama `Lwn/s.h(Liy0/a)`, que inicia a cadeia do motor SD.
- `PlayBackControlViewModel` recebe `TPCameraDeviceContext` no construtor; o campo `v5` começa null. O primeiro artefacto não continha os callsites de escrita completos de `v5`, pelo que a origem concreta dos parâmetros permanece por fechar.
- `WifiCameraParam` contém `deviceId`, `mac`, `deviceType` e `isDualShotCamera`. A sua estrutura não codifica, por si, uma condição de mesma rede.
- No caminho alternativo `PlaybackClipPlayViewModel`, a construção do `WifiCameraParam` a partir do clip só ocorre se `SnapshotBean.q()` não for null; usa deviceId, MAC e enum `TAPO_CAMERA`. Isto não demonstra que o tipo correcto para MC210 seja TAPO_CAMERA, nem substitui a proveniência do contexto normal `PlayBackControlViewModel.v5`.
- Conclusão prudente: o gate real é uma composição de helpers e contexto global IoT, não uma comparação de rede explicitamente demonstrada no método. A mensagem de UI sobre mesma rede não permite afirmar que a MC210 remota seja bloqueada. O teste remoto confirmado pelo utilizador mantém-se válido e não é contradito por esta auditoria.

### Expansão da auditoria — run a aguardar
- Workflow actualizado para acrescentar as classes `r81.g`, `com.tplink.libtapocameraapi.utils.b`, `CameraComponent`, `ALCameraDevice` e `TPIoTClientManager`, de modo a fechar a cadeia `h.M → r81.g.g/o → h.S → utils.b.a / h.R / P1`.
- Commit da expansão: `120e4a5379a209ec4755c02aef7cc0f1bf54b478`; blob SHA do workflow `f6f804036a7e1a251cd6188aa64654e3594195a6`.
- O trigger do workflow é a alteração do próprio ficheiro ou do APKM, pelo que a actualização documental não dispara uma repetição.
- Próximo passo: consultar a run gerada por este commit; em sucesso, verificar artefacto/checksum e inspeccionar os métodos adicionados, bem como todos os writes de `PlayBackControlViewModel.v5`. Se o dump integral de `TPIoTClientManager` for demasiado volumoso, restringir a extracção aos métodos `P1`, resolução por ID e estado de rede/localidade.


## Adenda 13.45.97 — gate de elegibilidade fechado e pesquisa global de WifiCameraParam pendente (24-12-2026)

### Run 51667101739 — Download Gate and Context Audit (expansão)
- Workflow: `.github/workflows/mc210-download-gate-context-audit.yml`.
- Run `51667101739`, job `159710133340`: `completed/success`.
- Commit analisado: `120e4a5379a209ec4755c02aef7cc0f1bf54b478`.
- Artefacto `17801900354`, `mc210-download-gate-context-audit`, 178 515 bytes.
- SHA-256 GitHub e verificado localmente: `dcce28aac6167d140b61c092f342e7c639ce432b625b5c38a4dbf9342ce0a081`.
- ZIP descarregado para `/mnt/data/mc210-download-gate-context-audit.zip`, extraído em `/mnt/data/mc210_gate_context2/`.
- 17 DEX; 21 classes-alvo, todas encontradas; 13 callsites de `h.M(String)`. Dump inclui `r81.g`, `utils.b`, `CameraComponent`, `ALCameraDevice`, `TPIoTClientManager`, os ViewModels e o motor SD.
- Auditoria estática; sem execução de código MERCUSYS, pedidos cloud, alteração APK ou teste Pixel.

### Semântica exacta do gate `h.M(deviceId)`
- `M` é uma conjunção de três condições, com short-circuit:
  1. `r81.g.g(deviceId)`;
  2. `r81.g.o(deviceId)`;
  3. `h.S(deviceId)`.
- `r81.g.g`: resolve o dispositivo pelo `TPIoTClientManager.P1(deviceId)`, normaliza o dispositivo pai quando é subdispositivo/canal, e exige `getTDPDevice() != null`. Não compara SSID/BSSID/IP nem exige explicitamente que o TDP seja descoberto na rede actual; exige que o objecto BaseALIoTDevice tenha o registo TDP associado.
- `r81.g.o`: resolve o dispositivo e exige que seja `ALCameraDevice` com `isEncryptTypeV4() == true`.
- `h.S`: exige `utils.b.a() == true`, resolve o dispositivo por `TPIoTClientManager.P1`, e exige `h.R(device) == true`.
- `h.R`: exige `ALCameraDevice`, `CameraComponent != null` e `CameraComponent.isSupportRemoteRecordDownload() == true`.
- `utils.b.a()` é um gate/feature rollout de conta para a estratégia de download remoto:
  - consulta preferência persistida associada ao contexto global cloud; se existir registo anterior de dispositivo com suporte a download remoto, chama `TPIoTClientManager.Q4(true)` e fixa o resultado como true;
  - caso contrário, obtém `TCAccountRepository.H0().getCloudUserName()`, consulta uma flag persistida por username e guarda o resultado em cache estático.
  - Os logs internos descrevem esta decisão como elegibilidade/gray rollout para optimização de estratégia de transporte, não como teste de Wi-Fi.
- Portanto, `h.M` não é um teste explícito de mesma rede. É: dispositivo no mapa IoT com TDP associado + cifragem V4 + rollout/flag de conta + capacidade de download remoto declarada pelo CameraComponent.
- A mensagem UI `play_back_clip_not_local_hint` não descreve com precisão isolada todas estas condições; não deve ser interpretada como prova de que a exportação remota da MC210 exige mesma Wi-Fi. O teste remoto confirmado pelo utilizador continua válido.
- A capacidade `isSupportRemoteRecordDownload` é efectivamente consultada pelo gate; não é apenas um método auxiliar sem ligação ao menu.
- Distinção: `h.P(device)` é outro predicado, que verifica tipo ALCameraDevice, exclui Hub/NVR/channel e consulta `isSupportRecordDownload()`; não é o gate `h.M`.

### Proveniência de `WifiCameraParam` — resultado parcial
- Na classe `PlayBackControlViewModel`, campo `v5` é inicializado a null no construtor. O dump integral da classe mostra vários getters/leitores e **nenhuma escrita posterior dentro da própria classe**.
- `PlayBackClipViewModel.x2(SnapshotBean)` lê `PlayBackControlViewModel.v5` e passa-o a `Liy0/a.Y(WifiCameraParam)`; a leitura, por si, não cria os parâmetros.
- O caminho alternativo `PlaybackClipPlayViewModel.z2(SnapshotBean)` constrói um `WifiCameraParam` próprio quando o campo auxiliar do SnapshotBean existe: deviceId, MAC e enum SDK `TAPO_CAMERA`; define `isDualShotCamera` e associa-o directamente à tarefa. Isto é um caminho distinto e não prova que o enum TAPO_CAMERA seja o tipo correcto para MC210 no caminho principal.
- O artefacto actual só contém classes seleccionadas, não todos os métodos que possam referenciar o campo `PlayBackControlViewModel.v5` a partir de outras classes. Assim, a ausência de escrita dentro da classe não é ainda prova de que o campo nunca seja preenchido externamente/reflection.
- Próxima auditoria acrescenta scan de todos os métodos de todos os 17 DEX para qualquer leitura/escrita do field exacto `PlayBackControlViewModel.v5:WifiCameraParam`, guardando método/caller e corpo completo. O objectivo é provar se há setter/callsite externo ou se o campo permanece null neste percurso.
- Commit da expansão global: `4341fe8f140c79305274b3d2313c6b4b68ee9387`; content SHA do workflow `6cf5a4fd8c1479e92556349dbe4acaf1c2596509`. Run automática a consultar.
- Nenhuma app/APK foi alterada ou executada; fallback Accessibility 0.11.11 intacto.



## Adenda 13.45.98 — análise global dos acessos a PlayBackControlViewModel.v5 (24-12-2026)

### Run 51668078713 — Download Gate Context / Global Field Access Audit
- Workflow: `.github/workflows/mc210-download-gate-context-audit.yml`.
- Run `51668078713`, job `159713366685`: `completed/success`; todos os passos, incluindo análise DEX e upload, concluídos.
- Commit analisado: `4341fe8f140c79305274b3d2313c6b4b68ee9387`.
- Artefacto `17801572327`, `mc210-download-gate-context-audit`, 229 729 bytes.
- SHA-256 GitHub e verificado localmente: `238e1ef48334c2ad7586379af2b8cc48f01bccb48a9630ed7dad3e0cd30a6433`.
- ZIP descarregado para `/mnt/data/mc210-download-gate-context-audit.zip`, extraído em `/mnt/data/mc210_gate_context_run516680/`.
- 17 DEX; 21/21 classes-alvo encontradas; 13 callsites de `h.M`; 43 métodos com acessos ao field exacto `PlayBackControlViewModel.v5:WifiCameraParam`.
- Auditoria estática; não executou código MERCUSYS, não fez pedidos cloud, não alterou APK nem testou o Pixel.

### Resultado global dos acessos a `PlayBackControlViewModel.v5`
- O construtor de `PlayBackControlViewModel(Application,TPCameraDeviceContext)` inicializa `v5` explicitamente a `null`.
- A pesquisa global dos 17 DEX encontrou duas escritas externas não nulas para o field exacto:
  1. `FamiliarFaceInfoActivity$c.a(long)`;
  2. `StrangerFaceInfoActivity$d.a(long)`.
- Em ambos os métodos, a aplicação:
  - cria um novo `WifiCameraParam`;
  - define `deviceType` com `EnumDeviceType.TAPO_CAMERA.getDeviceType()`;
  - obtém MAC e device ID do respectivo objecto de face (`ri.f`);
  - atribui o objecto ao `PlayBackControlViewModel.v5`;
  - prossegue para o tratamento do evento/clip facial.
- O inventário inclui 43 métodos com leituras/escritas do field. Nos corpos recolhidos, as restantes ocorrências são leituras/uso do valor; não foi encontrado outro setter, outro `iput-object` não nulo, nem uma atribuição genérica a partir do construtor ou do `TPCameraDeviceContext`.
- A única outra escrita identificada é a inicialização a null no construtor. Portanto, a evidência DEX directa aponta para preenchimento externo de `v5` apenas nos dois fluxos de informação de faces acima, não no fluxo comum de Reprodução SD.
- Isto corrige a formulação anterior: não é correcto dizer que `v5` não tem qualquer escrita fora da classe; tem duas, mas ambas pertencem a caminhos específicos de reconhecimento facial. Também não é correcto presumir que o fluxo normal de playback recebe automaticamente `WifiCameraParam` através do contexto de câmara.

### Consequência para o fluxo de exportação SD
- `PlayBackClipViewModel.x2(SnapshotBean)` copia `PlayBackControlViewModel.v5` para `Liy0/a.Y(WifiCameraParam)`. No fluxo normal, se não houver uma atribuição externa prévia, o parâmetro transmitido será null.
- O facto de o motor SD aceitar estruturalmente um `WifiCameraParam` opcional não prova que null seja válido para MC210 nem que a factory escolha o ramo correcto. A decisão da factory depende também do registo `h31`/Media SDK e do estado do dispositivo.
- O caminho alternativo `PlaybackClipPlayViewModel.z2(SnapshotBean)` constrói o seu próprio `WifiCameraParam` quando `SnapshotBean.q()` existe; usa deviceId, MAC e `TAPO_CAMERA`, e define o booleano dual-shot. É um caminho distinto e não justifica reutilizar o enum Tapo para MC210.
- Não se deve copiar os valores de `FamiliarFaceInfoActivity`/ `StrangerFaceInfoActivity` para a MC210: além de serem específicos de um fluxo facial, o tipo literal `TAPO_CAMERA` não está validado para o modelo MERCUSYS.

### Próximo passo técnico
- Investigar o contrato real de `WifiCameraParam` na factory `Lpc1/g0` e nos motores `Lpc1/f0`/`Lpc1/j`: que campos são obrigatórios para MC210, em que condições o parâmetro pode ser null, como se obtém o tipo SDK correcto e como o `deviceId` é normalizado.
- Em paralelo, identificar se existe no runtime MERCUSYS uma fonte equivalente aos campos MAC/deviceId/deviceType/dual-shot que permita construir o objecto sem inventar valores: `ALCameraDevice`, `MediaDevice`, `TPMediaDevice` e o registo `h31`.
- Não criar setter artificial, não sintetizar `WifiCameraParam` nem iniciar PoC Android antes de fechar estes contratos. Fallback Accessibility 0.11.11 permanece intacto.



## Adenda 13.45.99 — expansão da auditoria do contrato do motor SD (24-12-2026)

### Reavaliação da proveniência de WifiCameraParam
- A Run 51668078713 mostrou 43 métodos com acessos ao field `PlayBackControlViewModel.v5`, incluindo dois únicos callsites de escrita externa não nula: `FamiliarFaceInfoActivity$c.a(long)` e `StrangerFaceInfoActivity$d.a(long)`.
- Ambos são fluxos de reconhecimento facial e usam `EnumDeviceType.TAPO_CAMERA`; não constituem fonte válida de parâmetros para o fluxo normal de Playback SD da MC210.
- O adaptador SD consulta `v5.getMac()` para algumas operações de apresentação/consulta de clips, enquanto `PlayBackClipViewModel.x2()` copia o objecto para `Liy0/a`. É necessário distinguir campos usados para UI/consulta de metadados dos campos efectivamente consumidos pela factory e transporte SD.
- Não se assume que null seja aceite só porque o campo começa a null; isso depende do ramo concreto do motor e dos métodos que lêem os campos.

### Nova auditoria lançada
- Workflow: `.github/workflows/mc210-download-gate-context-audit.yml`.
- Commit de expansão: `80c1338c573d2afc5a4ec3a6ed68741f0bf9f588`; blob SHA do workflow `c61d5ad3be8da3540303843ffdc1a7465fce50a7`.
- Run: `51668799519`, run number 4, evento push; job `159715755593`.
- Estado na última consulta: job `in_progress`; checkout em execução, extracção dos DEX e dump ainda pendentes.
- Foram acrescentadas à recolha integral as classes `Lpc1/g0`, `Lpc1/f0`, `Lpc1/j`, `Lpc1/i0`, `Lpc1/j0`, `WifiCameraParam`, `ALCameraDevice`, `MediaDevice`, `TPMediaDevice` e provider/helpers `h31`.
- Objectivo: determinar por inspecção dos corpos da factory e dos dois motores se `WifiCameraParam` pode ser null, quais os campos lidos em cada ramo, como a factory escolhe o motor e que dados reais da MC210 já existem nos modelos IoT/Media.
- A recolha continua estática. Não executar código MERCUSYS, não sintetizar parâmetros, não alterar APK e não iniciar PoC Android antes de fechar os contratos concretos.
- Fallback Accessibility 0.11.11 permanece intacto.



### Suplemento técnico — estrutura de VideoInfo (evidência já disponível, 24-12-2026)
- A fonte integral `pc1/i0.java` (`VideoInfo`), preservada no artefacto da Run 51495488940, confirma que o campo `WifiCameraParam` é privado, não anotado `@NonNull`, não inicializado pelo construtor e pode permanecer null até à chamada do setter `r(WifiCameraParam)`.
- O getter `m()` devolve directamente esse campo. O construtor de `VideoInfo` recebe deviceIdMD5, clientID, startTime, endTime, sampleRate e mimeType, mas não recebe `WifiCameraParam`.
- Esta estrutura demonstra que a camada de request admite representar a ausência do parâmetro; **não demonstra** que a factory ou os motores aceitem null em todos os ramos, nem que a MC210 possa ser exportada sem os dados adicionais.
- A classe `WifiCameraParam` contém apenas `deviceId`, `mac`, `deviceType` e `isDualShotCamera`; o construtor de três argumentos preenche os primeiros três e o booleano fica false por defeito.
- Esta observação será cruzada com os corpos completos de `Lpc1/g0`, `Lpc1/f0` e `Lpc1/j` na Run 51668799519, ainda em execução na última consulta.



## Adenda 13.46.00 — factory SD e aceitação de WifiCameraParam nulo (24-12-2026)

### Run 51668799519 — expansão da auditoria do motor SD
- Workflow: `.github/workflows/mc210-download-gate-context-audit.yml`.
- Run `51668799519`, run number 4; job `159715755593`: `completed/success`.
- Commit analisado: `80c1338c573d2afc5a4ec3a6ed68741f0bf9f588`.
- Artefacto `17802041294`, `mc210-download-gate-context-audit`, 242 333 bytes.
- SHA-256 GitHub e verificado localmente: `cca0e43b1eb80d01fb762df8a9743a88a36b56b5341dfeb03cdf1e66914a4ea0`.
- ZIP descarregado para `/mnt/data/mc210-download-gate-context-audit.zip`, extraído em `/mnt/data/mc210_gate_engine_run516687/`.
- 17 DEX; 21 classes-alvo encontradas. As classes MediaDevice/TPMediaDevice foram reportadas como ausentes devido aos descritores/path hints desta recolha; já tinham sido extraídas e analisadas em auditorias anteriores (Runs 51577672504 e 51577759115), pelo que esta ausência não invalida a evidência prévia.
- Fontes integrais relevantes incluídas: `Lpc1/g0` factory, `Lpc1/f0`, `Lpc1/j`, `Lpc1/i0`, `Lpc1/j0`, `WifiCameraParam`, `ALCameraDevice`, `h31/a,b,c`, ViewModels e gestor SD.
- Nenhum código MERCUSYS executado; nenhuma chamada cloud; nenhuma alteração à APK; sem teste Pixel.

### Factory `Lpc1/g0.h(VideoInfo, callback)` — decisão exacta
O fluxo DEX é:
1. Consulta `VideoInfo.m()` para obter `WifiCameraParam`.
2. Se o parâmetro for null, salta directamente para a criação de `Lpc1/j`.
3. Se não for null, consulta `isDualShotCamera()`.
4. Se não for dual-shot, consulta `h31/c.G(VideoInfo.deviceIdMD5)`; se G=true, escolhe `Lpc1/j`.
5. Nos restantes casos com parâmetro não nulo, escolhe `Lpc1/f0`.
6. Regista o motor e chama `engine.b(callback)`, que inicia/agenda a tarefa no broker `Lnc1/b.g(VideoInfo, callback)`.

Portanto, **WifiCameraParam nulo é explicitamente aceite pela factory** e selecciona o motor alternativo `Lpc1/j`; não causa rejeição nem NullPointerException na factory. Isto fecha a dúvida estrutural que tínhamos deixado em aberto.

### Construtor do motor alternativo `Lpc1/j(VideoInfo)`
- Não lê `WifiCameraParam) em nenhum ponto do construtor.
- Usa `VideoInfo.deviceIdMD5` para consultar `h31/c.I(deviceIdMD5)` e configurar o demux TS.
- Inicializa demux, callback, mapas de sessões e Handler.
- A classe `Lpc1/j` não contém referências ao tipo `WifiCameraParam`; a operação prossegue com o `VideoInfo` e o callback.
- O método `b(callback)` entrega `VideoInfo` e callback a `Lnc1/b.g`; não depende de um parâmetro Wi-Fi.
- `h31/c.I(id)` consulta o `TPMediaDevice` do ID no provider `h31`; se for Tapo Hub, retorna true, caso contrário delega em `t31.a.isH265MultiSliceSupport(id)`. Se o ID estiver vazio ou não houver dispositivo, o helper tem fallback true para o modo de demux. Isto é uma decisão de formato/codec, não uma verificação de rede.

### Construtor do motor primário `Lpc1/f0(VideoInfo)`
- Também suporta estruturalmente `WifiCameraParam == null`: usa `VideoInfo.deviceIdMD5` para consultar `h31/c.X(id)) e construir `Lwc1/b`; quando o parâmetro existe, normaliza `WifiCameraParam.deviceId` com `l71/c.c` antes de consultar/construir.
- No ramo null, cria `Lwc1/b(1,0,VideoInfo.deviceIdMD5)`; no ramo não-null usa o ID normalizado do parâmetro.
- No entanto, a factory corrente não escolhe `f0` quando o parâmetro é null; escolhe `j`. A aceitação null em f0 é observação de robustez do construtor, não o caminho normal da factory.

### Consequência para MC210
- O facto de `PlayBackControlViewModel.v5` permanecer null no fluxo normal **não é, por si só, um bloqueio ao motor SD**: a factory tem um ramo explícito para null e selecciona `Lpc1/j`.
- Não devemos criar nem injectar `WifiCameraParam` artificialmente para fazer a factory funcionar. Pelo contrário, preencher o campo sem conhecer o tipo correcto pode alterar a escolha do motor (para `f0`) e introduzir dados errados.
- A exportação continua dependente de:
  - `VideoInfo.deviceIdMD5` correcto e timestamps/canal/evento válidos;
  - provider `h31.a` instalado e dispositivo `TPMediaDevice` materializado no mapa;
  - sessão/capacidade de transporte disponível para a MC210;
  - gate de elegibilidade `h.M(deviceId)` já analisado;
  - callback e pipeline de demux/MP4.
- A chamada `h31/c.I` usa o Media SDK para identificar o perfil H.265/Hub, mas não é gate de conectividade nem substitui o registo do dispositivo.
- Não se provou ainda por teste runtime que a MC210 percorra o motor `j`, nem que o provider/TPMediaDevice estejam prontos no cenário headless. A análise é estática.

### Próximo passo
- Auditar a cadeia de `VideoInfo.deviceIdMD5` desde o `SnapshotBean`/evento de Playback até `wn.s.j()` e confirmar normalização, MAC, tipo e timestamps.
- Em paralelo, fechar o registo IoT/Media headless: fonte real do `ALCameraDevice`, refresh que o converte em `MediaDevice`, `TPMediaDevice` e contexto TDP; verificar se a tarefa de arranque consegue fazê-lo sem Home/Preview.
- Não construir `WifiCameraParam` artificial nem iniciar PoC até termos a origem de IDs e a prontidão do provider fundamentadas. Fallback Accessibility 0.11.11 permanece intacto.


### Suplemento 13.46.00-A — proveniência do VideoInfo e nova recolha SnapshotBean (24-12-2026)
- O método `Lwn/s.j(Liy0/a)` constrói `Lpc1/i0` com:
  - `Liy0/a.e()` → device ID base: se existir SnapshotBean, chama `SnapshotBean.f()`; caso contrário usa o campo `iy0.a.c`;
  - `B()` → channel ID (ou campo fallback);
  - `w()` → start time (SnapshotBean.r() quando presente);
  - `k()` → end time (SnapshotBean.j() quando presente);
  - `s()` → sample rate;
  - `p()` → MIME type;  - programas/streams são copiados separadamente;
  - se `Liy0/a.v()` não for null, o valor é normalizado por `l71.c.c()` e escrito no campo correspondente de VideoInfo;
  - `Liy0/a.D()` é copiado para `VideoInfo.WifiCameraParam`, podendo ser null.
- A factory usa `VideoInfo.c()` como ID para `h31/c.G()`; o motor `j` usa o mesmo ID para `h31/c.I()`. A origem e semântica exacta dos campos `iy0.a.c` e `iy0.a.y` ainda serão correlacionadas com os métodos do ViewModel e SnapshotBean.
- Nova recolha para fechar o contrato da gravação:
  - Commit `cddf8aaf4925cec9c817a27e27ce3ec4a1345bf5`.
  - Run `51669337364`, job `159717508008), workflow `.github/workflows/mc210-download-gate-context-audit.yml`.
  - Foi acrescentada a classe `com.tplink.libtpmediaother.database.model.SnapshotBean` ao dump integral para inspeccionar getters `f/u/r/j` e campos.  - Estado na última consulta: job queued.
- Documento-mestre não será usado como trigger da auditoria; o workflow dispara apenas por alteração do próprio workflow ou do APKM. Fallback Accessibility 0.11.11 intacto.



## Adenda 13.46.01 — SnapshotBean e proveniência dos parâmetros SD (24-12-2026)

### Run 51669337364 — SnapshotBean audit (sucesso)- Workflow `.github/workflows/mc210-download-gate-context-audit.yml`.
- Run `51669337364`, job `159717508008`: `completed/success`.
- Commit analisado: `cddf8aaf4925cec9c817a27e27ce3ec4a1345bf5`.
- Artefacto `17800594692`, `mc210-download-gate-context-audit`, 245 389 bytes.
- SHA-256 GitHub e verificado localmente: `8cb46cce745883d7db2bf963d6c7374f6377de3e2c07190f38c4f0ee0f5aa671`.
- ZIP descarregado para `/mnt/data/mc210-download-gate-context-audit.zip`, extraído em `/mnt/data/mc210_snapshotbean_run516693/`.
- Inclui fontes DEX integrais de `SnapshotBean`, `Liy0/a`, `Lwn/s`, `PlayBackClipViewModel`, `PlaybackClipPlayViewModel`, factory e motores.
- Nenhuma APK executada/alterada; sem chamadas cloud; sem teste Pixel.
### Contrato de SnapshotBean — campos confirmados
- `SnapshotBean.f()` devolve o campo `a`, explicitamente identificado pelo `toString()` como `deviceIdMD5`.
- `SnapshotBean.r()` devolve campo `d`, `startTime`.
- `SnapshotBean.j()` devolve campo `e`, `endTime`.
- `SnapshotBean.n()` devolve campo `c`, `fileId`.
- `SnapshotBean.g()` devolve campo `f`, `deviceName`.
- `SnapshotBean.q()` devolve campo `p`, cujo significado ainda não está nomeado no `toString()` e requer rastreio dos writers/callsites.- O modelo tem ainda userId, type, events1, displayTime, associatedAccount, eventTypeList, canais e mapa de eventos por canal.
- O construtor de 10 argumentos atribui deviceIdMD5, userId, fileId, startTime, endTime, type, events1, string auxiliar `p) e mapa de eventos; o construtor extenso acrescenta campos de apresentação/conta/eventos.

### Construção da tarefa de exportação
- `Liy0/a(SnapshotBean)` copia:
  - `SnapshotBean.f()` → campo interno `c), devolvido por `Liy0/a.e()`;
  - conserva o próprio SnapshotBean;
  - `SnapshotBean.r()` → timestamp inicial interno;  - define modo de tarefa 2 e chama inicialização temporal.
- `Liy0/a.e()` volta a devolver `SnapshotBean.f()` quando há SnapshotBean associado. Portanto o identificador-base passado a `Lwn/s.j()) e ao primeiro argumento de `VideoInfo` é o deviceIdMD5 já persistido no SnapshotBean.
- `Liy0/a.w()` / `k()` devolvem start/end directamente do SnapshotBean quando presente; não dependem de valores calculados pela UI.
- `Lwn/s.j()` cria `VideoInfo` com deviceIdMD5, channel ID, start/end, sample rate e MIME type. Copia event types/programas e, se existir `Liy0/a.v()), normaliza essa string via `l71/c.c()` e atribui-a ao campo auxiliar de VideoInfo; copia `Liy0/a.D()) para WifiCameraParam, inclusive quando null.
- O motor alternativo `Lpc1/j` usa o deviceIdMD5 de VideoInfo para consultar o provider Media SDK e preparar demux; não exige WifiCameraParam.
- A factory escolhe o motor alternativo `j` se WifiCameraParam for null, conforme adenda 13.46.00.

### Diferença entre os dois caminhos oficiais de UI- `PlayBackClipViewModel.x2(SnapshotBean)` (caminho principal do menu Download):
  - gateia com `h.M(h2(snapshotBean)));
  - constrói `Liy0/a(SnapshotBean)`;
  - popula canal, sample rate, MIME type e offset temporal;
  - quando `SnapshotBean.q()) não é null, copia esse valor para `Liy0/a.T()) e copia `PlayBackControlViewModel.v5) para WifiCameraParam;
  - `v5) pode ser null no fluxo normal já investigado.
- `PlayBackClipViewModel.h2(SnapshotBean)` usa `SnapshotBean.q()) se não nulo, passando-o por `jc1/a.h()); se q for null, usa o ID do contexto de Playback.
- `PlaybackClipPlayViewModel.z2(SnapshotBean)` (caminho alternativo):  - cria também `Liy0/a(SnapshotBean));
  - gera WifiCameraParam quando `SnapshotBean.q()) existe, usando o ID de dispositivo do contexto, MAC e enum `TAPO_CAMERA`;
  - não é o fluxo principal do menu Download auditado.
- Assim, o deviceIdMD5 persistido é a identidade-base da tarefa; o campo auxiliar `q()) pode fornecer identidade de dispositivo não-MD5/contextual para normalização e gate, mas a semântica e a sua origem ainda não estão demonstradas. Não confundir o campo auxiliar com deviceIdMD5.

### Gate e limitações
- O menu oficial não passa directamente do FCM para o motor. O caminho observado começa com um `SnapshotBean` real da base de dados de Playback, executa `h.M()), cria tarefa e envia-a ao gestor.
- A app MC210 Alert terá de correlacionar notificação FCM com o registo SD/Playback correcto e construir/obter os mesmos dados legítimos, sem inventar deviceIdMD5, canal ou timestamps.- O método `h.M) depende do estado IoT/TDP/capacidade/elegibilidade já documentado; não basta possuir deviceIdMD5.
- Próxima auditoria: localizar todos os callsites de `SnapshotBean` constructors e setter `Q(String)` (campo p), método `jc1/a.h(String)), e origem do contexto de Playback que alimenta `PlayBackClipViewModel.d`. Em paralelo, confirmar se a lista SD/Playback produz SnapshotBean com os campos necessários para MC210 sem abrir Home/Preview.
- Nenhuma implementação runtime iniciada; fallback Accessibility 0.11.11 intacto.



### Suplemento 13.46.01-A — nova auditoria de writers e normalização (24-12-2026)
- O workflow `.github/workflows/mc210-download-gate-context-audit.yml` foi ampliado para:  - extrair a classe `jc1/a` (normalização/hash de IDs);
  - varrer todos os métodos dos 17 DEX à procura de invocações dos construtores de `SnapshotBean`;
  - localizar invocações do setter `SnapshotBean.Q(String)` (escreve o campo `p`, devolvido por `q()`);
  - localizar callsites de `jc1/a.h(String)`;
  - exportar caller, método, descriptor, opcode e instrução para `snapshotbean-provenance-callsites.json`.
- Commit: `cf8f4e81048108002eeb949723143b1ec98865db`; workflow blob SHA `6dbf73d21d71898f80560ee7ca02c4ead848e1f0`.
- A execução correspondente ainda não apareceu na lista de runs no último poll; verificar Actions antes de concluir. Não tratar ausência temporária na API como falha nem como sucesso.
- A auditoria é estática e só cobre invoke direto nos DEX base extraídos; não exclui reflexão/JNI/callbacks dinâmicos.- Ponto técnico a fechar: o campo `SnapshotBean.p` (`q()`) é opcional e, quando presente, `PlayBackClipViewModel.h2()` aplica `jc1/a.h()` para obter o identificador usado no gate `h.M()). Na construção de VideoInfo, o deviceIdMD5 base continua a vir de `SnapshotBean.f()`; a string auxiliar normalizada é transportada num campo adicional. A semântica/origem de `p` não está ainda demonstrada.
- Sem alterações à APK; fallback Accessibility 0.11.11 intacto.



## Adenda 13.46.02 — origem real do campo auxiliar e MD5 (24-12-2026)

### Run 51669883972 — SnapshotBean writers / normalização- Workflow `.github/workflows/mc210-download-gate-context-audit.yml`.
- Run `51669883972`, job `159719337180`: `completed/success`.
- Commit analisado `cf8f4e81048108002eeb949723143b1ec98865db`.
- Artefacto `17802940590`, ZIP 264 723 bytes.
- SHA-256 GitHub e verificado localmente: `3fac12b24ba4a42d14e587f216cbbe9c60dc8a889855619e58410aee0e7edf74`.
- ZIP descarregado para `/mnt/data/mc210-download-gate-context-audit.zip`, extraído em `/mnt/data/mc210_snapshot_provenance/`.
- 17 DEX, 1 117 ocorrências directas de construtores/SnapshotBean.Q/jc1.a.h; o número é lexical bruto, não representa 1 117 writers únicos.
- Construtores de SnapshotBean: 8 callsites directos no universo DEX. Principais:  - `PlayBackControlViewModel.b7(DetectionList wrapper)`: constrói cada SnapshotBean a partir de `SnapshotPlaybackItem`.
  - `PlaybackClipPlayViewModel.b2()`: constrói SnapshotBean auxiliar para o caminho alternativo de clip e chama `Q(String)`.
  - `SnapshotBeanDao.g(Cursor,int)`: reconstitui linhas persistidas.
  - outros construtores sem argumento em caminhos específicos.
- No callsite normal `PlayBackControlViewModel.b7()`, os argumentos passados ao construtor são, por ordem:
  1. field `PlayBackControlViewModel.B`;
  2. `PlayBackRepository.O3()`;
  3. `SnapshotPlaybackItem.getFileId()`;  4. `getStartTime()`;
  5. `getEndTime()`;
  6. `getType()`;
  7. `getEvents1()`;
  8. **`getSrcDeviceId()`**;
  9. `getChnEvents()`.
- O construtor de SnapshotBean atribui o primeiro argumento a `deviceIdMD5` (campo a) e o oitavo argumento a `p` (campo devolvido por `q()`). Assim, no caminho normal SD, `SnapshotBean.q()` é preenchido com o `srcDeviceId` do `SnapshotPlaybackItem`; não é um campo arbitrário nem um token.
- `PlayBackClipViewModel.h2(SnapshotBean)` usa `SnapshotBean.q()` se não nulo e aplica `jc1/a.h()`; se q for null, usa o ID guardado no contexto Playback (`this.d`).- `jc1/a.h(String)` é comprovadamente MD5: obtém bytes da String, aplica `MessageDigest.getInstance("md5")`, calcula digest e converte bytes para hexadecimal minúsculo. Logo, o valor derivado de `srcDeviceId` é o deviceIdMD5 usado pelo gate.
- No caminho alternativo `PlaybackClipPlayViewModel.w2(Intent)`, recebe `key_hub_device_id`, `key_device_id`, MAC, hub flag, timestamps e user ID; guarda os IDs originais e calcula os respectivos MD5 com `jc1/a.h()`. `b2()` copia o hub ID para `SnapshotBean.q()`; depois `z2()` calcula gate ID por `f2()`, que selecciona o ID MD5 apropriado conforme hub/subdevice.
- A classe `SnapshotBeanDao` também invoca `Q(String)` ao materializar dados persistidos. O setter Q não é usado apenas no caminho alternativo: faz parte da persistência ORM.
- A lista SD normal não depende de um campo `q` fabricado: a fonte é `SnapshotPlaybackItem.getSrcDeviceId()` e o MD5 do contexto é campo separado.

### Consequência para MC210
- O esquema normal de Playback contém os dois identificadores necessários: `deviceIdMD5` do contexto de Playback e `srcDeviceId` por registo.
- A correlação de evento FCM deve procurar o `SnapshotPlaybackItem`/SnapshotBean pelo dispositivo, intervalo temporal e duração, usando o registo real devolvido pelo sistema; não é necessário inventar fileId nem timestamps.
- O caminho normal de Download obtém o ID gate a partir de `srcDeviceId` (MD5) quando disponível; caso contrário recorre ao ID do contexto.
- Esta descoberta reduz a incerteza de construção de SnapshotBean, mas não prova que o endpoint/caminho de obtenção da lista Playback possa ser invocado headless nem que a MC210 esteja carregada no mapa IoT/TDP.
- Próxima etapa: confirmar como `PlayBackControlViewModel.B` é inicializado (MD5 do device ID ou outra fonte), como `SnapshotPlaybackItem` é obtido sem UI, e se o serviço de Playback pode obter a lista SD em background com o contexto da MC210. Depois, mapear os dados reais para um adaptador independente do ViewModel.
- Nenhuma app/APK alterada ou executada; sem teste Pixel. Fallback Accessibility 0.11.11 intacto.



### Suplemento 13.46.02-A — distinção entre deviceIdMD5 e srcDeviceId
- Inspecção integral do DEX `PlayBackControlViewModel.b7()` confirmou que o construtor de SnapshotBean recebe primeiro `PlayBackControlViewModel.B` e, como oitavo argumento, `SnapshotPlaybackItem.getSrcDeviceId()`.
- No construtor `SnapshotBean(String,int,String,long,long,int,Long,String,Map)`, o primeiro argumento é escrito no campo `a` (`deviceIdMD5)) e o oitavo no campo `p` (getter `q()`). Logo, o registo SD normal contém duas identidades distintas: hash MD5 do contexto e ID fonte da câmara.
- `jc1/a.h(String)` é MD5 + hexadecimal minúsculo, sem prefixo/sufixo, calculado sobre `String.getBytes()`. O método usa charset default Android (UTF-8 na plataforma actual).
- `PlayBackClipViewModel.h2(SnapshotBean)` calcula o MD5 do `srcDeviceId` quando q não é null; caso contrário usa o ID do contexto Playback já preparado.
- No caminho alternativo, `PlaybackClipPlayViewModel.w2(Intent)` recebe `key_hub_device_id`, `key_device_id`, MAC, hub flag e timestamps; calcula MD5 dos IDs. `b2()` põe o ID do hub em SnapshotBean.q; `z2()` selecciona o ID MD5 apropriado via `f2()`, que usa a flag hub/subdevice e o contexto real.
- A classe `SnapshotBeanDao` chama `Q(String)` ao reconstruir linhas ORM; isto não é evidência de um writer remoto separado.
- Nova auditoria lançada para resolver a origem do field `PlayBackControlViewModel.B` e os pontos de obtenção de `SnapshotPlaybackItem`:
  - Commit `63bd3a65e9abb043cd227f98876c079fbdce3984`.
  - Run `51670388448`, job `159721063870`.
  - Estado na última consulta: queued; workflow `.github/workflows/mc210-download-gate-context-audit.yml`.
  - O artefacto deverá incluir todos os métodos que lêem/escrevem o field B e os callsites de SnapshotPlaybackItem.
- Ainda não se demonstrou uma chamada headless para obter a lista SnapshotPlaybackItem nem a construção inicial de `PlayBackControlViewModel` sem o contexto Home/Playback. A exportação directa requer um registo legítimo e contexto válido, não apenas os campos isolados.



## Adenda 13.46.03 — contexto Playback e origem de deviceIdMD5 (24-12-2026)

### Run 51670388448 — Playback context provenance
- Workflow `.github/workflows/mc210-download-gate-context-audit.yml`.
- Run `51670388448`, job `159721063870`: `completed/success`.
- Commit analisado `63bd3a65e9abb043cd227f98876c079fbdce3984`.
- Artefacto `17801349042`, 289 041 bytes; SHA-256 verificado localmente `caa2afbbd6e3edc7a799a31e8ff60ed19d969011b776b88419e256b2ebecd38a`.
- ZIP extraído em `/mnt/data/mc210_playback_context_run516703/`.
- 17 DEX; 291 ocorrências de SnapshotPlaybackItem; 20 métodos que acedem ao field B. Os contadores são invocações/leituras lexicais, não número de objectos ou writers únicos.
- Fontes de MediaDevice/TPMediaDevice voltaram a não ser extraídas por path hint; consultar auditorias específicas anteriores para esses tipos.

### Resultado: origem do ID base
- `PlayBackControlViewModel.p6(PlaybackMainViewModel)` faz uma cópia directa:
  - lê `PlaybackMainViewModel.e` (String);
  - escreve em `PlayBackControlViewModel.B`;
  - resolve `CommonCameraRepository` para o mesmo ID;
  - conserva a referência ao PlaybackMainViewModel.
- Assim, `PlayBackControlViewModel.B) não é criado por hashing local nesta classe: é herdado do ID já colocado em `PlaybackMainViewModel.e`.
- `PlayBackControlViewModel.b7()` usa B como primeiro argumento de SnapshotBean, mapeado para `deviceIdMD5`. O nome e a origem do campo upstream sugerem que já é o ID normalizado/MD5 fornecido pelo contexto Playback, mas é necessário inspeccionar a classe PlaybackMainViewModel para confirmar o seu construtor/atribuição e a origem do campo e.
- `PlayBackControlViewModel.Z3(DailyPlaybackItem)` lê `DailyPlaybackItem.getSrcDeviceId()`; quando o campo não está vazio, aplica `jc1/a.h()` (MD5) e encaminha para `o9(...,srcDeviceIdMD5,...)`. Isto confirma que a API de playback fornece IDs fonte e a app calcula MD5 para operações por origem.
- `C8(...,String srcDeviceId)` também faz MD5 sobre o srcDeviceId quando presente e usa B como fallback/identidade base em determinados ramos.
- `b7(DetectionList)` transforma SnapshotPlaybackItem em SnapshotBean, com fileId, início/fim, tipo, events1, srcDeviceId e eventos por canal. A lista é obtida antes do parsing neste método, através do argumento `iz0/q`; este método não faz o pedido de rede.
- Não se demonstrou ainda o método/repository que obtém `DetectionList`/SnapshotPlaybackItem em modo headless, nem a origem do `PlaybackMainViewModel.e`.

### Próxima auditoria
- Extrair integralmente `PlaybackMainViewModel`, `PlaybackClipPlayViewModel`, `PlayBackRepository` e `PlayBackBaseRepository`.
- Localizar quem constrói PlaybackMainViewModel e atribui `e`, o método API que devolve DetectionList/SnapshotPlaybackItem, os seus parâmetros obrigatórios e dependências de `TPCameraDeviceContext`/CommonCameraRepository.
- Determinar se o repository de Playback pode ser chamado em background com o contexto IoT já disponível, sem instanciar fragmentos/ViewModels nem abrir Home/Preview.
- Nenhuma alteração APK/runtime; fallback Accessibility 0.11.11 intacto.



### Suplemento 13.46.03-A — auditoria seguinte de Playback headless preparada (24-12-2026)
- Actualizado o workflow `.github/workflows/mc210-download-gate-context-audit.yml` para incluir fontes integrais de:
  - `PlaybackMainViewModel` (origem do field `e));
  - `PlayBackRepository` e `PlayBackBaseRepository` (contrato de obtenção de clips);
  - `TPCameraDeviceContext` (contexto IoT);
  - `iz0/q` (wrapper/lista de detecções entregue a `PlayBackControlViewModel.b7()`).
- Commit `9ffdb6e392499bb8204fb239204637206085b041`; workflow blob SHA `a404e0140b6884623e1b1d74dbfb29387bb2c07a`.
- Branch confirmado nesse commit. No último poll, ainda não havia nova run visível na API Actions; não assumir que executou. Voltar a consultar antes de prosseguir com análise.
- Esta auditoria deverá revelar o construtor/atribuição de `PlaybackMainViewModel.e`, os métodos de rede/repositório e os parâmetros de contexto. Continua sem executar código MERCUSYS.



## Adenda 13.46.04 — origem confirmada do ID e dependências do Playback (24-12-2026)

### Run 51670789519 — Playback repository/context audit
- Workflow `.github/workflows/mc210-download-gate-context-audit.yml`.
- Run `51670789519`, job `159722365908`: `completed/success`.
- Commit analisado `9ffdb6e392499bb8204fb239204637206085b041`.
- Artefacto `17802791795`, 376 847 bytes; SHA-256 verificado localmente `e2380f1119d94dd7f94dae732505df9e76931ed129dd8857b9868a90b6627bf7`.
- ZIP extraído em `/mnt/data/mc210_playback_context_run516707/`.
- 17 DEX; 33 classes-alvo no inventário. O extractor encontrou as três classes centrais de Playback e `iz0/q`; os hints de `TPCameraDeviceContext`, `MediaDevice` e `TPMediaDevice` estavam errados e não extraíram essas classes.

### Descoberta decisiva: identidade do dispositivo
- Construtor `PlaybackMainViewModel(Application,TPCameraDeviceContext)` lê directamente `TPCameraDeviceContext.getDeviceIdMD5()` e atribui o valor a `PlaybackMainViewModel.e) e `g`.
- O mesmo construtor obtém `ALCameraDevice` de `TPCameraDeviceContext.getCameraDevice()` e resolve `CommonCameraRepository` e `CameraSettingRepository` pelo contentor de repositórios, usando o deviceIdMD5.
- Portanto, a origem do ID base está confirmada: não é calculado a partir da notificação nem de um alias; vem do contexto real da câmara já materializado no runtime IoT.
- `PlayBackControlViewModel.p6(PlaybackMainViewModel)` copia esse ID para B, usado como deviceIdMD5 em SnapshotBean.
- O método `PlaybackMainViewModel.j4()` consulta `TPIoTClientManager.P1(e)`, exige que o resultado seja `ALCameraDevice`, verifica propriedades do dispositivo e acede ao `getTdpCameraDevice()`. Isto confirma que o contexto Playback pressupõe um dispositivo no gestor global e o respectivo contexto TDP; não é possível fabricar apenas o ID e esperar que a exportação funcione.

### Repositório Playback
- `PlayBackBaseRepository(TPCameraDeviceContext)` herda de `CameraRepository` e inicializa estado LiveData, listas, mapas, calendários e estado de playback.
- `PlayBackRepository(TPCameraDeviceContext)` herda do base e constrói um identificador interno derivado de cloud username + deviceIdMD5 (hash), usado para estado/cache por conta/dispositivo.
- O wrapper `iz0/q` contém `DetectionList`, um booleano e campos auxiliares; não é, por si só, a chamada de rede.
- `PlayBackRepository` contém operações para obter dados de playback e metadados (métodos obfuscados como `C7/r7/s7`, `W7/X7`, `a8/b8/c8`), e o base repository agrega resultados de segmentos/deteções. Ainda não foi isolado o método público exacto que devolve a lista SD `SnapshotPlaybackItem` nem a cadeia de chamada que a invoca sem UI.
- `TPCameraDeviceContext` foi procurado sob o package incorrecto `.../device/`; o descritor real indica `com.tplink.libtapocameranetwork.TPCameraDeviceContext`. Corrigir o selector na próxima auditoria.
- O caminho de dados continua a exigir: contexto TPCameraDeviceContext válido → ALDevice no TPIoTClientManager → CameraComponent/SD capability → PlayBackRepository → DetectionList/SnapshotPlaybackItem → SnapshotBean → motor SD.

### Próximo passo
- Corrigir o package hint de TPCameraDeviceContext.
- Acrescentar ao scanner DEX índice de todos os construtores e callsites para `PlaybackMainViewModel` e `PlayBackRepository`, e todas as chamadas aos métodos públicos/operacionais do repository.
- Inspeccionar métodos exactos de aquisição diária e listagem de detecções, identificando o endpoint/repository de rede, parâmetros temporais e CameraComponent.
- Verificar se há chamada independente da UI ou se o único caller é ViewModel/Fragment.
- Sem alterações à APK, sem execução de código MERCUSYS, sem teste Pixel. Fallback Accessibility 0.11.11 intacto.


### Suplemento 13.46.04-A — scanner de construtores e callsites preparado
- Corrigido no workflow o descritor de `TPCameraDeviceContext` para o package real `com.tplink.libtapocameranetwork.TPCameraDeviceContext`.
- Acrescentados índices DEX de:
  - todos os callsites dos construtores `PlaybackMainViewModel(TPCameraDeviceContext)` e `PlayBackRepository(TPCameraDeviceContext)`;
  - todas as chamadas a métodos de `PlayBackRepository`, com caller, método, descritor e opcode.
- Commit `8ad683d755eb27949f2188715c960f2d10ae4bce`; workflow blob SHA `0a4785c6b594a94cfc5dc1d15b877484adc15538`.
- Branch confirmado nesse commit. A API Actions ainda não apresentava a nova run no último poll; não presumir execução.
- A próxima run deverá fechar se os ViewModels/repos são criados exclusivamente por UI factories/Fragments ou se existe callsite alternativo reutilizável em background.
- Inspecção adicional do inventário anterior: os principais produtores/transformadores de `SnapshotPlaybackItem` são `PlayBackBaseRepository.C2`, `o2`, `P2`, e o ViewModel `PlayBackControlViewModel.b7`. O método `C2` constrói `DetectionList`/wrapper `iz0/q`; precisa de rastreio até à resposta de rede para identificar a chamada concreta que devolve os clips.


### Estado da execução seguinte (poll 24-12-2026)
- A alteração do workflow gerou a Run `51671321078`, job `159724136825`, commit `8ad683d755eb27949f2188715c960f2d10ae4bce`.
- Último poll: job `in_progress`; verificação APKM e extracção DEX concluídas; fase de análise DEX em execução; artefacto ainda não publicado.
- Aguardar conclusão e validar checksum antes de usar os novos callsites. Não inferir resultado a partir do estado parcial.



## Adenda 13.46.04 — origem do contexto e contrato do repositório Playback (24-12-2026)

### Run 51671321078 — corrigir package e indexar chamadas Playback
- Workflow `.github/workflows/mc210-download-gate-context-audit.yml`.
- Run `51671321078`, job `159724136825`: `completed/success`.
- Commit analisado `8ad683d755eb27949f2188715c960f2d10ae4bce`.
- Artefacto `17801799924`, 380 431 bytes; SHA-256 `4f85f08d1434cb8078ef2918d683f9eb80639fb698eee0824e00a76b15998432`, verificado localmente.
- ZIP extraído em `/mnt/data/mc210_run516713/`; fontes-alvo em `/mnt/data/PlaybackMainViewModel.txt`, `PlayBackControlViewModel.txt`, `PlayBackRepository.txt`, `PlayBackBaseRepository.txt`, `TPCameraDeviceContext.txt`, `q.txt`.
- 17 DEX; 291 ocorrências SnapshotPlaybackItem; 172 callsites da classe PlayBackRepository; 2 construtores directos localizados para PlayBackRepository; 20 métodos que acedem ao field PlaybackControlViewModel.B. Contagens lexicais/callsites, não contagem de operações em runtime.

### Descobertas verificadas
1. `PlaybackMainViewModel(Application,TPCameraDeviceContext)` lê do contexto:
   - `TPBaseDeviceContext.getDeviceIdMD5()` → field `e` (e também `g`);
   - `getCameraDevice()` → `ALCameraDevice` field `d`;
   - resolve `CommonCameraRepository` e `CameraSettingRepository` por `IoTNetwork.repository.base.e.f(deviceIdMD5,Class)`.
   Portanto o ID não é criado pelo ViewModel: vem do contexto real IoT já materializado.
2. `PlayBackControlViewModel(Application,TPCameraDeviceContext)` resolve `PlayBackRepository` através do mesmo contentor de repositórios por device ID. O ViewModel contém LiveData/estado UI, mas o repositório é uma dependência por dispositivo.
3. `PlayBackRepository(TPCameraDeviceContext)` chama o construtor de `PlayBackBaseRepository`, obtém `TCAccountBean` de `TPCameraDeviceContext.getAccountContext().f()`, lê cloud username e deviceIdMD5, concatena internamente e calcula chave MD5 para cache/estado do repositório. O contexto válido de conta é portanto uma dependência real, não basta fornecer só um String deviceId.
4. `PlayBackBaseRepository` estende `CameraRepository` e recebe `TPCameraDeviceContext`; o seu estado mantém listas de `SnapshotPlaybackItem`, `DailyPlaybackItem`, selecção, calendário, LiveData e estado de pedido. É uma classe de domínio com dependência AndroidX/Reactive, não um método estático simples.
5. O modelo `Liz0/q` encapsula `DetectionList`, flag booleana, inteiro e timestamp; é wrapper de resultado, não a origem dos clips.
6. O fluxo de clips não depende de `WifiCameraParam` para o caminho base. O parâmetro aparece em caminhos especiais/hub e em filtros adicionais; o factory SD continua a aceitar null e escolhe motor alternativo j, conforme auditoria 51668799519.
7. O ViewModel de Playback chama vários métodos públicos/internos de `PlayBackBaseRepository`, incluindo consultas por intervalos de tempo, filtros e eventos. Métodos como `d2(CameraComponent,ty0/a,start,end)`, `i6(CameraComponent,ty0/a)`, `j6(...)`, `Z5(...)` e `m7(...)` são wrappers reativos de operações do repositório. `C2(List,boolean,Calendar,long)` transforma SnapshotPlaybackItem em objectos/segmentos apresentados na UI; não é a chamada de rede.
8. O construtor de `PlayBackRepository` é invocado directamente por `PlaybackChannelRepository` e `PlaybackHubRepository`, ambos com `TPCameraDeviceContext`. Não existe evidência nesta run de construção headless independente nem de chamada de API fora do runtime IoT.
9. O gate de elegibilidade continua a ser TDP/registo/cifragem V4/capacidade da CameraComponent, não uma comparação explícita de SSID. A confirmação empírica do utilizador de exportação remota mantém-se válida.

### Conclusão / lacuna exacta
- A obtenção de clips passa pelo `PlayBackBaseRepository` ligado a `TPCameraDeviceContext` e à API de câmara via `CameraBaseRepository.R()`/cliente `hz0/wh`.
- Ainda não foi isolado o endpoint/método exacto que devolve `DetectionList`/SnapshotPlaybackItem, nem a sequência de inicialização do `PlayBackBaseRepository` para o primeiro pedido (obtenção de VOD userId, timezone, capability/component, data range e paginação).
- O caminho provável de investigação é seguir as lambdas `cz0/t1`, `cz0/p1`, `cz0/a0` e o método API `hz0/wh` invocado por `PlayBackBaseRepository.W5/X5/e6/h6`. Não declarar endpoint nem método de rede até inspeccionar esses callsites e assinaturas.

### Próxima auditoria
- Extrair as classes internas/lambdas acima e a interface/API `hz0/wh`, mais `CameraRepository`, `PlaybackChannelRepository`, `PlaybackHubRepository`.
- Mapear exact-callsite do pedido `getVodUserId` e `searchSnapshotInternal`, request DTOs, parâmetros de intervalo e resposta.
- Identificar qual método público do repositório é chamado pela UI para obter snapshots e se pode ser chamado headless depois de materializar o TPCameraDeviceContext.
- Nenhuma alteração da APK/runtime; fallback Accessibility 0.11.11 intacto.



### Suplemento 13.46.04-A — auditoria de aquisição de SnapshotPlaybackItem preparada
- Workflow `.github/workflows/mc210-download-gate-context-audit.yml` ampliado para extrair:
  - `CameraRepository`, `PlaybackChannelRepository`, `PlaybackHubRepository`;
  - contrato API `hz0/wh`;
  - lambdas `cz0/t1`, `cz0/p1`, `cz0/a0), `cz0/t0`;
  - callsites de métodos `PlayBackBaseRepository` e de métodos `hz0/wh`.
- Artefactos adicionais esperados: `playback-base-repository-callsites.json` e `camera-playback-api-callsites.json`.
- Commit `5606f2bd8d14337720839e7240be2240bdd1fe6a`; workflow content SHA `d34ec56a4b77b1b454c6d95f2be5c3716693dc27`.
- Branch confirmado no commit. Última consulta ainda não mostrava nova run Actions; não assumir execução. Poll antes de interpretar resultados.
- Objectivo: ligar o request concreto de `getVodUserId` e `searchSnapshotInternal` ao método API, DTO, parâmetros de data/paginação e resposta `DetectionList`; determinar o mínimo de chamadas de repositório headless.



## Adenda 13.46.05 — primeira identificação da API de pesquisa de Playback (24-12-2026)

### Run 51672826463 — snapshot query callsites
- Workflow `.github/workflows/mc210-download-gate-context-audit.yml`.
- Run `51672826463`, job `159729146076`: `completed/success`.
- Commit analisado `5606f2bd8d14337720839e7240be2240bdd1fe6a`.
- Artefacto `17802713979`, 471 551 bytes; SHA-256 `794da285158b6616fe9f7e79c77fdfc602e2c5d1d1700f5a3d272d6a1656baab`, verificado localmente.
- ZIP extraído em `/mnt/data/mc210_run516728/`; inventário inclui 1 462 callsites de PlayBackBaseRepository e 1 771 callsites para a classe `hz0/wh` (contagens brutas, não representam requests únicos).
- Foram identificadas as seguintes chamadas directas do repositório à API obtida por `CameraBaseRepository.R()`:
  - `PlayBackBaseRepository.J4(CameraComponent,int,long,long,Liz0/l)` → `hz0/wh.P7(CameraComponent,int,long,long,int,int,String)`. A chamada transmite a CameraComponent, índice/tipo, intervalo temporal, dois parâmetros de paginação e uma String devolvida por `libtapoiotnetwork.utils.h.b()`.
  - `H4(int,String,Liz0/l)` → `hz0/wh.N7(int,String,int,int)`.
  - `N4(TimeZone,Liz0/l)` → `hz0/wh.va(long,long,int,int)`.
  - `W5(CameraComponent,Liz0/m,int)` prepara intervalos por data e chama `e6(...)`; esta última cria a lambda `cz0/t1`, que encaminha para `W0` e `c5`.
  - `h6(CameraComponent,ty0/a,Liz0/m,boolean)` cria lambda `cz0/p1`.
- `J2()` chama `hz0/wh.Ua()`; `M3()` chama `hz0/wh.Ia()`. Ainda não se atribuiu com segurança semântica a estas duas chamadas (poderão integrar preparação/identificação de utilizador, mas isso não foi provado).
- O caminho de calendário respeita `CameraComponent.isSupportUtcDst()` e timezone guardada no repositório. Para câmaras com suporte UTC/DST, usa um intervalo de página; noutros ramos, pode dividir a consulta em dois dias quando a hora local atravessa uma fronteira.
- Não se deve ainda chamar a `P7` endpoint final de snapshot sem inspeccionar a implementação de `hz0/wh`, a annotation/route e o DTO. O nome da classe/API é ofuscado; os nomes de método não são semânticos.
- O método `P3(CameraComponent)` tem string de log `getUserID` e fluxo separado; requer inspeção integral antes de concluir se obtém VOD user ID ou outro dado.

### Próxima auditoria lançada
- Acrescentadas fontes `hz0/wh`, lambdas `cz0/p1`, `cz0/t1`, `cz0/f2`, `cz0/l1`, `cz0/m1`, `cz0/v1`, DTOs `DetectionList` e `SnapshotPlaybackItem`, e `CameraBaseRepository`.
- Commit `d492465020a91df5c4676bbf69b63d146893a8f6`; workflow content SHA `113d9ec4d105c2d0112be2b2725fb2b2416c2363`.
- Objectivo: mapear rota/API, request DTO, significado dos parâmetros e resposta; resolver `getUserID`/VOD user ID; distinguir a pesquisa de snapshots da consulta diária de playback.
- Nenhuma alteração APK/runtime; Accessibility 0.11.11 intacta.



## Adenda 13.46.06 — análise da API Playback e do VOD user ID (24-12-2026)

### Run 51673319670 — API wrapper, DTOs e lambdas
- Workflow `.github/workflows/mc210-download-gate-context-audit.yml`.
- Run `51673319670`, job `159730785705`: `completed/success`.
- Commit analisado `d492465020a91df5c4676bbf69b63d146893a8f6`.
- Artefacto `17803816959`, 476 056 bytes; SHA-256 `be267bf76f8c5825db4fec41344840fd2d6c89d9fdf9515c29ce5555a25d0285`, verificado localmente.
- ZIP extraído em `/mnt/data/mc210_run516733/`; DEX auditou 17 DEX e extraiu corpos dos métodos/classes-alvo.
- `PlayBackBaseRepository.J4(CameraComponent,int,long,long,Page)` chama `CameraBaseRepository.R().P7(component,int,start,end,pageStart,pageEnd,clientId)`. Os limites da página vêm de `Page.a()`, `Page.a()` e `Page.b()`; pageEnd = pageStart + pageSize - 1. clientId vem de `libtapoiotnetwork.utils.h.b()`. O resultado é agendado em scheduler e passa pelo handler `cz0/f2` → `R0(Response)`.
- `hz0/wh.P7(...)` é wrapper de transporte: chama `Ja(EnumCameraTransportType)` e aplica operação `hz0/z1`. Não contém, por si só, a route HTTP; ainda falta inspeccionar `hz0/z1` e o método concreto do transport client.
- `DetectionList` contém `snapshotEnable`, `toBeContinued` e `detectionList: List<SnapshotPlaybackItem>`. O DTO é paginado: `toBeContinued` permite continuar a pesquisa.
- `SnapshotPlaybackItem` contém `startTime`, `endTime`, `type`, `fileId`, `events1`, `srcDeviceId`, `eventsInfo`, `channelId`, `chnEvents`. É suficiente para construir SnapshotBean de exportação quando correlacionado com o ID de câmara/contexto.
- `PlayBackBaseRepository.P3(CameraComponent)` é efectivamente o caminho `getUserID`:
  - primeiro chama `I5(CameraComponent)` para decidir se precisa de pedido;
  - se não precisar, devolve `VodUserId(1)`;
  - se existir pedido pendente, espera pelo estado partilhado;
  - se já existir `u > 0), devolve o ID em cache;
  - caso contrário chama `J2()`, que usa `hz0/wh.Ua()`, e depois grava o resultado através da lambda `cz0/e0`.
- O campo `u) começa em -1 no construtor do repositório. Portanto, em primeira utilização o ID VOD pode exigir uma operação de rede; não deve ser assumido nem inventado como constante.
- `hz0/wh.Ua()` é igualmente wrapper: usa `Ja(EnumCameraTransportType)` e a operação `hz0/mg`. Ainda falta inspeccionar a implementação efectiva do transporte.
- `PlayBackBaseRepository.W5(CameraComponent,date,page)` decide o pedido diário; para câmaras com UTC/DST support usa um único intervalo; noutros ramos ajusta a data à timezone e pode consultar dois dias adjacentes, combinando os resultados. O caminho acaba por chamar `e6(...)` e lambdas `cz0/t1)/`cz0/p1`.
- `DetectionList.toBeContinued` e o cálculo Page provam paginação; a lógica exacta de repetição/terminação é feita no repositório e deve ser preservada no adaptador.
- A rota HTTP, protocolo de transporte (local/remote), request body e semântica de todos os argumentos ainda não estão provados apenas por estes wrappers.

### Próxima auditoria lançada
- Adicionadas classes `hz0/z1`, `cz0/d0`, `cz0/e0`, `cz0/o1`, `cz0/z1`, DTOs `VodUserId`, `Response`, `DailyPlaybackList`.
- Commit `f138389b5f2222bda8401ccf47932e96212610ee`; workflow content SHA `25bcefc2b0eda36bb24b5ca8cb53e76a7121add4`.
- Objectivo: identificar transporte efectivo/route para `P7) e `Ua), request DTOs, parâmetros, gestão de sessão e requisitos de clientId. Distinguir chamada de VOD user ID de pesquisa de clips.
- Nenhuma alteração APK/runtime; Accessibility 0.11.11 intacta.



## Adenda 13.46.07 — análise da Run 51673865317: operação Playback e selecção de transporte (24-12-2026)

### Identificação e integridade
- Workflow: `.github/workflows/mc210-download-gate-context-audit.yml`.
- Run `51673865317`, job `159732577059`: `completed/success`.
- Commit auditado: `f138389b5f2222bda8401ccf47932e96212610ee`.
- Artefacto `17803562362`, `mc210-download-gate-context-audit`, 479 005 bytes.
- SHA-256 ZIP GitHub/local: `3ad8b0ee6049e11ddb48143f42e4951aab63608e5f4dcbb46d69074d5b0d30cc` (coincidente).
- Extraído em `/mnt/data/run51673865317/`; contém 12 ficheiros, incluindo 3,52 MB de dump DEX, 17 DEX e inventários de callsites.
- A execução foi estática; não executou código MERCUSYS, não fez pedidos à câmara/cloud e não testou o Pixel.

### 1. Pesquisa de gravações: cadeia concreta até ao transporte
- `PlayBackBaseRepository.J4(CameraComponent,int,long,long,Page)` constrói os parâmetros de paginação:
  - `pageStart = Page.a()`;
  - `pageEnd = pageStart + Page.b() - 1`;
  - encaminha `CameraComponent`, o inteiro de tipo/filtro, timestamps start/end e estes limites para `CameraBaseRepository.R().P7(...)`.
- O argumento String adicional vem de `com.tplink.libtapoiotnetwork.utils.h.b()` (client ID/runtime helper); não foi decifrada nesta run a semântica integral desse valor.
- `hz0/wh.P7(...)` não é a implementação HTTP/route: escolhe um transporte através de `Ja(EnumCameraTransportType)`, depois aplica a operação `hz0/z1`.
- `hz0/z1.apply()` chama `hz0/wh.W2(...)`; esta encaminha os parâmetros para `qz0/xg.Y9(CameraComponent,int,long,long,int,int,String)`.
- Assim, o caminho estático é:
  `PlayBackBaseRepository.J4 → CameraBaseRepository.R().P7 → hz0/wh.Ja → hz0/z1 → hz0/wh.W2 → qz0/xg.Y9`.
- A operação concreta `qz0/xg.Y9`, a sua implementação, serialização, método de protocolo e resposta ainda não foram extraídos. Não atribuir ainda uma rota HTTP nem afirmar que é HTTP/REST.
- `hz0/wh.Ja` confirma selecção dinâmica de transporte: trata explicitamente BLE quando pedido e disponível; para os restantes casos consulta estado do próprio transporte, distingue subdispositivo/parent transport e resolve o self transport. O corpo de `hb()`, `jb()`, `t9()`, `N9()` e `ja()` não foi completamente classificado nesta run. Isto é consistente com a necessidade de runtime IoT/TDP real e não com uma chamada isolada por URL.
- Não se pode concluir desta auditoria que a chamada use sempre LAN nem que falhe remotamente. A selecção efectiva depende do contexto e do estado do transporte; a exportação remota SD da MC210 continua empiricamente confirmada pelo utilizador.

### 2. Obtenção do VOD user ID
- `PlayBackBaseRepository.P3(CameraComponent)` é o método identificado como `getUserID`.
- `I5(CameraComponent)` verifica `!isBatCamera()` e `isSupportPlaybackV6()`. Se esta condição não for satisfeita, o método devolve localmente `VodUserId(1)`; não envia pedido de rede.
- Se o caminho V6 se aplicar, verifica um `AtomicBoolean` de pedido em curso, espera pelo resultado partilhado quando necessário, devolve o valor em cache se `u > 0), ou chama `J2()`.
- `J2()` chama `CameraBaseRepository.R().Ua()`, que usa o transporte `Ja(...)` e operação `hz0/mg`; o resultado é tratado e guardado em `u` por callbacks do repositório.
- O construtor inicializa `u=-1`. Não assumir um VOD user ID constante. A regra de fallback para 1 depende da capability Playback V6 e do tipo de câmara.
- `hz0/wh.Ua()` é apenas wrapper; `hz0/mg` ainda precisa de ser inspeccionada para determinar payload e operação real.

### 3. Semântica da paginação e resultado
- A resposta da pesquisa é `DetectionList`, com `detectionList`, `snapshotEnable` e `toBeContinued`.
- Os elementos `SnapshotPlaybackItem` contêm `startTime`, `endTime`, `type`, `fileId`, `events1`, `srcDeviceId`, `eventsInfo`, `channelId` e `chnEvents`.
- O handler `C4(DetectionList)` copia a lista de detecções e a flag `snapshotEnable) para o estado do repositório. A lógica de paginação/continuação tem de ser preservada; não basta chamar uma única página e assumir lista completa.
- O método `J4` recebe timestamps em milissegundos? O DEX mostra os valores transmitidos sem conversão nessa chamada; outros callsites fazem conversão de segundos para milissegundos em caminhos de calendário. A unidade exacta do contrato de `Y9` deve ser confirmada na implementação/DTO antes de construir requests próprios.

### 4. Implicações arquitecturais
- Ficou provado que a pesquisa de clips não é uma simples consulta AccountV2 nem um endpoint CloudVideo. É uma operação do cliente de câmara (`hz0/wh`) que resolve transporte dinâmico a partir do `TPCameraDeviceContext` e do estado IoT.
- O VOD user ID e a consulta de gravações são duas operações separadas, ambas através do mesmo cliente/transporte de câmara.
- O repositório Playback é reutilizável em princípio, mas a sua construção e a operação dependem de `TPCameraDeviceContext`, `CameraComponent`, client/runtime ID e estado de transporte. Ainda não há prova de um caminho headless autónomo para criar/popular esses elementos no MC210 Alert.
- A auditoria não demonstra que o método J4 seja, por si só, a consulta final usada para preencher a lista UI; a cadeia de resposta e a lógica de paginação têm de ser ligadas aos callsites públicos que alimentam `SnapshotPlaybackItem`.
### Próxima auditoria técnica
1. Extrair a implementação de `qz0/xg` e a operação `Y9`, o handler de resposta e os request/response DTOs.
2. Extrair `hz0/mg` e a cadeia de resposta do `Ua()` para determinar como o VOD user ID é obtido, guardado e renovado.
3. Fechar `Ja()` e os helpers `hb/jb/t9/N9/ja` para distinguir transportes self, parent, local e relay/remote sem pressupor uma rede específica.
4. Identificar a unidade dos timestamps, filtros/tipo, significado do client ID e política de paginação/continuação.
5. Só depois preparar um adaptador headless mínimo sobre o contexto IoT já materializado; não iniciar runtime PoC nem alterar APK antes de fundamentar os campos e a sequência de inicialização.

- Documento-mestre actualizado com esta adenda. Nenhuma alteração à APK nem ao fallback Accessibility 0.11.11.

## Suplemento 13.46.07-A — auditoria expandida da implementação do transporte (24-12-2026)
- Após analisar a Run 51673865317, ampliei o workflow `.github/workflows/mc210-download-gate-context-audit.yml` para extrair explicitamente:
  - `qz0/xg`: implementação concreta do cliente/transporte Playback;
  - `hz0/mg`: operação de obtenção de VOD user ID;
  - `hz0/z1`: operação de pesquisa de snapshots;
  - callsites directos de `qz0/xg` e `hz0/mg` em todos os DEX.
- Alteração do workflow commit `0bb5e4dedc7a9ab7fa0cab1fea69df7dc85aa02b`; content SHA `f5cb840647bd3814e59ed6346b1ce835a6a5ac6c`.- Nova execução automática Run `51675201324`, criada em 24-12-2026 22:05:11Z, estado inicial `queued`; commit head coincide exactamente com o commit acima. Job/artefacto ainda não disponíveis nesta consulta.
- Próximo passo: aguardar a run, verificar job/logs e artefacto, validar SHA-256 e inspeccionar corpos/callsites. Não tratar a run como concluída.
- Nenhuma alteração APK/runtime; fallback Accessibility 0.11.11 intacto.


## Adenda 13.46.08 — resultado da auditoria da implementação Playback (24-12-2026)

### Run 51675201324 — request builder e dispatcher, primeira leitura
- Workflow `.github/workflows/mc210-download-gate-context-audit.yml`, commit de expansão `0bb5e4dedc7a9ab7fa0cab1fea69df7dc85aa02b`.- Run `51675201324`, job `159736937875`: `completed/success`.
- Artefacto `17804712629`, `mc210-download-gate-context-audit`, 530 377 bytes.
- SHA-256 ZIP: `f69a931718070b53db2f95b6c003e92d1e1909197fccb6c5cc75cc7922e4eb46`, coincide com o digest publicado pelo GitHub e verificado localmente.
- Conteúdo: 17 DEX; dump de métodos/callsites; 14 ficheiros; análise estática, sem execução MERCUSYS, pedido cloud/câmara ou teste Pixel.

### Resultado concreto
- `hz0/wh.P7(CameraComponent,int,long,long,int,int,String)` escolhe transporte via `Ja(EnumCameraTransportType)` e aplica `hz0/z1`.
- `hz0/z1.apply()` chama `hz0/wh.W2(...)`, que encaminha os parâmetros para `qz0/xg.Y9(CameraComponent,int,long,long,int,int,String)`.
- `qz0/xg.Y9(...)` chama `qz0/gh.q1(CameraComponent,int,long,long,int,int,String)`, recebe um objecto `Request`, e passa-o a `qz0/xg.td(Request)`. Aplica ainda o operador Rx `s1(1)` e um mapper de resposta `qz0/df`.- Isto identifica o request builder e o dispatcher exactos, mas não revela ainda o conteúdo serializado do pedido nem o transporte físico. `qz0/gh` não foi incluído nesta extracção; `qz0/xg.td(Request)` surge sem bytecode na classe-base.
- A operação VOD user ID é separada: `hz0/mg.apply()` chama `qz0/xg.Tc()`; este cliente constrói outro `Request` através de `qz0/gh` e passa-o ao dispatcher.
- A selecção de transporte `hz0/wh.Ja(...)` foi extraída: BLE explícito, ramo parent transport para subdispositivos e ramo self transport nos restantes casos; helpers `hb/jb/t9/N9/ja` ainda precisam de ser seguidos até à implementação concreta.
- Não se pode concluir que `td` seja HTTP/REST, nem atribuir protocolo, endpoint ou unidade dos timestamps sem analisar o request builder, as implementações de transporte e os DTOs.

### Próxima auditoria lançada
- Novo workflow `.github/workflows/mc210-playback-request-transport-audit.yml`.
- Commit: `a5074d81ef21df1ef0838ec4ceb822764f407378`.
- Objectivo: extrair `qz0/gh`, a classe-base `qz0/xg`, todas as subclasses/implementações que declarem `td(Request)`, e os helpers de selecção `hz0/wh`; identificar o corpo do request, o dispatcher concreto e o transporte.- A nova run é desencadeada pelo commit; consultar estado, job e artefacto antes de interpretar.
- Nenhuma alteração à APK nem ao fallback Accessibility 0.11.11. Não iniciar PoC runtime até fechar o contrato mínimo do request e o contexto de transporte.


### Correcção da Run 51675636749 — falha do script, não da análise DEX
- Run `51675636749`, job `159738401467`: `completed/failure`.
- APKM passou SHA-256 e foram extraídos os 17 DEX sem erro.
- A fase de análise falhou por `NameError: name 'dexp' is not defined`, numa referência errada à variável do loop ao registar o nome do DEX. Não foi uma falha de JADX/Androguard, nem evidência de ausência das classes.
- Corrigido o campo para usar `dexpath.name` no workflow `.github/workflows/mc210-playback-request-transport-audit.yml`.- Commit correctivo: `374746e0fa9b3ebcadf88e33b923833415ed9c11`; a alteração desencadeia nova execução automática.
- Não houve artefacto nesta run; nenhum resultado novo de implementação foi inferido a partir dela.
- APK e fallback Accessibility 0.11.11 permanecem inalterados.

## Adenda 13.46.09 — Run 51675839065: request builder e transportes Playback (24-12-2026)

### Execução e integridade
- Workflow: `.github/workflows/mc210-playback-request-transport-audit.yml`.
- Run `51675839065`, job `159739083203`: `completed/success`; todos os passos, incluindo extracção e upload, concluídos.- Commit analisado: `374746e0fa9b3ebcadf88e33b923833415ed9c11`.
- Artefacto `17805495498`, `mc210-playback-request-transport-audit.zip`, 14 070 bytes.
- SHA-256 do ZIP, verificado localmente e coincidente com o digest GitHub: `0000e8153a8c7dcdbd1241468b76f7f255af614fb72ea31690348bdad874362a`.
- Conteúdo: resumo JSON, inventário de 916 callsites e dump de métodos. 17 DEX; 11 classes seleccionadas.
- Auditoria estática; não executou código MERCUSYS, não enviou pedidos à câmara/cloud, não alterou APK e não testou o Pixel.

### 1. Contrato exacto da pesquisa de clips
- `qz0/gh.q1(CameraComponent,int,long,long,int,int,String)` constrói um `DailyPlaybackUtcFilter`.
- Quando `CameraComponent.isSupportPlaybackV6()==true`, usa o construtor de `DailyPlaybackUtcFilter` com start/end, paginação/filtros e o client ID String.- No ramo sem Playback V6, usa o construtor alternativo, que inclui também o inteiro inicial (tipo/filtro) e não recebe a String adicional.
- O filtro é encapsulado em `Wrapper(Module.PLAYBACK, Section.PLAYBACK_TIME_FILTER_UTC, filter)`.
- O pedido é `Request(Method.SEARCH_VIDEO_WITH_UTC, wrapper)`, passado por `qz0/xg.td(Request)`; a resposta passa pelo mapper `qz0/df`.
- Isto identifica inequivocamente uma operação de **pesquisa/listagem** de gravações. Não é o comando `GetDownloadRequest`, não abre uma sessão de exportação SD e não recebe bytes de vídeo.
- A unidade temporal não ficou provada apenas pelo corpo deste builder: os longs são encaminhados para o DTO sem conversão visível neste método. Não fixar segundos/milisegundos sem analisar o DTO/serialização e os callsites.

### 2. Selecção dinâmica do transporte
- `EnumCameraTransportType` tem quatro valores: `LOCAL`, `REMOTE`, `IOT_REMOTE`, `BLE`.
- `hz0/wh.P7(...)` chama `Ja(null)`; portanto, a escolha concreta é determinada pelo estado do `TPCameraDeviceContext` e dos transportes registados, não por uma URL fixa.- `Ja(type)`:
  - se o tipo explícito for BLE e o transporte BLE estiver disponível, devolve-o;
  - se o contexto representa um canal, segue o transporte do parent/NVR;
  - se o dispositivo é subdispositivo, segue o transporte parent;
  - nos restantes casos, resolve o self transport.
- `hb()` testa `ALCameraDevice.isChannel()`; `jb()` testa `ALCameraDevice.isSubDevice()`.
- `N9()` e `t9()` resolvem transporte do parent; podem usar transporte local do parent ou IoT remote do próprio cliente, dependendo do estado/disponibilidade.
- `ja()` aguarda o estado/ready signal do cliente e aplica timeout de 30 segundos. A resolução não equivale a forçar LAN nem a forçar cloud.
- O selector reconhece ramos LOCAL, REMOTE, IOT_REMOTE e BLE. A auditoria não prova qual deles foi usado na exportação remota já testada pelo utilizador; essa prova empírica continua separada e válida.
### 3. Implementações de dispatcher encontradas
- `com.tplink...transport.iotremote.a.td(Request)` encaminha para `IoTRemoteSession.h(sessionId, Request)`.
- `tz0.a.td(Request)` exige token cloud não vazio e delega em `tz0.f.b(token, Request)`; este é o ramo de transporte REMOTE.
- `BleCameraTransport.td(Request)` coordena o pedido com o subject/estado BLE.
- Os transportes locais `local.f0` e `local.l0` encaminham para métodos de request/response tipados (`mh`/`nh`, resposta `MultipleResponse`); `local.y` implementa uma fila/dispatcher de pedidos POST.
- O dump desta run não inclui os corpos integrais de `IoTRemoteSession.h`, `tz0.f.b`, nem os métodos internos `mh/nh`; por isso, ainda não permite descrever o protocolo físico, a serialização, o endpoint ou a sessão de cada ramo.
- O facto de existir uma classe `REMOTE` com token cloud e outra `IOT_REMOTE` baseada em sessão IoT é uma distinção importante; não as tratar como sinónimos.
### 4. Consequência para o projecto MC210 Alert
- A descoberta de gravações é um pedido de controlo do cliente de câmara, com `CameraComponent`, filtro UTC e paginação; depende de um contexto de câmara real e de transporte escolhido pelo runtime.
- A cadeia de exportação SD anteriormente dissecada continua separada: `GetDownloadParams/GetDownloadRequest → StreamControlRequest/GetDownloadResponse → sessão/socket de transferência → demux TS → MediaMuxer → promoção para DCIM/Halo`.
- Não há base para substituir o motor SD por `SEARCH_VIDEO_WITH_UTC`, nem para chamar directamente `td(Request)` como se fosse download de vídeo.
- A via de integração directa continua a precisar de runtime IoT/TDP, contexto `TPCameraDeviceContext`, `CameraComponent`, client/runtime ID e registos globais correctos. A auditoria actual não os cria nem prova que a MC210 esteja carregada headless no Pixel.
- A exportação remota da MC210 permanece confirmada pelo teste do utilizador; esta auditoria não a contradiz nem impõe a mesma Wi-Fi/LAN.

### Próxima auditoria técnica
1. Extrair integralmente `IoTRemoteSession`, `tz0.f`, `tz0.a` e respectivos construtores/callbacks, para fechar o transporte IOT_REMOTE e REMOTE.2. Extrair `Method`, `Module`, `Section`, `Wrapper`, `DailyPlaybackUtcFilter`, `MultipleResponse` e o mapper `qz0/df`, confirmando valores serializados e unidade temporal.
3. Identificar os métodos concretos `mh/nh` e as camadas inferiores de transporte local, sem extrapolar os seus resultados para a exportação SD.
4. Manter a investigação do motor SD separada e seguir a inicialização headless do contexto/dispositivo até à chamada `Lwn/s.h`.
- Sem alterações à APK/runtime e sem teste Pixel. O fallback Accessibility 0.11.11 permanece intacto.

### Suplemento 13.46.09-A — auditoria expandida de transporte lançada
- O workflow `.github/workflows/mc210-playback-request-transport-audit.yml` foi ampliado para extrair `IoTRemoteSession`, `tz0/a`, `tz0/f`, despachantes locais, `Method/Module/Section/Wrapper`, `DailyPlaybackUtcFilter`, `MultipleResponse` e mapper `qz0/df`.
- Commit da expansão: `1eca2aae818d7c981b6f66bbb8b55aec2bf990fe`; blob SHA do workflow `f6cf89fdd85dddad1d4ebb597fcbc98702bf09d6`.
- Run automática: `51676363714`, run number 3, evento push, head commit `1eca2aae818d7c981b6f66bbb8b55aec2bf990fe`.- Job `159740785283` estava `queued` nas consultas de 24-12-2026 22:13 UTC. Ainda sem steps/logs/artefacto; não assumir execução ou sucesso.
- Próximo passo: consultar o job; em sucesso, descarregar o artefacto `mc210-playback-request-transport-audit`, validar SHA-256 e analisar os corpos integrais de sessão e dispatchers. Se falhar, corrigir o extractor e repetir com novo commit.
- Sem alterações APK/runtime; Accessibility 0.11.11 preservado.

## Adenda 13.46.10 — Run 51676363714: execução completa e transporte IoT/cloud (24-12-2026)

### Execução e integridade
- Workflow `.github/workflows/mc210-playback-request-transport-audit.yml`.
- Run `51676363714`, job `159740785283`: `completed/success`; todos os passos concluídos.- Commit analisado: `1eca2aae818d7c981b6f66bbb8b55aec2bf990fe`.
- Artefacto `17805390573`, `mc210-playback-request-transport-audit`, 105 842 bytes segundo GitHub.
- ZIP descarregado para `/mnt/data/mc210-playback-request-transport-audit.zip`; SHA-256 local `21dcb80306548e98406c357bcd65795906a8c35bede40716e9188c28106a426f`, coincide com digest GitHub.
- ZIP contém `audit-summary.json`, `playback-transport-callsites.json`, `playback-transport-methods.txt`; 17 DEX, 17 classes seleccionadas, 913 callsites; dump 12 592 linhas.
- Auditoria estática; sem execução de código MERCUSYS, pedidos cloud/câmara, alteração APK ou teste Pixel.

### 1. Transporte IOT_REMOTE — mecanismo concreto
- `com.tplink.libtapocameranetwork.transport.iotremote.IoTRemoteSession` estende `qz0/a`.
- Construtor recebe session/device identifier e `TPCameraDeviceContext`; obtém `TCAccountContext` do contexto, resolve `ThingCloudRepository` via contentor `qt/f.a(accountContext, ThingCloudRepository.class)` e guarda `TPCameraDeviceContext.getThingUrl()`.- `IoTRemoteSession.h(sessionId, Request)` cria `ThingServiceParams`, define `serviceId="passthrough"`, cria `PassThroughRequestData(request, null)`, serializa-o com Gson para `inputParams` e chama `ThingCloudRepository.L0(thingUrl, sessionId, params)`.
- A resposta passa por interceptor `IoTRemoteSession$2`, mapper `transport.iotremote.b`, operador de validação `pz0/n.k(Request)` e callback terminal `IoTRemoteSession$a`.
- Isto prova a estrutura do pedido de controlo remoto por Thing service. Não prova endpoint HTTP concreto, payload wire final, latência ou que este transporte tenha sido usado na exportação MC210 já testada.
- Dependências necessárias: contexto de câmara real, TCAccountContext funcional, Thing URL, ThingCloudRepository registado no contentor e identificador de sessão correcto. Token isolado sem contexto não chega para construir esta classe.

### 2. Transporte REMOTE — mecanismo concreto
- `tz0/a` é dispatcher REMOTE e exige token cloud não vazio; caso contrário devolve erro `cloud token is null`.
- `tz0/a.td(Request)` delega em `tz0/f.b(token, Request)`.
- `tz0/f` cria `PassThroughRequestData(request, clientId)`, encapsula em `Request(Method.PASS_THROUGH, data)` e chama `CloudAccessApi.passthrough(token, data)`.
- A cadeia aplica callbacks/interceptors para mapear resposta, validar e propagar resultado.
- REMOTE e IOT_REMOTE são mecanismos distintos: CloudAccessApi com token versus ThingCloudRepository com Thing URL + sessão/TCAccountContext. Não os tratar como sinónimos nem presumir qual é escolhido para MC210.

### 3. Transportes locais
- `transport.local.f0` representa transporte local de câmara; valida camera ID e disponibilidade de parent local transport, invoca `J0(cameraId, Request, ResponseClass)` e trata `MultipleResponse`.
- `transport.local.l0` representa transporte local de canal/NVR; valida channel/device ID, resolve parent local transport e encaminha para `K6(channelIndex, deviceId, Request, ResponseClass)`.
- `transport.local.y` é dispatcher/fila de pedidos POST, com subjects Rx, fila e callbacks de estado. O dump desta run não contém as implementações integrais de `a1`, `z0` nem dos métodos internos de socket/serialização; não afirmar protocolo local completo.
- O selector `hz0/wh.Ja(null)` escolhe dinamicamente entre transportes registados, com regras parent/self e estado ready. Não força uma rede específica.

### 4. Contrato de pesquisa e unidade temporal
- O DTO `DailyPlaybackUtcFilter` expõe `startTime`, `endTime`, `startIndex`, `endIndex`, `channel`, `id`, `playerId`, `childDeviceId`, `childDeviceMac`.
- `qz0/gh.q1` constrói o DTO e `Request(Method.SEARCH_VIDEO_WITH_UTC, Wrapper(Module.PLAYBACK, Section.PLAYBACK_TIME_FILTER_UTC, filter))`.
- Os longs start/end são passados directamente aos construtores; o método não converte unidades. Ainda não inferir segundos ou milissegundos.
- A enumeração `Method` contém `SEARCH_VIDEO_WITH_UTC`; o enum de módulos/secções guarda valores String próprios. O dump não deve ser confundido com confirmação do formato serializado de rede.

### 5. Relação com o motor de exportação SD
- Esta auditoria fecha os dispatchers da operação de pesquisa/listagem e identifica como os pedidos de controlo podem chegar por IoT cloud, CloudAccessApi ou transporte local.
- Não altera a distinção funcional: `SEARCH_VIDEO_WITH_UTC` encontra clips; `GetDownloadRequest/StreamControlRequest` inicia a transferência SD e alimenta a pipeline de demux/MP4 já identificada.
- A descoberta reforça que a integração headless tem de construir/recuperar o contexto real `TPCameraDeviceContext` e respetivos serviços, em vez de instanciar apenas o builder ou injectar um token.
- A exportação remota da MC210 continua confirmada pelo teste do utilizador. A auditoria não impõe mesma Wi-Fi/LAN nem contradiz o teste.
- Sem alterações APK/runtime e sem teste Pixel. Fallback Accessibility 0.11.11 preservado.

### Próxima auditoria
- Expandir os corpos integrais de `ThingCloudRepository.L0`, `CloudAccessApi.passthrough`, interceptors/callbacks e dependências do client local.
- Extrair as classes internas da sessão IoT e a implementação de transporte remoto, com construtores e factories que mostram como a sessão é criada/associada ao dispositivo.
- Em paralelo, continuar a cadeia de inicialização headless: como o contexto da MC210, Thing URL, CameraComponent e registo TDP são materializados antes da pesquisa/exportação.
- Não iniciar PoC Android até estas dependências estarem mapeadas.

## Suplemento 13.46.10-A — auditoria de transporte IoT/cloud expandida lançada
- Workflow `.github/workflows/mc210-playback-request-transport-audit.yml` ampliado para procurar por sufixo de classe `ThingCloudRepository`, `CloudAccessApi`, `PassThroughRequestData`, `ThingServiceParams`, callbacks/interceptors da sessão IoT e REMOTE, e classes de suporte local.
- Commit: `fb496f527bf42ebefd9cdd748807f9be12b8df57`; blob SHA workflow `81ebc7da32885a58f0164f9d33b7fba8c4b5e7ea`.
- Run automática `51676970935`, run number 4, push, criada 24-12-2026 22:17:50Z; estado inicial `queued`.
- Próximo passo: consultar job, validar resultado e artefacto. Se falhar, diagnosticar os logs; não inferir ausência de classes por falha do extractor.

### Suplemento 13.46.10-B — valores wire legíveis do pedido de pesquisa
- A inicialização dos enums no DEX confirma os valores String:
  - `Method.SEARCH_VIDEO_WITH_UTC` → `searchVideoWithUTC`;
  - `Module.PLAYBACK` → `playback`;
  - `Section.PLAYBACK_TIME_FILTER_UTC` → `search_video_with_utc`.
- Assim, o envelope construído pelo método é semanticamente `method=searchVideoWithUTC`, `module=playback`, `section=search_video_with_utc`, com dados `DailyPlaybackUtcFilter`.
- Estes são valores de enum/DTO no cliente; ainda não foi capturada uma mensagem serializada real no transporte nem confirmada a unidade dos timestamps.

### Actualização de estado — Run 51676970935
- Job `159742794479`: `in_progress`.
- Checkout e verificação SHA-256/extracção dos DEX concluídos com sucesso.
- A etapa de análise expandida das classes e dependências estava ainda em execução na última consulta; artefacto ainda não publicado.
- Não existe falha confirmada. Aguardar conclusão antes de avaliar o resultado.

## Adenda 13.46.11 — Run 51676970935: expansão do transporte IoT/cloud (24-12-2026)

### Execução e integridade
- Workflow `.github/workflows/mc210-playback-request-transport-audit.yml`.
- Run `51676970935`, job `159742794479`: `completed/success`; todos os passos concluídos.
- Commit analisado: `fb496f527bf42ebefd9cdd748807f9be12b8df57`.
- Artefacto `17806055488`, `mc210-playback-request-transport-audit.zip`, 109 998 bytes na API; conteúdo ZIP 1 317 143 bytes descomprimido.
- SHA-256 ZIP, verificado localmente e coincidente com GitHub: `0484ee10f9a40c88a8d19b7683b40961b4db9ea079d1a39fed4e4978e860b6aa`.
- 17 DEX; 32 classes; 913 callsites; dump 13 161 linhas.
- Auditoria estática, sem execução do código MERCUSYS, pedidos de rede, alteração APK ou teste Pixel.

### 1. Correcção da interpretação de ThingCloudRepository
- `IoTRemoteSession.h(sessionId, Request)` chama `ThingCloudRepository.L0(thingUrl, sessionId, ThingServiceParams)`.
- O corpo de `ThingCloudRepository.L0` não executa directamente a chamada API: delega em `ThingCloudRepository.K0(thingUrl, sessionId, params)`, aplica tratamento de erro/callback e agenda no scheduler IoT.
- O método `K0` não foi incluído na selecção da auditoria; por isso, ainda não conhecemos a interface Retrofit, endpoint, serialização nem política de retries desta operação.
- O construtor de `ThingCloudRepository` recebe `h90/a` (contexto de conta HTTP), resolve `ThingApi` a partir do cliente Retrofit desse contexto e resolve `MqttRepository`, `IoTJwtManager` e `IoTEdgeRegionTransfer` pelo contentor de DI.
- Isto reforça que a sessão não pode ser criada apenas com token e URL: depende de um `TCAccountContext` funcional, cliente HTTP configurado e serviços do contentor.

### 2. Contrato de dados passthrough
- `ThingServiceParams` tem `serviceId` e `inputParams`.
- Para IoT_REMOTE, `serviceId="passthrough"`; `inputParams` é o JSON produzido de `PassThroughRequestData(Request, null)`.
- `PassThroughRequestData` contém `requestData` e `deviceId`; nesta construção, o segundo argumento é null. A identidade do dispositivo/sessão é fornecida separadamente a `ThingCloudRepository.L0(thingUrl, sessionId, ...)`.
- A resposta é convertida em `MultipleResponse`, validada em relação ao Request original e reduzida para uma lista de respostas. O mapper chama `IoTRemoteSession.a(MultipleResponse)`.
- No ramo REMOTE, `tz0/f.b(token, Request)` constrói `PassThroughRequestData(Request, clientId)`, encapsula em `Request(Method.PASS_THROUGH, data)` e chama `CloudAccessApi.passthrough(token, data)`; os interceptors extraem `PassThroughResponseData.responseData`, validam o pedido e achatam `MultipleResponse.responses`.

### 3. Limitação do dump e próxima pergunta técnica
- `CloudAccessApi` é uma interface Retrofit: os métodos `passthrough`, `passthroughSingle` e `passthroughAbnormalSingle` não têm bytecode de implementação no DEX.
- `ThingApi` também é interface Retrofit. A anotação de método/rota não ficou exposta no dump desta execução.
- A próxima auditoria inclui annotations DEX e o corpo de `ThingCloudRepository.K0`, para descobrir rota/parametrização e a cadeia HTTP real sem adivinhar.
- A implementação local `transport.local.y` é uma fila Rx de POST com sessões seguras e login público; os métodos internos de socket/parser e os callbacks de sessão não foram todos incluídos. Não se pode afirmar protocolo de rede local completo.
- O código local valida estado de sessão e credenciais; não é relevante para o teste de exportação remota já confirmado pelo utilizador, nem contradiz esse teste.

### 4. Estado e preservação
- Sem alterações APK/runtime. Accessibility fallback 0.11.11 preservado.
- A exportação remota da MC210 continua empiricamente confirmada pelo utilizador.
- A operação de pesquisa Playback continua distinta do motor SD de transferência.

## Suplemento 13.46.11-A — auditoria de K0 e annotations lançada
- Workflow `.github/workflows/mc210-playback-request-transport-audit.yml` ampliado para extrair `ThingCloudRepository.K0`, `AbstractIoTCloudRepository`, métodos de `ThingApi` e annotations de métodos DEX.
- Commit: `8100b70ae0762c75f08cb1a57cec3de2f5ab9847`; blob SHA workflow `121ca5fe811d7e296ced8d915399452e3ec7c89c`.
- Run automática `51677463710`, job `159744432616`; status `in_progress` na primeira consulta. Checkout ainda em execução, sem artefacto.
- Próximo passo: aguardar resultado, verificar se o extractor consegue ler annotations; se a API Androguard não as expuser, corrigir o script ou usar decompilação Smali/JADX. Não assumir ausência de rota/endpoints.

## Adenda 13.46.12 — Run 51677463710: ThingCloudRepository.K0 e encaminhamento regional (24-12-2026)

### Execução e integridade
- Workflow `.github/workflows/mc210-playback-request-transport-audit.yml`.
- Run `51677463710`, job `159744432616`: `completed/success`.
- Commit auditado: `8100b70ae0762c75f08cb1a57cec3de2f5ab9847`.
- Artefacto `17804753815`, ZIP SHA-256 `425f8aca306f51b024d8862ef8de750eae8390212407a2ea75b7875aa129651c`, verificado localmente.
- 17 DEX; 32 classes; dump 1 080 664 bytes; análise estática apenas.

### 1. ThingCloudRepository.K0
- `K0(thingUrl, sessionId, ThingServiceParams)` consulta mapa interno `C` por sessionId, recupera `ThingInfo` quando disponível e lê `appServerUrl` e `edgeAppServerUrl`.
- Entrega `IoTJwtManager`, sessionId e ambos os URLs a `IoTEdgeRegionTransfer.t(...)`.
- Depois aplica callbacks internos `ThingCloudRepository$m`, `w3`, `l`, `i` e scheduler. `L0()` é wrapper de K0 com tratamento de erro e scheduler.
- O método não constrói directamente uma chamada Retrofit visível. O próximo alvo é o conteúdo de `IoTEdgeRegionTransfer.t` e o preenchimento do mapa `C` com ThingInfo.

### 2. Contexto de conta e API
- `AbstractIoTCloudRepository(Lh90/a)` recebe contexto de conta HTTP e resolve `WebServiceV2Api` pelo Retrofit do contexto.
- `ThingCloudRepository(Lh90/a)` resolve `ThingApi` e outras APIs pelo cliente Retrofit, e resolve `MqttRepository`, `IoTJwtManager` e `IoTEdgeRegionTransfer` pelo contentor de DI.
- `ThingApi` contém métodos Retrofit `executeThingService`, `executeThingServiceQos0`, `executeThingServiceSync` e `executeThingServiceSyncV2`; os corpos são interfaces sem bytecode.
- A leitura de annotations via API actual do Androguard devolveu AttributeError; isto é limitação do extractor, não ausência de annotations/rotas. O próximo workflow alarga a extracção e inclui a rota regional e o mapa de ThingInfo.
- O artefacto não permite ainda declarar endpoint, headers, JWT exacto, política de fallback ou request HTTP final.

### 3. Estado
- A cadeia IoT_REMOTE passa por contexto HTTP de conta + ThingCloudRepository + ThingInfo + IoTJwtManager + IoTEdgeRegionTransfer. A sessão remota por si só não basta.
- Não se demonstrou ainda que este caminho foi o utilizado nos dois testes reais de exportação MC210; não inferir a partir da existência do código.
- Sem alterações APK/runtime; Accessibility 0.11.11 preservado.

## Suplemento 13.46.12-A — auditoria de encaminhamento regional lançada
- Workflow `.github/workflows/mc210-playback-request-transport-audit.yml` ampliado para extrair `IoTEdgeRegionTransfer`, `IoTJwtManager`, `ThingInfo` e callbacks internos `ThingCloudRepository$m/w3/l/i/h`.
- Commit: `43fbbe962c19b7c0c8bbaefff0ab1e62a99d82d0`; blob SHA workflow `821ef483f28692515342446546c0a2cd5a69bff5`.
- Run automática `51677882139`, job ainda por iniciar na última consulta; estado run `queued`.
- Objectivo: descobrir como `IoTEdgeRegionTransfer.t` selecciona endpoint/região, como obtém/usa JWT e como é preenchido o mapa `ThingInfo`. Não executar pedidos nem alterar APK.

## Adenda 13.46.13 — Run 51677882139: análise do encaminhamento IoT Edge (24-12-2026)

### Execução e integridade
- Workflow `.github/workflows/mc210-playback-request-transport-audit.yml`.
- Run `51677882139`, job `159745817806`: `completed/success`.
- Commit auditado: `43fbbe962c19b7c0c8bbaefff0ab1e62a99d82d0`.
- Artefacto `17806295013`, ZIP SHA-256 `0f43cb57292a81ae77b86ab94235514f7a8566b80505a53630367d15ee5e75c8`, verificado localmente.
- 17 DEX; 32 classes seleccionadas; dump 1 100 091 bytes. Análise estática, sem execução no Pixel ou tráfego.

### 1. Contrato de ThingInfo
- `ThingInfo` inclui `appServerUrl`, `edgeAppServerUrl`, `cloudGatewayUrl`, `cloudGatewayUrlV2`, `region`, `isSameRegion`, `thingName`, `edgeThingName`, `deviceType`, `model`, `deviceModel`, `mac` e metadados de estado.
- O método `ThingCloudRepository.K0(thingUrl, sessionId, params)` procura ThingInfo no mapa interno `C` usando sessionId. Se existir, extrai appServerUrl e edgeAppServerUrl; se não, ambos podem ficar null. Passa os URLs e o `IoTJwtManager` a `IoTEdgeRegionTransfer.t(...)`.
- Ainda não identificada a origem/preenchimento do mapa `C` nem a relação entre sessionId, thingName e ThingInfo. Não presumir que o catálogo AccountV2, por si só, povoe esse mapa.

### 2. IoTEdgeRegionTransfer
- Construtor cria mapas concorrentes e chama rotinas privadas `G()` e `F()`; as chaves de preferência incluem `iot_edge_server_ban_key_` e `device_edge_server_ban_key_`.
- `t(IoTJwtManager, sessionId, appServerUrl, edgeAppServerUrl)` cria um Callable `IoTEdgeRegionTransfer$g3`, transforma o resultado Rx e liga callback `IoTEdgeRegionTransfer$a`. O corpo de `g3` e o callback ainda não estavam no extract.
- `u(IoTCloudException)` formata diagnóstico com HTTP code, error code, edgeAppServerUrl, fromEdgeArea e isEdgeRequest.
- `v(exception)` reconhece uma classe específica de erro Edge HTTP 400/code 12101; `w(exception)` reconhece HTTP 400/code 12204.
- `z(exception)` classifica condições transitórias/baníveis: HTTP 429/code 15429; HTTP 408/code 12202; HTTP 400/code 11000 ou 12201.
- `x(url)` consulta cache de bloqueio temporal do URL; `y(url,device)` exige URL não vazia e verifica os estados de bloqueio de servidor e dispositivo.
- Isto demonstra gestão de edge failover/bloqueios e classificação de erros; não revela ainda qual URL é preferido, como é feito o fallback, como o JWT é obtido/injectado, nem a rota final.

### 3. IoTJwtManager e mapa ThingInfo
- A extracção inicial incluiu apenas getters seleccionados de `IoTJwtManager`; não é suficiente para descrever emissão/refresh/headers JWT.
- O mapa `ThingCloudRepository.C` é criado vazio no construtor. O preenchimento não foi incluído nesta run. A auditoria seguinte passa a extrair todas as classes internas do repository, o Callable/callback do EdgeTransfer e todos os métodos do JwtManager.

### 4. Estado e limites
- A operação IoT_REMOTE não pode ser reduzida a token + URL: depende de ThingInfo e estado regional, IoTJwtManager, contexto HTTP de conta e contentor de DI.
- Não se provou que o teste de exportação remota da MC210 tenha usado IoT_REMOTE; a experiência do utilizador continua a ser a prova empírica da exportação remota.
- Não se concluiu endpoint/headers/payload HTTP, nem que a câmara concreta esteja no mapa ThingInfo.
- APK e fallback Accessibility 0.11.11 intactos.

## Suplemento 13.46.13-A — auditoria aprofundada do edge transfer e ThingInfo population
- Workflow `.github/workflows/mc210-playback-request-transport-audit.yml` ampliado para incluir `IoTEdgeRegionTransfer$g3`, callbacks internos, classes internas de `ThingCloudRepository`, e todos os métodos de `IoTJwtManager`.
- Commit `9eb1bd92befcc7f84a5c42c6b3e577ca0375adfb`; blob SHA workflow `81162ab7cfbe59ef750decea89a2f8c77287c0a2`.
- Run automática `51678289507`, estado `queued` na última consulta.
- Job ainda sem resultado; próxima acção é obter artefacto, validar SHA e determinar Callable/headers/fallback e os writers de ThingCloudRepository.C.


## Adenda 13.46.14 — Run 51678289507: aprofundamento IoT JWT / Edge / ThingInfo (24-12-2026)

### Execução e integridade
- Workflow `.github/workflows/mc210-playback-request-transport-audit.yml`.
- Run `51678289507`, job `159747180655`: `completed/success`; todos os passos concluídos.
- Commit auditado: `9eb1bd92befcc7f84a5c42c6b3e577ca0375adfb`.
- Artefacto `17806640247`, ZIP `mc210-playback-request-transport-audit-51678289507.zip`, 115 917 bytes.
- SHA-256 ZIP, verificado localmente e coincidente com digest GitHub: `294e919d46e0df6cc125f307556400cab685f9d1809cef36e103ccef43fe961e`.
- 17 DEX; 40 classes seleccionadas; 913 callsites; dump 14 046 linhas.
- Auditoria estática; sem execução de código MERCUSYS, pedidos de rede, alterações APK ou teste Pixel.

### 1. IoTJwtManager — cadeia de autenticação IoT
- O construtor recebe `h90/a` (contexto HTTP da conta) e resolve `AuthApi` pelo Retrofit desse contexto.
- `S()` constrói `AppServiceUrlParams` com os IDs de serviço IoT (app server, gateway e security) e chama `WebServiceV2Api.getAppServiceUrl(userId, params)`.
- O resultado é convertido em `ServerInfoResult`; `N()` actualiza no contexto HTTP o appServerUrl e guarda cloudGatewayUrl e securityServerUrl no gestor.
- `E()` chama `AuthApi.appAuth(securityServerUrl, AuthParams)`; AuthParams é construído com três valores obtidos do contexto HTTP `h90/a`. O callback guarda `AuthResult`, calcula a expiração em milissegundos a partir de `expires` e devolve o JWT.
- `G()` devolve o JWT em cache; `H()` verifica se o contexto/resultado está expirado; `D()/R()/T()` compõem a cadeia reactiva de resolução/refresh. Há semáforos separados para serializar operações.
- Isto confirma que o JWT IoT não é o token AccountV2 isolado: requer contexto HTTP da conta, IDs de serviço, resolução de URLs e chamada appAuth. Não reproduzir nem registar os valores sensíveis de AuthParams/JWT.

### 2. ThingCloudRepository.K0 e selecção app/edge
- O construtor cria o mapa `C` como `ConcurrentHashMap` vazio.
- `K0(thingUrl, sessionId, params)` consulta `C.get(sessionId)`; se existir ThingInfo, extrai `appServerUrl` e `edgeAppServerUrl`; caso contrário ambos ficam null. Depois chama `IoTEdgeRegionTransfer.t(jwtManager, sessionId, appServerUrl, edgeAppServerUrl)`.
- O callback `IoTEdgeRegionTransfer$a` recebe a decisão booleana do Callable. No ramo true, se `IoTJwtManager.G()` devolver JWT não vazio, selecciona appServerUrl; caso contrário selecciona edgeAppServerUrl. No ramo false selecciona edgeAppServerUrl.
- O corpo do Callable é instanciado como classe top-level ofuscada `com.tplink.libiotcloud.repository.g3`, e não como `IoTEdgeRegionTransfer$g3`. A auditoria anterior procurava o nome de classe errado; por isso, o Callable não foi extraído. Do mesmo modo, o selector de classes não incluiu os callbacks `ThingCloudRepository$m/l/i/h` apesar de os callsites estarem visíveis.
- Não está ainda identificado qualquer writer do mapa `ThingCloudRepository.C`; o seu estado vazio no construtor não prova que nunca seja preenchido.

### 3. Limites e conclusão
- A cadeia IoT_REMOTE exige contexto de conta HTTP e JWT IoT próprio, ThingInfo indexado por sessionId, URLs regionais e decisão app/edge; não pode ser reconstruída com token AccountV2 + sessionId apenas.
- O artefacto confirma a lógica de selecção do URL, mas não permite ainda determinar a condição produzida pelo Callable `g3`, o writer de `C`, a rota Retrofit final nem a utilização efectiva desta via na exportação MC210.
- A exportação remota da MC210 continua confirmada pelo teste empírico do utilizador; não se presume que o transporte IoT_REMOTE tenha sido o usado nesse teste.
- APK e fallback Accessibility 0.11.11 permanecem intactos.

## Suplemento 13.46.14-A — correcção do selector de classes e nova auditoria lançada
- O workflow foi corrigido para incluir o nome DEX real `Lcom/tplink/libiotcloud/repository/g3;` e seleccionar todas as classes `ThingCloudRepository$*`, incluindo callbacks que podem escrever o mapa `C`.
- Commit: `5ef2b0e8b2d9947b4d23a983d0a527fd414ada01`; blob SHA workflow `664ec687caa31012be4dd36156bfc507c96e9630`.
- A alteração desencadeou nova execução automática na branch do projecto. Run ID/job ainda por consultar.
- Próxima análise: corpo de `g3.call()`, callbacks `ThingCloudRepository$m/l/i/h`, referências de campo a `ThingCloudRepository.C` e anotação Retrofit dos métodos `ThingApi.executeThingService*`.


## Suplemento 13.46.14-B — rastreio de acessos ao mapa ThingInfo lançado
- Foi acrescentado ao workflow um inventário transversal de referências DEX ao campo `ThingCloudRepository.C`, com identificação de classe/método/instrução e inclusão dos métodos que o lêem ou escrevem no dump.
- Commit: `b122932530a1a986b89b282a029953376f11526a`; blob SHA workflow `53dd4abe6386e60dbf6afe0c65764d63a24f0910`.
- Run automática `51679643439`, run number 9, criada em 24-12-2026 22:37:35Z, estado `queued` na última consulta.
- Run anterior `51679579087`, run number 8, job `159751452274`, estado `in_progress` (checkout em execução) na última consulta. Esta run testa a correcção do nome da classe `g3` e selecção de callbacks internos.
- As duas execuções estão serializadas pelo runner. A Run 9 incorpora o inventário de campo `C`; a Run 8 não o contém.
- Próxima acção: aguardar a Run 8, validar artefacto e checksum, depois a Run 9; confirmar se o inventário encontra todos os writers de `C`. Se o método de annotations Retrofit continuar ilegível, extrair Smali/metadata DEX separadamente.


## Adenda 13.46.15 — Runs 51679579087 e 51679643439: encaminhamento IoT e mapa ThingInfo (24-12-2026)

### Execução e integridade
- Run 51679579087: job 159751452274, completed/success; commit auditado 5ef2b0e8b2d9947b4d23a983d0a527fd414ada01; artefacto 17806746737, 122 310 bytes; SHA-256 4c9ef23fbbcc8f4b25cbe84a77b1473214033d58d5179367d48ed5beb8b483bb, validado localmente.
- Run 51679643439: job 159751664855, completed/success; commit auditado b122932530a1a986b89b282a029953376f11526a; artefacto 17805974768, 126 380 bytes; SHA-256 8355087dceb6b15326aed842b59129bda5393ac7133853824279b6cedf51e24c, validado localmente.
- Ambas usam APKM verificado, 17 DEX; 71 classes seleccionadas e 913 callsites. A segunda acrescenta inventário de 26 referências ao campo ThingCloudRepository.C.
- Análise exclusivamente estática; sem execução do código MERCUSYS, tráfego, alterações APK ou teste Pixel.

### 1. Resultado Run 51679579087 — limite da extracção de g3
- Apesar da correcção anterior, o artefacto não contém a classe Lcom/tplink/libiotcloud/repository/g3;. O nome incluído no selector era IoTEdgeRegionTransfer$g3, mas o DEX revela que o Callable é uma classe top-level ofuscada com nome com.tplink.libiotcloud.repository.g3.
- Portanto, o corpo de g3.call() continua por extrair; não inferir a condição exacta de selecção app/edge.
- A cadeia IoTJwtManager foi extraída integralmente. O construtor recebe contexto HTTP de conta h90/a, resolve AuthApi pelo Retrofit. E() constrói AuthParams com três valores de contexto e chama AuthApi.appAuth(securityServerUrl, params); o callback guarda AuthResult, incluindo JWT e expiração. G() devolve JWT em cache. S() resolve URLs através de WebServiceV2Api.getAppServiceUrl(userId, AppServiceUrlParams); o resultado alimenta appServerUrl, cloudGatewayUrl e securityServerUrl. Há semáforos/fluxo reactivo para serializar refresh.
- O JWT IoT é uma credencial distinta do token AccountV2 e não pode ser substituído por ele. Não registar nem reproduzir parâmetros, JWT ou valores de conta.
- IoTEdgeRegionTransfer.t() instancia explicitamente com.tplink.libiotcloud.repository.g3 e liga o callback IoTEdgeRegionTransfer$a.
- O callback seleciona appServerUrl quando o Callable devolve true e existe JWT não vazio; caso contrário usa edgeAppServerUrl. Quando o Callable devolve false, escolhe edgeAppServerUrl. Sem o corpo de g3, não se conhece a condição de retorno.

### 2. Resultado Run 51679643439 — acessos a ThingCloudRepository.C
- O construtor de ThingCloudRepository inicializa C como ConcurrentHashMap vazio.
- K0(thingUrl, sessionId, params) faz C.get(sessionId), lê ThingInfo.appServerUrl e ThingInfo.edgeAppServerUrl se existir e entrega URLs/JWT ao IoTEdgeRegionTransfer.
- O inventário encontrou 26 referências ao campo C. Entre os métodos de ThingCloudRepository surgem <init>, K0, D2, l2, n2, G1, I1, N0, U1, a2, c1 e j3; não surgem writers em classes internas ThingCloudRepository$* no inventário.
- O extract de métodos, contudo, não preservou os corpos de todos os métodos que tocam C. A listagem de referências identifica métodos mas, nesta versão do JSON, não inclui o opcode (iget/iput) nem o fluxo de valores. Não é legítimo classificar a2/c1 como writers ou afirmar que o mapa é preenchido por eles sem essa confirmação.
- Os 26 acessos parecem concentrar-se na própria classe ThingCloudRepository; a hipótese de preenchimento por callback interno externo não foi demonstrada. É necessário extrair todos os métodos do repository, guardar opcode e fluxo de dados e rastrear as origens das listas/ThingInfo.

### 3. Correcção lançada após análise
- O workflow .github/workflows/mc210-playback-request-transport-audit.yml foi novamente ampliado para incluir o nome DEX correcto Lcom/tplink/libiotcloud/repository/g3;, todos os métodos de ThingCloudRepository, todos os métodos de ThingApi e opcode explícito nas referências a ThingCloudRepository.C.
- Commit da correcção: 2ec2ca9702912b928637beced3c26b1036b33433; blob SHA workflow f87a6f7344adcd63f43017eedb3dc3ca2cbd4f6c.
- A run desencadeada por este commit ainda não foi identificada na consulta de runs por commit; verificar listagem global da branch e estado Actions.

### 4. Conclusão e próximo passo
- A cadeia IoT exige contexto HTTP da conta, resolução de endpoints de serviço, JWT IoT, ThingInfo por sessionId e decisão app/edge. A autenticação AccountV2 já validada pelo utilizador não satisfaz isoladamente esse contrato.
- O ponto crítico agora é determinar como ThingCloudRepository obtém ThingInfo e se existe um método de sync/consulta headless que povoe C para a MC210. Em paralelo, extrair g3 para fechar a política app/edge.
- Não iniciar PoC Android/runtime ou APK até identificar a sequência e os campos concretos. Não foi alterada a app; fallback Accessibility 0.11.11 intacto.


### Actualização da Adenda 13.46.15 — Run correctiva identificada
- A listagem global da branch confirmou a execução automática Run 51681416859 (run number 10), criada 24-12-2026 22:50:58Z, head commit 2ec2ca9702912b928637beced3c26b1036b33433; estado in_progress na consulta.
- A execução corresponde ao workflow ampliado para incluir a classe top-level g3, todos os métodos ThingCloudRepository/ThingApi e opcode de acessos ao campo C.
- A análise dos artefactos 51679579087/51679643439 está concluída; a próxima validação é o artefacto da Run 51681416859. Não há ainda resultado novo sobre g3 nem sobre writers do mapa.

## Adenda 13.46.16 — Run 51681416859: origem do ThingInfo e entrada de sincronização (24-12-2026)

### Execução e integridade
- Run 51681416859, job 159757516207: completed/success.
- Commit auditado 2ec2ca9702912b928637beced3c26b1036b33433.
- Artefacto 17807755079, mc210-playback-request-transport-audit, 142 780 bytes.
- SHA-256 ZIP 69afc6a2bcfe8565afb7395e2c1ec9fec061b112147c68f807d5a199079e0613, validado localmente.
- 17 DEX; 71 classes seleccionadas; 913 callsites; inventário de 26 acessos a ThingCloudRepository.C.
- Análise estática; sem execução do código MERCUSYS, tráfego, alterações APK ou teste Pixel.

### 1. Escritores de ThingCloudRepository.C confirmados
- ThingCloudRepository.a2(List<ThingInfo>) percorre a lista, usa ThingInfo.getThingName() como chave, consulta C.get(thingName) e, se não existir, faz C.put(thingName, thingInfo). Actualiza depois LiveData com as chaves.
- ThingCloudRepository.n2(List, List, ThingListPageParams, PageListResult) recebe dados paginados, converte PageListResult.getData() via S1() em ThingDevice, filtra dispositivos com p81/k.f(ThingDevice), e para cada dispositivo elegível escreve simultaneamente r.put(thingName, ThingDevice) e C.put(thingName, ThingInfo). No fim actualiza estado e processa modelos.
- Portanto, C é alimentado pelo fluxo de listagem de Things e pelos respectivos resultados. O mapa é indexado por thingName, não por sessionId; chamadas K0 usam uma chave textual que tem de corresponder a esse nome de Thing.
- a2 apenas insere se a chave ainda não existir; n2 actualiza/insere no processamento paginado.
- ThingCloudRepository.c1(String) é leitor de C; D2 também consulta C para decidir routing/validar presença de URL.
- ThingCloudRepository.K0/N0 usam C para executar serviço passthrough/ThingService e obter app/edge URLs.

### 2. Cadeia de sincronização descoberta
- ThingCloudRepository.R0(ThingListPageParams, String, boolean) chama L1(...), depois aplica o callback paginado a5, mapper de erro b5 e callback terminal c5.
- L1(...) chama AbstractIoTCloudRepository.p() para preparar contexto/credenciais e cria ThingCloudRepository$v.
- ThingCloudRepository$v$a.a(ThingListPageParams) chama ThingApi.getThingList(userId, page, pageSize, filter, flags...).
- ThingCloudRepository.n2(...) é o mapper de páginas chamado pelo callback estático H(...); a cadeia paginada alimenta C.
- Entradas públicas internas encontradas: X0(boolean) constrói ThingListPageParams(page=0,pageSize=100) e chama R0; V0(boolean) constrói pageSize=100 e chama U0; Y0(String) usa pageSize=500 e chama R0. Ainda falta mapear os callers concretos destas entradas e flags/argumentos.
- Isto é uma via oficial potencialmente reutilizável para povoar ThingInfo sem fabricar DTOs; ainda não foi provado que possa ser chamada headless no contexto MERCUSYS/MC210 nem que as permissões e dados retornados incluam a câmara concreta.
- ThingCloudRepository.a2() pode também ser chamada por uma via independente; os callsites exactos serão extraídos na próxima auditoria.

### 3. Correcção lançada para completar a investigação
- A extracção anterior incluiu o invoke de new-instance g3, mas não o corpo da classe top-level ofuscada Lcom/tplink/libiotcloud/repository/g3;, porque o selector só continha IoTEdgeRegionTransfer$g3.
- Workflow .github/workflows/mc210-playback-request-transport-audit.yml corrigido para incluir explicitamente a classe g3, callbacks a5/b5/c5 e callsites de X0, V0, Y0, R0, a2.
- Commit 864d5717620d1a095aa08f2fce1cac99c1b8e5e3; blob SHA workflow 4cfb7ec1f1c4ed794b6d99486c4ea9aec24a674b.
- Nova execução automática a identificar/acompanhar na branch.
- ZIP local /mnt/data/mc210-playback-request-transport-audit.zip; extraído em /mnt/data/mc210_run516814/.

### 4. Próximos passos
1. Obter corpo da classe g3 e determinar decisão exacta appServerUrl/edgeAppServerUrl.
2. Extrair a5/b5/c5 e a chamada concreta de ThingCloudRepository.X0/V0/Y0/R0.
3. Rastrear TPIoTClientManager.e4/d4 e ThingCloudRepository para provar se o refresh de Things inclui MERCUSYS MC210 e se é invocável headless.
4. Confirmar o valor chave esperado em K0 (thingName vs sessionId) através dos callsites, antes de construir a sessão IoT de exportação SD.
5. Só depois fechar sequência de inicialização e considerar PoC isolada; não tocar no fallback 0.11.11 nem alterar APK nesta fase.

- Actualização: a execução automática correspondente à correcção é a Run 51682048942, criada 24-12-2026 22:55:48Z, head commit 864d5717620d1a095aa08f2fce1cac99c1b8e5e3; estado in_progress na última consulta. Acompanhar artefacto antes de concluir sobre g3/callsites.


## Adenda 13.46.17 — Run 51682048942: validação do artefacto e correcção do selector (24-12-2026)

### Execução e integridade
- Run 51682048942, job 159759611518: completed/success; checkout, verificação do APKM, extracção/análise DEX e upload concluídos.
- Commit auditado: 864d5717620d1a095aa08f2fce1cac99c1b8e5e3.
- Artefacto 17806892629, mc210-playback-request-transport-audit, 143 017 bytes.
- SHA-256 ZIP anunciado pelo GitHub e verificado localmente: 528132d975397b4bd4aef8605d5fb024286255831eacbac04991760210ff5707.
- 17 DEX; 71 classes seleccionadas; 920 callsites; 18 065 linhas de dump.
- Análise estática apenas; não executou código MERCUSYS, não fez pedidos cloud, não alterou APK nem testou o Pixel.

### Resultados confirmados
- ThingCloudRepository.X0(false) cria ThingListPageParams(page=0,pageSize=100), obtém o identificador via pd1/a.b() e chama R0(...).
- O callsite externo encontrado para X0 é TPIoTClientManager.N1(). Este é agora o alvo prioritário para verificar se existe uma entrada de sincronização invocável sem UI e que preparação exige.
- ThingCloudRepository.Y0(String) cria página de 500 e chama R0(...); o callsite encontrado é vq1/a$a.f(String), no provider da Application MERCUSYS. É necessário auditar o corpo/callers deste método antes de o classificar como refresh headless.
- ThingCloudRepository.V0(false) chama U0(...); o único callsite directo no inventário é ThingCloudRepository.T0(). Ainda não se conhece o caller de T0.
- ThingCloudRepository.a2(List<ThingInfo>) tem callsite TPIoTClientManager.w4(), já coerente com a restauração do cache local; não é, por si só, a consulta cloud.
- ThingCloudRepository.R0(...) faz paginação assíncrona por L1(...), com callbacks a5/b5/c5; L1 chama AbstractIoTCloudRepository.p() e depois ThingCloudRepository$v, que prepara ThingApi.getThingList(...).
- ThingCloudRepository.n2(...) agrega páginas, converte ThingInfo em ThingDevice, filtra os dispositivos e alimenta os mapas r e C.
- A auditoria confirma que a via de sincronização depende do contexto/credenciais IoT já configurados; não demonstra ainda que a MC210 seja incluída nem que N1/f possam ser chamados headless.

### Limitação detectada no artefacto — selector incompleto
- Apesar de o workflow ter concluído, o dump não contém os corpos de Lcom/tplink/libiotcloud/repository/g3; nem das classes top-level a5/b5/c5.
- A causa foi identificada no próprio selector: g3 tinha sido registada como sufixo IoTEdgeRegionTransfer$g3;, mas o DEX mostra a classe top-level Lcom/tplink/libiotcloud/repository/g3;. As classes a5/b5/c5 também não estavam incluídas no conjunto exacto de targets.
- Portanto, não considerar a auditoria do callable de encaminhamento Edge nem dos callbacks de paginação fechada. A conclusão de sucesso da Run refere-se ao workflow, não à cobertura integral dos alvos.
- Workflow corrigido novamente para incluir descriptors exactos de g3, a5/b5/c5, TPIoTClientManager e vq1/a$a, bem como callsites de N1, w4 e f.
- Esta alteração desencadeia nova run automática; aguardar o artefacto e confirmar no audit-summary.json que as classes esperadas estão efectivamente presentes.

### Próximos passos
1. Ler o corpo de g3 e fechar a selecção entre appServerUrl/edgeAppServerUrl e o uso de IoTJwtManager.
2. Ler a5/b5/c5 para perceber paginação, erro e callback terminal.
3. Auditar TPIoTClientManager.N1() e os seus callers; determinar se chama X0() e em que condições.
4. Auditar vq1/a$a.f(String) e callers, e ThingCloudRepository.T0() para localizar entradas concretas de sincronização.
5. Só depois determinar se a listagem Thing pode ser executada em serviço headless e se inclui a MC210. Não iniciar PoC nem alterar APK antes disso.
- Artefacto local: /mnt/data/mc210-playback-request-transport-audit.zip; extraído em /mnt/data/mc210_run516820/.


### Estado da repetição com selectors exactos — Run 51683356339
- A alteração de selector foi publicada no commit `a6f15d3c60e06a5a2f7473e5e298a39a54ad12f9`.
- Run automática `51683356339`, run number 12, job `159763882556`; estado `queued` na consulta de 24-12-2026 23:06 UTC.
- Esta execução inclui agora os descriptors exactos de `g3`, `a5/b5/c5`, `TPIoTClientManager` e `vq1/a$a`, além dos métodos N1/w4/f.
- Documento actualizado por este registo de estado; aguardar conclusão da Run 51683356339 antes de aceitar os corpos das classes como auditados.

### Run 51683356339 — selectors corrigidos e percurso MERCUSYS de listagem (24-12-2026)
- Run `51683356339`, job `159763882556`: completed/success; commit `a6f15d3c60e06a5a2f7473e5e298a39a54ad12f9`.
- Artefacto `17808465179`, `mc210-playback-request-transport-audit`, 206 667 bytes; SHA-256 ZIP verificado localmente: `590cf9f06050a00a6541114a8235e23bd868a491e2dd540da1c00a2dac46853f`.
- Conteúdo: 17 DEX; 77 classes seleccionadas; 925 callsites; 26 099 linhas de dump; inclui agora `g3`, `a5`, `b5`, `c5` top-level.
- Análise estática; sem execução da app, pedidos cloud ou teste Pixel.

#### Resultados
- `ThingCloudRepository.Y0(String)` cria `ThingListPageParams(page=0,pageSize=500)` e chama `R0(params,string,true)`. O método é exposto por `vq1/a$a.f(String)`, com nome Kotlin `getAllThingListByPageMerDevices`.
- O único caller directo encontrado de `vq1/a$a.f(String)` é `TCDeviceRepository.U(DeviceListPageParams)`. Portanto, o percurso MER-specific é usado pelo repositório de dispositivos cloud; não é uma função autónoma de sincronização SD.- `TPIoTClientManager.N1()` chama `ThingCloudRepository.X0(pd1/a.a)` e agenda no scheduler `lww1/a.c()`. É invocado por dois métodos do próprio manager: `L1()` e `M1()`.
- `TPIoTClientManager.L1()` acrescenta callbacks Rx e telemetria em torno de N1; `M1()` faz outra composição Rx com callbacks distintos. Não foi encontrado caller externo directo de L1/M1 no inventário desta run, pelo que o gatilho inicial continua por descobrir.
- `ThingCloudRepository.X0(Z)` pede página 0, pageSize 100, obtém filtro/string de `pd1/a.b()` e chama `R0(...)`; não é o mesmo que `Y0` MER-specific.
- Callback `a5.apply(PageListResult)` delega no mapper `ThingCloudRepository.J(...)` para acumular/converter páginas. `b5.test(Throwable)` delega em `ThingCloudRepository.e0(Throwable)`; `c5.accept(Throwable)` delega em `D(...)` para tratamento terminal. Os callbacks não introduzem outro mecanismo de sincronização.
- `g3.call()` delega em `IoTEdgeRegionTransfer.q(url,...)`; confirma que a selecção/regra de URL é efectuada numa Callable Rx e não no thread chamador. O corpo de `q` e o callback `IoTEdgeRegionTransfer$a` ainda requerem extracção direccionada.
- `IoTJwtManager.E()` chama `AuthApi.appAuth` com três campos do contexto de conta; `S()` chama `WebServiceV2Api.getAppServiceUrl` com três IDs de serviço IoT. O JWT IoT continua distinto do token AccountV2 e depende de `TCAccountContext` completo.
- O método `ThingCloudRepository.Y0` não prova que a MC210 esteja incluída na resposta, nem que os `ThingInfo` obtidos tenham sido materializados em `ALCameraDevice`, `TPCameraDeviceContext` ou `TPMediaDevice`.

#### Próxima auditoria
- Expandido o workflow para incluir `TCDeviceRepository`, o método `IoTEdgeRegionTransfer.q`, e os métodos/callsites `TPIoTClientManager.L1/M1` e `TCDeviceRepository.U`.- Próxima questão: descobrir quem chama `TCDeviceRepository.U` e `TPIoTClientManager.L1/M1`, confirmar filtros MER e ligação da resposta a `TPIoTClientManager`/Media SDK. Não iniciar PoC até essa cadeia estar demonstrada.
- Artefacto local `/mnt/data/mc210-playback-request-transport-audit.zip`, extraído em `/mnt/data/mc210_run516833/`.


### Estado da auditoria seguinte — Run 51683902054
- Workflow actualizado no commit `a482d05df47d0ec55133c8bf10678cb308f8b3c3`; execução automática `51683902054`, run number 13, job `159765698382`.
- Estado na última consulta: `queued`.
- Alvos adicionais: `TCDeviceRepository.U`, `TPIoTClientManager.L1/M1`, callers, `IoTEdgeRegionTransfer.q` e callbacks Edge.
- Esta execução deve fechar quem inicia a listagem MER-specific e se a listagem genérica tem um gatilho independente. Não executar PoC até à análise.

## Adenda 13.46.19 — Run 51683902054: caller MER-specific e integração do refresh IoT (24-12-2026)

### Execução e integridade
- Run `51683902054`, job `159765698382`: completed/success; todos os passos, incluindo extracção e upload, concluídos.
- Commit auditado: `a482d05df47d0ec55133c8bf10678cb308f8b3c3`.
- Artefacto `17808550878`, `mc210-playback-request-transport-audit`, 213 886 bytes.
- SHA-256 ZIP anunciado pelo GitHub e verificado localmente: `07bb0d588b50165c3c040c18679e66932fc38294b724875c218cb746b4000eac`.
- Extracção: 17 DEX; 78 classes seleccionadas; 931 callsites; 27 132 linhas no dump. Análise estática; sem execução da app, pedidos cloud, alterações APK ou teste Pixel.
### 1. Caller de TCDeviceRepository.U — cadeia MER-specific
- `TCDeviceRepository.T(DeviceListPageParams)` chama directamente `U(DeviceListPageParams)`; U obtém o identificador do utilizador através de `b81/a.f()` e chama `vq1/a$a.f(String)`.
- O método `vq1/a$a.f(String)` é o provider MER-specific previamente identificado como `getAllThingListByPageMerDevices`; este delega na listagem `ThingCloudRepository.Y0(String)`, que pagina ThingInfo com pageSize 500.
- O callsite de U foi assim confirmado. A cadeia é um ramo do repositório cloud genérico de dispositivos, não uma chamada autónoma do motor SD.
- A extracção não identificou neste inventário um caller externo concreto de `TCDeviceRepository.T/O`; o método T é a entrada directa da sequência MER-specific, mas o trigger superior permanece por localizar.

### 2. L1/M1 e sincronização genérica de Thing
- `TPIoTClientManager.N1()` chama `ThingCloudRepository.X0(pd1/a.a)` e agenda a execução no scheduler `lww1/a.c()`.
- `L1()` e `M1()` são duas composições Rx em torno de N1, com callbacks diferentes. Os únicos invokes directos registados no grafo são: wrappers `E0()` e `F0()`, e fluxos internos `e4(...)` e `Z1(...)`. `e4` chama L1 em ambos os ramos; Z1 chama M1.
- `e4(...)` é o caminho de refresh online global: compõe a consulta cloud Thing (L1), o refresh de conectividade Wi-Fi e preparação BLE, e callbacks que reconciliam a lista. `d4(...)` é o caminho offline e combina outras tarefas de estado/conectividade.- `Z1(...)` combina H1 e M1 antes de completar um resultado IoT; não é, isoladamente, a entrada de sincronização cloud de câmaras.
- Esta run não localizou ainda o caller de topo de `e4`/Z1 nem demonstrou que estes fluxos sejam invocados automaticamente em serviço headless. A conclusão anterior de que o refresh oficial é composto por lógica do gestor mantém-se; não há prova de um gatilho autónomo invocável por uma app independente.

### 3. Materialização de dispositivos — confirmação parcial
- O corpo de reconciliação de `TPIoTClientManager` mostra que, ao processar dispositivos cloud, o manager converte `TCDeviceBean` por `L3(TCDeviceBean)`, insere o resultado no mapa interno e chama `T4(BaseALIoTDevice)` para obter/criar o contexto.
- O mesmo fluxo chama `E4()` e `x4()` depois de percorrer a lista. Isto confirma que a materialização em mapa/contexto ocorre na reconciliação oficial, e não na simples resposta REST AccountV2.
- A extracção actual não fecha todos os ramos do mapper nem prova que a resposta MER-specific seja convertida directamente em ALCameraDevice para a MC210; é necessário seguir a callback de `TCDeviceRepository.U` e a reconciliação Thing/TC até à inserção no mapa Media SDK.

### 4. Encaminhamento IoT Edge — lacuna identificada com precisão
- `IoTEdgeRegionTransfer.q(IoTEdgeRegionTransfer,String,String)` é apenas um wrapper que delega em `D(String,String)`; `g3.call()` invoca q como Callable Rx.- O workflow desta run não extraiu o corpo de D: o selector incluía q mas não D. Portanto, ainda não se pode afirmar a regra exacta que escolhe appServerUrl versus edgeAppServerUrl.
- O callback Edge e o JWT IoT continuam a ser necessários para a rota de serviço Thing. O JWT é separado do token AccountV2 e depende de TCAccountContext completo.

### 5. Próxima auditoria
- O workflow `.github/workflows/mc210-playback-request-transport-audit.yml` foi expandido no commit `88f63e18f46fc349525b158246a069601b805176` para incluir D e callbacks do IoTEdgeRegionTransfer, os métodos E0/F0/e4/d4/q1/J3/Z1 do manager e as classes internas de callback do TPIoTClientManager.
- Objectivos: (1) obter o corpo de `IoTEdgeRegionTransfer.D`; (2) mapear callbacks e chamadores de e4/Z1; (3) seguir a reconciliação TCDeviceBean/ThingInfo até ALCameraDevice, TPCameraDeviceContext e provider Media SDK; (4) identificar se existe entrada de refresh executável sem UI e que estado exige.
- A alteração desencadeia uma nova run automática. Não iniciar PoC Android/runtime ou APK até a sequência mínima e os campos obrigatórios estarem demonstrados.
- O fallback Accessibility 0.11.11 mantém-se intacto e comprovado; nenhuma alteração foi feita à app nem ao motor de exportação nesta etapa.


### Correcção de execução da auditoria seguinte — 24-12-2026
- A primeira tentativa de actualizar o selector produziu o commit `88f63e18f46fc349525b158246a069601b805176`, mas a verificação posterior revelou que o conteúdo do workflow permaneceu sem alteração efectiva (content SHA igual ao anterior). Não associar esse commit a uma nova cobertura de auditoria.
- Correcção efectiva aplicada ao workflow no commit `2a43492c14c1a6e160f0f849b81c4d40d462781b`; novo content SHA do workflow `9031dc24b7827573a44f8afec9b1175f1c5eac1c`.
- A alteração acrescenta os métodos `IoTEdgeRegionTransfer.D`, `TPIoTClientManager.E0/F0/e4/d4/q1/J3/Z1` e classes internas de callback do manager ao dump. Aguardar e verificar a nova execução Actions antes de considerar esses alvos auditados.
- A adenda 13.46.19 mantém-se válida quanto às descobertas da Run 51683902054; apenas o commit de expansão subsequente acima substitui o commit inicialmente indicado para a próxima auditoria.

- Execução efectiva criada pelo commit `2a43492c14c1a6e160f0f849b81c4d40d462781b`: Run `51684531740`, run number 14, job `159767753367`; estado `in_progress` na consulta de 24-12-2026. Acompanhar esta run, verificar logs/cobertura do selector e só depois interpretar D/callbacks.


## Adenda 13.46.20 — Run 51684531740: Edge routing e sincronização IoT (24-12-2026)

### Execução e integridade
- Run `51684531740`, job `159767753367`: completed/success; todos os passos concluídos.
- Commit auditado: `2a43492c14c1a6e160f0f849b81c4d40d462781b`.
- Artefacto `17808438203`, `mc210-playback-request-transport-audit`, 230 139 bytes.
- SHA-256 verificado localmente: `54ea1d68c231ad08b4512e3061314b6f7a27c230038352d4bd2b26be662dfa16`.
- Extracção: 17 DEX, 164 classes seleccionadas, 931 callsites; dump de métodos 2 301 916 bytes. Auditoria estática, sem execução no Pixel.

### 1. IoTEdgeRegionTransfer — resultado exacto
- O método `D(String,String)` não escolhe directamente URL; apenas chama `y(String,String)` e devolve o boolean.
- `y(deviceId, edgeServerUrl)` só devolve true se ambas as condições forem satisfeitas: (a) existe registo de ban do servidor IoT global para esse device/servidor, válido por até uma hora (`x(deviceId)` consulta mapa `l`); (b) existe registo de ban do servidor edge para o edgeServerUrl, válido por até uma hora (`C(edgeServerUrl)` consulta mapa `m`).
- O callback `IoTEdgeRegionTransfer$a.a(Boolean)` escolhe o primeiro URL (argumento `b`) apenas quando o resultado é true e `IoTJwtManager.G()` devolve JWT não vazio; em qualquer outro caso escolhe o segundo URL (argumento `c`).
- Assim, a decisão é failover/ban-state + presença de JWT IoT, não uma escolha baseada apenas na região do dispositivo. Os mapas de ban são persistidos por conta em SharedPreferences. Não confundir com o token AccountV2.
- O callable `g3.call()` faz o pedido de decisão/transferência; `t(...) ` encadeia-o com o callback acima. O corpo de `g3.call()` é simples delegação para `q(...)`; a lógica decisiva está no método y e callback.

### 2. Refresh online e callbacks
- `TPIoTClientManager.e4(account, connectivityStatus, options)` é o método de refresh online completo. Compõe o fetch cloud `L1()`, estado Wi-Fi `j4(...)`, preparação BLE `S4(...)` e, no ramo não simplificado, `G1(account)`; depois aplica callbacks `g0/f0/e0/d0` para reconciliar e publicar a lista.
- O callback `e0` recebe a lista de dispositivos e `DeviceListRefreshOptions`, faz reconciliação e notifica o callback de conclusão. A classe interna `g0` e restantes callbacks fazem parte da composição de refresh; o mapa interno é materializado durante esta cadeia, não pela simples chamada REST AccountV2.
- `F4()` percorre valores do mapa `o`; para cada `ALCameraDevice` que não seja dual-lens sub, cria `MediaDevice` via `w1(ALCameraDevice)`. Quando CameraComponent existe, lê `isSupportRemoteRecordDownload()`; se suportado, activa a capacidade remota e agenda o carregamento correspondente. Isto confirma o elo ALCameraDevice → MediaDevice, mas só depois do mapa estar povoado e do CameraComponent estar disponível.
- `TCDeviceRepository.U` e o ramo MER-specific permanecem no repositório de dispositivos cloud; esta auditoria ainda não prova que o resultado específico MER seja a mesma lista entregue ao e4 nem que, isoladamente, construa os contextos do motor SD.

### 3. Conclusão arquitectural
- A cadeia oficial de sincronização que precisamos reproduzir/reutilizar é mais extensa do que AccountV2 login: requer TCAccountContext/cliente IoT, fetch Thing/TC, refresh e reconciliação no TPIoTClientManager, mapa de ALCameraDevice, CameraComponent e provider Media SDK.
- A cadeia é tecnicamente identificável e os métodos centrais estão agora concretos; ainda não foi localizado um gatilho headless público/estável nem provado que o refresh seja executável sem o ciclo de vida/UI oficial. Não iniciar runtime PoC até identificar construtor/contexto de manager, callback de refresh, conta/contexto e registo Media SDK com campos obrigatórios.
- A MC210 concreta tem capability de exportação remota SD confirmada pelo utilizador; a lacuna é a materialização do contexto oficial e execução do motor na nossa app, não a capacidade remota da câmara.

### 4. Próxima auditoria
- Seguir callers directos de `e4`, `Z1`, `L1`, `M1` e `TCDeviceRepository.T/U` até ViewModel/serviço/worker; mapear quem fornece `ConnectivityStatus`, `DeviceListRefreshOptions` e `uw0/a` (conta).
- Extrair corpos completos de callbacks `g0/f0/e0/d0`, o mapper de `TCDeviceBean`/ThingInfo para ALCameraDevice e a criação do CameraComponent; confirmar que o alias MC210 e deviceId são preservados.
- Mapear o construtor de TPIoTClientManager e o DI provider em contexto headless, e verificar se é possível instanciar/obter os mesmos singletons sem executar Activity/UI. Manter a proibição de classloader/inicialização insegura de Application oficial.
- Documento-mestre actualizado; nenhuma alteração à app/APK ou ao fallback Accessibility 0.11.11.


### Próxima auditoria de callers e contexto — 24-12-2026
- Workflow actualizado no commit `eeb56d950869b8eb0e2ce518bc8dd33fe896a0f2`, content SHA `9e405810444df2839818c0bc85cc1fd4f1c025fe`.
- Novos alvos: callsites de `e4`, `Z1`, `T4`, `L3`, `w1`, `F4`, construtor do TPIoTClientManager e entrada `TCDeviceRepository.T); métodos de reconciliação T4/L3/w1/F4 adicionados ao dump.
- A API de Actions ainda não devolveu a nova execução no primeiro polling. Não considerar a auditoria iniciada/concluída até identificar o run ID; verificar novamente na próxima etapa.
- Run automática localizada: `51686212668`, run number 15, commit `eeb56d950869b8eb0e2ce518bc8dd33fe896a0f2`; estado `queued` no último polling. Próxima etapa: aguardar, descarregar artefacto, validar SHA e analisar callers e métodos de materialização.


## Adenda 13.46.21 — Run 51686212668: callers do refresh e reconciliação de câmaras (24-12-2026)

### Execução e integridade
- Run `51686212668`, run number 15, job `159773310347`: completed/success; todos os passos concluídos.
- Commit auditado: `eeb56d950869b8eb0e2ce518bc8dd33fe896a0f2`.
- Artefacto `17809556394`, `mc210-playback-request-transport-audit`; SHA-256 ZIP verificado localmente: `bfb3d3ccde7f7b4f3dc154277f53e84c96e09d697f8e9c45b41b6a38f1b11dab`.
- Conteúdo: 17 DEX, 164 classes seleccionadas, 962 callsites; dump de métodos 2 301 916 bytes. Análise estática; sem execução no Pixel, pedidos cloud ou alteração da APK.

### 1. Chamadores directos de e4 — refresh cloud completo
- O grafo ampliado identificou os chamadores directos de `TPIoTClientManager.e4(account, connectivityStatus, options)`: `HomeMainViewModel$n.e(Long)`, `HomeRoomDeviceViewModel.R2()`, e ViewModels de CameraHub, Relay, Homebase migration/mirror-screen e DeviceShare; também os métodos internos `TPIoTClientManager.X3(...)` e `c4(...)`.
- Os ViewModels externos confirmam que vários caminhos de UI podem iniciar refresh, mas não constituem prova de execução headless.
- `X3(...)` cria explicitamente `DeviceListRefreshOptions` com os tipos `TAPO_CAMERA`, `TAPO_DOORBELL`, `KASA_CAMERA`, `MER_DOORBELL` e `MER_CAMERA`; consoante `c3()`, chama `e4(...)` ou `d4(...)`. A inclusão explícita de `MER_CAMERA` no selector genérico é uma descoberta importante: o refresh oficial foi concebido para abranger câmaras MERCUSYS.
- `c4(...)` é semelhante, mas limita o selector a `TAPO_HUB`; não é o caminho da MC210.
- `e4(...)` chama `L1()` (Thing cloud), consulta conectividade Wi-Fi e preparação BLE, e no ramo não simplificado inclui `G1(account)`; callbacks posteriores reconciliam a lista.

### 2. Reconciliação cloud → ALCameraDevice
- `TPIoTClientManager.L3(TCDeviceBean)` verifica `isCameraObject()` e instancia `ALCameraDevice(TCDeviceBean)` quando verdadeiro; os restantes tipos seguem outros modelos.
- O método de reconciliação `S2(...)` percorre resultados cloud, chama `L3` para os `TCDeviceBean` que não correspondem a entradas existentes e insere os objectos resultantes no mapa interno por deviceIdMD5; associa também ThingDevice/TCDeviceBean a entradas correspondentes. A análise anterior já identificara a associação do contexto via `T4`.
- `F4()` percorre esse mapa, transforma ALCameraDevice em MediaDevice através de `w1()` e só então verifica `CameraComponent.isSupportRemoteRecordDownload()` para activar/carregar capacidade de download remoto.
- Esta sequência demonstra que existe um pipeline oficial coerente para materializar câmaras MERCUSYS, mas não prova que a resposta efectiva da conta contenha a MC210 nem que todos os seus dados/capacidades estejam presentes no refresh específico.

### 3. Limitação actual — gatilho de entrada ainda não fechado
- `X3()` e `c4()` aparecem como chamadas internas de `e4()` nos fluxos auditados, mas o inventário actual não forneceu os respectivos chamadores de topo. O método `x2(account, connectivityStatus)` executa preparação e encadeia `Z1(account)`; `Z1` chama `M1()`, mas a origem de `x2` continua por identificar.
- `E0()` e `F0()` são wrappers sintéticos que chamam `L1()` e `M1()`; não demonstram por si só agendamento no arranque.
- O construtor de `TPIoTClientManager` inicializa mapas e LiveData vazios. A existência do singleton/manager não equivale a refresh cloud nem a mapa de dispositivos povoado.
- Próxima auditoria deve localizar os callers de `x2`, `X3`, `c4`, `E3`, `l4`, `TPIoTClientManager` e do método de reconciliação, incluindo serviços, lifecycle observers, inicializadores e tarefas de arranque; seguir também a proveniência de `uw0/a`, `ConnectivityStatus` e `DeviceListRefreshOptions`.

### 4. Próximo passo técnico
- Expandir o selector para callers de `x2/X3/c4`, lifecycle/startup, provider DI e classes de tarefas/serviços; incluir os corpos completos dos callbacks de `e4` e a cadeia de `TCDeviceRepository.T/U` até à reconciliação.
- Procurar um gatilho oficial que possa ser invocado de um serviço próprio depois de inicializar correctamente o contexto de conta, sem lançar Activities nem carregar a Application MERCUSYS por classloader.
- Manter o motor SD sem execução PoC até termos a sequência mínima, os campos obrigatórios e o caminho de contexto/Media SDK demonstrados.
- Não houve alteração à app/APK nem ao fallback Accessibility 0.11.11.


### Estado da auditoria headless seguinte — 24-12-2026
- O workflow `.github/workflows/mc210-playback-request-transport-audit.yml` foi expandido para mapear os callers de `x2/X3/c4/c3`, o refresh e a reconciliação (`S2/I5/R5/m3/r5/F1/M3/U4`), o provider Media SDK `cb1/v1`, o contexto `l90/d`, `AppContext$CloudEnvironmentInitTask` e executores/registry de startup.
- Corrigida também uma concatenação acidental de duas strings na lista de callsites `TCDeviceRepository.T/U`; a ausência da vírgula teria impedido a extracção separada desses dois callsites. A lista foi agora separada correctamente.
- Primeiro commit de expansão: `dedefbd3e44d7cedf3adb05a0e7d155d4e389a41`; segundo commit para incluir sufixos dos executores/registry: `18a2de39599a0894399dc31505e7d249961889e1`; content SHA final do workflow `43d7492659385ab4a3e65d136f278fb000293f8d`.
- A consulta imediata à API de runs para o primeiro commit não devolveu ainda execuções; a execução efectiva do segundo commit deve ser localizada por polling. Não considerar a nova auditoria iniciada/concluída até confirmar run ID, job, logs e artefacto.
- Próxima acção: localizar a run do commit `18a2de39599a0894399dc31505e7d249961889e1`; validar sintaxe/execução e inspeccionar os novos callsites. Se falhar, corrigir o workflow e repetir com novo commit.

- Polling posterior da lista Actions confirmou duas execuções encadeadas: Run `51687101482` (run number 16), commit `dedefbd3e44d7cedf3adb05a0e7d155d4e389a41`, estava `in_progress`; Run `51687126166` (run number 17), commit `18a2de39599a0894399dc31505e7d249961889e1`, estava `queued`. Ambas pertencem ao workflow expandido; a Run 17 inclui ainda explicitamente os executores/registry de startup. Aguardar e inspeccionar a Run 17 como cobertura final, sem descartar a Run 16 até confirmar o seu resultado.


## Adenda 13.46.22 — Runs 51687101482/51687126166: lifecycle, arranque e refresh headless (24-12-2026)

### Integridade e execução
- Run `51687101482`, job `159776219092`: completed/success; commit `dedefbd3e44d7cedf3adb05a0e7d155d4e389a41`; artefacto `17809033162`; SHA-256 local verificado `187b2159e374b3466a9e3d316a6ff68ec16f3a9a7651100eb7a283583a255fb0`.
- Run `51687126166`, job `159776297687`: completed/success; commit `18a2de39599a0894399dc31505e7d249961889e1`; artefacto `17810025184`; SHA-256 local verificado `055e3f911742575e817c7477de26f6d874b243269958d68c0b08208f4ba13ef3`.
- Ambos analisaram 17 DEX; 167 classes seleccionadas, 997 callsites e 26 acessos ao mapa `ThingCloudRepository.C`; a versão ampliada não alterou a contagem, mas permitiu extrair métodos de contexto/startup que faltavam na selecção anterior. Auditoria estática, sem execução no Pixel.

### 1. Descoberta concreta: lifecycle do TapoAppContext carrega dispositivos já conhecidos no Media SDK
- `Ll90/d.l(Application, TCAccountContext)` (TapoAppContext) constrói e regista cinco tarefas no contentor `gc/f` (`l90/d$e`, `$c`, `$g`, `$f`, `$d`), e depois chama `gc/f.m()` e `gc/f.b()` para executar o ciclo de inicialização.
- O callsite de `TPIoTClientManager.l4()` foi localizado em `l90/d$e$b.reloadDeviceFromMemoryToSDK()`. O corpo de `l4()` percorre exclusivamente os valores do mapa interno `o`, filtra `ALCameraDevice` não-dual-lens-sub, converte cada câmara em `MediaDevice` via `w1()` e chama `MediaDeviceAPI.loadDeviceIntoSDK(list)`.
- Portanto, existe um passo de lifecycle que restaura/carrega no Media SDK câmaras já presentes no mapa; `l4()` não consulta a cloud, não cria dispositivos e não popula o mapa. Não é o refresh cloud headless que procuramos.
- `AppContext$CloudEnvironmentInitTask.run()` configura o ambiente cloud com o `TCAccountContext`, inicializa o provider global `fx0/a.o(...)` e resolve o singleton `TPIoTClientManager`. Isto constrói o contexto e o gestor; não invoca `e4()` nem `x2()` no corpo extraído.

### 2. Gatilhos de refresh cloud encontrados
- O inventário completo de callsites para `TPIoTClientManager.x2(account, connectivityStatus)` encontrou dois chamadores directos: `TPHomeLoadingManager$c.a(Boolean)` e `TPIoTClientManager$j0.a(LoginAndTDPBean)`.
- `x2()` limpa/reinicializa estado temporário, prepara estruturas e encadeia `Z1(account)` com preparação BLE; no grafo já conhecido, `Z1()` chama `M1()`, que dispara `N1()`/fetch cloud. Estes dois callsites são os candidatos mais fortes para refresh automático não limitado aos ViewModels de ecrã, mas é necessário inspeccionar os chamadores de `TPHomeLoadingManager`, a origem do `LoginAndTDPBean` e as condições de execução.
- `TPIoTClientManager.X3()` continua chamado directamente por `CameraPreviewViewModel.f3()`; `c4()` é chamado por `IRRemoteSettingsViewModel.P4()`. O refresh completo `e4()` mantém os sete chamadores externos de funcionalidades/ecrãs anteriormente listados, mais os caminhos internos X3/c4.
- `TPIoTClientManager.l4()` tem também chamadores de recuperação de playback e erros de reprodução, além do lifecycle acima; o seu significado permanece SDK reload de dispositivos já materializados, não sync cloud.

### 3. Serviço AppStartUpTaskExecutor — não confundir com o ciclo TapoAppContext
- `AppStartUpTaskExecutor.j(Context)` agenda o serviço `AppJobIntentService`; `h(Intent)` pede ao `AppStartUpTaskRegistry.b(Context)` uma lista e executa cada tarefa num `ExecutorService`.
- A classe `AppStartUpTaskRegistry.b(Context)` devolve uma classe anónima `AppStartUpTaskRegistry$1`. O selector anterior não incluía a classe anónima nem os callers de `j(Context)`; por isso não é possível concluir ainda quais tarefas são registadas nem se o serviço é agendado no arranque da app.
- O scan alargado seguinte passa a incluir todas as classes `AppStartUpTaskExecutor/*`, `AppStartUpTaskRegistry/*`, `l90/d$*`, `TPHomeLoadingManager*` e os callsites de `AppStartUpTaskExecutor.j`/Registry.b.

### 4. Próxima auditoria
- Workflow actualizado em `.github/workflows/mc210-playback-request-transport-audit.yml` para incluir as classes internas de TapoAppContext, implementação de startup tasks, TPHomeLoadingManager e callsites do executor/registry.
- Commit da expansão: `3f97fa786edd3e0411637016acfdc7babd7d3b74`; workflow content SHA `ea55ddcdaf8802cc81005573010906a7f003bf05`.
- Consulta imediata de runs ainda devolveu lista vazia; aguardar confirmação de nova run pelo commit antes de assumir que o workflow foi executado.
- Próxima questão técnica: saber se `TPHomeLoadingManager$c` é invocado por um serviço/observer de processo e se o caminho `LoginAndTDPBean` é executado em background após login/token persistido. Determinar também se `AppStartUpTaskExecutor.j` é realmente agendado e quais tarefas executa.
- Não iniciar PoC Android, não carregar Application oficial por classloader, não usar `CONTEXT_IGNORE_SECURITY`, e não alterar fallback Accessibility 0.11.11.

- A execução da expansão foi entretanto identificada: Run `51687700730`, run number 18, commit `3f97fa786edd3e0411637016acfdc7babd7d3b74`, job `159778214705`; estava `in_progress` no último polling. A análise inclui agora os callbacks de lifecycle e classes internas do startup executor; ainda sem artefacto/resultados finais.


## Adenda 13.46.23 — Run 51687700730: tarefas reais do arranque e ausência de refresh SD (24-12-2026)

### Integridade e execução
- Run `51687700730`, run number 19, job `159778214705`: completed/success; commit auditado `3f97fa786edd3e0411637016acfdc7babd7d3b74`.
- Artefacto `17809138331`, `mc210-playback-request-transport-audit`; digest GitHub e SHA-256 local verificado: `8563a1f9d4f9699e91d9078f358218894859a3f0d97253d45f82fc24f83d8ef3`.
- ZIP contém `audit-summary.json`, `playback-transport-methods.txt`, `playback-transport-callsites.json` e `thingcloudrepository-C-field-accesses.json`; 17 DEX, 188 classes seleccionadas, 999 callsites e 2 523 899 bytes de métodos. Análise estática, sem execução no Pixel.

### 1. AppStartUpTaskExecutor — conteúdo exacto do registo
- O callsite de `AppStartUpTaskExecutor.j(Context)` foi identificado em `ru/h.l(Application)`; esse método agenda `AppJobIntentService`, cujo `h(Intent)` obtém a lista de `AppStartUpTaskRegistry.b(Context)` e executa as tarefas num `ExecutorService`.
- A classe anónima `AppStartUpTaskRegistry$1` constrói exactamente duas tarefas:
  1. `appstartuptaskexecutor.a(Context)`, cujo `a()` chama `AppStartUpTaskRegistry$1.a(Context)`. Este método obtém `wu/c`, cria `w70/a`, instancia `wu/a` e chama `wu/a.g()`.
  2. `appstartuptaskexecutor.b()`, cujo `a()` chama `AppStartUpTaskRegistry$1.b()`. Este método activa uma funcionalidade de lighting effects através de `lightingeffects.e`, com coroutines e `s(true)`.
- Não há nestas duas tarefas chamadas a `TPIoTClientManager.e4/x2/Z1/M1/N1`, nem criação de lista de câmaras, `ALCameraDevice`, `MediaDevice` ou contexto de playback. Portanto, o serviço de startup existe e é agendado, mas o seu registo concreto não implementa o refresh cloud/Media SDK necessário à exportação SD. Não confundir o nome “startup task” com inicialização completa de câmaras.

### 2. O que continua por fechar
- O callsite directo de `TPIoTClientManager.x2()` continua a ter dois chamadores no inventário: `TPHomeLoadingManager$c.a(Boolean)` e `TPIoTClientManager$j0.a(LoginAndTDPBean)`.
- O caminho de startup task acima não explica quem cria/observa `TPHomeLoadingManager`, nem quando recebe o resultado Boolean que dispara `x2()`. Também não esclarece a origem e o ciclo de vida de `LoginAndTDPBean`.
- O selector desta run não extraiu ainda o grafo completo de referências à classe `TPHomeLoadingManager` nem a implementação/callers de `ru/h`; o método `ru/h.l` só foi visto como callsite do executor. Não inferir que o serviço corre automaticamente em todos os arranques apenas por existir o método de agendamento.
- O caminho cloud→mapa→Media SDK mantém-se tecnicamente identificado, mas o gatilho headless para povoar o mapa e registar o provider continua por demonstrar.

### 3. Próxima etapa
- Expandir a auditoria para todos os callsites de construtor/métodos de `TPHomeLoadingManager`, a classe concreta `ru/h` e os chamadores de `TPIoTClientManager$j0`; seguir também o produtor de `LoginAndTDPBean` e o callback Boolean que chega a `TPHomeLoadingManager$c`.
- Em paralelo, confirmar se `ru/h.l(Application)` é chamado no arranque real da MERCUSYS e sob que condições. O facto de o executor ser chamado por esse método não prova ainda o respectivo caller.
- Nenhuma alteração à APK, ao motor SD ou ao fallback Accessibility 0.11.11. Não usar classloader para carregar a Application oficial nem `CONTEXT_IGNORE_SECURITY`.


### Expansão da auditoria seguinte — Run 51688120593
- Workflow expandido no commit `fa74bc336026392782ede3cf04c370d3820b9558`, content SHA `b0c7e884bfc9c582e93db24bccea1f7bf6f7be7e`.
- Novos alvos: construtor e métodos de coordenação de `TPHomeLoadingManager`, classe `ru/h` (bootstrap/DI), e classes/callbacks `TPIoTClientManager$j0`.
- Run `51688120593`, run number 19, identificada na API Actions com estado `queued`. Aguardar execução e inspeccionar artefacto antes de fechar a origem do gatilho de refresh.
- Documento actualizado após a análise da Run 18; nenhuma alteração à APK nem ao fallback Accessibility.


## Adenda 13.46.24 — Run 51688120593: TPHomeLoadingManager e sequência online (24-12-2026)

### Integridade e execução
- Run `51688120593`, run number 19, job `159779626979`: completed/success; commit auditado `fa74bc336026392782ede3cf04c370d3820b9558`.
- Artefacto `17809788362`, `mc210-playback-request-transport-audit`; SHA-256 local verificado `45b9d63d0a3c84636d130e3367e047bcbfbde9242f2aba8092efdd7baeab8689`.
- Conteúdo: 17 DEX, 189 classes seleccionadas, 1 009 callsites, 26 acessos ao mapa `ThingCloudRepository.C`, 33 066 linhas de métodos. Análise estática; sem execução no Pixel.

### 1. TPHomeLoadingManager — dependências e contexto
- Construtor `TPHomeLoadingManager.<init>(h90/a)` chama o construtor de `AbstractIoTCloudRepository`, obtém do contentor criado a partir do contexto de conta o `TCAccountRepository` e o singleton `TPIoTClientManager`, e observa o LiveData de estado do manager.
- A criação deste objecto pressupõe que o contexto/DI cloud já está configurado. Não foi encontrada, nesta selecção, instanciação directa do manager fora da própria classe; poderá ser obtido por DI/factory/reflection. Não assumir que pode ser instanciado apenas com o token AccountV2.

### 2. Sequência de arranque online
- `TPHomeLoadingManager.K(ConnectivityStatus, TCAccountBean, boolean, uw0/a, Integer)` confirma o estado Wi-Fi; se ligado, regista timestamp, chama `TPIoTClientManager.L2(false)`, chama `TPIoTClientManager.v4(TCAccountBean, boolean)` e, em seguida, executa `E(..., EnumHomeState.ONLINE, ...)`.
- `E(...)` cancela a subscrição anterior e compõe o fluxo: se o estado for ONLINE, cria `TPHomeLoadingManager$c` e avalia o Boolean emitido pelo fluxo anterior. Quando true, o callback chama `TPIoTClientManager.x2(uw0/a, ConnectivityStatus)`; quando false, chama `w2(ConnectivityStatus)`.
- `N(...)` e `Q(...)` só repetem a avaliação do estado/login e chamam `E` quando a flag interna `m` indica login bem-sucedido. `J()` traduz `EnumLoginResult` em ONLINE, LOCAL_OFFLINE ou NO_INTERNET.
- No sucesso do primeiro carregamento, `TPHomeLoadingManager$a.run()` actualiza LiveData e chama `TPIoTClientManager.m1()`. Este é outro passo posterior ao refresh, não o gatilho inicial.
- O caminho confirma que o refresh online é condicionado por conectividade, estado de login e callback Boolean; não é uma simples função que se deva invocar sem os parâmetros/contexto oficiais.

### 3. TPIoTClientManager$j0 / LoginAndTDPBean
- `TPIoTClientManager$j0.a(LoginAndTDPBean)` lê `loginResult`, `TDPIoTDeviceMap` e `BleDiscoverResult`. Só quando o login/TDP está bem-sucedido e a sequência interna permite, emite o mapa TDP e chama `TPIoTClientManager.x2(account, connectivityStatus)`.
- Se o mapa TDP estiver vazio ou o resultado for local/offline, reconcilia listas vazias/estado offline e não equivale a uma sincronização cloud completa.
- O objeto `LoginAndTDPBean` é resultado de uma cadeia de login + TDP/BLE; não é um DTO que possa ser fabricado a partir do token AccountV2. A origem do produtor e o caller de topo continuam por localizar.

### 4. Lacuna exacta e próxima auditoria
- A extracção desta run não encontrou referências externas directas ao construtor ou aos métodos de entrada de `TPHomeLoadingManager`; os callsites encontrados para `K/E/N/Q` são internos à própria classe. Isto aponta para DI/factory, mas não prova qual mecanismo.
- A classe `ru/h` é um bootstrap de dependências que, em `l(Application)`, cria executores/clientes e agenda AppStartUpTaskExecutor; contudo, a origem do seu próprio `l(Application)` não foi ainda encontrada.
- Próxima expansão: incluir todas as instruções que referenciem os descritores `TPHomeLoadingManager`, `TPIoTClientManager$j0`, `ru/h` e o método `ru/h.l(Application)`, e classes de bootstrap/Application/DI. Inspeccionar também as factories de `h90/a` e `AbstractIoTCloudRepository`.
- Nenhuma alteração à APK ou ao fallback Accessibility 0.11.11. Não usar classloader para carregar a Application MERCUSYS nem `CONTEXT_IGNORE_SECURITY`.


### Expansão da auditoria DI/bootstrap — Run 51688595358
- Workflow actualizado no commit `3dcc56103b7f5e8dbecf94dfd8ca16ac01009de6`, content SHA `422a84fd807aba09e6e8781a1b6cdae66111f66b`.
- A recolha passa agora a incluir todas as instruções DEX que referenciem `TPHomeLoadingManager`, `TPIoTClientManager$j0`, `ru/h` e `ru/a`, não apenas invocações de métodos previamente enumerados. Foram acrescentadas as classes de lifecycle/bootstrap `ru/a`, `ru/h$a` e subclasses internas de `ru/h`.
- Run `51688595358`, run number 20, commit acima, identificada na API Actions com estado `queued`. Aguardar resultado/artefacto para localizar DI factories, callsites do bootstrap e o produtor do `LoginAndTDPBean`.
- O documento inclui agora as conclusões integrais da Run 19; nenhuma alteração à APK nem ao fallback Accessibility.


### Falha e correcção da auditoria DI/bootstrap — Run 51688595358
- Run `51688595358`, job `159781201999`, falhou no passo “Extract playback request contracts and transport internals”. Verificação do APKM e extracção dos DEX concluíram com sucesso; a instalação de Androguard também concluiu.
- Causa exacta no log: `SyntaxError: invalid syntax` na linha 104 do script Python inline, devido a uma vírgula duplicada após o literal `Lcom/tplink/libtpnetwork_tapo/IoTNetwork/TPIoTClientManager$j0;` na lista `needles`. O upload do artefacto foi correctamente ignorado porque a extracção não gerou resultados.
- Correcção mínima aplicada: removida apenas a vírgula excedente; sem alterações à lógica de selecção, análise DEX ou ao APKM.
- Workflow corrigido no commit `65cba503381535a31fa3509ae94f04b6255c4dd2`, blob SHA `7e8b0dbbfc299b7841ab117b3a6d52223ad9c223`. O push deste commit desencadeia nova execução; aguardar Run e Job, validar o passo de extracção e descarregar/verificar o artefacto antes de aceitar conclusões.
- Nenhuma alteração à APK nem ao fallback Accessibility 0.11.11.


### Correcção e análise concluída — Run 21 (51688981215)
- A Run 21 repetiu com sucesso a auditoria após a correcção da vírgula duplicada. Job `159782461990`, todos os passos concluídos com sucesso.
- Artefacto `17810635518`, nome `mc210-playback-request-transport-audit`, ZIP SHA-256 `e534c01c176eacb95b08f1f766860ec8d1ffc97105ab46c40e9d52cdc2299f3c`. Conteúdo: 17 DEX, 191 classes seleccionadas, 2 122 referências de chamadas, 26 acessos ao campo `ThingCloudRepository.C`, 33 325 linhas de métodos.
- Descoberta concreta: `vq1/a$a.d()` obtém o `TCAccountContext` através de `fx0/a.h()`, resolve `TPHomeLoadingManager` com `qt/f.a(context, class)`, obtém `TCAccountBean`, estado de conectividade e TDP, e invoca `TPHomeLoadingManager.D(account, tdp, connectivity, true)`. O construtor de `TPHomeLoadingManager` recebe o mesmo `TCAccountContext` e resolve `TCAccountRepository` e `TPIoTClientManager` a partir do contentor oficial.
- `TPHomeLoadingManager.D()` chama `TPIoTClientManager.P4(CLOUD_SUCCESS)`, prepara o estado de carregamento e, através de Rx, prossegue para `K()`. No ramo Wi-Fi, `K()` chama `TPIoTClientManager.v4(account, false)` e depois `E(ONLINE, connectivity)`. Isto é uma cadeia real de refresh e não apenas construção do manager.
- Limitação importante: a outra referência directa encontrada a `TPHomeLoadingManager.D()` é `HomeMainViewModel.s5()`, um caller de UI. A origem/gatilho de `vq1/a$a.d()` ainda não foi resolvida; por isso, ainda não está provado que este caminho possa ser iniciado headless pela MC210 Alert.
- A Run 21 não prova ainda que `v4()` por si só execute a sincronização cloud completa, nem que a MC210 seja convertida e inserida nos mapas/contextos Media SDK em segundo plano.
- Próxima auditoria: seguir `b81/a` (registo de contextos por conta), `vq1/a` (provider MERCUSYS) e `HomeMainViewModel.s5`, incluindo chamadas de interface/reflexão, para descobrir o gatilho de `vq1/a$a.d()` e separar a via de login da via de UI.
- Nenhuma alteração à APK nem ao fallback Accessibility 0.11.11.


### 13.46.22 — Run 22: gatilho do refresh MERCUSYS e limite do ciclo de vida (24-12-2026)

**Execução e integridade**
- Workflow: `.github/workflows/mc210-playback-request-transport-audit.yml`.
- Commit analisado: `28ed09fdd85d3cbb7368dd489a7ff51cba061f0a`.
- Run `51689429961`, job `159783946880`: completed/success.
- Artefacto `17810870173`, `mc210-playback-request-transport-audit`; ZIP SHA-256 `56bc58956a27f0de95d44ab48e57e7a3a1650c0611ff89b62c1a698a9521e01b`. Verificação local do SHA-256 coincidente.
- Extracção: 17 DEX, 194 classes seleccionadas, 2 381 callsites; auditoria estática, sem execução da MERCUSYS nem pedidos cloud.

**Resultado principal — o refresh identificado é condicionado por fluxos de UI/autenticação**
- `vq1/a$a.d()` obtém o contexto corrente via `fx0/a.h()`, resolve `TPHomeLoadingManager` por DI, obtém `TCAccountBean`, TDP e `ConnectivityStatus`, e chama `TPHomeLoadingManager.D(account, tdp, connectivity, true)`.
- O grafo já estabelecido para `TPHomeLoadingManager.D()` segue para o refresh do gestor IoT (incluindo `TPIoTClientManager.v4(account,false)` e o fluxo de conectividade/estado online).
- Os callsites directos de `vq1/a$a.d()` que aparecem no inventário desta execução pertencem a `AuthEntryActivity.Td`, `LoginActivity.ae` e `WelcomeActivity.Ld`. São caminhos de autenticação/entrada na aplicação; não constituem prova de execução periódica, de boot ou de execução desencadeada por uma notificação FCM.
- `HomeMainViewModel.q9()` chama `HomeMainViewModel.s5()`; este é o outro caminho de refresh já identificado e pertence ao ViewModel do ecrã principal. Não é uma via headless independente.
- `Lb81/a.l(provider)` instala o provider MERCUSYS e reconstrói contextos de conta a partir de `SP.L()` (ou cria contextos vazios/default se não existir conta persistida). Esta instalação fornece o contexto de conta/DI; por si só não demonstra que o refresh seja disparado.
- O método `vq1/a$a.d()` não é invocado pelo método de inicialização `vq1/a$a.j(Application, context, class)` nem pelo inicializador de tarefas `TapoAppContext.l(...)` nos corpos extraídos. Não se deve confundir inicialização do runtime/Media SDK com refresh cloud.
- O inventário de callsites é estático e baseado nos invokes encontrados nos DEX incluídos. Não exclui reflexão, JNI, callbacks registados dinamicamente ou chamadas fora da amostra; por isso a conclusão correcta é «nenhum gatilho headless comprovado», não «é impossível existir».

**Decisão técnica**
- Ainda não há fundamento para copiar `vq1/a$a.d()` e chamá-lo directamente numa app independente: depende do contexto oficial, DI, provider, TDP e estado de conectividade; além disso, os chamadores conhecidos são UI/auth.
- A via de integração directa do motor SD continua dependente de criar/reutilizar legitimamente o contexto IoT e materializar a MC210 no registo oficial. Não fabricar `ALCameraDevice`, `TPCameraDeviceContext`, Thing metadata ou capacidades.
- A próxima auditoria vai fechar a relação entre `ApplicationStateReceiverDelegate`, callbacks de processo/activity, `Lru/a`/`Lru/h` e o refresh MERCUSYS, e verificar componentes Android declarados no Manifest que possam executar sem Activity.
- Nenhuma alteração ao código de exportação, nenhuma APK nova e nenhum teste runtime/Pixel nesta etapa. O fallback Accessibility 0.11.11 mantém-se intacto.

**Documento único de retoma**
- Esta adenda integra o presente ficheiro-mestre; não foi criado relatório autónomo.


**Continuação — auditoria de ciclo de vida em preparação**
- Workflow ampliado no commit `2dc7d59b6e58f966fc6a9add3f4caef838e74623` (content SHA `715334ecdce848b44084e2317544175acca1b12e`).
- Inclui `ApplicationStateReceiverDelegate`, callsites de `vq1/a$a.d()`, `TPHomeLoadingManager.D()`, `TPIoTClientManager.v4/x2/Z1` e callbacks `Lru/a`/`Lru/h`.
- Run `51689869535`, run number 23, job `159785393323`: queued na última consulta. Ainda sem resultado/artefacto; aguardar e inspeccionar antes de concluir.
- Documento-mestre actualizado após a análise da Run 22; a próxima adenda deve registar o resultado da Run 23 e manter separada a evidência estática de qualquer validação runtime.


### 13.46.23 — Run 23: lifecycle receiver, callbacks foreground/background (24-12-2026)

**Execução e integridade**
- Workflow commit `2dc7d59b6e58f966fc6a9add3f4caef838e74623`; Run `51689869535`, run number 23; job `159785393323`: success.
- Artefacto `17810267474`, ZIP `mc210-run23-audit.zip`, SHA-256 `4a145114b83e58ff87e53743b491085f947ccb76127521a53689401362bbf33c`; checksum local coincide.
- 17 DEX, 195 classes seleccionadas, 2 529 callsites, 2 812 419 bytes no dump de métodos. Análise estática.

**Resultados**
- `AppContext.l()` regista `ApplicationStateReceiverDelegate` com `ApplicationStateReceiver.n(...)`; `onTerminate()` remove o registo.
- `ApplicationStateReceiverDelegate` implementa callbacks da arquitectura de ciclo de vida; `onApplicationBackground()` apenas encaminha o callback para `mAutoConnectObserver` e `mMeshNetworkConnectionObserver`.
- `onApplicationForeground(Activity)` consulta `TCProtocolRepository.x()`, agenda no scheduler Rx e encaminha para os mesmos observadores. Não chama `TPHomeLoadingManager.D()`, `TPIoTClientManager.v4()`, `x2()`, `Z1()` ou `ThingCloudRepository` de forma directa.
- `onActivityCreated()` obtém `MeshNetworkManager.P1()`; se a Activity for `MainActivity`, e a aplicação estiver foreground, regista o observador de auto-connect; encaminha também callbacks de Activity aos observadores. Não inicia por si só refresh IoT.
- `ApplicationStateReceiverDelegate$1/$2` e o núcleo `ApplicationStateReceiver` ainda não foram extraídos nesta Run; por isso a semântica exacta dos broadcasts/receivers subjacentes não fica fechada.
- `TPHomeLoadingManager.D()` mantém apenas os dois callsites já conhecidos: `HomeMainViewModel.s5()` e `vq1/a$a.d()`. Os chamadores de `vq1/a$a.d()` continuam nos fluxos AuthEntry/Login/Startup/Welcome; não há prova de um gatilho FCM/headless.
- Os callbacks foreground/background conhecidos são de ciclo de vida/auto-connect/mesh, não demonstram uma sincronização cloud de câmaras em background.

**Conclusão limitada**
- Não foi identificado um caminho de lifecycle que dispare o refresh de câmaras sem Activity.
- Isto não prova impossibilidade absoluta: receiver base, manifest, reflection, JNI ou chamadas indirectas ainda não foram completamente auditados.
- A próxima etapa adiciona classes internas de `ApplicationStateReceiverDelegate`, `ApplicationStateReceiver`, `AppContext`, observadores `t/y0` e extracção de componentes/intent-filters do AndroidManifest.

**Artefacto local**
- Descompactado em `/mnt/data/mc210_run23/`; conteúdo auditável: `audit-summary.json`, `playback-transport-callsites.json`, `playback-transport-methods.txt`, `thingcloudrepository-C-field-accesses.json`.

### 13.46.24 — Auditoria de Manifest e classes internas: execução pendente
- Workflow expandido no commit `45f867f64270d7ca9cf2061db331ea870596b2bb`, com classes do lifecycle receiver e observadores.
- Parser do AndroidManifest corrigido no commit `1d72d4bd711cb6628e4dab255cab501fd2f45a1c` para extrair componentes, atributo `exported`, permissões e intent-filters.
- Run `51690268954`, run number 24, job `159786737335`, iniciou com o commit `45f867f64270d7ca9cf2061db331ea870596b2bb`; ainda em execução na última consulta. Esta execução antecede a correcção do parser, pelo que o seu resultado de Manifest não deve ser aceite até se confirmar a versão de workflow executada.
- Aguardar Run correspondente ao commit `1d72d4bd711cb6628e4dab255cab501fd2f45a1c` e validar sucesso/artefacto antes de aceitar o relatório do Manifest.


**Actualização do estado das execuções de lifecycle**
- Run 24: `51690268954`, job `159786737335`, commit `45f867f64270d7ca9cf2061db331ea870596b2bb`; DEX extraction concluída, script de auditoria ainda `in_progress`. Este commit tem o parser Manifest anterior à correcção.
- Run 25: `51690282513`, job `159786780506`, commit `1d72d4bd711cb6628e4dab255cab501fd2f45a1c`; execução `in_progress`, inclui parser corrigido do Manifest.
- Run 26: `51690355216`, job `159787022535`, commit `8e9eb93c8f95d5575f6a1b7800a67f8c1d1c8824`; `in_progress) na última consulta; além do Manifest, selecciona explicitamente os corpos das classes internas `ApplicationStateReceiverDelegate$*` e `ApplicationStateReceiver$*`.
- Run 26 é a execução mais completa e deve ser usada como referência final; Runs 24/25 são intermédias e podem ser ignoradas se Run 26 concluir com sucesso.


### 13.46.25 — Runs 24–26: falha intermédia e auditoria Manifest concluída (25-12-2026)

**Execuções e integridade**
- Run 24: `51690268954`, job `159786737335`, commit `45f867f64270d7ca9cf2061db331ea870596b2bb`: failure no passo de auditoria.
- Causa exacta no log: `ModuleNotFoundError: No module named 'androguard.core.bytecodes'` (linha 182 do script). O commit antecede a correcção do import do parser Manifest; não é falha na extracção DEX/APKM.
- Correcção já aplicada no workflow no commit `1d72d4bd711cb6628e4dab255cab501fd2f45a1c`, substituindo o caminho de import por `from androguard.core.apk import APK`.
- Run 25: `51690282513`, job `159786780506`, commit `1d72d4bd711cb6628e4dab255cab501fd2f45a1c`: success; parser Manifest corrigido, mas sem selecção completa das classes internas.
- Run 26: `51690355216`, job `159787022535`, commit `8e9eb93c8f95d5575f6a1b7800a67f8c1d1c8824`: success; inclui parser corrigido e classes internas `ApplicationStateReceiverDelegate$*` e `ApplicationStateReceiver$*`.
- Artefacto Run 26: `17811205681`, `mc210-playback-request-transport-audit`; ZIP SHA-256 `d8123e3a1fd8d6a99ae81f358e4048ade950cc50a8766518f97defedf6d6d6ae` (verificado localmente). Extraído em `/mnt/data/mc210_run26/`.
- 17 DEX, 208 classes seleccionadas. A falha da Run 24 está efectivamente ultrapassada pelas Runs 25/26; não repetir o mesmo commit obsoleto.

**Manifest — componentes headless relevantes**
- Manifest confirmado para pacote `com.mercusys.halo`; permissões incluem `RECEIVE_BOOT_COMPLETED`, `INTERNET`, `WAKE_LOCK`, `FOREGROUND_SERVICE` e `FOREGROUND_SERVICE_DATA_SYNC`.
- Serviços Firebase declarados: `com.tplink.apps.network.notification.AppFirebaseMessagingService` (intent `com.google.firebase.MESSAGING_EVENT`) e `com.tplink.iot.firebase.TapoFirebaseMessagingService` (mesmo intent). Ambos `exported=false`.
- Receiver de boot: `com.tplink.iot.smartaction2.terminal.TPBootCompletedReceiver` com `android.intent.action.BOOT_COMPLETED`; pertence ao subsistema smart-action/geofencing e ainda não há prova de que inicie refresh de câmaras.
- `AppStartUpTaskExecutor` e serviços PostLogin/PostLogout também constam do Manifest, mas a auditoria anterior da registry encontrou apenas tarefas de componentes/lighting; não assumir que façam sync de câmaras.
- `ApplicationStateReceiver` é um receiver interno de callbacks de Activity/processo registado por `AppContext`; não é um componente declarado no Manifest. Os métodos extraídos mostram callbacks lifecycle e não revelam, por si, refresh IoT headless.

**Conclusão e próxima investigação**
- A Run 26 fecha a extracção correcta do Manifest, mas não extraiu ainda os corpos das classes Firebase nem do receiver de boot. Estes são agora os candidatos concretos a investigar: `AppFirebaseMessagingService`, `TapoFirebaseMessagingService`, `TPBootCompletedReceiver` e os respectivos callsites para `TPIoTClientManager`, `TPHomeLoadingManager`, `ThingCloudRepository` e inicialização de contexto.
- Próxima execução deve seleccionar os três componentes e superclasses/callbacks, rastrear `onMessageReceived`, `onNewToken`, `onReceive`, tarefas WorkManager/JobIntentService e os caminhos de dispatch. Não concluir que o serviço FCM chama o refresh antes de verificar o corpo e os callsites.
- Nenhuma alteração à APK nem ao fallback Accessibility 0.11.11; não foi feito teste runtime/Pixel nesta etapa.


**Continuação — auditoria dirigida aos componentes headless do Manifest**
- Workflow ampliado no commit `56398054dc8a2f7c4a778b1e4242b2481fad3b3b` (content SHA `3052e5317251a8d51c84797d84e71f1babbca2c7`) para extrair todos os métodos de `AppFirebaseMessagingService`, `TapoFirebaseMessagingService`, `TPBootCompletedReceiver` e `PostLoginTasksService`.
- Objectivo: confirmar se FCM/boot/post-login reconstrói contexto IoT e dispara refresh cloud sem Activity, ou se apenas apresenta notificações/agenda tarefas não relacionadas.
- Aguardar Run gerada por este commit; não iniciar PoC até existir uma cadeia concreta de inicialização + registo da MC210 + contexto de download.

### 13.46.26 — Run 27: FCM/boot/post-login entrypoints (25-12-2026)

**Execução e integridade**
- Workflow commit 56398054dc8a2f7c4a778b1e4242b2481fad3b3b; Run 51691277790, job 159790041298: success.
- Artefacto 17811181363; ZIP SHA-256 466258a1aec9b784d912e3fa1cf938ef2d39bce3a1e8bae95b29007775a9c8bd, verificado localmente.
- 17 DEX, 212 classes seleccionadas, 2 885 callsites; dump 40 787 linhas. Análise estática.

**Resultados**
- Manifest confirma AppFirebaseMessagingService como serviço Firebase declarado e TapoFirebaseMessagingService não é Android Service: é helper (superclasse java.lang.Object) chamado pela lógica de notificações.
- AppFirebaseMessagingService.onMessageReceived(RemoteMessage) regista From/Data, consulta flags de estado foreground/background e percorre um Set de handlers injectados; cada handler recebe Context, RemoteMessage, flags de foreground/background e notification manager. O método não chama directamente TPHomeLoadingManager.D(), TPIoTClientManager.e4/x2/Z1, nem ThingCloudRepository.
- AppFirebaseMessagingService.onNewToken() regista o novo token FCM e continua por investigar o callback de persistência/associação; token FCM não deve ser confundido com credencial AccountV2 ou JWT IoT.- TapoFirebaseMessagingService contém lógica auxiliar de mensagens/campainha e pode preparar chamadas/actividades de incoming call; o método l(CloudMessageBean) extrai device ID, calcula MD5 e prepara fluxo de chamada/notification. Não é, por si, o serviço FCM nem foi encontrado como iniciador do refresh de câmaras.
- TPBootCompletedReceiver.onReceive() trata apenas BOOT_COMPLETED: obtém o TCAccountBean do contexto existente, valida cloud username, resolve smartaction2.terminal.a, lê shortcut_list_cache_key e chama N(list,true) para registo/actualização de SmartInfo/geofence. Não chama o refresh da lista de câmaras nem constrói um contexto de conta novo.
- PostLoginTasksService.h(Intent) obtém ExecutorService do contentor ru/h, obtém lista de tarefas de PostLoginTasksRegistry.Companion.d(context) e submete-as. O conteúdo concreto da registry ainda não foi analisado nesta execução.
- A pesquisa de callsites directos não mostra o serviço FCM a chamar os métodos de refresh IoT; contudo, a lista injectada de handlers ainda não foi resolvida. Não concluir ausência de caminho indirecto até auditar implementações de Lfh/c; e a registry post-login.

**Próxima execução**
- Workflow ampliado no commit a41a9dc4c7b951b087d148091711e245e3c0b227 (content SHA a326698d602d3ed5e49832a656fab268c147c524) para incluir todos os handlers do pacote com.tplink.apps.network.notification, classes Lfh/*, implementações da interface Lfh/c;, PostLoginTasksRegistry e dependências do receiver de boot.
- Objectivo: identificar handlers que recebem FCM de motion/person e verificar se algum aciona refresh, playback, registo de câmara ou sincronização headless; mapear tarefas post-login sem presumir que sejam relevantes.
- Nenhuma alteração à APK nem ao fallback Accessibility 0.11.11; sem teste runtime/Pixel.

**Estado da Run 28**
- A expansão gerou Run 28: 51694997162, commit a41a9dc4c7b951b087d148091711e245e3c0b227; estado queued na última consulta.
- A Run 28 é a referência para fechar os handlers FCM e a registry post-login; aguardar conclusão e inspeccionar artefacto antes de conclusões sobre processamento de notificações de movimento/pessoa.



### 13.46.27 — Run 28: FCM handler base class e post-login task registry (25-12-2026)

**Execução e integridade**
- Run 28: `51694997162`, job `159802376623`, commit `a41a9dc4c7b951b087d148091711e245e3c0b227`; conclusão `success`.
- Artefacto `17812248118`, ZIP SHA-256 `8d873b4d9dc682348d4f57e8f4e4255fcde5b36a4e9ecdd54ece9852908f4222`, verificado localmente em `/mnt/data/mc210-run28-audit.zip`.- 17 DEX, 346 classes seleccionadas, 2 885 callsites e 3 782 415 bytes de dump de métodos.

**FCM — correcção importante do selector**
- `AppFirebaseMessagingService.onMessageReceived()` percorre o Set injectado de `Lfh/c` e chama `Lfh/c.h(Context, RemoteMessage, online, foreground, notificationManager)`.
- `Lfh/c` não é uma interface: é uma classe-base de handlers, com fluxo comum `h()` que desserializa `CloudMessageBean`, verifica `messageType` contra a lista `f()`, executa hook `a()`, avalia `g()`, resolve canal `c()`, Intent `d()` e ID `e()`, e publica notificação.
- Os hooks de parsing/dispatch aparecem sem corpo no DEX para esta classe-base; os handlers concretos devem ser localizados por herança (`get_superclassname() == Lfh/c;`), não por `get_interfaces()`. A tentativa de Run 28 seleccionou a classe-base mas não os subclasses. **Não está fechado o mapeamento de handlers FCM nem se o handler de movimento/pessoa faz qualquer refresh IoT.**
- A Run 28, portanto, não prova nem exclui um caminho FCM indirecto para sincronização headless.

**Pós-login**
- `PostLoginTasksRegistry$Companion.d(Context)` cria uma lista com duas tarefas Runnable: classes `postlogin/a` e `postlogin/b`. A execução Run 28 não tinha incluído essas classes, pelo que o conteúdo das tarefas ainda não está determinado.
- `PostLoginTasksRegistry$Companion.f(Context)` chama `HelloIOTCloudService.b(context, false)`. A semântica deste método e o caller de `f()` ainda precisam de ser extraídos; não assumir que inicializa o contexto de câmaras nem que é irrelevante.- O método `e()` da Companion obtém um interactor de lighting effects e executa uma coroutine de sincronização; este ramo é de efeitos de iluminação, não prova sync de câmaras.
- `PostLoginTasksService` executa a lista de Runnables em ExecutorService. A registry concreta e os serviços auxiliares devem ser separados por função.

**Correcção de auditoria e execuções seguintes**
- Primeiro commit de extensão pós-Run28: `dbc482a43ca1f016298b31e35b5fda447c83ddfc` (Run 29 `51695504725`, job `159804069877`); acrescentou a classe HelloIOTCloudService, mas a revisão revelou que as condições de selecção dos subclasses ainda não tinham sido alteradas. Não usar Run 29 como auditoria completa.
- Correcção do selector no commit `0244e47bf6e02c78472227de2191f1afe4aa06d1`, workflow content SHA `5c38908db12ce93be1c31fb9e905e7b364642a2b`: selecciona classes cujo superclass é `Lfh/c;`, inclui todos os tipos em `postlogin/` e amplia os callsites para handlers e `HelloIOTCloudService`.
- Run 30 `51695537515`, run number 30, associada ao commit `0244e47bf6e02c78472227de2191f1afe4aa06d1`; estado queued na última consulta. Esta é a execução válida para resolver os subclasses e tarefas pós-login.
- Sem alterações à APK ou ao fallback Accessibility 0.11.11; análise estática apenas, sem teste runtime/Pixel.

**Próximos passos**
1. Aguardar e analisar Run 30; confirmar classes concretas que estendem `Lfh/c` e respectivos métodos `a`–`h`, bem como os módulos Hilt/Dagger que as injectam no Set do serviço FCM.2. Extrair classes `postlogin/a`, `postlogin/b`, `HelloIOTCloudService` e callsites de `PostLoginTasksRegistry$Companion.f(Context)`.
3. Só depois concluir se há uma rota FCM ou pós-login que inicialize a lista/contexto de câmaras sem Activity. Não iniciar PoC até a cadeia de inicialização e os inputs obrigatórios estarem identificados.


**Actualização do estado das Runs 29/30**
- Run 29 `51695504725`, job `159804069877`: checkout e verificação do APKM concluídos; passo de extracção/análise DEX ainda `in_progress`. A execução usa o commit intermédio `dbc482a...` e não contém a correcção completa do selector.
- Run 30 `51695537515`, job `159804180317`: checkout e verificação do APKM concluídos; passo de extracção/análise DEX em `in_progress`. Esta é a execução que contém o selector corrigido no commit `0244e47...`.
- Não há ainda artefacto nem conclusão para Run 30; não declarar o resultado dos subclasses ou das tarefas post-login até o artefacto ser descarregado e inspeccionado.


### 13.46.28 — Run 30: resultado do selector FCM e da registry pós-login (25-12-2026)
**Execução e integridade**
- Run 30 `51695537515`, job `159804180317`, commit `0244e47bf6e02c78472227de2191f1afe4aa06d1`; conclusão `success`.
- Artefacto `17812727525`; SHA-256 `75d2b2674fca81f5867a6e8116eeaf7a0b8a3704c440d577ff3aec70fa6c3a7a`, verificado localmente em `/mnt/data/mc210-run30-audit.zip`.
- 17 DEX, 347 classes seleccionadas, 2 898 callsites e 49 657 linhas de métodos.

**FCM — resultado concreto**
- O selector corrigido ainda não incluiu automaticamente os subclasses de `Lfh/c` no dump de métodos, apesar de as referências de construtor surgirem nos callsites. Foram encontrados `Lgm1/a` e `Lgm1/e` através dessas referências.
- `Lgm1/a` confirma `SUPER Lfh/c;`. O método `b(RemoteMessage)` lê os campos FCM `msgId`, `msgType`, `time`, `content`, `title`, `networkname`, `deviceId` para criar `CloudMessageBean`.
- `Lgm1/a.a(CloudMessageBean, online, foreground)` só entra quando o estado `online` é verdadeiro; obtém `MeshNetworkManager.P1()` e, se existir contexto de mesh, chama `MeshMessageRepository.G(true)`. Isto é actualização de mensagens Mesh, não sincronização da lista de câmaras nem exportação SD.
- `Lgm1/a.d(...)` constrói Intent para `MessageCenterCombineActivity` quando online/contexto Mesh disponível; caso contrário abre WelcomeActivity.- `Lgm1/e` é outro handler referenciado por chamada de método herdado `e(CloudMessageBean)`, mas a sua classe e restante implementação não foram extraídas. Não inferir que seja handler de eventos de câmara.
- `AppFirebaseMessagingService` continua a fazer dispatch genérico por Set injectado; não há prova de que o FCM de movimento/pessoa actualize o mapa de câmaras em background.

**Pós-login — novos alvos concretos**
- `PostLoginTasksRegistry$Companion.d(Context)` instancia exactamente duas tarefas Runnable:
  - `com.tplink.hellotp.features.accountmanagement.login.postlogin.a`
  - `com.tplink.hellotp.features.accountmanagement.login.postlogin.b`
- Estas duas classes não foram incluídas no dump Run30: o filtro de métodos seleccionava o pacote, mas a fase de selecção de classes não lhes atribuía label. Corrigido no workflow seguinte.
- `PostLoginTasksRegistry$Companion.f(Context)` chama `com.tplink.hellotp.service.HelloIOTCloudService.b(context, false)`. A classe de serviço é `com.tplink.hellotp.service.HelloIOTCloudService` (não está no pacote `features.accountmanagement.login.postlogin`); o alvo anterior tinha o package errado.
- `PostLoginTasksRegistry$Companion.a(Context)` chama `f(Context)`; caller externo e condições de execução ainda por identificar.
- `PostLoginTasksRegistry$Companion.e()` é o ramo de sincronização de lighting effects, não evidência de sync de câmaras.

**Correcção de selecção e runs seguintes**
- Run 31 `51696051290`, commit `0a3f9052525cce3cd8c2ba9e01c0b0f51b005969`: workflow corrige os alvos para `HelloIOTCloudService` e declara `Lgm1/a` e `Lgm1/e`; execução estava em curso na última consulta. Este commit ainda não corrige o label genérico para as classes `postlogin/a` e `postlogin/b`.
- Run 32 `51696078931`, commit `afecda91bd73a434f4bd2edf0f28d037b88b8612`: acrescenta labels genéricos para todas as classes do pacote `postlogin/` e para `Lgm1/`; estado queued na última consulta. É a execução válida para extrair tarefas a/b, serviço IoT e ambos os handlers FCM.
- A próxima expansão deverá incluir callsites de `PostLoginTasksRegistry$Companion.a/f`, `HelloIOTCloudService.b`, construtores e implementações Hilt/Dagger que povoam o Set de `Lfh/c`.
- Sem alterações à APK nem ao fallback Accessibility 0.11.11; análise estática apenas.

**Conclusão provisória**
- A hipótese de que o handler Mesh `Lgm1/a` faz refresh de câmaras está excluída pelo corpo do método: só actualiza `MeshMessageRepository`.
- A hipótese de que FCM de câmara dispara sincronização headless ainda não está resolvida porque `Lgm1/e` e a composição completa do Set não foram auditados.
- A rota pós-login ainda pode ser relevante: `HelloIOTCloudService.b(context,false)` e as duas tarefas Runnable carecem de inspecção.


## Adenda 13.46.29 — Runs 31/32: handlers FCM de câmara e tarefas pós-login (25-12-2026)

### Execuções e artefactos
- Run 31: `51696051290`, job `159805860508`, commit `0a3f9052525cce3cd8c2ba9e01c0b0f51b005969`, sucesso. Artefacto `17813405646`; SHA-256 ZIP `0490522a48f1fde586473fa9005769412fcebc802bedb278674a8ad3d6f16575`. 17 DEX, 349 classes seleccionadas, 2.940 callsites, 26 acessos ao campo `ThingCloudRepository.C`, 49.864 linhas de métodos.
- Run 32: `51696078931`, job `159805951223`, commit `afecda91bd73a434f4bd2edf0f28d037b88b8612`, sucesso. Artefacto `17812109633`; SHA-256 ZIP `a3dd796633dc7c84afe8240976adbfef9371331e7b38803f98e1efe5e31ff038`. 17 DEX, 355 classes seleccionadas, 2.940 callsites, 26 acessos a `ThingCloudRepository.C`, 50.330 linhas.

### Handler FCM de câmara identificado
- Run 32 incluiu as seis subclasses `Lgm1/a`…`Lgm1/f` de `Lfh/c`.
- `Lgm1/f.f()` declara explicitamente os tipos `CAMERA_MOTION` e `CAMERA_PERSON_DETECTED`, além de outros tipos de eventos e estados de câmara. É o handler FCM de eventos de câmara relevante para movimento/pessoa.
- `Lgm1/f.b(RemoteMessage)` lê o mapa FCM, verifica a combinação de `RemoteMessage.getMessageType()` com `deviceType` através de `com.tplink.mercusys.util.p.h`, chama `vq1/a$a.m(RemoteMessage)` no ramo de incompatibilidade e constrói `CloudMessageBean` com msgId, msgType, time, content, title, networkname e deviceId.
- O processamento comum está em `Lfh/c.h(Context,RemoteMessage,online,foreground,notificationManager)`: parseia a mensagem, confirma que o msgType pertence à lista `f()`, chama `a(bean,online,foreground)`, obtém configuração de notificação, constrói Intent e publica a notificação. Não se trata de uma chamada directa ao motor SD.
- `Lgm1/f` herda `Lgm1/a.a()`. Esta rotina só obtém `MeshNetworkManager.P1()` e chama `MeshMessageRepository.G(true)` no ramo em que o primeiro booleano recebido é falso e existe contexto Mesh. Não chama `TPIoTClientManager`, `TPHomeLoadingManager`, `ThingCloudRepository`, nem o motor de exportação. Não confundir o handler de eventos FCM com uma rotina de refresh/download.
- `Lgm1/e` é um handler distinto, centrado em `NEW_FIRMWARE`, `DECO_NEW_FIRMWARE`, `NEW_FIRMWARE_DOWNLOAD` e `NEW_FIRMWARE_DOWNLOAD_FAILED`; não é o handler de movimento/pessoa.
- `Lgm1/b` cobre alertas de segurança/IoT e outros tipos; `Lgm1/c` acrescenta metadados serviceType/reportType; `Lgm1/d` especializa o tratamento Mesh; `Lgm1/f` é o handler de câmara. A composição exacta do Set injectado em `AppFirebaseMessagingService` ainda não foi fechada: `Lfh/b` é apenas setter do Set, e o único provider `Lfm1/a.f()` extraído neste recorte devolve `Lgm1/e`. A ligação de DI e a inclusão efectiva de `Lgm1/f` no Set permanecem por provar.

### Tarefas pós-login e serviço Hello IoT
- `PostLoginTasksRegistry$Companion.d(Context)` cria exactamente duas tarefas Runnable: `postlogin.a` e `postlogin.b`.
- `postlogin.a.run()` chama `PostLoginTasksRegistry$Companion.b()`, que executa sincronização de efeitos de iluminação, condicionada por flags/preferências. Não é refresh de câmaras.
- `postlogin.b.run()` chama `PostLoginTasksRegistry$Companion.a(Context)`, que delega em `f(Context)`; esta agenda `HelloIOTCloudService.b(context,false)` via `JobIntentService.enqueueWork`.
- `HelloIOTCloudService.onHandleWork()` obtém `HelloIOTCloudandAccountSettingInteractor` via DI, executa `D0(forceUpdate)`, aguarda o resultado `IOTResponse` e, em caso de resposta `HelloIotCloudResponse`, agenda tarefas devolvidas por `HelloIOTCloudService.e(response)` num Executor. O serviço pertence ao subsistema Hello IoT/conta; não é, pelo corpo extraído, o caminho `TPIoTClientManager.e4()` de sincronização da lista de câmaras.
- A implementação de `HelloIOTCloudandAccountSettingInteractor.D0()`, as tarefas produzidas a partir de `HelloIotCloudResponse`, o caller/gate que agenda `PostLoginTasksService` e o grafo de DI de `Lgm1/f` ainda não foram extraídos. Não concluir que o serviço é irrelevante para toda a inicialização IoT até auditar o interactor e os seus efeitos concretos.

### Próxima auditoria
- Workflow actualizado por commit `49377dd0dff747c100a3868990a053974b0cd71b`, blob SHA `e989cb3e540789cd341160d72ca4a31a7539fba0`. Run subsequente deve extrair `HelloIOTCloudandAccountSettingInteractor`, o registry `com.tplink.hellotp.service.e`, todas as classes `Lfm1/*` (providers DI), todas as subclasses `Lgm1/*`, todos os métodos `com.tplink.hellotp.service/*`, e callsites de `PostLoginTasksRegistry$Companion.a/f`, `HelloIOTCloudService.b` e `HelloIOTCloudandAccountSettingInteractor.D0`.
- Objectivo imediato: provar se o handler `Lgm1/f` está efectivamente injectado no Set de `AppFirebaseMessagingService`, e se o serviço Hello IoT executa alguma tarefa capaz de preparar contexto/dispositivos de câmara ou apenas tarefas de conta/serviços.
- Nenhuma PoC, APK ou alteração ao fallback Accessibility foi iniciada nesta etapa.


## Adenda 13.46.30 — Run 33: handler de câmara, providers FCM e serviço Hello IoT (25-12-2026)

### Execução e artefacto
- Run `51696580470`, job `159807606438`, commit `49377dd0dff747c100a3868990a053974b0cd71b`, conclusão `success`.
- Artefacto `17813383034`, ZIP SHA-256 `ee41bc703550594eaf4590ee2cf178043bf8fbc53f33197a01094fb77693eef7`; hash local conferido. 17 DEX, 380 classes, 3.018 callsites, 26 acessos a `ThingCloudRepository.C`, 51.942 linhas.

### Handler FCM e cadeia de injecção
- `Lfm1/a` é uma fábrica singleton com seis getters de handlers: `c()`→`Lgm1/b`, `d()`→`Lgm1/c`, `e()`→`Lgm1/d`, `f()`→`Lgm1/e`, `h()`→`Lgm1/f`; `Lfm1/b`…`Lfm1/g` são adaptadores `Llv1/d` que expõem estes handlers.
- `Lgm1/f` é o handler que declara `CAMERA_MOTION` e `CAMERA_PERSON_DETECTED`. A sua rotina herdada `Lgm1/a.a()` apenas actualiza `MeshMessageRepository` quando a condição online/contexto Mesh se verifica; não inicia refresh de dispositivos nem exportação.
- `Lfh/b.a(AppFirebaseMessagingService, Set)` apenas atribui o Set ao campo `AppFirebaseMessagingService.d`. A classe `com.tplink.mercusys.component.core.lifecycle.m0$i` contém uma chamada a este setter. Isto prova que existe uma cadeia de injecção de membros para o serviço, mas o corpo do injector e a origem exacta do Set ainda não foram extraídos.
- A fábrica `Lfm1/a` disponibiliza `Lgm1/f`, mas ainda não se pode declarar que o handler está efectivamente no Set runtime: é necessário inspeccionar o componente DI `m0`, o injector `m0$i`, o contrato `Llv1/d` e as ligações multibinding geradas.

### Serviço Hello IoT: finalidade e limites
- `PostLoginTasksRegistry$Companion.d(Context)` constrói dois Runnable. `postlogin.a` chama a tarefa de sincronização de efeitos de iluminação; `postlogin.b` chama `PostLoginTasksRegistry$Companion.a(Context)`, que delega em `f(Context)` e agenda `HelloIOTCloudService.b(context,false)`.
- `HelloIOTCloudService` é um `JobIntentService`. `onHandleWork()` obtém `HelloIOTCloudandAccountSettingInteractor` via DI, executa `D0(forceUpdate)`, aguarda o resultado e, se recebe `HelloIotCloudResponse`, chama `e(response)`.
- `HelloIOTCloudandAccountSettingInteractor.E0()` constrói `HelloIotCloudRequest`, obtém `UserContext`, invoca `ClientFactory.getAuthenticationClient()`, e trata `HelloIotCloudResponse`: persiste terminalId/config e aplica operações de configuração/conta, localização e definições de país/locale. Os campos do interactor são persistência Hello IoT, configuração da app, app, provider de localização, persistência de account settings, locale e downloadable config; não contém dependência explícita de `TPIoTClientManager`, `ThingCloudRepository` ou playback.
- `HelloIOTCloudService.e(response)` obtém Executor e chama `HelloIOTCloudService.e$a.d(context,response)` para obter tarefas `AppStartUpTaskExecutor.c`, que são submetidas ao executor. O método `e$a.d` ainda precisa de extracção; não assumir que as tarefas são todas de configuração nem que actualizam a lista de câmaras.
- Manifest confirma `HelloIOTCloudService` e `PostLoginTasksService` declarados como serviços internos não exportados. O serviço Hello IoT não demonstra por si só um refresh headless de câmaras.
- A auditoria ainda não identificou qualquer ligação entre `Lgm1/f` e o motor SD, nem um caminho FCM→refresh de lista de câmaras.

### Próxima auditoria
- Workflow actualizado por commit `d3faa0fe111b3b5cd2c8133193e97af6cb08daf5`, blob SHA `fde8671ca30f67f880f2cf831cd4261867f97d50`; Run 34 foi desencadeada e deve extrair componente/injector `m0`, contratos `Llv1`, fábrica `Lfm1`, classes internas `HelloIOTCloudService.e$a` e registo de tarefas Hello IoT.
- Fechar: (1) se `Lgm1/f` integra realmente o Set injectado em `AppFirebaseMessagingService`; (2) que tarefas são produzidas por `HelloIOTCloudService.e$a.d`; (3) se alguma tarefa de startup chama sincronização cloud/IoT de câmaras.
- Nenhuma PoC, APK ou alteração ao fallback Accessibility foi iniciada.


## Adenda 13.46.31 — Run 34: conclusão da auditoria e estado da inspecção (25-12-2026)

### Execução e integridade
- Run `51697065869`, job `159809241602`, commit auditado `d3faa0fe111b3b5cd2c8133193e97af6cb08daf5`: `completed/success`; todos os passos do job concluídos.
- Artefacto `17813461632`, `mc210-playback-request-transport-audit.zip`; SHA-256 `17951cbbc1756170777a1dba63dececa51f2e8b4035185d4a6401a17fd2558e5`. O digest coincide com o digest publicado pelo GitHub.
- Artefacto com cinco ficheiros: `audit-summary.json`, `playback-transport-methods.txt`, `playback-transport-callsites.json`, `android-manifest-components.json`, `thingcloudrepository-C-field-accesses.json`.
- Log confirma APKM SHA-256 esperado e verificado, 17 DEX extraídos, 400 classes seleccionadas, 3 106 callsites seleccionados, 26 acessos ao campo `ThingCloudRepository.C` e 54 881 linhas de métodos no dump.
- A análise de conteúdo do ZIP ainda não foi concluída nesta etapa. Os contadores e a integridade do artefacto não constituem prova sobre a composição do Set FCM nem sobre as tarefas Hello IoT.

### Estado técnico
- A execução passou; os resultados substantivos de Run 34 permanecem por inspeccionar.
- Questões ainda abertas: (1) se o handler `Lgm1/f` é efectivamente incluído no Set injectado em `AppFirebaseMessagingService`; (2) que tarefas são devolvidas por `HelloIOTCloudService.e$a.d(Context, HelloIotCloudResponse)`; (3) se alguma dessas tarefas prepara/sincroniza dispositivos de câmara ou chama `TPIoTClientManager`/repositórios IoT.
- A tentativa de leitura do artefacto foi interrompida por indisponibilidade temporária da funcionalidade de análise de dados. Não foi feita interpretação parcial dos métodos, nem se declara qualquer das questões fechada.
- Não houve alteração ao código da app, APK nova, PoC, execução do motor SD ou alteração ao fallback Accessibility 0.11.11.

### Próxima acção
- Quando a análise de dados voltar a estar disponível, inspeccionar o artefacto `17813461632` (já descarregado em `/mnt/data/mc210-run34-audit.zip`) e validar directamente os corpos de `m0`, `m0$i`, providers `Lfm1/*`, contrato `Llv1/*`, `HelloIOTCloudService.e$a.d` e classes concretas das tarefas.
- Só depois actualizar as conclusões técnicas e decidir a próxima auditoria. Manter este ficheiro como único documento-mestre.


## Adenda 13.46.32 — Run 34: composição FCM confirmada e tarefas Hello IoT extraídas (25-12-2026)

### Inspecção local do artefacto
- O ZIP `/mnt/data/mc210-run34-audit.zip` foi aberto e extraído localmente para `/mnt/data/mc210_run34/`; SHA-256 novamente calculado: `17951cbbc1756170777a1dba63dececa51f2e8b4035185d4a6401a17fd2558e5`.
- O artefacto contém 17 DEX auditados, 400 classes seleccionadas, 3 106 callsites e 54 881 linhas no dump. A inspecção incidiu nos corpos DEX extraídos, não apenas no resumo JSON.

### FCM — composição exacta do Set confirmada
- `m0$i.d()` constrói um `ImmutableSet.of(...)` com cinco valores obtidos de providers guardados em `m0$j.c` a `m0$j.g`.
- `m0$j$a.get()` faz o dispatch para providers `Lfm1/g`, `Lfm1/c`, `Lfm1/f`, `Lfm1/d` e `Lfm1/e`, respectivamente.
- A fábrica `Lfm1/a` confirma os retornos: `c()`→singleton `Lgm1/b`; `d()`→`Lgm1/c`; `e()`→`Lgm1/d`; `f()`→`Lgm1/e`; `h()`→`Lgm1/f`.
- Assim, o Set injectado em `AppFirebaseMessagingService` inclui efectivamente `Lgm1/f`, handler que declara `CAMERA_MOTION` e `CAMERA_PERSON_DETECTED`. A incerteza anterior sobre a inclusão runtime no multibinding está fechada ao nível da composição gerada pelo DEX.
- O método `m0$i.b(AppFirebaseMessagingService)` obtém esse Set por `d()` e entrega-o a `Lfh/b.a(...)`, que o atribui ao serviço.
- Esta prova fecha a injecção, mas não cria um caminho de sincronização: o processamento do handler de câmara previamente extraído não chama directamente `TPIoTClientManager`, `TPHomeLoadingManager`, `ThingCloudRepository` nem o motor SD.

### Hello IoT — lista exacta de tarefas
- `HelloIOTCloudService.e(response)` chama `HelloIOTCloudService.e$a.d(context,response)` e submete cada tarefa devolvida ao Executor.
- `e$a.d(Context,HelloIotCloudResponse)` constrói exactamente duas tarefas:
  1. `com.tplink.hellotp.service.c`, cujo `run/a()` chama `e$a.b(response,context)` e depois `e$a.e(...)`. A tarefa `e()` trata a configuração `onboardingDiscoveryTimeout`, converte-a para `OnboardingDiscoveryTimeoutPersistence` e persiste-a.
  2. `com.tplink.hellotp.service.d`, cujo `run/a()` chama `e$a.a(response,context)` e depois `e$a.f(...)`. A tarefa `f()` trata a configuração `videoSummary`, converte-a para `nx/a` e actualiza a preferência através de `nx/b`.
- Nenhuma das duas tarefas contém chamadas a `TPIoTClientManager`, `ThingCloudRepository`, repositórios de câmara, playback ou exportação SD. São tarefas de configuração Hello IoT (onboarding timeout e Video Summary).
- A registry de startup genérica auditada nesta execução também contém apenas duas tarefas: inicialização/configuração de App Manager (`wu/a.g()`) e sincronização de Lighting Effects (`domain/lightingeffects/e`). Não são tarefas de sincronização de câmaras.
- Portanto, a rota Hello IoT/PostLogin examinada não fornece o bootstrap headless do contexto de câmaras necessário ao motor SD.

### Conclusão consolidada
- **Fechado:** o handler de FCM de movimento/pessoa `Lgm1/f` está efectivamente no Set injectado em `AppFirebaseMessagingService`.
- **Fechado:** `HelloIOTCloudService.e$a.d()` cria apenas tarefas de onboarding discovery timeout e Video Summary.
- **Fechado:** as duas tarefas da `AppStartUpTaskRegistry` extraídas não fazem refresh de câmaras.
- **Não demonstrado:** um caminho FCM, Hello IoT ou startup que, sem Activity, materialize/sincronize a MC210 no mapa de `TPIoTClientManager` e no registo Media SDK exigido pela factory SD.
- A conclusão é limitada aos callsites e corpos incluídos no artefacto; não exclui reflexão, JNI, callbacks dinâmicos ou outro serviço ainda não seleccionado.
- Nenhuma alteração à APK, PoC ou fallback Accessibility 0.11.11. Não foi executado o motor SD no Pixel.

### Próxima etapa recomendada
- Deixar de investir mais ciclos na registry Hello IoT/handlers FCM já resolvidos.
- Focar a auditoria no ponto de materialização: que chamadas e dados concretos fazem `TPIoTClientManager.e4()/v4()/x2()/Z1()` e `S2()` quando a aplicação oficial actualiza o mapa de dispositivos, e se existe um caminho SDK reutilizável sem Activity que permita construir o contexto válido da MC210. Incluir os gates `h.M(deviceId)`, CameraComponent/remote-download capability, provider `h31.a` e o registo usado pela factory `Lpc1/g0`.
- Manter este documento como fonte única de continuidade.


### Actualização Run 35 — auditoria dos gates e triggers headless (25-12-2026)
- Workflow `.github/workflows/mc210-playback-request-transport-audit.yml` ampliado no commit `84533af98f0b01e932e7d4ca6336ce1912e5d306` (workflow content SHA `1743bb27615cc4673e58a1716684df82d3be6b72`).
- Run `51759420880`, run number 35, evento push, job `160010881374` (`audit`), conclusão `success`. Os passos de checkout, extracção APKM/DEX, auditoria e upload do artefacto terminaram com sucesso.
- Artefacto `17837509168`, `mc210-playback-request-transport-audit`, 469 019 bytes, não expirado à data da verificação. Digest GitHub: `sha256:ddd875364a701791425187cea7afcba704cd98b3aaf5504dc55fd1d13f84d607`. ZIP descarregado para `/mnt/data/mc210-run35-audit.zip`; SHA-256 local coincidente: `ddd875364a701791425187cea7afcba704cd98b3aaf5504dc55fd1d13f84d607`.
- O ZIP foi extraído para `/mnt/data/mc210_run35/`; contém `audit-summary.json`, `playback-transport-methods.txt`, `playback-transport-callsites.json`, `android-manifest-components.json` e `thingcloudrepository-C-field-accesses.json`.
- O âmbito desta execução acrescenta `pd1/a`, todos os métodos de `TPIoTClientManager` e callbacks internos de `HomeMainViewModel`. O inventário preliminar do artefacto indicou 17 DEX, 446 classes seleccionadas e 3 106 callsites. Estes números descrevem a extracção; não são, por si, conclusões sobre comportamento runtime.
- Na leitura preliminar já efectuada antes da indisponibilidade da análise de dados, foram identificados nove callsites directos de `TPIoTClientManager.e4()` e dois de `x2()`. A leitura preliminar caracteriza `e4()` como refresh online que combina obtenção de dispositivos/cloud com preparação Wi-Fi/BLE; não é, isoladamente, um mecanismo autónomo de bootstrap em background. `x2(ConnectivityStatus)` aparenta efectuar uma reconstrução ampla do estado do gestor, incluindo limpeza do mapa interno, reset de estado e chamadas a `Z1(account)`/preparação BLE. Esta descrição fica expressamente **provisória** até voltar a ser possível validar os corpos e todos os callsites.
- A pesquisa preliminar no dump não encontrou instruções DEX `sput-boolean` a escrever os campos `pd1/a.a` ou `pd1/a.i`. Não concluir ainda que os valores nunca mudam: faltam confirmar inicialização, leituras, eventuais escritores indirectos/reflexivos/nativos e o significado exacto dos campos.
- A funcionalidade de análise de dados ficou temporariamente indisponível durante a inspecção aprofundada. Não foi feita uma auditoria integral dos 446 métodos/classes, nem estão fechados os callers de `e4/d4/x2/Z1`, os callbacks de `HomeMainViewModel`, os gates `pd1/a`, ou a sequência de materialização da MC210 no mapa de `TPIoTClientManager` e no contexto Media SDK.
- A verificação de jobs e artefactos foi concluída independentemente: job concluído com sucesso e digest do artefacto confirmado. Isto não substitui a análise estática aprofundada.
- Não houve alteração ao código da app, APK nova, PoC, execução do motor SD no Pixel ou alteração ao fallback Accessibility 0.11.11.

### Próxima etapa
- Retomar a inspecção do ZIP já descarregado, sem voltar a executar a workflow salvo necessidade. Fechar, com evidência de métodos/callsites: (1) inicialização e escritores de `pd1/a`; (2) todos os callers de `e4/d4/x2/Z1`; (3) callbacks e gates de `TPIoTClientManager`; (4) criação/reconciliação de `ALCameraDevice`, `CameraComponent` e registo Media SDK; (5) chamada mínima headless que materialize o contexto da MC210 antes de invocar `Lwn/s.h()`.
- Manter o motor SD como arquitectura-alvo e o fallback Accessibility 0.11.11 preservado. Não iniciar PoC/runtime/APK até a sequência mínima e os argumentos obrigatórios estarem demonstrados.
- Manter este ficheiro como documento-mestre único de continuidade.



### Run 35 — análise aprofundada do artefacto e gates MERCUSYS (25-12-2026)
- O artefacto foi novamente descarregado nesta sessão a partir do GitHub Actions: Run `51759420880`, artefacto `17837509168`, ZIP `mc210-run35-audit.zip`. SHA-256 recalculado: `ddd875364a701791425187cea7afcba704cd98b3aaf5504dc55fd1d13f84d607`, coincidente com o digest registado no GitHub.
- Conteúdo do ZIP: `audit-summary.json`, `playback-transport-methods.txt`, `playback-transport-callsites.json`, `android-manifest-components.json`, `thingcloudrepository-C-field-accesses.json`. Foram confirmados 17 DEX, 446 classes seleccionadas, **3 197** callsites no inventário (corrige o número preliminar 3 106 registado na nota inicial da Run 35) e 56 918 linhas de métodos extraídas. Estes são números de cobertura da auditoria, não de comportamento runtime.

#### Gates de configuração `pd1/a`
- O corpo de `pd1/a.<clinit>()` lê o booleano estático `i` para decidir se acrescenta `MER_CAMERA` e `MER_DOORBELL` às listas de tipos de dispositivo usadas pelo SDK; quando `i` não está activo, o ramo constrói listas com famílias TAPO/KASA, sem esses tipos MER. O mesmo gate `i` é consultado por `TPIoTClientManager.S4()` e `R4()` para o caminho de preparação BLE.
- O booleano estático `a` escolhe duas estratégias distintas: em `TPIoTClientManager.e4()`, quando activo, o refresh online usa `L1()` + preparação Wi-Fi/BLE; quando inactivo, acrescenta `G1(account)` (que chama `TCDeviceRepository.G()`) e combina esse resultado com `L1()` e Wi-Fi. `H1()`, usado por `Z1()`, também devolve lista vazia quando `a` está activo e chama `TCDeviceRepository.G()` quando está inactivo. Em `S2()`, `a` escolhe entre a combinação que processa directamente o mapa ThingDevice e o ramo alternativo que reconcilia TDP/TCDeviceBean.
- **Limite importante:** a extracção de métodos não inclui a tabela DEX `static_values`/valores iniciais dos campos. Não foram encontradas instruções `sput-boolean`/`iput-boolean` para `pd1/a.a` ou `pd1/a.i` nos métodos seleccionados, mas isso não permite concluir qual o valor efectivo em runtime nem excluir inicialização por valores codificados, reflexão, JNI ou classes fora do âmbito. Os valores de `a` e `i` ficam **por determinar**; não os assumir como `false`.

#### Refresh e callers confirmados
- Foram confirmados exactamente nove callsites directos para `TPIoTClientManager.e4(...)`: `CameraHubDetailViewModel.p5`, `RelaySettingsViewModel.n6`, `HomebaseMigrateViewModel.Y6`, `HomebaseMirrorScreenViewModel.Z3`, `DeviceShareViewModel.m3`, `HomeMainViewModel$n.e`, `HomeRoomDeviceViewModel.R2`, e os wrappers internos `TPIoTClientManager.X3` e `c4`.
- Os dois callsites directos de `x2(...)` são `TPHomeLoadingManager$c.a` e `TPIoTClientManager$j0.a`. `x2()` limpa o mapa auxiliar `R`, reinicializa estado e combina `Z1(account)` com preparação BLE; não é uma simples consulta de um dispositivo.
- `Z1(account)` combina `H1()` e `M1()`. `H1()` usa `TCDeviceRepository.G()` conforme o gate `a`; `M1()` parte de `N1()`. `e4()` e `x2()` são fluxos de sincronização/refresh, não funções autónomas de exportação SD.
- `v4(TCAccountBean, boolean)`, chamado por `TPHomeLoadingManager.K`, actualiza o bean de conta através de `F5()`, actualiza a subscrição de mensagens e chama `u4()`; não equivale por si só a uma sincronização completa da lista de dispositivos.

#### Materialização do dispositivo e Media SDK
- `TPIoTClientManager.W2(account, ...)` restaura primeiro a cache local com `w4()`, percorre os dispositivos que já estão no mapa interno e cria/obtém contextos via `T4()`. Não contém, por si, a obtenção remota da lista inicial.
- `L3(TCDeviceBean)` cria `ALCameraDevice` quando `TCDeviceBean.isCameraObject()` é verdadeiro. `S2()` é um ponto de reconciliação que pode inserir dispositivos no mapa interno; a sua execução depende dos resultados cloud/TDP e do gate `a`.
- `F4()` percorre o mapa existente, converte câmaras não-sub-lens em `MediaDevice` por `w1()` e chama o registo do Media SDK. Também consulta `CameraComponent.isSupportRemoteRecordDownload()` para a capacidade de download remoto. `l4()` apenas percorre o mapa já existente e chama `MediaDeviceAPI.loadDeviceIntoSDK()`; não materializa uma MC210 ausente.
- `X4(ALCameraDevice)` insere explicitamente uma câmara no mapa e cria o respectivo contexto via `U4()`, mas não foi identificado nesta auditoria um caller headless que forneça a MC210 real a esse método.
- Portanto, a sequência necessária mantém-se: obter a MC210 por uma fonte cloud compatível com a família MER, convertê-la em `ALCameraDevice`, reconciliar/inserir no mapa, obter `TPCameraDeviceContext` com contexto de conta válido, obter `CameraComponent` e confirmar `isSupportRemoteRecordDownload()`, registar no Media SDK e só depois invocar o motor SD.

#### Conclusão Run 35
- A auditoria fecha os callers directos de `e4()` e `x2()` e demonstra que a preparação do Media SDK trabalha sobre o mapa de dispositivos já materializado; `l4()` não resolve a ausência da MC210.
- O gate `pd1/a.i` é agora uma pista prioritária: controla explicitamente a inclusão de tipos `MER_CAMERA` nas listas de tipos do SDK. O seu valor real e a origem de configuração ainda não estão demonstrados.
- **Não encontrado no âmbito seleccionado:** caminho directo FCM/Hello IoT/startup que materialize a MC210 no mapa de `TPIoTClientManager` e no Media SDK sem passar pelos fluxos de refresh da aplicação. Isto não exclui reflexão/JNI/callbacks dinâmicos ou componentes não seleccionados.
- Nenhuma alteração à APK, nenhuma PoC/runtime, nenhum teste do motor SD no Pixel e nenhum impacto no fallback Accessibility 0.11.11.

#### Próxima etapa técnica
- Criar uma auditoria dirigida (Run 36) que extraia do DEX os campos e valores iniciais `static_values` de `pd1/a`, todas as leituras/escritas/reflexões desses campos nos 17 DEX, e o caminho de configuração que determina `i` (suporte MER) e `a` (estratégia de sincronização).
- Seguir os callbacks concretos de `e4()` até `S2()`, `F4()`, `w1()` e `CameraComponent`; identificar a fonte de dados que pode fornecer a MC210 MER à lista do SDK, sem presumir que o catálogo AccountV2 e `TCDeviceRepository.G()` são a mesma fonte.
- Manter a arquitectura-alvo do motor SD e o fallback Accessibility 0.11.11. Não iniciar PoC/runtime/APK até os valores dos gates, a origem do dispositivo e os argumentos necessários ao contexto estarem provados.


#### Adenda de fecho — cadeia concreta de refresh da Run 35
- `TPIoTClientManager.N1()` chama `ThingCloudRepository.X0(pd1/a.a)`; portanto o gate `a` é passado directamente ao pedido de lista Thing. Isto confirma que o ramo de refresh não é uma simples consulta local: depende de duas fontes cloud distintas, `TCDeviceRepository.G()` e `ThingCloudRepository.X0(...)`, mais o resultado de descoberta TDP/Wi-Fi/BLE.
- O callback `TPIoTClientManager$f0.a(CloudAndTDPBean)` recebe separadamente `TCDeviceListResult`, `ThingDeviceListResult`, `DiscoverDeviceMap` e resultado BLE. Após validar os resultados, actualiza o estado de home, chama `CloudVideoRepository.d1(TCDeviceList, ThingDeviceList)`, converte/reconcilia listas através de `Z0()/z0()` e termina no tratamento de lista/estado. O callback `e0` aplica `K0(..., getDeviceTypesToRefreshInfo())` e publica a conclusão. Este é o caminho concreto de sincronização que deve ser reproduzido ou adaptado para materializar a câmara; não basta invocar `T4()` ou `l4()` isoladamente.
- A distinção de fontes é essencial: o catálogo AccountV2 já validado para a conta do utilizador devolve a MC210 como `MER.IPCAMERA`, mas a Run 35 não prova que `TCDeviceRepository.G()` ou `ThingCloudRepository.X0(...)` devolvam a mesma representação/tipo. Também não prova que o tipo REST `MER.IPCAMERA` seja automaticamente convertido no enum SDK `MER_CAMERA`.
- A cadeia fica assim delimitada: conta/contexto → `e4()` → `G1()`/`N1()` + descoberta/preparação → callback `f0` → reconciliação `z0()/t1()/S2()` → mapa interno → `T4()/U4()` e CameraComponent → `F4()/l4()` para Media SDK. Permanecem por provar os valores reais dos gates, a presença da MC210 nas respostas dessas fontes e a execução desta cadeia sem Activity.

#### Run 36 — valores/gates MER e filtros de lista (26-12-2026)
- Run 51867708976, Job 160357224719, commit 3d4e7098a76b7c58552c560cd04d31b128302a10, artefacto 17880418417, SHA-256 1af1051439b24985027ab60c31c70eaaecd681d05157a8e3a6e6a1e83cec6646. Job e todos os passos concluídos com sucesso.
- ZIP contém pd1-a-constant-references.json, pd1-a-field-references.json, pd1-a-static-fields.json e dumps completos dos métodos seleccionados. Contagens: 17 DEX, 446 classes, 3.197 callsites, 91 referências a campos/métodos pd1/a, 8 constantes de tipos MER, 56.918 linhas de métodos. O ZIP tem 471.580 bytes; o SHA calculado coincide com o digest GitHub.
- Correcção de interpretação: pd1/a.i, não pd1/a.a, é o gate que controla a inclusão de MER_CAMERA e MER_DOORBELL nos arrays de tipos MER devolvidos por pd1/a.a() e pd1/a.b() (bem como as listas relacionadas l/m). pd1/a.k controla MER_CHIME. pd1/a.h controla os tipos NVR/Channel.
- pd1/a.a é um gate separado usado por TPIoTClientManager.G1(), H1(), N1() e e4(). Quando a=true, G1() e H1() devolvem resultado/lista vazios em vez de chamar TCDeviceRepository.G(); N1() passa o valor ao ThingCloudRepository.X0(boolean). Quando a=false, G1()/H1() chamam a fonte cloud Account/TCDeviceRepository e N1() chama X0(false). Em e4(), a também escolhe entre os ramos de sincronização.
- ThingCloudRepository.X0(boolean) cria ThingListPageParams(0,100), obtém o filtro através de pd1/a.b() e chama R0(...). R0() chama L1(...), depois callbacks que agregam resultados e escrevem no mapa Thing C. A inclusão efectiva de MER depende portanto do valor de i e do filtro string realmente enviado.
- ThingCloudRepository.S2() devolve false quando i=true, true quando i=false; T2() tem gate idêntico e, no ramo i=false, consulta ainda ix0/g.f1(). Estes métodos participam na decisão de sincronização/estratégia; não devem ser confundidos com o filtro de tipo em X0().
- EnumDeviceType confirma os identificadores distintos MER.IPCAMERA e MER_CAMERA, além de MER.DOORBELL/MER_DOORBELL. Isto reforça que a conversão AccountV2→SDK não pode ser presumida.
- O artefacto não conseguiu extrair valores iniciais dos campos: o extractor tentou ClassDefItem.get_static_fields(), método inexistente na versão de Androguard do workflow. As 91 referências mostram leituras de a e i, mas não escritas sput-boolean para esses dois campos nos DEX seleccionados. Os valores reais continuam por determinar até corrigir a extracção de campos/encoded static values. Não concluir false apenas pela ausência de escritas.
- Não se encontrou ainda prova de que TCDeviceRepository.G() ou ThingCloudRepository.X0() devolvam a MC210 da conta concreta. O catálogo AccountV2 validado continua a ser evidência separada.
- Próxima auditoria (Run 37): corrigir a leitura de EncodedField/static values; incluir integralmente TCDeviceRepository, ThingCloudRepository, CloudVideoRepository e EnumDeviceType; determinar valores efectivos de a/i/k/h, origem/configuração e filtros enviados. Em seguida rastrear os resultados até TCDeviceBean, ALCameraDevice e CameraComponent.
- APK não alterada; nenhuma PoC iniciada; fallback Accessibility 0.11.11 preservado. Não foi efectuado teste end-to-end do motor SD nesta Run.


#### Run 37 — auditoria expandida e tentativa de leitura de valores estáticos (26-12-2026)
- Run `51868280717`, Job `160359031200`, commit `6e463a7b99fbef5ed9f1ba71fee4ad3d62b91cc9`, conclusão `success`.
- Artefacto `17880193764`, `mc210-run37-audit.zip`, 492.995 bytes. SHA-256 verificado localmente: `14b13ef01765b33af446e0622bf01caead80a80a082c5e07a489d94ef5dbb440`, igual ao digest publicado pelo GitHub.
- O ZIP contém oito ficheiros: `audit-summary.json`, `playback-transport-methods.txt`, `playback-transport-callsites.json`, `android-manifest-components.json`, `thingcloudrepository-C-field-accesses.json`, `pd1-a-static-fields.json`, `pd1-a-field-references.json`, `pd1-a-constant-references.json`.
- Cobertura: 17 DEX, 449 classes seleccionadas, 3.197 callsites, 26 acessos ao mapa `ThingCloudRepository.C`, 14 campos estáticos de `pd1/a`, 91 referências a campos/métodos e 8 constantes MER; 60.197 linhas de métodos. Estes números medem a cobertura da extracção, não comportamento runtime.
- A extracção corrigiu o acesso aos campos com `ClassDefItem.get_fields()`, mas **não descodificou os valores**: o JSON contém representações de objectos `EncodedValue` (por exemplo `<androguard.core.dex.EncodedValue object at ...>`) em vez de booleanos/valores primitivos. Logo, os valores iniciais de `pd1/a.a`, `i`, `k` e `h` continuam por determinar.
- O dump de `pd1/a.<clinit>()` confirma a semântica: o campo `i` decide se `MER_CAMERA` e `MER_DOORBELL` são acrescentados à lista de tipos usada pelo SDK; `k` controla `MER_CHIME`; `h` controla NVR/Channel. O campo `a` é independente e continua a seleccionar a estratégia de sincronização Account/Thing descrita na Run 36. A semântica dos gates está demonstrada; os respectivos valores efectivos não.
- Os callsites confirmam `TPIoTClientManager.N1()` → `ThingCloudRepository.X0(boolean)` → `R0(ThingListPageParams, filtro, boolean)`. O wrapper `W0()` também chama `X0`. A lista Thing é paginada e usa o filtro produzido por `pd1/a.b()`; a presença da MC210 depende de o tipo MER ser incluído no filtro e de a resposta cloud conter o dispositivo.
- A cadeia AccountV2/TC continua separada: `TCDeviceRepository.U(DeviceListPageParams)` passa por `vq1/a$a.f(accountId)`, que é o provider MERCUSYS identificado anteriormente. Isto não prova que o resultado inclua a MC210 nem que o converta em `ALCameraDevice`. O catálogo AccountV2 validado para esta conta (`MER.IPCAMERA`) não deve ser confundido com o enum SDK `MER_CAMERA`.
- **Conclusão Run 37:** o bloqueio de configuração está agora reduzido à descodificação dos valores `EncodedValue` e à confirmação runtime/estática da fonte de lista que efectivamente inclui a MC210. Não há ainda prova de que a câmara esteja materializada no mapa `TPIoTClientManager`, nem de que o contexto/CameraComponent possa ser construído headless.
- Nenhuma alteração à APK, nenhuma PoC/runtime, nenhum teste do motor SD no Pixel e nenhuma alteração ao fallback Accessibility 0.11.11.

#### Run 38 — correcção da descodificação de EncodedValue (em curso)
- A Run 37 mostrou que `get_init_value()` devolve um objecto `EncodedValue`; a conversão anterior para `str()` registou apenas o endereço do objecto.
- Commit que corrige o extractor: `9ffe82c5910b2a7ed6fa29d178e1d73eb44b3ec1`. O workflow tenta agora obter `get_value()` e `get_value_type()`, regista separadamente o tipo e normaliza valores primitivos para JSON.
- A execução só será considerada lançada/concluída depois de confirmar o Run ID e o resultado no GitHub Actions. Se o método da biblioteca tiver outra API, corrigir com base nos logs/artefacto, sem inferir os valores.


#### Run 38 — valores estáticos DEX descodificados (26-12-2026)
- Run `51869610447`, Job `160363370048`, commit `9ffe82c5910b2a7ed6fa29d178e1d73eb44b3ec1`, conclusão `success`; todos os passos do job concluídos.
- Artefacto `17880973927`, `mc210-run38-audit.zip`, 492.956 bytes. SHA-256 recalculado localmente: `bb1ad0db47ac3dcf03aa9a274383d177271da922584b690c92ef3c899b683317`, igual ao digest GitHub.
- A correcção do extractor descodificou `EncodedValue.get_value()` e `get_value_type()`. Valores iniciais reais em `classes17.dex`, classe `pd1/a`: `a=true`, `b=true`, `c=true`, `g=false`, `h=false`, `i=true`, `j=true`, `k=true`. Para o caminho MER, os valores decisivos são `i=true` e `k=true`; `a=true` escolhe a estratégia de sincronização.
- O método `pd1/a.<clinit>()` confirma directamente que `i=true) acrescenta os tipos `MER_CAMERA` e `MER_DOORBELL` à lista `l); `k=true` acrescenta `MER_CHIME`. A flag `h=false) não acrescenta os tipos TAPO_NVR/TAPO_CHANNEL no ramo alternativo. As listas são materializadas na inicialização estática da classe.
- A auditoria de referências a campos encontrou escritores de `pd1/a.b`, `c` e `g` em outras classes, mas **não encontrou escritores de `a`, `i`, `k` ou `h` fora do respectivo inicializador DEX** no conjunto dos 17 DEX. Assim, os valores iniciais para os gates relevantes não são apenas defaults não testados: não há mutação directa DEX observada para eles no APK auditado. Reflexão/JNI continuam limites teóricos, sem evidência positiva.
- `TPIoTClientManager.N1()` lê `pd1/a.a` e passa `true) a `ThingCloudRepository.X0(true)`. Este cria `ThingListPageParams(page=0,pageSize=100)`, obtém o filtro `pd1/a.b()` (lista `e`, distinta da lista MER `l`) e chama `R0(params,filtro,true)`. `R0) chama `L1(params,filtro,true)`; o callback de paginação agrega resultados. Portanto, o gate `i=true` disponibiliza a família MER na lista específica `l), mas ainda é necessário demonstrar exactamente qual método de filtro consome `l) versus `e) e que endpoint/resultado devolve a MC210.
- Atenção à separação de caminhos: `ThingCloudRepository.W0()` chama `X0(false)` por um wrapper distinto; não confundir esse callsite com o refresh `TPIoTClientManager.N1()), que passa o valor real `a=true`.
- `ThingCloudRepository.a2(List<ThingInfo>)` insere objectos `ThingInfo) no mapa interno `C), indexados por `thingName). A Run 38 ainda não demonstra a conversão dessa resposta para `ThingDevice), nem a presença da MC210 na resposta. O método `TPIoTClientManager.S2(...)) recebe mapas/listas Thing, e a conversão para `TCDeviceBean) usa helpers `p81/k); estes são os alvos prioritários da próxima análise.
- A cadeia de contexto de câmara está tecnicamente fechada após materialização: `L3(TCDeviceBean)` pode criar `ALCameraDevice); `X4(ALCameraDevice)` insere-o no mapa `o), chama `U4()` para obter `TPCameraDeviceContext) e actualiza o cliente de câmara; `V4()` cria contexto com `TCAccountContext` se não existir; `G5()` instancia/actualiza `hz0/wh` (CameraClient). Falta demonstrar o fornecedor de dados concreto que chama esta cadeia para a MC210 em execução headless.
- Contagens Run 38: 17 DEX, 449 classes seleccionadas, 3.197 callsites, 14 campos estáticos `pd1/a`, 91 referências, 8 constantes MER e 60.197 linhas de métodos. Sem alteração da APK, sem PoC/runtime e sem teste do motor SD no Pixel; fallback Accessibility 0.11.11 inalterado.

#### Run 39 — seguir resposta Thing MER até à materialização de ALCameraDevice (em curso)
- Novo âmbito: callbacks `ThingCloudRepository` de paginação e transformação `ThingInfo`→`ThingDevice`; helpers `p81/k`; modelos `ThingDevice`, `TCDeviceBean`, `ALCameraDevice`, `CameraComponent); callbacks `TPIoTClientManager` que recebem resultados Thing/TC e chamam `S2()/L3()/X4()`.
- Objectivo: provar se a consulta Thing com filtro MER e `a=true` devolve a MC210 e quais os campos/identificadores necessários para converter o registo em câmara utilizável pelo motor SD, sem Activity.


#### Run 39 — cadeia Thing MER → ALCameraDevice confirmada estaticamente (26-12-2026)
- Run `51870715224`, run number 39, commit `dd299b433e48e8dbf9f38e9f3438065ade9bb96c`, Job `160367003667`, conclusão `success`; job concluído sem falhas.
- Artefacto `17881651443`, `mc210-playback-request-transport-audit`, 576.745 bytes; ZIP descarregado e SHA-256 verificado localmente: `a4bf2ad3b40670cc31f77899077134206537ef37c4db4682731eda24a3d7aa58`.
- ZIP: 17 DEX, 455 classes seleccionadas, 7.575 callsites, 26 acessos ao mapa `ThingCloudRepository.C`, 14 campos estáticos `pd1/a`, 91 referências a esses campos e 65.848 linhas de métodos. Contagens representam cobertura do extractor, não comportamento runtime.
- `ThingCloudRepository$v$a.a(ThingListPageParams)` chama directamente `ThingApi.getThingList(page,pageSize,filter,flags...)`; o pedido usa os valores de página, filtro e flags transportados pelo callback.
- A resposta `PageListResult.data` é transformada por `ThingCloudRepository.S1(List)` em `ThingDevice`; `n2/l2` fazem paginação, filtragem e agregação. Para registos aceites no caminho de dispositivos, `ThingCloudRepository.r` guarda `ThingDevice` por `thingName`; `C` guarda os respectivos `ThingInfo`. O mapa `C` isoladamente não é o mapa de câmaras.
- `ThingDevice(ThingInfo)` conserva o objecto `ThingInfo`. `ThingDevice.isMerCamera()` converte `getDeviceType()` por `EnumDeviceType.fromType()` e aceita explicitamente `MER_CAMERA` e `MER_DOORBELL`. `ThingDevice.isCameraObject()` inclui expressamente `isMerCamera()` além das famílias TAPO/NVR/doorbell.
- `TPIoTClientManager.M3(ThingDevice)` verifica `isCameraObject()` e, se verdadeiro, instancia `ALCameraDevice(ThingDevice)`. A classe `ALCameraDevice` tem construtor próprio para `ThingDevice`, que guarda a referência em `thingDevice`. Isto confirma que a conversão MER Thing→ALCameraDevice existe no código oficial; não é necessário fabricar um `TCDeviceBean` para o ramo Thing normal.
- A reconciliação `TPIoTClientManager.S2(...)` percorre o mapa ThingDevice. Com `pd1/a.a=true`, consulta `p81/k.f(ThingDevice)`: se verdadeiro, converte para `TCDeviceBean` com `p81/k.b`, actualiza `TCDeviceRepository` e chama `L3(TCDeviceBean)`; se falso, chama directamente `M3(ThingDevice)`. O registo é colocado no mapa principal `o`, indexado por MD5 de `thingName`. O código não prova ainda qual ramo concreto é tomado pela MC210 real; depende dos campos/categoria do ThingInfo.
- `ALCameraDevice.isCameraObject()` e `ThingDevice.isCameraObject()` são métodos diferentes, ambos relevantes. O ramo de conversão Thing usa o segundo.
- Depois da inserção, `X4(ALCameraDevice)` coloca a câmara no mapa `o`, chama `U4()`; `U4()` chama `V4(camera, TCAccountContext)`. `V4()` procura contexto existente ou instancia `TPCameraDeviceContext(TCAccountContext, ALCameraDevice)`, guarda-o no mapa de contextos `n` e chama `G5()`; `G5()` cria ou actualiza `hz0/wh` (CameraClient). Isto fecha a cadeia estrutural de construção de contexto, desde que haja uma instância válida de `TCAccountContext` e a câmara tenha sido materializada.
- `ThingInfo`→`TCDeviceBean` (helper `p81/k.c`) mapeia thingName→deviceId, deviceType, deviceName, nickname/alias, MAC, hwId, model, versões firmware, OEM, appServerUrl/pcAppServerUrl, região e role. A conversão é selectiva; campos de autenticação/sessão do SDK não são gerados por este helper.
- `p81/k.f(ThingDevice)` rejeita Kasa e aplica um gate pela categoria `OTHER` e `isSupportBccp()`. O seu resultado decide o ramo TCDeviceBean versus conversão directa; ainda falta determinar os valores/categoria reais da MC210 e confirmar a semântica integral do filtro para este modelo.
- **Conclusão Run 39:** a conversão estática MER Thing→ALCameraDevice e a construção subsequente de TPCameraDeviceContext estão implementadas no APK oficial. O bloqueio remanescente já não é a inexistência de classes/conversores; é provar que a resposta Thing cloud contém a MC210, que a paginação/filtro a deixa entrar no mapa, que a reconciliação é invocável sem Activity, que o contexto de conta está disponível e que a CameraComponent contém capacidade de download remoto.
- Limites: não foi executada a cadeia no Pixel; não foi demonstrado que a MC210 concreta aparece em `ThingApi.getThingList`; não foi lido o valor runtime de `isSupportRemoteRecordDownload()`; não foi testado o motor SD nesta Run. APK inalterada; fallback Accessibility 0.11.11 preservado.

#### Próxima etapa — Run 40
- Auditar o caminho completo de obtenção de `CameraComponent` para um `ALCameraDevice` baseado em Thing: origem de `thingName`, `thingUrl/appServerUrl`, chamada `ThingApi.getThingComponent`, conversão `ThingComponentResult`→`CameraComponent`, cache/contexto e gates para `isSupportRemoteRecordDownload()`.
- Determinar se o ramo `S2) pode ser invocado a partir de um serviço/worker headless com `TCAccountContext` válido sem inicializar Activities; localizar construtores/providers mínimos e eventuais dependências de lifecycle.
- Manter a distinção entre prova estática e teste real. Não iniciar PoC/APK até os parâmetros obrigatórios e o ciclo de vida do contexto estarem fundamentados.


#### Run 40 — auditoria de CameraComponent e contexto headless (lançada, 26-12-2026)
- Workflow expandido no commit `5666ecbf4e12373adc5deb031633bd66692f9122` (workflow blob SHA `d138f58a356482f6592aa3a9421214c25fa99059`); o commit também sucede a actualização documental Run 39 `3e61ab2859c9d0402d9b59d24790db7f258fd7eb`.
- Run `51871233227`, número 40, evento push, head SHA `5666ecbf4e12373adc5deb031633bd66692f9122`; estado confirmado no GitHub Actions: `queued` no momento desta adenda. Não declarar resultado até obter conclusão.
- Âmbito acrescentado: classe `CommonCameraRepository`, `TPCameraDeviceContext`, DTOs ThingComponent, callsites `ThingApi.getThingComponent`, capacidade `CameraComponent.isSupportRemoteRecordDownload()`, construtores e cadeia de contexto. O extractor mantém o APKM original e não modifica a APK.


#### Run 40 — CameraComponent, RECORD_DOWNLOAD e contexto (26-12-2026)
- Run `51871233227`, run number 40, commit `5666ecbf4e12373adc5deb031633bd66692f9122`, Job `160368669569`; completed `success`, todos os steps concluídos com sucesso.
- Artefacto `17881777773`, `mc210-playback-request-transport-audit`, 611.707 bytes; ZIP local `/mnt/data/mc210-run40-audit.zip`, tamanho descompactado 8.209.478 bytes, SHA-256 `c9985c79a6772b37bd39a18f772eb58bf78f140c2d3b038b93cc3a82989386c6`.
- Cobertura: 17 DEX, 459 classes seleccionadas, 7.575 callsites, 26 acessos a ThingCloudRepository.C, 14 campos estáticos pd1/a, 91 referências a esses campos, 65.848 linhas de métodos. Contagens medem cobertura do extractor, não runtime.
- `CommonCameraRepository.H3()` obtém `ALCameraDevice` do `TPCameraDeviceContext`. Se a câmara já tiver `CameraComponent`, devolve Observable vazio (não faz novo pedido). Se não tiver, chama `ThingCloudRepository.C1(context.getThingUrl(), context.getThingName())`.
- `ThingCloudRepository.C1(thingUrl,thingName)` chama directamente `ThingApi.getThingComponent(thingUrl,thingName)` e agenda no scheduler oficial. API Retrofit declara GET `{url}/v1/things/{thingName}/components` (rota já identificada em investigação anterior); a assinatura DEX confirma dois argumentos String.
- `CommonCameraRepository.S1(ThingComponentResult)` percorre `component_list`; para cada ThingComponent copia `id` e `ver_code` para `ComponentBean`, construindo `CameraComponent`. Se resposta/lista for null devolve null.
- `CommonCameraRepository.c3(CameraComponent)` atribui o componente à `ALCameraDevice` guardada no contexto.
- **Gate exacto:** `CameraComponent.isSupportRemoteRecordDownload()` consulta `ComponentType.RECORD_DOWNLOAD` e devolve true apenas se a versão devolvida por `getComponent(RECORD_DOWNLOAD)` for >= 2. `getComponent` devolve -1 se o identificador não estiver na lista. Logo ausência do componente, versão 0/1 ou resposta nula não prova suporte; a versão real da MC210 ainda não foi consultada.
- `TPIoTClientManager.F4()` verifica a capacidade na `CameraComponent` ao preparar MediaDevice; se suportada, marca a flag global c0=true e agenda uma Callable adicional. Isto é um consumidor da capacidade, não a origem dela.
- `TPCameraDeviceContext(TCAccountContext,ALCameraDevice)` associa a conta e a câmara; `V4()` cria/actualiza e guarda contexto no mapa n; `G5()` cria/actualiza `CameraClient` no mapa r. Esta construção não depende sintacticamente de Activity, mas requer manager, TCAccountContext válido e ALCameraDevice materializado.
- `CommonCameraRepository` requer `TPCameraDeviceContext`, resolve `TCDeviceRepository` e `FirmwareManager` a partir do container associado à conta. `H3()` é invocado dentro de `syncComponentInfoAndDeviceInfo()`; o caminho inspeccionado não demonstra ainda que esta sincronização seja automaticamente executada após bootstrap headless. Callsite adicional `xy0/c.v0(BaseALIoTDevice)` chama o mesmo método e fica para Run 41.
- **Conclusão Run 40:** a obtenção e conversão de CameraComponent e o critério de elegibilidade RECORD_DOWNLOAD estão provados estaticamente. Falta obter o componente real da MC210, provar que a sincronização é invocável de forma headless sem lifecycle/UI e verificar os pré-requisitos de contexto/account provider. Não houve teste no Pixel nem pedido real à Thing API nesta Run.
- APKM oficial não alterada; nenhuma PoC/APK produzida; fallback Accessibility validado permanece intacto.

#### Próxima etapa — Run 41
- Seguir o caller `xy0/c.v0(BaseALIoTDevice)`, a construção/injecção de `CommonCameraRepository` e o ciclo de vida de `syncComponentInfoAndDeviceInfo()`.
- Auditar `ComponentType.RECORD_DOWNLOAD` e `ComponentBean` (nome exacto/correspondência e versão), `CameraThingBaseRepository` e a origem de `ThingCloudRepository`/contexto; procurar um caminho mínimo sem Activity para obter e guardar a CameraComponent.
- Distinguir sincronização por evento de dispositivo, inicialização de SDK e acções dependentes de UI. Só depois escolher a integração headless mínima; sem criar APK até requisitos estarem fundamentados.


#### Run 41 — rastreio do disparo da sincronização de componentes (lançada, 26-12-2026)
- Workflow expandido no commit `0b370faf8dd42af0fce2995e9f4a2859003f8d85`, workflow content SHA `737380bd92f6ce38025dd4744fe63e5137738009`.
- Run `51871829862`, número 41, evento push, head SHA `0b370faf8dd42af0fce2995e9f4a2859003f8d85`; estado GitHub Actions `queued` no momento desta adenda.
- Âmbito: `xy0/c` caller; `CommonCameraRepository.syncComponentInfoAndDeviceInfo()`; `CameraThingBaseRepository`, `CameraBaseRepository`, `CameraAPIRepository`; `ComponentType` e `ComponentBean`; callsites de construção de repositórios e gates cloud. A Run 41 não altera APKM nem app.

#### Run 41 — sincronização de CameraComponent e bridge do provider (26-12-2026)
- Run 51871829862, run number 41, commit 0b370faf8dd42af0fce2995e9f4a2859003f8d85, Job 160370613446: completed/success; checkout, verificação/extracção do APKM, extracção DEX e upload concluídos.
- Artefacto 17882536076, mc210-playback-request-transport-audit, ZIP SHA-256 verificado localmente: c53d47402d16599558ce3307f58a8f95a2cb46eb000c02b22ccac0a215dfe523. Ficheiro local /mnt/data/mc210-run41-audit.zip; oito ficheiros no ZIP. Cobertura: 17 DEX e 465 classes seleccionadas; não usar contagens de runs anteriores como contagens desta execução. Análise estática, sem execução no Pixel ou pedidos cloud.
- xy0/c implementa iTapoCameraProvider. O método v0(BaseALIoTDevice) obtém CommonCameraRepository pelo provider/repository factory usando o MD5 do dispositivo e chama syncComponentInfoAndDeviceInfo(). O helper x1(BaseALIoTDevice) faz a mesma resolução do repositório. Isto fecha a ponte de provider para a sincronização, mas não identifica por si só o chamador externo de iTapoCameraProvider.v0.
- TPIoTClientManager.g2(BaseALIoTDevice) detecta ALCameraDevice, chama U4(camera) para obter/construir o TPCameraDeviceContext e devolve o provider singleton b91/a.g(). h2(deviceIdMD5) também devolve o provider de acordo com o tipo de dispositivo. O caminho observado é: dispositivo já presente no mapa → contexto oficial → provider de câmara → método de sync. Não é um mecanismo de descoberta/materialização da câmara.
- CommonCameraRepository.syncComponentInfoAndDeviceInfo() exige TPCameraDeviceContext.getCameraDevice() não nulo e um ALCameraDevice. Valida ainda condições de canal/estado. Para dispositivos elegíveis, verifica CameraThingBaseRepository.isThingCloudSupported(); quando o ramo Thing é suportado, subscreve o tópico e prossegue com obtenção/actualização de informação. O método chama H3(), que obtém ThingComponentResult e constrói/atribui CameraComponent através da conversão já documentada na Run 40.
- O construtor de CameraThingBaseRepository obtém ThingCloudRepository e MqttRepository a partir do container do TPCameraDeviceContext.getAccountContext(). Logo, a sincronização depende de um contexto de conta SDK válido e de um contexto de câmara real; não basta conhecer o token AccountV2 ou o thingName isoladamente.
- O DEX confirma a string RECORD_DOWNLOAD e o enum ComponentType.RECORD_DOWNLOAD; o gate de suporte continua a ser versão >= 2. A Run 41 não recuperou o valor real do componente da MC210, nem executou ThingApi.getThingComponent.
- A pesquisa dos invokes/callsites do conjunto seleccionado não revelou chamador directo de xy0/c.v0 fora do próprio provider. O provider é seleccionado por TPIoTClientManager.g2/h2, mas a chamada do método da interface pode ser dispatch através de outra camada. Portanto, a Run 41 não prova que o sync seja automaticamente invocado em background, nem que seja desencadeado por FCM.
- Conclusão Run 41: está fechada a camada final de sincronização do componente, mas não o trigger que a invoca nem a origem do ALCameraDevice headless. A dependência estrutural é agora clara: é necessário primeiro materializar/reconciliar a MC210 no mapa IoT, construir o contexto com TCAccountContext e obter o provider; só então v0() consegue sincronizar o componente. Não foi demonstrado um caminho headless desde a notificação até esta cadeia.
- Nenhuma APK alterada, nenhuma PoC iniciada, nenhum pedido cloud e nenhum teste Pixel. O fallback Accessibility 0.11.11 e os dois testes end-to-end confirmados permanecem intactos.

#### Próxima etapa — Run 42
- Rastrear o dispatch da interface iTapoCameraProvider/iDeviceProvider e o uso de TPIoTClientManager.g2/h2, incluindo CameraAPIRepository, factories e todos os callsites exactos de v0(BaseALIoTDevice)/provider methods.
- Determinar se o provider é invocado por um mecanismo de lifecycle/refresh de dispositivos ou apenas por fluxos de UI; ampliar a cobertura a todos os DEX/classes relevantes, sem usar regex lexical como prova negativa.
- Em paralelo, identificar a API/fluxo mínimo que pode materializar ThingDevice → ALCameraDevice → TPCameraDeviceContext headless com a conta real, sem fabricar modelos nem executar classes oficiais por classloader.
- Não iniciar PoC ou APK até existir sequência concreta, com campos obrigatórios e ciclo de vida fundamentados. Manter o fallback 0.11.11 sem alterações.

#### Run 42 — dispatch do provider e ciclo de vida da câmara (lançada, 26-12-2026)
- Workflow .github/workflows/mc210-playback-request-transport-audit.yml expandido no commit 6a21e7a6f430d987a266e3a4e1d9bac7698f10c6; workflow content SHA 19c4b21100266c7ea2711854c485b8be2d920ea9.
- Run 51872354528, número 42, evento push, head SHA 6a21e7a6f430d987a266e3a4e1d9bac7698f10c6; estado queued na última consulta. Ainda sem job concluído/artefacto. Não assumir resultado.
- O extractor foi ampliado para incluir iTapoCameraProvider, iDeviceProvider, o registo singleton b91/a, a factory de repositórios e os métodos TPIoTClientManager.g2/h2, além dos callsites correspondentes. Objectivo: resolver quem invoca o provider e se o dispatch depende de lifecycle/UI ou pode ser activado por uma cadeia headless.
- Run41 já documentada no commit 2c56838c123ab51b61de569e0292b0c831a28385; blob SHA do documento 883f60bca13392960745774cfe2eba116fa28e6f.
- Próximo passo: aguardar Run42, inspeccionar o job e o artefacto, validar SHA-256, cruzar os invokes do provider com os métodos da interface e actualizar este mesmo documento. Nenhuma PoC/APK nem teste Pixel até a cadeia de inicialização estar provada; fallback Accessibility 0.11.11 intacto.

#### Run 42 — dispatch real do provider e chamada de sincronização (26-12-2026)
- Run 51872354528, run number 42, commit 6a21e7a6f430d987a266e3a4e1d9bac7698f10c6, Job 160372304109: completed/success; todos os passos concluídos.
- Artefacto 17881729785, mc210-playback-request-transport-audit, ZIP SHA-256 verificado: 8add9ec07c50d80dbf0fdc043ef7ca14ec969ffb8ba7bd6b5b00baad5383c953. Ficheiro local /mnt/data/mc210-run42-audit.zip. Oito ficheiros; 17 DEX, 469 classes seleccionadas, 11.932 callsites extraídos e 72.668 linhas de métodos. Análise estática; sem execução no Pixel ou pedidos cloud.
- Fechada a implementação concreta do provider: xy0/c implementa iTapoCameraProvider. O método v0(BaseALIoTDevice) resolve CommonCameraRepository pelo provider factory com deviceIdMD5 e chama syncComponentInfoAndDeviceInfo(). A classe não é chamada directamente pelo nome da implementação; o dispatch é pela interface iDeviceProvider.
- TPIoTClientManager.g2(BaseALIoTDevice) confirma o tipo ALCameraDevice, chama U4(camera) para assegurar TPCameraDeviceContext e devolve b91/a.g() (provider de câmara). O método H5(String,List,boolean) contém um dispatch efectivo: para câmaras ALCameraDevice elegíveis e com canal online, chama g2(camera), depois iDeviceProvider.v0(camera), e agenda a conclusão. Portanto, o provider é invocado por um fluxo interno de actualização/sincronização de dispositivos, não apenas por uma chamada explícita de Activity.
- H5 não materializa a câmara: itera dispositivos já presentes no mapa do TPIoTClientManager. A cadeia continua dependente de o mapa já conter ALCameraDevice e de U4 conseguir obter/criar contexto com conta válida.
- Foram encontrados nove invokes de iDeviceProvider.v0: CameraOnBoardingViewModel.e6/f6, SubGViewModel.p6, SwitchQuickSetupViewModel.p5, CameraAPIRepository$g.a, TPIoTClientManager$u.b, TPIoTClientManager.H5 e SmartV2Repository.g2 (dois invokes). Estes callsites mostram vários caminhos de UI/setup e dois caminhos internos do manager/repository. Ainda falta estabelecer os callers e condições de entrada de H5 e do callback TPIoTClientManager$u.b; não inferir que qualquer um deles seja automaticamente disparado por FCM ou por boot.
- H5 também é invocado por callbacks de CommonCameraRepository (X2/Y2/Z2/a3/F3/syncChildDeviceInfoAndComponentListByLocal). São callbacks de resultados/erros de operações do repositório, pelo que constituem sincronização subsequente, não prova do bootstrap inicial headless.
- CameraAPIRepository$g também chama g2(camera) e v0(camera), mas Run42 não extraiu ainda o grafo completo da classe CameraAPIRepository e das suas inner classes para provar o gatilho e a sua dependência de UI.
- O fluxo de provider fica assim mais bem delimitado: MC210 previamente materializada como ALCameraDevice → mapa do TPIoTClientManager → H5/CameraAPIRepository$g/manager callback → g2() → U4() → provider → v0() → CommonCameraRepository.syncComponentInfoAndDeviceInfo() → ThingComponent/CameraComponent → gate RECORD_DOWNLOAD >= 2. A lacuna é anterior: materialização e trigger headless.
- Não foi recuperado o valor real RECORD_DOWNLOAD da MC210. Nenhum pedido Thing API, nenhuma PoC/APK, nenhum teste Pixel. Fallback Accessibility 0.11.11 preservado.

#### Próxima etapa — Run 43
- Extrair integralmente CameraAPIRepository e todas as suas inner classes; mapear quem instancia/invoca os métodos que conduzem a CameraAPIRepository$g.a e o papel de ThingCloudRepository/TCDeviceRepository na criação/actualização de ALCameraDevice.
- Fechar a origem/callers de TPIoTClientManager.H5 e TPIoTClientManager$u.b, incluindo métodos de refresh e callbacks que alimentam o mapa de dispositivos. Determinar se existe entrada de ciclo de vida/headless sem Activity.
- Confirmar se o caminho automático usa `CommonCameraRepository.syncComponentInfoAndDeviceInfo` ou `refreshComponentInfoAndDeviceInfo` e em que estados de conectividade/câmara o faz.
- Não iniciar PoC ou APK até a sequência de inicialização headless e os campos de sessão estarem fundamentados. Manter intacto o fallback 0.11.11.

#### Run 43 — gatilhos de CameraAPIRepository e ciclo de vida do manager (lançada, 26-12-2026)
- Workflow .github/workflows/mc210-playback-request-transport-audit.yml expandido no commit cd14c85f68ab55cb7cb630f4737586ea43e733e3; workflow content SHA 82d597c38a46adf705c5f375295c119fdb4956be.
- Run 51873147750, número 43, push, branch feature/mercusys-native-cloud-auth-0.11.0, head SHA cd14c85f68ab55cb7cb630f4737586ea43e733e3; estado queued na última consulta. Ainda sem job/artefacto. Não assumir execução/conclusão.
- Run43 amplia extracção para todas as inner classes CameraAPIRepository$, respectivos callsites e métodos TPIoTClientManager H5/t1. Objectivo: identificar os gatilhos que materializam/actualizam ALCameraDevice e invocam o provider, distinguindo refresh de lifecycle e operações de UI.
- Documento mestre já contém resultados completos Run42 no commit 00dc355bcbff752642136eb7d8027813a41f7d1c, blob SHA a513eab2848edfdcb5883fba35cec348c1200c67.
- Próximo passo: aguardar Run43, inspeccionar o artefacto, validar SHA-256 e actualizar esta secção com resultados reais. Não iniciar PoC/APK antes de confirmar inicialização headless e contexto válido; manter fallback Accessibility 0.11.11.


#### Run 43 — origem de CameraAPIRepository e gatilhos do manager (26-12-2026)
- Run 51873147750, número 43, commit cd14c85f68ab55cb7cb630f4737586ea43e733e3, branch feature/mercusys-native-cloud-auth-0.11.0: completed/success. Job 160374863182; todos os passos concluídos.
- Artefacto 17881559493, mc210-playback-request-transport-audit, 683.044 bytes. SHA-256 verificado localmente: 57e4050e48f4ecb9afa6a91976680709d26f1f29113868223cb1b18515262563. ZIP em /mnt/data/mc210-run43-audit.zip; oito ficheiros. 17 DEX, 482 classes seleccionadas, 11.948 callsites, 65.848? linhas de método a validar no sumário da execução. A extracção inclui as inner classes CameraAPIRepository$ e callbacks do TPIoTClientManager; análise estática, sem execução no Pixel ou pedidos cloud.
- CameraAPIRepository é construído a partir de um contentor de conta e recebe TPIoTClientManager, TCDeviceRepository e ThingCloudRepository. O construtor não materializa dispositivos nem inicia refresh.
- CameraAPIRepository$h transforma um TDPCameraDevice descoberto localmente em ALCameraDevice: valida owner contra o localUserName da TCAccountBean, procura dispositivo já existente pelo MD5, actualiza-o ou chama TPIoTClientManager.Q3 para o inserir e depois U4 para criar/obter TPCameraDeviceContext. Este é um caminho de descoberta local/onboarding, não um importador headless do catálogo cloud.
- CameraAPIRepository$g recebe ALCameraDevice, chama TPIoTClientManager.g2(camera) e iDeviceProvider.v0(camera), que encaminha para CommonCameraRepository.syncComponentInfoAndDeviceInfo(). O caller directo externo identificado para CameraAPIRepository.B(ALCameraDevice) é CameraOnBoardingViewModel.Cb(Boolean), isto é, fluxo de onboarding/UI; não prova arranque automático.
- Outros métodos externos de CameraAPIRepository encontrados nos callsites servem remoção de dispositivo, remoção de filhos de hub, settings (auto-reboot/locate) ou onboarding. Não foi encontrado caller FCM/boot/headless que crie a câmara através desta classe.
- TPIoTClientManager.H5(String,List,boolean) percorre o mapa interno de dispositivos já materializados, encontra subdispositivos e invoca g2()/provider para sincronizar componentes de câmaras existentes. Os seus callers são callbacks de CommonCameraRepository, HubRepository, PowerStripRepository, RelayRepository e SwitchStripRepository, após operações de sincronização de dispositivos/subdispositivos. Não é bootstrap inicial.
- TPIoTClientManager$t1 é um callback de actualização de dispositivo que usa g2() e iDeviceProvider.e0() com timeout de 30 segundos; não materializa uma câmara nem inicia a listagem cloud.
- Run43 reforça a conclusão: os caminhos de sincronização de componentes estão identificados, mas dependem de ALCameraDevice já estar no mapa e de um contexto de conta/câmara válido. A lacuna headless é obter ThingDevice/ALCameraDevice para a MC210, não invocar H5 ou o provider.
- Sem pedido Thing API, sem valor real RECORD_DOWNLOAD, sem PoC/APK e sem teste Pixel. Fallback Accessibility 0.11.11 e os dois testes end-to-end confirmados mantêm-se intactos.
- Artefacto contém 8 ficheiros: android-manifest-components.json, audit-summary.json, pd1-a-constant-references.json, pd1-a-field-references.json, pd1-a-static-fields.json, playback-transport-callsites.json, playback-transport-methods.txt, thingcloudrepository-C-field-accesses.json.
- Nota de qualidade: o número de linhas de métodos deve ser lido do audit-summary.json; não usar o valor de 65.848 do Run39/40 como se fosse uma medição do Run43.

#### Próxima etapa — Run 44
- Auditar de forma focada a cadeia de sessão IoT usada por ThingCloudRepository/ThingApi: AbstractIoTCloudRepository, IoTJwtManager, AuthApi.appAuth, WebServiceV2Api.getAppServiceUrl, ThingApi.getThingList/getThingComponent, DTOs AuthParams/AppServiceUrlParams/IoTWebServiceIdParams, ThingInfo/ThingDevice/ThingComponentResult/ThingComponent.
- Objectivo: definir os campos obrigatórios, URLs/hosts, parâmetros e autenticação para uma consulta independente e controlada dos dados Thing da MC210, sem inventar valores nem reutilizar o token AccountV2 como se fosse JWT IoT. Identificar se a sessão IoT pode ser construída de forma headless a partir da TCAccountContext já validada.
- Separar explicitamente o caminho AccountV2 já validado (login e catálogo REST) do caminho IoT JWT (service URL + appAuth) usado pela Thing API. Não efectuar pedidos reais nem criar PoC até estarem definidos contratos e pré-condições.
- Run44 será lançada após a actualização do workflow; manter o fallback Accessibility 0.11.11 inalterado.

#### Run 44 — auditoria da sessão IoT JWT e contratos Thing API (lançada, 26-12-2026)
- Workflow expandido no commit 78f32b36cbd1ddb55b428d9a77e035a15f4b7c73; workflow blob SHA 6fbc8c89eaa6327d5f26d0381e47636852d18b1a.
- Run 51979219346, número 44, branch feature/mercusys-native-cloud-auth-0.11.0, head SHA 78f32b36cbd1ddb55b428d9a77e035a15f4b7c73. Job 160711579344. Último estado observado: in_progress, checkout em curso; ainda sem artefacto. Não assumir conclusão.
- Alvos adicionais: IoTJwtManager, AuthApi, WebServiceV2Api, AuthParams, AppServiceUrlParams, IoTWebServiceIdParams, AuthResult, ServerInfoResult, TCAccountBean e DTOs ThingComponent. Call sites explicitamente recolhidos para appAuth, getAppServiceUrl, getThingList e getThingComponent.
- Perguntas a fechar: campos usados para appAuth; origem dos service IDs e URLs; host final e cache; campos/serialização dos DTOs; como obter ThingDevice/ThingComponent para a MC210 com conta existente; se a sessão JWT pode ser iniciada sem Activity; separação entre AccountV2 token e IoT JWT.
- Próximo passo: aguardar a execução, descarregar o artefacto, validar SHA-256, analisar métodos/callsites e actualizar esta secção. Nenhum pedido cloud real, PoC ou APK nesta fase.


#### Run 44 — contratos da sessão IoT e separação de autenticação (26-12-2026)
- Run 51979219346, número 44, commit 78f32b36cbd1ddb55b428d9a77e035a15f4b7c73; Job 160711579344: completed/success.- Artefacto 17923763028, mc210-playback-request-transport-audit, ZIP 687.206 bytes; SHA-256 verificado: c0e05dc80824b04f46b1b7da1632ec4f92667fdc7f955b27e8fb9e55793d9d68. Ficheiro /mnt/data/mc210-run44-audit.zip. Oito ficheiros; 17 DEX, 497 classes seleccionadas, 11.956 callsites, 73.773 linhas de métodos. Análise estática.
- IoTJwtManager é um subsistema separado do AccountV2: estende AbstractIoTCloudRepository, que obtém IoTWebServiceIdParams do contexto h90/a.v() e instancia WebServiceV2Api através do client IoT. IoTJwtManager instancia AuthApi através do mesmo contexto.
- Fluxo de URL: IoTJwtManager.S() chama WebServiceV2Api.getAppServiceUrl(baseUrl, AppServiceUrlParams(serviceIds)). Os IDs vêm de IoTWebServiceIdParams: iotAppServerId, iotGatewayId, iotSecurityId. O callback L() extrai as URLs correspondentes de AppServiceUrlResult.serviceUrls, e N() guarda appServerUrl no client, cloudGatewayUrl e securityServerUrl em campos do manager. O base URL é obtido por lt/b.l(). O valor concreto desse base URL e os service IDs ainda não foram extraídos.
- Fluxo JWT: IoTJwtManager.E() chama AuthApi.appAuth(securityServerUrl, AuthParams(...)). Os três campos do AuthParams vêm de h90/a.s(), .w() e .t(). O callback guarda AuthResult, calcula validade usando expires, e o JWT é obtido por getJsonWebToken(). O token é separado do token AccountV2 já validado. Não assumir que credenciais AccountV2, token cifrado, terminalUUID ou Firebase token substituem os três campos appAuth.
- IoTJwtManager.H() considera o JWT expirado se o estado de conta/client h90/a.x() indicar refresh necessário ou se AuthResult estiver ausente/expirado. J() usa token em cache quando válido; caso contrário executa appAuth. R() coordena refresh de URL e token com semáforos/callbacks. A sequência é assíncrona e depende do contexto SDK.
- Thing API: a interface ThingApi.getThingList(baseUrl,page,pageSize,filter,flags...) e getThingComponent(thingUrl,thingName) é chamada pelo client Retrofit f90/a; o repository ThingCloudRepository chama esses métodos através do pipeline já mapeado. Esta auditoria não extraiu a implementação concreta da interface Retrofit nem os valores de serviço/credenciais.
- Correcção de cobertura: a lista de alvos Run44 usou inicialmente package descriptors errados para AuthApi e AuthParams; as chamadas de IoTJwtManager foram extraídas e confirmadas, mas a classe da interface e os campos de AuthParams não foram seleccionados. Run45 corrige os descriptors e extrai o contexto h90/a, IoTWebServiceIdParams, AuthApi/AuthParams e lambdas de refresh.
- TCAccountBean contém token, refreshToken, accountId, cloudUserName, password e appServerUrl, mas Run44 não provou que esses campos sejam directamente lidos pelo IoTJwtManager. O elo é o contexto IoT h90/a e o contentor lt/b; ainda falta determinar como são inicializados a partir da sessão MERCUSYS.
- Nenhum pedido IoT cloud real foi enviado; não foi recuperado ThingDevice/ThingComponent da MC210, nem versão RECORD_DOWNLOAD. Sem PoC/APK ou teste Pixel. Fallback Accessibility 0.11.11 preservado.

#### Run 45 — correcção de alvos e origem do contexto IoT (lançada, 26-12-2026)
- Workflow corrigido e expandido no commit 22ffba844ded040a188c4c4db47282fc8a0fcd36; workflow blob SHA 43dd38c2067bdfaaaf64485d848220abf4fa6773.- Alvos: Lcom/tplink/iot/cloud/api/AuthApi;, AuthParams, IoTWebServiceIdParams, h90/a, qt/e, lambdas Lj90/*, callbacks IoTJwtManager$*, construtores e callsites para identificar valores concretos e origem do contexto.
- Run45 ainda não foi confirmada; procurar o push/run, verificar conclusão e artefacto antes de usar os resultados.
- Objectivo: mapear os três parâmetros appAuth, base URL e IDs de serviço, relação entre TCAccountContext/TCAccountBean e h90/a, e se a inicialização do contexto é possível sem Activity. Não expor credenciais, tokens ou segredos.

#### Run 45/46 — correcção de descriptors e execução de auditoria IoT (26-12-2026)
- A primeira alteração de workflow no commit 0ec27046a62fa8f1a92d1c0066db9aab86617067 disparou Run45 `51980877962` (Job `160716808865`). Foi detectado um erro na lista de alvos; o workflow foi corrigido no commit `22ffba844ded040a188c4c4db47282fc8a0fcd36` (blob SHA `43dd38c2067bdfaaaf64485d848220abf4fa6773`), que disparou Run46 `51980892877` (Job `160716857066`).
- Run45 e Run46 tinham checkout e verificação do APKM concluídos; na última consulta, ambas estavam em `Extract playback request contracts and transport internals` (`in_progress`), ainda sem artefacto. Run46 é a execução com a lista de alvos corrigida; não usar Run45 como evidência se falhar.
- Próximo passo: aguardar Run46; confirmar conclusão, descarregar artefacto e validar checksum. Se falhar, obter logs, corrigir o extractor e repetir. Não fazer pedidos cloud nem iniciar PoC até os campos e a origem do contexto estarem estabelecidos.

- Actualização de execução: Run45 `51980877962` falhou no passo de extracção por `SyntaxError: unterminated string literal` na linha gerada para o alvo `Lh90/a;->`. Logs obtidos e causa identificada. A lista foi corrigida no commit `22ffba844ded040a188c4c4db47282fc8a0fcd36`; Run46 `51980892877` é a repetição válida e, na última consulta, ainda estava a executar a extracção. Run45 fica registada como falha de script, não como falha técnica do SDK.

#### Run 46 — origem concreta da sessão IoT e parâmetros appAuth (26-12-2026)
- Run `51980892877`, número 46, branch `feature/mercusys-native-cloud-auth-0.11.0`, head SHA `22ffba844ded040a188c4c4db47282fc8a0fcd36`; Job `160716857066`: completed/success. Checkout, verificação do APKM, extracção DEX/API/DTO e upload concluídos.
- Artefacto `17924544555`, `mc210-playback-request-transport-audit`, 690.243 bytes; SHA-256 verificado localmente: `be00921c93f5093f49550418a4d1e8f5f86521b10d8059af0be2e6232d2ede81`. Ficheiro `/mnt/data/mc210-run46-audit.zip`. Oito ficheiros; 17 DEX, 504 classes seleccionadas, 11.964 callsites, 74.238 linhas de métodos. Análise estática; sem execução do SDK, pedidos cloud ou teste no Pixel.
- **Contrato AuthParams fechado:** o construtor `AuthParams(String,String,String)` atribui, por esta ordem, `appType`, `terminalUUID` e `token`. `IoTJwtManager.E()` chama `AuthApi.appAuth(securityServerUrl, AuthParams(h90/a.s(), h90/a.w(), h90/a.t()))`. Portanto, o terceiro parâmetro não é demonstravelmente o token AccountV2 em bruto: o callsite lê `h90/a.t()`, que delega em `h90/b.f()`; a implementação de `h90/b.f()` ainda precisa de ser extraída. O construtor de `h90/a` recebe o `TCAccountBean` e passa `TCAccountBean.getToken()` para `h90/b`, mas não é correcto concluir sem a análise de `h90/b` que o valor de appAuth seja idêntico ao token AccountV2.
- `h90/a.s()` obtém `lt/a.b()` (appType); `h90/a.w()` obtém `lt/a.u()` (terminalUUID). A tarefa `AppContext$CloudEnvironmentInitTask.t()` copia a configuração de CloudEnvironment do `TCAccountContext` para uma instância `lt/a`, incluindo estes campos. Assim, appType e terminalUUID provêm da configuração oficial de ambiente da conta, não de constantes arbitrárias a inventar na MC210 Alert.
- **IDs de serviço e bootstrap identificados:** `AppContext$CloudEnvironmentInitTask.run()` constrói `IoTWebServiceIdParams` e, no ramo default, usa os IDs `nbu.iot-app-server.app`, `nbu.iot-cloud-gateway.app` e `nbu.iot-security.appdevice` (respectivamente app server, gateway e security). O ramo alternativo obtém os três IDs de `Lyw0/a.r()/s()/t()`; a condição é `Lyw0/a.V()`. A tarefa usa como base URL `https://app-server.iot.i.tplinknbu.com` e chama `fx0/a.o(TCAccountContext, CloudEnvironment, baseUrl, IoTWebServiceIdParams)`. Em seguida resolve `TPIoTClientManager` a partir do contentor de conta. Isto liga a inicialização do ambiente IoT à construção do contexto SDK, mas ainda não prova que esta tarefa seja executada em qualquer processo headless da MC210 Alert.
- O construtor de `h90/a` exige explicitamente `TCAccountBean`, `lt/a` (ambiente cloud), uma String de base URL e `IoTWebServiceIdParams`; constrói `h90/b` com o token da conta e cria o cliente Retrofit IoT `f90/a`. `AbstractIoTCloudRepository` obtém os IDs através de `h90/a.v()`. O contexto IoT não é criado apenas com o token AccountV2: exige o contentor `lt/b`, ambiente `lt/a`, URL e IDs de serviço.
- Os valores efectivos de `appType`, `terminalUUID`, o terceiro parâmetro appAuth e o conteúdo de `h90/b.f()` continuam por fechar. Também falta extrair o corpo de `fx0/a.o/a()`, `lt/a`, `lt/b`, `h90/b`, `Lyw0/a` e o ponto de execução/ordenação da tarefa CloudEnvironmentInitTask.
- **Implicação:** a Run46 fecha a estrutura e a proveniência dos três parâmetros appAuth, identifica o bootstrap de serviço e confirma que a sessão IoT pode ser construída a partir de um contexto oficial que contém TCAccountBean. Não prova ainda que a sessão possa ser recriada com segurança e completude pela nossa app independente, nem que a Thing API devolva a MC210, nem que o motor SD aceite uma transferência headless.
- Nenhum pedido IoT cloud real, nenhuma PoC/APK, nenhuma alteração ao motor SD e nenhum teste Pixel. O fallback Accessibility 0.11.11 e os dois testes end-to-end confirmados permanecem intactos.

#### Próxima etapa — Run 47
- Extrair integralmente `fx0/a`, `h90/b`, `lt/a`, `lt/b`, `Lyw0/a`, `AppContext` e respectivas inner classes/callers.
- Fechar a semântica de `h90/b.f()` (token appAuth), a origem e o formato dos campos appType/terminalUUID, o mapeamento do TCAccountBean para o contexto IoT e a sequência de inicialização/execução de CloudEnvironmentInitTask.
- Determinar se o contexto oficial pode ser criado num processo sem Activity sem invocar código por classloader ou contornar isolamento; identificar dependências e limites de redistribuição.
- Só depois definir uma PoC mínima de construção de sessão e consulta Thing API. Não enviar pedidos cloud nem iniciar runtime/APK antes de confirmar os campos e a inicialização. Manter o fallback 0.11.11 intacto.

- Lançamento da Run 47: o workflow foi ampliado no commit `87e54aeb6594518dbe8be5449f3c7f37c624b00f` (workflow blob SHA `b09efb819fcea6ad28c3ea73f2887130649c180e`). A consulta de runs por commit confirmou Run `51981571450`, número 47, evento push, estado `in_progress`. Job/artefacto ainda por confirmar.


#### Run 47 — token appAuth e inicialização efectiva do contexto IoT (26-12-2026)
- Run `51981571450`, número 47, head SHA `87e54aeb6594518dbe8be5449f3c7f37c624b00f`; Job `160719035549`: completed/success, cinco passos concluídos.
- Artefacto `17925206250`, `mc210-playback-request-transport-audit`, 731.460 bytes; ZIP SHA-256 verificado localmente `f4223ef153153bbeb4ffffa07c010916684842b0d32e228b5457e5c2a3063944`. Ficheiro `/mnt/data/mc210-run47-audit.zip`; oito ficheiros. 17 DEX, 510 classes seleccionadas, 14.755 callsites, 76.023 linhas de métodos. Análise estática.
- **Correcção e fecho do terceiro parâmetro appAuth:** `h90/a` passa `TCAccountBean.getToken()` como primeiro argumento ao construtor de `h90/b`. O construtor de `h90/b` chama `l(token)`; este método grava `"ut|%s"` com o token recebido no campo `d`. `h90/b.f()` devolve exactamente esse campo; logo `h90/a.t()` e o terceiro campo de `AuthParams` é o token AccountV2 envolvido no prefixo oficial `ut|`. Não é um JWT IoT: é a credencial de conta no formato de autorização esperado por `AuthApi.appAuth`. Não registar nem expor qualquer token real.
- `h90/b` constrói também identificadores de cliente a partir de `lt/a`: `app:<appType>:<terminalUUID>`, versão/locale e User-Agent. O appType e terminalUUID continuam a ser lidos da configuração oficial `lt/a`, não valores para inventar.
- **Bootstrap Tapo genérico:** `AppContext.h(TCAccountContext)` regista explicitamente `CloudEnvironmentInitTask` na cadeia de tarefas `gc/f`; `AppContext.l(Application,TCAccountContext)` chama `h()`, e o executor da cadeia corre as tarefas. `CloudEnvironmentInitTask.run()` constrói `lt/a`, copia os parâmetros do `TCAccountContext` através de `t(lt/a,lt/b)`, cria `IoTWebServiceIdParams`, chama `fx0/a.o(...)` e resolve `TPIoTClientManager` no contentor. A execução é parte do ciclo de inicialização de `Ll90/d`/TapoAppContext, não prova automática de execução no processo independente da MC210 Alert.
- `fx0/a.o(TCAccountContext,lt/a,baseUrl,serviceIds)` guarda a configuração no provider singleton e constrói o contexto normal para a conta se esta existir; também cria contextos de teste separados. `fx0/a.a(TCAccountBean)` procura/cacheia contexto por cloud username e constrói `h90/a` a partir do ambiente e service IDs guardados. Se o ambiente default não estiver inicializado, lança `NullPointerException("mDefaultCloudEnvironment must be inited")`. Isto é uma pré-condição concreta para a construção headless.
- **Importante: MERCUSYS usa uma cadeia de inicialização própria.** A classe `com.tplink.mercusys.component.core.lifecycle.AppContext` não herda do `AppContext` genérico de Tapo; herda de `o0`. No seu `onCreate()`, chama `l()`, que inicializa o provider `vq1/a`, o ambiente MERCUSYS através de `k0.s().u(context)`, obtém `k0.s().b()` (um `lt/a`) e chama `o(context,lt/a)` para configuração analítica. A mesma classe consulta `b81/a.i()` para obter `TCAccountContext` em operações de lifecycle. A extracção Run47 não demonstrou que a inicialização MERCUSYS chame `fx0/a.o()` ou `CloudEnvironmentInitTask`; a via genérica Tapo não deve ser assumida como a via real MERCUSYS.
- O método MERCUSYS `AppContext.i()` usa o contexto `b81/a.i()` para obter `TCAccountBean.accountId` e o repositório de conta para verificar estado. `AppContext.o(context,lt/a)` consome appType, terminalUUID, accountId, countryCode e parâmetros de ambiente para configuração de aplicação; não é a inicialização do contexto IoT.
- **Conclusão Run47:** o contrato appAuth está agora fechado: `AuthParams(appType, terminalUUID, "ut|"+AccountV2Token)`, enquanto a resposta `AuthResult` fornece o JWT IoT separado. O caminho genérico Tapo para criar o contexto está claro; o bootstrap específico MERCUSYS ainda precisa de ser ligado ao singleton `fx0/a`, `lt/b` e ao contentor SDK. A principal lacuna passou de “qual é o token?” para “como é que a app MERCUSYS inicializa o contexto IoT oficial sem o ciclo de UI, e como materializa a MC210?”.
- Não houve pedidos cloud, não foi criado APK/PoC, não houve teste Pixel, nem alteração ao motor SD. Fallback Accessibility 0.11.11 e os dois testes de exportação end-to-end mantêm-se intactos.

#### Próxima etapa — Run 48
- Seguir `k0`, `b81/a`, `vq1/a`, `o0`, o contentor `lt/b`, os providers de conta e os callers de `fx0/a.o()`/ `fx0/a.a()`.
- Confirmar como MERCUSYS constrói `TCAccountContext`, se e quando inicializa `lt/a` e `fx0/a`, e se a sessão IoT é criada no arranque, pós-login, ou só sob demanda.
- Verificar se `b81/a.i()` e os contentores têm dependência de Activity ou se podem ser construídos por Application/Service legítimo; sem classloader de código oficial, sem bypass de isolamento e sem invocar componentes não exportados de outra UID.
- Seguir as condições do `k0` e o estado de conta em cache; separar inicialização cloud genérica de inicialização MERCUSYS específica.
- Só depois avaliar uma PoC mínima de construção de sessão e consulta Thing API. Não enviar pedidos cloud nem iniciar runtime/APK antes de confirmar o grafo e as dependências.

- Lançamento Run48 confirmado: commit do workflow `a4be090678ef0d8bcc3cb64b18383f99dd8181db` (workflow blob SHA `032ef5878e23a104f2208e491b164c390e4571a4`) disparou Run `51982282164`, número 48, push; estado `in_progress`. Job e artefacto ainda por confirmar.


#### Run 48 — inicialização MERCUSYS, TCAccountContext e lacuna para o contexto IoT (26-12-2026)
- Run `51982282164`, número 48, head SHA `a4be090678ef0d8bcc3cb64b18383f99dd8181db`; Job `160721278710`: completed/success. Checkout, verificação do APKM, extracção e upload concluídos.
- Artefacto `17924908816`, `mc210-playback-request-transport-audit`, 774.342 bytes; digest GitHub SHA-256 `d34051f76ae2f487aed46e6b7db607db6b4188b388a67906dd5825594a676d42`, confirmado localmente. Ficheiro `/mnt/data/mc210-run48-audit.zip`. Oito ficheiros; 17 DEX, 514 classes seleccionadas, 15.752 callsites, 80.161 linhas de métodos. Análise estática.
- **Bootstrap MERCUSYS e ambiente oficial fechados:** `com.tplink.mercusys.component.core.lifecycle.o0.onCreate()` executa o bootstrap Hilt/injecção (`b()`) antes do `Application.onCreate()` base. O `AppContext.onCreate()` MERCUSYS chama `l()`; esta regista providers/lifecycle, inicializa `k0.s().u(context)`, obtém `k0.s().b()` (configuração `lt/a`) e chama `o(context,lt/a)` para configuração da aplicação.
- `k0.u(context)` constrói a configuração MERCUSYS `lt/a`: appType `Mercusys_Halo_Android`, terminal UUID persistido/derivado, package name, brand, plataforma, modelo, certificados e metadados de ambiente. Depois chama `vq1/a$a.k(lt/a)`, que encaminha para `Lyw0/a.Z(lt/a)` (configuração global de ambiente), e chama `b81/a.l(k0)`.
- **TCAccountContext real criado no arranque:** `b81/a.l(provider)` regista o provider MERCUSYS e lê `SP.L()` para recuperar o `TCAccountBean` persistido. Se existir, chama `b81/a.d(TCAccountBean)`, que constrói/cacheia `lt/b` (TCAccountContext) usando o `lt/a` oficial do provider. Se não existir conta persistida, constrói contextos vazios/de teste. `b81/a.i()` devolve o contexto corrente ou o contexto alternativo. Assim, a MERCUSYS tem uma cadeia própria e real de recuperação de conta/contexto sem Activity, executada a partir de Application.
- **Elo ainda não fechado para IoT:** `fx0/a` é um provider distinto. A única chamada directa encontrada a `fx0/a.o(TCAccountContext,lt/a,baseUrl,IoTWebServiceIdParams)` continua a ser `AppContext$CloudEnvironmentInitTask.run()` do bootstrap Tapo genérico. A inicialização MERCUSYS chama `Lyw0/a.Z(lt/a)`, mas a Run48 não demonstrou que isso também inicialize `fx0/a` nem que crie `h90/a` com base URL e IDs de serviço.
- `vq1/a$a.d()` é um caminho concreto de refresh: obtém `fx0/a.h()`, resolve `TPHomeLoadingManager` e chama `D(TCAccountBean,provider,ConnectivityStatus,true)`. Os callsites directos observados são `AuthEntryActivity.Td`, `LoginActivity.ae`, `StartupActivity.nd` e `WelcomeActivity.Ld`; são fluxos de autenticação/arranque com UI. Não foi encontrado caller FCM/boot. A chamada usa `fx0/a.h()`, não `b81/a.i()`, pelo que a origem do contexto que alimenta esse refresh continua a ser a questão central.
- `vq1/a$a.f(accountId)` encaminha para `ThingCloudRepository.Y0(accountId)` (listagem MER-specific), mas a Run48 não demonstrou que o refresh acima obtenha a mesma lista por esse método, nem que a resposta inclua a MC210.
- Não houve pedido Thing API, não foi recuperado ThingDevice/ThingComponent da MC210, não foi lida a versão `RECORD_DOWNLOAD`, não houve PoC/APK nem teste Pixel. Não alterar o motor SD nem o fallback Accessibility 0.11.11; os dois testes end-to-end confirmados mantêm-se.
- **Conclusão Run48:** fechada a criação headless do `TCAccountContext` MERCUSYS a partir da sessão persistida e do ambiente `lt/a`. Continua por fechar a ligação a `fx0/a`/`h90/a` (ambiente IoT, base URL e service IDs), o ponto em que a lista cloud MER é carregada sem UI, e a materialização da MC210 no manager/contexto de câmara.

#### Próxima etapa — Run 49
- Extrair `LoginViewModel` e o fluxo completo de autenticação MERCUSYS (AuthEntryActivity, LoginActivity, StartupActivity e WelcomeActivity), bem como callers de `vq1/a$a.d()`, `vq1/a$a.j()`, `vq1/a$a.q()`, `fx0/a.d/o()` e `TPHomeLoadingManager.D()`.
- Determinar se, depois de login ou restauro de sessão, o contexto `lt/b` de `b81/a` é transferido para `fx0/a`/`h90/a`, e em que condições `TPHomeLoadingManager.D()` executa refresh Thing/MER.
- Seguir os callbacks de sucesso/erro e os caminhos de arranque sem UI; confirmar se existe disparo automático após Application.onCreate, sessão restaurada ou notificação. Não assumir que os métodos de login UI sejam utilizáveis como mecanismo headless.
- Lançamento Run49: workflow ampliado no commit `193545a6e37b5a67bcb675bb114c4c9977b3d1c3`, blob SHA `8b9a372eb4c188d14114fca4489eeb355fea40af`. A execução e artefacto ainda por confirmar.


#### Correcção crítica à interpretação da Run 48 — bridge MERCUSYS → TapoAppContext → fx0/a (26-12-2026)
- A leitura cruzada dos métodos completos de `AppContext.onCreate()`, `vq1/a.g()`, `vq1/a$a.j()`, `Ll90/d.l()`, `AppContext.l()` e `CloudEnvironmentInitTask.run()` fecha o elo que faltava na análise inicial da Run48.
- Sequência comprovada por invokes DEX:
  1. `com.tplink.mercusys.component.core.lifecycle.AppContext.onCreate()` executa `l()`, que inicializa `k0.u(context)` e, através de `b81/a.l(k0)`, recupera a conta persistida e constrói o `TCAccountContext` (`lt/b`).
  2. Ainda em `onCreate()`, chama `vq1/a.g(Application, b81/a.i(), WelcomeActivity.class)`.
  3. `vq1/a.g()` encaminha para `vq1/a$a.j(Application,lt/b,Class)`.
  4. `vq1/a$a.j()` chama `Ll90/d.l(Application,lt/b)` — a classe `Ll90/d` é o `TapoAppContext` real, derivado de `com.tplink.libbaseui.base.core.AppContext`.
  5. `Ll90/d.l()` chama `super.l(Application,lt/b)`; o método base cria o executor `gc/f` e regista, entre outras, a `AppContext$CloudEnvironmentInitTask` com o mesmo `lt/b`. A subclasse acrescenta cinco tarefas de arranque e executa `gc/f.m()` e `gc/f.b()`.
  6. `CloudEnvironmentInitTask.run()` copia a configuração de ambiente do `lt/b` para `lt/a`, cria `IoTWebServiceIdParams`, e chama `fx0/a.o(lt/b,lt/a,baseUrl,serviceIds)`; depois resolve `TPIoTClientManager` a partir do contentor `fx0/a.h()`.
- **Consequência:** a inicialização MERCUSYS invoca indirectamente, no arranque da própria Application e sem depender de Activity, a tarefa Tapo genérica que inicializa `fx0/a`/`h90/a`. A conclusão anterior de que a MERCUSYS não estava ligada ao `fx0/a.o()) fica corrigida. O ambiente `lt/a) é primeiro preparado por `k0.u()`/ `Lyw0/a.Z()`; como `pd1/a.i=true), a tarefa CloudEnvironmentInitTask salta apenas a chamada condicional redundante a `Lyw0/a.Z()), mas continua para construir service IDs, chamar `fx0/a.o()) e resolver o manager.
- Isto fecha a **construção headless do contexto IoT oficial**: sessão AccountV2 persistida → `b81/a`/`lt/b` → `TapoAppContext` → `CloudEnvironmentInitTask` → `fx0/a`/`h90/a` → `TPIoTClientManager`. Não prova por si que a lista Thing cloud seja carregada automaticamente, que a MC210 seja materializada no mapa de câmaras, nem que `RECORD_DOWNLOAD` esteja disponível.
- `vq1/a$a.d()` continua a ser um disparador separado de `TPHomeLoadingManager.D(account,provider,connectivity,true)`, com callers directos observados em actividades de autenticação/arranque. A implementação de `D()` chama o estado de login do manager, prepara uma sequência Rx e, no ramo Wi-Fi, o callback encaminha para `TPIoTClientManager.v4(account,...)` e para o estado ONLINE. O detalhe dos callbacks `Li81/a`/`Li81/b` e a relação exacta com `e4()/ThingCloudRepository` ficam para a Run49/seguinte.
- A Run49 mantém-se válida, mas a pergunta foi actualizada: já não é “como ligar MERCUSYS a fx0/a”; é “que tarefas do TapoAppContext e que callbacks efectivamente carregam/materializam a lista de dispositivos MERCUSYS sem UI, e como garantir que a MC210 chega ao contexto de câmara?”.


#### Execuções seguintes — Run 49 e Run 50 (26-12-2026)
- Run49: commit `193545a6e37b5a67bcb675bb114c4c9977b3d1c3`, Run `51982861167`, Job `160723145514`; checkout e verificação do APKM concluídos, extracção ainda em curso na última consulta. Alvos incluem `LoginViewModel`, actividades MERCUSYS de autenticação/arranque, `k0$a`, `l0`, `m0`, e callsites de `fx0/a`, `b81/a`, `vq1/a$a.d()` e `TPHomeLoadingManager.D()`. A análise deve confirmar os chamadores e a passagem de contexto durante login/restauro.
- Run50: workflow ampliado no commit `2dee668d53745e972978027fb51daa03d769a381`, blob SHA `ee4d45d70773cb75b66207d7cbda97ed1f13e57f`; Run `51983070031`, número 50, estado queued na última consulta. Alvos: callbacks `Li81/a`/`Li81/b`, inner classes de `TPHomeLoadingManager` e `TPIoTClientManager`, tarefas de arranque `Ll90/d$` e callsites de `D/K/E/v4/e4/x2/S2/ThingCloudRepository.Y0`. Objectivo: determinar se o refresh iniciado por `TPHomeLoadingManager.D()` carrega ThingDevice e o insere no mapa do manager, ou se existe outro bootstrap automático.
- Ambas as execuções são auditorias estáticas do APKM original; não implicam execução de SDK, pedido cloud, alteração do APK nem teste no Pixel.


#### Run 49 — ligação efectiva entre a conta MERCUSYS e o contexto IoT (26-12-2026)
- Run `51982861167`, número 49, head SHA `193545a6e37b5a67bcb675bb114c4c9977b3d1c3`; Job `160723145514`: completed/success.
- Artefacto `17924864562`, `mc210-playback-request-transport-audit`, 806.144 bytes; digest GitHub SHA-256 `f701a169f67cb2307d1237e3054c99aacf50e9797b1fc9d7ebeb41d2744734a6`, confirmado localmente. Ficheiro `/mnt/data/mc210-run49-audit.zip`. Oito ficheiros; 17 DEX, 521 classes seleccionadas, 15.752 callsites, 84.155 linhas de métodos. Análise estática.
- **Bridge MERCUSYS account → IoT context confirmado em execução de código:**
  - `vq1/a$a.q(TCAccountContext)` lê o `TCAccountBean` do contexto `lt/b` recebido (que vem de `b81/a.i()`), obtém a conta corrente em `fx0/a.h()` e compara os cloud usernames.
  - Se a conta for diferente, limpa o container IoT anterior (`qt/f.b()`), remove o cache antigo (`fx0/a.p(username)`), fecha o contexto anterior (`lt/b.e()`), cria o novo `h90/a` através de `fx0/a.d(TCAccountBean)`, resolve `TCAccountRepository` no novo container e chama `TCAccountRepository.K1()`.
  - Portanto, o código MERCUSYS tem uma ponte explícita entre o seu `TCAccountContext` e o contexto IoT Tapo `fx0/a/h90/a`; não é necessário inferir que os dois providers partilham estado por acidente.
- `vq1/a$a.d()` resolve `TPHomeLoadingManager` no contexto `fx0/a.h()`, obtém a conta e conectividade, e chama `TPHomeLoadingManager.D(account,provider,connectivity,true)`.
- **Sequência pós-login/restauro:** os callsites directos de `vq1/a$a.q()` e `d()` incluem `AuthEntryActivity.Td`, `LoginActivity.ae`, `StartupActivity.nd` e `WelcomeActivity.Ld`. Nos ramos de sucesso relevantes, as actividades chamam primeiro `q(b81/a.i())` e logo depois `d()`. Em `StartupActivity.nd()`, isto ocorre em vários resultados de arranque/restauro; em `WelcomeActivity.Ld()`, ocorre na transição para `MainActivity`. A sequência não é exclusiva de introdução manual de credenciais.
- `LoginViewModel.g2(TCAccountBean)` é um mecanismo semelhante no fluxo genérico Tapo: compara a conta corrente, limpa o contexto anterior e chama `fx0/a.d(accountBean)` para reconstruir o container e obter novamente `TPHomeLoadingManager`. Não confundir este caminho com o bridge MERCUSYS `vq1/a$a.q()`.
- **Limite:** os chamadores directos encontrados para `q()`/`d()` são actividades de UI. A inicialização `fx0/a` ocorre em Application sem Activity, mas o refresh `TPHomeLoadingManager.D()` é iniciado por ramos de autenticação/arranque da aplicação. Não foi encontrado caller FCM/boot/headless para `d()`. Ainda falta verificar se o refresh pode ser solicitado por serviço independente com as mesmas dependências, sem abrir UI.
- Não houve pedido cloud real, não foi provado que ThingDevice da MC210 chega ao mapa do manager, nem foi lida a versão `RECORD_DOWNLOAD`. Sem PoC/APK ou teste Pixel; fallback 0.11.11 e os dois testes end-to-end mantêm-se.

#### Run 50 — falha do extractor e correcção
- Run `51983070031`, número 50, head SHA `2dee668d53745e972978027fb51daa03d769a381`, Job `160723791905`: falhou no passo de extracção por `SyntaxError` no dicionário `targets`, devido a uma vírgula em falta após a entrada `Li81/b`. Checkout, verificação do APKM e instalação do Androguard passaram; não é falha do APK nem do SDK.
- Correcção aplicada no workflow no commit `560d6db4c5b4dd46011e045aa0b4dc5757542937`, blob SHA `3a02778806cc31293ba200e138cb5574b2d9b17b`; a repetição é a Run51, não reutilizar Run50 como evidência técnica.

#### Run 51 — repetição da auditoria dos callbacks de refresh
- Run `51983214436`, número 51, head SHA `560d6db4c5b4dd46011e045aa0b4dc5757542937`; Job `160724256233`, em curso na última consulta. Alvos: `Li81/a`/`Li81/b`, inner callbacks de `TPHomeLoadingManager` e `TPIoTClientManager`, tarefas `Ll90/d$` e callsites de `D/K/E/v4/e4/x2/S2/ThingCloudRepository.Y0`.
- Objectivo imediato: fechar a sequência `TPHomeLoadingManager.D()` → callbacks → refresh de listas MER → `ThingDevice` → `ALCameraDevice`/contexto. Artefacto ainda indisponível.


#### Run 51 — callbacks do refresh e caminho FCM de eventos de câmara (26-12-2026)
- Run `51983214436`, número 51, head SHA `560d6db4c5b4dd46011e045aa0b4dc5757542937`; Job `160724256233`: completed/success. Checkout, verificação do APKM, extracção e upload concluídos.
- Artefacto `17926196314`, `mc210-playback-request-transport-audit`, 806.495 bytes; digest GitHub SHA-256 `6fce7561753cd4747527864845c3151e396dc7a9485556b5c3d2b026212c7c81`, confirmado localmente. Ficheiro `/mnt/data/mc210-run51-audit.zip`. Oito ficheiros; 17 DEX, 523 classes seleccionadas, 15.752 callsites, 84.188 linhas de métodos. Análise estática.
- `vq1/a$a.d()` obtém `fx0/a.h()`, resolve `TPHomeLoadingManager`, recolhe `TCAccountBean`, provider de agendamento e `ConnectivityStatus`, e chama `TPHomeLoadingManager.D(account,provider,connectivity,true)`.
- `TPHomeLoadingManager.D()` actualiza estado de login para `CLOUD_SUCCESS` e encadeia a operação Rx. O callback de sucesso encaminha para `TPIoTClientManager.v4(account,...)`/estado online; o callback terminal publica sucesso e chama `TPIoTClientManager.m1()`. O erro de cloud pode marcar `EnumLoginResult.FAIL` e publicar estado de erro. A cadeia está ligada ao manager e à conta; não prova por si que o ThingDevice da MC210 esteja na resposta.
- Os únicos callsites directos de `vq1/a$a.d()` continuam a ser `AuthEntryActivity.Td`, `LoginActivity.ae`, `StartupActivity.nd` e `WelcomeActivity.Ld`. Portanto, o refresh completo não está provado como tarefa automática de boot ou serviço independente.
- **Nova descoberta FCM relevante:** o handler MERCUSYS `Lgm1/f` (câmara motion/person) extrai `deviceType` e `RemoteMessage.getMessageType()`; quando `mercusys.util.p.h(messageType,deviceType)` devolve false, chama `vq1/a$a.m(RemoteMessage)`, que encaminha para `TapoFirebaseMessagingService.t(RemoteMessage)`. Este parser legado lê, entre outros, `deviceId`, `uuid`, `localTime`, `relatedEventId`, `record_id`, `msgType`, `title` e `content`, construindo `CloudMessageBean`. A condição exacta de `p.h()` ainda não foi extraída; não é possível concluir se as notificações reais da MC210 seguem esse ramo.
- O mesmo handler `Lgm1/f` herda `Lgm1/a`; o método herdado `a(bean,online,foreground)` actualiza `MeshMessageRepository` apenas se a condição de foreground/estado aplicável for satisfeita. O parser legado `TapoFirebaseMessagingService.t()` trata a mensagem e constrói o modelo, mas a auditoria ainda não encontrou prova de que inicie refresh de dispositivos ou exportação SD. Não confundir o encaminhamento FCM com execução do motor SD.
- Esta descoberta abre uma hipótese concreta: o payload FCM pode conter identificadores de evento/clip (`uuid`, `record_id`, `relatedEventId`, `localTime`) úteis para correlacionar directamente a gravação, potencialmente sem depender apenas do timestamp da notificação. É necessário verificar os valores e semântica para a MC210 real, sem assumir equivalência com CloudVideo.
- Não houve pedido cloud, não foi materializada a MC210 em `TPIoTClientManager`, não foi obtido `RECORD_DOWNLOAD`, nem houve PoC/APK/teste Pixel. Fallback Accessibility 0.11.11 e os dois testes end-to-end confirmados mantêm-se intactos.

#### Próxima etapa — Run 52
- Extrair a implementação de `com.tplink.mercusys.util.p.h(messageType,deviceType)` e todos os callsites; confirmar exactamente em que tipos de mensagem `Lgm1/f` encaminha para `TapoFirebaseMessagingService.t()`.
- Fechar a cadeia de injecção do conjunto de handlers FCM (`Lfm1/a`, providers `Lfm1/b..g`, componente `m0$i`) e a semântica do retorno de `Lgm1/f.b()`/superclasse `Lfh/c.h()`.
- Seguir o parser legado `TapoFirebaseMessagingService.t()` para além da criação de `CloudMessageBean`: identificar se algum ramo chama `vq1/a$a.d()`, `TPHomeLoadingManager`, Thing list, playback ou apenas notificação/UI. Seguir callbacks relevantes sem presumir que abrem Activity.
- Separar explicitamente três fluxos: notificação oficial recebida em background; sincronização de dispositivos; pedido de exportação SD. Só uma ligação DEX concreta ou teste runtime pode unir estes fluxos.

- Lançamento Run52: workflow de auditoria FCM ampliado no commit `ba0b64a67c7de7cd55d1de47fd6379aeedf5b9bd` (workflow blob SHA `122f252d20b910717cb9da8cb40e91b1a89fe546`); Run `51984207889`, número 52, push, estado queued na confirmação inicial. O alvo inclui `mercusys.util.p`, providers Hilt do conjunto FCM, `vq1/a$a.m`, `TapoFirebaseMessagingService.t` e respectivos callsites. Objectivo: validar o ramo de encaminhamento dos eventos reais de câmara e determinar se o parser legado provoca apenas notificação ou também sincronização cloud.


#### Run 52 — encaminhamento FCM MERCUSYS e parser legado Tapo (26-12-2026)
- Run `51984207889`, número 52, head SHA `ba0b64a67c7de7cd55d1de47fd6379aeedf5b9bd`; Job `160727419792`: completed/success. Checkout, verificação do APKM, extracção e upload concluídos.
- Artefacto `17926445842`, `mc210-playback-request-transport-audit`, 809.697 bytes; digest GitHub SHA-256 `08b0534db42354087482aa736fbe209c34d69c81fb0a147f54e4c632221acc6b`, confirmado localmente. Ficheiro `/mnt/data/mc210-run52-audit.zip`. Oito ficheiros; 17 DEX, 524 classes seleccionadas, 15.754 callsites, 84.594 linhas de métodos. Análise estática.
- **Predicado de encaminhamento FCM decodificado:** `mercusys.util.p.h(messageType,deviceType)` devolve false para messageType vazio ou deviceType vazio. Para `NEW_FIRMWARE_CAMERA`, devolve o inverso de `p.g(deviceType)`; `p.g` é true apenas quando `EnumDeviceType.fromType(deviceType)==MER_CAMERA`. Para os restantes tipos, devolve true apenas para a whitelist de `p.i()`: NEW_CLIENT_NOTIFY, MONTHLY_REPORT_NOTIFY, NEW_FIRMWARE, NEW_FIRMWARE_DOWNLOAD, NEW_FIRMWARE_DOWNLOAD_FAILED, SECURITY_DATABASE_UPDATE, SECURITY_ALERT, PARENTAL_INSIGHT_WEBSITE, IOT_CLIENT_ALERT, DECO_NEW_FIRMWARE, HALO_NEW_FIRMWARE, AUTO_UPGRADE, USAGE_ALERT, NEW_DEVICE_ALERT, KNOWN_DEVICE_ALERT e IN_APP_MARKETING. CAMERA_MOTION e CAMERA_PERSON_DETECTED não pertencem a essa whitelist.
- Em `Lgm1/f.b(RemoteMessage)`, quando `p.h()` devolve false, o handler chama `vq1/a$a.m(RemoteMessage)`, que encaminha para `TapoFirebaseMessagingService.t(RemoteMessage)`; depois constrói também um `CloudMessageBean` MERCUSYS a partir de `msgId`, `msgType`, `time`, `content`, `title`, `networkname` e `deviceId`. Logo, para mensagens de movimento/pessoa que usem os message types já identificados e deviceType MERCUSYS, o parser Tapo legado é chamado antes de o handler MERCUSYS completar o processamento. O caso especial `NEW_FIRMWARE_CAMERA` é tratado separadamente.
- **Campos de evento disponíveis no parser legado:** `TapoFirebaseMessagingService.t()` lê `deviceId`, `uuid`, `localTime`, `relatedEventId`, `repeatedEventTag`, `record_id`, `msgType`, `time`, `hasCloudVideo`, `category`, além de `msgId`, title/content, alias, etc. `record_id) é convertido para inteiro e guardado como `recordIndex` (default -1); `hasCloudVideo` tem default true salvo valor explícito "false". Estes campos são candidatos úteis para correlação, mas não foi provado que `uuid`, `relatedEventId` ou `recordIndex` sejam identificadores de gravação SD da MC210. A classe MERCUSYS `CloudMessageBean` mais simples não preserva todos estes campos; a estrutura Tapo `CloudMessageBean` sim.
- O parser legado constrói o modelo Tapo, chama `y(bean)` e, salvo um ramo especial, termina por chamar `gj/c.j(bean)` e eventualmente `gj/c.m(RemoteMessage)`. O método `y()` é sincronizado, contém lógica de notificação/UI e não chama directamente `TPHomeLoadingManager.D()`, `TPIoTClientManager.e4()/x2()`, Thing list ou motor SD nos métodos extraídos. A implementação de `gj/c`, `x(bean)` e o dispatch de tipos de notificação ainda precisam de ser seguidos para excluir caminhos indirectos.
- O handler base `Lgm1/a.a(bean,online,foreground)` apenas chama `MeshMessageRepository.G(true)` quando a condição de foreground/estado de mesh se verifica. Não é refresh de câmaras. O handler de câmara está efectivamente injectado no conjunto FCM, conforme Run34, e o encaminhamento para o parser legado está agora confirmado por invokes.
- **Conclusão Run52:** as notificações CAMERA_MOTION/CAMERA_PERSON_DETECTED são encaminhadas para o parser legado Tapo, que preserva identificadores de evento potencialmente valiosos. Ainda não existe evidência de que este caminho actualize a lista de dispositivos ou inicie exportação SD. A oportunidade imediata é estudar os campos FCM e o dispatch de notificação; o caminho de materialização headless da MC210 permanece separado.
- Sem pedido cloud, sem ThingDevice/ALCameraDevice MC210 materializado, sem valor `RECORD_DOWNLOAD`, sem PoC/APK ou teste Pixel. Fallback Accessibility 0.11.11 e os dois testes end-to-end confirmados mantêm-se.

#### Próxima etapa — Run 53
- Extrair a implementação de `gj/c` (métodos `j()` e `m()`) e todos os callbacks; extrair `TapoFirebaseMessagingService.x(CloudMessageBean)` e os ramos de `y()` que o chamam, para fechar o destino de `uuid`, `relatedEventId`, `recordIndex` e `hasCloudVideo`.
- Extrair `EnumNotificationMsgType`/mapeamentos relevantes e os métodos de `Lgm1/f`/base `Lfh/c` que decidem notificação, para confirmar se motion/person resulta em notificação local, deep link ou outro serviço.
- Procurar se o dispatch chama algum repositório de playback/CloudVideo, mas manter separados os eventos CloudVideo e SD. Só associar um campo a uma gravação SD se houver consumidor concreto ou teste real.
- Não mexer no fallback de Accessibility nem no motor SD até a correlação estar sustentada por dados.

- Lançamento Run53: commit do workflow `c42fcb6bdbcf546c6714543e4f59cd4ea409de08` (workflow blob SHA `cd7b1690bc41f828e50d5f3cd8545e57621ef357`) originou Run `51984782513`, número 53, push, estado queued. Job e artefacto por confirmar. Alvos: `gj/c`, `TapoFirebaseMessagingService.x/y`, dispatch de notificações e enum de tipos; objectivo: identificar consumidores de `uuid`, `relatedEventId`, `recordIndex` e `hasCloudVideo` e excluir/investigar caminhos indirectos para playback.


#### Run 53 — parser legado FCM e dispatch de notificações (27-12-2026)
- Run `51984782513`, número 53, head SHA `c42fcb6bdbcf546c6714543e4f59cd4ea409de08`; Job `160729236397`: completed/success.
- Artefacto `17926099553`, `mc210-run53-audit.zip`, 809.713 bytes; SHA-256 `7abc70eeafbdd5af5cd4e0827baada3bc183f562a80576651a538c2ac701a2fb`, confirmado localmente. Ficheiro `/mnt/data/mc210-run53-audit.zip`. Oito ficheiros; 17 DEX, 524 classes seleccionadas, 15.753 callsites, 84.594 linhas de métodos. Análise estática.
- `TapoFirebaseMessagingService.t(RemoteMessage)` constrói o modelo Tapo `CloudMessageBean` com `deviceId`, `uuid`, `localTime`, `relatedEventId`, `repeatedEventTag`, `recordIndex` (parse de `record_id`, default -1), `hasCloudVideo` (false apenas quando valor textual é exactamente `false`), `category` e restantes metadados. O modelo mantém estes campos, mas a sua presença não prova semântica SD.
- O dispatch observado em `t()` chama `y(bean)`, depois `gj/c.j(bean)`; quando o predicado devolve true, chama `gj/c.m(RemoteMessage)`. A implementação de `gj/c` não foi incluída no artefacto Run53, apesar de os callsites estarem presentes. Não concluir que o processamento termina na notificação.
- `TapoFirebaseMessagingService.y(bean)` é sincronizado e contém ramos de notificações locais. Para o ramo que cria PendingIntent de notificação, inclui `messageType`, `messageId`, `timestamp`, `deviceId`, `uuid` e `hasCloudVideo`; não inclui `relatedEventId` nem `recordIndex` nesse Intent. Também consulta `NotificationUtils` e estado de dispositivos para decidir a apresentação. Não foi encontrada chamada directa ao motor SD.
- `TapoFirebaseMessagingService.x(bean)` descarrega apenas `imgUrl` para a imagem da notificação e encaminha o resultado para a apresentação. Não é o downloader de gravações.
- `recordIndex` e `relatedEventId` não têm ainda consumidor playback/SD provado. `uuid` e `hasCloudVideo` chegam ao Intent de notificação; é necessário seguir os destinos da classe de clique/dispatch para determinar se abrem CloudVideo, playback local ou apenas detalhe de notificação.
- **Conclusão:** Run53 fechou a construção e parte do dispatch do modelo FCM, mas deixou por extrair a classe central `gj/c` e os consumidores dos extras. Não há evidência nesta run de ligação FCM→motor SD nem de equivalência entre identificadores FCM e IDs de clips SD.
- Sem pedido cloud real, sem valor `RECORD_DOWNLOAD` da MC210, sem PoC/APK ou teste Pixel. Fallback Accessibility 0.11.11 e os dois testes end-to-end confirmados mantêm-se.

#### Próxima etapa — Run 54
- Extrair integralmente `Lgj/c;` e quaisquer classes internas `Lgj/c$*`, incluindo todos os métodos, campos, inicializadores estáticos e callsites; a ausência desta classe no dump Run53 é a lacuna principal.
- Extrair e seguir `NotificationClickActivity`, `NotificationClickHandleEventActivity`, `NotificationUtils`, `a2` e handlers de Intent/PendingIntent para os extras `uuid`, `hasCloudVideo`, `messageId`, `timestamp`, `deviceId`, além de pesquisar consumidores de `relatedEventId` e `recordIndex` em todos os DEX.
- Determinar se os ramos FCM para CAMERA_MOTION/CAMERA_PERSON_DETECTED entram em detalhe de notificação, CloudVideo ou playback SD; procurar invokes concretos a CloudVideoRepository, PlaybackClipPlayViewModel, SnapshotBean, Lwn/s.h e GetDownload.
- Não alterar o fallback nem o motor SD antes de existir uma ligação técnica demonstrada.


- Lançamento Run54: workflow expandido no commit `08a89fc6b242fb47e8e5693ea1a4ac5e7c8d9f61` (workflow blob SHA `07d0c70e77c1cbfe8d4d30a919950d2f060eb947`); Run `52103980134`, número 54, push, queued na primeira confirmação. Alvos adicionados: classe `gj/c` e classes internas; destinos de PendingIntent/NotificationClick; consumidores de `uuid`, `hasCloudVideo`, `relatedEventId` e `recordIndex`; referências a CloudVideo e playback SD.


#### Run 54 — análise do dispatch legado e descoberta das actividades de clique (27-12-2026)
- Run `52103980134`, número 54, head SHA `08a89fc6b242fb47e8e5693ea1a4ac5e7c8d9f61`; Job `161111248092`: completed/success.
- Artefacto `17974380962`, `mc210-run54-audit.zip`, 813.468 bytes; SHA-256 `890cd2cd0e07ea77248f6169f90f533f664d882da61c345d78169ba40dcd8a9f`, confirmado localmente. ZIP com 8 ficheiros; 17 DEX, 525 classes seleccionadas, 15.754 callsites, 84.594 linhas de métodos.
- Correcção: `Lgj/c;` é um helper de notificações críticas, não o dispatcher geral. `j(CloudMessageBean)` lê `extData` através de `z81/f` e devolve `isCritical`; `m(RemoteMessage)` apenas regista metadados (messageId, collapseKey, priority, ttl, messageType, senderId, sentTime, from/to, notification e data). Não chama CloudVideo, playback ou motor SD.
- Os callsites de `TapoFirebaseMessagingService` revelam duas actividades de clique: `com.tplink.iot.view.notification.NotificationClickActivity` e `NotificationClickHandleEventActivity`. A primeira contém método `X9(Context,CloudMessageBean)` e obtém provider MERCUSYS `vq1/a$a`; ambas aparecem no DEX classes2. A classe MERCUSYS separada `com.tplink.mercusys.component.notification.view.NotificationClickActivity` surge em classes6 e também usa `vq1/a$a`.
- `NotificationClickHandleEventActivity` tem callsites para `CloudVideoDevicesResultV2`, `ALCameraDevice.setCloudIoTDevice`, `CommonCameraRepository.o3()`, `CameraComponent.isSupportPlaybackV6()`, `CloudVideo`/Activity e contexto IoT. É uma pista de encaminhamento para conteúdo de vídeo/eventos, mas não prova que o evento FCM MC210 passe por esse fluxo, nem que seja SD em vez de CloudVideo.
- O dump Run54 não incluiu os métodos completos das actividades acima, apesar de as referências surgirem nos callsites. A selecção de classes ficou incompleta para o objectivo desta auditoria. Não é legítimo inferir a semântica de `uuid`, `relatedEventId` ou `recordIndex` a partir destes callsites isolados.
- **Conclusão:** a classe `gj/c` fica excluída como ponte para playback; a próxima auditoria deve extrair integralmente as duas actividades Tapo, a actividade MERCUSYS, os seus callbacks/listeners e os métodos que constroem CloudVideo/Playback. A possibilidade de caminho CloudVideo não substitui nem prova o motor SD.
- Sem pedido cloud real, sem valor `RECORD_DOWNLOAD` da MC210, sem PoC/APK ou teste Pixel. Fallback Accessibility 0.11.11 e os dois testes end-to-end confirmados mantêm-se.

#### Próxima etapa — Run 55
- Extrair todas as classes em `com.tplink.iot.view.notification`, `com.tplink.mercusys.component.notification` e listeners associados; em particular `NotificationClickActivity`, `NotificationClickHandleEventActivity`, MERCUSYS NotificationClickActivity e callbacks referidos nas lambdas.
- Seguir os extras `uuid`, `hasCloudVideo`, `msgId/messageId`, `time/timestamp`, `deviceId`, `relatedEventId`, `recordIndex` até aos pontos de consumo e identificar chamadas a CloudVideoRepository, PlaybackClipPlayViewModel, SnapshotBean, `Lwn/s.h` e GetDownload.
- Distinguir explicitamente fluxo CloudVideo/HLS de exportação SD. Não alterar APK/fallback antes de existir uma sequência concreta de chamadas e parâmetros obrigatórios.

- Lançamento Run55: workflow ampliado pelo commit `9b05e3f982c646a817ce8b89097dfbea9b75f7b0`, workflow blob SHA `42c208d7ae2a1afda6fdcbbe10385430e264bba3`. Run `52104640863`, número 55, push, queued na primeira confirmação. Alvos: extracção integral das actividades Tapo/MERCUSYS de clique em notificações, respectivos callbacks/listeners e ramos CloudVideo/playback.


#### Run 55 — encaminhamento das notificações MERCUSYS e actividade de clique Tapo (27-12-2026)
- Run `52104640863`, número 55, head SHA `9b05e3f982c646a817ce8b89097dfbea9b75f7b0`; Job `161113410251`: completed/success. Checkout, verificação do APKM, extracção e upload concluídos.
- Artefacto `17973939723`, `mc210-playback-request-transport-audit`, 890.033 bytes; digest GitHub SHA-256 `527263f3bdc0a3787f6b42cae39488136a94a86ecdf1f5c443c921f38eea3b32`, confirmado localmente. Ficheiro `/mnt/data/mc210-run55-audit.zip`. Oito ficheiros; 17 DEX, 623 classes seleccionadas, 15.754 callsites e 12.626.901 bytes descomprimidos. Análise estática.
- **Percurso de clique MERCUSYS confirmado:** `com.tplink.mercusys.component.notification.view.NotificationClickActivity.la()` lê os extras e chama `S9()`. Para mensagens em que `mercusys.util.p.h(messageType,deviceType)` devolve false, converte `NotificationMessageBean` através de `mercusys.util.p.a()` para Tapo `CloudMessageBean`, e encaminha por `com.tplink.iot.view.notification.a2.b()`. O predicado previamente descodificado em Run52 faz com que `CAMERA_MOTION` e `CAMERA_PERSON_DETECTED` de uma câmara MERCUSYS sigam este ramo legado Tapo.
- A conversão `mercusys.util.p.a()` copia explicitamente `uuid`, `relatedEventId`, `recordIndex`, `localTime`, `hasCloudVideo`, `deviceId`, `messageType`, timestamp/messageId, categoria e outros campos. Portanto, estes campos sobrevivem à fronteira MERCUSYS→Tapo no modelo em memória. Isto não prova que cada campo seja propagado para o Intent final nem que seja um identificador SD.
- `a2.b(Activity,CloudMessageBean)` usa um switch sobre `EnumMsgSubscribeType`/mapeamento `a2$a`; contém ramos que instanciam `NotificationClickHandleEventActivity` e um ramo que chama `a2.i()`, que define essa Activity e copia extras. O artefacto mostra o destino e os ramos, mas o relatório de disassembly não descodifica os destinos individuais do packed-switch; não atribuir ainda semântica de ramo aos valores ordinais 4/10 (CAMERA_MOTION/PERSON_DETECTED) sem decodificar a tabela DEX ou confirmar por teste.
- **Recepção na actividade Tapo:** `NotificationClickHandleEventActivity.onCreate()` lê `fcm_device_id`, `fcm_event_time`, `notification_msg_type`, `fcm_uuid`, `fcm_has_cloud_video`, `msg_id`, `fcm_robot_record_index`, além de deviceId/summaryDate/extData e outros extras; normaliza deviceId para MD5 e chama `Af()` para processar o evento. A Activity é um ponto de entrada de UI por clique, não um serviço de execução headless.
- **Caminho CloudVideo concreto identificado:** métodos da Activity consultam `CloudVideoRepository`/resultados `CloudVideoDevicesResultV2` e modelos `com.tplink.libiotcloud.bean.cloudvideo.Activity`, `Event`, `EventData`, `VideoBean` e `Snapshot`. `Se(Activity, cloud Activity, deviceId)` verifica `Event.data.video` e `VideoBean.streamUrl`; quando disponível, cria Intent para uma página de playback KASA e passa `cloud_video_m3u8`, duração, timestamp, UUID da Activity e snapshot. Isto é reprodução CloudVideo/HLS, não exportação de gravação SD.
- A Activity também verifica estado SD (incluindo consulta de estado e navegação para StoreManageActivity em certos casos) e capacidades do CameraComponent, incluindo `isSupportPlaybackV6()`; tais referências não são o motor de exportação. A lista de callsites da Activity não revelou invoke directo para `PlaybackClipPlayViewModel`, `SnapshotBean` SD, `Lwn/s.h` ou GetDownload. A ausência nestes callsites não exclui chamadas indirectas ainda não analisadas, mas não há prova de ponte para o motor SD.
- **Conclusão Run55:** está demonstrada a ponte MERCUSYS→modelo Tapo→Activity de clique e está identificado um percurso de CloudVideo/HLS dentro do handler de eventos. Ainda falta mapear sem ambiguidade os ramos de `a2.b` para CAMERA_MOTION/PERSON_DETECTED, provar se o UUID FCM é correlacionado com Activity/CloudVideo, e separar definitivamente o caminho CloudVideo do pedido SD. Não assumir que o percurso de clique representa o processamento automático da notificação em background.
- Sem pedido cloud real, sem ThingDevice/ALCameraDevice MC210 materializado por este percurso, sem valor `RECORD_DOWNLOAD` real, sem PoC/APK ou teste Pixel. Fallback Accessibility 0.11.11 e os dois testes end-to-end confirmados mantêm-se intactos.

#### Próxima etapa — Run 56
- Decodificar os `packed-switch-payload` da classe `com.tplink.iot.view.notification.a2$a` e os respectivos offsets-alvo em `a2.b()`, para associar inequivocamente CAMERA_MOTION e CAMERA_PERSON_DETECTED aos ramos de Intent e confirmar se ambos chamam `a2.i()`/NotificationClickHandleEventActivity.
- Extrair e seguir integralmente os métodos de `NotificationClickHandleEventActivity` que recebem `fcm_uuid`/timestamp e consultam `CloudVideoRepository`: em especial `Af`, `onCreate`, `Ze`, callbacks de ActivityResponse/CloudVideoDevicesResultV2 e métodos que chamam `Se`. Determinar se o UUID FCM é usado como UUID de CloudVideo, como filtro de consulta ou apenas telemetria.
- Inspeccionar a construção dos parâmetros de consulta CloudVideo (deviceId, eventTime, UUID, paginação, janela temporal) e o retorno `ActivityResponse`; não confundir o UUID de evento com o identificador SD `SnapshotBean.fileId`.
- Fazer uma pesquisa negativa/positiva explícita de chamadas a `PlaybackClipPlayViewModel`, `SnapshotBean`, `Lwn/s.h`, `GetDownloadParams/Request` e callbacks do motor SD a partir de todos os métodos desta Activity e das lambdas/callbacks.
- Só depois desta correspondência considerar a via de materialização headless; não alterar o fallback de Accessibility nem afirmar integração SD funcional.


#### Continuação após Run 55 — Run 56
- Releitura do artefacto Run55 identificou que `NotificationClickHandleEventActivity.Af()` é o handler efectivo invocado depois do clique e que a Activity contém múltiplos callbacks relacionados com SD status e CloudVideo. A mera existência de `getSdCardStatus`/métodos de estado não equivale a exportação; a pesquisa negativa directa no conjunto de callsites ainda não encontrou `Lwn/s.h`, `PlaybackClipPlayViewModel` ou GetDownload.
- O método `a2$a.<clinit>()` associa explicitamente `CAMERA_MOTION` ao valor switch 4 e `CAMERA_PERSON_DETECTED` ao valor 10. Contudo, o output Androguard da Run55 mostra apenas as chaves dos `packed-switch-payload`, sem os offsets-alvo; por isso a associação dos dois tipos aos ramos de Intent ainda não foi fechada.
- Lançamento Run56: workflow ampliado no commit de correcção `255be36ec2bcf8f45bf5cc166d295ab55e45ec44` (workflow blob SHA `87ae783605fb67904625a03b38f195e5e5932c63`). Acrescenta extracção DEX focada de `a2`, `a2$a`, `NotificationClickHandleEventActivity` e classes internas, enum `EnumMsgSubscribeType`, parser MERCUSYS e actividade de clique; regista operandos brutos de instruções e callsites CloudVideo/SD para descodificar os destinos dos packed-switches.
- Objectivos: (1) obter targets absolutos/relativos dos packed-switches de `a2.a()` e `a2.b()`; (2) mapear inequivocamente os valores 4/10; (3) seguir `Af()` e callbacks para confirmar se motion/person pedem CloudVideo, playback SD, estado SD ou apenas navegação; (4) verificar propagação efectiva de `uuid`/recordIndex; (5) produzir pesquisa explícita de chamadas ao motor SD. Não alterar APK/fallback e não afirmar integração sem teste Pixel.

- Correcção operacional da Run56: o primeiro commit do workflow `1d2c7282b5fe9a25baba53fefc27ba05a9a88abf` continha uma string de caminhos de artefacto malformada. O commit `8c5deeab847ba8632ed30591e97c0285584e25e7` ainda não corrigiu o literal; a Run57 (`52116778141`) terminou em failure antes de criar jobs, sem análise executada. A sintaxe foi corrigida com quebras de linha YAML reais no commit `1bce71944fc3cbf70ea284ffd213be9972918f7c` (workflow blob SHA `151febb726057946d0031232c09f2356893349d8`), que originou a Run58 (`52116815275`), actualmente in_progress. A Run56 (`52116686448`) continua também in_progress, mas usa o commit anterior e não é a execução de referência para o artefacto focado. Usar a Run58 para a análise final; se a Run56 falhar no upload, classificar como falha de configuração de artefacto, não falha da auditoria DEX.


#### Runs 56–58 — falhas e correcção confirmada (27-12-2026)
- Confirmação final dos estados via GitHub Actions: Run56 `52116686448`, Job `161151814913`: failure; Run57 `52116778141`: failure antes de criar jobs (jobs=[]); Run58 `52116815275`, Job `161152231845`: failure.
- Runs56 e 58 completaram com sucesso checkout, verificação/extracção do APKM e passo base `Extract playback request contracts and transport internals`. Ambas falharam no passo `Decode notification event switch and focused playback dispatch`; upload do artefacto foi skipped. A leitura dos logs completos confirmou o mesmo erro nas duas: `NameError: name 'dexp' is not defined. Did you mean: 'dex'?`, na linha que cria o registo de callsite.
- Run57 não executou análise: terminou antes da criação de job, mantendo-se classificada como falha de configuração/arranque.
- Correcção aplicada ao workflow `.github/workflows/mc210-playback-request-transport-audit.yml`: referência incorrecta `dexp.name` substituída por `dexpath.name`, consistente com a variável do ciclo DEX. Commit de correcção: `2050c4ee09206cfbe530a6d80142c5daf8e8ec17`; blob SHA workflow `501bed3fca7ce2a561a7b357a2a6d1dd97a18338`.
- Resultado: a falha comum das Runs56/58 está corrigida no código do workflow, mas a auditoria focada ainda não foi validada por uma nova execução bem-sucedida. Não existe artefacto focado destas três runs; não usar os seus resultados como análise concluída. A extracção base bem-sucedida continua válida apenas para o conteúdo que efectivamente gerou no passo base.
- Nenhuma alteração ao APK, motor SD ou fallback Accessibility. Próximo passo: confirmar o disparo da execução após o commit de correcção; se não for desencadeada automaticamente na branch feature, usar o mecanismo disponível de execução de workflow ou ajustar explicitamente o trigger, sem criar um commit vazio. Depois obter artefacto, verificar checksum e descodificar os destinos dos switches e os callsites.

- A correcção originou automaticamente a Run59 `52117493595` (workflow `MC210 Playback Request and Transport Audit`), Job `161154409824`, commit head `2050c4ee09206cfbe530a6d80142c5daf8e8ec17`. Estado observado imediatamente após o disparo: `in_progress`; setup concluído, checkout em curso, passos de extracção/análise/upload pendentes. Esta é a execução de validação da correcção; aguardar conclusão antes de considerar o problema resolvido.


#### Runs 56–58 — falhas da auditoria focada e correcção (27-12-2026)
- Run56 `52116686448`, Job `161151814913`: verificação APKM, extracção base e auditoria de contratos/transporte concluíram; falhou no passo focado. O traceback termina em `NameError: name 'dexp' is not defined. Did you mean: 'dex'?`. Upload foi ignorado.
- Run57 `52116778141`: falhou antes de criar jobs; sem execução de análise.
- Run58 `52116815275`, Job `161152231845`: workflow YAML/caminhos de artefacto corrigidos; repetiu o NameError no passo focado. Os passos base concluíram, mas não houve artefacto focado.
- Diagnóstico: falha determinística do script de auditoria, não evidência de falha do APKM, do motor SD ou do código MC210 Alert.
- Correcção aplicada: após construir o objecto `dex=DEX(...)`, declarar também `dexp=dex` para satisfazer a referência que o traceback identifica. Commit: `bcc6467253d05fa2f1d8d206708fc1a49a2cc85d`. Esta alteração no workflow desencadeia nova execução push; validar o resultado e o artefacto antes de tirar conclusões sobre os packed-switches.
- As Runs 56–58 não produziram conclusões novas sobre o dispatch; manter em aberto o mapeamento dos targets 4/10, propagação do UUID e pesquisa de chamadas SD indirectas. Não alterar APK nem fallback Accessibility.

- Nova execução após correcção: **Run 60 `52117556716`**, Job `161154611854`, commit `bcc6467253d05fa2f1d8d206708fc1a49a2cc85d`; estado observado na consulta inicial: `queued`. Aguardar conclusão e recolher logs/artefacto; não classificar como sucesso antecipadamente.


#### Actualização de estado — Runs 59–60 (27-12-2026)
- Consulta fresca à lista de Actions confirmou: Run59 `52117493595`, head `2050c4ee09206cfbe530a6d80142c5daf8e8ec17`, e Run60 `52117556716`, head `bcc6467253d05fa2f1d8d206708fc1a49a2cc85d`, ambas permanecem `in_progress`; não podem ser classificadas como falhadas nem bem-sucedidas neste momento.
- Jobs: Run59 Job `161154409824`; Run60 Job `161154611854`. Em ambas, setup, checkout e verificação/extracção base do APKM concluídos; o passo `Extract playback request contracts and transport internals` estava em execução, e o passo focado e upload ainda pendentes.
- Run59 corrige a ocorrência `dexp.name` para `dexpath.name`. Run60 acrescenta ainda `dexp=dex` após `dex=DEX(dexpath.read_bytes())`, como compatibilidade explícita com a referência anterior. A Run60 é a execução mais recente e contém ambas as protecções; evitar duplicar trabalho e aguardar a sua conclusão antes de abrir nova execução.
- As Runs56 e 58 falharam no passo focado por NameError; Run57 falhou antes de criar job. Nenhuma destas três produziu o artefacto focado. As Runs59–60 ainda não produziram conclusão/artefacto na última consulta.
- Nenhuma alteração ao APK, motor SD ou fallback Accessibility. Próximo passo: monitorizar Run60, recolher logs se falhar; se concluir, descarregar o artefacto, validar SHA-256 e analisar os destinos dos switches e callsites. A Run59 é redundante, mas acompanhar até estado terminal para documentar.


#### Runs 59–60 — auditoria focada concluída; resultados (27-12-2026)
- Run59 `52117493595`, Job `161154409824`, commit `2050c4ee09206cfbe530a6d80142c5daf8e8ec17`: completed/success. Todos os passos, incluindo auditoria focada e upload, concluíram.
- Run60 `52117556716`, Job `161154611854`, commit `bcc6467253d05fa2f1d8d206708fc1a49a2cc85d`: completed/success. Todos os passos, incluindo auditoria focada e upload, concluíram.
- Artefacto Run60 `17979562383`, 1.021.470 bytes, digest SHA-256 GitHub e verificado localmente: `221c06bab7836a0c0778977190768097ba480713e6dc17d7edb89d2f5ebadb0a`; ficheiro local de análise `/mnt/data/mc210-run60-audit.zip`. ZIP contém 10 ficheiros, incluindo `focused/notification-switch-and-dispatch.txt` (1.670.759 bytes; texto com separadores literais `\\n`, normalizados localmente para leitura) e `focused/sd-cloudvideo-callsites.json` (1.283 bytes). 17 DEX; 623 classes selecionadas; 15.754 callsites base; 94.503 linhas no disassembly base.
- A auditoria focada seleccionou `NotificationClickHandleEventActivity` e classes internas, `a2`, `a2$a`, enum `EnumMsgSubscribeType`, parser MERCUSYS e click activity. A conversão MERCUSYS→Tapo e a propagação de `uuid`, `relatedEventId`, `recordIndex`, `localTime`, `hasCloudVideo`, `deviceId`, tipo e messageId foram já observadas no parser/conversor (Run55/56).
- O disassembly da Run60 confirma que `a2.a(Intent,CloudMessageBean)` usa a tabela `a2$a.a` e vários `packed-switch`; o método auxiliar `a2.c(Activity,EnumMsgSubscribeType,CloudMessageBean)` contém um segundo dispatcher para páginas de reprodução já abertas. A tabela estática associa CAMERA_MOTION ao valor 4 e CAMERA_PERSON_DETECTED ao valor 10. **Os targets concretos dos switches ainda não podem ser atribuídos:** o relatório da Run60 inclui os nomes/chaves dos payloads, mas Androguard devolveu `OPERANDS=[]` para `packed-switch-payload` e o script não registou os bytes crus. Não inferir o ramo 4/10 a partir da ordem ou dos valores das chaves.
- Pesquisa de callsites focada nas classes da Activity e inner classes produziu quatro ocorrências: três chamadas a `CloudVideoRepository.n3(ActivitiesDeleteRequest.Activity)` (eliminação/gestão de actividade) e uma a `CloudVideoRepository.t3(Activity)`; **nenhum callsite directo** para `PlaybackClipPlayViewModel`, `Lwn/s.h`, `GetDownloadParams/Request`, `Lpc1/j0` ou `Lpc1/f0` foi encontrado neste âmbito. Isto sustenta que o handler de clique não chama directamente o motor SD, mas não exclui uma chamada indirecta em classes externas ainda não seguidas.
- `NotificationClickHandleEventActivity.Af()` é um handler pós-clique de 0xEAA bytes, com guarda de execução única, verifica actividade não terminada, regista tipo/MD5/UUID FCM, resolve `EnumMsgSubscribeType`, verifica dispositivo existente via `TPIoTClientManager.P1`, aplica limites temporais/estado e consulta CameraComponent/estado. Inclui ramo específico RING_EVENT e navegação/playback; não é serviço headless. A análise anterior confirmou a janela de 60 s e dependência de dispositivo previamente materializado. O fluxo exige contexto global já preparado e Activity viva.
- **Conclusão provisória:** o percurso de notificação por clique é uma rota de navegação/reprodução CloudVideo/estado de câmara, não a ponte directa para exportação SD. A arquitectura headless deve materializar conta/câmara/CameraComponent e invocar o motor SD independentemente deste click handler. Não alterar APK nem fallback Accessibility.

#### Run 61 — descodificação binária dos packed-switches (27-12-2026)
- Commit workflow `aa739d3d458b2b46dece0bf421f5cd450e23fa5e` acrescenta ao disassembly os bytes crus de instruções `packed-switch`/payload, protegidos por try/except, para permitir calcular os targets exactos e associar CAMERA_MOTION (4) e CAMERA_PERSON_DETECTED (10) aos ramos de `a2.a()`.
- Run61 `52135346760`, Job `161211521411`, trigger push, foi criada e estava `queued` na última consulta. Aguardar resultado; não abrir nova run até conhecer o artefacto ou o traceback.


### 13.46.1 — Run 61: descodificação exacta do encaminhamento motion/person (27-12-2026)

**Execução e artefacto**
- Workflow `.github/workflows/mc210-playback-request-transport-audit.yml`; commit analisado `aa739d3d458b2b46dece0bf421f5cd450e23fa5e`.
- Run `52135346760`, Job `161211521411`: completed/success; passos de extracção, análise focada e upload concluídos.
- Artefacto `mc210-playback-request-transport-audit`, ID `17985294764`, 1 023 280 bytes; digest GitHub e SHA-256 local `7948492de66486f32510b0af9ada2b5713df46a780fe0b02869e5104d22ad90e`.
- ZIP descarregado para `/mnt/data/mc210-run61-audit.zip`, extraído em `/mnt/data/mc210-run61-audit/`. Ficheiro focado original usa separadores `\\\\n`; normalizado localmente para `focused/normalized.txt` antes de interpretar offsets. O campo RAW não estava vazio: a primeira leitura não tinha normalizado os separadores; a leitura corrigida contém os bytes crus dos switches/payloads.
- Auditoria estática DEX, sem execução da app, sem chamadas cloud e sem teste Pixel.

**Descodificação do switch — função `a2.a(Intent, CloudMessageBean)`**
- A tabela `a2$a.<clinit>()` associa `CAMERA_MOTION` ao valor 4 e `CAMERA_PERSON_DETECTED` ao valor 10.
- O switch em offset DEX `0x20` referencia payload em `0x104`; a associação dos payloads foi calculada usando o offset relativo DEX em code units (duas vezes o offset de bytes apresentado pelo disassembler).
- No payload, as chaves 4 e 10 convergem ambas no target relativo `0x6e`; somado ao PC do switch, o destino é o bloco de offset `0xfc`, que chama `a2.g(Intent, CloudMessageBean)`.
- Este helper integra a preparação dos extras de evento para o Intent; o percurso também copia dados como deviceId e timestamp. Não confundir o helper de Intent com o motor SD.

**Descodificação do switch — função `a2.b(Activity, CloudMessageBean)`**
- O switch principal em offset `0x52` referencia payload em `0x2a0`, com chaves de 1 a 132.
- As chaves 4 e 10 têm target relativo `0xdd`; somado ao PC do switch, o destino é o bloco de offset `0x20c`.
- O bloco verifica se a Activity actual é `VideoPlayV3Activity` e, nesse caso, confirma se corresponde ao mesmo deviceId; se já estiver a reproduzir a mesma câmara, evita abrir uma segunda Activity.
- Caso contrário, o fluxo segue para o bloco `0x254`, configura o Intent para `NotificationClickHandleEventActivity`, chama `a2.g(Intent, CloudMessageBean)` e devolve o Intent.
- Assim, o destino dos eventos motion/person foi resolvido sem inferência baseada apenas nos nomes dos métodos: ambos são encaminhados para `NotificationClickHandleEventActivity`, salvo a condição de reprodução já activa para o mesmo dispositivo.

**Conclusão e limites**
- Run61 fecha o mapeamento enum → switch → helper de Intent → destino da Activity para `CAMERA_MOTION` e `CAMERA_PERSON_DETECTED`.
- A actividade é um ponto de entrada UI. A auditoria Run60 já não encontrou nela callsites directos para `PlaybackClipPlayViewModel`, `Lwn/s.h`, `SnapshotBean` ou `GetDownload*`; portanto, não há evidência de que este dispatch de notificação chame directamente o motor SD ou possa ser usado como entrada headless.
- Não alterar a app nem o fallback Accessibility com base neste resultado. A arquitectura continua a exigir inicialização independente do runtime IoT e construção válida do contexto da MC210 antes de invocar o motor SD.

**Run seguinte — auditoria ampliada do runtime mínimo**
- Actualizado `.github/workflows/mc210-sd-runtime-minimal-sequence-audit.yml` para incluir as classes de encaminhamento FCM/MERCUSYS/Tapo, `a2`, `NotificationClickHandleEventActivity`, modelos de notificação e os métodos/callsites relevantes de `TPIoTClientManager`, `TPCameraDeviceContext`, `CommonCameraRepository`, `CameraAPIRepository`, `PlaybackClipPlayViewModel.z2` e `Lwn/s.h`.
- Commit que dispara a execução: `24ae3d4e2de9d4f1a1971ade5fe457d276e7910f`.
- A execução automática deve ser confirmada pela API GitHub; não assumir que começou ou terminou sem consultar run/job/artifact.
- Objectivo: obter, num só grafo, a sequência de inicialização e materialização headless, a ligação do evento ao dispositivo/contexto, e eventuais dependências de Activity/UI. Distinguir callers reais de simples referências e preservar a prova negativa de ausência de chamada SD no dispatch de clique.
- Nenhuma alteração ao código da app, nenhuma APK nova, nenhuma execução do motor SD e nenhum teste Pixel nesta etapa.


### 13.46.2 — Run 62: sequência mínima de runtime IoT e cache de câmaras (27-12-2026)

**Execução e artefacto**
- Workflow `.github/workflows/mc210-sd-runtime-minimal-sequence-audit.yml`; commit `24ae3d4e2de9d4f1a1971ade5fe457d276e7910f`.
- Run `52136221678`, Job `161214332492`: completed/success; todos os passos, incluindo extracção do APKM, análise do grafo e upload, concluídos.
- Artefacto `mc210-sd-minimal-runtime-sequence-audit`, ID `17986862782`, 1 898 266 bytes; digest GitHub e SHA-256 local `4595b61513c31cabb50555f25a125b6b4e7a2e117b238ed4ec3a6608ccdc20db`.
- Descarregado para `/mnt/data/mc210-run62-audit.zip`, extraído em `/mnt/data/mc210-run62-audit/`. Conteúdo: classes alvo (19), métodos alvo (1 073), callers (1 500), referências de startup e relatório completo. Análise estática DEX, sem execução do SDK.

**FCM e encaminhamento**
- `AppFirebaseMessagingService.onMessageReceived(RemoteMessage)` é a entrada de serviço MERCUSYS.
- O parser Tapo `TapoFirebaseMessagingService.t(RemoteMessage)` lê explicitamente campos de dados FCM como `deviceId`, `uuid`, `summaryDate`, `localTime`, `relatedEventId`, `record_id` e `hasCloudVideo`, entre outros. Estes campos alimentam o modelo da notificação; não são, por si, prova de que `record_id`/UUID sejam o selector SD.
- A actividade `NotificationClickActivity.la()` lê o Intent, converte para `NotificationMessageBean` e chama `S9()`. Para eventos fora do predicado nativo MERCUSYS, `S9()` converte para `CloudMessageBean` e chama `a2.b()`, conforme a descodificação Run61.
- O percurso FCM/parsing e o percurso de clique estão separados do bootstrap do runtime IoT. Não foi demonstrado um call directo do serviço FCM para `W2()`, `PlaybackClipPlayViewModel.z2()` ou `Lwn/s.h()`.

**Materialização da câmara a partir da cache**
- `TPIoTClientManager.W2(connectivity, boolean)` chama `w4()`, percorre o mapa de dispositivos restaurados e chama `T4()` para materializar contextos.
- `w4()` usa o username cloud corrente para obter o namespace de cache; lê, entre outros, `only_camera_device_list` como `CameraDeviceCache`; reconstrói `ALCameraDevice`, indexa por deviceId MD5 e chama `U4()`.
- `U4()` delega em `V4(ALCameraDevice, TCAccountContext)`. `V4()` reutiliza um contexto existente quando aplicável ou instancia `TPCameraDeviceContext(TCAccountContext, ALCameraDevice)`, guarda-o no mapa de contextos e chama `G5()`.
- `G5()` cria/actualiza `hz0/wh` (camera client) associado ao contexto.
- `W2()` só prossegue se o username cloud não estiver vazio. A cache local, o `TCAccountContext` e o contentor IoT inicializado são pré-condições; não basta possuir o token AccountV2 na app MC210 Alert.
- O caller encontrado para `W2()` é `Ll90/d$f.run()`, tarefa de restauração da cache. O método obtém `h90/a` (account context), o `TPIoTClientManager` do contentor e chama `W2()` com o contexto de connectivity e estado da app.
- A execução desta tarefa como parte do ciclo de startup da MERCUSYS está indicada pelo nome/estrutura de tarefa, mas a ligação completa desde o registo de tarefas até à sua execução em cold start/FCM ainda precisa de ser fechada; não assumir que o FCM a executa.

**Refresh cloud vs restauração de cache**
- `v4(TCAccountBean, boolean)` chama `F5(TCAccountBean)`, inicia `TCMessagePushRepository.S()` e `u4(boolean)`; não chama directamente `W2()`.
- `d4/e4` são caminhos de refresh de lista online/offline e incluem operações de cloud/estado de conectividade. `e4` agrega várias operações Rx e callbacks; não é uma inicialização trivial que possa ser chamada sem os pré-requisitos do SDK.
- O método `TPIoTClientManager` constrói o MediaDevice a partir de `ALCameraDevice` através de `w1()`; o caminho de capacidade `RECORD_DOWNLOAD` continua dependente de `CameraComponent` com versão >=2 e da respectiva sincronização Thing. A existência de contexto por si só não garante capacidade remota nem motor pronto.
- A análise anterior identifica que o motor SD requer também um contexto IoT válido, cliente/canal, componente/capacidade, broker e sessão; o evento FCM deve ser correlacionado com o SnapshotBean SD real antes de invocar `Lwn/s.h()`.

**Conclusão Run62**
- Existe uma sequência oficial concreta de restauração local: account context → manager → cache por username → ALCameraDevice → TPCameraDeviceContext → CameraClient.
- Esta sequência pode reduzir a dependência de UI, mas está embebida no contentor e ciclo de vida da MERCUSYS. Ainda não há prova de que seja seguro/viável instanciar esse contentor numa app independente sem inicializadores e dependências globais.
- Não se deve copiar apenas `w4()`/ `V4()`: dependem de `h90/a`, `lt/b`, container DI, repos, cache serializada e estado global. A PoC anterior de executar código oficial via classloader falhou com `SecurityException`; não repetir esse método nem contornar isolamento.
- Não foi criado APK, não foi chamado motor SD e não houve teste Pixel nesta etapa.

**Run 63 — fecho do ciclo de vida e do gatilho de restauração**
- Workflow ampliado em `.github/workflows/mc210-sd-runtime-minimal-sequence-audit.yml` para incluir classes `Ll90/d`, tarefas de startup, registos de tarefa, serviços post-login, lifecycle MERCUSYS, receivers, FCM handlers `Lgm1/f/e`, factories `Lfm1/*` e callsites de `W2/w4/v4/u4/F5`, refresh, camera context e motor.
- Commit que dispara a próxima execução: `d88868220bd97d25656c1029d6a0a5c2d4a3211a`.
- Confirmar a Run pela API GitHub; não assumir que começou ou terminou sem verificar run/job/artifact.
- Objectivo: provar a cadeia real de registo/disparo de `Ll90/d$f`, saber se ocorre no processo iniciado por FCM e determinar os inicializadores mínimos/ordem de lifecycle necessários para construir o contexto headless. Identificar ainda se a app oficial cria contextos a partir de cache no processo secundário.


**Actualização da execução Run 63 (27-12-2026):**
- Run criada pela API GitHub: `52137177900`, workflow run_number 4, commit `d88868220bd97d25656c1029d6a0a5c2d4a3211a`.
- Job `161217413397`, estado confirmado `in_progress`; checkout concluído, extracção ainda pendente no momento da consulta.
- Ainda sem artefacto. Não assumir resultado até a execução terminar.



### 13.46.3 — Run 63: origem e registo da restauração da cache IoT (27-12-2026)

**Execução e artefacto**
- Workflow `.github/workflows/mc210-sd-runtime-minimal-sequence-audit.yml`; commit auditado `d88868220bd97d25656c1029d6a0a5c2d4a3211a`.
- Run `52137177900`, job `161217413397`: completed/success; extracção DEX, auditoria e upload concluídos.
- Artefacto `mc210-sd-minimal-runtime-sequence-audit`, ID `17986453446`, 1 985 694 bytes; digest GitHub e SHA-256 local `2915528085285bff791f209b02782b82d35cf8c01edff603e6e0d98bef4daae5`.
- ZIP descarregado para `/mnt/data/mc210-run63-audit.zip`, SHA-256 verificado localmente; extraído em `/mnt/data/mc210-run63-audit/`. Conteúdo: relatório DEX, 1 234 métodos alvo, 1 664 callers/callsites, classes alvo e referências do registry.
- Análise exclusivamente estática DEX. Não houve execução do SDK, pedidos cloud, APK nova ou teste no Pixel.

**Descoberta principal — registo real de RestoreCachedDeviceListTask**
- `Ll90/d.l(Application, lt/b)` é o inicializador `TapoAppContext.onCreate`. Chama `AppContext.l(...)`, inicializa `KasaUIModuleUtils.d(Application, container)`, cria e regista cinco tarefas no executor `gc/f`: `Ll90/d$e`, `Ll90/d$c`, `Ll90/d$g`, `Ll90/d$f` e `Ll90/d$d`; depois invoca `gc/f.m()` e `gc/f.b()`.
- `Ll90/d$f` é a tarefa identificada como `RestoreCachedDeviceListTask`. O seu método `run()` obtém o account context através de `Lfx0/a.h()`, resolve `TPIoTClientManager` a partir do contentor associado ao contexto via `Lqt/f.a(...)`, obtém o estado de connectivity via `Lcom/tplink/libbaseui/base/core/j.c()`, chama `TPIoTClientManager.W2(connectivity, AppContext.k())` e depois `Lll/c0.e().a()`.
- Isto fecha a ligação estrutural entre o inicializador `TapoAppContext`, o registo de `RestoreCachedDeviceListTask` no executor `gc/f` e a chamada de restauração `W2()`. A análise não descodificou ainda o comportamento interno de `gc/f.m()/b()` nem provou o instante/condições em que o executor dispara cada tarefa.
- O registry `AppStartUpTaskRegistry` é separado: a sua classe interna regista apenas tarefas genéricas `appstartuptaskexecutor.a/b`; não é o ponto de registo de `Ll90/d$f`. Corrige-se assim a hipótese anterior de que a tarefa de restauração pudesse pertencer ao registry genérico.
- `ApplicationStateReceiver` regista `ActivityLifecycleCallbacks` e notifica listeners de foreground/background. É lifecycle de Activities e não prova, por si só, inicialização do `TapoAppContext` num processo de serviço FCM.

**O que fica provado e o que continua em aberto**
- Provado estaticamente: se `TapoAppContext.onCreate` for executado, regista cinco tarefas no executor; uma delas prepara a restauração da cache IoT chamando `W2()` com account context, manager DI e connectivity.
- Não provado: que o processo iniciado pelo serviço FCM execute `TapoAppContext.onCreate`; que o serviço MERCUSYS e o TapoAppContext partilhem processo; que o contentor/conta estejam prontos quando chega uma notificação; que `W2()` complete a restauração antes do pedido SD; ou que a câmara MC210 esteja materializada e com `RECORD_DOWNLOAD >= 2` nesse momento.
- A presença de `W2()` no startup oficial não autoriza chamar directamente o método nem copiar apenas a tarefa: as dependências incluem o contentor `lt/b`, account context, executor `gc/f`, inicialização Kasa UI/module, connectivity e estado global. Não contornar o isolamento de pacotes nem repetir a PoC classloader que falhou.
- Não houve alteração ao motor SD, ao fallback Accessibility ou ao APK instalado. O fallback 0.11.11 mantém-se intacto.

**Próxima auditoria — manifest, processo FCM e executor**- Extrair o AndroidManifest de todos os splits, identificar a classe Application real, providers de inicialização, serviços FCM MERCUSYS/Tapo, atributos `android:process`, directBootAware e dependências de inicialização.
- Descompilar o executor `gc/f` e a interface/base `gc/c`, reconstruir exactamente a semântica de registo, dependências, ordenação e execução das tarefas; mapear quem instancia `TapoAppContext` e em que lifecycle.
- Seguir os callsites de `Ll90/d.l`, a inicialização do container `lt/b`, `Lfx0/a.h()` e `TPIoTClientManager`; distinguir Application process, processo FCM e processos secundários.
- Só depois decidir se existe uma via legítima e mínima para inicializar runtime headless na MC210 Alert. Sem PoC de runtime/APK até a sequência e pré-condições estarem fundamentadas.
- Documento-mestre único actualizado; esta secção substitui o estado provisório de Run63 que indicava execução pendente.


**Run 64 — auditoria de manifest e executor (27-12-2026):**
- Criado workflow `.github/workflows/mc210-sd-headless-bootstrap-manifest-audit.yml`, commit `448b0abe4233a438223eca16f3b3464debeefaf4`.
- Run `52137874776`, workflow `MC210 SD headless bootstrap manifest and executor audit`; estado confirmado `in_progress`.
- Objectivo: extrair Application/serviços/providers/processos do manifest de todos os splits, analisar classes `gc/*` e tarefas `Ll90/d$*`, e fechar a semântica de execução do executor e o processo do serviço FCM.
- Ainda sem resultado/artefacto; confirmar job, logs e artefacto antes de interpretar.

### Run 64 — manifest Android, processo FCM e executor (27-12-2026)

**Execução e integridade**
- Workflow .github/workflows/mc210-sd-headless-bootstrap-manifest-audit.yml; commit 448b0abe4233a438223eca16f3b3464debeefaf4.
- Run 52137874776, job 161219671788: completed/success; todos os passos, incluindo upload, concluídos.
- Artefacto mc210-sd-headless-bootstrap-manifest-audit, ID 17987533027, 810 601 bytes; digest GitHub e SHA-256 local 8b60ccf1f516ca1dc6c60330fc5eda1d871b320b88c665b58baca2d20ea0f034.
- ZIP /mnt/data/mc210-run64-audit.zip, extraído em /mnt/data/mc210-run64-audit/. Ficheiros: manifest-components.json, bootstrap-callsites.json, executor-classes.json, executor-methods.json, headless-bootstrap-audit.txt.
- Análise estática; sem execução SDK, alteração APK ou teste Pixel.

**Manifest — processo da aplicação e serviços FCM**
- O manifest base (split-0) declara Application com classe com.tplink.mercusys.component.core.lifecycle.AppContext.
- Declara com.tplink.apps.network.notification.AppFirebaseMessagingService e com.tplink.iot.firebase.TapoFirebaseMessagingService; ambos exported=false, sem atributo android:process. A Application também não declara processo próprio. Portanto, no manifest auditado, estes componentes usam por omissão o processo principal da aplicação; não há indicação de processo FCM separado.- A afirmação é limitada ao manifest analisado. Não demonstra que o runtime IoT esteja inicializado quando chega FCM, nem exclui serviços/isolamento introduzidos dinamicamente fora do manifest.

**Executor gc/f — semântica efectiva**
- Ll90/d.l(Application,lt/b) regista cinco tarefas: Ll90/d$e, Ll90/d$c, Ll90/d$g, Ll90/d$f, Ll90/d$d; chama gc/f.m() e gc/f.b().
- gc/f.m() verifica Looper.getMainLooper() == Looper.myLooper(); se falso, lança RuntimeException("must be called from UiThread"). Logo, a inicialização TapoAppContext que regista e arranca este dispatcher é estritamente main-thread.
- gc/f.m() ordena tarefas por dependências, cria CountDownLatch, chama k() para agendar tarefas assíncronas e d() para executar tarefas main-thread.
- gc/f.l(task): tarefas com task.h()==true são guardadas para main thread; as restantes são submetidas ao ExecutorService de gc/c.g() através de gc/g. gc/f.b() espera no máximo 10 segundos pelo CountDownLatch e marca timeout se não concluir.
- A classe base gc/c devolve false para c(), d(), h(), executor partilhado gc/a.c(); subclasses podem alterar estes defaults. Ll90/d$f não sobrepõe esses métodos, logo a sua execução é agendada em background. O método run() chama W2(connectivity, AppContext.k()) e depois ll/c0.a().
- Dependências declaradas por Ll90/d$f.a(): AppContext$AppEnvironmentInitTask, AppContext$CloudEnvironmentInitTask e KasaUIModuleUtils$KasaConfigUtilsInitTask. A restauração não é independente destas inicializações.
- A tarefa CloudEnvironmentInitTask cria lt/a, configura endpoints/ambiente e parâmetros IoT, instancia o contexto h90/a através de fx0/a.o(...) e resolve TPIoTClientManager do contentor. Reforça que AccountV2 token isolado não constitui runtime IoT completo.

**Nova descoberta que exige fechar a cadeia antes de avançar**
- A classe Application declarada no manifest é com.tplink.mercusys.component.core.lifecycle.AppContext, não Ll90/d. O método onCreate() observado chama super.onCreate(), método privado l(), obtém lt/b via b81/a.i(), regista listeners e inicializadores MERCUSYS.- O artefacto contém um caller parcial dessa classe, mas o relatório não incluiu a hierarquia completa da Application, o método privado l(), a implementação de o0.onCreate(), nem a ligação exacta entre a Application MERCUSYS e Ll90/d.l(). Não assumir que Ll90/d é efectivamente inicializado pelo manifest até essa relação estar provada.
- O serviço FCM e Application partilham o processo declarado, mas falta provar se o onCreate() da Application invoca o bootstrap Tapo antes de onMessageReceived(), e se a conta/cache ficam prontas nesse momento.

**Próximo passo — Run 65**
- Auditar hierarquia completa da Application MERCUSYS (AppContext, o0, superclasses/interfaces), método privado l(), inicializadores e todos os callsites para Ll90/d.l().
- Inspeccionar AppFirebaseMessagingService.onMessageReceived(), classes base/Hilt e cadeia de despacho; verificar se algum caminho cria contexto/account container ou agenda tarefa de arranque.
- Extrair as implementações de AppEnvironmentInitTask, CloudEnvironmentInitTask, KasaConfigUtilsInitTask, bem como relações de dependência e pontos de sincronização.
- Só depois decidir se o runtime headless já existe no processo do FCM ou se o caminho oficial depende de arranque da app/UI. Sem APK/PoC até fechar esta prova.


**Run 65 — hierarquia Application e ligação FCM/TapoAppContext (27-12-2026):**
- Criado workflow .github/workflows/mc210-sd-application-fcm-bootstrap-audit.yml, commit 73c2f30ce433f4fae95de6389271c52f0747d400.
- Run 52138627654, workflow MC210 SD application and FCM bootstrap audit, estado inicial queued.
- Objectivo: resolver a hierarquia real da Application declarada no manifest, a chamada do método privado l(), a ligação a Ll90/d.l(), o arranque do contentor e a cadeia onMessageReceived() FCM.
- Ainda sem resultado/artefacto; não tirar conclusões até completar.



### Run 65 — hierarquia Application e ligação FCM/TapoAppContext (27-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-application-fcm-bootstrap-audit.yml`; commit `73c2f30ce433f4fae95de6389271c52f0747d400`.
- Run `52138627654`, job `161222047420`: completed/success; checkout, extracção APKM, auditoria e upload concluídos.
- Artefacto `mc210-sd-application-fcm-bootstrap-audit`, ID `17987488003`, 343 150 bytes; digest GitHub e SHA-256 local `40779301f7fabaceea66d82e412507a9484b3135d491107257f69b10780805fd`.
- ZIP `/mnt/data/mc210-run65-audit.zip`, extraído em `/mnt/data/mc210-run65-audit/`. Quatro ficheiros: `application-fcm-classes.json`, `application-fcm-methods.json`, `application-fcm-callers.json`, `application-fcm-bootstrap-audit.txt`.
- 25 classes, 228 métodos e 453 callers/callsites no relatório. Análise estática DEX; sem execução do SDK, alteração APK ou teste Pixel.

**Hierarquia e sequência efectiva da Application**
- Manifest confirma `com.tplink.mercusys.component.core.lifecycle.AppContext` como Application; a classe estende `o0`, que estende `MultiDexApplication`.
- `AppContext.onCreate()` executa `o0.onCreate()`; esta invoca `o0.b()` (injecção Hilt) e depois `Application.onCreate()`. Em seguida, a classe MERCUSYS define a singleton Application, chama o método privado `l()`, obtém o container `lt/b` através de `b81/a.i()` e chama explicitamente `vq1/a.g(application, container, WelcomeActivity.class)`.
- `vq1/a.g(...)` delega em `vq1/a$a.j(...)`. O corpo de bridge identificado no relatório consulta `vq1/a.c()`; se ainda não existir um `Ll90/d`, instancia-o e regista-o através de `vq1/a.e(...)`; depois chama `Ll90/d.l(application, container)` e regista a classe de arranque. Esta chamada fecha a ligação entre a Application real do manifest e o inicializador `TapoAppContext`. Corrige-se, portanto, a dúvida provisória da Run64: o bootstrap Tapo não depende de abrir a WelcomeActivity; é invocado no próprio `Application.onCreate()`.
- `Ll90/d.l()` inicializa o contexto base, configura `KasaUIModuleUtils`, regista as tarefas `$e`, `$c`, `$g`, `$f` (RestoreCachedDeviceListTask) e `$d`, e chama o executor `gc/f.m()` e `gc/f.b()`.
- A classe Application e os dois serviços FCM não declaram `android:process`; a entrega FCM ocorre, pelo manifest, no processo principal. Assim, num arranque frio iniciado pelo serviço, o Android executa primeiro `Application.onCreate()`, incluindo a chamada ao bootstrap Tapo, antes de chamar o serviço.

**FCM e estado do runtime — o que fica provado**
- `AppFirebaseMessagingService.onMessageReceived()` percorre handlers registados e invoca `fh/c.h(context, RemoteMessage, appOnline, appForeground, notificationHelper)`; não contém uma chamada directa ao motor SD.
- `Lvq1/a$a.m(RemoteMessage)` encaminha a mensagem para `TapoFirebaseMessagingService.t(RemoteMessage)`. O parser Tapo constrói `CloudMessageBean` e preserva campos como `deviceId`, `uuid`, `relatedEventId`, `record_id`, `localTime` e `hasCloudVideo`. A ligação exacta entre os handlers `fh/c` e o método `vq1/a$a.m` ainda precisa de ser fechada.
- O bootstrap Tapo/IoT é agora comprovadamente iniciado pelo Application antes do callback FCM. Isso não prova que a restauração assíncrona da cache, o container de conta, a materialização da MC210 e a obtenção de `CameraComponent.RECORD_DOWNLOAD >= 2` tenham terminado antes de cada evento.
- `gc/f.b()` aguarda o CountDownLatch no máximo 10 segundos; a tarefa de restauração `Ll90/d$f` é assíncrona e depende de `AppEnvironmentInitTask`, `CloudEnvironmentInitTask` e `KasaConfigUtilsInitTask`. É necessário determinar se o callback FCM é serializado após a conclusão destas tarefas ou se pode concorrer com a restauração.
- Não se deve chamar isoladamente `W2()` nem copiar a tarefa de restauração: o caminho depende do container, account context, configuração de endpoints, executor e estado global oficial. A PoC classloader que falhou com SecurityException mantém-se rejeitada.

**Próxima auditoria — Run 66**
- Incluir a classe interna `vq1/a$a` omitida do conjunto exacto da Run65 e todas as implementações de `fh/c), para fechar o registo/encaminhamento dos handlers FCM até `TapoFirebaseMessagingService.t()`.
- Auditar em detalhe `gc/f.m()`, `gc/f.b()`, dependências e conclusão das tarefas de arranque; verificar se `onMessageReceived()` pode executar antes de `RestoreCachedDeviceListTask.run()) concluir.
- Seguir o acesso a `Lfx0/a.h()`, account context, container e singleton `TPIoTClientManager` no cold start FCM; identificar guardas/condições de readiness sem invocar o runtime.
- Não alterar APK, motor SD ou fallback Accessibility até ficar provada uma sequência mínima e segura.


**Run 66 — auditoria de handlers FCM e prontidão do runtime (27-12-2026):**
- Workflow `.github/workflows/mc210-sd-fcm-handler-readiness-audit.yml`, commit `ccb11b786bac74184ba9f577e75937e2976e7d4a`.
- Run `52139178730`, job `161223835748`, workflow “MC210 SD FCM handler and readiness audit”.
- Estado confirmado nos polls disponíveis: `queued`; ainda sem execução, logs ou artefacto. Não assumir conclusão.
- Objectivo: incluir `vq1/a$a` e implementações de `fh/c` omitidas na Run65, fechar o encaminhamento FCM até `TapoFirebaseMessagingService.t()` e verificar ordenação/conclusão das tarefas de startup relativamente ao callback FCM.
- Próximo passo imediato: consultar `fetch_workflow_run_jobs` para a Run `52139178730`; quando concluir, obter artefacto, verificar SHA-256 e analisar os resultados antes de qualquer alteração ao APK.


### Run 66 — handlers FCM e semântica de espera do arranque (27-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-fcm-handler-readiness-audit.yml`; commit `ccb11b786bac74184ba9f577e75937e2976e7d4a`.
- Run `52139178730`, job `161223835748`: completed/success; todos os passos, incluindo upload, concluídos.
- Artefacto `mc210-sd-fcm-handler-readiness-audit`, ID `17986689803`, 906 165 bytes; digest GitHub e SHA-256 local `ad68166549208f110bbb3aac78e643648318d38e8b51cb65061c8f71eedeebc6`.
- ZIP `/mnt/data/mc210-run66-audit.zip`, extraído em `/mnt/data/mc210-run66-audit/`. Ficheiros: `fcm-readiness-classes.json`, `fcm-readiness-methods.json`, `fcm-readiness-callers.json`, `fcm-readiness-audit.txt`. O relatório contém 25 classes, 228 métodos e 453 callers/callsites; a selecção não incluiu ainda a implementação concreta do conjunto de handlers DI.
- Análise estática DEX; sem execução SDK, alteração APK ou teste Pixel.

**Encaminhamento FCM**
- `AppFirebaseMessagingService.onMessageReceived(RemoteMessage)` obtém `handlerList`, percorre os handlers `Lfh/c;` e chama `h(context, remoteMessage, appOnline, appForeground, notificationManager)` até um handler devolver true.
- `Hilt_AppFirebaseMessagingService.onCreate()` chama `e()` antes de `Service.onCreate()`; `e()` obtém o componente Hilt, resolve `Lfh/a;` e injecta as dependências em `AppFirebaseMessagingService`. A lista concreta de handlers é injectada, mas a Run66 não extraiu o módulo/bindings nem os tipos concretos.
- `Lvq1/a$a.m(RemoteMessage)` é um adaptador explícito que obtém a instância singleton de `TapoFirebaseMessagingService` e chama `t(RemoteMessage)`. O parser `t()` constrói `CloudMessageBean`, preservando, entre outros, `uuid`, `relatedEventId`, `record_id`, `localTime` e `hasCloudVideo`; depois chama `y(bean)`.
- Isto identifica o destino Tapo da mensagem, mas não fecha ainda qual implementação `Lfh/c;` encaminha cada mensagem MERCUSYS para `Lvq1/a$a.m()`, nem o predicado exacto do handler.

**Conclusão firme sobre a corrida de inicialização**
- `Ll90/d$f` (RestoreCachedDeviceListTask) herda de `gc/c`; os defaults herdados de `c()`, `d()` e `h()` são false.
- `gc/f.f(task)` considera uma tarefa como `needsAwait` apenas se `task.c()==true` e `task.h()==false`. A restauração não satisfaz esta condição; não incrementa o contador de tarefas aguardadas pelo dispatcher.
- `gc/f.m()` agenda tarefas assíncronas via `gc/f.l()` e executa as tarefas main-thread; em seguida, `gc/f.b()` aguarda o CountDownLatch apenas se o contador de `needsAwait` for superior a zero. Se for zero, regressa imediatamente e marca o dispatcher como concluído sem esperar pela restauração.
- Separadamente, `gc/g.run()` chama `gc/c.o()`, que aguarda o CountDownLatch das dependências da tarefa. Portanto, RestoreCachedDeviceListTask aguarda efectivamente AppEnvironmentInitTask, CloudEnvironmentInitTask e KasaConfigUtilsInitTask antes de executar o seu corpo; isto não significa que Application.onCreate aguarde a conclusão da restauração.
- Resultado: o bootstrap Tapo é iniciado antes do callback FCM, mas a lista de câmaras pode ainda estar a ser restaurada quando `AppFirebaseMessagingService.onMessageReceived()` corre. O runtime pode estar inicializado parcialmente. É uma corrida real permitida pela semântica do dispatcher, não apenas uma hipótese genérica.
- Não se deve inferir que o manager contém a MC210 apenas porque o container existe ou porque `TPIoTClientManager` foi resolvido do DI.

**Próxima auditoria — Run 67**
- Identificar `Lfh/c;`, `Lfh/a;`, a classe concreta que injecta `handlerList`, módulos/bindings Hilt/Dagger e implementação que encaminha FCM MERCUSYS para `Lvq1/a$a.m()`.
- Confirmar o caminho de injecção desde o componente Hilt do serviço e eventuais condições/ordem no conjunto de handlers.
- Determinar se existe callback/LiveData ou outro sinal de conclusão da restauração que possa ser observado sem chamar directamente APIs privadas nem bloquear a thread FCM.
- Só depois desenhar uma estratégia de readiness/retry headless para a MC210 Alert; não alterar o APK/fallback antes de existir um ponto de sincronização fundamentado.


**Run 67 — injecção DI dos handlers FCM e prontidão (27-12-2026):**
- Workflow `.github/workflows/mc210-sd-fcm-di-readiness-race-audit.yml`, commit `eaa746ca57884634e290af1dcf92dcf6fe3e35bf`.
- Run `52139925916`, job `161226234374`, “MC210 SD FCM dependency injection and readiness race audit”.
- Último estado observado: `in_progress`; extracção do APKM concluída e auditoria focada em execução. Ainda sem artefacto. Não assumir resultado.
- Objectivo: identificar implementações concretas de `Lfh/c;`, o binding Hilt/Dagger que injeta `handlerList`, o encaminhamento MERCUSYS→Tapo e eventuais sinais de readiness para a restauração.
- Próximo passo: poll do job; quando concluir, descarregar o artefacto e verificar digest. Se falhar, analisar o erro antes de corrigir/repetir.


### Run 67 — injecção DI dos handlers FCM e semântica de readiness (27-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-fcm-di-readiness-race-audit.yml`; commit `eaa746ca57884634e290af1dcf92dcf6fe3e35bf`.
- Run `52139925916`, job `161226234374`: completed/success; checkout, verificação/extracção do APKM, auditoria focada e upload concluídos.
- Artefacto `mc210-sd-fcm-di-readiness-race-audit`, ID `17987854876`, 110 336 bytes; digest GitHub e SHA-256 local `67bbfeed787174d513abbd6a9c4f84c3bf11efee2b428362c31eadcf36414f90`.
- ZIP local `/mnt/data/mc210-run67-audit.zip`, extraído em `/mnt/data/mc210-run67-audit/`. Quatro ficheiros: `di-readiness-audit.txt`, `di-readiness-classes.json`, `di-readiness-methods.json`, `di-readiness-references.json`.
- 18 classes, 230 métodos e 112 referências/callsites seleccionados. Análise estática DEX; sem execução do SDK, alteração APK ou teste Pixel.

**Semântica definitiva do dispatcher — confirmação da corrida**
- `Ll90/d$f` (RestoreCachedDeviceListTask) herda de `gc/c`. A sua lista de dependências é exactamente `AppContext$CloudEnvironmentInitTask`, `KasaUIModuleUtils$KasaConfigUtilsInitTask` e `AppContext$AppEnvironmentInitTask`.
- A classe-base `gc/c` devolve false por defeito em `c()`, `d()` e `h()`; `Ll90/d$f` não sobrepõe esses métodos.
- `gc/f.f(task)` só classifica como `needsAwait` a tarefa para a qual `task.c()==true` e `task.h()==false`. A restauração não satisfaz esta condição e não incrementa o contador `needsAwait`.
- `gc/f.m()` agenda as tarefas assíncronas e executa as tarefas main-thread. `gc/f.b()` aguarda o latch até 10 segundos apenas se o contador `needsAwait` for superior a zero; se for zero, regressa sem esperar pela restauração.
- Separadamente, `gc/g.run()` chama `gc/c.o()`, que aguarda o latch das dependências da tarefa. Portanto, a restauração espera pelas três tarefas de ambiente/configuração antes de executar `W2()`; a Application não espera que a restauração termine.
- Conclusão: a corrida entre `RestoreCachedDeviceListTask.run()/W2()` e `AppFirebaseMessagingService.onMessageReceived()` é permitida pelo código. A ordem real em cada cold start depende do scheduler e da duração das dependências; não é garantido que a MC210 esteja materializada quando chega FCM.

**Handlers FCM e injecção DI — o que foi fechado**
- `Hilt_AppFirebaseMessagingService.onCreate()` chama `e()`; esta resolve `Lfh/a;` a partir do componente Hilt e chama `Lfh/a;.a(AppFirebaseMessagingService)` para injectar o serviço.
- `AppFirebaseMessagingService.onMessageReceived()` percorre o `Set<Lfh/c>` injectado e chama `Lfh/c.h(context, remoteMessage, appOnline, appForeground, notificationManager)` até um handler devolver true.
- O adaptador `Lvq1/a$a.m(RemoteMessage)` chama explicitamente `TapoFirebaseMessagingService.t(RemoteMessage)`. O parser conserva campos como `deviceId`, `uuid`, `relatedEventId`, `record_id`, `localTime` e `hasCloudVideo`.
- O artefacto também revela fornecedores `fm1/c` a `fm1/g` que obtêm instâncias `Lfh/c` através de `fm1/a` e `lv1/c`. Contudo, a extracção não inclui as implementações concretas de todos esses handlers nem o binding gerado completo que associa cada fornecedor ao conjunto injectado.
- Assim, a ponte Tapo está identificada, mas permanece por provar qual handler concreto consome a notificação MERCUSYS de movimento/pessoa e em que condições chama `Lvq1/a$a.m()`. Não atribuir já essa função a um dos fornecedores `fm1/*`.

**Implicações para a arquitectura MC210 Alert**
- Não há fundamento para usar o fim de `Application.onCreate()`, o retorno de `gc/f.b()` ou a simples resolução DI de `TPIoTClientManager` como sinal de prontidão da câmara.
- O sinal de prontidão deverá ser específico do dispositivo: presença da MC210 no manager/context map, contexto válido, e capacidade `CameraComponent.RECORD_DOWNLOAD >= 2` confirmada. A mera existência do manager não basta.
- A próxima auditoria deve fechar os módulos/bindings Hilt/Dagger e handlers `fm1/*`, e procurar um sinal oficial de conclusão de `W2()`/restauro ou de materialização da MC210 que possa ser observado de forma assíncrona. Evitar bloqueio da thread FCM e não chamar isoladamente `W2()`.
- Arquitectura proposta para a app própria, ainda não implementada: persistir evento FCM; aguardar readiness do dispositivo com prazo limitado e backoff; validar novamente contexto/capacidade; só então correlacionar o clip e submeter a exportação; manter idempotência/deduplicação e fallback Accessibility. Não assumir que esta estratégia já está implementada.

**Estado**
- Sem alterações ao APK, motor SD ou fallback Accessibility; sem teste runtime/Pixel. O fluxo Accessibility 0.11.11 mantém-se como contingência comprovada.
- Documento-mestre único actualizado; esta secção substitui o estado provisório da Run 67 que indicava execução pendente.


### Run 68 — auditoria ampliada de handlers FCM, bindings gerados e readiness (27-12-2026)

- Workflow criado: `.github/workflows/mc210-sd-fcm-handler-binding-readiness-audit.yml`.
- Commit do workflow: `79e1576052572fb8afe530823b72e3e96c84627d`.
- A execução foi desencadeada por push; a primeira consulta por commit ainda não devolveu a run. ID/Job/artefacto ainda por obter — não assumir que começou ou terminou.
- Objectivo: varrer todos os DEX para as implementações concretas de `Lfh/c`, fornecedores `fm1/*`, classes `lv1/*`, componentes/bindings Hilt/Dagger e referências à ponte `Lvq1/a$a.m()`; procurar também observadores/listeners de conclusão da restauração, materialização de dispositivo e capacidade `RECORD_DOWNLOAD`.
- O workflow exporta classes, métodos e callsites completos em JSON/TXT, com verificação SHA-256 do APKM oficial antes da análise.
- Esta auditoria é estática. Não invoca APIs privadas, não altera a aplicação nem executa o SDK. Não altera APK nem fallback Accessibility.
- Próximo passo: localizar a run pelo branch/workflow, acompanhar job e logs, descarregar o artefacto e verificar o digest; analisar separadamente handlers concretos e sinais de readiness. Se o scan amplo não fechar a associação, fazer uma auditoria JADX/bindings gerados específica em vez de inferir pelo nome dos fornecedores.


**Identificação da execução Run 68 (27-12-2026 16:51 UTC)**
- Run `52140502208`, job `161228089951`, run number 1, head commit `79e1576052572fb8afe530823b72e3e96c84627d`.
- Estado observado: `in_progress`; setup concluído, checkout ainda em execução; extracção DEX e auditoria por iniciar. A consulta de logs devolveu 404 transitório antes de o job publicar logs.
- Não há artefacto nem resultado técnico nesta fase. Próximo passo: voltar a consultar jobs e logs; só analisar quando o passo de auditoria e upload terminarem.



### Run 68 — auditoria de handlers FCM e readiness (27-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-fcm-handler-binding-readiness-audit.yml`; commit `79e1576052572fb8afe530823b72e3e96c84627d`.
- Run `52140502208`, job `161228089951`: completed/success; todos os passos, incluindo auditoria e upload, concluídos.
- Artefacto `mc210-sd-fcm-handler-binding-readiness-audit`, ID `17989040437`, 9.191.975 bytes; digest GitHub e SHA-256 local `c77de2a7e8f8c8ac8db635c54da03cb3ceb1185848ad57239b6ebecdedcf683c`.
- ZIP local `/mnt/data/mc210-run68-audit.zip`, extraído em `/mnt/data/mc210-run68-audit/`. Quatro ficheiros: `handler-readiness-audit.txt` (31.188.985 bytes), `handler-readiness-classes.json` (13.887), `handler-readiness-methods.json` (53.371.376), `handler-readiness-references.json` (52.977.274).
- 46 classes, 11.872 métodos, 11.698 referências exportadas. Análise estática DEX, sem execução do SDK, alteração APK ou teste Pixel.

**Resultados confirmados**
- `AppFirebaseMessagingService.onMessageReceived()` percorre `Set<Lfh/c>`, chama `Lfh/c.h(context, remoteMessage, appOnline, appForeground, notificationManager)` e termina quando um handler devolve true.
- O método base `Lfh/c.h()` chama, por ordem, parser `b(RemoteMessage)`, valida se `messageType` pertence à lista do handler, chama `a(bean, online, foreground)`, verifica `g(foreground)`, cria metadados/Intent através de `c(bean)` e `d(context,bean,foreground)`, e publica a notificação. A classe base não identifica o handler concreto que aceita motion/person.
- O fornecedor gerado `m0$j$a.get()` no DEX `split-0-classes4.dex` devolve cinco handlers através de `Lfm1/g;->a()`, `Lfm1/c;->a()`, `Lfm1/f;->a()`, `Lfm1/d;->a()` e `Lfm1/e;->a()`. Este é o binding concreto do conjunto, não apenas uma hipótese baseada nos nomes dos providers.
- Os providers `Lfm1/c`…`Lfm1/g` delegam em singletons `Lgm1/*`. A extracção Run68 incluiu os providers e apenas parte dos corpos `Lgm1/*); por exemplo, encontrou `Lgm1/e.e(bean)` (classificação firmware) e `Lgm1/f.b(RemoteMessage)` (parser), mas não exportou todos os métodos/classes de `Lgm1/b`…`Lgm1/f`.
- `Lvq1/a$a.m(RemoteMessage)` chama explicitamente `TapoFirebaseMessagingService.t(RemoteMessage)`. O parser conserva campos MERCUSYS como `deviceId`, `uuid`, `relatedEventId`, `record_id`, `localTime` e `hasCloudVideo` (conclusões anteriores Runs 52/67).
- A associação exacta entre os eventos `CAMERA_MOTION`/ `CAMERA_PERSON_DETECTED` e o handler que os consome ainda não está fechada. Não inferir que `Lgm1/f` é o handler principal: o método observado é parser e o seu papel de routing não foi provado.
- Run68 não encontrou sinal conclusivo novo de conclusão de `W2()`/restauro ou readiness; a corrida documentada na Run67 permanece válida.

**Limitação da extracção e correcção**
- O filtro de classes incluiu `Lfh/`, `Lfm1/`, `Llv1/`, Hilt e classes de notificação, mas omitiu o prefixo `Lgm1/`; por isso não exportou os corpos integrais de todos os handlers singleton.
- Não se deve tratar a ausência de métodos `Lgm1/b`…`Lgm1/d` no relatório como ausência no APK. É uma lacuna do filtro da auditoria, não do binário.
- A confirmação do binding gerado `m0$j$a.get()` permite uma auditoria seguinte dirigida aos cinco singletons e aos respectivos métodos herdados/overrides.

**Estado**
- Sem alterações ao APK, motor SD ou fallback Accessibility; sem teste runtime/Pixel.
- Próxima etapa: Run69 amplia o filtro para `Lgm1/` e volta a exportar os corpos dos handlers concretos. Só depois classificar motion/person e ligar ao adaptador Tapo. Manter a investigação do readiness como trilho separado.


**Identificação da Run 69 (27-12-2026 16:56 UTC)**
- Filtro ampliado no workflow pelo commit `f0003175aecdb7981e97fbd94d3abf450ab16663`: prefixo `Lgm1/` acrescentado aos prefixos de classes exportadas e referências `Lgm1/` acrescentadas ao conjunto de correspondências.
- Run `52141109343`, job `161230055556`, evento push; estado na última consulta: `in_progress`. Setup concluído; checkout em execução; extracção DEX, auditoria e upload ainda pendentes.
- Uma consulta antecipada aos logs devolveu 404 `BlobNotFound` transitório; não interpretar como falha do job.
- Próximo passo imediato: voltar a consultar job/steps; quando concluir, obter artefacto, validar SHA-256 e analisar os cinco singletons `Lgm1/*` e os respectivos métodos herdados/overrides.
- Documento-mestre actualizado no commit `7c224b15c0e55ed8548cc0e7898ef157364796e4` antes desta adenda; esta adenda deve ser considerada estado actual após o commit seguinte.


### Run 69 — identificação conclusiva do handler FCM de movimento/pessoa (27-12-2026)

**Execução e integridade**
- Workflow: `.github/workflows/mc210-sd-fcm-handler-binding-readiness-audit.yml`.
- Commit analisado: `f0003175aecdb7981e97fbd94d3abf450ab16663`.
- Run `52141109343`, job `161230055556`: completed/success; verificação/extracção do APKM, auditoria e upload concluídos.
- Artefacto `mc210-sd-fcm-handler-binding-readiness-audit`, ID `17988567013`, 9.202.067 bytes; digest GitHub e SHA-256 local `7fe2885d20f4d8071d9e6db4264d50fa16e3180ca0da3940dea633dff7ff1cf5`.
- ZIP local `/mnt/data/mc210-run69-audit.zip`, extraído em `/mnt/data/mc210-run69-audit/`. Quatro ficheiros: `handler-readiness-audit.txt`, `handler-readiness-methods.json`, `handler-readiness-classes.json`, `handler-readiness-references.json`.
- 52 classes, 11.903 métodos e 11.719 referências exportadas. Análise estática DEX; sem execução do SDK, alteração APK ou teste Pixel.

**Resultado conclusivo — handler motion/person**
- O binding gerado identificado na Run68 associa o conjunto injectado de handlers aos fornecedores `Lfm1/g`, `Lfm1/c`, `Lfm1/f`, `Lfm1/d` e `Lfm1/e`.
- O provider `Lfm1/a.h()` devolve explicitamente o singleton `Lgm1/f`; `Lgm1/f` é portanto um dos handlers concretos injectados, não uma classe apenas encontrada por pesquisa.
- `Lgm1/f.f()` constrói a lista de tipos que aceita. A lista inclui explicitamente `EnumMsgSubscribeType.CAMERA_MOTION` e `EnumMsgSubscribeType.CAMERA_PERSON_DETECTED`, além de outros tipos de evento de câmara.
- O dispatcher-base `Lfh/c.h()` chama o parser `b(RemoteMessage)`, obtém a lista por `f()`, compara `CloudMessageBean.messageType` com essa lista e só prossegue no handler quando há correspondência. Assim, os dois tipos são inequivocamente aceites por `Lgm1/f`.
- Em `Lgm1/f.b(RemoteMessage)`, quando `mercusys.util.p.h(messageType, deviceType)` devolve false, o código chama `Lvq1/a$a.m(RemoteMessage)`; esse método encaminha explicitamente para `TapoFirebaseMessagingService.t(RemoteMessage)`. Depois o handler constrói o `CloudMessageBean` com campos como msgId, msgType, time, content, title, networkname e deviceId.
- Em conjunto com a semântica do predicado já descodificada nas Runs52/61 — motion/person de câmara MERCUSYS seguem o ramo legado Tapo — fica fechada a cadeia: FCM MERCUSYS → handler injectado `Lgm1/f` → ponte `Lvq1/a$a.m()` → parser `TapoFirebaseMessagingService.t()` → dispatcher comum de notificações.
- A lista de tipos do handler prova que aceita motion/person; a condição concreta de chamada da ponte é o predicado MERCUSYS/Tapo no parser. Não confundir aceitação da mensagem pelo handler com execução do motor SD.

**Limites mantidos**
- O handler executa o processamento normal de notificação e constrói Intent/UI através da classe-base; isto não prova qualquer invocação headless do motor SD.
- A análise não demonstra correlação entre `uuid`/`record_id` FCM e o selector `SnapshotBean` usado no motor SD.
- Não foi identificado nesta Run um sinal fiável de conclusão de `W2()`, materialização da MC210 ou prontidão de `CameraComponent.RECORD_DOWNLOAD >= 2`. A corrida de arranque da Run67 mantém-se.
- Sem alteração ao APK, motor SD ou fallback Accessibility; sem teste runtime/Pixel. O fluxo Accessibility 0.11.11 continua a ser fallback comprovado.

**Run70 — auditoria dirigida ao sinal de prontidão do runtime SD**
- Criado workflow `.github/workflows/mc210-sd-runtime-readiness-completion-audit.yml`, commit `71959e413674aeddc371386358b9da2944d37c72`.
- O push desencadeia a Run70. Objectivo: exportar os corpos completos de `TPIoTClientManager`, `RestoreCachedDeviceListTask`, executor de tarefas, `TPCameraDeviceContext`, `CommonCameraRepository`, `ThingCloudRepository`, `CameraComponent` e todos os callsites de restauração, materialização, atribuição do componente e observadores/listeners.
- Procurar um sinal oficial de conclusão ou um ponto assíncrono seguro para detectar MC210 pronta, sem bloquear a thread FCM, chamar `W2()` isoladamente ou fabricar modelos/capacidades.
- O workflow verifica o SHA-256 do APKM oficial e produz JSON/TXT de classes, métodos e callsites. Análise estática apenas; não executa SDK nem altera APK.
- Próximo passo: localizar Run70, acompanhar job, descarregar artefacto, validar digest e analisar. Se não existir callback de conclusão explícito, determinar uma estratégia de observação não bloqueante baseada em estado real do dispositivo e timeout/backoff, com prova de callsites.

**Documento único de retoma**
- Esta adenda integra o presente `docs/PROJECT_STATUS_2026-12-17.md`; não criar relatórios autónomos. Manter a distinção entre auditoria estática, compilação e teste end-to-end no Pixel.


### Run 70 — auditoria de sinal de prontidão e obtenção de CameraComponent (27-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-runtime-readiness-completion-audit.yml`; commit `71959e413674aeddc371386358b9da2944d37c72`.
- Run `52141650610`, job `161231807958`: completed/success; extracção DEX, auditoria e upload concluídos.
- Artefacto `mc210-sd-runtime-readiness-completion-audit`, ID `17989480941`, 9.910.934 bytes; digest GitHub e SHA-256 local `cd9d493a8a76c50686a6244faa30ef70ef6c212d2ba46ff34f2107028825e9a8`.
- ZIP local `/mnt/data/mc210-run70-audit.zip`, extraído em `/mnt/data/mc210-run70-audit/`. Ficheiros: `readiness-classes.json`, `readiness-methods.json`, `readiness-callers.json`, `readiness-audit.txt`. 196 classes, 13.820 métodos seleccionados e 11.938 caller records; JSONs incluem corpos completos dos métodos seleccionados. Análise estática DEX, sem execução do SDK ou teste Pixel.

**Estado de restauração — distinção importante**
- `TPIoTClientManager.W2(connectivity,boolean)` chama `w4()`, lê a cache local `only_camera_device_list`, reconstrói `ALCameraDevice(CameraDeviceCache)`, coloca os dispositivos no mapa `o`, chama `U4()` para materializar `TPCameraDeviceContext` e, no fim, define o campo booleano `n0=true`, registando `isDeviceListPrepared = true`.
- O caminho de contexto `U4→V4→G5` confirma a presença do objecto de câmara no mapa de contextos e a criação/actualização de CameraClient.
- `TPIoTClientManager.P1(deviceIdMD5)` devolve o dispositivo do mapa; `T1(deviceIdMD5)` devolve o contexto de câmara correspondente. Estes são pontos de consulta concretos, mas dependem do contentor global e do account context oficial.
- Atenção: o construtor inicializa `n0=false`, `W2()` define-o true após restaurar cache (ou no ramo sem username), e `TPHomeLoadingManager$a.run()` chama `m1()`, que também apenas o define true. A Run70 não identificou getter público inequívoco para `n0`; não o adoptar isoladamente como prova de que a MC210 está pronta. O log `isDeviceListPrepared` significa apenas que a fase local de lista/contextos foi processada, não que a câmara concreta esteja apta a exportar.
- A corrida da Run67 mantém-se: o dispatcher FCM não espera pela tarefa de restauro.

**CameraComponent e capacidade de exportação**
- `CommonCameraRepository.H3()` consulta `TPCameraDeviceContext.getIoTDevice()`; se `ALCameraDevice.getCameraComponent()` já existir, termina imediatamente. Caso contrário, obtém `thingUrl` e `thingName` do contexto, chama `ThingCloudRepository.C1(url,thingName)` e encadeia callbacks.
- `CommonCameraRepository.S1(ThingComponentResult)` converte cada `ThingComponent(id,ver_code)` em `ComponentBean` e constrói `CameraComponent`; `c3()` atribui-o ao `ALCameraDevice`.
- `CameraComponent.isSupportRemoteRecordDownload()` consulta a versão do componente `RECORD_DOWNLOAD`; o critério já apurado é versão >=2.
- `TPIoTClientManager.F4()` percorre câmaras já materializadas e testa se existe CameraComponent e se `isSupportRemoteRecordDownload()` é verdadeiro. Se encontrar suporte, define `c0=true` e agenda tarefa interna; se não encontrar, pode fixar `c0=false`. Não é um sinal individual e inequívoco de conclusão da obtenção do componente da MC210.
- `TPIoTClientManager.X4(ALCameraDevice)` insere o dispositivo no mapa, materializa o contexto via `U4()` e actualiza a lista. A Run70 não provou que o refresh da cache local invoque automaticamente o caminho de sync de componentes para cada câmara.
- `CommonCameraRepository.syncComponentInfoAndDeviceInfo()` encadeia `H3()`, mas os callsites encontrados são repositórios/providers de câmara e operações de funcionalidades/UI; não se demonstrou nesta Run que a restauração FCM/cold-start invoque automaticamente este método para a MC210.
- O provider `Lxy0/c.v0(BaseALIoTDevice)` chama `CommonCameraRepository.syncComponentInfoAndDeviceInfo()`. O seu despacho através de `TPIoTClientManager.H5()` já fora identificado na Run42, mas a Run70 não fecha quando e sob que evento `H5()` é executado em cold start.

**Conclusão Run70**
- Existem pontos de consulta do dispositivo/contexto (`P1`, `T1`) e uma cadeia oficial assíncrona de obtenção da capacidade (`H3→C1→S1→c3`).
- Não existe ainda prova de um único callback global que garanta simultaneamente: lista restaurada, MC210 presente, contexto válido e `RECORD_DOWNLOAD >= 2`.
- A estratégia de readiness deve ser por dispositivo: aguardar presença da MC210, contexto, e resultado positivo de capacidade depois da conclusão de `H3()`; não confiar apenas em `n0`, `c0`, manager resolvido ou fim de Application.
- Sem alteração ao APK/motor SD/fallback; sem teste runtime/Pixel.

**Run71 — auditoria do estado interno e triggers de sync**
- Criado workflow `.github/workflows/mc210-sd-readiness-state-trigger-audit.yml`, commit `b112e6030a84ec4b3c69ddf91cb970f265217dab`.
- Objectivo: mapear os escritores/leitores de `n0`, o significado e observers de LiveData do manager (incluindo `V`), a chamada `TPHomeLoadingManager$a.run()→m1()`, os triggers de `F4()`, e os callsites de `H5()`/provider `Lxy0/c.v0()` que actualizam componentes. Distinguir startup/headless de chamadas UI.
- Próximo passo: localizar Run71, acompanhar job, descarregar artefacto, validar SHA-256 e analisar. Não implementar readiness até a cadeia de triggers e semântica estarem fundamentadas.


### Run71 — auditoria de estado interno e triggers de sincronização (27-12-2026)

**Execução e integridade**
- Workflow `.github/workflows/mc210-sd-readiness-state-trigger-audit.yml`; commit `b112e6030a84ec4b3c69ddf91cb970f265217dab`.
- Run `52142274625`, job `161233759541`: completed/success; setup, checkout, verificação/extracção APKM, auditoria DEX e upload concluídos.
- Artefacto `mc210-sd-readiness-state-trigger-audit`, ID `17989267810`, 9.226.242 bytes; digest GitHub e SHA-256 local `178eb67e531a0904a19758b904896564c89e5b61f0014fba3a09ce8c23f15ae5`.
- ZIP local `/mnt/data/mc210-run71-audit.zip`, extraído em `/mnt/data/mc210-run71-audit/`. Quatro ficheiros: `readiness-state-classes.json`, `readiness-state-callers.json`, `readiness-state-audit.txt`, `readiness-state-methods.json`. 12.331 métodos exportados; a análise é estática DEX, sem execução do SDK, alteração APK ou teste Pixel.

**Estado n0 e sinal LiveData**
- O construtor de `TPIoTClientManager` inicializa `n0=false`; `W2()` define-o true após a restauração da cache (ou no ramo sem username). Continua a não ser prova de prontidão da MC210 nem de capacidade SD.
- A Run71 identificou o getter `y2()`, que devolve o campo `V: MutableLiveData`. Este LiveData não representa especificamente a prontidão da câmara nem o resultado de `RECORD_DOWNLOAD`.
- Escritores identificados para `V`: `G3()` publica true e chama `x4()`; `U2(List,List)` publica true antes de iniciar uma cadeia Rx de reconciliação/actualização; `H5(String,List,boolean)` publica true no fim do processamento de alterações de dispositivos. Logo, observar `y2()` pode indicar actividade/actualização do inventário, mas não confirma que a MC210 tenha CameraComponent válido nem que a capacidade SD esteja disponível.
- `TPHomeLoadingManager` liga este LiveData a um MediatorLiveData. A observação é um sinal de alterações do inventário usado pelo fluxo de home/loading, não um callback de conclusão de sincronização de componentes para uma câmara específica.

**F4 e capacidade SD**
- `E3(Integer)` chama directamente `F4()`.
- `F4()` percorre os dispositivos já existentes no mapa `o`, filtra câmaras, cria os respectivos MediaDevice e, enquanto `c0` ainda não estiver definido, consulta `ALCameraDevice.getCameraComponent()`. Só se o componente existir e `isSupportRemoteRecordDownload()` devolver true é que define `c0=true` e agenda a tarefa interna correspondente. Se nenhum dispositivo elegível confirmar suporte, o método pode definir `c0=false`.
- Isto confirma que `F4()` é um consumidor da capacidade já carregada; não obtém CameraComponent e não é um mecanismo seguro para aguardar a sua chegada. A flag agregada `c0` também não substitui a validação individual da MC210.

**H5 e cadeia de actualização de componentes**
- A Run71 confirma que `TPIoTClientManager.H5(String,List,boolean)` chama `iDeviceProvider.v0(BaseALIoTDevice)` para dispositivos seleccionados durante a reconciliação/actualização. No provider de câmara `Lxy0/c.v0()`, a implementação chama `CommonCameraRepository.syncComponentInfoAndDeviceInfo()`, que encadeia a obtenção oficial de CameraComponent por `H3→ThingCloudRepository.C1→ThingApi.getThingComponent→S1→c3`.
- A mesma implementação de `H5()` contém também um ramo distinto que chama `iDeviceProvider.d1()`; não confundir esse ramo com o caminho `v0()` de sincronização de componentes.
- Callers concretos de `H5()` incluem callbacks de `CommonCameraRepository` (`X2`, `Y2`, `Z2`, `F3` e `syncChildDeviceInfoAndComponentListByLocal`) e repositórios de dispositivos-filho/hubs. Isto liga a sincronização do componente a fluxos de reconciliação/actualização de dispositivos, mas ainda não prova que o arranque headless da aplicação execute esse fluxo para a MC210 em todas as condições.
- O método `Lxy0/c.v0()` tem também callers em onboarding/configuração de câmaras e em `CameraAPIRepository$g`; esses são fluxos específicos, não evidência suficiente de execução automática após FCM.
- Assim, a lacuna deixou de ser «não sabemos como o provider de câmara obtém o componente»: o mecanismo está identificado. A lacuna actual é determinar se e quando o pipeline de refresh/reconciliação que chega a `H5()` é executado em cold start/background, e se a operação aguarda a conclusão de `H3()` antes de o motor SD ser invocado.

**Conclusão e próxima etapa**
- `n0) e `y2()/V` não são readiness individual. `F4()) apenas consulta capacidade já disponível. O caminho oficial para obter CameraComponent está ligado a `H5()→iDeviceProvider.v0()→CommonCameraRepository.syncComponentInfoAndDeviceInfo()`, mas a execução headless e a conclusão para a MC210 ainda não estão provadas.
- Próxima auditoria: seguir os callers de `CommonCameraRepository.X2/Y2/Z2/F3/syncChildDeviceInfoAndComponentListByLocal` até às origens de refresh cloud/local, e fechar se esses caminhos são agendados pelo bootstrap de Application/FCM ou dependem de UI/onboarding. Extrair também o contrato de conclusão Rx de `syncComponentInfoAndDeviceInfo()` e confirmar se o provider devolve a operação completa ou apenas a agenda. Não implementar readiness por polling de `V` nem chamar `F4()` como substituto.
- Sem alterações ao APK, motor SD ou fallback Accessibility; sem teste runtime/Pixel. O fluxo Accessibility 0.11.11 mantém-se como fallback comprovado.
- Documento-mestre único actualizado; esta secção substitui a indicação anterior de Run71 pendente.


### Run72 — auditoria do lifecycle de refresh de componentes e triggers headless (27-12-2026)
- Workflow criado: `.github/workflows/mc210-sd-component-refresh-lifecycle-audit.yml`.
- Commit do workflow: `8f968953e0afa2a8a75955f0dc5b3b3385cceb57`.
- Run `52143148200`, job `161236549078`: queued na última consulta; ainda sem passos executados, logs ou artefacto.
- Objectivo: seguir os callers de `CommonCameraRepository.X2/Y2/Z2/F3/syncChildDeviceInfoAndComponentListByLocal` até às origens de refresh cloud/local; identificar se são invocados pelo bootstrap Application/FCM ou por fluxos de UI/onboarding; e verificar se o provider `Lxy0/c.v0()` devolve a operação Rx completa de sincronização ou apenas a agenda.
- O extractor verifica o SHA-256 do APKM oficial e exporta métodos/callsites de `CommonCameraRepository`, `CameraAPIRepository`, `TPIoTClientManager`, `TPHomeLoadingManager`, providers `Lxy0`, bootstrap `Ll90/d`, handlers e Application MERCUSYS.
- Análise estática DEX apenas; não executa SDK, não altera APK e não faz chamadas à cloud. Não implementar readiness por polling de `y2()/V` ou usando `F4()` como substituto da capacidade individual.
- Próximo passo: acompanhar a Run72, validar digest do artefacto e fechar a origem/semântica da sincronização. Sem APK nova, sem alteração ao motor SD ou fallback, sem teste Pixel nesta fase.

- Actualização de estado: a Run72 passou a `in_progress`; job `161236549078`. Checkout e verificação/extracção do APKM concluídos; o passo de auditoria DEX está em execução. Ainda sem artefacto. Não interpretar como resultado técnico.

- Actualização de execução: Run72 terminou em `completed/success`; job `161236549078`. Artefacto ID `17988648834`, tamanho 449.039 bytes, SHA-256 GitHub e local confirmado `f53b2bb11bcdd29963152420d0928893266c8fd1b674b4fb3ef654e2aeafc67f`. ZIP local `/mnt/data/mc210-run72-audit.zip`, extraído em `/mnt/data/mc210-run72-audit/`; contém os quatro ficheiros JSON/TXT esperados.
- A análise semântica do conteúdo do artefacto ainda não foi concluída nesta etapa; não retirar conclusões técnicas apenas do sucesso do workflow. Próximo passo mantém-se: examinar os callers/métodos exportados e determinar se o refresh é headless e se o contrato assíncrono garante conclusão do CameraComponent antes do motor SD.


### Run72 — análise técnica concluída: refresh de componentes e execução headless (28-12-2026)

**Integridade e âmbito**
- Run `52143148200`, job `161236549078`: completed/success.
- Artefacto `17988648834`, `mc210-sd-component-refresh-lifecycle-audit`, 449.039 bytes.
- SHA-256 confirmado localmente: `f53b2bb11bcdd29963152420d0928893266c8fd1b674b4fb3ef654e2aeafc67f`.
- ZIP analisado: `/mnt/data/mc210-run72-audit.zip`. Ficheiros: `component-refresh-audit.txt` (1.851.224 bytes), `component-refresh-methods.json` (3.305.884 bytes), `component-refresh-callers.json` (732.785 bytes), `component-refresh-classes.json` (62.815 bytes).
- Exportação contém 1.417 registos de métodos e 141 registos de callers. Análise estática dos DEX do APKM oficial; não executa SDK, não altera APK e não constitui teste Pixel.

**1. O provider de câmara devolve a operação Rx, mas isso não significa que a obtenção do componente esteja concluída**
- `Lxy0/c.v0(BaseALIoTDevice)` obtém `CommonCameraRepository` para o deviceId e devolve directamente `syncComponentInfoAndDeviceInfo()` (tipo `tv1/r`).
- No dispatcher `TPIoTClientManager.H5(...)`, o provider é resolvido por `g2(device)`, invocado através de `iDeviceProvider.v0(device)`; o resultado recebe um callback `N(...)` e é subscrito com `h1()`.
- Assim, H5 agenda/subscreve a operação do provider; não bloqueia à espera de todos os providers nem expõe, neste método, uma barreira global de conclusão de CameraComponent por dispositivo. O callback por device pode executar posteriormente.

**2. O contrato de syncComponentInfoAndDeviceInfo não fornece uma barreira de conclusão para H3**
- O método verifica o dispositivo associado ao `TPCameraDeviceContext`, rejeita contexto sem câmara e aplica condições específicas a canais, câmaras dual-lens, estado online/offline e suporte Thing Cloud.
- No ramo que precisa de obter o CameraComponent, invoca `H3()`, mas subscreve o resultado internamente com `h1()`; não compõe esse resultado como etapa terminal do `tv1/r` devolvido ao chamador.
- `H3()` termina imediatamente se `ALCameraDevice.getCameraComponent()` já existir. Caso contrário, obtém `thingUrl` e `thingName` do `TPCameraDeviceContext`, chama `ThingCloudRepository.C1(url, thingName)` e encadeia callbacks que convertem a resposta em `CameraComponent` e a atribuem à `ALCameraDevice`.
- Consequência: o resultado Rx devolvido por `syncComponentInfoAndDeviceInfo()` não deve ser interpretado como prova de que a consulta de componentes terminou ou de que `RECORD_DOWNLOAD >= 2` já está disponível. O caller não pode usar apenas a conclusão de `v0()`/H5 como readiness SD.

**3. Refresh e callbacks H5 identificados**
- `refreshDeviceInfo()` é apenas um wrapper que devolve `refreshComponentInfoAndDeviceInfo()`. Este método aplica filtros a subdevices/canais/dual-lens e ao estado online; em vários ramos devolve operações de actualização de dados do dispositivo. Não é, por si só, uma garantia de que H3 tenha terminado.
- `CommonCameraRepository.X2(List)` e `Z2(List)` chamam `TPIoTClientManager.H5(deviceIdMD5, list, true)`; `Y2(Throwable)` chama H5 com lista null e flag false. Os wrappers de erro/sucesso exportados não permitem, isoladamente, provar a origem temporal do refresh.
- `F3()` e `syncChildDeviceInfoAndComponentListByLocal()` têm condições próprias ligadas a NVR/hub online, TDP e sincronização de dispositivos-filho; em ramos alternativos chamam H5. Não são triggers genéricos demonstrados para uma MC210 standalone.
- O caminho de componente para child devices também pode chamar H5 depois de combinar operações Rx de listas locais; exige hub/câmara pai e TDP disponível.

**4. Origem headless não demonstrada**
- O inventário de chamadas directas a H5 exportado nesta auditoria aponta para callbacks/repos de câmara, hub, power strip e relay. Não foi encontrado, neste conjunto de callsites, um caminho directo de Application ou FCM para `CommonCameraRepository.syncComponentInfoAndDeviceInfo()`, `Lxy0/c.v0()` ou H5.
- A ligação `H5 → iDeviceProvider.v0 → Lxy0/c.v0 → syncComponentInfoAndDeviceInfo → H3` está tecnicamente fechada; o trigger que inicia H5 para a MC210 durante cold start/background não está.
- A análise não prova que nunca exista um caminho indirecto fora do âmbito dos callsites exportados; prova apenas que não foi identificado nesta auditoria. Não atribuir ao FCM uma sincronização automática de componentes que o DEX analisado não demonstra.

**Conclusão Run72**
- O provider de câmara está correctamente identificado e a operação é subscrita pelo manager, mas o contrato de `syncComponentInfoAndDeviceInfo()` não aguarda a conclusão da obtenção H3. A conclusão do provider não é um sinal de readiness para exportação SD.
- Não existe ainda prova de trigger headless/cold-start que garanta para a MC210: dispositivo materializado, contexto válido, CameraComponent obtido e `RECORD_DOWNLOAD >= 2`.
- Readiness deve ser construída sobre estado individual da MC210 e sobre conclusão observável da obtenção H3 (ou uma chamada equivalente cuja resposta contenha o CameraComponent), seguida de verificação explícita da versão RECORD_DOWNLOAD. Não usar `n0`, `y2()/V`, `c0`, retorno de H5 ou retorno de `v0()` como substitutos.
- Próxima etapa: identificar o mecanismo de refresh de inventário que chama H5 em background/cold-start para uma câmara standalone, incluindo os callers completos de `X2/Y2/Z2` e as tarefas/callbacks que os registam; em paralelo, mapear a cadeia Rx concreta de H3 até à atribuição `c3()` para desenhar um adaptador de readiness que espere a resposta real. Só depois avaliar uma PoC controlada.
- Sem alteração APK, motor SD ou fallback Accessibility; sem teste runtime/Pixel. O fallback 0.11.11 mantém-se como caminho comprovado.


### Run73 — auditoria da cadeia Rx, callbacks e raízes headless (28-12-2026)

**Integridade e âmbito**
- Workflow `.github/workflows/mc210-sd-component-readiness-rx-chain-audit.yml`; commit analisado `c5b9f91191211d3c3c96b9d8b98153a03c101989`.
- Run `52326571688`, job `161834519378`: completed/success; todos os passos, incluindo extracção, rastreio de callers/callback handles/Rx e upload, concluídos.
- Artefacto `18061718866`, `mc210-sd-component-readiness-rx-chain-audit`, 334.064 bytes.
- ZIP local `/mnt/data/mc210-run73-audit.zip`; SHA-256 local e digest GitHub confirmados: `053b64a7ac41c88838b9b3d8413def46bea5cac814c68192cccf463f40f7b386`.
- Conteúdo: `readiness-rx-audit.txt`, `readiness-rx-callsites.json`, `readiness-rx-classes.json`, `readiness-rx-dex-api.json`, `readiness-rx-methods.json`. Análise estática dos DEX; sem execução do SDK, alteração APK ou teste Pixel.

**1. Cadeia de obtenção do CameraComponent — callbacks concretos fechados**
- `CommonCameraRepository.H3()` consulta o `TPCameraDeviceContext` e o respectivo `ALCameraDevice`. Se `getCameraComponent()` já devolver componente, retorna um resultado Rx imediato.
- Se o componente ainda não existir, H3 obtém `thingUrl` e `thingName` do contexto e chama `ThingCloudRepository.C1(url, thingName)`.
- O callback `CommonCameraRepository$hh.apply(ThingComponentResult)` chama `CommonCameraRepository.t0(...)`, que converte a resposta em `CameraComponent` através da conversão já identificada em S1.
- O callback `CommonCameraRepository$sh.accept(CameraComponent)` chama `CommonCameraRepository.C0(...)`; C0 chama `CommonCameraRepository.c3(CameraComponent)`, que atribui o componente ao `ALCameraDevice` do contexto.
- Esta cadeia identifica um ponto concreto de conclusão: a resposta de H3 convertida e aplicada ao objecto de câmara. Depois dessa atribuição, a capacidade tem de ser consultada explicitamente em `CameraComponent.isSupportRemoteRecordDownload()` (RECORD_DOWNLOAD com versão >=2). A mera existência de um CameraComponent não é suficiente.

**2. O contrato de syncComponentInfoAndDeviceInfo continua a não aguardar H3**
- `Lxy0/c.v0(device)` devolve `CommonCameraRepository.syncComponentInfoAndDeviceInfo()`.
- No ramo em que H3 é necessário, `syncComponentInfoAndDeviceInfo()` chama H3 e subscreve-o internamente com `h1()`, mas não o encadeia no resultado Rx devolvido. Em paralelo, prossegue com a operação J3 e devolve essa cadeia.- Portanto, o chamador de v0 não pode tratar a conclusão do seu próprio Observable como conclusão da obtenção do CameraComponent. A atribuição em C0/c3 ocorre no callback separado de H3.
- `refreshComponentInfoAndDeviceInfo()` também não constitui uma barreira universal: tem filtros de dispositivo/subdevice/canal/online e devolve operações de refresh distintas. Não deve ser assumido que o retorno do refresh equivale a RECORD_DOWNLOAD pronto.

**3. H5 e reconciliação de dispositivos**
- `TPIoTClientManager.H5(deviceIdMD5, list, flag)` percorre/reconcilia o inventário e, para câmaras elegíveis online, resolve o provider via `g2(device)`, chama `iDeviceProvider.v0(device)`, liga um callback `Li81/r` e subscreve a operação com `h1()`.
- Isto confirma que H5 inicia a sincronização por dispositivo de forma assíncrona; não espera globalmente pela obtenção de todos os CameraComponents. A sincronização de cada câmara pode continuar depois de H5 regressar.
- Callbacks de sucesso/erro de CommonCameraRepository encaminham para H5 através de X2/Z2/Y2. F3 tem condições ligadas a NVR e estado online; `syncChildDeviceInfoAndComponentListByLocal()` está condicionado a câmara hub/dispositivos-filho. Estes caminhos não são, por si, triggers genéricos demonstrados para uma MC210 standalone.
- A restauração local `TPIoTClientManager.w4()` reconstrói as câmaras a partir de `only_camera_device_list`, materializa contextos e chama `ThingCloudRepository.a2(X2())`. Este callsite não é uma chamada directa a H5 nem prova, isoladamente, que o refresh CameraComponent da MC210 seja executado e concluído durante o cold start.
- O rastreio de métodos/callsites desta Run não fechou uma raiz Application/FCM que garanta chamar H5 para a MC210 standalone em background. Também não demonstrou uma espera do FCM pelo callback hh/sh/C0.

**4. Implicação arquitectural para a nossa readiness**
- A sequência segura não é «manager existe → provider v0 terminou → exportar». É: localizar MC210 no manager → obter contexto específico → assegurar que H3 foi concluído (ou obter CameraComponent por uma operação equivalente que devolva a resposta) → confirmar que o componente foi atribuído ao mesmo ALCameraDevice → verificar RECORD_DOWNLOAD >=2 → só então construir/submeter o pedido SD.
- Um adaptador próprio pode usar a resposta Rx de H3 directamente como barreira, ou observar um callback explícito equivalente, sem depender de polling de LiveData global nem de retorno de H5/v0. A implementação ainda tem de respeitar o container, contexto e ciclo de vida oficiais; não reutilizar isoladamente classes que dependem do DI global.
- A atribuição c3 é um ponto de estado observável, mas a abordagem preferível é preservar o resultado/callback da operação que obteve o componente e verificar a versão no mesmo objecto, evitando corrida entre leitura e substituição do dispositivo.- Não se deve chamar H3 indiscriminadamente antes de confirmar contexto, identidade e condições do dispositivo; o método tem pressupostos de `TPCameraDeviceContext`, Thing URL e Thing name.

**Conclusão Run73**
- A cadeia de callback de H3 até à atribuição do CameraComponent está agora fechada: `H3 → ThingCloudRepository.C1 → hh.apply/t0 → sh.accept/C0 → c3`.
- A falta de barreira assíncrona identificada na Run72 foi confirmada e detalhada: `syncComponentInfoAndDeviceInfo()` subscreve H3 internamente, não aguarda o resultado no Observable devolvido.
- H5 subscreve a sincronização por câmara sem espera global. Não foi demonstrado que a restauração cache/cold-start execute um trigger que assegure H3 concluído para a MC210 antes de chegar FCM.
- Próxima etapa: seguir o ponto de entrada real de `TPIoTClientManager.H5` e os callbacks X2/Y2/Z2 até aos métodos que os registam, verificando se algum é iniciado pelo bootstrap headless em cold start. Em paralelo, especificar a barreira Rx própria para H3 e a validação de RECORD_DOWNLOAD. Só depois desenhar a PoC controlada de readiness.
- Sem alteração APK, motor SD ou fallback Accessibility; sem teste runtime/Pixel. O fallback 0.11.11 mantém-se como caminho comprovado.


### Run74 — auditoria dirigida das raízes headless e callbacks de refresh (01-01-2027)

- A análise da Run73 foi consolidada: a cadeia de H3 até à atribuição de CameraComponent está fechada, mas H5/v0 não são barreiras de conclusão e não foi demonstrado um trigger cold-start/headless para MC210 standalone.
- Foi criado o workflow `.github/workflows/mc210-sd-headless-refresh-root-audit.yml` para aprofundar os callsites exactos de X2/Y2/Z2, H3/C0/c3, os callbacks hh/sh, o registo e execução de RestoreCachedDeviceListTask, Ll90/d$f.run, W2/w4/U4/V4, AppContext e os handlers FCM.- Commit inicial do workflow: `a09108b46f57652e46ca48e0623f1e3dfdea7407`; commit de activação/re-trigger: `6ba524b38fa6c7a0a0ccc995f1dc856b90d3a207`.
- Run `53135823585`, job `164542304030`: detectado como `in_progress` em 01-01-2027; checkout em execução na última consulta. Ainda sem resultado técnico ou artefacto. Não assumir sucesso.
- O workflow verifica o SHA-256 do APKM oficial antes de extrair DEX e usa Androguard para mapear métodos/callsites; é análise estática, sem executar a aplicação, chamar APIs cloud, alterar APK ou testar no Pixel.
- Próximo passo: acompanhar a Run74 até conclusão, validar os passos e o artefacto, analisar os callsites de forma selectiva e actualizar este documento com conclusões verificadas. Não iniciar PoC Android/runtime nem alterar o fallback 0.11.11 antes de fechar a raiz headless e a barreira H3.


### Run74 — resultados da auditoria headless e callbacks (01-01-2027)

- Foram executadas duas runs do mesmo workflow:
  - Run `53135823585`, job `164542304030`, artefacto `18399969456`;
  - Run `53135842724`, job `164542365695`, artefacto `18400535653`.
  - Ambas terminaram `completed/success`; todos os passos, incluindo verificação do APKM, extracção DEX, auditoria e upload, concluíram com sucesso.
- Os dois ZIPs têm os mesmos quatro ficheiros internos, byte-a-byte. O hash SHA-256 dos ZIPs difere devido a metadados/serialização do contentor; não são duas análises técnicas diferentes.
- Artefacto analisado com Python: `mc210-run74-audit.zip`, 496.119 bytes, SHA-256 `c2536b82e50797f9a81c74371fa7c3e5e754b3535a9720474833804545087c2e`. Conteúdo: relatório TXT (2.208.075 bytes), callsites JSON (3.608.785), classes JSON (61.376), métodos JSON (517.863). O artefacto duplicado foi também descarregado e comparado; os quatro ficheiros internos são idênticos.- O relatório enumera 185 classes, 245 métodos seleccionados e 463 callsites, mas o contador de callsites é inflacionado pelo padrão genérico `AppContext;->`. A interpretação foi feita filtrando referências exactas aos métodos-alvo; não usar o total 463 como número de chamadores relevantes.

**Novas conclusões verificadas**
- `Ll90/d` estende `com.tplink.libbaseui.base.core.AppContext`. O método `Ll90/d.l(Application, TCAccountContext)` regista cinco tarefas no dispatcher `gc/f`, incluindo `Ll90/d$f` (identificada no código pelo nome `RestoreCachedDeviceListTask`), e depois chama `gc/f.m()` e `gc/f.b()` para iniciar/fechar a fase de despacho.
- O corpo de `Ll90/d$f.run()` foi confirmado: obtém o container global `Lfx0/a.h()`, resolve `TPIoTClientManager` por DI, obtém o identificador/estado de plataforma através de `AppContext.k()` e chama `TPIoTClientManager.W2(appType, state)`. Portanto, o task de restauro não é apenas uma classe registada: existe um executor concreto que invoca W2.
- `TPIoTClientManager.W2()` chama `w4()`; o caminho de restauro materializa a lista cacheada e prepara contextos de dispositivo. Isto confirma uma raiz real de inicialização headless dentro do subsistema Tapo/MERCUSYS, condicionada à inicialização prévia do container e do contexto de conta.
- A classe `Ll90/d$f` estende `Lgc/c`. A Run74 não determinou ainda, com precisão suficiente, se esta tarefa é marcada como `needsAwait`, nem se `gc/f.b()` espera pela sua conclusão ou apenas por um subconjunto de tarefas. Não assumir que o restauro termina antes do FCM.
- O `AppContext` MERCUSYS declara `onCreate()` e chama o seu método de inicialização `l()`. Este método invoca `Lvq1/a$a.l(Application)`; a ligação exacta entre esse bridge e `Ll90/d.l(Application, TCAccountContext)` ainda não ficou fechada nesta auditoria. Existe também um callsite de `Lvq1/a$a.j(Application, TCAccountContext, Class)` que invoca `Ll90/d.l`, mas não foi demonstrado que seja o mesmo caminho executado no cold start sem UI.
- `CommonCameraRepository.H3()` chama `ThingCloudRepository.C1(thingUrl, thingName)`, cria os callbacks concretos `com.tplink.libtapocameraapi.repo.hh` e `...repo.sh`, e encadeia-os no Rx. O callback de sucesso `sh.accept` converge em `C0`, que chama `c3(CameraComponent)` para atribuir o componente. O callback de erro é ligado por `hh`; a associação exacta do método bridge/callback deve ser lida na próxima auditoria dirigida.
- `CommonCameraRepository.X2()`, `Y2()` e `Z2()` chamam H5 para o deviceId do contexto corrente; X2/Z2 passam a lista de resultados com flag true, Y2 passa lista nula/flag false. Estes métodos são callbacks de refresh de inventário e não constituem por si uma raiz universal para MC210 standalone.
- Os chamadores directos identificados de H5 continuam a incluir CommonCameraRepository e repositórios de hubs/PowerStrip/Relay/SwitchStrip. Não apareceu um caller de H5 proveniente do handler FCM de movimento/pessoa.
- O handler FCM continua a encaminhar a mensagem para `TapoFirebaseMessagingService.t(RemoteMessage)`; a auditoria não encontrou ligação directa FCM→H3 nem FCM→H5 como barreira de prontidão.

**Interpretação e próxima etapa**
- A Run74 melhora a conclusão anterior: há um executor concreto de restauro headless (`RestoreCachedDeviceListTask → W2 → w4`), pelo que já não é correcto dizer que não existe qualquer executor de restauro em background.
- Continua por provar que o bootstrap MERCUSYS invoca esse executor no cold start e que a restauração termina antes de a notificação FCM tentar exportar. Também não está provado que o restauro por si execute `H3()` e atribua `CameraComponent` para a MC210.
- Próxima auditoria: fechar o bridge `AppContext.onCreate → AppContext.l → vq1/a$a.l/j → Ll90/d.l`; inspeccionar `Lgc/c` e `Lgc/f` para a semântica exacta de `needsAwait`, ordenação, dispatch e timeout; mapear o callback `hh`/erro; e determinar se o restauro/cache materializa a MC210 antes de FCM.
- Manter a barreira de exportação: só submeter GetDownload depois de identificar o mesmo ALCameraDevice, aguardar H3 ou resposta equivalente, confirmar atribuição e verificar `RECORD_DOWNLOAD >= 2`. Não alterar o fallback 0.11.11 nem iniciar PoC Android antes de fechar estes pontos.


### Run75 — auditoria da ordem de bootstrap headless e callback de erro H3 (01-01-2027)

- Criado workflow `.github/workflows/mc210-sd-headless-bootstrap-order-audit.yml`; commit `8350226ad6fff28f13c077ca4b9a069c71231c03` desencadeia a execução por push.
- Auditoria dirigida ao bridge AppContext→vq1/a$a→Ll90/d.l, às classes Lgc/c e Lgc/f (semântica de needsAwait, ordenação, dispatch e timeout) e ao callback de erro CommonCameraRepository$hh.
- O workflow verifica o SHA-256 do APKM oficial e faz análise estática DEX. Não executa a aplicação, não chama APIs cloud, não altera APK e não testa o Pixel.
- Artefacto esperado: `mc210-sd-headless-bootstrap-order-audit`. A run ID/job/artefacto serão registados após confirmação pelo GitHub; não presumir sucesso.
- Critério: determinar se o bootstrap cold-start invoca Ll90/d.l, se RestoreCachedDeviceListTask é awaited e se o restauro termina antes do FCM; mapear callback de erro H3. Manter a barreira RECORD_DOWNLOAD >=2 e o fallback 0.11.11 sem alterações.


### Run75 — resultados: raiz de bootstrap confirmada e semântica do dispatcher parcialmente fechada (01-01-2027)

- Workflow `.github/workflows/mc210-sd-headless-bootstrap-order-audit.yml`; commit `8350226ad6fff28f13c077ca4b9a069c71231c03`.
- Run `53136750766`, job `164545225058`: `completed/success`. Artefacto `18401041493`, `mc210-sd-headless-bootstrap-order-audit`, 539.579 bytes, SHA-256 `c3fc72cc7c3a0a6a0be84ac47da1aacd235f8b41d883d5de5e43ef7de20dbc0d`. ZIP descarregado e inspeccionado em `/mnt/data/mc210-run75-audit.zip`.

**Raiz cold-start agora fechada**
- `com.tplink.mercusys.component.core.lifecycle.AppContext.onCreate()` chama `l()` e, depois, obtém `Llt/b` via `b81/a.i()` e chama `Lvq1/a.g(Application, Llt/b, WelcomeActivity.class)`.
- `Lvq1/a.g()` delega em `Lvq1/a$a.j(Application, Llt/b, Class)`. O método valida os argumentos, chama `Lvq1/a.c()` para obter `Ll90/d` e invoca efectivamente `Ll90/d.l(Application, Llt/b)`; depois regista a classe de Activity.
- `Ll90/d.l()` regista as tarefas `Ll90/d$e`, `$c`, `$g`, `$f` (RestoreCachedDeviceListTask) e `$d` no dispatcher `Lgc/f`, chama `m()` e depois `b()`.
- Assim, ao contrário da incerteza da Run74, a cadeia de chamada cold-start AppContext→bootstrap MERCUSYS→Ll90/d.l está demonstrada estaticamente. Isto confirma que o executor de restauro é registado e despachado no arranque da Application, não apenas num fluxo de UI separado.

**Dispatcher e limite temporal**
- `Lgc/f.m()` exige execução na UI thread; prepara a lista de tarefas, calcula o conjunto de tarefas com await, cria CountDownLatch com o contador `needsAwait`, agenda as tarefas assíncronas e executa as tarefas main-thread.
- `Lgc/f.b()` espera no máximo 10.000 ms pela CountDownLatch quando o contador é maior que zero; regista sucesso ou timeout e devolve. Portanto, o bootstrap pode bloquear até 10 s, mas não garante espera ilimitada nem sucesso de todas as tarefas.
- `Lgc/f.a(task)` regista a tarefa e incrementa o contador apenas quando `f(task)` indica que ela pertence ao conjunto awaited. `Lgc/f.g(task)` remove a tarefa awaited e decrementa o contador/latch quando a tarefa termina.
- Ainda falta fechar a implementação efectiva dos predicados herdados `Lgc/c.c()` e `Lgc/c.h()` para determinar se `Ll90/d$f` (RestoreCachedDeviceListTask) é awaited; a auditoria não deve presumir que o timeout de 10 s prova conclusão da restauração.
- O callback de erro H3 (`CommonCameraRepository$hh`) não foi identificado de forma inequívoca pelo nome obfuscado nesta extracção; permanece pendente.

**Próxima acção**
- Run76 dirigida: extrair todos os métodos/fields/overrides de `Lgc/c`, `Ll90/d$f` e tarefas irmãs, reconstruir os predicados que determinam needsAwait e verificar a classificação concreta de RestoreCachedDeviceListTask. Em paralelo, localizar por DEX method_id/constructor e callsite o callback de erro criado em H3, sem depender de nomes de classe presumidos.
- Não alterar APK, motor SD ou fallback 0.11.11. Ainda não há prova de que a MC210 tenha CameraComponent RECORD_DOWNLOAD >=2 disponível antes do FCM.


### Run76 — auditoria integral dos predicados de await e callbacks H3 (01-01-2027)

- Criado workflow `.github/workflows/mc210-sd-task-await-callback-resolution-audit.yml`; commit `228a550440c9c43ff3674d19e0e0834be095270f` desencadeia a execução por push.
- Extracção dirigida de todos os métodos de `Lgc/` e `Ll90/d$*`, incluindo métodos herdados/overrides e corpos completos, e de todos os métodos das classes `CommonCameraRepository` e respectivas classes internas para resolver a callback de erro H3 através de referências DEX.
- Mantém verificação SHA-256 do APKM oficial e análise estática; não executa a app, não chama cloud, não altera APK e não testa Pixel.
- Artefacto esperado: `mc210-sd-task-await-callback-resolution-audit`. Registar run/job/artefacto apenas após consulta ao GitHub.
- Prioridade: provar se `Ll90/d$f` satisfaz o predicado awaited, estabelecer se o seu `run()` conclui sincronamente ou dispara trabalho assíncrono e identificar a classe/callsite de erro H3. Não alterar fallback 0.11.11.


**Actualização Run76 (01-01-2027)**
- A primeira versão do workflow Run76 ficou malformada durante a geração do extractor e produziu runs `53137237077` e `53137245702` sem jobs nem artefactos; não são resultados técnicos e foram descartadas.
- O YAML foi corrigido a partir da definição validada da Run75. Commit corrigido: `b945138522d03a0f27e07932d7d3d172288ffbe3`.
- Execução válida associada: Run `53137276352`, job `164546874154`; último estado consultado `in_progress`. Objectivo: incluir todos os métodos de `Lgc/`, `Ll90/d$*` e `CommonCameraRepository*` para resolver o predicado awaited e os callbacks H3. Aguardar conclusão e validar artefacto antes de conclusões.



### Run76 — resultados: classificação real do restauro e dependências da tarefa (01-01-2027)

**Execução e integridade**
- Workflow: `.github/workflows/mc210-sd-task-await-callback-resolution-audit.yml`.
- Commit analisado: `b945138522d03a0f27e07932d7d3d172288ffbe3`.
- Run `53137276352`, job `164546874154`: `completed/success`; verificação/extracção APKM, auditoria DEX e upload concluídos.
- Artefacto `18401405230`, `mc210-sd-task-await-callback-resolution-audit`, 636.022 bytes. ZIP local `/mnt/data/mc210-run76-audit.zip`; SHA-256 `ba6371f5c6efe1cba89b62fd003f746f3d77337415e83e573db7da98345b2a07`.
- Conteúdo: `headless-refresh-audit.txt`, `headless-refresh-callsites.json`, `headless-refresh-classes.json`, `headless-refresh-methods.json`. Análise estática DEX; sem execução da app, pedidos cloud, alteração APK ou teste Pixel.

**1. Classificação efectiva de RestoreCachedDeviceListTask**
- `Ll90/d$f` é a classe identificada como `RestoreCachedDeviceListTask` e estende `Lgc/c`.
- Os métodos base `Lgc/c.c()` e `Lgc/c.h()` devolvem ambos `false`; a classe `Ll90/d$f` não os substitui no DEX auditado.
- `Lgc/f.f(task)` só classifica uma tarefa como awaited quando `c()==true` e `h()==false`. Como `Ll90/d$f.c()==false`, a tarefa **não incrementa o contador global needsAwait**.
- `Lgc/f.l(task)` vê `h()==false` e submete `Lgc/g` ao executor da tarefa; não a executa na lista main-thread.
- Conclusão inequívoca: `RestoreCachedDeviceListTask` é despachada em background e não faz parte da CountDownLatch global aguardada por `Lgc/f.b()`. O limite de 10 s não é uma garantia de conclusão do restauro.

**2. Dependências internas da tarefa**
- `Ll90/d$f.a()` declara três dependências: `AppContext$CloudEnvironmentInitTask`, `KasaConfigUtilsInitTask` e `AppContext$AppEnvironmentInitTask`.
- O dispatcher regista essas dependências em `Lgc/f.c(task)`; quando ainda não concluídas, a tarefa fica associada às classes dependentes e a sua CountDownLatch interna só é libertada quando as dependências satisfazem.
- `Lgc/g.run()` chama `Lgc/c.o()` antes de invocar `Ll90/d$f.run()`; portanto, a execução do restauro aguarda as três dependências próprias, mas essa espera é feita na thread da tarefa e não é propagada à barreira global de arranque.
- Depois da barreira interna, `Ll90/d$f.run()` resolve `TPIoTClientManager`, chama `W2(appType,state)` e termina a função. `W2/w4` e os refreshes de câmara continuam a ter operações assíncronas próprias, não cobertas por esta conclusão.

**3. Implicação para a corrida FCM**
- A raiz cold-start AppContext→bootstrap→`Ll90/d.l()` regista e despacha o restauro; porém, a tarefa é explicitamente não-awaited pelo dispatcher.
- O FCM não recebe qualquer barreira desta CountDownLatch que assegure que `W2/w4`, materialização da MC210, contexto IoT ou H3/CameraComponent já terminaram.
- Fica demonstrado o mecanismo de corrida: o processamento FCM pode avançar enquanto o restauro de dispositivos continua em background. Isto não prova que a corrida ocorra em todos os arranques, nem determina o atraso concreto no Pixel.
- A readiness da exportação tem de ser por dispositivo e explícita: aguardar a materialização do mesmo ALCameraDevice/contexto, obter o resultado de H3, confirmar atribuição e validar `RECORD_DOWNLOAD >= 2`. Não usar o fim do bootstrap nem o retorno de W2/H5/v0 como prova.

**4. Callback de erro H3 — ainda não resolvido**
- O corpo de `CommonCameraRepository.H3()` mostra criação de `com.tplink.libtapocameraapi.repo.hh` e `...repo.sh`; o callback de sucesso `sh.accept(Object)` foi incluído e chama C0/c3.
- O extractor desta Run não incluiu os corpos da classe `repo/hh` (o padrão de selecção abrangia CommonCameraRepository e classes internas, mas não a classe auxiliar obfuscada `repo/hh`). Assim, não é correcto declarar resolvido o callback de erro.
- A próxima auditoria deve incluir explicitamente `Lcom/tplink/libtapocameraapi/repo/hh;`, `.../sh;`, os seus métodos bridge/interfaces Rx e todos os callsites exactos de H3. Identificar a implementação de `onError/accept(Throwable)`, o tratamento do erro e se existe retry/fallback, sem assumir semântica a partir do nome obfuscado.

**Próxima acção**
- Run77: extracção DEX focada nas classes concretas `repo/hh` e `repo/sh`, interfaces Rx que implementam, construtores e métodos de subscrição de H3; incluir callsites de `ThingCloudRepository.C1` e a cadeia de erro/sucesso completa.
- Em paralelo, manter como resultado fechado que RestoreCachedDeviceListTask não é awaited globalmente, mas aguarda internamente as três tarefas de ambiente. Não alterar APK, motor SD ou fallback 0.11.11; não iniciar PoC até a cadeia de readiness estar fechada.



### Run77 — auditoria dirigida do callback de erro H3 (01-01-2027)

- Workflow criado: `.github/workflows/mc210-sd-h3-error-callback-audit.yml`.
- Commits de criação/activação: `48d7622e15bbe9290addbcfbfa03eaf8ad23f79e` e `2ef934ba00c9c5dddbb29e75d76131378f8bd6f0`.
- Run `53137711896`, workflow ID `476674875`, run_number 1; último estado observado `in_progress` (01-01-2027 12:21 UTC). Ainda não há resultado técnico nem artefacto.
- Extracção inclui explicitamente as classes DEX `Lcom/tplink/libtapocameraapi/repo/hh;` e `.../sh;`, respectivos métodos/constructors/bridge methods, implementações de interfaces Rx `xv1/l` e `xv1/g`, callsites de H3 e cadeia de subscrição. Artefacto esperado: `mc210-sd-h3-error-callback-audit`.
- O workflow verifica o SHA-256 do APKM oficial e limita-se a análise estática DEX. Não executa a aplicação, não faz pedidos cloud, não altera APK e não testa o Pixel.
- Próxima acção: consultar o job da Run77; após sucesso, descarregar/verificar o artefacto e identificar o callback de erro, a semântica Rx e eventual retry/fallback. Não alterar a app nem o fallback 0.11.11 nesta etapa.
- Actualização de execução: job `164548227056`; checkout e verificação/extracção do APKM concluídos; extractor dirigido em execução. Sem artefacto até esta consulta.


### Run77 — resultados: H3 não tem callback de erro explícito (01-01-2027)

**Execução e integridade**
- Workflow: `.github/workflows/mc210-sd-h3-error-callback-audit.yml`.
- Commit da execução: `2ef934ba00c9c5dddbb29e75d76131378f8bd6f0` (workflow criado no commit `48d7622e15bbe9290addbcfbfa03eaf8ad23f79e`).
- Run `53137711896`, job `164548227056`: `completed/success`; verificação/extracção APKM, análise DEX e upload concluídos.
- Artefacto `18401590019`, `mc210-sd-h3-error-callback-audit`, 178.854 bytes; ZIP local `/mnt/data/mc210-run77-audit.zip`; SHA-256 `4dcf201ed9ae506676547ab80851a89dc9a56bed2fc643286382733f3358ca48` (igual ao digest GitHub).
- Conteúdo: `h3-callback-audit.txt`, callsites/classes/methods JSON e mapa de implementações Rx. Análise estática DEX; sem execução da app, pedidos cloud, alteração APK ou teste Pixel.

**Cadeia H3 efectivamente confirmada**
- `CommonCameraRepository.H3()` consulta primeiro o `ALCameraDevice` do `TPCameraDeviceContext`; se já tiver `CameraComponent`, devolve um Observable concluído sem novo pedido.
- Se não existir, chama `ThingCloudRepository.C1(thingUrl, thingName)`, aplica `repo.hh` por `y0()` e `repo.sh` por `T()`, devolvendo o Observable composto.
- `repo.hh.apply(Object)` recebe `ThingComponentResult` e chama `CommonCameraRepository.t0(...)`, que converte a resposta em `CameraComponent`.
- `repo.sh.accept(Object)` recebe o `CameraComponent` e chama `C0(...)`; a cadeia converge em `c3(CameraComponent)`, que atribui o componente ao `ALCameraDevice`.
- Os dois tipos de callback são concretos e identificados. Porém, `repo.hh` é o mapper de sucesso, não um callback de erro: a assinatura `apply(Object)` e o corpo confirmam transformação de `ThingComponentResult`.
- `repo.sh` é o consumidor de sucesso. A cadeia H3 não instala um callback explícito de erro no callsite mostrado. Não existe, portanto, um `onError` H3 dedicado que possa ser confundido com `hh`.

**Semântica e limite do resultado**
- `y0()` transforma a emissão; `T()` consome o valor transformado. A chamada H3 devolve o Observable, mas os caminhos anteriormente analisados em `syncComponentInfoAndDeviceInfo()` chamam `h1()` internamente e não encadeiam a conclusão H3 no Observable exterior.
- Uma falha de `ThingCloudRepository.C1()` propaga-se pelo mecanismo Rx para a subscrição criada por `h1()`; o callback de sucesso `sh.accept` não é chamado. A auditoria não encontrou um tratamento de erro H3 local, retry explícito ou fallback local na cadeia H3.
- Não inferir que `h1()` engole ou regista o erro sem inspeccionar a implementação concreta do operador de subscrição e o seu error consumer. A ausência de callback local significa que o comportamento terminal depende da implementação Rx/subscriber global.
- Para a MC210 Alert, a barreira própria deve usar subscrição controlada com handlers explícitos de sucesso e erro, timeout, cancelamento e retry limitado. Só declarar READY depois de confirmar que o mesmo `ALCameraDevice` recebeu o `CameraComponent` e que `RECORD_DOWNLOAD >= 2`.

**Próxima auditoria**
- Run78: resolver a implementação concreta de `tv1/r.h1()` e a forma como Rx trata erros sem consumer explícito; seguir `ThingCloudRepository.C1()` até aos schedulers, disposables e possíveis retries; determinar se existe estado de erro observável ou callback global.
- Em paralelo, desenhar uma barreira de readiness por dispositivo, sem depender de flags globais nem do retorno de H5/v0/W2. A barreira deve verificar identidade do device/context, resultado H3, atribuição efectiva, capacidade RECORD_DOWNLOAD versão >=2 e terminar com erro/timeout controlado.
- Não alterar APK, motor SD ou fallback 0.11.11. Não iniciar PoC runtime até a sequência de inicialização e o contrato de subscrição estarem suficientemente fundamentados.


### Run78 — auditoria da propagação de erros Rx em H3 (01-01-2027)

- Criado workflow `.github/workflows/mc210-sd-h3-rx-error-propagation-audit.yml` para inspeccionar a implementação concreta de `tv1/r.h1()`, os operadores Rx usados em H3 (`y0/T`), `ThingCloudRepository.C1()`, schedulers, disposables e callsites de subscrição/erro.
- Commit de criação: `ad17193c580bf38309bd16aec0eceec86765055f`; commit adicional de activação: `d83c259420c82fba36465704b729234325a0f34d`.
- Run `53140566328`, workflow ID `476696289`, job ainda não validado na última consulta; estado `in_progress`. A execução foi detectada no endpoint de Actions com head SHA `ad17193c580bf38309bd16aec0eceec86765055f`. Artefacto esperado: `mc210-sd-h3-rx-error-propagation-audit`.
- Extractor inclui corpos completos de `tv1/r`, `tv1/a`, `ThingCloudRepository`, `CommonCameraRepository`, classes internas dos repositórios e todos os callsites DEX que referenciam `h1/C1/y0/T/subscribe/onError`.
- Análise estática apenas; não executa a app, não chama a cloud, não altera APK e não testa o Pixel. Próxima acção: consultar Run78, validar artefacto e fechar a política de erro/timeout/cancelamento antes de desenhar a barreira de readiness.

### Run78 — resultados: propagação Rx e ausência de retry em H3 (02-01-2027)

**Execução e integridade**
- Workflow: `.github/workflows/mc210-sd-h3-rx-error-propagation-audit.yml`.
- Commit analisado: `ad17193c580bf38309bd16aec0eceec86765055f`.
- Run `53140566328`, job `164557143915`: `completed/success`; verificação APKM, extracção DEX, auditoria Rx e upload concluídos.
- Artefacto `18402585585`, `mc210-sd-h3-rx-error-propagation-audit`, 6.123.566 bytes; ZIP local `/mnt/data/mc210-run78-audit.zip`; SHA-256 `afd97e1a9422d6a105dd12cd4816eb906955ccee42524edb7ca9db06af90a9b7`, igual ao digest GitHub.
- Conteúdo: `rx-core-classes.json`, `rx-core-methods.json`, `rx-error-propagation-audit.txt`, `rx-subscription-callsites.json`. Análise estática DEX; sem execução da app, pedidos cloud ou teste Pixel.

**Cadeia H3 e comportamento Rx confirmados**
- `CommonCameraRepository.H3()` chama `ThingCloudRepository.C1(thingUrl, thingName)`, aplica `y0(mapper)` com `repo.hh` e `T(consumer)` com `repo.sh`.
- `ThingCloudRepository.C1()` chama `ThingApi.getThingComponent(url, thingName)` e aplica `n1(scheduler)`; não contém operador de retry nem fallback.
- `y0()` é o operador de mapeamento; `T()` é o operador de efeito lateral/consumo do valor emitido. Nenhum dos dois instala handler de erro na cadeia H3. Erros do pedido ou do mapper propagam-se pelo Observable.
- `CommonCameraRepository.syncComponentInfoAndDeviceInfo()` chama `H3().h1()` e descarta o Disposable devolvido. Não encadeia H3 no Observable booleano exterior. Assim, o chamador de `v0()/H5()` não recebe um resultado que garanta que o componente foi obtido e atribuído.
- `h1()` cria uma subscrição LambdaObserver através de `l1()`, com callbacks default de Rx; o callsite H3 não fornece um consumidor de erro específico nem conserva o Disposable para cancelamento explícito. A análise estática mostra que o tratamento terminal depende do default consumer/Rx plugin, não de uma política de readiness por dispositivo.
- Não foi identificado retry explícito na cadeia H3/C1. A presença de operadores retry noutras áreas da APK não deve ser confundida com retry de getThingComponent.
- O callback de sucesso `repo.hh.apply(ThingComponentResult)` converte para `CameraComponent`; `repo.sh.accept(CameraComponent)` chama `C0/c3` e atribui ao `ALCameraDevice`. A atribuição é o sinal de sucesso a observar, não a conclusão do método exterior `syncComponentInfoAndDeviceInfo()`.

**Implicação de implementação**
- A MC210 Alert deve criar uma subscrição controlada própria (ou encapsular a chamada equivalente) com sucesso, erro, timeout, cancelamento e retry limitado com backoff. Não copiar o padrão `h1()` como barreira de readiness.
- O estado READY tem de ser validado por identidade: mesmo deviceId/contexto/ALCameraDevice; CameraComponent efectivamente atribuído; `RECORD_DOWNLOAD >= 2`. Se a resposta falhar, expirar ou não suportar a capacidade, não submeter GetDownload.
- A corrida já demonstrada no arranque (RestoreCachedDeviceListTask não awaited globalmente) torna esta barreira obrigatória, independentemente do timing habitual.

**Limites**
- A auditoria não prova comportamento de rede real, latência, política de retry de camadas HTTP inferiores ou execução do callback no Pixel. Também não prova que a MC210 concreta devolva RECORD_DOWNLOAD >=2.
- Não houve alteração à APK, execução do motor SD nem teste runtime. Fallback Accessibility 0.11.11 permanece intacto e comprovado.

### Run79 — auditoria do consumidor Rx default (02-01-2027)
- Criado workflow `.github/workflows/mc210-sd-rx-default-error-consumer-audit.yml`, commit `4bf21bf58a04f329069215851f1fac46149cb04d`.
- Objectivo: inspeccionar os métodos Rx default `h1/l1`, `Functions`, `LambdaObserver`, operadores de erro/timeout/retry e eventuais handlers globais, separando o comportamento default do caso específico H3.
- O workflow verifica o SHA-256 do APKM oficial e faz análise estática DEX. Não executa código MERCUSYS nem faz pedidos cloud.
- A consulta à API Actions e a `fetch_commit_workflow_runs` não devolveram ainda uma run associada ao commit `4bf21bf58a04f329069215851f1fac46149cb04d`. **Não afirmar que a Run79 arrancou**; o workflow foi criado, mas a execução continua por confirmar. Retoma: verificar a lista de Actions e, se necessário, criar um commit de activação que altere o próprio workflow; depois validar artefacto e checksum.
- Próxima etapa técnica, independentemente da Run79: fechar a especificação da barreira de readiness por dispositivo e mapear se existe uma forma suportada de invocar H3 sem Home UI, sem fabricar contexto nem executar código inter-app.

**Correcção operacional Run79 (02-01-2027)**
- A consulta posterior à lista de Actions identificou a execução que não tinha surgido na primeira consulta: Run `53323915216`, job `165138747699`, workflow `.github/workflows/mc210-sd-rx-default-error-consumer-audit.yml`, head SHA `4bf21bf58a04f329069215851f1fac46149cb04d`.
- Estado na última consulta: `in_progress`; verificação/extracção do APKM concluídas, auditoria Rx default em execução, upload pendente. A alteração documental e o commit de activação `3a973d7a6b4d26dc89a38286ad02d31ab582fc4e` não são o head SHA desta execução; a run foi desencadeada pelo commit de criação do workflow.
- A nota anterior de que ainda não existia run fica assim substituída. Não há ainda artefacto nem resultado Run79; consultar esta run antes de lançar outra.

### Run79 — auditoria do consumidor Rx por omissão (02-01-2027)

- Workflow: `.github/workflows/mc210-sd-rx-default-error-consumer-audit.yml`.
- Run `53323915216`, job `165138747699`: `completed/success`.
- Artefacto `18475754528`, 147.774 bytes; ZIP local `/mnt/data/mc210-run79-audit.zip`; SHA-256 `6b14a1bc5c0e43ab72e906051f9bfdf45c14b1295e963c6f23c7cb14c3562327`, igual ao digest GitHub.
- O artefacto contém `rx-default-error-audit.txt`, `rx-default-error-classes.json`, `rx-default-error-methods.json`.
- `Observable.h1()` chama `l1(Functions.f(), Functions.f-field, Functions.c, Functions.f())`, criando `LambdaObserver`. O segundo argumento (onError) é precisamente o singleton `Functions.f`; `LambdaObserver.hasCustomOnError()` compara-o com o mesmo singleton e conclui que não há handler de erro customizado. Em `LambdaObserver.onError()`, este caminho encaminha a falha para `RxJavaPlugins.onError` (`cw1/a.s(Throwable)`). Assim, erros H3 podem terminar no handler global RxJava, sem callback de erro específico da sincronização de componentes.
- O Disposable é devolvido por `h1()`, mas `syncComponentInfoAndDeviceInfo()` descarta-o. Não há cancelamento controlado nem retry explícito no callsite H3/C1. Os operadores retry encontrados noutras classes não demonstram retry nesta cadeia.
- Limite: o artefacto não extraiu a implementação concreta do handler global RxJava nem todas as classes internas Functions; a conclusão sobre o encaminhamento para o plugin é sustentada pelo bytecode de `LambdaObserver.onError()` e `h1()`. Não há teste runtime.

### Implementação Android 0.11.15 — primeira peça compilável da integração headless (02-01-2027)

**Código adicionado**
- `mc210-alert-poc/app/src/main/java/org/mc210alert/poc/MercusysSdReadinessGate.java`.
- `mc210-alert-poc/app/src/test/java/org/mc210alert/poc/MercusysSdReadinessGateTest.java`.
- `app/build.gradle.kts`: versionCode 26, versionName 0.11.15, JUnit 4.13.2.
- Workflow `.github/workflows/build-mc210-alert-poc.yml` alterado para executar `testDebugUnitTest` antes de `assembleDebug`.

**Contrato da barreira**
- Não fabrica IoT context nem deduz capacidade pelo nome/modelo da câmara.
- Exige deviceId e contextId esperados, obtidos pelo futuro adaptador real.
- Só emite READY quando o resultado corresponde ao mesmo deviceId e contexto e `RECORD_DOWNLOAD >= 2`.
- Três tentativas no máximo, timeout de 8 s por tentativa, backoff de 1 s e 2,5 s; erros, timeout, device/context mismatch e capacidade insuficiente não autorizam exportação.
- Devolve handle de cancelamento e reporta falha terminal tipada. A interface `ComponentProbe` é o ponto de ligação ainda por implementar ao SDK/contexto MERCUSYS real.

**Build e testes**
- Commits de código: `6557d44af9f0c1997b26b44b2ec306e3412dac3b` (classe), `0e4c3fb75697fd8e0cde62f7a44f580cbe826242` (testes), `d286931249f39f1233390bf9cd04065477e4758c` (Gradle 0.11.15), `df7ef0209c27440af66b6056d9c429d394b785b0` (workflow de build/testes).
- Run de build do commit final: `53324415595`, job `165140339526`; estado na última consulta `in_progress`, no passo `Run readiness gate unit tests`. Artefacto APK ainda não confirmado.
- Runs adicionais desencadeadas pelos commits intermédios: `53324396572`, `53324401003`, `53324406276`; não usar como validação final da combinação de código e workflow. A run do commit final é a referência.
- Não declarar APK criada, testes aprovados ou instalação no Pixel até obter conclusão da run e descarregar/validar o artefacto.

**Limite funcional explícito**
- A 0.11.15 ainda não invoca o motor SD: falta o adaptador real que materialize/obtenha o contexto IoT da MC210, execute H3 com callbacks próprios e forneça o ComponentSnapshot à barreira. O fallback Accessibility comprovado não foi alterado.
- Esta peça estabelece um contrato testável e impede que uma futura integração dispare GetDownload antes de validar identidade e capacidade. Não é ainda cumprimento do objectivo final.

**Próxima etapa de implementação**
1. Confirmar testes e APK debug 0.11.15 na Run53324415595.
2. Implementar adaptador de readiness sobre contexto e repositórios já inicializados; não carregar código MERCUSYS de outro APK nem contornar isolamento.
3. Ligar a barreira ao coordenador de exportação e só depois integrar GetDownload/sessão/MediaMuxer, mantendo o fallback até teste end-to-end.

**Fecho da build 0.11.15 (02-01-2027)**
- Run `53324415595`, job `165140339526`: `completed/success`; todos os passos concluídos, incluindo testes unitários, build debug, preparação da chave, build release assinado e upload.
- Artefacto debug `18475468635`, ZIP `mc210-alert-debug-apk`, 62.946 bytes, SHA-256 ZIP `afd215960b8088136237b71dbfa3cb33185ff7de6e5658d3992f8779e9c8a0dc`; APK extraída `/mnt/data/mc210-01115/app-debug.apk`, 66.734 bytes, SHA-256 `355857d91433e86e609baab7149b32fc8559fb48997e5476e83bcc527fc08258`.
- Artefacto release `18476052749`, ZIP `mc210-alert-release-signed`, 51.816 bytes, SHA-256 ZIP `63647d1bd4985a28c0fb21f234a490858508d8e69f8c83be8b5c442bdab59a7b`; APK extraída `/mnt/data/mc210-01115-release/app-release.apk`, 54.908 bytes, SHA-256 `0dcf9fdf53d35b187f110579982b4e2b21e85494e036ea2d0b5c80139c7ad945`.
- Os artefactos ZIP foram verificados contra os digests publicados pelo GitHub; os APKs foram extraídos e inspeccionados, confirmando a presença da classe `MercusysSdReadinessGate`. O passo de assinatura release terminou com sucesso no Gradle/Actions. `jarsigner` não valida assinatura APK v2/v3 e reporta unsigned por não encontrar assinatura JAR; não usar esse resultado para contradizer o sucesso da assinatura Android.
- Os testes unitários `testDebugUnitTest` passaram. O teste cobre sucesso com identidade/capacidade correctas, rejeição de contexto diferente com três tentativas e rejeição de RECORD_DOWNLOAD versão 1.
- **A 0.11.15 não foi instalada nem testada no Pixel.** A barreira está compilada e testada isoladamente, mas ainda não está ligada ao motor SD; não afirmar que já exporta gravações nativamente.
- Run de referência e artefactos: `https://github.com/sergilva/MC210-Alert-Research/actions/runs/53324415595`.
- O documento-mestre foi actualizado no commit `6291058b69a69f4757c8a0f96fce312836ab2616` antes do fecho da build; esta adenda regista o resultado final da Run53324415595.
