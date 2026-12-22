# MC210 — auditoria de classes internas e origem cloud dos dispositivos SD

Data: 22-12-2026  
Branch: `feature/mercusys-native-cloud-auth-0.11.0`  
Run: `51127397876` — commit `8556e6b656d3863cc3224a88e9805c31accacbd8`  
Job: `157888729482` — completed / success  
Artefacto: `17574534127`, `mc210-sd-repository-inner-callgraph`  
SHA-256 ZIP: `4ac76562df7c748700d91896459bdbd6e9c1a23813873bfe4a4324d4d0e14b27`

## Âmbito e método

O workflow extraiu o APKM oficial e analisou estaticamente os DEX, com 1693 métodos nas classes-alvo e classes internas de `ThingCloudRepository`, `TPIoTClientManager`, `TCDeviceRepository`, `CameraDeviceCache`, `ALCameraDevice` e dependências. Não executou o SDK, não iniciou sessão, não contactou a MC210 e não testou a transferência.

## Resultados confirmados

### 1. O caminho de sincronização por tipos

- `TPIoTClientManager.g4(deviceTypes, refreshInfo)` chama `A2(deviceTypes)`, instancia `Li81/o` com a lista de informação de refresh e aplica essa função à sequência Rx; no final liga o callback `TPIoTClientManager$p0`.
- `A2(List)` converte a lista recebida numa sequência Rx através de `Observable.fromIterable` (método estático `q0`). O método não faz por si a consulta cloud.
- O corpo da classe `Li81/o` não foi incluído no artefacto, apesar de a referência surgir no corpo de `g4`. Portanto, a transformação por tipo ainda não está resolvida.

### 2. A origem Thing Cloud está agora identificada até à API

- `ThingCloudRepository.R0(ThingListPageParams, String, boolean)` chama `L1(...)`, agrega páginas e aplica callbacks auxiliares.
- `ThingCloudRepository.U0(...)` usa igualmente `L1(...)`, com scheduler e transformação de resultados.
- `ThingCloudRepository.L1(...)` obtém a preparação comum do repositório e executa a consulta através da classe interna `ThingCloudRepository$v`.
- `ThingCloudRepository$v$a.a(ThingListPageParams)` chama explicitamente `ThingApi.getThingList(username, page, pageSize, ..., flags)`. Os dois booleanos finais são obtidos de métodos do repositório (`q0()` e `r0()`); não devem ser inventados ou fixados.
- Assim, o caminho cloud Thing foi reduzido a: `TPIoTClientManager.g4 → A2/Li81/o → ThingCloudRepository (R0/U0/L1) → ThingApi.getThingList → ThingListPageResult/ThingInfo → conversão/reconciliação`.
- A classe `ThingCloudRepository` e as suas classes internas foram efectivamente extraídas. A extracção anterior estava incompleta apenas quanto à lambda `Li81/o` e às classes de API/DTO necessárias para fechar a cadeia.

### 3. Repositório TCDevice

- O artefacto também inclui `com.tplink.libcloud.repository.TCDeviceRepository` e classes internas.
- O repositório contém conversão de `DeviceInfoResult` para `TCDeviceBean`, paginação de `DeviceListPageResult` e operações sobre detalhes de dispositivos.
- Este é um ramo distinto do Thing Cloud. A existência de ambos os repositórios não prova que a MC210 seja carregada pelos dois; é necessário seguir o filtro de tipos e a reconciliação em `TPIoTClientManager`.

## O que ainda não está demonstrado

- O corpo de `Li81/o`, que aplica a transformação por tipo em `g4`.
- Os argumentos concretos de `getThingList` para a família MERCUSYS e o significado dos parâmetros booleanos.
- Se a MC210 da conta aparece como `ThingDevice`, `TCDeviceBean` ou ambos.
- A resposta real da API para esta conta e a sequência exacta até `ALCameraDevice`, `CameraBasicInfo`, `CameraComponent` e `TPCameraDeviceContext`.
- A disponibilidade de um SDK redistribuível/licenciado para uma app independente.
- Qualquer execução do motor SD sem a Activity MERCUSYS.

## Decisão e próximo passo

A próxima auditoria deve incluir explicitamente:
1. todas as classes do pacote obfuscado `i81/`, incluindo `Li81/o`;
2. interface `ThingApi` e métodos `getThingList` / endpoints associados;
3. DTOs `ThingListPageParams`, `ThingListPageResult`, `ThingInfo`, `ThingDevice` e conversores;
4. métodos `TPIoTClientManager.g4/A2/S2/L3/M3` e callbacks, com referências externas;
5. repositório `TCDeviceRepository` e os respectivos DTOs/API, apenas para determinar se é ramo alternativo ou complementar.

Depois da extracção, comparar o caminho Thing e TCDevice e identificar a fonte efectiva da MC210. Não construir dispositivos sintéticos, não ler a sandbox privada da MERCUSYS, não contornar isolamento Android e não alterar a ponte de exportação validada. A integração directa continua por implementar e a análise continua estática.

## Estado do projecto

- A ponte UI de exportação SD continua a baseline de contingência; dois testes end-to-end consecutivos anteriores confirmaram MP4 integral em `DCIM/Halo`.
- A nova prioridade mantém-se: remover a dependência de abrir a Activity MERCUSYS quando o Pixel está bloqueado.
- Não foi criado `MercusysSdExportEngine`, não foi produzida APK de integração directa e não há prova de runtime autónomo.
