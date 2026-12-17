# MC210 Alert — descoberta cloud de dispositivos e auditoria de vídeo
**Data:** 2026-12-17  
**Branch:** `feature/mercusys-native-cloud-auth-0.11.0`  
**APKM analisado:** MERCUSYS 2.4.931, 17 DEX; binário validado no workflow.

> Este relatório separa factos confirmados por análise estática de questões ainda por resolver. Nenhum destes resultados prova, por si só, login real nem download cloud funcional.

## 1. Resultado da auditoria DeviceV2

Execução GitHub Actions `50109078957` concluída com sucesso.  
Artefacto `mc210-accountv2-smali-key-trace`, ID `17143426137`, SHA-256 `73d21a32364f0fb65f65a5b034fc7e6f49b6ca489ba0175ecb6d888c10317062`.

### 1.1 Call site REST correto

A chamada REST de paginação está em:

`com.tplink.libcloud.repository.TCDeviceRepository`

Não está em `com.tplink.libtpnetwork.TPCloudNetwork.repository.TCDeviceRepository`. A segunda classe tem um caminho de descoberta distinto, relacionado com Thing/MQTT, e não é o call site REST `DeviceV2Api.getDeviceListByPage`.

A cadeia REST confirmada é:

`TCDeviceRepository.G()` → `I(String[])` → `H(DeviceListPageParams)` → `P(DeviceListPageParams)` → `DeviceV2Api.getDeviceListByPage(appServerUrl, params)`.

- `G()` obtém a lista de tipos através de `pd1/a.a()` e chama `I(...)`.
- `I(...)` constrói `DeviceListPageParams` com `index=0`, `limit=20` e a lista recebida como `deviceTypeList`.
- `H(...)` chama `P(...)` e acumula os resultados/páginas através do callback interno.
- `P(...)` usa a instância `DeviceV2Api` do repositório, o URL de serviço de `lt/b.l()` e o endpoint `getDeviceListByPage`.
- O endpoint é POST em `{url}/api/v2/common/getDeviceListByPage` e declara `signature-required:true`.
- `T(DeviceListPageResult)` percorre `getDeviceList()` e converte cada `DeviceInfoResult` em `TCDeviceBean`.

### 1.2 Método que não serve para a MC210

O método `TCDeviceRepository.L()` constrói explicitamente a lista de tipos `TAPO_CAMERA`, `TAPO_DOORBELL` e `TAPO_HUB`. Não é o método a usar como prova de descoberta de uma câmara MERCUSYS.

### 1.3 Limite atual

Ainda não foram confirmados:
- os valores concretos devolvidos por `pd1/a.a()`;
- se a lista genérica de `G()` inclui o tipo de dispositivo da MC210;
- o percurso que converte o `TCDeviceBean` obtido por esta lista na representação `ALCameraDevice` usada pelo subsistema de câmaras;
- se a conta autenticada e o URL regional usados em runtime permitem obter a MC210.

A existência de `TCDeviceBean(DeviceInfoResult)` e dos campos `deviceId`, `deviceModel`, `deviceType`, `deviceName`, `alias`, `appServerUrl` e `appServerUrlV2` está confirmada, mas não basta para concluir que a MC210 é devolvida.

## 2. Conversão para ALCameraDevice — evidência parcial

Foi localizado um exemplo de conversão em `CameraSplendidMomentUtils.C(CloudSplendidMomentDevice)`: cria um `TCDeviceBean`, preenche deviceId, alias, deviceModel, deviceType e MAC, e constrói `ALCameraDevice(TCDeviceBean)`.

Este exemplo pertence ao fluxo Splendid Moment. Não demonstra que seja o conversor usado pelo fluxo geral de descoberta de dispositivos. A conversão geral continua a exigir um call site específico.

## 3. Auditoria alargada de descoberta e vídeo

Foi expandido o workflow `.github/workflows/mc210-mercusys-login-callgraph-audit.yml` para procurar, além da autenticação:
- `getDeviceListByPage`, `TCDeviceRepository.G/L` e `pd1/a`;
- `ALCameraDevice`, `TPCameraDeviceContext` e `TPIoTClientManager`;
- `isSupportRemoteRecordDownload` e `recordDownload`;
- `searchVideoOfDay`, `searchDateWithVideo`, `searchDetectionList`, `searchVideoWithUTC`, `getDeviceListWithVideoRange` e `searchVideoWithFilter`;
- `VideoDownLoader`, `VideoDataFetcher`, `VideoStreamConnection`, `GetDownloadRequest` e `recordDownloadOccupy`;
- `CameraComponent` e `cloud_video_device`.

Commit do workflow: `e2652539ff3111a61b2bd6e7261d72859d86fc65`.  
Execução: [50110356274](https://github.com/sergilva/MC210-Alert-Research/actions/runs/50110356274).  
No momento da redação, a execução estava `in_progress`; não existe ainda resultado nem artefacto desta auditoria alargada.

## 4. Próximas verificações obrigatórias

1. Obter o resultado da execução `50110356274` e inspecionar os métodos de `pd1/a`, incluindo o conteúdo de `a()`.
2. Identificar os chamadores de `TCDeviceRepository.G()` e a camada que converte os resultados para `ALCameraDevice`/contexto de câmara.
3. Identificar o `deviceType`/modelo concreto da MC210 e confirmar que o método de listagem correto a devolve.
4. Seguir o fluxo oficial de gravações cloud desde a seleção de dia/evento até à chamada RPC/API, identificador do vídeo, URL/stream e transferência.
5. Separar explicitamente cloud recording, gravação microSD/local, playback em tempo real e download remoto.
6. Só depois implementar o cliente de download. A 0.7.0 (cópia de ficheiros já existentes) continua rejeitada e a baseline funcional 0.6.0 deve permanecer intacta.

## 5. Estado de aceitação

| Componente | Estado |
|---|---|
| Login MERCUSYS e `appType` | Confirmado estaticamente |
| Cliente `AccountV2Api` com signer HMAC `pt/r` | Confirmado estaticamente |
| Endpoint REST de listagem paginada | Confirmado estaticamente |
| Método genérico de descoberta e paginação | Confirmado estaticamente |
| Inclusão da MC210 na lista devolvida | Por confirmar |
| Conversão geral para `ALCameraDevice` | Por confirmar |
| Catálogo de gravações cloud | Por confirmar |
| Download remoto direto da cloud | Não demonstrado |
| Teste real no Pixel 10 Pro | Não realizado |
| Baseline 0.6.0 | Preservar sem alterações |
