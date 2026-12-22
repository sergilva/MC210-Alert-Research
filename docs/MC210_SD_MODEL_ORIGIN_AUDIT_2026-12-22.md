# MC210 — auditoria da origem dos modelos cloud e capacidades SD (22-12-2026)

## Execução

- Workflow: `.github/workflows/mc210-sd-cloud-model-origin-audit.yml`
- Run: `51106287530`
- Job: `157814447446`
- Estado: completed / success.
- Commit analisado: `2ec3048c9022749232ee8cf32410b927aed666df`.
- Artefacto: `17567347672` (`mc210-sd-cloud-model-origin-audit`).
- SHA-256 ZIP: `54d9fdd8ba1c1721a404fe60a896e447c69430f0f9ac892ea3612f01cacfdb49`.
- Conteúdo: 1 445 métodos/callsites DEX extraídos, análise estática; não executa o runtime nem contacta a câmara.

## Resultados confirmados

### 1. O refresh parte de dispositivos já existentes e delega a consulta por família

- `TPIoTClientManager.f4(DeviceListRefreshOptions)` começa por copiar os dispositivos que já estão no mapa interno e classifica-os em listas de refresh.
- Depois chama `d2(List)` e, se houver tipos a actualizar, delega em `g4(deviceTypesToRefresh, deviceTypesToRefreshInfo)`.
- O corpo de `g4` não foi extraído nesta execução. Não é possível ainda afirmar quais os endpoints exactos, os DTOs de resposta nem a sequência de repositórios para a MC210.
- A auditoria identifica referências ao repositório `TCDeviceRepository` e a `ThingCloudRepository`, mas a presença dessas classes/callsites não basta para concluir qual deles fornece o registo específico da MC210.

### 2. Reconciliação cloud

- `TPIoTClientManager.S2(...)` reconcilia listas de `ThingDevice`, `TCDeviceBean` e dispositivos TDP/cache.
- Quando existe um `ThingDevice` sem objecto interno correspondente, o código chama `M3(ThingDevice)`; quando existe um `TCDeviceBean` sem objecto, chama `L3(TCDeviceBean)`.
- Se o dispositivo já existe, os modelos cloud são associados ao objecto existente e o estado de backup/cache é actualizado.
- `I5(List<TCDeviceBean>)` e `R5(List<ThingDevice>)` também actualizam o mapa e preparam o contexto através de `T4(...)`.
- A construção de `ALCameraDevice` depende dos modelos cloud completos e dos conversores oficiais. O catálogo AccountV2 já validado na MC210 Alert não é substituto destes modelos.

### 3. Restauração da cache

- `TPIoTClientManager.w4()` lê várias colecções de cache através de helpers de serialização, limpa e repovoa o mapa interno.
- Para câmaras, instancia `ALCameraDevice(CameraDeviceCache)`, usa o ID interno do objecto como chave e chama `U4(ALCameraDevice)`.
- `ALCameraDevice(CameraDeviceCache)` reconstrói propriedades a partir do cache, incluindo dados básicos e dados cloud associados quando presentes.
- A cache não é um simples registo do catálogo de dispositivos: a reconstrução depende dos tipos de cache, dos helpers de serialização e do contexto de conta.
- Ainda não se demonstrou que a MC210 concreta esteja presente na cache do Pixel nem foi identificada uma API pública suportada para ler essa cache a partir de outra aplicação.

### 4. Contexto e capacidades

- `T4(BaseALIoTDevice)` escolhe o contexto adequado; para câmaras, a cadeia passa por `V4(ALCameraDevice, accountContext)` e `U4(ALCameraDevice)`.
- `w1(ALCameraDevice)` converte o objecto real em `MediaDevice`; não cria o objecto nem sintetiza capacidades.
- A factory do motor SD precisa dos dados reais do dispositivo e do registo de capacidades. Não se devem fabricar `ALCameraDevice`, `CameraComponent`, `WifiCameraParam` ou flags de classificação a partir do alias/modelo REST.

## Avaliação

A auditoria reforça duas vias oficiais de obtenção de um objecto de câmara:

1. resposta cloud completa → reconciliação `S2` → `L3/M3` → contexto;
2. cache oficial → `w4` → `CameraDeviceCache` → `ALCameraDevice` → contexto.

Nenhuma está ainda demonstrada como utilizável autonomamente pela MC210 Alert. A primeira exige fechar `g4` e os DTOs/repositórios concretos. A segunda exige compreender e aceder legitimamente à cache e ao contexto oficial. Não foi criado motor de exportação nem APK nesta auditoria.

## Próxima auditoria dirigida

Foi criado o workflow `.github/workflows/mc210-sd-repository-cache-audit.yml` no commit `e01b0658549e3b9bd2b6637165d07d9feed8852b`. O objectivo é extrair os corpos completos dos métodos de `TCDeviceRepository`, `ThingCloudRepository`, `TPIoTClientManager.g4`, dos helpers de cache e dos construtores `CameraDeviceCache/ALCameraDevice`. O run correspondente ainda não estava disponível na consulta inicial após o commit.

## Estado de segurança

- Nenhuma credencial, token, ID de dispositivo, MAC ou identificador interno sensível foi incluído neste relatório.
- Nenhuma operação mutável cloud foi executada.
- Nenhum código proprietário foi copiado para a aplicação.
- A baseline 0.11.11/0.11.12 e a lógica de fallback Accessibility permanecem inalteradas.
