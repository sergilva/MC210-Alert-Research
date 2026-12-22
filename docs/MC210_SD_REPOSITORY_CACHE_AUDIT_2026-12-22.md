# MC210 — resultados da auditoria de repositórios e cache SD (22-12-2026)

## Execução

- Workflow: `.github/workflows/mc210-sd-repository-cache-audit.yml`
- Run: `51108051826`
- Job: `157820653451`
- Estado: completed / success.
- Commit analisado: `e01b0658549e3b9bd2b6637165d07d9feed8852b`.
- Artefacto: `17567072731` (`mc210-sd-repository-cache-audit`).
- SHA-256 ZIP: `6db5ac97d7e1a802dcb69193ba8d188152629afb9c7d6a4238a34c83b754b678`.
- Extracção: 12 076 métodos DEX relevantes, incluindo métodos de repositórios e classes de modelo/cache.
- Análise exclusivamente estática.

## Descobertas

### 1. O método g4 ainda depende de uma lambda não extraída

- `TPIoTClientManager.g4(deviceTypes, refreshInfo)` chama `A2(deviceTypes)`, aplica uma transformação com uma classe lambda e termina com callback `TPIoTClientManager$p0`.
- `A2` cria uma sequência Rx a partir da lista de tipos e usa a lambda `i81/o`. A extracção anterior filtrou métodos pelo nome/classe e não incluiu essa classe lambda.
- Assim, ainda não está provado qual o método exacto de `ThingCloudRepository` ou `TCDeviceRepository` chamado para cada tipo, nem qual a chamada específica que selecciona o tipo de câmara MERCUSYS.
- O método `ThingCloudRepository.L1(ThingListPageParams, String, boolean)` é uma entrada de listagem paginada; usa `ThingApi` através de uma lambda interna. `R0/U0` agregam páginas e convertem `ThingInfo` em `ThingDevice`. A ligação exacta deste percurso a `g4` fica por provar até extrair as classes internas/lambdas.

### 2. A cache oficial não é um simples ficheiro genérico

- `TPIoTClientManager.w4()` obtém a identidade da conta cloud através do estado interno do gestor e deriva uma chave/nome de armazenamento com `jc1/a.h(...)`.
- Lê a lista de câmaras da chave lógica `only_camera_device_list`, usando `Lix0/i.d(..., CameraDeviceCache.class)`.
- Para cada `CameraDeviceCache`, constrói `ALCameraDevice(CameraDeviceCache)`, usa o identificador interno como chave do mapa e cria o contexto de câmara através de `U4()`.
- `TPIoTClientManager.x3(Boolean)` é o caminho de persistência: percorre o mapa interno, converte cada `ALCameraDevice` em `CameraDeviceCache` e escreve a lista com `Lix0/i.i(...)`, na mesma área lógica `only_camera_device_list`.
- O construtor `CameraDeviceCache(ALCameraDevice)` conserva, entre outros dados, o modelo cloud do dispositivo, o modelo Thing, `CameraBasicInfo`, estado online, dados LAT, dados de canal, informação TDP e capacidade WebRTC.
- Logo, a cache guarda precisamente os modelos e capacidades necessários à reconstrução. Não é equivalente ao registo simplificado obtido por AccountV2.

### 3. CameraComponent vem de CameraBasicInfo

- `ALCameraDevice.getCameraComponent()` não consulta a cloud nem constrói capacidades. Devolve `cameraBasicInfo.getCameraComponent()` quando `CameraBasicInfo` existe; caso contrário devolve null.
- A disponibilidade do selector de motor e de capacidades SD depende, portanto, de um `CameraBasicInfo` real, populado pelo modelo cloud/cache.
- Criar manualmente um `ALCameraDevice` com apenas ID/modelo/alias não satisfaz este requisito.

### 4. Implicação para uma aplicação separada

- A cache é persistida no armazenamento privado da aplicação oficial, com chaves derivadas da conta. Uma aplicação Android independente não pode ler directamente as preferências/ficheiros privados de `com.mercusys.halo` devido ao isolamento de UID/sandbox.
- Não se deve tentar contornar o sandbox, copiar bases de dados privadas ou depender de paths internos. O caminho legítimo para uma aplicação separada é obter modelos completos através de APIs/repositórios oficialmente acessíveis ou receber um SDK/API distribuível e suportado.
- A integração do motor dentro de um processo/app próprio continua condicionada à inicialização legítima do contentor e à disponibilidade dos dados completos. Não há ainda prova de que o SDK permita esse bootstrap fora da MERCUSYS.

## Correcção metodológica e próxima auditoria

A extracção de 12 076 métodos permitiu identificar a lambda de `g4` como a lacuna restante. O filtro por classes não incluiu classes internas como `ThingCloudRepository$v`, `i81/o` e callbacks `TPIoTClientManager$`, pelo que foi criado um novo workflow que inclui todos os nomes internos e classes de callback:

- Workflow: `.github/workflows/mc210-sd-repository-lambda-audit.yml`
- Commit: `8556e6b656d3863cc3224a88e9805c31accacbd8`
- Run: `51127397876`
- Estado na última consulta: queued.

O objectivo é fechar o mapeamento de `g4 → A2 → lambda por tipo → repositório → ThingApi/TCDeviceRepository` e determinar os DTOs concretos usados para câmaras MERCUSYS.

## Estado de implementação

- Não foi criado código de exportação directa nem APK nova.
- O motor SD e a baseline funcional 0.11.11 permanecem inalterados.
- A integração sem interface MERCUSYS continua possível em princípio, mas ainda não demonstrada nem pronta para implementação.
- Não foram executadas operações mutáveis cloud nem divulgados identificadores/segredos.
