# MC210 Alert — estado do projeto e ponto de retoma
**Data:** 2026-12-17  
**Repositório:** `sergilva/MC210-Alert-Research`  
**Branch de trabalho de autenticação:** `feature/mercusys-native-cloud-auth-0.11.0`  
**Branch anterior de compatibilidade Tapo:** `feature/tapo-cloud-login-compatibility-0.10.0`  
**Branch de download cloud direto:** `feature/direct-cloud-download-0.9.0`

> Este documento é o registo operacional de continuidade. Distingue resultados já testados, resultados de auditoria estática e hipóteses ainda por provar. Não considerar uma inferência estática como autenticação ou download funcional.

## 1. Objetivo funcional — inalterado
Após cada notificação MERCUSYS de movimento ou pessoa relativa à MC210, a app deve, sem intervenção do utilizador:
1. receber e correlacionar a notificação com o evento/gravação corretos;
2. autenticar-se nos serviços cloud MERCUSYS;
3. obter a referência/metadata e os parâmetros de transferência do vídeo;
4. descarregar o conteúdo integral do vídeo diretamente, sem abrir a app MERCUSYS;
5. gravá-lo em armazenamento local persistente, preferencialmente `DCIM/MC210`;
6. verificar conclusão, tamanho/validade e evitar duplicados ou ficheiros parciais apresentados como prova.

A finalidade é preservar imediatamente uma cópia local utilizável como eventual prova, mesmo que a câmara ou o microSD sejam destruídos, perdidos ou fiquem inacessíveis.

## 2. Baseline funcional que não pode regredir
**MC210 Alert 0.6.0 é a baseline validada e deve permanecer preservada.**
- Notificações de movimento e de pessoa continuam a ser recebidas.
- Tocar na notificação abre a gravação/evento correspondente na app oficial MERCUSYS.
- O comportamento foi validado com a app fora das aplicações recentes e com o Pixel a usar dados móveis.
- A próxima funcionalidade é o download automático, sem abrir a MERCUSYS.

Não substituir nem enfraquecer a correlação/encaminhamento já validada. Implementar a nova cadeia em branch/commit separado e comparar com 0.6.0.

## 3. Resultado da experiência 0.7.0 — insuficiente
O utilizador avaliou a 0.7.0 como mera observação de uma pasta e cópia de ficheiros para outra. Os ficheiros já existiam no armazenamento local; não foi demonstrado um download novo a partir da cloud nem a reprodução automática do mecanismo oficial.
**Conclusão:** a 0.7.0 não satisfaz o requisito e não deve ser apresentada como mecanismo de importação/download. É necessário reconstruir o fluxo real de transferência da MERCUSYS.

## 4. APK oficial sob análise
- Ficheiro no repositório: `com.mercusys.halo.apkm` (Git LFS).
- Identificação: MERCUSYS 2.4.931.
- O workflow de auditoria verifica o SHA-256 do APKM: `fbd8b8daad2272f345bfcc8c5940b2ae370b3c67eb033ec2528d4ee062a92b2`.
- O APKM tem 252,989,286 bytes segundo o ponteiro LFS.
- O workflow extrai `base.apk` e os DEX para análise com Androguard 4.1.3.

## 5. Cadeia de notificação já investigada
Componentes/ficheiros identificados no desenvolvimento:
- `MercusysNotificationListener`
- `MercusysEventTimestamp`
- `MercusysEventStore`
- `MercusysMediaImporter`

A atividade exportada identificada no APK oficial:
`com.tplink.mercusys.component.notification.view.NotificationClickActivity`
- `exported=true`
- action `notification.CLICK`
- sem permissão declarada no componente, segundo a auditoria do Manifest.
- O componente encaminha/abre o evento/gravação; isto não demonstra que faça download do vídeo.

A cadeia de transferência que ficou assinalada para investigação estática:
`DownloadBean → VideoInfo → VideoDownLoader → VideoDataFetcher → VideoStreamConnection`
Também foram identificados nomes/superfícies a investigar, sem assumir ainda que constituam por si só o caminho completo: `GetDownloadRequest`, `recordDownloadOccupy`, `searchVideoOfDay`, `searchDateWithVideo`, `getDeviceInfo`, `recording_dates`, `DOWNLOAD_VIDEO`.

## 6. Auditorias/workflows encontrados no GitHub
Foram confirmados no repositório, entre outros:
- `.github/workflows/mc210-manifest-exported-component-verification.yml` — extrai APKM/base.apk e regista componentes do Manifest; o artefacto foi configurado para retenção de 30 dias num commit de 2026-12-16.
- `.github/workflows/mc210-official-download-ui-resource-audit.yml` — procura strings/recursos XML relacionados com playback/download/guardar/exportar. É auditoria de recursos de interface, não prova da cadeia de rede.
- `.github/workflows/mc210-tapo-cloud-compatibility-audit.yml` — analisa DEX procurando endpoints, autenticação, relay e superfícies de gravação/download; gera `cloud-compatibility-methods.json`, `cloud-compatibility-string-index.json` e `cloud-compatibility-audit.txt`.

Commits verificados:
- `2860b1b1ac334a485e0d2f4ecaf9f64534e636a6` — adiciona auditoria de recursos UI de download (2026-12-16).
- `da9ba7107d73d594f7c7dc3c9ce3538c92eb4814` — adiciona auditoria de compatibilidade cloud MERCUSYS/Tapo (2026-12-16).
- `677121783f67aecde15f656807bd2fdcd54d3727` — aumenta retenção do artefacto da auditoria Manifest para 30 dias (2026-12-16).

A existência dos workflows está confirmada; os conteúdos dos artefactos/resultados de execução não foram integralmente recuperados nesta sessão. Não afirmar resultados que dependam desses artefactos sem os consultar.

## 7. Autenticação cloud — estado exato e ressalvas
### Factos relatados a partir da análise Dalvik anterior
- `LoginViewModel.R2()` passa explicitamente `Mercusys_Halo_Android` para `TCAccountRepository.O0()`.
- Portanto, o `appType` do login MERCUSYS não deve ser substituído por `Tapo`.
- O utilizador relatou também que a análise encontrou semelhanças com OnTapo: endpoint `/api/v2/account/login`, API `AccountV2Api.loginByAccount`, assinatura HMAC-SHA1 e formato de assinatura baseado no digest MD5 do corpo, timestamp, nonce e caminho do pedido, incluindo timestamp constante `9999999999` na implementação Tapo.
- A auditoria anterior reportou AccessKey/SecretKey associadas à identidade OnTapo presentes no APK MERCUSYS.

### Ressalva crítica ainda por resolver
A mera presença de AccessKey/SecretKey Tapo no APK MERCUSYS **não prova** que sejam as chaves utilizadas pelo cliente HTTP concreto que constrói a instância de `AccountV2Api` usada no login MERCUSYS.
Foi observada a existência de mais de uma configuração/cliente HTTP assinado:
- um cliente obtém AccessKey/SecretKey através de um fornecedor de configuração;
- outro, associado a domínios `mercusyscloud.com`, obtém-nas por métodos próprios `Lyw0/a.d()` e `Lyw0/a.e()`.

A ligação entre `LoginViewModel.R2()` → `TCAccountRepository.O0()` → instância concreta de `AccountV2Api` → Retrofit/OkHttp client/interceptor → fornecedor de chaves ainda tem de ser demonstrada pelo fluxo de chamadas/código Dalvik.

**Não fixar ainda as chaves Tapo, o appType Tapo, a versão Tapo 3.20.512 ou qualquer perfil de assinatura como configuração final MERCUSYS.** Preservar o que é comum apenas depois de provar a cadeia real. A versão/parâmetros de cliente devem corresponder à MERCUSYS 2.4.931, quando identificados.

Nenhum login real com credenciais MERCUSYS nem pedido cloud autenticado está confirmado neste registo. Credenciais do utilizador nunca devem ser gravadas em logs, artefactos CI ou no repositório.

## 8. Próxima sequência de trabalho — prioridade
### A. Fechar a identidade de autenticação MERCUSYS (passo imediato)
1. Inspecionar o código DEX de `LoginViewModel.R2()` e `TCAccountRepository.O0()`, incluindo todos os métodos chamados e construtores/factories.
2. Seguir a criação/injeção da instância concreta de `AccountV2Api` usada por esse repositório.
3. Identificar Retrofit base URL, OkHttp client, interceptors, signer, configuração de headers e fornecedor exato de AccessKey/SecretKey.
4. Inspecionar os corpos Dalvik de `Lyw0/a.d()` e `Lyw0/a.e()` e provar se são ou não usados nessa cadeia.
5. Extrair o corpo completo do login, `appType=Mercusys_Halo_Android`, versão/build/identificadores de cliente, canonical string, timestamp, nonce e headers. Separar parâmetros comprovados de valores apenas observados no Tapo.
6. Só então implementar o perfil de login MERCUSYS no branch `feature/mercusys-native-cloud-auth-0.11.0`.
7. Testar com credenciais fornecidas pelo utilizador, sem as persistir; registar apenas status, nomes de campos não secretos e erros sanitizados.

### B. Depois do login: reconstruir o download verdadeiro
1. Seguir o fluxo oficial desde a lista/calendário de gravações até ao comando de download.
2. Identificar se há reserva/ocupação de gravação, URL/token temporário, relay, cifra/decifra, fragmentação/stream e confirmação de libertação.
3. Reproduzir o mesmo mecanismo em cliente próprio, sem iniciar UI MERCUSYS e sem depender de ficheiros previamente descarregados.
4. Validar um MP4 integral obtido diretamente da cloud, comparando duração, tamanho, reprodução e integridade com o download manual oficial.
5. Só depois ligar a transferência ao evento recebido pela notificação.

### C. Robustez Android e preservação
- Executar o trabalho de rede fora do callback curto do NotificationListener, com fila persistente, retries limitados, backoff e deduplicação por identidade do evento.
- Avaliar o mecanismo Android permitido para trabalho imediato em segundo plano (foreground service/tipo aplicável, WorkManager como recuperação, boot recovery e restrições da versão Android/target SDK).
- Testar e documentar Pixel bloqueado com ecrã seguro, Doze, app removida dos recentes, rede móvel, Wi-Fi, reinício, perda temporária de rede e falta de espaço.
- Escrever para armazenamento partilhado através de MediaStore/SAF conforme compatibilidade Android; não depender de permissões de armazenamento antigas sem prova de necessidade.
- Só marcar evento como preservado após confirmar fecho do stream e ficheiro íntegro; manter ficheiro temporário até validação e depois publicar o MP4 final em `DCIM/MC210`.

## 9. Critérios de aceitação — não declarar concluído antes
1. Evento de movimento e evento de pessoa causam download sem toque/abertura da MERCUSYS.
2. O vídeo é obtido diretamente da cloud, não copiado de `DCIM/Halo`, Downloads, cache ou outra pasta preexistente.
3. O MP4 final é reproduzível e corresponde ao evento certo.
4. O ficheiro persiste após reinício e está em `DCIM/MC210`.
5. O processo funciona com a app fora dos recentes e Pixel bloqueado, incluindo ecrã seguro, dentro dos limites impostos pelo Android.
6. Falhas de rede/autenticação/espaço não produzem falsos positivos; a fila permite nova tentativa e a UI/log indica claramente o estado.
7. Os testes da baseline 0.6.0 continuam a passar.

## 10. Regra de continuidade
Antes de cada alteração estrutural, atualizar este documento com: branch/commit de base, ficheiros alterados, hipótese testada, evidência, resultado, limitações e próximo passo exato. Não substituir a baseline validada. Distinguir sempre:
- **confirmado no dispositivo**;
- **confirmado por análise estática do APK**;
- **hipótese ainda não testada**.

**Ponto exato de retoma:** fechar a rastreabilidade do cliente HTTP e do fornecedor de chaves efetivamente utilizados por `LoginViewModel.R2()` → `TCAccountRepository.O0()` → `AccountV2Api.loginByAccount`. Não avançar para testar credenciais com o perfil Tapo por suposição.


## 11. Revisão direta do código 0.11.0 (2026-12-17)
Nesta sessão foram lidos diretamente no branch `feature/mercusys-native-cloud-auth-0.11.0`:
- `mc210-alert-poc/app/src/main/java/org/mc210alert/poc/TPLinkCloudTransport.java`
- `mc210-alert-poc/app/src/main/java/org/mc210alert/poc/TPLinkCloudAuth.java`
- `mc210-alert-poc/app/src/main/java/org/mc210alert/poc/TPLinkSessionStore.java`
- `mc210-alert-poc/app/src/main/java/org/mc210alert/poc/MainActivity.java`
- `mc210-alert-poc/app/src/main/java/org/mc210alert/poc/MercusysNotificationListener.java`
- `mc210-alert-poc/app/src/main/java/org/mc210alert/poc/MercusysMediaImporter.java`
- `mc210-alert-poc/app/src/main/java/org/mc210alert/poc/MercusysEventStore.java`
- `mc210-alert-poc/app/src/main/java/org/mc210alert/poc/MercusysEventTimestamp.java`
- `mc210-alert-poc/app/src/main/java/org/mc210alert/poc/MercusysMp4Validator.java`
- `mc210-alert-poc/app/src/main/AndroidManifest.xml`

### 11.1 O que a implementação 0.11.0 já contém
- `TPLinkCloudAuth` tenta resolver o servidor regional por `/api/v2/account/getAccountStatusAndUrl`, faz login em `/api/v2/account/login` e valida a sessão em `/api/v2/account/getAccountInfo`.
- Usa `appType=Mercusys_Halo_Android` e `appVersion=2.4.931` no corpo do login.
- O transporte compõe query parameters `appName`, `appVer`, `netType`, `termID`, `ospf`, `brand`, `locale`, `model`, `termName`, `termMeta` e, em chamadas autenticadas, `token`.
- A assinatura implementada calcula MD5 do corpo JSON, codifica o digest em Base64, cria nonce UUID, assina `Content-MD5 + newline + timestamp + newline + nonce + newline + path` com HMAC-SHA1 e envia `X-Authorization`.
- A sessão é cifrada com AES-GCM e chave Android Keystore sem requisito biométrico, permitindo em princípio o uso em background com o ecrã bloqueado.
- A palavra-passe não é intencionalmente guardada; o código limpa a caixa de texto e o array temporário, embora uma cópia imutável Java exista transitoriamente.
- A validação `MercusysMp4Validator` é uma verificação superficial de estrutura MP4 (ftyp/moov/mdat), não uma validação integral de descodificação ou integridade criptográfica.

### 11.2 Bloqueio crítico: origem das chaves de assinatura não demonstrada
`TPLinkCloudTransport` contém uma AccessKey e SecretKey estáticas hardcoded, descritas no comentário como identidade de produção obtida do bootstrap MERCUSYS. Isto é precisamente o ponto que a análise anterior ainda tinha deixado em aberto: **não foi encontrada, nesta sessão, evidência Dalvik que prove que este par é o fornecedor efetivamente utilizado pelo cliente concreto de `AccountV2Api` invocado por `LoginViewModel.R2()`.**
A implementação 0.11.0 não pode ser considerada autenticada/correta só porque compila, usa o appType MERCUSYS e reproduz o formato HMAC. Antes de testar/aceitar o perfil:
1. rastrear no DEX a construção de `AccountV2Api` usada pelo login;
2. provar o interceptor/signer e o fornecedor de AccessKey/SecretKey desse cliente;
3. comparar, sem expor segredos em logs, os valores/derivação com os constantes de `TPLinkCloudTransport`;
4. confirmar o valor exato de `appName`, `appVer`, parâmetros e headers face ao cliente MERCUSYS 2.4.931;
5. só depois aceitar ou substituir o perfil estático.

O comentário no código não é evidência. A existência de chaves OnTapo no APK também não é prova de que sejam usadas no login MERCUSYS. Não publicar nem repetir os valores das chaves em documentação, respostas, logs ou artefactos.

### 11.3 Riscos adicionais observados no código
- `MercusysNotificationListener` preserva o PendingIntent original e a correlação temporal da baseline, mas o manifesto lido contém apenas o NotificationListenerService e a Activity. Não foi identificado um serviço de transferência em foreground, fila persistente, Worker ou receiver de arranque associado a downloads.
- `TPLinkCloudAuth` é acionado pela Activity através de um executor de thread único; não está ligado ao callback de notificação nem a uma transferência automática.
- `MercusysMediaImporter` continua a observar/copiar vídeos já publicados em `DCIM/Halo` para `DCIM/MC210`. É um importador auxiliar, não o download cloud requerido; não deve ser confundido com o objetivo principal.
- `TPLinkSessionStore` não exige autenticação biométrica para desencriptar a sessão. Isto é favorável ao uso com ecrã seguro, mas ainda falta testar após reinício, antes do primeiro desbloqueio (Direct Boot), e sob as condições reais do Pixel.
- A implementação de login não demonstra MFA, refresh-token/renovação de sessão, rate limiting, nem recuperação robusta de erros/rede.
- A whitelist de host aceita qualquer subdomínio de `mercusyscloud.com` e `tplinkcloud.com`; o hostname verifier TLS permanece ativo. A validação de domínio deve ser revista contra os domínios efetivamente devolvidos pela cloud, sem abrir a possibilidade de host arbitrário.
- A leitura do manifesto desta branch mostra permissões `INTERNET` e `POST_NOTIFICATIONS`, mas não há permissões/declarações de serviço que comprovem execução de transferência contínua. Isto confirma que 0.11.0 é, pelo código lido, uma prova de conceito de autenticação manual e não a app final de preservação automática.

### 11.4 Estado após revisão
- **Confirmado por leitura de código da app 0.11.0:** existe uma tentativa de implementação de login regional MERCUSYS e assinatura HMAC-SHA1 com perfil hardcoded.
- **Não confirmado:** que as chaves hardcoded sejam as chaves do cliente real de login no APK oficial.
- **Não confirmado no dispositivo nesta sessão:** login com credenciais reais, validação de sessão, acesso ao catálogo da MC210 ou download de qualquer gravação.
- **Não implementado no código lido:** download cloud automático após notificação.
- **Não demonstrado:** execução de transferência sob ecrã bloqueado/secure lock.

**Próxima ação de engenharia:** suspender a aceitação do perfil hardcoded. Fazer a auditoria Dalvik dirigida à cadeia concreta de construção de `AccountV2Api` e fornecedor de assinatura. Em paralelo, não investir em mais lógica de cópia de MediaStore; o próximo incremento funcional deve ser um cliente de download cloud real, só depois de a autenticação estar comprovada.


### 11.5 Instrumentação adicionada para fechar o bloqueio
Foi criado `.github/workflows/mc210-mercusys-login-callgraph-audit.yml` no branch de autenticação:
- commit: `8a01ab17b2cb20e82af5ee6dcdc94c4b2ef72d47`;
- verifica o SHA-256 do APKM, extrai base.apk/DEX e usa Androguard 4.1.3;
- recolhe corpos de métodos e instruções relacionados com `LoginViewModel`, `TCAccountRepository`, `AccountV2Api`, `Mercusys_Halo_Android`, endpoints de login, `Lyw0`, assinatura e fornecedores de chaves;
- inclui candidatos de chamadores/callee e publica os relatórios como artefacto com retenção de 30 dias.

A consulta de execuções associadas ao commit não devolveu ainda qualquer workflow run nesta sessão. Portanto, o workflow está commitado, mas o relatório DEX produzido por esta nova auditoria ainda não foi obtido nem analisado. Não presumir que o job já executou.


### 11.6 Resultado da primeira execução do workflow de call-graph
Execução GitHub Actions `50029469942`, job `154223167353`, em 2026-12-17:
- Estado: `completed`; conclusão: `failure`.
- O checkout do repositório e o fetch LFS terminaram sem erro reportado.
- Falhou no passo `Verify APKM and extract base DEX`, antes de extrair o APKM e antes de instalar/executar Androguard.
- Erro exato: `sha256sum: 'standard input': no properly formatted checksum lines found`.
- Causa identificada: o SHA-256 registado no ponteiro Git LFS de `com.mercusys.halo.apkm` é `fbd8b8daad2272f345bfcc8c5940b2ae370b3c67eb033ec2528d4ee062a92b2`, que tem **64 caracteres hexadecimais**, pelo que o formato do digest é válido. O ponteiro declara tamanho 252989286 bytes.
- Consequência: a auditoria Dalvik não começou e não existe artefacto de call-graph desta execução.

**Ação necessária antes de repetir:** corrigir a referência LFS do APKM com o hash SHA-256 verdadeiro do ficheiro original (64 caracteres) e confirmar o tamanho/objeto LFS. Não inventar nem completar o carácter em falta por suposição. Depois repetir o workflow e confirmar que o ficheiro descarregado é um ZIP/APKM válido antes da extração.


### 11.7 Correção do workflow após a falha — 2026-12-17
Foi corrigido o passo de validação em `.github/workflows/mc210-mercusys-login-callgraph-audit.yml`:
- removida a linha `sha256sum --check` com um digest literal malformado (63 caracteres);
- o workflow calcula agora o SHA-256 real do ficheiro presente no runner;
- verifica se o checkout deixou um ponteiro LFS em vez do binário;
- verifica tamanho mínimo, integridade ZIP do APKM, presença de `base.apk`, integridade ZIP do APK e presença de DEX antes de iniciar Androguard.

Commit da correção: `73b8d3f99e9695a6defd7c5ade322f48e7d0547f`.

**Limitação ainda não resolvida:** o próprio ponteiro LFS devolvido pelo GitHub para `com.mercusys.halo.apkm` contém um campo `oid sha256` com 64 caracteres, e declara 252989286 bytes. O formato do digest é válido. A correção do workflow não inventa o carácter em falta: se o runner receber apenas o ponteiro, o novo passo falhará explicitamente. É necessário recuperar o APKM original (ou o objeto LFS correto) e voltar a registá-lo no Git LFS para corrigir definitivamente o ponteiro.

A integração GitHub disponível nesta sessão permite ler/escrever ficheiros e consultar execuções, mas não expõe uma ação de `workflow_dispatch`. Após o commit `73b8d3f`, a consulta de execuções associadas ao commit não devolveu uma run. Assim, **a versão corrigida ainda não foi executada**; não declarar que passou.

Pesquisas no repositório pelo nome do APKM e pelo digest existente não localizaram uma segunda cópia ou um digest alternativo. Próximo passo concreto: obter novamente o APKM original 2.4.931 e carregá-lo para Git LFS, depois executar `MC210 MERCUSYS login call-graph audit` com `Run workflow`. Só quando o job produzir os relatórios é que se prossegue com a análise da cadeia Dalvik.

## Atualização — 2026-12-17 (workflow e APKM)

- O workflow `.github/workflows/mc210-mercusys-login-callgraph-audit.yml` foi copiado para o branch predefinido `main` (commit `d185ca9e3b83d2bed6c658df42c2d9d24ddea2c4`), preservando o conteúdo do branch de desenvolvimento. Assim, `workflow_dispatch` fica disponível na página Actions.
- A causa da falha da execução nº 2 (run `50037934681`) foi identificada nos logs: Androguard 4.1.3 não disponibiliza `get_idx()` nas instruções `Instruction35c`. O erro concreto foi `AttributeError: 'Instruction35c' object has no attribute 'get_idx'`.
- Corrigida a iteração das instruções DEX para acumular os offsets com `ins.get_length()`, API suportada pelo Androguard. A correção foi aplicada tanto no branch de desenvolvimento (commit `84ef75631af0868cc20c8e058bd3ab396a5cbca0`) como em `main` (commit `526dbfcdc21a0d1f07b0c65eb4fa8018dda31a21`).
- **Confirmação da cópia binária original do APKM:** o ficheiro `com.mercusys.halo.apkm` está versionado por Git LFS. O ponteiro contém SHA-256 `fbd8b8daad2272f345bfcc8c5940b2ae3700b3c67eb033ec2528d4ee062a92b2` e tamanho declarado de `252989286` bytes. Na execução nº 2, `actions/checkout@v4` com `lfs: true` recuperou o objeto completo: a etapa de validação registou exatamente `252989286` bytes e o mesmo SHA-256; a integridade ZIP do APKM e do `base.apk` passou, tendo sido extraídos 17 ficheiros DEX. Portanto, a cópia binária não está ausente nem truncada; a falha ocorreu apenas na rotina Python de análise.
- A Biblioteca de ficheiros do ChatGPT não apresentou um APKM separado nos resultados de pesquisa, mas isso não é necessário para a análise: o objeto LFS completo foi efetivamente disponibilizado ao runner do GitHub Actions.
- A atualização do workflow no branch de desenvolvimento deverá iniciar automaticamente uma nova execução por evento `push`. Confirmar o resultado dessa execução antes de considerar a auditoria concluída.


## Atualização — 2026-12-17 (execuções nº 3 e nº 4)

- A execução nº 3 (`50041785593`, job `154265533336`) terminou com conclusão `cancelled`, não com erro Python.
- Os logs do job confirmam que a validação do APKM passou: ficheiro com 252989286 bytes, SHA-256 `fbd8b8daad2272f345bfcc8c5940b2ae370b3c67eb033ec2528d4ee062a92b2`, ZIP válido e 17 DEX extraídos. A instalação de Androguard 4.1.3 também passou.
- A etapa de análise Dalvik foi interrompida exatamente às 12:10:40 UTC. O workflow tinha `timeout-minutes: 45` e o job começou às 11:25:27 UTC. A mensagem final foi `The operation was canceled`. Isto confirma que o limite de 45 minutos foi atingido; não há evidência de nova exceção `get_idx()` nem de falha de integridade do APKM.
- Corrigido `timeout-minutes` para `180` no workflow, tanto no branch `feature/mercusys-native-cloud-auth-0.11.0` como no `main`.
- Commit no branch de desenvolvimento: `75eb31692f9d7a771b98fc1b582c0f099025cbfb`. Commit no `main`: `65efd5e54df11f0f5312044b001573b864e240ea`.
- A alteração no branch de desenvolvimento iniciou automaticamente a execução nº 4: run `50053208184`, job `154304696147`. Na última consulta, o job estava `in_progress`; checkout ainda em curso e as etapas de validação, instalação e análise estavam pendentes.
- A auditoria ainda não produziu artefactos. A próxima ação é acompanhar a execução nº 4 e, quando terminar, obter os logs e o artefacto `mc210-mercusys-login-callgraph-audit`. Se voltar a atingir o limite, será necessário otimizar a análise por DEX/método, em vez de apenas aumentar o timeout.

**Correção histórica importante:** a anotação anterior que dizia que o digest LFS tinha 63 caracteres estava errada. A contagem foi posteriormente verificada: são 64 caracteres hexadecimais. O objeto LFS completo foi recuperado e validado na execução nº 2; não há bloqueio de integridade do APKM.


## Atualização — 2026-12-17 (resultado da auditoria Dalvik nº 4)

A execução nº 4 do workflow terminou com sucesso:
- Run: `50053208184`; job: `154304696147`.
- Commit analisado: `75eb31692f9d7a771b98fc1b582c0f099025cbfb`.
- As seis etapas do job terminaram com `success`, incluindo a análise Dalvik e o upload do artefacto.
- Artefacto: `mc210-mercusys-login-callgraph-audit`, ID `17120971990`, ZIP de 171013368 bytes, SHA-256 `25c3ef1fdd4e23fe3431e5b4e77859dde5e7bef13f21b16eb4b8607fe549d666`, retenção até 2027-01-16.
- O APKM foi validado novamente: 252989286 bytes, SHA-256 `fbd8b8daad2272f345bfcc8c5940b2ae370b3c67eb033ec2528d4ee062a92b2`, ZIP válido, 17 DEX extraídos.
- O artefacto contém três relatórios. A análise gerou 661293 métodos selecionados e 1406 métodos-semente; o TXT expandido é muito volumoso. O relatório foi descarregado e inspecionado localmente.

### 12.1 Cadeia de login MERCUSYS — confirmação Dalvik

A auditoria identificou a classe concreta usada pelo ecrã de login MERCUSYS:
`Lcom/tplink/mercusys/component/account/login/viewmodel/LoginViewModel;` (classes4.dex).

Evidência direta:
1. O construtor de `LoginViewModel` resolve por injeção a classe `com.tplink.libtpnetwork.TPCloudNetwork.repository.TCAccountRepository` (não a classe genérica `com.tplink.libcloud.repository.TCAccountRepository`).
2. O método `LoginViewModel.R2(String)` chama:
   `TCAccountRepository.O0(username, "Mercusys_Halo_Android", locale)`.
3. O método `TCAccountRepository.O0(String,String,String)` delega em `W(username, appType)`.
4. `W` delega em `X(username, appType, null)`.
5. `X` constrói `AccountStatusAndUrlParams`, define explicitamente `cloudUserName`, `appType` e `regionCode`, e invoca `AccountV2Api.getAccountStatusAndUrl(params)`.

Isto fecha, com evidência Dalvik do APK oficial, a ligação entre o login MERCUSYS e o cliente `AccountV2Api`, incluindo o valor de appType e a chamada de descoberta do servidor/região. Confirma a correção da escolha `Mercusys_Halo_Android` na POC 0.11.0. Ainda não prova que o endpoint/assinatura implementados na POC reproduzem o cliente real, nem que a cloud aceita o pedido.

### 12.2 Fornecedor de chaves observado — distinção importante

A auditoria também encontrou:
- `Ll90/d$e$b;->getAccessKey()` chama `Lyw0/a;->d()`.
- `Ll90/d$e$b;->getSecret()` chama `Lyw0/a;->e()`.
- Os métodos `Lyw0/a.d()` e `Lyw0/a.e()` devolvem valores constantes diferentes conforme flags de ambiente/feature (`Lyw0/a.X()` e `Lyw0/a.Y()`). Os valores literais não são reproduzidos nesta documentação.
- O adaptador `Ll90/d$e$b` pertence à camada de integração/media SDK e expõe muitos métodos de dispositivo, vídeo e conectividade.

**Não está demonstrado que este adaptador seja o signer/interceptor HTTP usado pelo `AccountV2Api`.** O simples facto de `getAccessKey/getSecret` existirem no APK não prova que sejam as credenciais do cliente de autenticação. Também não se deve confundir o endpoint de armazenamento de câmara/media com o endpoint de autenticação da conta.

### 12.3 Configuração de serviços MERCUSYS encontrada

A classe `Lyw0/a` contém seleção explícita de endpoints MERCUSYS, incluindo o host de OAuth `basic.oauth-server-v2.app.mercusys.prd` e o host de armazenamento `camera-storage.app.mercusys` no ramo de produção. Isto é evidência de configuração de serviços no APK, mas não basta para concluir que o login de conta usa os mesmos AccessKey/SecretKey do adaptador de media.

### 12.4 Próxima investigação obrigatória

A auditoria nº 4 é útil e fecha a cadeia de chamada do login até `AccountV2Api.getAccountStatusAndUrl`, mas o relatório genérico produziu um fecho excessivamente amplo e não resolveu a seleção do signer. O próximo incremento deve ser uma auditoria dirigida e compacta para:
1. identificar a implementação/fábrica Retrofit que instancia `AccountV2Api` a partir do container `lt/b.m().j(AccountV2Api.class)`;
2. seguir o builder/interceptors/converters aplicados a esse cliente;
3. identificar o signer realmente anexado ao cliente e a origem concreta das chaves;
4. ligar a chamada de descoberta `getAccountStatusAndUrl` à chamada subsequente de login e à resposta que seleciona `appServerUrlV2`;
5. manter em separado o cliente de media/storage, incluindo o serviço `camera-storage`, até provar a relação com o download cloud;
6. reduzir os relatórios aos métodos-alvo e aos seus chamadores diretos, evitando artefactos de centenas de megabytes.

**Estado atualizado:** a cadeia MERCUSYS `LoginViewModel → TCAccountRepository.O0 → W → X → AccountV2Api.getAccountStatusAndUrl` está confirmada estaticamente. O signer efetivo de `AccountV2Api`, o login cloud real, o catálogo da MC210 e o download de gravações continuam por provar. Não aceitar ainda o perfil de autenticação 0.11.0 nem iniciar cópia de ficheiros locais como substituto do download cloud.


## Atualização — 2026-12-17 (ligação entre AccountV2Api e signer)

A leitura dos corpos Dalvik do artefacto `mc210-accountv2-signer-audit` permitiu fechar a ligação que faltava entre o cliente de conta e o interceptor HMAC.

### 12.5 Fábrica Retrofit efetivamente usada pelo AccountV2Api

Evidência combinada:
1. O construtor de `com.tplink.libtpnetwork.TPCloudNetwork.repository.TCAccountRepository` chama `lt/b.m()`, obtém uma instância `kt/a` e pede-lhe `j(AccountV2Api.class)`.
2. `kt/a` herda de `mt/b`; o método herdado `mt/b.j(Class)` cria o Retrofit se ainda não existir e executa `Retrofit.create(AccountV2Api.class)`.
3. O construtor de `kt/a` cria `pt/u` e passa-lhe a configuração `Lot/a`; `kt/a` entrega essa configuração ao construtor de `mt/b`.
4. `mt/b.create()` chama `mt/d.b(config)`, que constrói o Retrofit com a base URL e a fábrica de OkHttp fornecidas pela configuração.
5. `pt/u.create()` constrói o OkHttpClient e instala, entre outros, o interceptor `pt/r`. Antes de o instalar, obtém `getAccessKey()` e `getSecret()` da interface de configuração `pt/u$a`, e instancia `pt/r(AccessKey, SecretKey)`.
6. O interceptor `pt/r` só assina pedidos que tragam `signature-required: true`; calcula o MD5 do corpo (ou de `{}` quando vazio), usa UUID como nonce, timestamp constante `9999999999`, `encodedPath()`, HMAC-SHA1 e os cabeçalhos `Content-MD5` e `X-Authorization`.

**Conclusão:** a fábrica Retrofit que constrói o `AccountV2Api` usado pelo `TCAccountRepository` instala o interceptor HMAC `pt/r`. Isto confirma que o mecanismo HMAC de `pt/r` faz parte do caminho real do cliente de conta MERCUSYS. A aplicação dos cabeçalhos a cada método depende do sinalizador `signature-required` nas anotações/configuração do endpoint; ainda é necessário confirmar esse sinalizador em `getAccountStatusAndUrl` e `loginByAccount`.

### 12.6 O que ainda não está fechado

- A configuração `Lot/a` passada à fábrica implementa o fornecedor `pt/u$a`; o método `getAccessKey()` foi identificado, mas a auditoria compacta não reteve todos os métodos dessa classe, incluindo a implementação efetiva de `getSecret()` e a origem dos dois valores.
- A interface `AccountV2Api` tem 25 métodos. O artefacto atual não preservou de forma completa as anotações Retrofit dos métodos; é necessário extrair as anotações de `getAccountStatusAndUrl` e `loginByAccount`, em especial `signature-required`, path e parâmetros.
- Não se devem confundir os interceptors de passthrough/media (`x91/a`, `ka1/a`) com o interceptor do cliente de conta. A evidência da cadeia Retrofit acima aponta especificamente para `pt/r`.

### 12.7 Próximo passo

Criar uma auditoria DEX curta que preserve integralmente:
- todos os métodos e campos de `Lot/a`, `kt/a`, `pt/u`, `mt/b`, `mt/c`, `mt/d` e `pt/r`;
- interfaces implementadas e hierarquia das classes anteriores;
- anotações de método/parâmetro de `AccountV2Api.getAccountStatusAndUrl` e `loginByAccount`;
- constantes de caminho, headers e flags de assinatura, sem publicar valores secretos;
- método de configuração que define a base URL regional e como o token/URL da conta são atualizados.

O perfil de autenticação da POC 0.11.0 continua por validar contra uma resposta real da cloud. Não publicar chaves nos relatórios nem no repositório.


### 12.8 Fecho da cadeia de injeção e origem imediata das chaves

A auditoria exata `mc210-account-signer-exact` confirmou a cadeia completa de construção do cliente:
- `TCAccountRepository.<init>` obtém `kt/a` através de `lt/b.m()` e pede-lhe `AccountV2Api.class`.
- `kt/a` estende `mt/b`; o método `mt/b.j(Class)` constrói o Retrofit e cria a interface `AccountV2Api`.
- `kt/a.<init>` cria `pt/u`, passando o objeto de configuração `Lot/a`.
- `Lot/a` implementa diretamente a interface `pt/u$a`, que declara `getAccessKey()` e `getSecret()`.
- `pt/u.create()` consulta esses dois métodos da instância `Lot/a` e constrói `pt/r(AccessKey, SecretKey)`, que instala no OkHttpClient.
- `mt/b.create()` usa a configuração `pt/u` para criar o cliente Retrofit; `mt/b.j(AccountV2Api.class)` é o caminho usado pelo repositório de conta.

**Conclusão com evidência direta:** o cliente Retrofit que fornece `AccountV2Api` ao repositório de conta MERCUSYS é construído com o interceptor HMAC `pt/r` e com as chaves fornecidas pela configuração `Lot/a`. A ligação entre autenticação de conta e signer deixou de ser uma hipótese.

A origem imediata dos valores está agora reduzida aos campos `Lot/a.l` (AccessKey) e `Lot/a.m` (Secret), que são inicializados pelo construtor a partir de getters de `lt/a`. O artefacto preservou essa correspondência, mas ainda não preservou a implementação de `lt/a`; por isso não se documentam nem se assumem os valores/derivações das chaves.

A auditoria exata tentou recolher as anotações Retrofit com a representação genérica do Androguard, mas essa representação veio vazia. A flag `signature-required` e os paths concretos de `getAccountStatusAndUrl` e `loginByAccount` continuam por verificar diretamente nas anotações DEX.


### 12.9 Auditoria da origem das chaves e das anotações Retrofit — em curso

Foi criado o workflow `.github/workflows/mc210-mercusys-account-annotations.yml` (commit `30edb661cd3720f629fffbc060774842580c8bc5`) para:
- preservar todos os métodos/campos de `lt/a`, a fonte de configuração da qual `Lot/a` recebe os valores AccessKey/SecretKey;
- recolher a hierarquia/interfaces e os métodos da fábrica Retrofit;
- tentar serializar corretamente as anotações DEX de `AccountV2Api.getAccountStatusAndUrl` e `loginByAccount`, incluindo parâmetros e sinalizadores de assinatura;
- não publicar valores de chaves: cadeias hexadecimais de 32 caracteres são ocultadas.

Execução GitHub Actions: `50094776891`, job `154450287397`. Na última consulta (2026-12-17 15:56:37 UTC), o job estava `in_progress`, com checkout em curso; os restantes passos ainda não tinham começado. Ainda não existe artefacto nem resultado desta auditoria. Consultar: https://github.com/sergilva/MC210-Alert-Research/actions/runs/50094776891

### 12.10 Resultado da auditoria de anotações/configuração — 2026-12-17

A execução 50094776891 terminou com sucesso (job 154450287397; artefacto mc210-account-key-config-annotations, ID 17134308461). O APKM voltou a ser validado com 252989286 bytes, SHA-256 fbd8b8daad2272f345bfcc8c5940b2ae370b3c67eb033ec2528d4ee062a92b2 e 17 DEX.

**Limitação do resultado:** a tentativa de obter anotações através de EncodedMethod.get_annotations() falhou porque esse método não existe nessa classe no Androguard 4.1.3. O relatório contém annotations_error para os métodos; accountv2-annotation-introspection.json ficou vazio. Portanto, esta execução não confirmou paths, verbos HTTP nem a anotação signature-required.

**Origem imediata das chaves — agora confirmada:**
- Lot/a.getAccessKey() lê Lot/a.l.
- Lot/a.getSecret() lê Lot/a.m.
- O construtor Lot/a.<init>(lt/a) preenche Lot/a.l chamando lt/a.a() e Lot/a.m chamando lt/a.t().
- lt/a.a() devolve diretamente o campo lt/a.l; lt/a.t() devolve diretamente lt/a.m.
- Os setters correspondentes são lt/a.x(String), que escreve lt/a.l, e lt/a.O(String), que escreve lt/a.m.

Isto prova o encadeamento de campos e getters/setters, mas **não identifica ainda quem chama os setters nem a origem/derivação dos valores**. Não foram publicados valores de chave.

### 12.11 Nova auditoria smali dirigida — em execução

Foi criado .github/workflows/mc210-mercusys-accountv2-smali-audit.yml no branch de autenticação, commit a7040186c85c90ed6af4f56a6f4d91b0292132c8.

Esta auditoria usa Apktool para desassemblar o APK e contornar a limitação de introspeção de anotações do Androguard. Recolhe:
- classes smali completas de AccountV2Api, lt/a, Lot/a, kt/a, pt/u, pt/r e mt/b;
- blocos de método de getAccountStatusAndUrl e loginByAccount, incluindo as anotações Retrofit;
- todos os locais de chamada dos setters lt/a.x(String) e lt/a.O(String), com contexto circundante;
- redação de cadeias hexadecimais de 32 caracteres antes de carregar o artefacto.

Execução automática após o commit: run 50099209637, inicialmente queued. Link: https://github.com/sergilva/MC210-Alert-Research/actions/runs/50099209637

**Ponto de retoma atualizado:** aguardar e analisar esta auditoria smali. Primeiro identificar quem preenche lt/a.l e lt/a.m, e confirmar anotações/path/verb dos dois métodos AccountV2Api. Só depois ajustar o perfil de autenticação e preparar teste cloud real. O login real e o download de vídeo cloud continuam não demonstrados.


### 12.12 Correção da primeira execução smali

A primeira execução da auditoria smali (run 50099209637, job 154466020871) falhou após a validação do APKM. Causa exata: a invocação inicial de Apktool usava a opção `-s` (`--no-src`), que copia os DEX sem os desassemblar em ficheiros smali; por isso, a pesquisa não encontrou nenhuma classe smali. Não foi uma falha de integridade do APKM nem de Apktool.

O workflow foi corrigido no commit 335b543010fd69e9d5b883558e8aa4de69e4be61, removendo `-s` para produzir os ficheiros smali. A segunda execução foi criada automaticamente: run 50099455027, job 154466881785; estava queued na última consulta. Aguardar o resultado antes de considerar resolvida a extração das anotações ou dos call sites.


## Atualização — 2026-12-17 (auditoria smali nº 2, redação de segredos e call sites)

A segunda execução do workflow `.github/workflows/mc210-mercusys-accountv2-smali-audit.yml` terminou com sucesso:
- Run: `50101140656`; job: `154472782042`.
- Commit analisado: `58cedea80d904a967f845fb542e77eb80d13c475`.
- As etapas de validação do APKM, desassemblagem Apktool, criação do artefacto e remoção do artefacto anterior terminaram com `success`.
- Novo artefacto: `mc210-accountv2-smali-key-trace`, ID `17138357279`, tamanho 36 777 bytes, SHA-256 `a2360d924932baa90fd75513d862281b5a46457358757f5f273df1b56a9a982e`.
- O artefacto antigo com literais não ocultados, ID `17137388988`, foi removido: a etapa de remoção terminou com sucesso e a consulta posterior à execução anterior já não devolveu artefactos.
- Foi verificado localmente o ZIP novo: as cadeias hexadecimais de 32 caracteres foram ocultadas; não foram encontradas ocorrências residuais desse padrão nos ficheiros do artefacto. Não reproduzir os valores ocultados.

### 12.13 Anotações Retrofit dos dois endpoints

O Smali desassemblado confirma diretamente:
- `AccountV2Api.getAccountStatusAndUrl(AccountStatusAndUrlParams)`: path `/api/v2/account/getAccountStatusAndUrl`, parâmetro anotado como body, `signature-required:true` e `token-required:false`.
- `AccountV2Api.loginByAccount(url, LoginV2Params)`: path `{url}/api/v2/account/login`, primeiro parâmetro anotado como path `url`, segundo como body, `signature-required:true` e `token-required:false`.

A anotação que contém o path é `Lu32/o`; a anotação de headers/flags é `Lu32/k`; `Lu32/a` marca o body e `Lu32/s` marca o parâmetro path. **O verbo HTTP ainda não foi formalmente identificado**, porque falta recolher a definição da anotação `u32/o` e confirmar a sua meta-anotação Retrofit. Não inferir POST apenas pelo nome/path.

### 12.14 Call sites que escrevem AccessKey/SecretKey em lt/a

O relatório compacto contém oito ocorrências de chamadas aos setters:
- `AppContext$CloudEnvironmentInitTask`: duas chamadas que copiam os valores devolvidos por outra instância de `lt/a` para a instância de destino. É uma cópia de configuração, não a origem primária.
- `com/tplink/mercusys/component/core/lifecycle/k0`: dois ramos de inicialização em `k0.j()`; cada ramo escreve um par de constantes diretamente nos campos através de `lt/a.x(String)` e `lt/a.O(String)`. Os valores estão ocultados. A seleção do ramo depende de `se1/a.a()`. Isto confirma uma configuração hardcoded por ambiente no código de lifecycle, mas ainda não prova que a instância `lt/a` escrita por `k0` seja a mesma configuração `ot/a` fornecida à fábrica do `AccountV2Api`.
- `hr1/n`: copia os valores de `hr1/b.a()` e `hr1/b.j()` para os mesmos setters. A metadata Kotlin de `hr1/b` identifica os campos do objeto como `accessKey` e `secret`, e a classe tem origem `PackageUpdateContext.kt`. Este caminho pertence a contexto de atualização/TPRN e não deve ser assumido como fornecedor das chaves do cliente de conta.

A distinção essencial mantém-se: os setters pertencem a `lt/a`, mas a fábrica do `AccountV2Api` recebe uma instância de configuração do tipo `ot/a` (`kt/a.<init>(ot/a)`), que implementa `pt/u$a`. É necessário ler a classe `ot/a` e seguir o modo como obtém AccessKey/SecretKey e como é construída/injetada em `lt/b.m()`. A auditoria anterior não recolheu essa classe por erro no caminho do ficheiro (o descriptor `Lot/a` corresponde ao caminho Smali `ot/a.smali`, não `lot/a.smali`).

### 12.16 Resultado da auditoria dirigida: configuração efetiva e verbos HTTP

Artefacto da execução `50102263379` (ID `17137674788`), produzido pelo commit `bf2a081877409a56f397a5b16b1db40c201296d4`, recolheu com sucesso as classes que faltavam:
- `ot/a` (`ot_a.smali.txt`);
- `lt/b` (`lt_b.smali.txt`);
- `AppContext`;
- definições das anotações Retrofit `u32/o`, `u32/k`, `u32/a` e `u32/s`.

**Cadeia concreta do cliente AccountV2Api — confirmada:**
1. `lt/b.<init>(TCAccountBean, lt/a)` recebe uma instância `lt/a`.
2. O construtor instancia `ot/a` com essa mesma instância `lt/a`.
3. `ot/a` implementa `pt/u$a`; o seu construtor copia os campos de configuração, incluindo AccessKey/SecretKey, para os campos próprios `l` e `m`.
4. `lt/b` cria `kt/a(ot/a)`; `kt/a` instala `pt/u` como fábrica de cliente Retrofit.
5. `pt/u` lê `getAccessKey()` e `getSecret()` da instância `ot/a` e configura o signer `pt/r`.

Assim, fica provado que as chaves utilizadas pelo cliente AccountV2Api são as que estão na instância `lt/a` recebida pelo construtor de `lt/b`. Ainda falta localizar, por call sites completos, a origem e o ciclo de vida dessa instância específica.

**Verbos HTTP — confirmados:** a definição de `u32/o` declara `POST.java` como origem da anotação. Logo, `getAccountStatusAndUrl` e `loginByAccount` são ambos POST. Os paths, body/path parameters e headers `signature-required:true` e `token-required:false` permanecem confirmados.

**Origem da instância de configuração observada no lifecycle:** o método `k0.u(Context)` cria uma nova instância `lt/a`, preenche-a com parâmetros da aplicação/dispositivo e chama `k0.j()`, que seleciona o host e os parâmetros de ambiente e escreve os campos AccessKey/SecretKey. Em seguida entrega essa instância a `Lvq1/a$a.k(lt/a)`. Isto confirma que existe um objeto `lt/a` inicializado no lifecycle com a configuração MERCUSYS, mas ainda não prova que o objeto entregue a `lt/b(TCAccountBean, lt/a)` seja exatamente a mesma instância; falta seguir o registo/injeção através de `vq1/a` e localizar os call sites do construtor de `lt/b`.

**Configuração de ambientes:** `k0.j()` configura a instância `lt/a` mantida em `k0.h` com host e pares de credenciais específicos por ambiente. A existência desta configuração não basta, por si só, para provar que é a mesma instância entregue a `lt/b`. Não reproduzir nem publicar os literais de chave.

### 12.18 Resultado decisivo: identidade da instância lt/a — confirmada

O artefacto `17140781445` (run `50104729231`) contém 11 contextos de construção/injeção. A análise dos call sites demonstra a ligação direta:
- `com/tplink/mercusys/component/core/lifecycle/k0` implementa `b81/a$a`.
- O método `k0.b()` devolve diretamente o campo `k0.h`, do tipo `lt/a`.
- `b81/a` chama `b81/a$a.b()` e passa o objeto devolvido ao construtor `lt/b(TCAccountBean, lt/a)`.
- O construtor de `lt/b` guarda essa referência em `lt/b.c` e passa a mesma referência a `ot/a.<init>(lt/a)`; `ot/a` fornece depois AccessKey/SecretKey à fábrica `pt/u` e ao signer `pt/r`.

**Conclusão:** a instância `lt/a` criada/configurada por `k0.u(Context)` e preenchida por `k0.j()` é a instância efetivamente fornecida ao cliente Retrofit de conta através do provider `b81/a$a`. Deixa de ser necessário inferir essa identidade por semelhança de valores.

A classe `k0` também implementa `c()`, que constrói um `TCAccountBean` com credenciais-placeholder de teste. Não confundir esse objeto inicial de contexto com as credenciais reais introduzidas pelo utilizador durante o login; o papel e ciclo de vida desse bean serão esclarecidos ao inspecionar `b81/a` e `TCAccountRepository`.

### 12.20 Resultado da auditoria: ciclo de vida do contexto e repositório V2

O artefacto `17140223358` (run `50106873409`) permitiu fechar a distinção entre o contexto inicial e a sessão autenticada, bem como identificar duas classes diferentes com o nome `TCAccountRepository`.

**Fábrica de contexto `b81/a`:**
- `b81/a.l(provider)` regista o provider de contexto (`k0`).
- Se `SP.L()` devolver uma conta persistida, a fábrica cria/recupera o contexto dessa conta através de `b81/a.d(TCAccountBean)`.
- Se não existir conta persistida, cria um contexto inicial com `TCAccountBean` vazio e com a configuração `lt/a` fornecida pelo provider; guarda-o em `b81/a.d`.
- Cria ainda um segundo contexto a partir de `provider.c()`, guardado em `b81/a.e`. Este é o contexto associado ao bean devolvido por `k0.c()` (placeholder inicial).
- `b81/a.i()` devolve o contexto ativo (`b`) quando existe; caso contrário devolve o contexto inicial (`d`). `b81/a.j()` devolve o contexto separado (`e`).

**Implicação importante:** o placeholder não representa uma sessão autenticada. É um contexto de arranque construído para permitir que os serviços cloud existam antes do login. Após existir uma conta persistida, a fábrica usa o bean persistido para criar/recuperar o contexto dessa conta, sempre com a configuração cloud do provider.

**Dois repositórios com o mesmo nome — não confundir:**
1. `com.tplink.libcloud.repository.TCAccountRepository`: implementação legada, que também contém chamadas AccountV2 em certos caminhos.
2. `com.tplink.libtpnetwork.TPCloudNetwork.repository.TCAccountRepository`: implementação V2 que mantém campos explícitos `AccountV2Api` e `WebServiceV2Api`. O construtor recebe `lt/b`, chama `lt/b.m()` e obtém as duas interfaces por `Retrofit.create`. É esta a implementação a usar como referência primária para o fluxo atual de login.

**Fluxo de login V2 confirmado na implementação TPCloudNetwork:**
- O método público `F0(...)` cria `LoginV2Params` e preenche `cloudUserName`, `cloudPassword`, `appType`, `terminalUUID`, `terminalName`, `terminalMeta`, `platform`, `appVersion` e `refreshTokenNeeded`.
- Antes do login, `F0` chama `V(username, appType)`. Se não existir `appServerUrl` em cache, `V` chama `W` e depois `X`, que cria `AccountStatusAndUrlParams` com username, appType e regionCode e chama `AccountV2Api.getAccountStatusAndUrl`.
- O resultado do passo anterior permite resolver o URL de serviço; o método `n0` executa `loginByAccount(appServerUrl, LoginV2Params)`.
- O tratamento de resposta `o0` verifica o código de negócio. No caminho de redirecionamento específico, guarda o `appServerUrlV2` em `AppServiceUrlStore` e repete `loginByAccount` usando esse URL.
- O método `b1` copia para o `TCAccountBean` ativo os dados devolvidos no login, incluindo accountId, email, token, username, nickname, regTime e refreshToken. O código completo de persistência/atualização subsequente deve ser lido antes de implementar o nosso armazenamento de sessão.

Os parâmetros `terminalName` e `terminalMeta` são gerados por utilitários da própria aplicação (`Utils.x.j()` e `Utils.x.i()`); não devem ser substituídos por valores inventados. `appType` é o valor já confirmado `Mercusys_Halo_Android`.

**Transição explícita após login — call site adicional observado:** em `com.tplink.mercusys.component.account.login.viewmodel.LoginViewModel.k2(TCAccountBean)`, a aplicação:
1. obtém o contexto ativo através de `b81/a.i()`;
2. remove a entrada antiga da cache por username com `b81/a.n(username)`;
3. fecha o contexto anterior através de `lt/b.e()`;
4. cria/recupera o contexto da conta autenticada com `b81/a.d(accountBean)`;
5. usa esse novo `lt/b` para reconstruir os repositórios de protocolo e rede.

Isto fecha o ciclo de troca do contexto placeholder para o contexto associado à conta autenticada. O token/refresh token devolvido pelo login é colocado no `TCAccountBean` antes desta transição, mas a sequência completa de persistência em `SP` e o ponto exato que invoca `k2` devem ser confirmados no artefacto dirigido antes de implementar o armazenamento local.

### 12.22 Primeira confirmação da API V2 de dispositivos

A auditoria `50107796698` terminou com sucesso e o artefacto `17140419789` foi inspecionado.

A interface `DeviceV2Api` confirma o endpoint:
- método `getDeviceListByPage(url, DeviceListPageParams)`;
- path `{url}/api/v2/common/getDeviceListByPage`;
- body `DeviceListPageParams`;
- `signature-required:true`;
- resultado `CloudResult<DeviceListPageResult>`;
- a variante `getDeviceListByPageWithGzip` usa o mesmo path e acrescenta `X-CloudDef-Accept-Encoding:gzip`.

A anotação `u32/o` corresponde a POST, pelo que o endpoint é POST. A anotação do método não declara `token-required:false`; não devemos assumir essa flag para esta chamada sem analisar a configuração global e o comportamento do interceptor.

**Correção importante sobre o call site:** a classe `com.tplink.libtpnetwork.TPCloudNetwork.repository.TCDeviceRepository` recolhida inicialmente não chama `getDeviceListByPage`. O método `U(DeviceListPageParams)` que parecia relacionado delega, na realidade, em `vq1/a$a.f(String)`, cujo corpo chama `ThingCloudRepository.Y0(String)` e devolve `List<ThingDevice>`; é um caminho Thing/MQTT, não a chamada REST paginada `DeviceV2Api`. O cliente alternativo `TCDeviceRepository.P(url)` dessa classe cria `DeviceV2Api` com o URL indicado, copiando a configuração `lt/a` e injetando o token do `TCAccountBean`, mas não é prova de que seja o caminho de descoberta da lista de câmaras.

A procura global de invocações encontrou o call site efetivo de `DeviceV2Api.getDeviceListByPage` em `com.tplink.libcloud.repository.TCDeviceRepository` (DEX `smali_classes3`). Esta é a classe que temos de seguir para o catálogo de câmaras. O workflow foi alargado no commit `84f212ee4c8d4cd84a88768f8f668f49091debe0` para recolher esta implementação legada e respetivos métodos; a respetiva execução ainda tem de ser inspecionada. O método privado `P(DeviceListPageParams)` usa a instância `DeviceV2Api` criada no construtor, obtém o URL por `lt/b.l()` e chama `getDeviceListByPage(url, params)`; a resposta é entregue ao callback interno `TCDeviceRepository$j`. Este call site confirma a ligação real do endpoint à implementação legada, mas ainda falta analisar como o método público constrói `DeviceListPageParams`, como percorre páginas e como converte `DeviceInfoResult` em `TCDeviceBean`/`ALCameraDevice`. O DTO paginado contém `index`, `limit`, `deviceTypeList` e `deviceExtensionCodeList`, herdando ainda `deviceType` e `protocol` de `DeviceListParams`. `DeviceListPageResult` expõe `currentIndex` e `totalNum`; cada `DeviceInfoResult` inclui, entre outros, `deviceId`, `deviceModel`, `deviceType`, `deviceName`, `alias`, `appServerUrl` e `appServerUrlV2`. Ainda não estão confirmados os valores de paginação/filtros usados pela aplicação para a MC210. Não assumir que os dois repositórios com o mesmo nome são intercambiáveis.

**Atenção ao DTO:** o endpoint paginado usa `DeviceListPageParams`, não `DeviceListParams`. O artefacto anterior continha o DTO não paginado; a nova recolha foi alargada ao DTO paginado, resultado paginado e `DeviceInfoResult`.

### 12.21 Próximo passo

O workflow foi expandido no commit `5541d6eaed41fb9b0f0bf755a6e9e03830a6fc05` para recolher o repositório V2 e métodos AccountV2 dirigidos, bem como procurar as classes de API/repositório de dispositivos. A execução correspondente deve ser validada e o resultado inspecionado antes de considerar concluída a auditoria de login.

### 12.19 Próxima auditoria: fábrica do contexto e repositório de conta

O workflow foi expandido no commit `76f45668f8b1b2086b3ccadc68f0e02a0bda47cd` para recolher:
- `b81/a.smali` e `vq1/a.smali`;
- classes cujo nome ou metadata Smali identifique `TCAccountRepository`;
- todos os call sites de `b81/a`, `b81/a$a`, `vq1/a` e `vq1/a$a`.

O objetivo é identificar a forma como o contexto de conta é registado, atualizado após login e entregue ao repositório, e separar inequivocamente o bean-placeholder do estado de sessão real. Aguardar e analisar a execução correspondente antes de alterar a implementação da POC.

### 12.17 Auditoria adicional: call sites de construção/injeção

O workflow foi atualizado no commit `a93f2764e8e0f48404e5a78f2b5da3e1122ef0e9` para:
- aceitar HTTP 404 na limpeza do artefacto antigo como estado já limpo (HTTP 204 e 404 são considerados sucesso; outros códigos continuam a falhar);
- pesquisar em todos os Smali os call sites de `lt/b.<init>(TCAccountBean, lt/a)`, `lt/a.<init>()` e `AppContext.l(Application, lt/b)`;
- gerar `cloud-config-construction-call-sites.json` com contexto circundante, mantendo a redação de literais hexadecimais de 32 caracteres.

A execução automática após este commit deve ser consultada antes de dar a auditoria por concluída. A análise estática ainda não prova login real nem download de gravações cloud.

### 12.15 Próxima auditoria dirigida

O workflow foi expandido no branch de autenticação para recolher:
- `ot/a.smali` — implementação efetiva de `pt/u$a` usada pela fábrica do cliente de conta;
- `lt/b.smali` — fornecedor/injetor que devolve `kt/a`;
- `u32/o.smali`, `u32/k.smali`, `u32/a.smali`, `u32/s.smali` — definições das anotações Retrofit;
- `AppContext.smali` e as classes já recolhidas de configuração/lifecycle.

Commits da expansão: `921c96c89a5739fe849c13d7c4edc792fd7b699d`, `e51fa3e23cf67e5ff1f8e7db25d3f4af1e931fe0` e `bf2a081877409a56f397a5b16b1db40c201296d4`. A execução correspondente ainda não foi localizada na consulta de runs associadas a estes commits; confirmar se o push iniciou o workflow ou acionar uma nova execução antes de considerar esta auditoria feita.

**Estado rigoroso:** estão confirmados estaticamente o signer HMAC instalado no cliente Retrofit de conta, os paths/flags dos dois endpoints e os locais que escrevem os campos de configuração. Continua por fechar a ligação entre a configuração concreta `ot/a` e a origem dos valores usados no cliente de conta. Não testar credenciais com o perfil hardcoded da POC 0.11.0 nem afirmar que o login cloud funciona.


### 12.23 Auditoria de capacidades de gravação e pistas de download — run 50110356274

O artefacto `mc210-mercusys-login-callgraph-audit` foi descarregado e validado:
- run `50110356274`, conclusão `success`;
- artefacto ID `17148225202`;
- ZIP íntegro; SHA-256 `4360aa0e42b116289aa36a5d94a2cd7a5217c509816cd693e78892c4d5562c8f`.

**Descoberta MERCUSYS — filtro de tipos:** `pd1/a.<clinit>()` constrói listas distintas conforme a flag estática `pd1/a.i`. Quando a flag está ativa, as listas incluem `MER_CAMERA` e `MER_DOORBELL` (e, condicionalmente, `MER_CHIME`). O método `pd1/a.a()` devolve a lista MERCUSYS. Isto confirma o ramo de código que permite incluir câmaras MERCUSYS na pesquisa paginada, mas não permite concluir que a flag está ativa em runtime nem que a lista efetivamente devolvida ao método público de descoberta é esta; faltam os locais que inicializam/alteram a flag e o encadeamento de chamadas até `TCDeviceRepository`.

**Falso positivo esclarecido — `fr0/w4`:** o seu `call()` chama apenas `CameraOnBoardingViewModel.C4()`. Este método grava uma preferência booleana em `SP` e emite uma mensagem de log que descreve a ativação do novo onboarding para câmaras com suporte a download remoto. Não executa transferência de vídeo. A hipótese anterior de que o worker fazia download fica rejeitada.

**Significado de `isSupportRemoteRecordDownload()`:** `CameraComponent.isSupportRemoteRecordDownload()` obtém a versão do componente `RECORD_DOWNLOAD` e devolve verdadeiro apenas quando essa versão é pelo menos 2. É um teste de capacidade anunciado pelo dispositivo, não uma API de transferência nem prova de que o conteúdo esteja alojado na cloud. `isSupportRecordDownload()` apenas verifica a presença do componente. O `PlaybackMainViewModel` usa esta última condição para controlar opções de download na interface de reprodução; não foi demonstrado que essas opções descarreguem gravações cloud.

**Falso positivo adicional — GrowthRecord:** a classe `GrowthRecordDownloadViewModel` contém métodos de download e partilha, mas pertence ao subsistema de Growth Record. Não há evidência nesta auditoria de que seja o mecanismo de exportação das gravações de deteção da MC210. Não reutilizar esta classe como prova ou implementação do download pretendido.

**Métodos de pesquisa de vídeo:** as strings `searchVideoOfDay`, `searchDateWithVideo`, `searchDetectionList`, `searchVideoWithUTC` e `getDeviceListWithVideoRange` só foram localizadas na inicialização da enum `com.tplink.libtapocameranetwork.model.Method` no artefacto. Não foi encontrado um call site de invocação nesta auditoria. Permanecem apenas nomes de métodos/RPC candidatos; não os tratar como endpoints REST nem como prova de disponibilidade cloud.

**Nova auditoria dirigida:** foi criado o workflow `.github/workflows/mc210-camera-recording-download-audit.yml` no commit `b36feda5a9029edef740f2455bd84c1ca9bb05bd`, para recolher as implementações completas de playback, componentes, APIs de media, repositórios de câmara e call sites. O workflow iniciou no run `50122050750`; a etapa de análise dos DEX estava ainda em execução na última consulta. O workflow de auditoria anterior foi ajustado no commit `6981fd03e63a44ce91eca1c039fa279e8c604a38` para também ser acionado quando o novo workflow é alterado.

**Estado rigoroso:** a auditoria explica o significado da capacidade `RECORD_DOWNLOAD` e elimina dois falsos caminhos (worker de onboarding e Growth Record). Ainda não há evidência de uma operação de pesquisa de gravações cloud ou de uma transferência remota aplicável à MC210. A baseline 0.6.0 permanece intocada.


### 12.24 Auditoria de playback e vídeo cloud — run 50122050750

O artefacto `mc210-camera-recording-download-audit` foi descarregado e validado:
- run `50122050750`, conclusão `success`;
- artefacto ID `17146913850`;
- tamanho 6 755 858 bytes; SHA-256 `23a5676160802c906e0c02ccce8c33e4a71366158fca0f90d5874974f02e39d2`;
- ZIP íntegro; contém o índice JSON e a listagem integral de instruções Smali.

**Descoberta importante:** o APK inclui uma stack dedicada a vídeo cloud, distinta dos repositórios de playback da câmara:
- `com.tplink.libiotcloud.repository.CloudVideoRepository`;
- `com.tplink.libiotcloud.api.CloudVideoApiV2`;
- `CloudNewVideoViewModel` e `CloudVideoViewModel`;
- DTOs `ListActivitiesParams`, `ListActivitiesParamsByDate`, `ActivitiesResponse`, `Activity`, `Event`, `VideoBean` e `CloudVideoV2`;
- camada `CloudVideoMediaAPI`.

O código de `CloudNewVideoViewModel` demonstra que o modelo consulta dispositivos cloud e atividades, pagina listas de atividades e trabalha com timestamps e objetos de vídeo. Por exemplo, o método `l8(ActivitiesResponse, ListActivitiesParams, String)` percorre `ActivitiesResponse.listing`, compara `Activity.id` com um UUID alvo e, se necessário, usa o timestamp do último evento para atualizar `endTime`, define `from = "0-0"` e pede mais atividades a `CloudVideoRepository.p1(ListActivitiesParams)`. O método paralelo `m8` faz uma operação equivalente com `ListActivitiesParamsByDate`.

O método `CloudVideoRepository.Q2(String)` chama `CloudVideoApiV2.getCloudVideoDevices(String)`. Isto confirma uma interface API cloud específica, mas ainda não revela os paths HTTP, os parâmetros de autenticação, o método que lista atividades nem qualquer operação de transferência do ficheiro.

**Limitação crítica de aplicabilidade:** os nomes internos dos fluxos incluem explicitamente variantes Tapo e Kasa (por exemplo, logs `loadMoreVideoListUtilTargetUuidForTapo/Kasa`). A presença destas classes na APK MERCUSYS não prova que o produto MC210 tenha acesso a este serviço cloud, que a conta do utilizador tenha subscrição/armazenamento cloud, nem que as gravações de deteção vistas em Reprodução usem esta stack. Não assumir que esta é a solução pretendida.

**Próxima recolha:** o workflow foi alargado no commit `79eb4c4649f40a28de74db468b703f33cbc44055` para incluir as implementações completas de `CloudVideoRepository`, `CloudVideoApiV2`, DTOs cloud, classes de vídeo/media e call sites. Run `50125513814` foi iniciado para esta expansão; aguardar o resultado e confirmar se a API cloud é aplicável ao tipo/modelo MERCUSYS e se existe um fluxo de download de clips de eventos sem subscrição.

**Estado rigoroso:** identificámos a stack cloud genérica e uma operação de consulta de dispositivos cloud. Ainda não identificámos um endpoint de pesquisa/download aplicável à MC210 nem demonstrámos transferência de vídeo cloud. A baseline 0.6.0 permanece intocada.


### 12.25 Auditoria alargada da stack CloudVideo — run 50125513814

A execução 50125513814 terminou com sucesso. O artefacto 17149529227 foi descarregado e validado localmente:
- nome: mc210-camera-recording-download-audit;
- ZIP: 6 946 362 bytes;
- SHA-256: 858b4b7b0587cb3bead001e6cb2416df6a4ae12a346907574a9aa7154664d42d;
- conteúdo: listagem Smali de 70 484 792 bytes e índice JSON de 12 898 470 bytes;
- APKM real verificado pelo workflow antes da extração dos DEX.

**Novas chamadas concretas da API CloudVideoV2 identificadas no repositório** com.tplink.libiotcloud.repository.CloudVideoRepository:
- getActivityCenterListV2(url, ListActivitiesParams): lista atividades/eventos;
- getCloudListByDateStringV2(url, ListActivitiesParamsByDate): lista atividades por data;
- getCloudVideos(...): consulta páginas de vídeos cloud;
- getAllHasCloudProductDevices(...): enumera dispositivos com produto cloud;
- getCloudVideoDevices(url) e variante com dois parâmetros: consulta dispositivos cloud;
- retrieveOneActivityV2(url, Activity): recupera uma atividade individual;
- getSupportedDeviceIdList(url, ...): obtém IDs de dispositivos suportados;
- getSubscriptions(...), getProductList(...), getCareServiceCountryList(...) e getCloudProduct(...): operações de produto/subscrição/serviço cloud.

Os DTOs de paginação confirmam que ListActivitiesParams transporta intervalo temporal, filtro, cursor from, tamanho de página e ordem temporal; ActivitiesResponse devolve listing, limites temporais, cursor e tamanho de página. O ViewModel percorre a listagem e compara Activity.id com UUIDs, pelo que existe um mecanismo de correlação por UUID dentro desta stack — ainda não há qualquer prova de que o UUID de uma notificação MERCUSYS seja o mesmo identificador.

**O que esta auditoria ainda não encontrou:** não foi identificado um método Retrofit chamado downloadVideo, getDownloadUrl ou equivalente na interface CloudVideoApiV2. A interface invocada pelo repositório expõe consultas/listagens, gestão de subscrição/produto e operações sobre atividades. A camada CloudVideoMediaAPI expõe controlos de reprodução/media (por exemplo, preparar/reproduzir e associar MediaSource), mas não foi demonstrada uma API de exportação para ficheiro local. A existência de getCloudVideos não equivale a uma transferência integral nem prova que a resposta contenha um URL descarregável.

**Indícios fortes de que esta stack é partilhada com Tapo/Kasa, e não prova de suporte à MC210:**
- o repositório mantém estado TapoCareCache;
- consulta explicitamente países/planos/subscrições de Care;
- o CloudNewVideoViewModel resolve repositórios de dispositivos através de namespaces Tapo e Kasa (libtpnetwork_tapo, libtapocameraapi, hellotp);
- os fluxos e métodos associados incluem explicitamente variantes Tapo/Kasa.

Isto reforça a hipótese de código partilhado de cloud video orientado a Tapo/Kasa. Não permite, isoladamente, afirmar que a MC210 é incompatível, mas também não há evidência de elegibilidade MERCUSYS nem de que as gravações de deteção apresentadas pela app em Reprodução pertençam a este serviço cloud. A ligação entre o serviço e o produto/câmara tem de ser provada por filtros de modelo/tipo e pelo call site de UI/dispositivo.

**Próxima investigação necessária:**
1. extrair as anotações Retrofit da interface abstrata CloudVideoApiV2 (paths, verbos, headers e parâmetros), que não foram incluídas como corpos Smali pelo extrator atual;
2. mapear os parâmetros e resultados de getCloudVideos e retrieveOneActivityV2, incluindo se os DTOs contêm URL/token/segmentos e que tipo de media representam;
3. seguir o percurso de CloudVideoDevicesResultV2 e DeviceCloudProductV2 até ao filtro de tipos/modelos e verificar se existe algum ramo MERCUSYS;
4. em paralelo, prosseguir a cadeia independente de gravações da câmara (RPC/Thing/recording download) e relacionar a notificação real com o identificador usado na reprodução oficial.

**Estado rigoroso:** temos agora operações de listagem de atividades e vídeos cloud identificadas, mas ainda não existe prova de endpoint de download de ficheiro nem de aplicabilidade à MC210. Não implementar esta stack como solução MC210 nesta fase. A baseline 0.6.0 permanece intocada.


### 12.26 Correção de aplicabilidade: CloudVideo também contempla MER_CAMERA

A leitura integral do artefacto 17148624811 revelou um dado que obriga a corrigir a conclusão demasiado restritiva da secção 12.25: a stack CloudVideo não está limitada a Tapo/Kasa. Há código explícito para câmaras MERCUSYS.

**Evidência direta no repositório CloudVideoRepository:**
- O método b2() constrói explicitamente uma lista com EnumDeviceType.MER_CAMERA e EnumDeviceType.MER_DOORBELL, convertendo-a numa lista de tipos para a consulta cloud.
- O método N2(...) chama CloudVideoApiV2.getAllHasCloudProductDevices(...), usando paginação de 20 registos.
- O repositório mantém objetos DeviceCloudProductV2 por deviceId e consulta os seus campos de produto/estado.
- q2(DeviceCloudProductV2) aceita um produto quando se verifica uma das condições internas: subscrição/ordem ativa (g1) ou uma das condições de produto/trial (f1). h1 verifica produto PREMIUM com estado ativo; f1 contém especificamente os tipos de subscrição kasacare-v2/kasacare-v3 e estado de trial. Isto mostra que a elegibilidade é determinada por dados de produto/entitlement, não apenas pelo tipo de câmara.

**Outras operações efetivamente chamadas pelo repositório:**
- getActivityCenterListV2(...) — lista de atividades;
- getCloudListByDateStringV2(...) — atividades por data;
- getCloudVideos(...) — lista paginada de vídeos;
- getVideoDateListNew(...) — datas com vídeos, recebendo ListTimestampsRequest e DevicesFilter;
- retrieveOneActivityV2(...) — recuperação de uma atividade individual;
- getAllHasCloudProductDevices(...) — dispositivos com produto cloud.

**Impacto na hipótese de trabalho:** deixa de ser correto tratar a stack como irrelevante para a MC210 apenas por ser partilhada com Tapo/Kasa. O APK inclui explicitamente MER_CAMERA na descoberta de dispositivos com produto cloud. Contudo, isto ainda não prova que o modelo MC210 concreto seja elegível, que a conta do utilizador tenha um produto/trial ativo, nem que as gravações de deteção presentes em Reprodução sejam as mesmas atividades/vídeos desta stack. O utilizador não pretende uma subscrição; por isso, qualquer dependência de entitlement pago pode inviabilizar esta via.

**Download continua por demonstrar:** os métodos identificados permitem consultar listas de vídeos e atividades, mas ainda não foi localizada uma operação que transfira o conteúdo integral para um ficheiro local. A interface Retrofit CloudVideoApiV2 não foi corretamente auditada na execução anterior porque o extrator tentou chamar get_annotations() diretamente em EncodedMethod, método inexistente no Androguard 4.1.3. Esta falha foi corrigida no workflow para percorrer ANNOTATIONS_DIRECTORY_ITEM e associar MethodAnnotation aos métodos; commit 3146de1b1586720dd07c1f4748793e403c4e49f3. A execução 50141620782 recolhe agora as anotações HTTP reais; aguardar o artefacto antes de fixar paths/verbos.

**Conclusão revista:** a stack CloudVideo é potencialmente aplicável a câmaras MERCUSYS com produto cloud elegível, mas não está provado que forneça o download local pretendido nem que a MC210 do utilizador tenha entitlement. Manter esta via em investigação, em paralelo com o mecanismo independente de gravações locais/SD e RPC da câmara. A baseline 0.6.0 permanece intocada.


### 12.27 Auditoria Retrofit CloudVideo concluída — runs 50154209465 e 50154271803

As duas execuções CloudVideo que sucederam à correção do extrator terminaram com sucesso. As duas execuções de login 50154209388 e 50154216247 também terminaram com sucesso.

**Validação das execuções e artefactos:**
- run 50154209465, commit `4eefbd44e217da9e9f7c0a53640a5de20db2d6e0`, conclusão `success`;
  - artefacto ID `17162777740`, nome `mc210-camera-recording-download-audit`;
  - tamanho 7 115 010 bytes; digest GitHub SHA-256 `cfec574827f532eca69f8d28294d9b65decafd9977e3663fd0dc617d4d768d9f`;
  - ZIP descarregado e validado localmente; contém relatório Smali (71 496 663 bytes) e índice JSON (14 863 676 bytes).
- run 50154271803, commit `ef508caeae33ab49d525c3549fffbb96bef1800f`, conclusão `success`;
  - artefacto ID `17162707651`, nome `mc210-camera-recording-download-audit`;
  - tamanho 7 115 144 bytes; digest GitHub SHA-256 `6af2776089d74132fa79199a779d3fe9a90e8179c49f5ddcdb8e24e8e1dfc7a2`;
  - ZIP descarregado e validado localmente; contém relatório Smali e índice JSON, ambos com a mesma cobertura estrutural do primeiro.
- run 50154209388, conclusão `success`; artefacto de login ID `17166340954`, nome `mc210-mercusys-login-callgraph-audit`, tamanho 171 207 047 bytes. A auditoria de login repetida produziu artefacto; a análise substantiva do fluxo de login já estava documentada nas secções anteriores.
- run 50154216247, commit `6ef42db840d95589a4cf424ff1b8a9f55da81fd9`, conclusão `success`; artefacto de login ID `17169565290`, mesmo nome, tamanho 171 207 047 bytes; digest GitHub SHA-256 `f22f3ced04cdaf66c11414ac3d708c05147c0be18de213bfb1caade5dcc84070`.

**Correção do extrator confirmada:** o percurso de recolha das anotações Retrofit já associa as anotações de método às declarações de `CloudVideoApiV2`. Os paths HTTP da interface estão agora recuperados, em vez de depender apenas de nomes de métodos. Os valores internos das anotações de parâmetros anotados com objetos `EncodedArray` continuam a ser representados como strings pelo fallback `default=str`; por isso, não assumir que este relatório fornece integralmente os nomes/valores de todos os parâmetros Retrofit.

**Endpoints concretos identificados em `com.tplink.libiotcloud.api.CloudVideoApiV2`:**
- `getActivityCenterListV2` → `{url}/v2/activities/listActivities`;
- `getCloudListByDateStringV2` → `{url}/v2/activities/listActivitiesByDate`;
- `getAllHasCloudProductDevices` → `{url}/v2/device/packages/byAccount`;
- `getCloudVideos` → `{url}/v2/videos/list`;
- `getCloudVideoDevices` → `{url}/v2/videos/devices`;
- `getVideoDateListNew` → `{url}/v1/activities/listTimestamps`;
- `retrieveOneActivityV2` → `{url}/v2/activities/retrieveActivity`;
- `getCloudVideoByUUID` → `{url}/v2/videos/id`;
- `getRecentCloudVideo` → `{url}/v2/videos/recent`.

**Distinção entre endpoints usados e apenas declarados:**
- O repositório `CloudVideoRepository.O2(...)` chama efetivamente `getCloudVideos(...)`, com parâmetros de dispositivo, página e filtros/intervalo. É uma operação de listagem paginada, não uma operação demonstrada de transferência de bytes.
- O repositório chama `getVideoDateListNew`, `retrieveOneActivityV2`, `getActivityCenterListV2`, `getCloudListByDateStringV2` e `getAllHasCloudProductDevices` nos fluxos já identificados.
- `getCloudVideoByUUID` e `getRecentCloudVideo` aparecem na interface Retrofit, mas não foi encontrado call site no índice desta auditoria. Não os tratar como operações disponíveis no percurso efetivo sem localizar quem os invoca.
- A interface `CloudVideoApiV2` não contém um endpoint explicitamente identificado como download/exportação de ficheiro. O endpoint `/v2/videos/id` é uma consulta por identificador; o nome/path não prova que devolva o conteúdo binário.
- A camada `CloudVideoMediaAPI` continua a representar a camada de reprodução/media (MediaSource, estado e controlos do player). Não foi encontrado nesta recolha um call site que transforme a resposta de `getCloudVideos` num download integral para armazenamento local.

**Conclusão técnica atualizada:** a correção do extrator está validada e temos os paths HTTP reais das principais operações CloudVideo. A stack suporta explicitamente `MER_CAMERA` na descoberta de dispositivos com produto cloud (secção 12.26), mas permanece por provar que a MC210 concreta e a conta sem subscrição tenham acesso a estes clips. Mais importante, ainda não foi localizado um percurso de transferência integral para ficheiro: a API identificada até agora consulta atividades, dispositivos, datas e listas de vídeos. A investigação deve agora seguir os DTOs de resposta de `getCloudVideos` e `getCloudVideoByUUID`, procurar campos de URL/media/segmentos e seguir o consumo desses campos até à camada de reprodução; em paralelo, prosseguir a via independente Thing/RPC/RECORD_DOWNLOAD para gravações da câmara. Não implementar ainda a stack CloudVideo como solução de download automático.

A baseline funcional MC210 Alert 0.6.0 permanece intocada.


### 12.28 Nova pista decisiva: objetos HLS seguros e URIs de media

A inspeção dos call sites no artefacto do run 50154271803 permitiu avançar para além dos nomes de endpoints. A stack CloudVideo contém um modelo explícito de partes de vídeo seguras e um percurso de reprodução que consome diretamente os seus dados.

**DTO `PartCloudVideoSecure`:** a classe expõe os seguintes campos/getters:
- `m3u8`: conteúdo da playlist HLS;
- `uri`: URI de media/base usado para resolver o conteúdo;
- `uriExpiresAt`: prazo de validade do URI;
- `decryptionInfo`: dados de desencriptação;
- `duration`, `startTimestamp`, `resolution` e `encryptionMethod`.

**DTO `CloudVideoV2`:** contém `uuid`, `eventLocalTime`, `createdTime`, `eventTypes`, `videoThumbnails` e uma lista `partCloudVideos` de `PartCloudVideoSecure`. O DTO `VideoBean`, usado noutro percurso da stack, também expõe `url`, `streamUrl`, `decryptionInfo`, `encryptionMethod`, duração, tamanho e resolução.

**Call site efetivo de reprodução:** `com.tplink.camera.tmp.view.cloudvideo.VideoPlayerFragment.Ee(CloudVideoV2)`:
1. obtém a primeira parte de `CloudVideoV2.partCloudVideos`;
2. lê `m3u8`, `uri` e `decryptionInfo.key`;
3. quando existe chave, descodifica-a e escreve-a em `cloudvideo/video_hls.key`;
4. transforma a playlist M3U8 usando a chave e o URI/base, através de `jc1/a` e `ky0/a`;
5. grava a playlist transformada em `cloudvideo/playing.m3u8`;
6. constrói uma MediaSource HLS (`application/x-mpegURL`) e entrega-a a `CloudVideoMediaAPI.buildMediaSource(...)`/ExoPlayer.

Este é um percurso de reprodução HLS real, não uma inferência a partir de nomes. Mostra que a aplicação recebe uma playlist e um URI, trata a informação de encriptação e reproduz o conteúdo remoto. Não demonstra, por si só, que os segmentos sejam guardados localmente nem que exista uma função de exportação MP4.

**Renovação de URLs:** `VideoPlayerFragment.jf()` lê `PartCloudVideoSecure.uriExpiresAt` e consulta `VideoPlayerViewModel.g2(uriExpiresAt)`. Quando o prazo exige renovação, chama `VideoPlayerViewModel.f2(uuid, ...)` para obter um `CloudVideoItem` atualizado. Isto confirma que o URI é temporário e que um downloader terá de renovar os dados antes de continuar quando expiram; não deve persistir nem reutilizar indefinidamente URLs assinados.

**Correlação com eventos:** `CloudVideoV2.uuid` é usado pelo leitor e pela lógica de atualização do item. A stack também tem `Activity.id` e `Event.id`. Ainda não foi demonstrado que algum destes identificadores corresponda ao identificador presente no payload da notificação FCM `com.mercusys.halo`; essa correlação tem de ser medida com uma notificação real.

**Implicação para o desenvolvimento:** existe agora um percurso técnico plausível para obter o vídeo cloud:
1. autenticar e descobrir se a conta/dispositivo é elegível;
2. localizar a atividade e o objeto `CloudVideoV2` correspondente;
3. obter `PartCloudVideoSecure` e os dados M3U8/URI/chave;
4. interpretar a playlist, resolver e obter os segmentos HLS, respeitando a encriptação e validade;
5. reconstruir e validar um ficheiro local reproduzível.

Os passos 3–5 ainda não foram implementados nem testados fora da app oficial. É necessário inspecionar `jc1/a`, `ky0/a`, `CloudVideoMediaAPI` e os DataSource/HTTP factories usados pelo ExoPlayer para determinar o formato da playlist, o algoritmo de desencriptação, os cabeçalhos/cookies necessários e a possibilidade de concatenar segmentos num MP4 íntegro. Não copiar chaves, tokens, URLs assinados ou credenciais para relatórios/artefactos.

**Limitação de aplicabilidade mantém-se:** a stack inclui `MER_CAMERA`, mas ainda não se provou que a MC210 concreta e a conta sem subscrição tenham clips acessíveis por este serviço. Também não se provou que as gravações apresentadas na secção Reprodução da app MERCUSYS sejam os mesmos objetos `CloudVideoV2`. A via Thing/RPC/RECORD_DOWNLOAD continua em paralelo até a correlação ser confirmada.

A baseline funcional MC210 Alert 0.6.0 permanece intocada.


### 12.30 Auditoria HLS: confirmação de implementação de download

A auditoria do run 50170360352 foi descarregada e validada localmente (ZIP íntegro; SHA-256 `b90e5fe892a0ba359fb818654f0fe3171a0493e9b67db77f645a974fd3d7a940`). A análise dos métodos Smali confirma que a APK contém um downloader HLS real, integrado no ecrã cloud.

**Fluxo do ecrã:** `VideoPlayerFragment.Je()` obtém a primeira `PartCloudVideoSecure` do `CloudVideoV2`, lê playlist, URI, chave de desencriptação e duração, e prepara o download. O nome de ficheiro é derivado de `eventLocalTime` com extensão `.mp4`. A chamada observada cria `Lhy0/b` com identificador de tarefa e identificador de dispositivo e invoca `B(String,String,String,String,Ljy0/b)`. A implementação de `B) e o mapeamento inequívoco dos quatro parâmetros ainda não constam do relatório actual, porque a classe `Lhy0/b` não estava na lista de classes-alvo.

**Parser:** `Lky0/a.d(...)` percorre a playlist, trata linhas de segmento `.ts`, `#EXT-X-KEY`, `AES-128`, `AES-128-CTR`, `#EXTINF` e `#EXT-X-BYTERANGE`, e constrói `Liy0/c`/elementos `Liy0/d`. Quando necessário, obtém uma chave através de HTTP. `Lhy0/b.Q(File,Liy0/c)` percorre a lista, faz pedidos HTTP para os segmentos, aceita 200/206, trata gzip e ranges, aplica cifra através de `CipherInputStream` e escreve os dados num ficheiro temporário.

**Composição:** a tarefa cria uma pasta temporária `m3u8TempDownload`, usa `downloading.ts` e chama um pipeline `Lmc1/g.g(...)` para compor o resultado. O código de callbacks de conclusão e a implementação desse pipeline têm de ser recolhidos antes de afirmar o formato final ou a integridade MP4. O downloader grava inicialmente no armazenamento privado da app, não directamente em `DCIM/MC210`.

**Alteração da estratégia:** já não é necessário desenhar um downloader HLS de raiz. A prioridade passa a ser compreender e portar a implementação oficial (parser, worker de segmentos, cifra, composição, retries e callbacks) para um serviço próprio, mantendo a autenticação e a correlação de evento independentes. A existência desta implementação na APK não prova que o endpoint CloudVideo forneça clips da MC210 sem entitlement pago.

**Auditoria seguinte:** commit `9b26e3c05262244f2fe625f02ee0a034b208229e` acrescenta à lista de classes-alvo `Lhy0/b`, `Lhy0/i`, `Liy0/a/b/c/d`, `Lmc1/g`, `Lsn/w` e `Lez0/d`. O novo run deve recuperar `B), composição e callbacks, construtor de `Liy0/d), e as dependências de transferência. A baseline 0.6.0 permanece intocada.


### 12.31 Auditoria complementar do downloader e da composição MP4 — run 50171686453

O run **50171686453** terminou com sucesso no commit `9b26e3c05262244f2fe625f02ee0a034b208229e`. O artefacto `17170392201` foi descarregado e validado localmente:
- ZIP: 7 491 008 bytes;
- SHA-256 local: `2705dacdb7910e77f1eb991519f0a759c49cc2a68467143c6b265e7a5d93c957`, igual ao digest publicado pelo GitHub;
- `testzip=None`; conteúdo: relatório Smali de 74 779 739 bytes e índice JSON de 15 266 409 bytes.

**Downloader HLS — confirmação adicional:**
- `Lhy0/b.B(String,String,String,String,Ljy0/b)` é um wrapper que delega para `D(...)`, passando os quatro argumentos de texto, um booleano `false`, uma string vazia e o callback. A variante `C(String,String,String,Ljy0/b)` chama o mesmo método com booleano `true`. A semântica exata dos quatro argumentos ainda deve ser estabelecida lendo `D(...)` e o call site `VideoPlayerFragment.Je()`; não inferir nomes de parâmetros só pela assinatura.
- `Lhy0/b.Q(File,Liy0/c)` percorre os segmentos descritos por `Liy0/c`. Para cada `Liy0/d`, lê URL/nome, intervalo e metadados de cifra; abre ligação HTTP com timeouts configurados, aceita respostas 200 e 206, verifica gzip, lê o fluxo e, quando o segmento declara cifra, constrói um `Cipher` por `Lez0/d.d(...)` e envolve o input em `CipherInputStream`. Os bytes são acrescentados ao ficheiro de saída em blocos, com contagem cumulativa.
- `Liy0/c` é o contentor da base URL e da lista de segmentos. `Liy0/d` contém o identificador/nome do segmento, duração, offsets/intervalos, indicador de cifra e os dois parâmetros de cifra usados pelo worker. O parser `Lky0/a.d(...)`, chamado também pelo worker auxiliar `Lhy0/i`, transforma a playlist em tais estruturas.
- O método de ligação `Lhy0/b.L(...)), o método de range `z(...)` e o percurso de resposta 200/206 confirmam que o downloader suporta transferência segmentada e byte ranges; não é uma simples cópia de ficheiro local.

**Composição do ficheiro final:**
- O callback `Lsn/w$b.b(Liy0/c)` inicia uma etapa de conversão, cria o ficheiro intermédio `downloading.ts` e chama `Lmc1/g.g(tsFile, mp4File, ...)`, com callbacks distintos para ficheiro inexistente, sucesso, progresso/snapshot, falha e conclusão.
- `Lmc1/g.g(...)` configura explicitamente uma instância de `com.tplink.libtpvideooutputengine.TPVideoOutputEngine`, define o identificador de dispositivo e o caminho do MP4 de saída, e alimenta o motor com blocos lidos do TS.
- O motor usa `com.tplink.libtpdemux.tsdemux.b` e os callbacks de demux/output; no fecho, `Lmc1/g.n(...)` faz flush/destroy do motor e rejeita ficheiros inexistentes ou vazios. O erro de composição é reportado como `generateMP4 failed`.
- Portanto, a composição final não é mera concatenação dos segmentos TS com alteração de extensão: a APK usa um motor próprio de demux/output para gerar MP4. Ainda falta recuperar integralmente o contrato de callbacks e validar o MP4 produzido num teste real, incluindo descodificação integral.

**Consequência para a implementação própria:** a sequência técnica ficou substancialmente fechada no plano estático: playlist → segmentos/ranges HTTP → desencriptação por segmento quando aplicável → TS temporário → composição por `TPVideoOutputEngine` → MP4. A parte que pode exigir maior esforço de portabilidade é o motor proprietário `libtpvideooutputengine`/demux e as suas dependências nativas, não o download HLS em si. Antes de portar, devemos verificar se a biblioteca nativa está incluída no APKM e qual a sua licença/compatibilidade; não presumir que é possível reproduzi-la apenas com código Java/Kotlin.

**Limitações que permanecem:**
1. Ainda não foi provado que a MC210 concreta e a conta do utilizador sem subscrição tenham acesso a objetos `CloudVideoV2`/HLS.
2. Ainda não foi demonstrada a correlação entre o payload FCM MERCUSYS e `Activity.id`/`CloudVideoV2.uuid`.
3. O relatório desta execução ainda não fecha a semântica de todos os argumentos de `Lhy0/b.D(...)`, a renovação de URLs expirados durante uma transferência longa, nem a política completa de retries/cancelamento.
4. Não foi realizado download cloud real nem teste de MP4 no Pixel 10 Pro. Nenhum login, entitlement ou transferência deve ser considerado funcional.
5. O destino original do downloader oficial é armazenamento privado da aplicação; a gravação final em `DCIM/MC210` continua a ser responsabilidade da nossa app.

**Próximas ações concretas:** (i) extrair `Lhy0/b.D(...)` e o call site completo `VideoPlayerFragment.Je()` para mapear parâmetros e lifecycle; (ii) inspecionar `Lez0/d.d(...)` e dependências nativas de `TPVideoOutputEngine`; (iii) localizar o ponto que renova `PartCloudVideoSecure` durante/antes do download; (iv) avançar em paralelo na correlação do identificador FCM com UUID e no teste de elegibilidade MER_CAMERA. A baseline funcional 0.6.0 permanece intocada.


### 12.32 Mapeamento dos parâmetros do download e cifra AES

A leitura integral de `VideoPlayerFragment.Je()`, `Lhy0/b.D(...)` e `Lez0/d` no artefacto 17170392201 fecha o mapeamento do início da transferência:

- `Je()` obtém a primeira `PartCloudVideoSecure` do `CloudVideoV2` e valida previamente que o clip contém uma parte utilizável.
- Lê a duração; obtém o UUID do `CloudVideoV2` para instrumentação; descodifica a playlist M3U8; lê o URI da parte; obtém a chave de desencriptação, quando presente; e constrói o nome final a partir de `eventLocalTime + ".mp4"`.
- O construtor de `Lhy0/b` recebe o valor de configuração `"1000"` e o identificador de dispositivo transformado por `jc1/a.h(...)`.
- A invocação `B(...)` recebe, por ordem, nome de ficheiro, playlist M3U8 descodificada, URI e chave, além do callback. O wrapper encaminha estes quatro valores para `D(...)`, com o modo booleano `false` e string auxiliar vazia.
- `D(...)` valida o nome/estado da tarefa, impede duplicação/conflito com uma tarefa já em execução e delega a preparação da playlist para `Lhy0/i`/ `Lky0/a.d(...)`. A variante pública `C(...)` usa o modo booleano `true`; não é o percurso observado no botão de download de `Je()`.

**Cifra por segmento — algoritmo agora determinado:**
- `Lez0/d.b(String)` reconhece `AES-128-CBC` como modo 1 e `AES-128-CTR` como modo 2.
- `Lez0/d.a(int)` instancia, respectivamente, `AES/CBC/PKCS7Padding` e `AES/CTR/NoPadding`.
- `Lez0/d.d(key, iv, mode)` converte a chave para bytes, converte o IV hexadecimal para um array de 16 bytes, cria `SecretKeySpec("AES")` e `IvParameterSpec`, e inicializa o Cipher em modo de desencriptação.
- A conversão de IV aceita prefixo `0x` e normaliza para 16 bytes. Não guardar nem imprimir chaves/IVs de clips em logs ou artefactos.

**Estado:** a cadeia HLS está agora descrita com maior precisão, incluindo os argumentos efectivos e os modos AES. Continua por provar a acessibilidade de clips da MC210 sem subscrição e a correlação entre a notificação FCM e o UUID. A geração MP4 depende de `TPVideoOutputEngine`/demux proprietário; a presença e compatibilidade da biblioteca nativa ainda têm de ser verificadas. Não houve download real nem teste no Pixel. A baseline 0.6.0 permanece intocada.


### 12.33 Inventário das bibliotecas nativas — run 50173374790

O workflow `50173374790` terminou com sucesso. Artefacto `17171964078`:
- 7 509 777 bytes;
- SHA-256 local `3e595f441277fd25b6cec176492c1f0b6f0ad3deab2cc3043cb02eb117dcc0fa`, igual ao digest publicado pelo GitHub;
- ZIP íntegro (`testzip=None`);
- contém o relatório Smali, índice JSON e inventário de bibliotecas nativas.

O inventário percorreu todos os APKs internos do APKM e encontrou **182 entradas de bibliotecas nativas** (duas arquitecturas: `armeabi-v7a` e `arm64-v8a`). Estão presentes, entre outras, `libavcodec.so`, `libavformat.so`, `libavutil.so`, `libswscale.so`, `libswresample.so`, `libavfilter.so`, `libffmpeg-lib.so`, `libffmpeg-transcode-lib.so`, `libffmpeg-metadata-lib.so` e `libffmpeg-opus-lib.so`.

**Resultado negativo importante:** não foi encontrada qualquer entrada com nome explícito `libtpvideooutputengine.so` ou `libtpdemux.so`. Isto não prova que o motor não use código nativo: a classe Java/Kotlin `TPVideoOutputEngine` pode funcionar como wrapper sobre FFmpeg ou outras bibliotecas genéricas. O inventário também mostra que existe uma base FFmpeg relevante dentro dos splits oficiais, mas não prova que a licença/ABI/API permita reutilização independente.

A classe `Lmc1/g` instancia o tipo `com.tplink.libtpvideooutputengine.TPVideoOutputEngine` (implementação/interface `wc1/b` no Smali), configura ID do dispositivo e caminho MP4, e entrega blocos de dados TS; a classe `com.tplink.libtpdemux.tsdemux.b` participa no demux TS. A nova auditoria, commit `610b449d988d49bf79d942528d944eac88d45939`, foi expandida para incluir estas classes, os pacotes `libtpvideooutputengine`/`libtpdemux`, e pesquisa por `System.loadLibrary`/métodos JNI. A auditoria expandida terminou no run 50174801889; os resultados estão detalhados na secção 12.34.

**Próximo passo técnico:** determinar se `TPVideoOutputEngine` é interface Java implementada por wrapper concreto, quais os métodos JNI e bibliotecas carregadas, e se a composição pode ser substituída por MediaMuxer Android ou FFmpeg legalmente redistribuível. Não copiar bibliotecas do APK oficial para a app sem resolver licenciamento e compatibilidade. A baseline 0.6.0 permanece intocada.


### 12.34 Auditoria aprofundada do motor TS→MP4 — run 50174801889

A execução 50174801889 terminou com sucesso. Artefacto 17172267429:
- 8 122 507 bytes;
- SHA-256 verificado localmente: c1b10695a1bcb461417ee77fc61bad60784fd71f567ed09d1084d4fb404135ad, coincidente com o digest publicado pelo GitHub;
- ZIP íntegro, sem erros de CRC;
- relatório Smali de 80 003 640 bytes, índice JSON de 16 100 287 bytes e inventário nativo.

**O que a auditoria confirmou no código:**
- Lmc1/g.g(tsFile, mp4File, ...) cria directamente com/tplink/libtpdemux/tsdemux/b, regista o callback do demux, configura o motor de saída e só depois inicia a leitura do TS.
- O objecto de saída é mantido pelo campo tipado como Lad1/a, mas é verificado e convertido explicitamente para com/tplink/libtpvideooutputengine.TPVideoOutputEngine (Lwc1/b). A rotina configura o identificador de dispositivo através de s(deviceIdMd5), define o caminho de saída através de p(mp4AbsolutePath) e instala callback de progresso/snapshot através de u(...).
- O caminho de dados passa por Lmc1/e e Lmc1/f; o método Lmc1/g.l(...) entrega blocos ao demux TS através de tsdemux.b.H(byte[], int). O demux é finalizado por K().
- No encerramento, Lmc1/g.n(...) chama flush() e destroy() no motor e verifica que o ficheiro MP4 existe e não está vazio. A rotina de composição reporta generateMP4 failed se a validação falhar.
- A classe Lwc1/b não é uma simples interface vazia: contém estado e encaminha operações para componentes concretos Lzc1/b, Lzc1/e, Lzc1/f e Lcd1/g. Isto aponta para uma camada Java/Kotlin de orquestração do pipeline, com componentes internos separados.
- O inventário continua a não encontrar bibliotecas com os nomes libtpvideooutputengine.so ou libtpdemux.so. As chamadas System.loadLibrary localizadas nesta auditoria pertencem a outras dependências (por exemplo, CameraX, Matter/CHIP, React Native e utilitários comuns); não foi encontrada uma chamada que associe explicitamente o motor de gravação a uma biblioteca nativa própria com esses nomes.

**O que ainda não ficou provado:**
- A auditoria não demonstra que o motor seja integralmente Java/Kotlin: os componentes internos zc1/* e cd1/* ainda carecem de leitura completa e de rastreio das suas dependências.
- Não se identificou uma chamada JNI directa no percurso Lmc1/g/Lwc1/b, mas a ausência de uma chamada directa nesse wrapper não exclui JNI em classes inferiores nem dependências carregadas indirectamente.
- O facto de o APKM conter bibliotecas FFmpeg não demonstra que este pipeline as use; não foi localizada nesta passagem uma ligação concreta entre TPVideoOutputEngine e essas bibliotecas.
- Não há ficheiro de vídeo de teste para validar o MP4 final, os codecs, timestamps, áudio, compatibilidade do output ou reprodução integral.

**Consequência para a estratégia de implementação:**
- Já não é rigoroso descrever o motor como uma caixa-preta nativa autónoma com uma biblioteca libtpvideooutputengine.so identificada. O que está confirmado é um wrapper Java/Kotlin (Lwc1/b) que orquestra componentes internos e um demux TS (com/tplink/libtpdemux/tsdemux/b), sem biblioteca nativa de nome correspondente detectada.
- Ainda não se deve substituir o pipeline por MediaMuxer sem primeiro obter os parâmetros de codec e amostras elementares do demux: MediaMuxer não aceita TS bruto e requer amostras codificadas com formatos e timestamps correctos.
- A alternativa mais promissora a investigar é compreender os componentes zc1/* e cd1/*, determinar se usam MediaCodec/MediaMuxer ou FFmpeg, e só então escolher uma implementação independente. Não reutilizar binários proprietários sem análise de licença.

**Próximas acções:** (i) extrair integralmente Lzc1/b, Lzc1/e, Lzc1/f, Lcd1/g e as suas dependências; (ii) identificar todos os métodos native e bibliotecas carregadas indirectamente por essas classes; (iii) confirmar se o demux produz amostras H.264/H.265/AAC e os respectivos PTS/DTS; (iv) prosseguir em paralelo a autenticação AccountV2, a descoberta efectiva de MER_CAMERA e a correlação FCM→UUID. Não houve download cloud real nem teste no Pixel 10 Pro. A baseline funcional 0.6.0 permanece intocada.


### 12.35 Evidência de utilização do framework multimédia Android

A leitura dos métodos concretos de Lzc1/b, Lzc1/e e Lcd1/g revelou uma pista mais específica sobre a implementação do motor:
- Lzc1/b e Lzc1/e processam objetos StreamMediaData, incluindo MIME type, rawData, PTS/DTS, indicação de keyframe e parâmetros de áudio.
- Lzc1/b constrói MediaFormat para áudio AAC (audio/mp4a-latm), extraindo configuração AudioSpecificConfig (csd-0), sample-rate e channel-count. O mesmo método encaminha amostras e timestamps para o componente Ly31/q.
- Lzc1/e repete a preparação do MediaFormat AAC, regista PTS em MediaCodec.BufferInfo e encaminha os dados para o componente Ly31/q ou para um caminho de codificação de áudio La41/a.
- Lcd1/g gere uma fila de StreamMediaData e entrega amostras ao pipeline de transcodificação; os dados incluem PTS em microssegundos e SEI. O pipeline selecciona implementações Kc1/f ou Kc1/h e pode alternar o modo de descodificação perante erro.
- A auditoria encontra referências directas a Android MediaCodec.BufferInfo e MediaFormat no pipeline, o que confirma integração com o framework multimédia Android. Não foi encontrada referência directa a Android MediaMuxer no relatório.

**Interpretação:** o motor não é simplesmente um wrapper que despeja TS para uma biblioteca FFmpeg. Há processamento de amostras e configuração de formatos no código Java/Kotlin, com componentes internos de transcodificação/descodificação e uso de APIs multimédia Android. Isto torna plausível uma reimplementação nativa da aplicação com MediaCodec e MediaMuxer, mas não prova que seja trivial: ainda é necessário fechar a separação de áudio/vídeo, os codecs suportados, extradata, timestamps, sincronização A/V e a função exacta dos componentes Ly31/q, Z31/* e Kc1/*.

**Direcção técnica revista:** não assumir FFmpeg nem MediaMuxer como solução já demonstrada. Primeiro mapear o pipeline de saída Ly31/q e os componentes Z31/*, identificar onde é criado o MP4 e se existe um muxer encapsulado em classes auxiliares. Se o motor oficial usar apenas APIs Android, a app poderá implementar uma alternativa independente sem transportar bibliotecas proprietárias. Não houve ainda MP4 real para validação.


### 12.36 Separação do pipeline cloud face ao MediaMuxer do CameraX — run 50177050913

A execução 50177050913 terminou com sucesso. Artefacto 17172569911:
- 8 351 777 bytes;
- SHA-256 local verificado: e83f474d34533cb271421b4a642cf4e860382fb59c3806352e64cfa95fd5c5d4, coincidente com o digest publicado pelo GitHub;
- ZIP íntegro, sem erros de CRC.

**Distinção importante sobre MediaMuxer:**
- A pesquisa por MediaMuxer encontrou referências em classes androidx.camera.video (Recorder, RecordingRecord e Api26Impl), ou seja, no subsistema CameraX de gravação local da câmara do telemóvel.
- Não foi encontrada uma referência a MediaMuxer no percurso TPVideoOutputEngine/Lmc1/g/Lwc1/b analisado. Portanto, as referências CameraX não podem ser usadas como prova de que o downloader cloud MERCUSYS utilize MediaMuxer.

**Cadeia de processamento de amostras observada:**
- Lmc1/g encaminha os blocos TS para com/tplink/libtpdemux/tsdemux/b; os dados de saída são representados por StreamMediaData.
- Lwc1/b funciona como fachada/orquestrador: o método b(StreamMediaData) encaminha dados para Lzc1/e, Lzc1/b ou Lcd1/g, consoante o modo/configuração.
- Lzc1/e separa o tratamento de vídeo e áudio. Para vídeo, identifica keyframes, obtém configuração de codec a partir de Lxc1/a e envia os dados, MIME type e PTS para Ly31/q. Para áudio AAC, constrói MediaFormat com MIME audio/mp4a-latm, csd-0, sample-rate e channel-count; os dados são transportados com MediaCodec.BufferInfo e PTS.
- Lzc1/e.w() prepara um nome de ficheiro .mp4 e cria um objecto Lt71/a com esse caminho; no final chama Lt71/a.d(). Este é, até agora, o candidato mais directo a writer/container do MP4. A implementação de Lt71/a ainda não foi recuperada nesta execução.
- Lcd1/g mantém uma fila de StreamMediaData, preserva a ordenação temporal e os keyframes, e encaminha os dados para o callback de processamento. Lzc1/b também constrói StreamMediaData de áudio AAC a partir de saídas com MediaCodec.BufferInfo.
- O pipeline contém tratamento de vídeo AVC e referências a parsing de parâmetros de codec; não se deve assumir suporte universal a HEVC, áudio ou a todos os formatos sem fechar a implementação de Ly31/q e do writer.

**Conclusão revista:** o motor de saída não é demonstravelmente um simples MediaMuxer. Há uma camada de demux TS, filas e transformação de amostras, uma via de configuração/encaminhamento de codecs e um writer separado (Lt71/a). A possibilidade de substituir o motor oficial por APIs Android continua em aberto; é prematuro escolher MediaMuxer ou FFmpeg antes de inspeccionar Lt71/a, Ly31/q, Lxc1/a e as classes de codec associadas.

**Próxima auditoria:** a selecção do workflow foi corrigida para incluir explicitamente Lzc1/*, Lz31/*, Lkc1/*, Ly31/*, La41/*, Lt71/*, Lyc1/*, Lxc1/* e dependências próximas. O commit 53972c144a18f329a2013441f0e0b12d26832df8 iniciou o run 50178510244, que ainda estava em curso na última consulta. Uma alteração adicional para ampliar dependências foi preparada no commit 959a1159d0de48210af4ab953d3062fe0ac8879e e iniciou o run 50178563852, que também se encontrava em curso na última consulta. Este segundo run inclui Lt71/*, Lyc1/*, Lxc1/* e outras dependências directas para localizar o writer MP4.

Não houve download cloud real nem teste MP4 no Pixel 10 Pro. A baseline funcional 0.6.0 permanece intocada.

### 12.37 Confirmação do writer MP4 Android — runs 50178510244 e 50178563852

As duas auditorias complementares terminaram com sucesso e os artefactos foram descarregados e verificados:

- Run **50178510244**, commit de origem `53972c144a18f329a2013441f0e0b12d26832df8`, artefacto `17174722184`, ZIP com 8 499 506 bytes, SHA-256 `7326ac1016348a1d583bf9dcee4f785a8f2280bed2a6a05a73c01d9c4624b59a`; ZIP íntegro.
- Run **50178563852**, commit de origem `959a1159d0de48210af4ab953d3062fe0ac8879e`, artefacto `17174990359`, ZIP com 8 515 641 bytes, SHA-256 `f7a0dec6dfba72222a23aa26bbf8ea49fbaa60bae6a277dc60756aa278a16d9a`; ZIP íntegro.
- Ambos incluem relatório Smali, índice JSON e inventário de bibliotecas nativas. Os métodos centrais de processamento foram recuperados nos dois artefactos; a segunda auditoria inclui a selecção expandida de classes/dependências.

**Correcção da conclusão da secção 12.36 — MediaMuxer faz parte, sim, do caminho cloud:**

A leitura integral da classe `Lt71/a` e dos seus chamadores fecha a questão:

- `Lt71/a.<init>(String)` instancia directamente `android.media.MediaMuxer(outputPath, 0)`.
- `Lt71/a.b(MediaFormat)` adiciona a pista de vídeo; `Lt71/a.a(MediaFormat)` adiciona a pista de áudio.
- `Lt71/a.c()` chama `MediaMuxer.start()`.
- `Lt71/a.g(ByteBuffer, BufferInfo)` escreve amostras de vídeo e `Lt71/a.e(ByteBuffer, BufferInfo)` escreve amostras de áudio; ambas delegam para `writeSampleData(trackIndex, buffer, bufferInfo)`.
- `Lt71/a.d()` fecha o muxer com `stop()` e `release()`, quando as pistas necessárias foram configuradas.
- O caminho não é apenas uma referência incidental ao MediaMuxer: `Lzc1/e.w()` cria `Lt71/a` com o caminho `.mp4`; `Lzc1/e.J()` adiciona as pistas e inicia o muxer; os métodos de saída encaminham os buffers/timestamps para as rotinas de escrita de `Lt71/a`.

Assim, as referências CameraX identificadas na secção 12.36 eram irrelevantes para a cadeia cloud, mas a ausência de uma referência directa a MediaMuxer no relatório daquela execução era uma limitação da extracção/análise, não uma característica do código oficial. A conclusão anterior de que o writer continuava por identificar fica substituída por esta evidência.

**O que o pipeline prepara antes de escrever o MP4:**

- O demux TS entrega `StreamMediaData` ao motor `TPVideoOutputEngine`/fachada `Lwc1/b`; o caminho de composição continua a ser iniciado por `Lmc1/g.g(tsFile, mp4File, ...)`.
- `Lzc1/e` separa vídeo e áudio. Para vídeo, usa o parser NAL `Ly31/q`, identifica keyframes e encaminha unidades elementares com MIME e PTS. A classe `Lxc1/a` recolhe parâmetros HEVC VPS/SPS/PPS, determina largura/altura e prepara um `MediaFormat` `video/hevc` com `csd-0`; o tratamento AVC também é reconhecido no parser de configuração.
- Para áudio AAC, `Lzc1/e` interpreta o cabeçalho ADTS, deriva AudioSpecificConfig (`csd-0`), sample rate e número de canais, cria `MediaFormat` `audio/mp4a-latm` e remove o cabeçalho ADTS antes de encaminhar as amostras.
- `Ly31/a.c(...)` é outro parser de ADTS/AAC no pipeline, que converte frames em `StreamMediaData` com MIME AAC e timestamps em microssegundos.
- O writer recebe buffers e `MediaCodec.BufferInfo` com offset, tamanho, flags e `presentationTimeUs`. O fluxo analisado não exige que o downloader entregue TS bruto directamente ao MediaMuxer: o demux e os parsers transformam-no em amostras elementares e respectivos formatos antes da escrita.

**Implicação para a implementação própria:**

A alternativa independente com APIs Android é agora tecnicamente concreta: HLS → segmentos TS → desencriptação por segmento quando aplicável → demux TS → extracção de NAL/ADTS e parâmetros de codec → `MediaFormat` + amostras codificadas com PTS → `MediaMuxer` → MP4. Não é necessário reproduzir um container proprietário nem transportar uma biblioteca `libtpvideooutputengine.so` com esse nome.

Ainda não é correcto afirmar que esta implementação é trivial ou que todos os formatos estão cobertos. É necessário fechar a semântica de offsets/flags e timestamps, o comportamento para AVC/HEVC, o sincronismo A/V, a condição exacta de início/fecho do muxer, os caminhos alternativos de transcodificação e o tratamento de segmentos/ficheiros incompletos. O modo alternativo que usa `La41/a` e os caminhos de áudio Opus/raw carecem de análise dirigida; não generalizar o caminho AAC observado a todos os clips.

**Próximas acções:**
1. Recuperar os métodos completos `Lzc1/e.f/g/h/j/k`, `Lzc1/e.x` e os callbacks do demux para mapear flags, PTS, DTS, offsets e condição de início/fim.
2. Inspeccionar `La41/a`, `Lz31/e` e os caminhos Opus/raw para saber se são usados em clips cloud e se envolvem transcodificação.
3. Identificar os formatos efectivamente emitidos pela MC210 e confirmar suporte AVC/HEVC no percurso cloud.
4. Implementar primeiro um módulo isolado de conversão TS→MP4 com amostras de teste não sensíveis; validar reprodução integral, duração, áudio e sincronização antes de o ligar à cloud.
5. Em paralelo, continuar a fechar autenticação AccountV2, entitlement MER_CAMERA e correlação FCM→UUID.

**Limitações mantidas:** não foi efectuado login real, não foi provado entitlement CloudVideo da conta/MC210, não foi demonstrada a correlação da notificação com `CloudVideoV2.uuid`, não foi descarregado qualquer clip cloud e não existe teste MP4 real no Pixel 10 Pro. A baseline funcional **MC210 Alert 0.6.0 permanece intocada**.

### 12.38 Fecho do percurso de áudio e transcodificação AAC

A leitura complementar de `Lzc1/e.o(StreamMediaData)`, `La41/a`, `Lz31/e` e dos chamadores do motor permite distinguir os percursos de áudio:

- Quando a amostra recebida já é AAC (`audio/mp4a-latm`), `Lzc1/e` interpreta o cabeçalho ADTS, cria o `MediaFormat` AAC com AudioSpecificConfig, sample rate e channel count, remove o cabeçalho ADTS e encaminha a amostra comprimida com PTS para a fila de saída.
- Quando recebe áudio raw/PCM, `Lzc1/e` cria `La41/a`, configura um encoder Android `MediaCodec` para `audio/mp4a-latm` e alimenta-o com PCM. A classe procura um encoder AAC disponível através de `MediaCodecList`, configura o formato AAC e recolhe as amostras comprimidas de saída e o respectivo `MediaCodec.BufferInfo`; o callback recebe também o timestamp ajustado.
- O caminho Opus usa `Lz31/e`, que contém uma dependência explícita de `com.tplink.libtpffmpeg.FFMpegOpusCodec`. O método `Lz31/e.b(StreamMediaData)` envia os bytes Opus para esse descodificador e transforma os `AudioFrame` resultantes em áudio raw/PCM. Esse PCM pode seguir para `La41/a` para codificação AAC antes de entrar no MP4.
- O caminho de codificação AAC é, portanto, uma conversão real por `MediaCodec`, não uma simples mudança do MIME type. O inventário nativo anterior identificou bibliotecas FFmpeg no APKM, mas continua por estabelecer qual a biblioteca exacta carregada por `FFMpegOpusCodec` e se é viável substituí-la por um descodificador Android independente.

**Consequência para a implementação própria:**

O percurso AAC directo pode ser implementado sem transcodificação: retirar ADTS, construir correctamente `csd-0`/MediaFormat e muxar as amostras AAC com PTS. Para áudio Opus, será necessário descodificar para PCM e voltar a codificar AAC (ou adoptar outro percurso de container/codec compatível); não se pode enviar Opus directamente para a pista AAC. O caminho raw também exige um encoder AAC disponível no dispositivo, com fallback e tratamento de falha.

**Ainda por fechar:** correspondência exacta entre os timestamps de áudio e vídeo depois de descodificação/encoding, latência/offset introduzido pelo encoder, flags de fim de stream, tratamento de gaps e se o perfil real da MC210 usa AAC, Opus ou outro formato. A existência de `FFMpegOpusCodec` no APK não prova que todos os clips MC210 usem Opus.

A baseline funcional **MC210 Alert 0.6.0 permanece intocada**. Não foi efectuado download cloud real nem teste de MP4 no Pixel 10 Pro.

### 12.39 Ligação do signer ao Retrofit concreto de AccountV2

Foi descarregado e analisado o artefacto `mc210-mercusys-login-callgraph-audit` do run **50154216247**:
- Job `154659662314`, conclusão `success`.
- Artefacto `17169565290`, 171 207 047 bytes.
- SHA-256 verificado localmente: `f22f3ced04cdaf66c11414ac3d708c05147c0be18de213bfb1caade5dcc84070`, coincidente com o digest publicado pelo GitHub.
- ZIP íntegro; contém o relatório de call-graph, índice de strings e métodos serializados.

**Cadeia concreta agora demonstrada:**

1. O construtor de `com.tplink.libtpnetwork.TPCloudNetwork.repository.TCAccountRepository` recebe `lt/b`, chama `lt/b.m()` e pede ao service manager `kt/a` a instância Retrofit de `AccountV2Api` (e de `WebServiceV2Api`).
2. `kt/a.<init>(Lot/a)` passa `Lot/a.j()` como base URL ao construtor Retrofit e cria `Lpt/u` com o mesmo objecto de configuração como implementação do fornecedor `Lpt/u$a`.
3. `Lpt/u.create()` constrói o `OkHttpClient`, instala os interceptors auxiliares `Lpt/m` e `Lpt/q` e, se o fornecedor devolver AccessKey e SecretKey não nulas, instancia `Lpt/r` com esses dois valores e adiciona-o como interceptor HTTP.
4. `Lpt/r` é o signer já analisado: só assina pedidos com `signature-required: true`, calcula Content-MD5, cria nonce UUID, usa o caminho codificado, timestamp `9999999999` e HMAC-SHA1, e produz `X-Authorization`.
5. O construtor de `Lot/a` recebe `lt/a` e copia para o seu objecto os valores/configurações desse contexto. Em particular, os campos que alimentam o par AccessKey/SecretKey do signer provêm do fornecedor `lt/a`; não são escolhidos por inferência a partir de uma implementação Tapo.
6. O construtor de `TCAccountRepository` obtém a interface `AccountV2Api` através desse service manager/Retrofit. Os métodos `n0` e `o0` invocam `loginByAccount` na interface guardada no próprio repositório, incluindo o caminho de repetição com `appServerUrlV2`.

**Distinção importante — o par de `Lyw0/a` não é a fonte do signer AccountV2:**

A auditoria também encontrou `Lqz0/fh.d(...)`, que instancia outro `Lpt/r` com os valores de `Lyw0/a.d()` e `Lyw0/a.e()`. Contudo, esse factory cria explicitamente a interface `com.tplink.libtapocameranetwork.transport.remote.CloudAccessApi`, no cliente da stack de acesso remoto/câmara. Não é o factory `kt/a` usado pelo campo `AccountV2Api` do `TCAccountRepository`. Portanto, não transferir automaticamente o par `Lyw0/a` para o login AccountV2.

**Efeito sobre a implementação 0.11.0:**

- A incerteza principal da secção 11.2 — qual o signer e qual o fornecedor usados pelo cliente Retrofit de login — fica fechada no plano estático: é `Lpt/r` através de `Lpt/u`, com valores fornecidos pelo contexto `lt/a` adaptado por `Lot/a`.
- A implementação actual com valores estáticos só pode ser aceite depois de comparar, sem imprimir nem registar segredos, o par que usa com o par devolvido pelo contexto MERCUSYS correcto. Se o par tiver sido copiado do cliente `Lyw0/a`/CloudAccessApi, está a usar a origem errada.
- O contexto inicial vazio criado pela factory não é uma sessão autenticada; a app própria terá de reproduzir a configuração de cliente/assinatura correspondente sem depender de um contexto TP-Link interno que não existe no nosso processo.
- Não se devem incluir AccessKey/SecretKey em logs, documentação, artefactos ou commits públicos. A comparação deve produzir apenas um resultado booleano e, se necessário, hashes não reversíveis calculados localmente.

**Estado:** a cadeia Retrofit → OkHttp → signer → fornecedor de chaves para AccountV2 está confirmada por análise estática. Continua por provar no dispositivo que o par/configuração reproduzidos na nossa app são aceites pelo endpoint MERCUSYS. Não foi efectuado login real nem pedido autenticado com credenciais do utilizador. A baseline funcional **MC210 Alert 0.6.0 permanece intocada**.

### 12.40 Comparação local do par estático 0.11.0 com os perfis MERCUSYS

Foi feita uma comparação local, sem imprimir os valores, entre as constantes `ACCESS_KEY`/`SECRET_KEY` de `TPLinkCloudTransport.java` e os pares configurados no método `k0.j()` do APK oficial:

- As duas constantes da nossa implementação coincidem exactamente com o par do ramo de produção MERCUSYS definido em `k0.j()`.
- Não coincidem com o par alternativo configurado no ramo beta/teste.
- Também não coincidem com nenhum dos pares devolvidos por `Lyw0/a.d()`/`Lyw0/a.e()`, pertencentes ao factory `Lqz0/fh` que cria `CloudAccessApi`.
- A comparação foi feita sem colocar os valores em output, documentação ou logs.

**Selecção de ambiente observada no APK:**

- `k0.j()` consulta `se1/a.a()`.
- Quando o resultado é verdadeiro, configura o gateway NBU de produção e o par de produção que coincide com a nossa implementação.
- Quando é falso, configura o gateway beta `n-aps1-beta-wap-gw.i.mercusyscloud.com` e outro par de assinatura.
- A flag é lida da preferência `MERCUSYS_TEST_ENVIRONMENT`, com valor por omissão vazio. O método `se1/a$a.c()` que transforma essa preferência no booleano ainda não foi incluído no corpo integral recuperado nesta auditoria; por isso, não assumir sem essa leitura que vazio significa produção, embora seja a interpretação provável do desenho do código.

**Conclusão revista:** a hipótese de que a 0.11.0 tenha copiado por engano o par de `Lyw0/a` fica afastada. O par estático actual corresponde ao perfil MERCUSYS de produção encontrado em `k0.j()`. A configuração beta é distinta e não deve ser seleccionada para a conta normal sem evidência de que a app oficial esteja em ambiente de teste.

**Ainda necessário antes de aceitar o login:** (i) recuperar `se1/a$a.c()` e confirmar a semântica da flag; (ii) confirmar que a configuração de URL/region e os parâmetros de cliente da nossa app reproduzem a cadeia oficial; (iii) confirmar que o endpoint inicial `getAccountStatusAndUrl` e o redireccionamento `appServerUrlV2` funcionam com este perfil; (iv) fazer um teste real com credenciais introduzidas localmente pelo utilizador, sem as persistir em GitHub/artefactos/logs. A comparação de chaves é evidência estática, não prova de autenticação bem-sucedida.

### 12.41 Revisão de fidelidade do transporte AccountV2 na implementação 0.11.0

A comparação do código actual `TPLinkCloudTransport.java`/`TPLinkCloudAuth.java` com os métodos Smali recuperados revelou que a assinatura HMAC e o par de produção estão alinhados, mas **os parâmetros de terminal e parte dos metadados ainda não reproduzem comprovadamente o cliente oficial**. Não se deve tratar a 0.11.0 como pronta para login real.

**Confirmado por comparação estática:**
- O método oficial `TCAccountRepository.F0(...)` constrói `LoginV2Params` e chama `Utils.x.j()` para `terminalName` e `Utils.x.i()` para `terminalMeta`.
- O código de `TPLinkCloudTransport.terminalName()` reproduz a regra geral de concatenar `Build.MANUFACTURER` e `Build.MODEL`, mas usa comparação de prefixo sem distinção entre maiúsculas/minúsculas. O método oficial `Utils.x.j()` usa a comparação case-sensitive. No Pixel 10 Pro, isto provavelmente não altera o resultado, mas a implementação deve copiar a regra exacta.
- O código actual escreve literalmente `terminalMeta = "1"` no corpo de login e também acrescenta `termMeta=1` à query string. Isto não está validado: o cliente oficial obtém o valor através de `Utils.x.i()`. O corpo integral de `Utils.x.i()` ainda não foi recuperado.
- O código actual acrescenta `brand=MERCUSYS`. O interceptor oficial `Lpt/q` obtém o brand do fornecedor `Lpt/u$a.d()` e só usa `TPLINK` como fallback quando o fornecedor devolve null. Ainda não está provado que o fornecedor usado pelo contexto MERCUSYS devolva exactamente `MERCUSYS`.
- Os restantes parâmetros de query são injectados pelo interceptor oficial a partir do provider (`appName`, `appVer`, `netType`, `termID`, `ospf`, `locale`, `model`, `termName`, `termMeta`, e token quando aplicável). A nossa implementação reconstrói-os manualmente; a correspondência campo a campo do provider ainda não está fechada.
- O método oficial `Utils.x.j()` usa `Build.MANUFACTURER` e `Build.MODEL`; não obtém o nome do terminal de uma preferência do utilizador.

**Pontos já coerentes:**
- A consulta `getAccountStatusAndUrl` recebe username, appType e regionCode; o caminho `W()` observado chama `X(username, appType, null)`, pelo que a ausência de regionCode explícito no nosso JSON não é, por si só, uma divergência.
- O signer oficial calcula o MD5 do corpo (ou de `{}` quando o corpo não tem conteúdo), usa `HttpUrl.encodedPath()`, nonce UUID e timestamp `9999999999`, e compõe o texto HMAC com as quatro linhas MD5/timestamp/nonce/path. A construção actual de `TPLinkCloudTransport` segue essa estrutura para os pedidos JSON analisados.
- A comparação sem exposição dos valores confirmou que o par de assinatura em código é o par de produção MERCUSYS de `k0.j()`, e não o par beta nem o par do cliente `CloudAccessApi`.

**Acção técnica tomada:** o workflow `.github/workflows/mc210-mercusys-login-callgraph-audit.yml` foi expandido para incluir todas as rotinas de `com.tplink.libtpnetwork.Utils.x`, o provider `Lpt/u$a`, o adaptador `Lot/a`, o interceptor de query `Lpt/q`, o contexto `lt/a` e o selector `k0`. O commit é `a2f2420c0767a5a62f606f0822a75500d0840c4b`.

**Limitação operacional:** não foi criada uma execução GitHub Actions para esse commit; a consulta de runs por SHA devolveu uma lista vazia. O workflow suporta `workflow_dispatch`, mas não existe uma acção de dispatch disponível nesta integração. É necessária uma execução manual do workflow no separador Actions, ou um mecanismo de dispatch autorizado, para obter o novo artefacto. Não vou inferir o conteúdo de `Utils.x.i()` nem alterar o valor `terminalMeta` por tentativa.

**Decisão:** suspender qualquer teste de login real com a implementação actual até fechar `Utils.x.i()`, o valor efectivo de brand e os restantes valores do provider. Isto evita confundir uma rejeição causada por parâmetros incompletos com um erro no signer ou nas credenciais. A baseline funcional **MC210 Alert 0.6.0 permanece intocada**.


### 12.42 Fecho da auditoria do provider AccountV2 e correcção das conclusões 12.41

A auditoria expandida foi executada na branch de autenticação e terminou com sucesso:

- Run **50188038333**, workflow \`MC210 MERCUSYS login call-graph audit\`, conclusão \`success\`.
- Commit analisado: \`a2f2420c0767a5a62f606f0822a75500d0840c4b\`.
- Artefacto: \`17181919355\`, nome \`mc210-mercusys-login-callgraph-audit\`, 171 273 490 bytes.
- SHA-256 do ZIP verificado localmente: \`01909e33f4926c9c5fe78e4c9922b35df8874b2215fe91292abe57913dc91c95\`, igual ao digest publicado pelo GitHub.
- O ZIP passou \`unzip -t\`; contém relatório Smali de 797 711 094 bytes, índice de strings e JSON de métodos seleccionados.
- A execução verificou e extraiu o APKM real através de Git LFS; todos os passos do job, incluindo validação do APKM, extração dos DEX e análise, terminaram com sucesso.

**Resultados definitivos que corrigem a secção 12.41:**

1. \`com.tplink.libtpnetwork.Utils.x.i()\` contém apenas \`const-string "1"\` seguido de \`return-object\`. Portanto, o \`terminalMeta\` oficial é exactamente **"1"**. O valor que a implementação 0.11.0 já enviava estava correcto; a dúvida anterior fica resolvida por leitura do corpo do método, não por inferência.
2. \`Utils.x.j()\` lê \`Build.MANUFACTURER\` e \`Build.MODEL\`. Se o modelo começar pelo fabricante, devolve apenas o modelo; caso contrário, devolve fabricante + espaço + modelo. A comparação de prefixo é **case-sensitive**. A implementação própria deve copiar esta regra exacta.
3. O contexto MERCUSYS \`k0.u(Context)\` configura explicitamente:
   - appType: \`Mercusys_Halo_Android\`;
   - appVersion: valor devolvido por \`u0.w(Context)\`;
   - terminal ID/query \`termID\`: \`Context.getPackageName()\`;
   - netType: \`wifi\`;
   - brand: \`MERCUSYS\`;
   - terminalMeta: \`Utils.x.i()\`, isto é, \`"1"\`;
   - terminalName: \`Utils.x.j()\`;
   - model: \`Build.MODEL\`;
   - \`ospf\`: \`"Android " + Build.VERSION.RELEASE\`.
4. O interceptor \`Lpt/q\` injecta estes metadados na query string, quando o pedido não desactiva \`query-params-required\`. O token é acrescentado apenas quando aplicável. O brand é obtido do provider; \`TPLINK\` é somente o fallback quando o provider devolve null. No provider MERCUSYS analisado, o valor é explicitamente \`MERCUSYS\`.
5. O locale vem do provider; quando é null, \`Lpt/q\` usa \`Locale.getDefault().toString()\`.
6. A cadeia \`Lot/a\` → \`Lpt/u$a\` confirma a correspondência entre os campos do contexto \`lt/a\` e os nomes dos parâmetros usados por \`Lpt/q\`. Assim, não se deve confundir \`netType=wifi\` com \`termID\`: o \`termID\` vem do package name.

**Selecção do ambiente — também esclarecida:**

- \`k0.j()\` chama \`se1/a.a()\` para escolher o gateway e as chaves.
- \`se1/a.a()\` chama \`se1/a$a.c()\`; o corpo de \`c()\` devolve directamente o booleano \`true\`.
- Portanto, no APKM MERCUSYS 2.4.931 analisado, o caminho efectivo de \`k0.j()\` selecciona o gateway/perfil de **produção**. O caminho beta existe no método, mas não é escolhido por esta função na build analisada.
- Existe também um accessor \`se1/a$a.a()\` que lê a preferência \`MERCUSYS_TEST_ENVIRONMENT\`, mas essa leitura não é a função booleana chamada por \`k0.j()\`. Não usar a preferência como prova de que a selecção efectiva de ambiente é configurável nesta build.
- Os valores das chaves não são reproduzidos aqui. A comparação local anterior continua válida: o par estático de 0.11.0 coincide com o perfil de produção, não com o beta nem com o cliente \`CloudAccessApi\`.

**Estado revisto da implementação 0.11.0:**

- As duas dúvidas mais relevantes da secção 12.41 ficam resolvidas: \`terminalMeta="1"\` e \`brand="MERCUSYS"\` estão correctos para o provider MERCUSYS desta build.
- A divergência conhecida que permanece no método \`terminalName()\` é a comparação case-insensitive da implementação própria, que deve passar a case-sensitive e seguir a regra exacta de \`Utils.x.j()\`.
- A query string deve reproduzir o mapeamento completo acima, incluindo \`appName=Mercusys_Halo_Android\`, \`appVer\` vindo do equivalente de \`u0.w(Context)\`, \`netType=wifi\`, \`termID\` igual ao package name, \`ospf\`, brand, locale, model, termName e termMeta. Não substituir \`termID\` por um UUID de terminal.
- Antes de alterar o código, falta comparar a implementação actual campo a campo com este mapeamento e verificar a construção do corpo \`LoginV2Params\`, os headers e a URL inicial. A localização do código Java/Kotlin no repositório também deve ser confirmada; não assumir caminhos de ficheiro que não existam.
- A autenticação ainda não foi testada com credenciais reais nem aceite pelo endpoint. Esta auditoria estática não prova login, entitlement CloudVideo ou download de gravações.
- A baseline funcional **MC210 Alert 0.6.0 permanece intocada**.

**Próximas acções:**
1. Localizar no repositório os ficheiros reais da implementação 0.11.0 e fazer diff campo a campo com os valores acima.
2. Corrigir apenas as divergências confirmadas, mantendo a autenticação isolada da baseline 0.6.0.
3. Fazer build e testes unitários de canonicalização/query/signature sem credenciais.
4. Só depois preparar teste de login real, com credenciais introduzidas localmente e sem as registar em logs, artefactos ou commits.
5. Retomar em paralelo a correlação FCM → actividade/UUID e a verificação de elegibilidade CloudVideo da MC210.


### 12.43 Correcções AccountV2 aplicadas e build 0.11.0 validado

Com base na secção 12.42, foram corrigidos os dois ficheiros da implementação autónoma:

- \`mc210-alert-poc/app/src/main/java/org/mc210alert/poc/TPLinkCloudTransport.java\`
- \`mc210-alert-poc/app/src/main/java/org/mc210alert/poc/TPLinkCloudAuth.java\`

**Alterações aplicadas:**

1. Separação explícita entre \`termID\` e \`terminalUUID\`:
   - \`termID\` da query passa a ser o package name oficial \`com.mercusys.halo\`.
   - \`terminalUUID\` mantém-se no corpo de \`LoginV2Params\`; deixa de ser reutilizado incorrectamente como \`termID\`.
2. Geração do \`terminalUUID\` alinhada com o helper oficial:
   - reutiliza o valor persistido quando tem o formato MD5 hexadecimal maiúsculo de 32 caracteres;
   - caso contrário, calcula MD5 sobre a sequência iniciada por \`35\`, seguida dos comprimentos módulo 10 dos campos \`Build\` usados pelo APK e do Android ID;
   - guarda o resultado para reutilização;
   - mantém UUID aleatório apenas como fallback se o cálculo MD5 falhar.
3. \`terminalName()\` passou a usar comparação \`startsWith\` case-sensitive, sem normalização de maiúsculas/minúsculas nem \`trim()\`, reproduzindo \`Utils.x.j()\`.
4. Removido o campo adicional \`supportBindAccount\` do corpo de login: não é definido pelo percurso oficial \`TCAccountRepository.F0()\` analisado.
5. Mantidos os valores já confirmados pelo APKM: \`terminalMeta="1"\`, \`brand="MERCUSYS"\`, \`netType="wifi"\`, \`appName=Mercusys_Halo_Android\`, \`appVer=2.4.931\` e \`ospf="Android " + Build.VERSION.RELEASE\`.
6. As chamadas de consulta do estado da conta, login, repetição no servidor regional e validação de sessão passam a enviar o \`termID\` oficial.

**Commits de código:**
- \`e85314b19091a75b8b65fc3fd90604ebe4e77833\` — primeira alteração do transporte.
- \`0520bdef1932fce85113bad3dbba153e1514eb5d\` — primeira alteração do fluxo de autenticação.
- \`6cab7ebfb268e3dc0fabd0d7aa8f7e4ae1227127\` — correcção do encaminhamento de \`termId\`.
- \`bb41fdc2877ef21e396fa74d2ae6dbce2333da69\` — imports necessários; commit final incluído no build validado.

**Build final:**
- Run **50249256517**, workflow \`Build MC210 Alert APKs\`, branch \`feature/mercusys-native-cloud-auth-0.11.0\`, commit \`bb41fdc2877ef21e396fa74d2ae6dbce2333da69\`.
- Conclusão global: **success**.
- \`Build debug APK\`: success.
- \`Prepare release signing key\`: success.
- \`Build signed release APK\`: success.
- \`Upload signed release APK\`: success.
- Artefacto debug: \`17205506561\`, digest SHA-256 \`027500faa550cd5ac5c49de8ceaeed6b7c6c5dc1200fe105173631867f2ae9a4\`.
- Artefacto release assinado: \`17205461703\`, digest SHA-256 \`64c866090748bacedbd17c4cb4cc6e64adc2c3acc84f587ede840519b6ed7e39\`.
- O ZIP do release foi descarregado, o SHA-256 coincidiu com o digest do GitHub e passou \`unzip -t\`. O APK extraído também passou a verificação de integridade ZIP; SHA-256 do APK: \`9b0af6c90cb4734a7ce4def86e97a11a9c9efd59f0ba0937bbaeea30471bccc3\`.

**Limites de validação:** o build confirma compilação e empacotamento, não aceitação da autenticação pela cloud. Não foi efectuado login real, não foram usadas credenciais do utilizador e não foi feito teste no Pixel 10 Pro. A implementação ainda deve ser revista quanto à equivalência integral do corpo, headers, locale e resposta/redirect antes do teste autenticado. Não considerar o download CloudVideo implementado.

A baseline funcional **MC210 Alert 0.6.0 permanece intocada**; as alterações estão isoladas na branch de investigação 0.11.0.


### 12.44 Primeiro teste real no Pixel 10 Pro — autenticação e sessão aprovadas

Em 18-12-2026, o utilizador executou a versão 0.11.0 no Pixel 10 Pro e reportou a seguinte sequência:

1. Introduziu credenciais MERCUSYS incorrectas e accionou **AUTENTICAR CONTA MERCUSYS**: autenticação falhou.
2. Introduziu as credenciais correctas e repetiu a acção: autenticação foi bem-sucedida.
3. Accionou **VALIDAR SESSÃO CIFRADA**: resultado literal apresentado pela app:
   \`SESSÃO VÁLIDA. A cloud aceitou o token cifrado guardado.\`

**Conclusão validada:** a cloud distingue credenciais inválidas de credenciais correctas; aceita o login com a conta real; e aceita posteriormente o token recuperado da sessão cifrada persistida. Fica demonstrado o ciclo real de login → persistência cifrada local → recuperação → pedido autenticado subsequente. Não foram partilhadas credenciais nem tokens com o assistente ou colocadas em logs/artefactos.

**Limites:** este teste não prova que o endpoint de catálogo de dispositivos funciona, que a MC210 aparece na lista, que existe entitlement CloudVideo, que o evento FCM se correlaciona com um UUID cloud, nem que é possível descarregar clips.

### 12.45 Próxima etapa — descoberta de câmaras no catálogo cloud

Foi adicionada à branch uma acção de diagnóstico isolada, **Consultar câmaras MERCUSYS na cloud**, que reutiliza a sessão cifrada guardada e chama o endpoint oficial identificado na auditoria estática:

- \`POST /api/v2/common/getDeviceListByPage\`
- base URL: servidor da conta resolvido no login; a regra oficial \`lt/b.l()\` escolhe \`appServerUrlV2\` quando disponível, caso contrário \`appServerUrl\`.
- corpo: \`index=0\`, \`limit=20\`, \`deviceTypeList=["MER_CAMERA"]\`.
- assinatura AccountV2 e token de sessão no pedido autenticado.
- apresentação apenas de nome, modelo e tipo; não apresenta identificadores internos do dispositivo.

Ficheiros alterados:
- \`TPLinkCloudAuth.java\`: método \`listMercusysCameras()\`.
- \`MainActivity.java\`: botão e apresentação do resultado do catálogo.

Commits:
- \`ffc4fbe822931ee21f52a338560f59152a37c0a2\` — chamada autenticada ao catálogo.
- \`17d0be5987e552afeeb05bff6c93f47a4123911c\` — interface de teste.

Builds Actions disparados:
- Run \`50261635103\` para o commit intermédio \`ffc4fbe...\`.
- Run \`50261639725\` para o commit final \`17d0be5...\`.
- Estado dos builds deve ser actualizado após conclusão; ainda não considerar esta versão compilada/instalável até validar o run do commit final.

**Teste seguinte no Pixel:** abrir a versão construída, usar **Consultar câmaras MERCUSYS na cloud** e reportar o texto apresentado. O resultado permitirá confirmar se a MC210 está registada no catálogo REST AccountV2, sem confundir esta descoberta com o serviço CloudVideo.


### 12.46 Build final da consulta do catálogo — correcção e validação

A primeira compilação do commit \`17d0be5987e552afeeb05bff6c93f47a4123911c\` falhou por duas sequências literais \`\\n\` introduzidas no código Java ao activar/desactivar o botão do catálogo. O log do run \`50261639725\` identificou exactamente os dois pontos em \`MainActivity.java\`; não era um erro de API nem da implementação da consulta.

A correcção substituiu as sequências literais por quebras de linha reais:

- Commit correctivo: \`946a6c54cc65af5d15e26afc68464a93c1fecb5d\`.
- Run final: **50261800516**, branch \`feature/mercusys-native-cloud-auth-0.11.0\`.
- Commit compilado: \`946a6c54cc65af5d15e26afc68464a93c1fecb5d\`.
- Conclusão global: **success**.
- \`Build debug APK\`: success.
- \`Build signed release APK\`: success.
- Upload de ambos os artefactos: success.

Artefactos:
- Debug \`17211156178\`, digest ZIP SHA-256 \`d95240ebdf2b0d48ac5aa98f42c0f18738bc83922e4548ab1673f09adf1317b4\`; APK SHA-256 \`00f508f85a6dd941d1e0a3c1b5d859ce8f53669a136de7c1c1e0b4af57125f77\`.
- Release assinado \`17210852052\`, digest ZIP SHA-256 \`2243595aef862dd5f2223412ca4c909e9823ef59b49878e1fb58687a48184020\`; APK SHA-256 \`d1f563397173a31dbb0fa831b0a7f1d873ada091b337c5ae2610a42c655f7783\`.

O ZIP do artefacto release foi descarregado, o SHA-256 coincidiu com o digest publicado pelo GitHub, \`unzip -t\` passou e o APK extraído também passou a verificação de integridade ZIP. O build assinado está pronto para instalação no Pixel. A validação criptográfica externa da assinatura APK não foi executada localmente nesta sessão; o workflow completou com sucesso o passo \`Build signed release APK\`.

O teste de catálogo ainda não foi executado no dispositivo. O sucesso do build não demonstra resposta positiva do endpoint nem presença da MC210.


### 12.47 Diagnóstico do catálogo após resultado vazio no Pixel — alteração de instrumentação

O utilizador executou a build anterior e reportou literalmente: **«CONSULTA DO CATÁLOGO CONCLUÍDA — Câmaras MERCUSYS devolvidas: 0»**.

Este resultado prova que a chamada autenticada não falhou ao nível apresentado pela interface, mas não permite concluir que a conta não tenha dispositivos: a build anterior enviava exclusivamente `deviceTypeList=["MER_CAMERA"]` e só mostrava o comprimento de `deviceList`/ `list`. Não apresentava `totalNum`, `currentIndex`, outros campos do resultado nem uma consulta sem filtro.

**Alteração agora preparada na branch `feature/mercusys-native-cloud-auth-0.11.0`:**
- `TPLinkCloudAuth.java`: substituído o teste único por duas sondagens independentes ao mesmo endpoint oficial `POST /api/v2/common/getDeviceListByPage`:
  1. sem `deviceTypeList`, `index=0`, `limit=50`;
  2. com a família de tipos de câmara MERCUSYS observada estaticamente: `MER_CAMERA`, `MER_DOORBELL`, `MER_CHIME`.
- Cada sondagem regista separadamente aceitação/rejeição e o objecto `result`, sem interromper a segunda se a primeira falhar.
- `MainActivity.java`: apresenta o resultado estruturado completo das duas sondagens, em vez de contar apenas um array. A sanitização recursiva omite tokens, palavras-passe, assinaturas, IDs de dispositivo, MAC e UUID de terminal.
- O botão passa a identificar explicitamente as duas consultas.
- Não se alteram o login, a sessão cifrada, o listener de notificações nem a baseline 0.6.0.

**Hipótese e limites:** a sondagem sem filtro verifica se o filtro anterior ocultava dispositivos; a segunda verifica a família de tipos encontrada na enumeração estática. A presença de `MER_CHIME` é condicional na enumeração analisada, pelo que a resposta da cloud determinará se esta combinação é aceite. Ainda não é uma reprodução integral do método oficial `pd1/a.a()` nem prova de que a lista de tipos enviada pelo repositório oficial seja exactamente esta.

**Próximo passo:** compilar esta instrumentação, validar o artefacto e pedir ao utilizador uma única execução no Pixel. Só a resposta detalhada permitirá decidir se a ausência decorre do filtro, da forma do DTO ou de o endpoint não listar esta câmara.


## 12.48 — catálogo REST: MC210 encontrada e divergência de enum (2026-12-18)
### Resultado real no Pixel 10 Pro
O utilizador executou o diagnóstico da build 0.11.0 com a sessão cifrada já guardada e enviou o resultado integral:
- Probe sem filtro: aceite pela cloud; `totalNum=1`; `deviceList` contém a câmara `MC210 1.0`, modelo `MC210`, alias `Hall`, tipo devolvido `MER.IPCAMERA`, região `eu-west-1`, servidor regional V2 `n-euw1-wap-gw.i.mercusyscloud.com`, estado `0`.
- Probe com `deviceTypeList=[MER_CAMERA, MER_DOORBELL, MER_CHIME]`: aceite pela cloud, mas `totalNum=0` e lista vazia.
- O identificador interno do dispositivo foi ocultado no ecrã; não foi necessário nem pedido ao utilizador que o partilhasse.
### Conclusão
- A autenticação e a reutilização da sessão cifrada estão confirmadas em execução real.
- A consulta REST `/api/v2/common/getDeviceListByPage` encontra a MC210 da conta quando não se envia filtro.
- O tipo REST efectivamente devolvido para esta MC210 é `MER.IPCAMERA`, não `MER_CAMERA`.
- A lista enum `MER_CAMERA/MER_DOORBELL/MER_CHIME` encontrada na análise estática não é equivalente ao campo `deviceType` devolvido pelo endpoint REST. Não assumir que os nomes da enum SDK são os valores aceites por `deviceTypeList`.
- `status=0` foi observado, mas não se atribui significado sem localizar a enum/semântica oficial desse campo.
- Isto prova descoberta do dispositivo, não entitlement CloudVideo, existência de clips, correlação da notificação FCM com UUID de actividade, nem transferência de vídeo.
### Alteração seguinte
Foram acrescentadas três sondagens independentes ao diagnóstico:
1. sem filtro;
2. família SDK anterior `MER_CAMERA/MER_DOORBELL/MER_CHIME`;
3. tipo REST observado `MER.IPCAMERA`.
A terceira sondagem permitirá verificar se o filtro pelo valor efectivamente devolvido recupera a MC210. A alteração não toca na baseline 0.6.0, na autenticação nem no tratamento das notificações.
- Commit Auth: `0a8f1dc5dd2c0dfd6ec2411b01380585e44c86b7`.
- Commit UI: `301bdb8e34591d50c7c37c754044b7a847296363`.
- Build/teste no Pixel ainda pendente nesta revisão.


## 12.49 — diagnóstico de três sondagens e build de validação (2026-12-18)

Com base no resultado real do Pixel 10 Pro documentado na secção 12.48, foi acrescentada uma terceira sondagem ao catálogo REST:
- A: sem filtro;
- B: família SDK `MER_CAMERA/MER_DOORBELL/MER_CHIME`;
- C: filtro pelo tipo REST concreto devolvido pela cloud para a MC210, `MER.IPCAMERA`.

Alterações:
- `TPLinkCloudAuth.java`: executa as três sondagens de forma independente, preservando a resposta/erro individual de cada uma.
- `MainActivity.java`: identifica as três consultas e apresenta o JSON diagnóstico sanitizado; identificadores de dispositivo e dados de autenticação continuam ocultos.
- Não foram alterados o login, o armazenamento cifrado da sessão, o listener de notificações nem a baseline 0.6.0.

Commits:
- Auth: `0a8f1dc5dd2c0dfd6ec2411b01380585e44c86b7`.
- UI: `301bdb8e34591d50c7c37c754044b7a847296363`.

Build GitHub Actions:
- Run: `50269884286` — `success`.
- Commit compilado: `301bdb8e34591d50c7c37c754044b7a847296363`.
- Artefacto Release assinado: ID `17215320034`, ZIP SHA-256 `f51aeaa78ff77e832ca2b39bd098ca5a3aee1b28573390a7af4abba2416c3be5`.
- ZIP descarregado e verificado com `unzip -t`; APK extraído e verificado igualmente com `unzip -t`.
- SHA-256 do APK: `0d0951d5213fb85c5074eed27336d2e0c2a42ff63f559bb8c0a2b23a77a645fe`.

**Estado:** build concluída e artefacto íntegro. A terceira sondagem ainda não foi executada no Pixel. O seu resultado dirá se `deviceTypeList=["MER.IPCAMERA"]` devolve a MC210, ou se o endpoint ignora/transforma esse filtro. Não confundir sucesso de compilação com sucesso da consulta.


## 12.50 — resultado real das três sondagens do catálogo (2026-12-18)

O utilizador executou a build de três sondagens no Pixel 10 Pro e forneceu a saída integral.

Resultados observados:
- **Sem filtro:** pedido aceite; `totalNum=1`; `deviceList` contém a MC210 1.0, modelo `MC210`, alias `Hall`, tipo `MER.IPCAMERA`, região `eu-west-1`.
- **Família SDK:** pedido aceite; `totalNum=0`; lista vazia para `MER_CAMERA/MER_DOORBELL/MER_CHIME`.
- **Tipo REST concreto:** pedido aceite; `totalNum=1`; a mesma MC210 é devolvida quando `deviceTypeList=["MER.IPCAMERA"]`.

Conclusões confirmadas em execução real:
1. A sessão MERCUSYS autenticada e persistida é aceite no pedido de catálogo.
2. A conta tem uma MC210 visível no catálogo REST.
3. O valor correcto para filtrar esta câmara neste endpoint é `MER.IPCAMERA`; os nomes da família SDK anterior não são intercambiáveis com este valor REST.
4. As sondagens sem filtro e com `MER.IPCAMERA` devolvem o mesmo dispositivo.

Os valores de MAC, OEM ID, identificadores internos e outros campos de identificação presentes na captura não são reproduzidos nesta documentação. Em futuras partilhas, ocultar também MAC e OEM ID, para além do deviceId e dos dados de autenticação.

Limites: isto não demonstra ainda entitlement CloudVideo, existência de gravações acessíveis, associação entre payload FCM e UUID de actividade, nem download de bytes HLS.

Próximo passo técnico: antes de adicionar endpoints de vídeo à app, fechar por análise estática os DTOs e parâmetros exactos dos métodos oficiais `getCloudVideoDevices`, `getAllHasCloudProductDevices`, `getVideoDateListNew`, `getActivityCenterListV2` e `getCloudListByDateStringV2`, bem como os critérios de elegibilidade/entitlement. Depois implementar uma sondagem de diagnóstico read-only, sem expor IDs ou tokens, para determinar se a MC210 tem serviço de vídeo cloud e se há datas/actividades listáveis. Não iniciar download até existir uma actividade real e uma referência HLS obtida da API oficial.


## 12.51 — análise da camada CloudVideo após confirmação da MC210 no catálogo (2026-12-18)

Foi reaberto e inspeccionado o artefacto estático mais recente da auditoria do APKM oficial MERCUSYS 2.4.931 (run `50178563852`, artefacto `17174990359`). ZIP íntegro; relatório Smali e índice JSON extraídos localmente.

### Contratos e fluxo oficial confirmados
- `CloudVideoRepository` obtém a instância `CloudVideoApiV2` do contentor de serviços `h90/a.u()`, através de `Lf90/a.j(CloudVideoApiV2.class)`. Não é o cliente `AccountV2Api` usado no login/catalogue REST.
- `CloudVideoRepository.p1(ListActivitiesParams)` primeiro chama `AppUrlRepository.z()` e só depois executa o pedido através de callback; não deve ser substituído por um POST inventado ao gateway de conta.
- `CloudVideoRepository.Q2(accountUrl)` chama `CloudVideoApiV2.getCloudVideoDevices(accountUrl)`, trata a resposta `CloudVideoDevicesResultV2` e extrai `deviceList`.
- Existe também overload `getCloudVideoDevices(String, String)`, invocado por `CloudVideoRepository.V2(String,String)`; a semântica do segundo argumento ainda precisa de ser confirmada antes de o usar.
- `CloudVideoRepository.U2(Long, Long, String, String, DevicesFilter, String)` constrói `ListTimestampsRequest(start, end, ... , DevicesFilter)` e chama `getVideoDateListNew` em `/v1/activities/listTimestamps`.
- Endpoints declarados na interface:
  - `GET/declaração Retrofit` de `getCloudVideoDevices`: `/v2/videos/devices` (duas assinaturas; parâmetros exactos ainda a fechar).
  - `getAllHasCloudProductDevices`: `/v2/device/packages/byAccount`.
  - `getActivityCenterListV2`: `/v2/activities/listActivities`.
  - `getCloudListByDateStringV2`: `/v2/activities/listActivitiesByDate`.
  - `getVideoDateListNew`: `/v1/activities/listTimestamps`.
  - `getCloudVideoByUUID`: `/v2/videos/id`.
- `ListActivitiesParams` tem `startTime`, `endTime`, `filter`, `from`, `pageSize`, `timestampOrder`. O fluxo de paginação conhecido usa `from="0-0"` e página de 20.

### Elegibilidade — lógica oficial observada
- `CloudVideoRepository.q2(product)` considera elegível se `g1(product)` OU `f1(product)`.
- `g1`: exige `orderId` não nulo e `status="active"`.
- `f1`: reconhece `subscriptionCloudType` igual a `kasacare-v2` ou `kasacare-v3`; rejeita `status="canceled"`; no caminho restante exige `trial.status="active"`.
- Existe ainda `h1`, que verifica `orderId`, `status="active"` e `productCategory="PREMIUM"`; não é o predicado chamado por `q2` nesta cadeia.
- Estes predicados não provam, isoladamente, que uma câmara MERCUSYS sem subscrição tenha acesso a clips. É necessário obter a resposta real da cloud e aplicar a semântica ao produto da MC210.

### Decisão de implementação
Não foi ainda acrescentado código de chamada CloudVideo à app. O transporte de conta já validado assina pedidos AccountV2, mas não está provado que replique a configuração Retrofit/interceptors do cliente CloudVideo. Também faltam os nomes/tipos exactos dos parâmetros Retrofit de `getCloudVideoDevices` e `getAllHasCloudProductDevices`, e a semântica completa de `AppUrlRepository.z()`.

Para aprofundar esta cadeia, foi alargado o workflow `.github/workflows/mc210-camera-recording-download-audit.yml` para incluir `AppUrlRepository`, o contentor `h90/a`, o provider `Lf90/a`, o service locator `Lmt/b` e `TrialResult`.
- Commit da alteração: `12efdcb475d7373a62c63c9fb61c2cd677a9da4a`.
- A alteração não originou automaticamente um run observável; o workflow deve ser iniciado manualmente em Actions > MC210 camera recording and remote-download audit > Run workflow.

**Próximo passo:** executar esta auditoria expandida, fechar parâmetros HTTP/annotations, base URL e autenticação do cliente CloudVideo. Só depois criar no Android uma acção de diagnóstico read-only que consulte dispositivos CloudVideo/produtos/datas, apresente contagens e estados sanitizados e não faça qualquer operação de compra, activação de trial, alteração ou eliminação.


## 12.52 — leitura do artefacto CloudVideo e auditoria aprofundada do cliente (2026-12-18)

### Artefacto 17215283422 / run 50271954589
- Run terminou com sucesso; job `audit` concluído.
- Artefacto ZIP: 8 561 087 bytes; SHA-256 `458e9786883a9b21821c9636a003315e9e6f04cc1d1ef8f1047454bfa9f4de9e` (coincide com digest GitHub).
- ZIP válido; inclui relatório Smali 83 457 547 bytes, índice JSON 16 969 272 bytes e inventário nativo.

### Novas conclusões estáticas
- `CloudVideoRepository` herda de `lt/b` através de `h90/a`; o contexto `h90/a` é construído com `TCAccountBean`, `lt/a`, uma string de configuração e `IoTWebServiceIdParams`.
- `h90/a` cria `h90/b` com token da conta, parâmetros de serviço, configuração e provider; depois cria `f90/a` com a string de configuração e o `h90/b`.
- `h90/a.create(Class)` instancia repositórios por reflexão usando o próprio contexto; `h90/a.e()` fecha o cliente `f90/a` e o contexto base.
- A alteração do token de conta em `h90/a.p(TCAccountBean)` propaga o token ao `f90/a`.
- O cliente CloudVideo não é o cliente AccountV2 do login; há uma camada de contexto e cliente Retrofit dedicada.
- A interface `CloudVideoApiV2` confirma os endpoints e assinaturas Java seguintes:
  - `getCloudVideoDevices(String)` e overload `getCloudVideoDevices(String,String)` → `/v2/videos/devices`.
  - `getAllHasCloudProductDevices(String,String,int,int,String)` → `/v2/device/packages/byAccount`.
  - `getCloudVideoByUUID(String,String,String)` → `/v2/videos/id`.
  - `getRecentCloudVideo(String,String,int,String)` → `/v2/videos/recent`.
  - `getVideoDateListNew(String,ListTimestampsRequest)` → `/v1/activities/listTimestamps`.
  - `getActivityCenterListV2(String,ListActivitiesParams)` → `/v2/activities/listActivities`.
  - `getCloudListByDateStringV2(String,ListActivitiesParamsByDate)` → `/v2/activities/listActivitiesByDate`.
- O artefacto não permite ainda fechar o significado da string de configuração, o papel exacto de `IoTWebServiceIdParams`, nem todos os interceptors/autenticação e parâmetros anotados do Retrofit.

### Próxima auditoria automática
- Foi alargado o workflow para incluir todas as classes dos pacotes `h90/*`, `f90/*` e `mt/*`, de modo a extrair a construção Retrofit, interceptors e parâmetros do serviço.
- Commit: `fdf0b6a6275abf892da56848488667c19b7d1f0e`.
- Run automático: `50274239238`, em execução no momento desta actualização.
- A segunda execução do workflow expandido (`50272958594`) também terminou com sucesso, mas é redundante em relação ao artefacto principal.

**Estado:** não foi ainda introduzido transporte CloudVideo na app nem executado qualquer pedido de vídeo no Pixel. O próximo passo depende da leitura das classes `h90/b`, `f90/a` e `mt/*` no novo artefacto. Não assumir que o token AccountV2, por si só, autentica os endpoints CloudVideo.


## 12.53 — auditoria do transporte CloudVideo (2026-12-18)

### Run 50274239238 / artefacto 17216019040
- Execução concluída com sucesso.
- ZIP: 8 588 033 bytes; SHA-256 `baaed5047fc591e59fc2cfbf8944b91650855d16628a3b759e89c4d40856f455`; `unzip -t` sem erros.
- Relatório Smali: 83 590 813 bytes; índice JSON: 16 993 729 bytes.

### Construção do cliente oficial
- `CloudVideoRepository.<init>(h90/a)` obtém `CloudVideoApiV2` através de `h90/a.u()` → `f90/a.j(CloudVideoApiV2.class)`.
- `h90/a` herda o contexto base `lt/b`, recebe `TCAccountBean`, `lt/a`, uma string de servidor/configuração e `IoTWebServiceIdParams`; constrói `h90/b` com o token da conta e o provider, e cria `f90/a` com esse contexto.
- `f90/a` constrói o cliente Retrofit por `mt/b`, usando `h90/b.j()` como client OkHttp e a string de base URL recebida.
- `f90/a` cria interfaces Retrofit separadas, incluindo `CloudVideoApi` e `CloudVideoApiV2`.
- O cliente OkHttp de `Li90/s.create()` configura timeouts de 30 segundos, TLS com uma CA MERCUSYS embutida, hostname verifier e DNS próprios, certificate pinning para domínios TP-Link/MERCUSYS, interceptors `Li90/a` e `Li90/t`, e um network interceptor de logging. O conteúdo destes interceptors ainda requer leitura específica; não inferir que o token seja enviado num header simples.
- O provider `h90/b` disponibiliza token/contexto, appType, locale, user-agent e outros metadados; a sessão CloudVideo não é apenas um POST AccountV2 assinado.

### Chamadas oficiais e limites
- O repositório usa a instância `CloudVideoApiV2` criada por este contexto Retrofit.
- `getCloudVideoDevices(String)` é invocado por `CloudVideoRepository.Q2(String)`.
- `getAllHasCloudProductDevices(String,String,int,int,String)` é invocado por `N2`, com pageSize fixo 20 e página proveniente de `CloudVideoListParams`.
- `getVideoDateListNew(String,ListTimestampsRequest)` é invocado por `U2`; o request é construído com start/end, duas strings e `DevicesFilter`.
- `p1(ListActivitiesParams)` resolve primeiro `AppUrlRepository.z()`, e só depois executa a chamada a `getActivityCenterListV2`.
- `AppUrlRepository.z()` devolve URL em cache quando disponível; caso contrário chama `K()` para resolver o URL. O corpo de `K()` ainda precisa de ser analisado.
- As annotations Retrofit da interface V2 confirmam os paths anteriormente registados. A extracção actual ainda não descodifica integralmente arrays de parâmetros/anotações (Query/Body/GET/POST); foi corrigido o workflow para uma nova execução que expõe a estrutura interna desses valores.

### Auditorias automáticas em curso
- Commit `b44c7478d47b2f1a1a92ed9aebb0b6d01843d746`: descodificação mais detalhada das annotations Retrofit e inclusão das anotações HTTP relevantes; run `50275773671` em execução no momento desta actualização.
- Commit `0bb73e994ac63db87d595eaed7169df67017f621`: inclusão dos pacotes `Li90/*`, `Lww0/*` e `IoTWebServiceIdParams` para analisar interceptors, provider e parâmetros do serviço; execução automática ainda a aguardar registo na API Actions.

**Decisão:** ainda não implementar chamadas CloudVideo próprias. A CA embutida, hostname verifier, DNS, pins e interceptors são diferenças materiais face ao transporte AccountV2. A próxima implementação deve reproduzir o transporte CloudVideo com segurança ou, preferencialmente, reutilizar as bibliotecas oficiais no APK, sem enfraquecer validação TLS. Não executar métodos mutáveis como `enableTrial`, `cancelTrial`, `addDeviceToOrder` ou `deleteCloudVideos`.


## 12.54 — annotations Retrofit descodificadas e distinção entre CloudVideoApi e CloudVideoApiV2 (2026-12-18)

### Run 50281651163 / artefacto 17219073614
- Execução concluída com sucesso; job `audit` passou em todos os passos.
- Artefacto ZIP: 8 659 470 bytes; digest GitHub SHA-256 `3263ff1c66fb12d63f79f15ba3a5f1f6682f33350ba81ed2b5f202920199c05c`.
- ZIP extraído localmente; relatório Smali 81 MB, índice JSON 17 MB e inventário de bibliotecas nativas.
- Correcção do extrator: os valores DEX `EncodedArray` passam agora por descodificação recursiva (`get_values`, `get_value`, `get_value_type`) em vez de serem reduzidos a `repr`.
- A classe antiga `com.tplink.iot.cloud.api.CloudVideoApi` foi incluída no inventário de métodos abstractos/annotations, além de `com.tplink.libiotcloud.api.CloudVideoApiV2`.

### Contratos estáticos confirmados

**CloudVideoApi (interface antiga, pacote `com.tplink.iot.cloud.api`)**
- `getCloudVideoDevices(String, int, int)`: GET `/v2/videos/devices`; devolve `CloudVideoDevicesResult`.
- `getAllHasCloudProductDevices(String, String, int, int)`: GET `/v2/device/packages/byAccount`; devolve `DeviceOrderListResult<DeviceCloudProduct>`.
- `getCloudProduct(String, String, String)`: GET `/v2/device/packages`.
- `getCloudVideos(String, String, int, int, String, String, String, String)`: GET `/v1/videos`.
- `getHasVideoDateList(String, String, String, String)`: GET `/v1/videos/timestamps`.
- `getOrders(String, String, int, int)`: GET `/v1/orders/app`.
- `getCareServiceCountryList(String)`: GET `/v1/service/country`.
- `getCareServiceModelList(String)`: GET `/v1/service/model`.
- `getTapoCareUrlSecondary(String, String)`: GET `/v2/service/url/secondary`.
- `getSupportedDeviceIdList(String, DeviceTypeParams)`: POST `/v2/service/tapocare`.
- A interface inclui também operações mutáveis (por exemplo enable/cancel trial, delete vídeos e unbind); não as usar.

**CloudVideoApiV2 (pacote `com.tplink.libiotcloud.api`)**
- `getCloudVideoDevices(String)` e overload `getCloudVideoDevices(String, String)`: GET `/v2/videos/devices`.
- `getAllHasCloudProductDevices` não consta nesta interface V2; está na interface antiga.
- `getActivityCenterListV2(String, ListActivitiesParams)`: POST `/v2/activities/listActivities`, header `x-cipher-suite:2`.
- `getCloudListByDateStringV2(String, ListActivitiesParamsByDate)`: POST `/v2/activities/listActivitiesByDate`, header `x-cipher-suite:2`.
- `getVideoDateListNew(String, ListTimestampsRequest)`: POST `/v1/activities/listTimestamps`.
- `retrieveOneActivityV2(String, ActivitiesDeleteRequest.Activity)`: POST `/v2/activities/retrieveActivity`, header `x-cipher-suite:2`.
- `getCloudVideos(String, String, int, int, String, String, String, String, String)`: GET `/v2/videos/list`.
- `getCloudVideoByUUID(String, String, String)`: GET `/v2/videos/id`, header `x-cipher-suite:2`.
- `getRecentCloudVideo(String, String, int, String)`: GET `/v2/videos/recent`, header `x-cipher-suite:2`.
- `getCloudProduct(String, String, String)`: GET `/v2/device/packages`.
- `getDeviceListByOrderId(String, String)`: GET `/v2/device/packages/{orderId}`.
- `getProductList(String, String, String, String)`: GET `/v2/product/iap`.
- `getSubscriptions(String, String, int, int)`: GET `/v2/subscriptions`.
- A interface inclui ainda operações de escrita/eliminação/partilha/trial; não as usar na sondagem.

### Limitações ainda abertas
- As annotations de método revelam path, verbo e alguns headers, mas não incluem por si só os nomes dos parâmetros Retrofit (`@Query`, `@Body`, `@Path`). O extrator actual ainda não recolhe as parameter annotations.
- As assinaturas Java/Dalvik permitem saber tipos e ordem dos argumentos, mas não permitem inferir com segurança os nomes nem se cada string é query, path ou body.
- O método `AppUrlRepository.K()` obtém a URL por uma sequência RxJava/subject e delega parte do fluxo em lambdas auxiliares; é necessário seguir integralmente essas classes e o método de resolução final antes de fixar a base URL.
- Não houve qualquer chamada CloudVideo real no Pixel nem prova de entitlement ou vídeos acessíveis.

### Decisão / próximo passo
- A próxima auditoria deve recolher parameter annotations do DEX para os métodos das duas interfaces, seguir as lambdas `AppUrlRepository$a` e `AppUrlRepository$b`, e identificar como `IoTWebServiceIdParams` é preenchido.
- Depois, implementar apenas uma acção Android read-only que consulte catálogo CloudVideo/produtos/datas e apresente contagens e estados sanitizados. Preservar login validado e baseline funcional 0.6.0; não chamar trial, compra, cancelamento, eliminação ou alteração de dispositivos.


## 12.55 — parameter annotations Retrofit CloudVideo descodificadas (2026-12-18)

### Execução corrigida e artefacto
- Commit do workflow: `3353f5e3ee87b2e8dd2e17cac2ab0d9895488474` (`Fix CloudVideo parameter annotation method lookup`).
- Run `50285706336`: conclusão `success`; as etapas de inspecção e de descodificação das parameter annotations passaram.
- Artefacto `mc210-cloudvideo-decoded-parameter-refs`, ID `17219994643`, 3392 bytes; digest SHA-256 `4ed7e8b92873b2bbcaccdfb731dd93c59a87756c64fdab098db32354ebe5309b`.
- ZIP descarregado e validado: `testzip=None`; JSON contém 49 entradas, zero erros de descodificação.
- O percurso DEX `ParameterAnnotation → AnnotationSetRefList → AnnotationSet → AnnotationItem` está agora operacional.

### Semântica das anotações de parâmetros
A comparação das anotações e dos valores dos parâmetros permite identificar:
- `Lu32/s;`: parâmetro de caminho (`@Path`); o argumento inicial `url` preenche o placeholder `{url}` presente nos paths Retrofit.
- `Lu32/t;`: parâmetro de query (`@Query`).
- `Lu32/a;`: corpo do pedido (`@Body`).

### Contratos de parâmetros V2 recuperados
- `getCloudVideos(url, deviceId, page, pageSize, order, uuid, startTime, endTime, eventTypeFilters)`: `deviceId`, `page`, `pageSize`, `order`, `uuid`, `startTime`, `endTime` e `eventTypeFilters` são query parameters; path `/v2/videos/list`.
- `getCloudVideoByUUID(url, deviceId, uuid)`: `deviceId` e `uuid` são query parameters; path `/v2/videos/id`; header `x-cipher-suite:2`.
- `getRecentCloudVideo(url, deviceId, pageSize, order)`: os três últimos argumentos são query parameters; path `/v2/videos/recent`; header `x-cipher-suite:2`.
- `getCloudVideoDevices(url, deviceTypeFilters)`: overload com `deviceTypeFilters` como query parameter; path `/v2/videos/devices`. Existe também overload sem filtro.
- `getAllHasCloudProductDevices(url, accountId, page, pageSize, deviceTypeFilters)`: os quatro últimos argumentos são query parameters; path `/v2/device/packages/byAccount`.
- `getActivityCenterListV2(url, ListActivitiesParams)`: segundo argumento é `@Body); path `/v2/activities/listActivities`; header `x-cipher-suite:2`.
- `getCloudListByDateStringV2(url, ListActivitiesParamsByDate)`: segundo argumento é `@Body`; path `/v2/activities/listActivitiesByDate`; header `x-cipher-suite:2`.
- `getVideoDateListNew(url, ListTimestampsRequest)`: segundo argumento é `@Body`; path `/v1/activities/listTimestamps`.
- `retrieveOneActivityV2(url, Activity)`: segundo argumento é `@Body`; path `/v2/activities/retrieveActivity`; header `x-cipher-suite:2`.
- `getCloudProduct(url, deviceId, deviceType)`: `deviceId` e `deviceType` são query parameters; path `/v2/device/packages`.
- `getDeviceListByOrderId(url, orderId)`: segundo argumento é parâmetro de path; path `/v2/device/packages/{orderId}`.

### Correcção ao registo anterior
- A secção 12.54 dizia que `getAllHasCloudProductDevices` não constava da interface V2. A descodificação das parameter annotations confirma que existe também na interface `CloudVideoApiV2`, com cinco argumentos e `deviceTypeFilters` como query parameter. A conclusão anterior estava incorrecta e fica substituída por esta.

### Implicações e próximos passos
- Já temos os nomes e a classificação Path/Query/Body dos parâmetros principais; deixa de ser necessário inferi-los apenas pela ordem dos argumentos.
- Isto ainda não prova entitlement, existência de clips para a MC210, nem que os vídeos de Reprodução estejam expostos nesta API.
- O próximo passo read-only é fechar a construção dos DTOs `ListActivitiesParams`, `ListTimestampsRequest` e `DevicesFilter`, bem como a resolução do URL de serviço e os interceptors CloudVideo. Depois disso, preparar uma sondagem real, sanitizada, no Pixel para consultar apenas dispositivos/produtos/datas. Não chamar operações de trial, compra, cancelamento, eliminação ou alteração de dispositivos.


## 12.56 — construção dos pedidos oficiais de actividades e timestamps (2026-12-18)

### ListActivitiesParams
A auditoria Smali do APKM (artefacto da auditoria CloudVideo, run `50281651163`) permite reconstruir um percurso real da interface de actividade:
- `ListActivitiesParams` tem campos `startTime`, `endTime` (ambos Long), `from` (String), `pageSize` (Long), `filter` (Filter) e `timestampOrder` (String).
- O construtor usado pela interface define `startTime` e `endTime` a partir de `Date.getTime()` (epoch em milissegundos), `from="0-0"`, `pageSize=20` e um `Filter`.
- O filtro de actividade define `status=["playable"]` quando não há filtros de pesquisa adicionais e inclui `deviceIds` quando existe um filtro de dispositivo.
- O pedido é enviado por `CloudVideoRepository.p1(ListActivitiesParams)` para `getActivityCenterListV2`, depois de resolver a URL através de `AppUrlRepository.z()`.

### ListActivitiesParamsByDate
- Campos observados: `startTime`, `endTime`, `pageSize`, `source`, `deviceId`, `page`, `order`, `eventTypeFilters` e `channelIdFilters`.
- O percurso da vista de calendário formata datas como `yyyy-MM-dd HH:mm:ss` usando o timezone configurado na própria view model; define `pageSize=10`, `source="1"` e o `deviceId` da câmara.
- O método de paginação pode actualizar `page`; os filtros de tipo de evento e channel ID são opcionais e definidos separadamente.
- Este DTO é enviado para `getCloudListByDateStringV2` em `/v2/activities/listActivitiesByDate`.

### ListTimestampsRequest
- O construtor recebe `startTime` e `endTime` como Long, `source`, `timeZoneId` e `DevicesFilter`.
- `DevicesFilter` contém `deviceIds`; o repositório constrói-o com o ID da câmara quando o filtro de dispositivo é fornecido.
- A resposta `ListTimestampsResponse` contém `dateList` (lista de Long).
- `CloudVideoRepository.U2` constrói o pedido e chama `getVideoDateListNew` em `/v1/activities/listTimestamps`.

### Implicação para a investigação MC210
- O fluxo oficial de actividades filtra por estado `playable` e por ID do dispositivo, e usa timestamps em milissegundos no DTO `ListActivitiesParams`.
- O caminho de calendário usa datas formatadas no timezone da view model e `source="1"`; não assumir que esse formato é intercambiável com o DTO de timestamps.
- Estes parâmetros permitem preparar uma sondagem read-only fiel ao cliente oficial, mas não demonstram que a MC210 tenha entitlement ou clips disponíveis.
- Próximo passo técnico: recuperar o preenchimento integral do `Filter`, a resolução concreta de `AppUrlRepository.K()` e os headers/interceptors do cliente CloudVideo; depois executar primeiro uma consulta read-only de dispositivos/actividades no Pixel, sem qualquer operação que altere subscrições ou dados.


## 12.57 — resolução autónoma do URL CloudVideo MERCUSYS (2026-12-18)

### Cadeia observada em AppUrlRepository
- `AppUrlRepository.z()` usa o URL CloudVideo em cache quando existe; caso contrário chama `K()`.
- `K()` aguarda uma emissão do subject interno e, se necessário, executa a sequência `C()`.
- `C()` verifica se o URL está vazio; quando está, chama `D()`.
- `D()` invoca a interface antiga `CloudVideoApi.getTapoCareUrlSecondary(url, clientType)` com `clientType="app_mercusys,web_mercusys"`.
- O endpoint é GET `/v2/service/url/secondary`.
- A resposta é percorrida por `I(List<TapoCareUrlResult>)`:
  - quando `clientType="app_mercusys"`, guarda `getUrl()` no campo de URL CloudVideo e na preferência local;
  - quando `clientType="web_mercusys"`, guarda `getRegion()` no campo de região.
- O método `A()` usa o URL em cache/preferência quando disponível; caso contrário desencadeia a resolução. `z()` garante que o URL foi resolvido antes de devolver o resultado.

### Consequência técnica
- A base URL CloudVideo é obtida por uma resolução de serviço própria, distinta do `appServerUrlV2` da sessão AccountV2.
- A implementação autónoma terá de reproduzir esta resolução read-only, incluindo o contexto HTTP/headers da interface `CloudVideoApi`, antes de chamar `CloudVideoApiV2`.
- O parâmetro `clientType` é uma lista de dois valores separada por vírgula; a resposta contém entradas distintas para aplicação e web. Não assumir que a região `eu-west-1` devolvida pelo catálogo de dispositivos seja o host CloudVideo.
- Não foi ainda executada esta chamada no Pixel. O endpoint e o fluxo estão confirmados estaticamente; a aceitação pela conta e o URL efectivamente devolvido permanecem por validar.

### Próximo passo
- Auditar o cliente HTTP da interface antiga `CloudVideoApi` e a construção dos seus headers, porque é esse cliente que resolve o URL secundário.
- Em seguida, implementar uma consulta read-only que obtenha o URL CloudVideo e apresente apenas host/região sanitizados. Só depois testar `getCloudVideoDevices` e listagem de actividades; não executar operações de subscrição ou mutação.


## 12.58 — transporte HTTP oficial da interface CloudVideoApi (2026-12-18)

### Construção do cliente
- `AppUrlRepository` obtém a interface antiga `CloudVideoApi` a partir de `h90/a.u() → f90/a`.
- `f90/a` constrói Retrofit com a base URL e OkHttp client fornecidos por `h90/b.j() → Li90/s`.
- `h90/b` é criado com contexto de conta `lt/a`, configuração do serviço, `IoTWebServiceIdParams` e provider adicional `ww0/b`. Não é um cliente HTTP anónimo.
- O cliente `Li90/s` configura timeouts de ligação/leitura/escrita de 30 segundos, CA raiz MERCUSYS embutida, hostname verifier e DNS próprios, certificate pinning para domínios TP-Link/MERCUSYS, interceptors `Li90/a` e `Li90/t`, conversor Gson e adapter RxJava.
- Não reproduzir nem enfraquecer a validação TLS; os valores concretos de pins/certificados não são necessários no relatório.

### Interceptor de autorização e headers
- `Li90/a` respeita o marcador interno `Authorization-Required`. Se a autorização for necessária, obtém o header `Authorization` do provider `h90/b`; quando o pedido é marcado como edge, usa o token disponibilizado pelo provider adicional `ww0/b`.
- Se o token necessário estiver ausente, o interceptor sintetiza uma resposta HTTP 401; não envia silenciosamente um pedido sem autenticação.
- O interceptor acrescenta, quando ainda não existem, headers de marca, app client ID, nome/tipo da app, versão, terminal ID, versão Android, tipo de rede, indicador strict, marca de dados MERCUSYS, locale e User-Agent.
- Se o pedido incluir `appTimeZone-Required=true`, acrescenta o timezone local em `appTimeZone`.
- Pedidos com corpo recebem `Content-Type: application/json;charset=UTF-8` quando não exista já esse header.
- `Li90/t` verifica respostas 422 e pode transformar o resultado num erro interno de isolamento de partição que pede refresh; não é um mecanismo de download.
- A presença de `x-cipher-suite:2` em determinados métodos V2 é uma annotation Retrofit adicional; não substitui a autenticação nem o cliente TLS.

### Consequências
- A resolução de `/v2/service/url/secondary` requer a sessão/contexto CloudVideo completo, não apenas a string do token guardado pela autenticação AccountV2.
- A integração directa com HTTP genérico no POC não reproduz actualmente este contrato. A via mais fiel é inicializar/reutilizar as classes oficiais de contexto e Retrofit, ou portar explicitamente os headers e a política TLS sem expor tokens.
- A autorização, os headers e a política TLS estão agora descritos estaticamente; continua por validar no Pixel a chamada `getTapoCareUrlSecondary` e o URL de serviço devolvido.
- Próximo passo: seguir a construção de `h90/a` e a origem exacta dos campos de `h90/b`/provider `ww0/b`, para determinar se o POC pode reutilizar o contexto oficial sem duplicar credenciais. Depois testar apenas a resolução do URL e uma consulta read-only.


## 12.59 — origem exacta da autorização CloudVideo (2026-12-18)

- O construtor de `h90/a` recebe explicitamente `TCAccountBean`, `lt/a`, configuração e `IoTWebServiceIdParams`.
- Antes de criar `h90/b`, obtém `TCAccountBean.getToken()` e passa esse token ao provider.
- `h90/b.l(token)` formata o valor de autorização como `ut|<token>`; se não houver token, deixa o campo vazio.
- No fluxo normal, `Li90/a` lê esse valor e acrescenta-o ao header `Authorization`, se o pedido ainda não tiver esse header.
- O caminho marcado `isEdgeRequest=true` usa em alternativa o valor fornecido por `h90/a.c()`, que consulta `IoTJwtManager.G()`. A implementação de `h90/a.c()` confirma que se trata do JWT IoT, não do token de conta.
- `h90/a.a()` fornece ainda o mapa de isolamento de partições: usa o mapa do contexto `lt/b.g()` quando preenchido, ou o mapa do contexto base `lt/a.h()` quando vazio.
- Portanto, o cliente CloudVideo normal usa o token da conta com o prefixo de protocolo `ut|`; o JWT IoT é um caminho distinto para pedidos edge. Não confundir os dois tokens nem enviar o JWT em pedidos normais.
- Esta correspondência está confirmada estaticamente. O teste de autenticação AccountV2 no Pixel prova que o token persistido é aceite no contexto de conta, mas ainda não prova que o transporte CloudVideo completo esteja operacional.


## 12.60 — origem dos IDs de serviço IoT e inicialização do contexto CloudVideo (2026-12-18)

### Valores de serviço
- A tarefa `AppContext$CloudEnvironmentInitTask.run()` cria um `lt/a` (provider de configuração) e chama `B(AppContext.j)` para configurar o tipo de aplicação.
- Na ramificação normal do inicializador, constrói `IoTWebServiceIdParams` com os IDs:
  - `iotAppServerId = nbu.iot-app-server.app`
  - `iotGatewayId = nbu.iot-cloud-gateway.app`
  - `iotSecurityId = nbu.iot-security.appdevice`
- Existe uma ramificação alternativa, condicionada por `Lyw0/a.V()`, que obtém os três IDs através de `Lyw0/a.r()`, `s()` e `t()`. O valor/condição dessa flag ainda não foi determinado; por isso, os IDs acima são os valores do caminho normal observado, não uma afirmação de que todos os ambientes os usam.
- O inicializador passa também o host de bootstrap `https://app-server.iot.i.tplinknbu.com` e o `lt/a` para `fx0/a.o(...)`, que cria o contexto de ambiente.

### Construção de h90/a e h90/b
- `h90/a` recebe `TCAccountBean`, `lt/a`, configuração do serviço e `IoTWebServiceIdParams`.
- O construtor de `h90/a` obtém `TCAccountBean.getToken()` e passa-o ao provider `h90/b`, juntamente com os IDs de serviço, a configuração, o `lt/a` e um provider adicional `ww0/b`.
- `h90/b` formata o token de conta para autorização no formato `ut|<token>`; este valor é consumido pelo interceptor CloudVideo para pedidos normais.
- O provider adicional `ww0/b.c()` devolve null na implementação observada. O caminho alternativo para pedidos edge obtém o JWT de `IoTJwtManager.G()` através de `h90/a.c()`; não é o token normal de conta.
- `h90/a.v()` devolve exactamente o objecto `IoTWebServiceIdParams` recebido no construtor; não há geração posterior desses IDs dentro de `h90/a`.

### Estado e limite
- A origem dos três IDs de serviço e o encadeamento token de conta → `h90/b` → `Authorization` estão confirmados estaticamente.
- Ainda falta confirmar a ramificação activa de `Lyw0/a.V()`, os valores de configuração produzidos pelo `lt/a` e a construção do `appType`/locale/user-agent no provider.
- A auditoria adicional foi ampliada para incluir `lt/a`, `fx0/a`, `TCAccountBean`, `PartitionIsolationGetManager` e `AppContext$CloudEnvironmentInitTask`; commit `13d93b77091c0c1530e8734b7626cbea9d2ff88a`. A execução automática associada ainda não foi confirmada na API Actions.


## 12.61 — correcção do import na auditoria do contexto CloudVideo (2026-12-18)

- A primeira execução da auditoria expandida, run `50288574388` (commit `13d93b77`), falhou na etapa de análise DEX com `NameError: name 'TypeMapItem' is not defined`.
- Causa: o script usava `TypeMapItem.ANNOTATIONS_DIRECTORY_ITEM` antes do import, que estava apenas dentro de um bloco posterior.
- Correcção: importação movida para o início do script (`from androguard.core.dex import DEX, TypeMapItem`).
- Commit correctivo: `ffa4d5de17121a914f28cffdde31de6fee18731d`.
- Run `50288647202` foi desencadeado pelo commit anterior `03d9806e` e executa ainda o script sem a correcção; não deve ser considerado validação do fix.
- Run `50288719479`, criado a partir do commit correctivo `ffa4d5de`, está na fila/iniciado e é a execução que deve validar a correcção e produzir o artefacto com as classes `lt/a`, `fx0/a`, `Lyw0/a`, `TCAccountBean`, `PartitionIsolationGetManager` e `AppContext$CloudEnvironmentInitTask`.
- Até à conclusão do run `50288719479`, não considerar validada a auditoria expandida. Não houve alteração ao APK nem à baseline funcional da MC210 Alert.


## 12.62 — auditoria concluída da inicialização IoT/CloudVideo (18-12-2026)

- Run GitHub Actions: `50291180154`, commit `87784dec19cd0560b9ff6c30f254100fd9481c6c`, conclusão `success`.
- Artefacto ID `17224523297`, 9 214 100 bytes; SHA-256 ZIP `e504d4a1697cc1a29ab7bcf1831b3ed573c9183a2d0ced77afddb4ac8609948c`; ZIP validado com `testzip=None`.
- Relatório Smali: 87 833 181 bytes; índice: 18 168 880 bytes; 1 253 classes-alvo. As classes anteriormente em falta — `AppContext$CloudEnvironmentInitTask`, `lt/a`, `fx0/a`, `Lyw0/a`, `h90/a`, `h90/b`, `Li90/a`, `Li90/s`, `AppUrlRepository` — aparecem agora com código integral relevante.

### Bootstrap IoT
- `AppContext$CloudEnvironmentInitTask.run()` cria um novo `lt/a`, define o identificador de aplicação e copia os parâmetros de contexto existentes através de `t(lt/a, lt/b)`, quando o contexto está disponível.
- O método `Lyw0/a.V()` devolve explicitamente `false) nesta versão do APK. Consequentemente, o construtor de `IoTWebServiceIdParams` segue o ramo padrão, com os IDs:
  - `nbu.iot-app-server.app`
  - `nbu.iot-cloud-gateway.app`
  - `nbu.iot-security.appdevice`
- O bootstrap usa `https://app-server.iot.i.tplinknbu.com` e chama `fx0/a.o(lt/b, lt/a, baseUrl, IoTWebServiceIdParams)`.
- `fx0/a.o()` guarda a configuração de ambiente e cria:
  - contexto autenticado associado à conta, se existir;
  - contexto inicial vazio;
  - contexto de teste separado, que não deve ser confundido com sessão de produção.
- `fx0/a.h()` devolve o contexto activo quando existe, caso contrário o contexto inicial.
- A configuração de `lt/a` é mais ampla do que logging: contém parâmetros de aplicação, terminal, rede, locale, chaves de assinatura e mapas de serviços/hosts. `CloudEnvironmentInitTask.t()` copia estes valores do provider associado a `lt/b.n()`; não é correcto reconstruí-los a partir de um conjunto arbitrário de constantes.
- A chamada a `Lyw0/a.Z(lt/a)` é condicional ao flag `pd1/a.i`; não se inferiu aqui o valor runtime desse flag. O ramo `Lyw0/a.V()` está, contudo, fechado como falso.

### Cliente HTTP CloudVideo
- `h90/a` recebe o `TCAccountBean`, configuração `lt/a`, URL bootstrap e `IoTWebServiceIdParams`; cria `h90/b` com o token da conta e o provider de contexto.
- `h90/b` formata o token de conta para o header Authorization como `ut|<token>`.
- `Li90/s.create()` constrói o cliente OkHttp/Retrofit com timeouts de 30 segundos, CA MERCUSYS embutida, hostname verifier e DNS próprios, certificate pinning e interceptors `Li90/a` e `Li90/t`.
- `Li90/a`:
  - só injecta Authorization quando o pedido não desactiva `Authorization-Required`;
  - usa JWT IoT distinto em pedidos `isEdgeRequest=true);
  - nos pedidos normais usa o token formatado `ut|<token>);
  - injecta headers de marca, app client ID, app type/name/version, terminal ID, Android version, network type, strict marker, brand MERCUSYS, locale e User-Agent;
  - acrescenta timezone quando solicitado por `appTimeZone-Required`;
  - aplica o mapa de isolamento/host do provider, incluindo validade temporal.
- `Li90/t` transforma respostas HTTP 422 em erro de isolamento que exige refresh; não se deve tratar 422 como simples ausência de clips.
- O provider opcional `ww0/b` devolve null no método `c()` observado; o token normal e metadados essenciais vêm de `h90/b`/provider `lt/a`.

### Resolução do serviço CloudVideo
- `AppUrlRepository` usa `CloudVideoApi` (interface legada) para resolver o URL secundário; `D()` chama `getTapoCareUrlSecondary(baseUrl, "app_mercusys,web_mercusys")`.
- O endpoint observado na interface V2 é `{url}/v1/service/url/secondary`. O método devolve uma lista de `TapoCareUrlResult`, com `clientType`, `url` e `region`.
- `AppUrlRepository.I(list)` guarda o URL da entrada `app_mercusys` e a região da entrada `web_mercusys`; `z()` usa o URL em cache ou executa `K()` para resolver.
- `CloudVideoRepository.p1(ListActivitiesParams)` resolve primeiro `AppUrlRepository.z()` e só depois chama `getActivityCenterListV2`.
- A resolução de URL é uma operação de leitura e é o próximo teste runtime apropriado. Ainda não foi executada pela nossa app.

### Limitações e decisão
- A auditoria fecha a configuração estrutural do bootstrap e os headers/interceptors, mas não prova que o nosso cliente HTTP reproduza todos os valores dinâmicos do provider `lt/a`.
- Não executar operações de subscrição, trial, associação ou eliminação. O próximo incremento deve ser uma sondagem estritamente read-only para resolver o URL CloudVideo e, após validação, consultar dispositivos/produtos/datas.
- A presença da MC210 no catálogo REST AccountV2 continua confirmada; não demonstra entitlement CloudVideo. Não está provado que existam clips CloudVideo acessíveis nesta conta, nem a correlação entre FCM e UUID.


## 12.63 — auditoria complementar do provider MERCUSYS e metadados de terminal (18-12-2026)

- Run `50293047475`, commit `0d43c170ad36d076186d05ff8f16946c659a8af2`, conclusão `success`.
- Artefacto ID `17223244895`, 9 335 875 bytes; SHA-256 ZIP `cc98c3bcc243894ad9fafe108514887d86b49f02e440187eb80e603c538578cf`; `testzip=None`.
- Esta execução **inclui** o código integral das classes adicionais; a impressão inicial de ausência resultou de uma pesquisa demasiado restrita no relatório, não de falha de extracção.

### Valores dinâmicos confirmados
- `com.tplink.libtpnetwork.Utils.x.i()` devolve literalmente a string `"1"`. Isto fecha a origem de `terminalMeta` no cliente AccountV2; para o cliente IoT/CloudVideo, o provider deve ser seguido separadamente e não se deve inferir que todos os campos são iguais.
- `Utils.x.j()` constrói `terminalName` a partir de `Build.MANUFACTURER` e `Build.MODEL`: se o modelo já começar pelo fabricante (comparação case-sensitive), devolve apenas o modelo; caso contrário, concatena fabricante, espaço e modelo.
- `k0` é o provider de ambiente MERCUSYS. O construtor define a versão Android como `"Android " + Build.VERSION.RELEASE`, subscrição de mensagens `halo_new_firmware` e componentes a partir da lista `Ltd1/a.b`.
- `k0.v(Context)` obtém um terminal ID persistido; se não existir, tenta um identificador do dispositivo e, em último caso, gera UUID e guarda-o. Não gerar nem fixar um terminal UUID no cliente próprio; deve ser persistido de forma estável e não exposto em logs.
- `k0.r()` obtém o Firebase registration token, podendo iniciar a sua renovação quando o valor guardado está vazio. Esse token é distinto do token de sessão MERCUSYS e não deve ser confundido com Authorization.
- `AppContext$CloudEnvironmentInitTask.run()` configura TLS pins e o bootstrap IoT. A criação dos pins e dos IDs de serviço padrão fica confirmada no código; a escolha do gateway AccountV2 produção/beta é feita por `k0.j()` e depende de `se1/a.a()`.
- A classe `k0` contém constantes de configuração sensíveis do transporte. Os seus valores não são transcritos para a documentação nem para logs/artefactos destinados ao utilizador.

### Ponto ainda em aberto
- A execução actual não incluiu o código de `se1/a` nem o callsite que define a preferência de ambiente. Portanto, ainda não fica provado por esta auditoria qual ramo de `k0.j()` é escolhido em runtime, nem que o provider CloudVideo herda exactamente o mesmo perfil que o signer AccountV2.
- Próximo passo: incluir `se1/a`, `se1/a$a`, o provider `k0` e os respectivos callsites de inicialização/preferência numa auditoria dedicada. Só depois ajustar o transporte IoT.


## 12.64 — selecção efectiva do ambiente MERCUSYS AccountV2 (18-12-2026)

- Run GitHub Actions: `50295147473`, commit `c6447e32145c2ab81147b5bcb611985b219b5786`, conclusão `success`.
- Artefacto ID `17226058015`, 9 337 588 bytes; SHA-256 ZIP `c1c80f15c39430f18de699fd2f0aa8e7b2a4ac90f660d769e66bb2e22f7963b2`; ZIP validado com `testzip=None`.
- O relatório inclui o código integral de `Lse1/a;`, `Lse1/a$a;`, o provider `k0` e os callsites de leitura/escrita da preferência.

### Resultado decisivo
- `se1/a$a.a()` lê a preferência `MERCUSYS_TEST_ENVIRONMENT`, com valor por omissão vazio.
- Contudo, `se1/a$a.c()`, que é o método chamado por `se1/a.a()`, devolve directamente `true` nesta versão do APK. Assim, a decisão efectiva não depende do valor guardado na preferência.
- `k0.j()` chama `se1/a.a()` e, quando recebe `true`, escolhe o gateway de produção MERCUSYS e o respectivo perfil de configuração. O ramo beta só seria seguido se o resultado fosse falso.
- O método `se1/a$a.b()` devolve `false`; não altera esta decisão.
- A preferência é também apresentada/alterada pela área de diagnóstico `MercusysDebugActivity`; o método de alteração escreve o valor e reinicia a aplicação. Porém, no percurso de selecção analisado, o resultado booleano continua fixo em `true`.
- Não são transcritos neste documento os valores de AccessKey/SecretKey nem outras constantes sensíveis do provider.

### Conclusão e limite
- **Confirmado por análise estática do APK 2.4.931:** o caminho de inicialização AccountV2 de `k0.j()` selecciona produção, não beta, independentemente do valor da preferência `MERCUSYS_TEST_ENVIRONMENT` nesta versão.
- Isto fecha a incerteza de ambiente do transporte AccountV2 usado no login. Não demonstra, por si só, que o cliente CloudVideo autónomo já reproduza integralmente o provider IoT, nem que a conta tenha entitlement CloudVideo.
- O login MERCUSYS e a validação da sessão cifrada já foram confirmados em execução real no Pixel 10 Pro; o catálogo REST também devolveu a MC210 quando filtrado por `MER.IPCAMERA`.
- Próximo passo: rever o transporte actual do POC face aos valores dinâmicos do provider oficial e implementar separadamente o cliente CloudVideo read-only, começando pela resolução de `/v1/service/url/secondary`. Não executar operações de trial, subscrição, associação ou eliminação.


## 12.65 — repetição independente da auditoria do ambiente e integridade do artefacto (18-12-2026)

- Run GitHub Actions: `50297127550`, commit `1cbd757d6102147f6ca81b8734fed28b893fa6d6`, conclusão `success`; job `155141581386`.
- Todas as sete etapas do job terminaram com sucesso, incluindo verificação do APKM, extracção dos DEX, auditoria dos callsites e inventário de bibliotecas nativas.
- Artefacto ID `17227605929`, nome `mc210-camera-recording-download-audit`, 10 031 496 bytes; SHA-256 ZIP `0d4a27ca25ec712a7add157d832a9f357a7ab9282a800e596665dd29f637d4ed`; `zipfile.testzip() = None`.
- O relatório inclui novamente `se1/a$a`, `se1/a`, `k0.j()` e os callsites da área de diagnóstico. A leitura confirma, sem alteração face à secção 12.64:
  - `se1/a$a.a()` lê a preferência `MERCUSYS_TEST_ENVIRONMENT`, mas não é o método usado para decidir o booleano do gateway;
  - `se1/a$a.c()` devolve `true`, e `se1/a.a()` encaminha para esse método;
  - `k0.j()` chama `se1/a.a()` e selecciona o ramo de produção;
  - a área `MercusysDebugActivity` pode escrever a preferência e reiniciar a aplicação, mas isso não altera o resultado booleano fixo no código analisado.
- Os valores de AccessKey/SecretKey e outras constantes sensíveis foram deliberadamente excluídos deste registo.

### Decisão técnica

A selecção do gateway AccountV2 está suficientemente fechada; repetir esta auditoria não acrescentou uma nova variável. Não é necessário continuar a investigar a preferência de ambiente antes de avançar.

O próximo trabalho deve concentrar-se no cliente IoT/CloudVideo, que é distinto do cliente AccountV2: rever o provider `lt/a` e a inicialização `AppContext$CloudEnvironmentInitTask`, reproduzir os headers/TLS oficiais sem expor segredos e implementar primeiro a resolução read-only de `/v1/service/url/secondary`. O teste runtime dessa resolução no Pixel continua por fazer. Não executar operações de trial, subscrição, associação ou eliminação; não declarar entitlement nem download até obter resultados reais.


## 12.66 — detalhe do provider CloudVideo e correcção do endpoint de resolução (18-12-2026)

A inspecção do artefacto do run `50297127550` permitiu aprofundar o provider `k0`, o adaptador `h90/b`, o interceptor `Li90/a` e o cliente `Li90/s`.

### Cabeçalhos normais do cliente CloudVideo

- O interceptor `Li90/a` acrescenta Authorization por omissão, salvo quando o pedido contém `Authorization-Required: false). Para pedidos normais, o valor vem de `h90/b` no formato `ut|<token>`; pedidos edge são um caminho distinto e usam JWT IoT.
- Os cabeçalhos dinâmicos identificados são:
  - `x-brand`: marca configurada no provider;
  - `app-cid`: identificador composto pelo appType e terminal ID;
  - `x-app-name`: appType;
  - `x-app-version`: versionName instalado;
  - `x-term-id`: terminal ID persistido;
  - `x-ospf`: versão Android;
  - `x-net-type`: tipo de rede;
  - `x-strict`: `0`;
  - `x-request-data-brand`: `MERCUSYS`;
  - `x-locale`: locale do provider ou locale Android;
  - `User-Agent`: composto por appType, versionName, modelo Android e locale.
- `appTimeZone` só é acrescentado quando o pedido inclui `appTimeZone-Required: true).
- Para esta build, o provider inicializa appType MERCUSYS, versão a partir de PackageInfo.versionName, versionCode a partir de PackageInfo.versionCode, rede inicial `wifi), marca MERCUSYS, terminal ID persistido e metadados de terminal. O app-cid não é o package name.
- A derivação oficial do terminal ID, quando ainda não existe valor persistido, usa um identificador derivado de propriedades Build e Android ID, com fallback para UUID. O POC não deve reutilizar automaticamente o seu campo `terminalUuid` de login como se fosse este terminal ID.

### TLS

- `Li90/s` usa a CA MERCUSYS embutida, hostname verifier OkHttp, DNS do sistema e certificate pinning por famílias de hosts MERCUSYS e TP-Link IoT.
- A implementação actual do POC usa a CA MERCUSYS e mantém hostname verification, mas não reproduz ainda o certificate pinning do cliente CloudVideo. Não considerar o transporte CloudVideo fiel nem pronto para produção antes de fechar esta diferença.
- Os pins concretos não são transcritos para a documentação.

### Correcção da resolução do URL secundário

- Há duas declarações Retrofit com o mesmo nome de método, mas paths diferentes:
  - a interface antiga `CloudVideoApi.getTapoCareUrlSecondary` declara `/v2/service/url/secondary);
  - a interface `CloudVideoApiV2.getTapoCareUrlSecondary` declara `/v1/service/url/secondary).
- O callsite de `AppUrlRepository` usa a interface antiga `CloudVideoApi`, pelo que a operação efectivamente usada pelo fluxo de resolução analisado é **`/v2/service/url/secondary`**, não `/v1/service/url/secondary`.
- A menção a `/v1/service/url/secondary` na descrição genérica da interface V2 não deve ser aplicada ao callsite real do `AppUrlRepository`. Esta distinção corrige a ambiguidade das secções anteriores.
- A chamada é GET (annotation Retrofit `Lu32/f`); o primeiro argumento é a URL base e o segundo é o parâmetro de cliente `app_mercusys,web_mercusys`.

### Próximo passo revisto

Antes de implementar a chamada read-only, fechar a origem do URL-base usado por `AppUrlRepository.D()` e os valores completos do provider necessários para gerar `app-cid), `x-term-id) e User-Agent. Depois implementar uma classe CloudVideo separada, com pinning, sem alterar o transporte AccountV2 que já passou o teste real no Pixel. A primeira chamada deve continuar limitada à resolução do URL secundário e apresentar apenas host/região sanitizados.


## 12.67 — parâmetros exactos e primeira implementação read-only do bootstrap CloudVideo (18-12-2026)

### Parâmetros Retrofit fechados

A leitura do artefacto `mc210-cloudvideo-decoded-parameter-refs` (run `50285706336`) permitiu fechar os parâmetros do método antigo `CloudVideoApi.getTapoCareUrlSecondary`:

- parâmetro 0: `@Path("url")`, isto é, URL base;
- parâmetro 1: `@Query("clientTypes")`;
- valor enviado pelo `AppUrlRepository.D()`: `app_mercusys,web_mercusys`;
- verbo GET;
- path `/v2/service/url/secondary`.

### URL-base de bootstrap

- `AppUrlRepository.<clinit>()` define o URL-base através de `Lyw0/a.J()`.
- `Lyw0/a.J()` selecciona o host de bootstrap com base em `pd1/a.i` e `Lyw0/a.V()`.
- Na build auditada, `Lyw0/a.V()` devolve false e não há instrução DEX que escreva em `pd1/a.i`; o campo estático conserva o valor Java por omissão false.
- Consequentemente, o ramo normal resolve para `https://tapocare.app.nbu`.
- O callsite de `AppUrlRepository.D()` usa a interface antiga `CloudVideoApi`, pelo que a rota efectiva é `/v2/service/url/secondary`, não a rota homónima declarada na interface V2.
- A resposta é uma lista de `TapoCareUrlResult`; `AppUrlRepository.I()` guarda separadamente o URL de `app_mercusys` e a região de `web_mercusys`.

### Identidade e cabeçalhos

A inicialização `k0.u(Context)` e o adaptador `h90/b` confirmam:

- terminal ID CloudVideo é o ID persistido pelo provider; na ausência, é derivado por MD5 em maiúsculas de uma semente formada pelo prefixo e comprimentos dos campos Build, concatenados com Android ID. O algoritmo já usado no POC para o identificador de 32 caracteres corresponde a esta derivação.
- `app-cid` tem formato `app:<appType>:<terminalId>`.
- `x-app-name` = appType MERCUSYS; `x-app-version` = versionName da app oficial; `x-term-id` = terminal ID; `x-ospf` = versão Android; `x-net-type` = rede; `x-brand` e `x-request-data-brand` = MERCUSYS; `x-strict` = 0.
- Authorization normal é `ut|<token>).
- `x-locale` usa locale do provider ou, quando ausente, `Locale.getDefault()`.
- O User-Agent é montado no provider a partir de appType, versão, modelo Android e campo de configuração do contexto. O provider inicial `k0` não atribui esse último campo; o POC reproduz o valor nulo observado nesse contexto inicial.
- O cliente oficial usa CA MERCUSYS, hostname verification, DNS do sistema e CertificatePinner para os padrões de host IoT/MERCUSYS identificados.

### Código POC adicionado

- Novo ficheiro `MercusysCloudVideoBootstrap.java`: pedido GET read-only ao host de bootstrap, com `clientTypes`, Authorization `ut|`, cabeçalhos CloudVideo e validação TLS.
- Reutiliza o SSLContext com CA MERCUSYS já presente no POC; o método foi tornado acessível ao cliente CloudVideo separado.
- Implementa verificação SPKI contra os pins oficiais para os padrões de host cobertos pelo CertificatePinner; o host de bootstrap não tem regra de pinning na implementação oficial.
- Valida allowlist HTTPS dos hosts e não segue redireccionamentos.
- Interpreta apenas os hosts de `app_mercusys` e a região de `web_mercusys`; não apresenta URLs integrais nem guarda dados de subscrição.
- Novo botão `Resolver serviço CloudVideo (só leitura)` na MainActivity, usando a sessão cifrada existente.
- Nenhuma chamada de catálogo CloudVideo, entitlement, trial, subscrição, encomenda ou eliminação foi adicionada.

### Validação pendente

- A build automática foi iniciada no run `50300278685` (commit `d96ebcca`); à data desta actualização ainda estava em execução.
- A implementação não foi testada no Pixel. A forma exacta do payload de resposta e a aceitação real dos cabeçalhos/identidade continuam por validar em runtime.
- Não afirmar que a URL CloudVideo foi resolvida até o botão ser executado no Pixel e devolver host/região.


## 12.68 — build CloudVideo bootstrap pronta para teste no Pixel (18-12-2026)

- Build run: `50300480386`, workflow `Build MC210 Alert APKs`, commit `b5970456d0e29ee0e9304f867ae30378d2d644ed`; conclusão `success`.
- Todas as etapas passaram: build debug, preparação da chave, build release assinado e upload do artefacto release.
- Artefacto release: ID `17228288231`, nome `mc210-alert-release-signed`, digest publicado `sha256:9368d983a959ce3a570d148c0b75691c71be08b55bdbe917f4d89fd1575d9463`.
- ZIP descarregado e validado: `testzip=None), SHA-256 local igual ao digest GitHub.
- APK extraído: 40 932 bytes; SHA-256 `00f37ddedec213efab5ea7906a9d0758c148c94c84657f8f97e0f6c2e778c626`; integridade ZIP interna `testzip=None).
- A etapa `Build signed release APK` terminou success; não foi possível fazer verificação independente local com `apksigner`, que não está instalado no ambiente de análise.
- A versão contém o botão `Resolver serviço CloudVideo (só leitura)`, a chamada GET para `/v2/service/url/secondary?clientTypes=app_mercusys%2Cweb_mercusys`, os cabeçalhos CloudVideo, CA MERCUSYS, hostname verification, pins oficiais aplicáveis e validação HTTPS/porta 443 dos URLs.
- O transporte AccountV2 e a sessão cifrada existente foram preservados; não foi alterado o mecanismo de notificações da baseline 0.6.0.
- **Estado funcional:** compilação concluída; a resolução CloudVideo ainda não foi executada no Pixel. Não há confirmação runtime do URL secundário, entitlement, vídeos cloud ou download.

### Teste runtime pendente

1. Instalar a APK release desta build, que mantém package ID e chave de assinatura da linha 0.11.0.
2. Abrir a MC210 Alert e usar a sessão cifrada que já foi validada.
3. Tocar em `Resolver serviço CloudVideo (só leitura)`.
4. O resultado deve apresentar apenas `bootstrapHost`, `appMercusysHost`, `webMercusysRegion) e `entriesReturned`. Não partilhar passwords, tokens, URLs integrais, MAC ou IDs internos.
5. Se ocorrer erro, recolher o texto integral da mensagem. Não executar operações de trial, subscrição ou associação de dispositivos.

Só depois de a resolução ser aceite na conta real se deve avançar para a consulta read-only dos dispositivos CloudVideo e das actividades/datas.


## 12.69 — diagnóstico DNS CloudVideo e distinção dos hosts de bootstrap (18-12-2026)

### Interpretação do erro runtime

O Pixel devolveu:

`Unable to resolve host "tapocare.app.nbu": No address associated with hostname`

Isto ocorre antes de abrir a ligação HTTPS ou enviar Authorization. Portanto, não é uma rejeição HTTP, erro de token, falha de entitlement ou resposta do serviço CloudVideo. A resolução do serviço ainda não foi executada com sucesso.

### Releitura do selector do APK

A leitura integral de `Lyw0/a.J()`, `Lyw0/a.Y()`, `Lyw0/a.V()` e `Lpd1/a.<clinit>()` confirma a lógica:

- `Y()` devolve o campo estático `pd1/a.i`.
- Na build auditada, `pd1/a.i` não recebe qualquer escrita DEX e conserva o valor Java por omissão `false`.
- `V()` devolve directamente `false`.
- Com `Y() == false) e `V() == false), `Lyw0/a.J()` devolve `https://tapocare.app.nbu`.
- O ramo `camera-storage.app.mercusys` em `J()` só é escolhido quando `Y() == true) e `V() == false); não é o ramo seleccionado pela configuração estática desta build.
- A ocorrência de `camera-storage.app.mercusys` em `Lyw0/a.Z(lt/a)` é uma entrada de host registada no provider IoT quando `pd1/a.i == false). Isso, por si só, não a transforma no URL-base de `AppUrlRepository` nem prova que aceite `/v2/service/url/secondary`.

Assim, não é tecnicamente correcto substituir o bootstrap por `camera-storage.app.mercusys` apenas porque o primeiro nome não resolveu no Pixel. Também não se deve confundir o host de bootstrap do CloudVideo com os hosts adicionais registados no provider IoT.

### Instrumentação adicionada ao POC

Commit: `32d38680e39ee2cc2b923a10615ad3eec16ac42c`.

A `MainActivity` ganhou o botão `Diagnosticar DNS CloudVideo (sem pedidos HTTP)`. O diagnóstico compara:

1. `InetAddress.getAllByName()`, resolvedor normal do Android;
2. `Network.getAllByName()), resolução explicitamente associada à rede activa;

para os hosts `tapocare.app.nbu`, `camera-storage.app.mercusys) e `n-wap-gw.i.mercusyscloud.com` (controlo de DNS MERCUSYS já usado no fluxo AccountV2).

O diagnóstico apresenta apenas estado de resolução, número de endereços e classe/mensagem de erro. Não apresenta IPs, não envia pedidos HTTP, não usa nem altera subscrições e não muda o host do bootstrap.

### Próximo passo

- Compilar e testar esta instrumentação no Pixel, preferencialmente na mesma ligação de dados móveis em que ocorreu a falha.
- Se o host de controlo resolver e os dois hosts CloudVideo não resolverem, investigar a publicação/resolução DNS desses nomes e o mecanismo de descoberta do SDK; não trocar o host por tentativa.
- Se o resolvedor normal falhar mas o resolvedor da rede activa resolver, adaptar o transporte para usar a rede activa de forma explícita, preservando TLS e hostname verification.
- Se ambos os resolvedores falharem para todos os hosts, investigar conectividade/DNS do Android antes de continuar com CloudVideo.
- Só depois de obter resolução DNS válida se deve repetir o GET read-only de `/v2/service/url/secondary`.

A alteração de código foi submetida; o build e o teste runtime deste diagnóstico ainda não estão confirmados. Não declarar a resolução CloudVideo funcional nem iniciar consultas de actividades/download até estes passos serem validados.


## 12.70 DNS CloudVideo: resultado no Pixel e nova conclusão estática (2026-12-18)

### Teste no Pixel — confirmado pelo utilizador
A versão 0.11.0 corrigida com `ACCESS_NETWORK_STATE` executou o diagnóstico DNS sem fazer pedidos HTTP:
- `activeNetworkPresent=true`;
- `tapocare.app.nbu`: falha em `InetAddress.getAllByName` e `Network.getAllByName`;
- `camera-storage.app.mercusys`: falha nos dois resolvedores;
- `n-wap-gw.i.mercusyscloud.com`: resolve nos dois resolvedores.
Conclusão limitada: DNS Android funciona para o host de controlo, mas não resolve os dois nomes CloudVideo. O teste não prova falha HTTP, TLS, token ou entitlement, porque não enviou qualquer pedido HTTP.

### Auditoria DEX oficial — selector do bootstrap
Artefacto consultado: execução `50297127550`, artefacto `mc210-camera-recording-download-audit`, APKM MERCUSYS 2.4.931.
- `AppUrlRepository.<clinit>()` guarda `Lyw0/a.J()` em `AppUrlRepository.m`.
- `Lyw0/a.J()` consulta `Y()` e `V()`.
- `V()` devolve literalmente `false`.
- `Y()` lê `pd1/a.i`; não foi encontrado qualquer `sput-boolean` para esse campo no DEX auditado, pelo que o valor inicial permanece `false`.
- Com `Y=false` e `V=false`, `J()` devolve `https://tapocare.app.nbu`.
- `camera-storage.app.mercusys` é ramo alternativo do selector, não fallback DNS.

### Auditoria DEX oficial — resolução e cache
- `AppUrlRepository.D()` chama `CloudVideoApi.getTapoCareUrlSecondary` com `clientTypes=app_mercusys,web_mercusys`; a interface efetivamente usada declara `{url}/v2/service/url/secondary`.
- `I(List)` guarda o URL `app_mercusys` no campo em memória `k` e chama `ix0/g.k3(url)` para persistência.
- `A()` verifica primeiro `k`, depois `ix0/g.f0()`, e só depois executa `K()`. A auditoria focada confirmou que `f0()` lê a preferência `SP_TAPO_CARE_URL` concatenada com o sufixo devolvido por `ix0/g.t()`; `k3(url)` grava esse valor através de `com.tplink.libcloud.utils.SP`.
- Contudo, a listagem de actividades CloudVideo usada por `CloudVideoRepository.p1(ListActivitiesParams)` chama `AppUrlRepository.z()`, que verifica apenas o campo em memória `k`; se vazio, chama `K()` e volta a resolver o serviço. A utilização do cache persistente em `A()` surge no caminho de `CloudVideoRepository.n3(ActivitiesDeleteRequest.Activity)`, não no método de listagem `p1()`.
- O cliente HTTP CloudVideo `Li90/s.d(host)` invoca explicitamente `okhttp3.Dns.SYSTEM.lookup(host)`. Não foi identificada nesta implementação um resolvedor DNS privado, DoH ou mapeamento alternativo.

### Consequência técnica
A implementação atual da nossa app reproduz o hostname escolhido pelo selector oficial, mas o Pixel não o resolve. Não é correcto substituir o hostname por tentativa. A hipótese de cache em memória da aplicação oficial pode explicar funcionamento dentro de um processo que já tenha resolvido o serviço anteriormente, mas ainda não foi demonstrada no dispositivo.

### Próximo teste discriminante
É necessário determinar se a aplicação MERCUSYS consegue carregar a lista de gravações depois de ser completamente terminada e novamente aberta, no mesmo estado de rede em que o diagnóstico DNS falhou. Se só funcionar no processo já aberto, isso é compatível com URL CloudVideo em cache na memória. Se funcionar também após reinício do processo, a listagem/transferência observada pode usar outro caminho ou outra configuração que ainda não foi localizada.

### Estado
- DNS do Pixel: teste concluído.
- Selector de bootstrap: confirmado estaticamente.
- Cliente DNS CloudVideo: confirmado como `Dns.SYSTEM`.
- Cache persistente: implementação confirmada em SharedPreferences (`SP_TAPO_CARE_URL` + sufixo de conta). Não presumir que resolva a listagem de actividades: `CloudVideoRepository.p1()` chama `z()`, que usa apenas `k` em memória e, se vazio, volta a executar o bootstrap.
- Nenhum download cloud novo foi realizado pela MC210 Alert.
- Baseline 0.6.0 e cadeia de notificações permanecem sem alterações.


### Evidência adicional da auditoria focada
- Commit do workflow: `1d69f339536bfe3ba31a1ebb85cae20ce96ce5f4`; execução bem-sucedida: `50320739282`; artefacto `17237588816` (`mc210-cloudvideo-bootstrap-cache-dns-audit`).
- `ix0/g.f0()` lê `SP_TAPO_CARE_URL` + o sufixo calculado por `ix0/g.t()`; `ix0/g.k3(url)` escreve o mesmo valor através do helper de SharedPreferences `com.tplink.libcloud.utils.SP`.
- O caminho de listagem de actividades continua a usar `AppUrlRepository.z()`, não `A()`; a preferência persistida não contorna, por si só, a resolução do bootstrap na listagem.
- O transporte `Li90/s.d(host)` usa `okhttp3.Dns.SYSTEM.lookup(host)`; não foi encontrado resolver customizado neste cliente.


## 12.71 — reprodução SD da MC210: descoberta da API VideoOnDemand e auditoria dirigida (18-12-2026)

### Novo teste funcional no dispositivo — confirmado pelo utilizador
Depois de forçar a paragem da aplicação MERCUSYS, voltar a abri-la, actualizar a lista de Reprodução e tentar reproduzir uma gravação:
- a lista foi carregada;
- o vídeo foi reproduzido.

Este resultado contraria a hipótese de que a reprodução dependa exclusivamente de um URL CloudVideo conservado na memória do processo anterior. Não demonstra, isoladamente, que não haja qualquer cache, mas torna prioritário investigar a cadeia de reprodução SD/P2P da câmara. O diagnóstico DNS anterior continua válido: o teste não resolve nem explica a falha de resolução de `tapocare.app.nbu`.

### Evidência nova extraída do artefacto DEX
Artefacto consultado: run `50320850206`, artefacto `17238680425`, `mc210-camera-recording-download-audit.zip`. O APKM MERCUSYS 2.4.931 foi extraído e o relatório `camera-recording-download-audit.txt` / índice JSON foram inspeccionados localmente.

A auditoria identificou a família Linkie VideoOnDemand:
- `com.tplinkra.camera.linkie.VideoOnDemandCameraImpl`;
- `com.tplinkra.camera.linkie.api.LinkieCameraCommand$VideoOnDemand`;
- comandos `GetPlaybackInfo`, `SetStartPlayback`, `SetPausePlayback`, `SetHeartbeatPlayback`, `ResetPlaybackConnection` e `SetDownloadPlayback`;
- modelos `GetPlaybackInfoRequest/Response`, `SetStartPlaybackRequest/Response`, `SetPausePlaybackRequest/Response`, `SetDownloadPlaybackRequest/Response` e `ResetPlaybackConnectionRequest`.

Os modelos de pedido de início e download expõem campos `appId`, `userId` e `startTime`; o pedido de informação de playback expõe `playerId`. A enumeração `ResetPlaybackConnectionRequest.ResetType` e o tipo `StreamType` também aparecem no DEX. Estes nomes e modelos constituem evidência concreta de um protocolo VideoOnDemand separado da API CloudVideo REST/HLS.

**Limitação:** a auditoria anterior não seleccionava a implementação Linkie como classe-alvo completa; os registos acima confirmam a existência dos comandos/modelos e alguns métodos, mas ainda não fecham os corpos de `VideoOnDemandCameraImpl`, os chamadores da UI, a negociação de stream, nem o mecanismo de obtenção dos bytes de vídeo. Não assumir que `SetDownloadPlayback` por si só transfere ou materializa um MP4.

### Auditorias Actions em curso
- Commit `f840e1a1ef1848fdcf1261e82afd382b4857a46c`: primeira ampliação da auditoria para repositórios/playback e classes de protocolo; run `50324162134` iniciou e estava `in_progress` na última consulta.
- Commit `68531da0f0708b70c46e3e65954acbe43f7568fb`: ampliação adicional para seleccionar todas as classes `com.tplinkra.camera.linkie.*`, a implementação `VideoOnDemandCameraImpl`, os modelos `*Playback*` e os chamadores. Esta alteração desencadeia uma nova execução do workflow; ainda não há resultado/artefacto validado para este commit.

### Próximo passo exacto
1. Obter e analisar o artefacto do run iniciado pelo commit `68531da0...` (e o run `50324162134`, se completar) para reconstruir integralmente os métodos de `VideoOnDemandCameraImpl` e os respectivos callsites.
2. Seguir `SetDownloadPlayback` até ao transporte Linkie/IoT, identificando se é comando de controlo, modo de stream, reserva de canal ou início de transferência.
3. Identificar a fonte efectiva dos bytes: ligação P2P/relay, protocolo de stream, buffers e pipeline de gravação/exportação; procurar o botão/fluxo oficial de guardar vídeo e os respectivos métodos de escrita.
4. Correlacionar o timestamp da notificação FCM com o `startTime`/intervalo da gravação, sem presumir que o identificador do evento cloud é o identificador de playback.
5. Só depois desenhar o cliente de download. Não implementar uma chamada isolada a `SetDownloadPlayback` como se fosse o download completo.

### Estado e preservação
- **Confirmado no Pixel pelo utilizador:** após force-stop e relançamento da MERCUSYS, a lista de Reprodução carrega e o vídeo reproduz.
- **Confirmado por análise estática:** a APK contém comandos/modelos Linkie VideoOnDemand, incluindo `SetDownloadPlayback`.
- **Ainda não confirmado:** caminho de rede/stream, bytes transferidos, formato, gravação local, relação com o botão oficial de download e acesso remoto fora da rede local.
- **Não alterado:** baseline funcional MC210 Alert 0.6.0; não foi introduzida qualquer transferência presumida.
- **Segurança:** não registar nem publicar tokens, IDs de dispositivo/terminal, appId, userId, chaves de stream, URLs temporários ou credenciais.

## 12.72 — auditoria Linkie concluída e pista de transporte P2P para VOD (18-12-2026)

### Execuções anteriores — ambas concluídas com sucesso
- Run 50324162134 (commit f840e1a1ef1848fdcf1261e82afd382b4857a46c): conclusão success; job audit e os sete passos principais concluídos.
- Run 50324794412 (commit 68531da0f0708b70c46e3e65954acbe43f7568fb): conclusão success; job audit e os sete passos principais concluídos.
- Artefacto expandido do segundo run: ID 17239367463; descarregado e extraído. Relatório DEX com cerca de 102,7 MB e índice JSON com cerca de 21 MB.
- A conclusão success significa que a análise estática foi executada e os artefactos publicados; não significa que o protocolo tenha sido testado contra a câmara.

### Corpos Linkie VideoOnDemand — o que ficou demonstrado
- VideoOnDemandCameraImpl.setDownloadPlayback(IOTRequest) cria o comando Linkie VideoOnDemand.SetDownloadPlayback, copia userId, appId (mapeado para player_id) e startTime (convertido de milissegundos para segundos), obtém um DeviceClient por LinkieCameraUtils.getClient(...) e executa DeviceClient.send().
- getPlaybackInfo também constrói um comando Linkie e envia-o pelo mesmo tipo de cliente.
- O dispatcher AbstractVideoOnDemandCamera.invoke() encaminha setDownloadPlayback para a implementação correspondente.
- Isto confirma que SetDownloadPlayback é um comando de controlo enviado ao dispositivo. O corpo observado não contém leitura de bytes, stream de vídeo, escrita de ficheiro ou conversão MP4. Não é correcto tratar este comando isolado como downloader.

### Pista separada: transporte P2P/relay com tipo DOWNLOAD_VOD
- CameraRelayHelper.buildHttpRequestParamV2(...) distingue STREAM_TYPE_PLAYBACK, STREAM_TYPE_DOWNLOAD e STREAM_TYPE_DOWNLOAD_VOD.
- Para STREAM_TYPE_DOWNLOAD_VOD, constrói parâmetros com subtipo video, define o tipo de stream correspondente através de Lj31/a.a(...) e transporta parâmetros adicionais da ligação, incluindo parâmetros customizados e dados de relay.
- RequestUrlParam recebe também identidade do dispositivo, tipo de dispositivo/cloud, player ID e versão da Root CA; os valores concretos são dados sensíveis e não são registados aqui.
- Isto é evidência estática de uma via de transporte VOD por relay/P2P distinta da API REST CloudVideo/HLS. Ainda não foi identificado o chamador concreto que selecciona STREAM_TYPE_DOWNLOAD_VOD, nem a sequência de obtenção da URL, ligação e leitura integral do vídeo.

### Falsa pista eliminada: SnapshotDownloader
- Foi inspeccionada a classe com.tplink.hellotp.domain.cvr.snapshot.snapshotdownloader.SnapshotDownloader.
- O contexto usa explicitamente StreamType.DOWNLOAD_SNAPSHOT; a implementação selecciona clientes de imagem e devolve MediaStreamResponse.
- Esta classe serve o fluxo de snapshot/imagem e não demonstra o download de clips de vídeo. Não a reutilizar como prova de download VOD.
- VideoDownloadHelper.convert(tsFile, mp4File, ...) confirma uma rotina de conversão TS→MP4 na biblioteca de media, mas não prova que seja chamada pelo caminho de reprodução SD da MC210 nem identifica a origem do TS.

### Próxima auditoria já submetida
- O workflow foi alargado para incluir classes libtpp2prelay e libtpp2pcommon, playback SD, ViewModels de playback, widgets de vídeo e helpers de media.
- Novas strings-alvo incluem STREAM_TYPE_DOWNLOAD_VOD, buildHttpRequestParamV2, RequestUrlParam, TPStreamingClient, TPHttpStreamingClient, MediaStreamResponse, VideoDownloadHelper, downloadVideoForShare e recordStart/recordSuccess.
- Commit: ec68b3dbf9fd2a5f1e169adf39deb06674e5bfee. O push ao workflow inicia automaticamente uma nova execução; o run e o artefacto serão verificados no passo seguinte.

### Próximo passo técnico
1. Localizar todos os métodos que constroem ou consomem ConnectionParam com STREAM_TYPE_DOWNLOAD_VOD, incluindo o chamador que solicita o URL de relay e a resposta que fornece os parâmetros de ligação.
2. Seguir o cliente de stream até à leitura dos bytes e identificar se os dados são TS, outro contentor ou frames proprietários.
3. Identificar a UI/ação oficial que inicia a transferência de uma gravação SD e a pipeline de escrita local; distinguir essa acção da gravação manual do que está actualmente a ser reproduzido.
4. Só então implementar o downloader em branch isolado e testar com a MC210 real, sem alterar a baseline 0.6.0.

### Estado
- Confirmado por análise estática: SetDownloadPlayback é enviado como controlo ao dispositivo; o seu método não transfere bytes directamente.
- Confirmado por análise estática: existe um tipo de stream P2P/relay STREAM_TYPE_DOWNLOAD_VOD com subtipo video.
- Confirmado por análise estática: SnapshotDownloader usa DOWNLOAD_SNAPSHOT, não sendo o downloader de clips.
- Ainda não confirmado: chamador de DOWNLOAD_VOD, protocolo e payload de vídeo, download integral, escrita MP4 e funcionamento remoto em dados móveis.
- Não alterado: autenticação já validada, notificações e baseline MC210 Alert 0.6.0.

## 12.73 — auditoria P2P/relay: cadeia HTTP de media e pedido de URL VOD (18-12-2026)

### Run e artefacto
- Run 50327044813, commit ec68b3dbf9fd2a5f1e169adf39deb06674e5bfee: conclusão success; todos os passos, incluindo extracção DEX e publicação do artefacto, concluídos.
- Artefacto 17241390800, mc210-camera-recording-download-audit; descarregado e extraído localmente. Relatório DEX de aproximadamente 112 MB e índice de aproximadamente 24 MB.

### Evidência adicional: transporte efectivo de media
- TPHttpStreamingClient.connect() cria uma ligação HTTP a partir do URL de streaming, aplica os cabeçalhos configurados e prepara o canal de entrada/saída. O método getData() lê a resposta através de DataInputStream, interpreta os cabeçalhos de media (incluindo Content-Length e timestamps) e constrói MediaData/MediaStreamResponse.
- MediaStream.run() chama connect(), depois executa getData() repetidamente e entrega cada MediaData ao MediaCollector através do callback c(...); erros e respostas finais são também encaminhados ao collector. Isto confirma uma cadeia real de transporte e entrega de dados de media, não apenas DTOs ou enums.
- CameraRelayHelper.buildHttpRequestParamV2(...) reconhece STREAM_TYPE_DOWNLOAD_VOD e constrói RequestUrlParam com subtipo video, streamType calculado, customParams e dados de contexto de relay. O método não efectua, por si, a ligação nem consome o stream.

### Obtenção dos parâmetros de ligação — camada de pre-connection
- A classe ha1/f0 mantém ConnectionParam e coordena os caminhos de obtenção de URL por HTTP e MQTT. O método i0(...) chama CameraRelayHelper.buildGetUrlParam(...) e CameraRelayHelper.httpGetUrl(...), encadeando os resultados e callbacks.
- O método z0(...) constrói RelayParamWrapper/MqttGetRelayParam, prepara a autenticação de sessão e chama o helper de MQTT para obter parâmetros de relay. O resultado é convertido por CameraRelayHelper.parseResultToConnectionParam(...).
- O método v0(...) preenche ConnectionParam com stream type, resolução, player ID, relay URL e outros parâmetros de ligação e desencadeia a fase seguinte de obtenção do URL. Os valores concretos e identificadores não são reproduzidos por segurança.
- O método W0(...) participa no tratamento do resultado de obtenção do URL e na conversão para ConnectionParam; o caminho de erro distingue falhas HTTP/MQTT, timeout, DNS e erros de media.
- A enumeração STREAM_TYPE_DOWNLOAD_VOD tem valor próprio (distinto de STREAM_TYPE_PLAYBACK e STREAM_TYPE_DOWNLOAD). A existência deste valor e o ramo em buildHttpRequestParamV2 provam suporte de protocolo; não provam ainda que o fluxo da UI de Reprodução da MC210 escolha esse valor.

### Distinção crítica: VOD CVR versus download VOD
- A interface de streaming de CVR também cria TPStreamingContext com StreamType.VIDEO_ON_DEMAND e define cvrStartTime, playerId e MediaCollector. Isto demonstra reprodução VOD de CVR, mas não equivale automaticamente a exportação de uma gravação SD nem ao stream P2P STREAM_TYPE_DOWNLOAD_VOD.
- Não confundir o enum da camada camera/network (VIDEO_ON_DEMAND) com o enum de transporte libtpp2pcommon (STREAM_TYPE_DOWNLOAD_VOD). São tipos diferentes em camadas diferentes.
- A classe SnapshotDownloader continua separada: usa DOWNLOAD_SNAPSHOT e não é o fluxo de clips.

### Nova auditoria submetida
- O workflow foi alargado para incluir ha1, w91, z91, a rede camera/network, implementações de câmara, classes CVR, helpers de media e clientes/preconn P2P, além de procurar os callsites de MediaCollector, TPHttpStreamingClient, httpGetUrl, mqttGetUrl e parseResultToConnectionParam.
- Commit 7275251b6af647294b6c42687b08942aaa0606b5. A nova execução Actions será consultada e o artefacto inspeccionado assim que terminar.

### Próximo passo
1. Reconstruir a sequência de callbacks em ha1/f0 até ao início da sessão de stream e descobrir qual classe instancia o cliente para o tipo DOWNLOAD_VOD.
2. Identificar a implementação concreta de MediaCollector que recebe MediaData nesse fluxo e se escreve os dados em ficheiro temporário/TS.
3. Seguir qualquer conversão TS→MP4 até ao chamador real, e ligar essa acção ao botão oficial de guardar/exportar a gravação SD.
4. Confirmar se o mesmo fluxo é elegível para a MC210 1.0, se depende de LAN ou suporta relay remoto, e só então implementar/testar a transferência end-to-end.

### Estado
- Confirmado por análise estática: existe um cliente HTTP de media que lê blocos de dados e entrega MediaData a MediaCollector.
- Confirmado por análise estática: existe uma camada de pre-connection que obtém parâmetros de relay por HTTP ou MQTT e converte a resposta em ConnectionParam.
- Confirmado por análise estática: há um tipo de transporte STREAM_TYPE_DOWNLOAD_VOD, separado de playback e download genérico.
- Ainda não confirmado: a UI da Reprodução da MC210 usa DOWNLOAD_VOD; identidade do collector final; persistência de bytes; MP4 integral; acesso remoto efectivo.
- Baseline MC210 Alert 0.6.0 e autenticação/notificações permanecem sem alterações.


## 12.74 — playback SD confirmado na camada IoT; distinção entre reprodução e exportação (18-12-2026)

### Run e artefacto
- Run 50329970999, commit 7275251b6af647294b6c42687b08942aaa0606b: conclusão success; os passos de extracção DEX, auditoria e publicação do artefacto terminaram com sucesso.
- Artefacto 17240969747, mc210-camera-recording-download-audit; descarregado e extraído localmente. Relatório DEX de aproximadamente 120 MB e índice de aproximadamente 25 MB.

### Evidência adicional: lista de gravações SD e reprodução VOD
- A classe fv/c consulta a câmara através de GetRecordZoneListRequest, com startTime/endTime, e extrai GetRecordZoneListResponse.getVideoOnDemandClips(). Também consulta GetDetectZoneListRequest/GetDetectZoneListResponse.getVideoOnDemandClips(). Os resultados são convertidos em intervalos de gravação/eventos com startTime, endTime e EventTriggerType.
- Este caminho pertence à API IoT da câmara (IOTRequest/SmartDevice.invoke), não à API REST CloudVideo/TapoCare. É uma evidência forte de que a lista de gravações/eventos de playback pode ser obtida directamente da câmara/serviço IoT e não depende necessariamente do catálogo CloudVideo.
- A classe de playback CVR t constrói SetStartPlaybackRequest com startTime, userId e appId; envia-o à câmara via SmartDevice.invoke. O fluxo cria TPStreamingContext com StreamType.VIDEO_ON_DEMAND, define cvrStartTime e playerId, instala MediaCollector e inicia o cliente através de mw/h.z(...). A mesma classe envia SendHeartbeatRequest e ResetPlaybackConnectionRequest com ResetType.CVR.
- O teste do utilizador após force-stop da app oficial (lista carrega e vídeo reproduz) é compatível com este caminho IoT/SD. Contudo, a correspondência exacta entre a UI «Reprodução» testada e estas classes ainda carece de observação dinâmica ou confirmação de callsite da UI.

### Distinção crítica: transferência de clip versus playback e snapshot
- O enum de stream de playback da camada camera/network é VIDEO_ON_DEMAND. Não é o enum de transporte P2P STREAM_TYPE_DOWNLOAD_VOD.
- O comando Linkie SetDownloadPlayback observado em VideoOnDemandCameraImpl é apenas um comando de controlo no método analisado; não foi demonstrada nele leitura nem escrita de bytes.
- A classe SnapshotDownloader usa StreamType.DOWNLOAD_SNAPSHOT, clientes de imagem e devolve MediaData.rawData como resultado de snapshot. Apesar de enviar SetDownloadPlaybackRequest como parte da preparação do snapshot, este fluxo não é prova de exportação de clips de vídeo.
- VideoDownloadHelper contém conversão TS→MP4, mas a pesquisa do DEX não encontrou um chamador de aplicação que ligue essa conversão ao fluxo de playback SD analisado. Não assumir que esta rotina seja a pipeline de exportação da MC210.
- O coordenador P2P ha1/f0 recebe um tipo de stream inteiro através de p(device, streamType, resolution), guarda-o em ConnectionParam e g0() constrói customParams. O ramo DOWNLOAD_VOD está previsto no código de parâmetros, mas ainda não foi localizado um chamador da aplicação que passe esse tipo ao coordenador.

### Consequências técnicas
- A via prioritária para a MC210 passa agora a ser a API IoT GetRecordZoneList/GetDetectZoneList → VideoOnDemandClip → SetStartPlayback/VIDEO_ON_DEMAND, em vez de insistir primeiro no bootstrap CloudVideo DNS.
- A lista de gravações SD e a reprodução já têm uma cadeia estática identificada; falta a cadeia independente de exportação/download integral.
- Próxima auditoria: localizar todos os callsites de SetDownloadPlayback, SetStartPlayback, GetPlaybackInfo e ha1/f0.p; identificar a classe que escolhe STREAM_TYPE_DOWNLOAD_VOD, a origem do intervalo/timestamp, o cliente que lê os bytes e o collector/writer que persiste o clip. Inspeccionar também métodos e capabilities de SD card/record download específicos da MC210.
- Não executar operações CloudVideo mutáveis nem alterar a baseline 0.6.0. Não implementar exportação com base apenas em SetDownloadPlayback ou em VIDEO_ON_DEMAND.

### Estado
- Confirmado pelo utilizador: após force-stop/reabertura, a lista Reprodução carrega e o vídeo reproduz.
- Confirmado por análise estática: GetRecordZoneList/GetDetectZoneList devolvem VideoOnDemandClip; CVR playback envia SetStartPlaybackRequest e usa VIDEO_ON_DEMAND com MediaCollector.
- Confirmado por análise estática: há um ramo separado STREAM_TYPE_DOWNLOAD_VOD no coordenador P2P, mas sem callsite de aplicação identificado.
- Ainda não confirmado: que a UI testada seja exactamente a classe CVR identificada; transferência integral de bytes; formato de saída; escrita MP4; funcionamento remoto em dados móveis.
- Baseline MC210 Alert 0.6.0, autenticação e notificações permanecem sem alterações.


## 12.75 — auditoria VOD: coordenação de relay e entrega de blocos (18-12-2026)

### Execuções e artefactos
- Run 50336377236 (workflow MC210 VOD download call-graph audit): success; artefacto 17245455561, mc210-vod-download-callgraph-audit.
- Run 50336421647 (workflow principal ampliado): success; artefacto 17245491621, mc210-camera-recording-download-audit.
- Ambos os artefactos foram descarregados e inspeccionados. A análise estática foi executada sobre o APKM 2.4.931; não foi estabelecida sessão de rede com a câmara.

### Nova evidência: coordenador de relay
- Lga1/a.a(...) instancia o coordenador Lha1/f0 quando o parâmetro de tipo de cliente recebido tem o valor 1; de seguida configura os callbacks e regista o coordenador numa tabela de sessões.
- Lha1/f0.p(device, streamType, resolution) é o ponto de entrada que recebe explicitamente o tipo de stream como inteiro e a resolução, prepara ConnectionParam e inicia a coordenação de ligação.
- Lha1/f0.v0(...) grava o streamType recebido em ConnectionParam.setStreamType(...), define playerId, cloudType, relay time, resolução e parâmetros de relay; chama g0() para compor customParams e inicia a fase de ligação.
- Lha1/f0.g0() trata metadados específicos de PLAYBACK (vodTime, eventType, faceIds, trajStartTime e playType). Para DOWNLOAD_VOD, o ramo de parâmetros é distinto e não reutiliza esses metadados de playback.
- CameraRelayHelper.buildHttpRequestParamV2(...) reconhece DOWNLOAD_VOD, configura subtipo video e deriva o tipo de stream do pedido. Assim, o protocolo está ligado a uma cadeia concreta de coordenação e pedido de URL, não é apenas uma enumeração isolada.
- Ainda falta identificar o chamador de aplicação que fornece o valor DOWNLOAD_VOD a Lha1/f0.p(...). O parâmetro de tipo de cliente que faz Lga1/a escolher Lha1/f0 é um eixo diferente do streamType; não os confundir.

### Entrega de media
- MediaStream.run() estabelece ligação pelo TPStreamingClient, chama getData() repetidamente e entrega cada MediaData ao callback MediaCollector.c(...); os estados de ligação e erros são entregues por MediaCollector.b/d(...).
- TPHttpStreamingClient.getData() lê cabeçalhos e payload binário, coloca os bytes em MediaData.rawData e preenche metadados como tipo de stream, timestamps, estado de frame/I-frame e rede. Isto identifica o ponto de entrada dos bytes no cliente.
- A auditoria ainda não localizou uma implementação concreta de MediaCollector que persista esses blocos em ficheiro, nem a associação desse collector ao fluxo DOWNLOAD_VOD. A interface de callback não é, por si, um writer.

### Próxima auditoria
- O workflow principal foi novamente alargado para seleccionar integralmente Lga1, Lz91, W91 e procurar callsites de Lga1/a.a, Lha1/f0.p, MediaCollector callbacks e setMediaCollector. Commit 96edd470d3bbcee364f03c270c26bc1c8ef26ce2; aguardar run e artefacto.
- Objectivos: encontrar quem passa DOWNLOAD_VOD ao coordenador; mapear a classe concreta que implementa MediaCollector; identificar se o callback alimenta renderer, buffer, conversor ou writer; e seguir o fluxo de exportação oficial.
- A baseline 0.6.0 permanece intocada. Não alterar autenticação, FCM ou fluxo de abertura do vídeo. Não assumir download integral nem escrever um downloader até identificar o writer e validar o protocolo com a MC210.

### Estado
- Confirmado por análise estática: há um coordenador de relay concreto que recebe streamType e inicia obtenção de ligação; o builder de URL reconhece DOWNLOAD_VOD.
- Confirmado por análise estática: TPHttpStreamingClient recebe payload binário e MediaStream encaminha blocos MediaData para MediaCollector.
- Ainda não confirmado: chamador de DOWNLOAD_VOD, collector de exportação, persistência de bytes, contentor MP4 e funcionamento remoto da transferência.


## 12.76 — auditoria de callsites VOD e classificação dos collectors (18-12-2026)

### Execução e artefacto
- Run 50339637052, commit 96edd470d3bbcee364f03c270c26bc1c8ef26ce2: conclusão success; todos os passos, incluindo a análise dos callsites DEX e inventário multimédia, terminaram com sucesso.
- Artefacto 17247801747, mc210-camera-recording-download-audit, descarregado e extraído. O índice VOD contém 4266 registos; o relatório DEX principal tem aproximadamente 120 MB.
- A análise foi estática sobre o APKM MERCUSYS 2.4.931. Não foi iniciada ligação à câmara nem executado qualquer download.

### Resultado: os callbacks encontrados não são um writer
- As classes Lmw/b, Lmw/e e Lmw/j implementam callbacks da camada MediaCollector, mas os respectivos métodos c(MediaData) encaminham os blocos para o MediaCollector instalado em TPStreamingContext. Não escrevem os blocos em ficheiro.
- Lmw/h.z(...) selecciona e gere a ligação de playback VIDEO_ON_DEMAND: considera se o dispositivo é localmente alcançável e pode usar ligação local, P2P/UPnP ou relay remoto. Esta evidência explica a arquitectura de reprodução, mas não prova que o mesmo gestor seja usado por DOWNLOAD_VOD.
- O método Lha1/f0.g0() constrói customParams diferentes para PLAYBACK e DOWNLOAD_VOD. O método Lha1/f0.p(device, streamType, resolution) recebe o streamType como argumento e encaminha-o para ConnectionParam; no índice desta execução não foi encontrado um chamador externo que demonstre a passagem do valor DOWNLOAD_VOD.
- Lga1/a.a(...) instancia Lha1/f0 quando o parâmetro de tipo de cliente é 1. Esse parâmetro escolhe a família do coordenador; não é o streamType e não identifica, por si só, um pedido de download.
- Foi encontrado Lvc1/a.d(StreamMediaData), que grava rawData num ficheiro .dump. Porém, recebe StreamMediaData da camada libtpappcommonmedia, não MediaData da cadeia TPStreamingClient/MediaStream/MediaCollector aqui analisada. Não existe evidência nesta execução que ligue esse dump writer ao DOWNLOAD_VOD; não o tratar como solução de exportação.

### Conclusão técnica
- A entrega de blocos na cadeia TPStreamingClient → MediaStream → MediaCollector está confirmada.
- As implementações de MediaCollector identificadas nesta cadeia são encaminhadores para um collector fornecido externamente; não são o destino persistente dos dados.
- Existe um writer .dump noutro subsistema de media, mas a associação ao fluxo DOWNLOAD_VOD não está demonstrada.
- Portanto, esta auditoria ainda não fecha o caminho de bytes até um ficheiro exportado. Não há base para implementar um downloader com base apenas nestes callbacks.

### Próximo passo exacto
1. Fazer uma auditoria DEX de referências cruzadas completa para o método de entrada Lha1/f0.p(...) e para a criação de Lga1/a, incluindo chamadas indirectas por interfaces, factories e wrappers.
2. Seguir todos os construtores e setters de TPStreamingContext.setMediaCollector(...) até às classes concretas que fornecem o collector; distinguir renderização, análise e gravação.
3. Inspeccionar a origem e os chamadores de Lvc1/a, bem como o fluxo libtpappcommonmedia que fornece StreamMediaData, sem assumir que é o subsistema de clips SD.
4. Identificar quem inicia STREAM_TYPE_DOWNLOAD_VOD e que metadados/timestamps alimentam o pedido; depois seguir a ligação e os bytes até ao writer/fecho do ficheiro.
5. Manter a baseline 0.6.0 e a autenticação/notificações sem alterações até haver cadeia demonstrada.

### Estado
- Confirmado por análise estática: callbacks MediaCollector encaminham MediaData, sem escrita directa em ficheiro nas implementações encontradas.
- Confirmado por análise estática: Lmw/h gere ligações de playback VIDEO_ON_DEMAND com opção local/P2P/relay remoto.
- Confirmado por análise estática: há um writer .dump para StreamMediaData noutro subsistema; relação com DOWNLOAD_VOD não demonstrada.
- Ainda não confirmado: chamador de DOWNLOAD_VOD, collector final de exportação, persistência dos bytes, contentor MP4, ligação à UI de gravações da MC210 e download remoto integral.
- Baseline MC210 Alert 0.6.0 preservada.


## 12.77 — auditoria dirigida de referências cruzadas relay/MediaCollector (18-12-2026)

### Workflow criado
- Ficheiro: `.github/workflows/mc210-vod-relay-collector-xref.yml`.
- Commit: `199c04db33846602862169763548522f3ada7e35`.
- Run: `50388372488`, job `155459411113`.
- Estado observado nesta actualização: **queued**; ainda sem passos executados nem artefacto. Não declarar a auditoria concluída.

### Âmbito da nova auditoria
- Enumerar classes que declaram implementar a interface `MediaCollector`, com os respectivos métodos.
- Recolher corpos completos dos métodos que referenciam `Lha1/f0`, `Lga1/a`, `setMediaCollector`, `STREAM_TYPE_DOWNLOAD_VOD` e `STREAM_TYPE_PLAYBACK`.
- A intenção é distinguir referências directas, adaptadores/callbacks e implementação efectiva do collector, reduzindo falsos negativos da pesquisa anterior.

### Evidência preliminar da análise do artefacto 17247801747
- O adaptador `Lha1/r.accept(Object)` chama o método estático `Lha1/f0.P(...)`; este encaminha para outro bridge sintético. Isto mostra uma cadeia de callbacks, mas ainda não identifica quem iniciou originalmente o coordenador.
- A pesquisa do índice anterior só encontra a própria definição de `Lga1/a.a(...)` como referência textual a essa classe; não foi encontrado um chamador de aplicação no conjunto de métodos seleccionados. A ausência no índice seleccionado não é prova de ausência no APK completo, pelo que a nova auditoria vai verificar o DEX integral.
- As implementações `Lmw/b`, `Lmw/e` e `Lmw/j` continuam a encaminhar `MediaData` para o collector instalado no `TPStreamingContext`; a nova auditoria vai enumerar todas as implementações declaradas da interface, sem assumir que a lista anterior era exaustiva.

### Próximo passo
Consultar o run `50388372488`; se terminar com sucesso, descarregar e analisar o artefacto. Se falhar, inspeccionar o passo exacto e corrigir o workflow antes de repetir. Preservar a baseline MC210 Alert 0.6.0 e não alterar autenticação, FCM ou encaminhamento das notificações.


## 12.78 — auditoria adicional dos pontos de entrada VOD (18-12-2026)

### Execuções
- Run 50391237791, commit 0239cd34091456935ec5261c7f5b8df89102c4ea: success; todos os passos, incluindo análise DEX e publicação do artefacto, concluídos.
- Run 50391350480, commit f0efe5f9fc061e548530015babf089c2695c3656: success; todos os passos concluídos.
- Artefactos 17268083430 e 17268337549, ambos mc210-vod-coordinator-writer-audit, descarregados e comparados.
- Os três ficheiros internos dos artefactos têm SHA-256 idêntico nas duas execuções: coordinator-writer-audit.txt, coordinator-writer-counts.json e coordinator-writer-crossrefs.json. A segunda execução não acrescentou evidência; a alteração entre commits foi apenas o timeout do workflow.
- Cada relatório selecciona 491 métodos. Contagens relevantes: Lha1/f0.p (1 ocorrência), Lha1/f0.P (1), Lha1/f0.<init> (1), Lga1/a.a (4), Lga1/c.c (1), Lga1/c.d (4), STREAM_TYPE_DOWNLOAD_VOD (5), setMediaCollector (11).

### Resultado da análise
- Lga1/a.a(...) instancia Lha1/f0 quando o terceiro argumento inteiro (tipo de cliente) é 1. Este parâmetro não é o streamType.
- Lga1/c.c(...) passa literalmente 2 como tipo de cliente, pelo que esse caminho não instancia Lha1/f0.
- Lga1/c.d(...) passa à factory um valor recebido como argumento pelo chamador. O artefacto não identifica o chamador que permitiria determinar o valor efectivo; não é possível concluir que este caminho seleccione Lha1/f0.
- Lha1/f0.p(device, streamType, resolution) encaminha o streamType para a configuração da ligação. O único chamador encontrado no relatório é a ponte sintética Lha1/r.accept(...), que delega em Lha1/f0.P(...). A origem da lambda/callback e o chamador que inicia o coordenador continuam por localizar.
- Lha1/f0.g0() mantém ramos de parâmetros distintos para PLAYBACK, DOWNLOAD e DOWNLOAD_VOD. O ramo DOWNLOAD_VOD está implementado na preparação de parâmetros, mas não foi encontrado um chamador de aplicação que prove que o selecciona para exportar gravações SD.
- A enumeração de MediaCollector e os setters de TPStreamingContext continuam sem revelar um collector de download associado ao ramo DOWNLOAD_VOD. Não foi identificado writer que persista os blocos recebidos por TPHttpStreamingClient/MediaStream neste percurso.
- Os hits genéricos de FileOutputStream, RandomAccessFile, MediaStore e MediaMuxer não constituem prova de escrita do VOD: os métodos correspondentes não foram ligados ao coordenador/collector DOWNLOAD_VOD.

### Conclusão e próximo passo
- As duas execuções são tecnicamente bem-sucedidas, mas os seus artefactos são duplicados e não fecham a cadeia de exportação.
- Permanecem por provar: caller real de Lga1/c.d, origem da lambda Lha1/r, passagem efectiva de DOWNLOAD_VOD, collector associado a esse stream e writer/fecho do ficheiro.
- Próxima auditoria deve partir dos chamadores da UI/câmara para Lga1/c.d e dos métodos de exportação/guardar da Reprodução SD, seguindo a cadeia completa até ao cliente de media e destino dos bytes. Evitar repetir uma pesquisa isolada de referências que apenas devolva os mesmos 491 métodos.
- Baseline MC210 Alert 0.6.0, autenticação e encaminhamento de notificações permanecem sem alterações. Nenhum download integral de gravação SD foi demonstrado.


## 12.79 — nova auditoria dirigida da UI SD até ao transporte (18-12-2026)

### Workflow criado e execução
- Workflow: `.github/workflows/mc210-sd-export-ui-callgraph.yml`.
- Commit de criação: 5c8cf1e71535a0281b45820e28e2ce489e5302dc.
- Commit adicional de trigger: b6d574ab56d9891a35e64caba537c516cf066fcc.
- Run: 50392305489; job 155473241130.
- Último estado consultado: `in_progress`; checkout ainda em execução. Os passos de extracção DEX, análise e upload ainda não tinham começado/concluído no último estado observado. Não declarar resultados nem sucesso antes da conclusão.

### Âmbito desta auditoria
- Analisa todos os DEX do APKM MERCUSYS 2.4.931, após validar o SHA-256 conhecido.
- Recolhe callsites exactos e corpos dos métodos que referenciam `Lga1/c.d`, `Lga1/c.c`, `Lga1/a.a`, `Lha1/f0`, a lambda `Lha1/r`, comandos Linkie VideoOnDemand, pedidos GetRecordZoneList/GetDetectZoneList, VideoOnDemandClip e MediaCollector.
- Separa os métodos candidatos de UI/playback/exportação dos callsites comprovados; recolhe também strings de interface relacionadas com reprodução, gravação, guardar/exportar e armazenamento.
- Gera artefactos separados para callsites, invocações exactas, candidatos UI, strings e resumo de contagens.
- A auditoria é estática; não envia pedidos à câmara/cloud e não altera a baseline.

### Próximo passo
Consultar o run 50392305489 até terminar. Se tiver sucesso, descarregar e analisar o artefacto, seguindo primeiro os callsites exactos de `Lga1/c.d` e os métodos da UI SD. Se falhar, consultar os logs do job, corrigir o workflow e repetir. Não assumir que os candidatos por nome/string correspondem ao caminho real sem validar as instruções de chamada.


## 12.80 — resultado da auditoria UI SD e identificação do gravador VOD (18-12-2026)

### Execução e artefacto
- Workflow `.github/workflows/mc210-sd-export-ui-callgraph.yml`, run 50392305489, job 155473241130: **success** em todos os passos.
- Artefacto 17269655707, `mc210-sd-export-ui-callgraph.zip`, descarregado e analisado.
- A auditoria percorreu 17 DEX e 819.073 métodos; identificou 181 métodos com referências-alvo, 211 invocações exactas, 37.550 métodos candidatos UI e 5.300 métodos com strings relevantes.
- Análise estática apenas; não houve pedidos à câmara/cloud nem alteração da baseline.

### Descoberta importante: a UI de playback SD tem gravação local do stream
- A classe `SdPlaybackPlayerBabyCamFragment` inicia a reprodução VOD através de `VodMediaAPI.startVodStreamDisplay2(...)` ou `startVodStreamDisplay(...)`, com parâmetros de câmara, timestamp, canal/resolução e callbacks.
- A mesma UI interage com `PlaybackVodViewModel`; o método `L()` controla a gravação do stream: verifica espaço disponível e intervalo mínimo de 1,5 s, chama `K2()` para iniciar e `N2()` para parar.
- `PlaybackVodViewModel.K2()` chama `VodMediaAPI.startRecord(playerId)`; `N2()` chama `VodMediaAPI.stopRecord(playerId)`. A implementação de `VodMediaAPI` encaminha estas operações para `VodMediaRepository.startRecord/stopRecord` ou `VodMetaRtcMediaRepository.startRecord/stopRecord`, conforme o tipo de cliente.
- `VodMediaRepository.startRecord()` chama `getClientImpl().S1()`; `stopRecord()` chama `getClientImpl().U1()`. Este é agora o ponto prioritário para identificar o writer, o contentor, a gestão de ficheiro e o destino final.
- A UI SD expõe, portanto, um mecanismo de gravação local do stream VOD que pode ser relevante para reproduzir o comportamento manual de guardar. **Ainda não está provado que este mecanismo corresponda ao botão «Download» da app MERCUSYS, nem que grave o clip original integral sem depender da reprodução em tempo real.**

### Classificação corrigida de SnapshotDownloader
- `SnapshotDownloader` não é o downloader de clips SD: o seu `TPStreamingContext` define `StreamType.DOWNLOAD_SNAPSHOT` e usa clientes `TPLocalImageStreamClient`, `TPCloudImageStreamClient` ou `TPHttpImageStreamClient` (consoante o caminho), devolvendo dados de imagem/snapshot.
- Embora construa um `SetDownloadPlaybackRequest`, isso faz parte da preparação do snapshot; não prova download de vídeo.
- A presença de `SetDownloadPlayback` no código não deve ser interpretada isoladamente como exportação de gravações SD.

### Consequências e próximo passo exacto
1. Seguir `VodMediaRepository.getClientImpl().S1()/U1()` até à implementação concreta, bem como os caminhos MetaRTC equivalentes.
2. Identificar callbacks de gravação, formato de saída, ficheiro temporário/final, MediaStore/SAF e condições de fecho/validação.
3. Seguir o botão/gesto UI que chama `PlaybackVodViewModel.L()` e confirmar se é a acção manual de gravação/exportação, distinguindo-a de snapshot e de download de clip.
4. Inspeccionar a API nativa `VodMediaAPI` e bibliotecas associadas, sem expor identificadores ou parâmetros sensíveis.
5. Depois de conhecer o writer, determinar se é possível iniciar VOD num timestamp de evento e gravar automaticamente o intervalo completo, incluindo limites de duração e dependência de playback em tempo real.

### Estado
- **Confirmado por análise estática:** UI SD inicia playback VOD e possui uma operação startRecord/stopRecord ligada ao player.
- **Confirmado por análise estática:** startRecord/stopRecord chega a métodos de implementação `S1()/U1()` do cliente de media.
- **Confirmado por análise estática:** SnapshotDownloader é fluxo de snapshot, não prova de download de clip.
- **Ainda não confirmado:** implementação concreta de S1/U1, formato/destino do ficheiro, equivalência ao botão Download, captura integral de um clip e download automático após FCM.
- Baseline MC210 Alert 0.6.0, autenticação e encaminhamento das notificações permanecem sem alterações.


## 12.81 — auditoria do writer VOD iniciada (18-12-2026)

- Novo workflow: `.github/workflows/mc210-vod-record-writer-audit.yml`.
- Commit: `f40ef2806f79cb4d7a55fa33b4cecce57f7be76c`.
- Run: `50393384636`; estado inicial consultado: **queued**.
- A auditoria selecciona as implementações `S1()/U1()` dos clientes VOD e MetaRTC, os repositórios `VodMediaRepository`/`VodMetaRtcMediaRepository`, callsites de `startRecord/stopRecord`, writers/MediaStore/MediaMuxer, strings de ficheiro e métodos nativos. Inclui inventário das bibliotecas nativas do APK.
- Objectivo imediato: identificar o destino dos bytes gravados pela função oficial de gravação do stream VOD e perceber se a operação pode ser usada para preservar automaticamente um evento SD.
- A execução é estática e não efectua pedidos à câmara/cloud. Não altera a app nem a baseline 0.6.0.
- Próximo passo: consultar o run `50393384636` até terminar; se success, descarregar e analisar `mc210-vod-record-writer-audit`; se failure, inspeccionar o passo e corrigir antes de repetir.


## 12.82 — resultados da primeira auditoria do writer VOD (18-12-2026)

### Execução
- Workflow `mc210-vod-record-writer-audit.yml`, run `50393384636`: **success**.
- Artefacto `17268787640`, `mc210-vod-record-writer-audit.zip`, descarregado e analisado.
- Verificação SHA-256 do APKM concluída; 17 DEX e 819.073 métodos analisados; 1.298 métodos seleccionados e 1.525 callsites relacionados com os termos de pesquisa.

### Evidência encontrada
- `VodMediaRepository.startRecord()` chama `VodMediaBaseRepository.getClientImpl()` e encaminha para `Lsd1/m0.S1()`; `stopRecord()` encaminha para `Lsd1/m0.U1()`.
- A implementação concreta de stream VOD `Lsd1/m0` recebe blocos binários no método `b1([B)`. Esse método entrega os bytes ao demux TS (`Lcom/tplink/libtpdemux/tsdemux/b;->H([B,I)`).
- O mesmo método contém um caminho de diagnóstico opcional, condicionado pela flag estática `Ly31/o.b`: cria um ficheiro `dump_vod_<timestamp>.ts` no directório devolvido por `k31/c.d()`, escreve os bytes recebidos e fecha o ficheiro. Este caminho está condicionado por uma flag de diagnóstico; **não é prova de exportação normal nem de ficheiro MP4 para o utilizador**.
- O método de finalização `c1()` observa o fim do stream e, quando o buffer está vazio e existe timestamp final, chama `U1()`. Outros métodos de ciclo de vida também terminam a gravação.
- A biblioteca nativa `libmediautil.so`, `libmeta-rtc-lib.so` e outras bibliotecas de media estão presentes no APK. A análise DEX não identificou métodos declarados nativos nas classes seleccionadas; isso não exclui implementação JNI noutras classes ou dentro das bibliotecas.

### Limitação crítica da primeira auditoria
- O relatório inicial não capturou os corpos dos métodos `S1()` e `U1()` de forma fiável: o filtro seleccionou alguns métodos por referências textuais indirectas, mas não exportou sistematicamente todas as declarações da classe e superclasses.
- Por isso, ainda não está demonstrado que o caminho de gravação normal escreva ficheiro, nem qual o seu destino, codec/contentor ou política de finalização. O único writer de ficheiro directamente confirmado é o dump TS condicionado por flag de diagnóstico.
- Não se deve confundir o demux de dados recebidos com a gravação persistente do clip.

### Auditoria de seguimento
- O workflow foi reforçado para exportar todos os métodos das classes concretas VOD `Lsd1/m0` e `Ljd1/l0`, todas as declarações `S1/U1` e todos os respectivos callsites, evitando o filtro textual anterior.
- Commit da correcção: `54a286390322ef061032d04f0c904af3bd703e0b`.
- A próxima execução deverá resolver se `S1/U1` controlam um writer normal, um buffer de captura ou apenas uma flag/estado de gravação.
- A baseline 0.6.0 e o código funcional da app não foram alterados.


## 12.83 — segunda auditoria do writer VOD: S1/U1 são controlos, não o writer (18-12-2026)

### Execução
- Workflow `mc210-vod-record-writer-audit.yml`, run `50394934271`: **success**.
- Artefacto `17269991957`, `mc210-vod-record-writer-audit.zip`, descarregado e analisado.
- Verificação do APKM concluída; 17 DEX e 819.073 métodos analisados. Foram exportados os corpos completos das classes `Lsd1/m0` e `Ljd1/l0`, bem como as declarações e chamadas `S1()/U1()`.

### Conclusão sobre S1/U1
- Em `Lsd1/m0`, `S1()` altera o estado observável de gravação para activo e, se o stream estiver pronto, chama `a0()` e `Q1()`; também regista «start record». `U1()` desactiva esse estado, chama `T1()`, remove observadores e regista «stop record».
- `Ljd1/l0` tem comportamento equivalente no cliente `VodStreamDisplayClient`: `S1()` activa o estado e instala observadores; `U1()` desactiva-o e remove observadores.
- Portanto, os métodos encaminhados por `VodMediaRepository.startRecord()/stopRecord()` são **controlos do ciclo de gravação**, não contêm directamente a escrita de um ficheiro. A hipótese anterior de que bastaria replicar S1/U1 para obter um MP4 fica rejeitada.
- Em `Lsd1/m0`, os dados de vídeo passam por uma fila de elementos de stream e pelo demultiplexador TS. O método `b1([B)` continua a conter apenas o dump TS opcional de diagnóstico já descrito na secção 12.82.
- A classe `Lsd1/m0` instancia e utiliza um helper `Lwc1/a` para encaminhar dados `StreamMediaData`; este helper não foi incluído na extracção integral anterior. É agora o alvo prioritário para localizar a implementação efectiva do writer e os observadores de gravação.

### Seguimento iniciado
- Commit: `0f285dfa8402189a37a8241aa80a995d733456e5`.
- O workflow foi alargado para exportar também todos os métodos de `Lwc1/a`, `Lh71/a`, `Lh71/b` e `Lhd1/b`, classes directamente relacionadas com o helper de stream e os observadores instalados por S1/U1.
- Esta auditoria continua a ser estática: não estabelece ainda se o ficheiro final é MP4, onde é guardado, se corresponde à exportação manual integral nem se pode ser iniciado automaticamente após FCM.
- Baseline MC210 Alert 0.6.0, autenticação e encaminhamento das notificações permanecem sem alterações.


## 12.84 — auditoria do helper de stream VOD e selecção do sink (18-12-2026)

### Execução e evidência
- Workflow `mc210-vod-record-writer-audit.yml`, run `50395775601`: **success**.
- Artefacto `17269444640`, descarregado e analisado; 17 DEX e 819.073 métodos.
- A classe `Lwc1/a` é criada pelo cliente `Ljd1/l0` e recebe o callback `Lyc1/b`.
- `Lwc1/a.g(StreamMediaData)` encaminha cada bloco para `Lad1/b.b(StreamMediaData)`. O método `f(AudioFrame)` converte o frame para `StreamMediaData` e usa o mesmo sink.
- `Lwc1/a` cria uma implementação concreta `Lwc1/b` e instala nela os callbacks/progress listener. Assim, `Lwc1/a` é um adaptador/gestor de sink; não é o writer final.
- `Lh71/a` e `Lh71/b` são apenas adaptadores de callback para `recordStart()` e `recordStop()`, não gravadores.
- A auditoria anterior exportava `Lwc1/a`, mas não o sink `Lwc1/b` nem as classes que implementam `Lad1/b`; por isso não podia revelar o destino dos bytes.

### Seguimento
- Commit: `602dc109093760db123f2cb7028b3f0d2c610699`.
- Run: `50396468650` (em fila no momento do registo).
- A selecção do workflow foi corrigida para incluir `Lwc1/b`, a interface `Lad1/b` e todas as classes DEX que declaram implementar essa interface.
- Próximo objectivo: identificar o writer concreto, formato, caminho de saída, callbacks de fecho e se o sink é usado pelo fluxo de exportação SD manual.
- Não há ainda prova de MP4 integral nem de download automático após FCM. Baseline 0.6.0 e autenticação permanecem intactas.


## 12.85 — identificação do sink VOD e expansão para os componentes de codificação (18-12-2026)

### Resultado da auditoria anterior
- Run `50396468650`: **success**; artefacto `17271255637`, `mc210-vod-record-writer-audit.zip`, descarregado e analisado.
- A extracção passou a incluir a implementação concreta `Lwc1/b` e as classes que declaram implementar `Lad1/b`.
- `Lwc1/a` instancia `Lwc1/b`, guarda-o através da interface `Lad1/b` e encaminha para ele os blocos `StreamMediaData` e frames de áudio convertidos para esse tipo.
- `Lwc1/b.b(StreamMediaData)` encaminha os dados para três componentes: `Lcd1/g.s(...)`, `Lzc1/b.u(...)` e `Lzc1/e.y(...)`. A variante `c(StreamMediaData, boolean)` usa a mesma estrutura, chamando `Lzc1/e.z(...)` no terceiro ramo.
- `Lwc1/b` também gere ciclo de vida, flush, destruição, estado de codificação e callbacks. Não contém chamadas directas a `FileOutputStream`, `RandomAccessFile`, `MediaStore` ou `MediaMuxer` nos métodos extraídos. Assim, **não é ainda o writer final**; é um coordenador/adaptador de processamento de media.
- A evidência aponta agora para os componentes internos de codificação/muxing e respectivas dependências. A mera presença de bibliotecas nativas no APK não permite atribuir-lhes a escrita do ficheiro.

### Auditoria de seguimento
- O workflow foi alargado para percorrer os alvos de invocação directos de todas as classes-semente do sink, exportando todos os métodos das classes dependentes e um índice explícito das dependências.
- Commit: `c88e71e1a45323d97367043227fa59ed1b7d0c82`.
- Run: `50397438152`, estado **queued** no momento deste registo.
- [Acompanhar a execução](https://github.com/sergilva/MC210-Alert-Research/actions/runs/50397438152).

### Próximo critério de prova
1. Localizar no grafo dependente chamadas concretas a APIs de ficheiro, MediaMuxer, MediaStore, ContentResolver ou JNI.
2. Seguir os callbacks de início, flush, fim e erro até ao destino persistente.
3. Distinguir o ficheiro de gravação de eventuais buffers, dumps de diagnóstico e transcodificações temporárias.
4. Só depois seguir o chamador UI e confirmar se este caminho é o botão de exportação SD e se pode preservar o intervalo completo de um evento.

A análise permanece estática; não foram feitos pedidos à câmara/cloud nem alterações à app. A baseline funcional MC210 Alert 0.6.0 e o fluxo de autenticação/notificações permanecem intactos.


## 12.86 — descoberta do pipeline de produção MP4 no sink VOD (18-12-2026)

### Execução e artefacto
- Run `50397438152`: **success**; artefacto `17271526504`, `mc210-vod-record-writer-audit.zip`, descarregado e analisado.
- A auditoria exportou as classes dependentes do sink `Lwc1/b`, incluindo `Lzc1/e`, e confirmou a cadeia de chamadas.

### Cadeia de media identificada
- `Lwc1/b.q()` instancia `Lzc1/e` em modos de gravação aplicáveis.
- `Lwc1/b.b(StreamMediaData)` encaminha blocos para `Lzc1/e.y(StreamMediaData)` (além dos ramos auxiliares de processamento).
- `Lzc1/e` gere fila de media, timestamps, buffers e o ciclo de codificação/muxing. O método de execução prepara um nome de ficheiro com extensão `.mp4`, instancia `Lt71/a` com esse caminho e, na finalização, chama o método de fecho do muxer.
- O caminho de output é construído com helpers `Lk31/c` e inclui a raiz de armazenamento externo obtida através de `Environment.getExternalStorageDirectory()`. A análise do método de path e do wrapper `Lt71/a` ainda precisa de confirmar o subdirectório, o nome exacto e a API de muxing usada na versão concreta.
- `Lzc1/e` comunica progresso por `Lyc1/a.recordProgress(...)` e sucesso/erro por callbacks `Lyc1/a.c(...)` / `Lyc1/a.d(...)`. A semântica integral desses parâmetros e a persistência/URI final ainda carecem de extracção focada.
- Esta evidência demonstra um pipeline de gravação MP4 ligado ao sink VOD; não demonstra ainda que seja a exportação manual do botão «Download», nem que o fluxo produza automaticamente o intervalo integral do evento sem playback em tempo real.

### Auditoria de confirmação
- O workflow foi actualizado para incluir explicitamente `Lt71/a`, `Lk31/c`, `Lyc1/a`, `La41/a`, `Lxc1/a` e helpers relacionados, para confirmar muxer, path e callbacks.
- Commit: `004f1ace31c12504c4f13bc57700f5eae8be8cd9`.
- Run: `50398214563`, **in_progress** no momento deste registo.
- [Acompanhar a execução](https://github.com/sergilva/MC210-Alert-Research/actions/runs/50398214563).

### Próximos passos
1. Confirmar se `Lt71/a` usa `MediaMuxer` e como inicia tracks, escreve amostras e finaliza o MP4.
2. Extrair o path completo e o nome final, bem como eventual cópia/publicação em MediaStore ou ContentResolver.
3. Seguir os callbacks de sucesso e erro até à UI e verificar se correspondem ao gesto manual de gravação/exportação.
4. Correlacionar o controlo de gravação com o início/fim do VOD e determinar se o clip pode ser capturado integralmente a partir do timestamp da notificação.

Análise estática apenas; sem pedidos à câmara/cloud e sem alterações à baseline funcional 0.6.0.

## 12.87 — confirmação do muxer MP4, destino e callbacks da gravação VOD (18-12-2026)

### Execução e artefacto
- Workflow `mc210-vod-record-writer-audit.yml`, run `50398214563`: **success**; job `155493580056`, todos os passos concluídos.
- Commit analisado: `004f1ace31c12504c4f13bc57700f5eae8be8cd9`.
- Artefacto `17271267553`, `mc210-vod-record-writer-audit.zip`, descarregado e inspeccionado.
- A análise percorreu 17 DEX e 819.073 métodos; exportou os corpos integrais dos componentes do writer e dependências relevantes.

### Writer MP4 confirmado
- `Lt71/a.<init>(String)` instancia `android.media.MediaMuxer(path, 0)`, isto é, o contentor MP4.
- `Lt71/a.a(MediaFormat)` e `b(MediaFormat)` adicionam as faixas de áudio e vídeo com `MediaMuxer.addTrack`.
- `Lt71/a.c()` inicia o muxer; `e(ByteBuffer, BufferInfo)` e `g(ByteBuffer, BufferInfo)` encaminham áudio e vídeo para `writeSampleData`; `d()` chama `stop()` e `release()`.
- Em `Lzc1/e`, o worker `w()` constrói o caminho e cria `Lt71/a`; a fila de `StreamMediaData` é consumida, os dados são codificados e entregues ao muxer, e a finalização fecha o MP4. Não é uma simples cópia/concatenação de segmentos.

### Destino e nome do ficheiro
- `Lk31/c.l()` obtém `Application.getExternalFilesDir(null)`.
- `Lk31/c.m()` cria/resolve o subdirectório `memory`; `Lk31/c.n()` cria/resolve `memory/tmp`.
- `Lzc1/e.w()` cria o ficheiro em `getExternalFilesDir(null)/memory/tmp/<timestamp-em-milisegundos>.mp4`; se necessário, prepara também um nome alternativo com sufixo numérico.
- Trata-se de armazenamento externo **específico da aplicação**, não de uma publicação directa em `DCIM`, galeria ou MediaStore. O ficheiro poderá não ser visível ao utilizador como vídeo normal sem uma etapa adicional de publicação/cópia controlada.
- O caminho não deve ser confundido com o directório de dump TS de diagnóstico `dump_video`.

### Callbacks e ciclo de vida
- `Lzc1/e.w()` comunica progresso por `Lyc1/a.recordProgress(...)` e encaminha sucesso por `Lyc1/a.c(...)`; os ramos de erro usam `Lyc1/a.d(...)`.
- `Lwc1/a` é o adaptador que implementa/encaminha os callbacks do sink: recebe o progresso e os resultados e encaminha-os para o callback superior `Lyc1/b`. O método `Lwc1/a.g(StreamMediaData)` entrega blocos ao sink `Lad1/b`; `f(AudioFrame)` converte e encaminha áudio.
- A ligação do callback final à UI e a semântica exacta dos parâmetros de sucesso (path/identificador/estado) ainda precisam de ser seguidas até ao ViewModel/Fragment.
- A auditoria confirma o writer e o destino interno do MP4, mas não demonstra que o ficheiro corresponda ao clip original integral, nem que seja o mecanismo do botão «Download».

### Próximo passo
1. Seguir os callbacks `Lyc1/a` → `Lwc1/a` → `Lyc1/b` até à implementação concreta e identificar quem recebe/expõe o caminho MP4.
2. Seguir `PlaybackVodViewModel.L()/K2()/N2()` e os respectivos callsites da UI, confirmando o gesto que activa a gravação e os limites temporais.
3. Determinar se o stream VOD é reproduzido em tempo real e se a gravação só captura o período entre start/stop; não assumir que recupera o clip completo retroactivamente.
4. Avaliar uma implementação independente que invoque o protocolo/playback oficial e controle o writer, mantendo o baseline 0.6.0 intacto.

### Estado
- **Confirmado por análise estática:** writer MP4 com MediaMuxer, faixas de áudio/vídeo, escrita de amostras e finalização.
- **Confirmado por análise estática:** caminho interno `getExternalFilesDir(null)/memory/tmp/<timestamp>.mp4`.
- **Ainda por provar:** equivalência ao botão Download, ligação completa dos callbacks à UI, captura integral do clip, acesso automático ao VOD a partir da notificação FCM e publicação em DCIM.
- Nenhum pedido à câmara/cloud foi efectuado nesta auditoria. Baseline MC210 Alert 0.6.0, autenticação e FCM permanecem sem alterações.

## 12.88 — ligação do writer ao cliente de playback e auditoria dos callbacks da UI (18-12-2026)

### Evidência adicional do artefacto 17271267553
- O construtor de `Ljd1/l0` (`VodStreamDisplayClient`) cria `Lwc1/a` e regista a própria instância como callback `Lyc1/b` através de `Lwc1/a.m(...)`.
- O callback de sucesso `Lwc1/a.c(...)` é encaminhado para `Lyc1/b.h(path, ...)`; no cliente concreto, `Ljd1/l0.h(String,String,int)` calcula a duração do ficheiro com `MediaMetadataRetriever` e prepara uma mensagem com `RecordDuration` e `RecordFileUri`.
- O handler `Ljd1/l0$a.handleMessage` trata a mensagem de conclusão e encaminha os dados para a lista de observadores do cliente através de um adaptador `Ljd1/k0`. A implementação final desse adaptador e a ligação ao observador da UI ainda serão confirmadas pela auditoria seguinte.
- O callback de progresso `Ljd1/l0.l(long,int)` publica `RecordTime`; o handler actualiza o progresso observável. Os callbacks de erro são encaminhados por `Ljd1/l0.a(...)`.
- `Ljd1/l0.S1()` e `U1()` activam/desactivam o estado de gravação do cliente, enquanto `PlaybackVodViewModel.K2()/N2()` chamam `VodMediaAPI.startRecord()/stopRecord()`. Os callsites UI de `PlaybackVodViewModel.L()` já foram identificados em Fragments de playback SD, incluindo `SdPlaybackPlayerBabyCamFragment`.
- Esta cadeia liga o writer MP4 ao cliente de reprodução VOD e ao mecanismo de gravação controlado pela UI. Ainda não prova que o gesto seja o botão de download de um clip histórico integral: o MP4 é composto a partir dos frames recebidos enquanto a gravação está activa.

### Nova auditoria de seguimento
- Workflow criado: `.github/workflows/mc210-vod-ui-callback-chain-audit.yml`.
- Commit: `4e22ce99b960fc481ee3ea61df3b12e237aa1575`.
- Run: `50399186342`, estado **queued** no último estado consultado.
- Âmbito: enumerar implementações das interfaces de callback `bd1/d` e `Lyc1/b`, extrair os corpos de `Ljd1/l0`, handler/adaptadores, `PlaybackVodViewModel`, `SdPlaybackPlayerBabyCamFragment` e API/repositório VOD; recolher callsites de `RecordFileUri`, `recordSuccess`, `startRecord` e `stopRecord`.
- [Acompanhar a execução](https://github.com/sergilva/MC210-Alert-Research/actions/runs/50399186342).

### Próximo critério
1. Confirmar qual classe da aplicação implementa o observador `bd1/d` e recebe `recordSuccess(duration, fileUri)`.
2. Seguir esse callback até ao ViewModel/Fragment, identificando o controlo UI que mostra/usa o ficheiro.
3. Determinar se o URI é interno, se há publicação/cópia posterior para a galeria e se a gravação é apenas o intervalo de tempo entre start/stop.
4. Com a cadeia fechada, avaliar se o protocolo VOD permite começar no timestamp do evento e recolher o intervalo completo sem depender da reprodução manual.

A execução é estática e não envia pedidos à câmara/cloud. Baseline 0.6.0, autenticação e FCM permanecem inalterados.

## 12.89 — callback final VOD e distinção entre gravação manual e exportação de clip SD (18-12-2026)

### Auditoria concluída
- Workflow `mc210-vod-ui-callback-chain-audit.yml`, run `50399186342`: **success**.
- Artefacto `17272681884`, `mc210-vod-ui-callback-chain-audit.zip`; SHA-256 `5531e6b4b5068b4a425ad52701115f100757f61f6eac6a64167a6f3273008863`.
- 17 DEX, 819.073 métodos analisados, 25 classes-alvo, 12 implementações de callbacks, 1.459 métodos extraídos, 190 callsites e 259 métodos seleccionados.

### Callback VOD ligado ao ViewModel
- `Ljd1/l0` implementa `Lyc1/b`; o seu `Lwc1/a` é criado no construtor e recebe `m(this)`, ligando o sink de gravação ao cliente VOD.
- Quando o writer termina, `Ljd1/l0.h(path,...)` calcula a duração, coloca `RecordDuration` e `RecordFileUri` numa mensagem e envia-a ao Handler principal.
- O Handler cria um evento `Ljd1/k0(duration,path)` e notifica os listeners registados. O callback de sucesso `Lyc1/b.h(...) ` não é, por si, a publicação na galeria.
- Em paralelo, o ViewModel da reprodução normal `PlaybackVodViewModel` tem callback próprio `PlaybackVodViewModel$b.recordSuccess(code,path)`; o callback valida o path e segue um fluxo Rx para tratamento do ficheiro. É necessário seguir os helpers e o consumidor para determinar publicação e destino final.

### Distinção crítica da interface SD
- Em `SdPlaybackPlayerBabyCamFragment.Jf(View)`, o identificador `tool_video` conduz ao bloco que chama `PlaybackVodViewModel.L()`.
- `PlaybackVodViewModel.L()` alterna a gravação: verifica espaço livre, aplica intervalo mínimo de 1,5 s e chama `K2()`/ `N2()`; estes chamam `VodMediaAPI.startRecord(device)` e `stopRecord(device)`.
- Isto identifica o controlo **gravar vídeo manualmente durante a reprodução**. O MP4 contém o intervalo em que a gravação esteve activa; não é prova de que se obtenha o clip SD original integral.
- O controlo distinto `tool_clip` segue outro ramo em `SdPlaybackPlayerBabyCamFragment.Jf`: chama `PlayBackControlViewModel.h8()` e, conforme validações, `Fg()`. Não chama `PlaybackVodViewModel.L()` nem `VodMediaAPI.startRecord/stopRecord`.
- Assim, fica excluída a equivalência simplista entre o writer MP4 identificado e a função de exportação/download do clip SD. A próxima investigação deve seguir `tool_clip`/ `h8()`/ `Fg()` como fluxo independente.

### Próxima auditoria
- Criar uma auditoria DEX focada no callgraph de `tool_clip`, `PlayBackControlViewModel.h8()`, `SdPlaybackPlayerBabyCamFragment.Fg()`, ViewModels de clip e qualquer API de export/download, incluindo os consumidores de ficheiros/URIs e strings de erro/estado.
- Determinar se o clip é exportado directamente da câmara (P2P/relay/SD), se é uma captura limitada pelo player, e se existe API oficial para obter o ficheiro integral por timestamp/evento.
- Não alterar baseline 0.6.0, autenticação ou FCM. Não executar pedidos mutáveis à cloud nem comandos de alteração da câmara.

### Estado
- **Confirmado:** a pipeline MP4 está ligada à gravação manual do stream VOD no playback SD.
- **Confirmado:** a acção UI `tool_clip` é um fluxo diferente e ainda não auditado por completo.
- **Não confirmado:** download automático do clip original, correlação do timestamp FCM com o identificador/intervalo de clip, publicação do ficheiro em DCIM.

## 12.90 — início da auditoria independente do fluxo «tool_clip» (18-12-2026)

- A leitura do método `SdPlaybackPlayerBabyCamFragment.Jf(View)` confirmou que o ramo `tool_clip` é independente do ramo `tool_video`:
  - `tool_video` chama `PlaybackVodViewModel.L()`, que inicia/termina gravação local do stream VOD via `VodMediaAPI.startRecord/stopRecord`.
  - `tool_clip` chama `PlayBackControlViewModel.h8()` e, após validações, `SdPlaybackPlayerBabyCamFragment.Fg()`; não chama o writer VOD `Lzc1/e` nem `startRecord/stopRecord`.
  - Se a validação do dispositivo falhar, o UI apresenta a mensagem `play_back_download_video_only_local`, indicando que a função é restrita a uso local neste caminho.
- Esta separação impede usar o MP4 da gravação manual como prova de exportação do clip original da câmara. A via prioritária para download integral deve agora ser o callgraph de `tool_clip`.
- Workflow criado: `.github/workflows/mc210-sd-clip-export-callgraph-audit.yml`.
- Commit: `3e3efb07bccc0ec4dbf41db266291939b3b1c130`.
- Run: `50399850926`, **queued** na última consulta.
- A auditoria percorre 17 DEX, extrai integralmente classes Playback/Clip/Download e callsites relacionados com `tool_clip`, `h8()`, `Fg()`, API VOD, `DOWNLOAD_VOD`, transferência de ficheiros, MediaStore e FileProvider.
- [Acompanhar a execução](https://github.com/sergilva/MC210-Alert-Research/actions/runs/50399850926).

### Próximo passo
- Ler o resultado do callgraph; seguir `h8()` e `Fg()` até à implementação que recebe ou transfere o clip, incluindo protocolo de câmara, timestamps, formato e publicação.
- Distinguir se o caminho é uma exportação local condicionada a Wi-Fi/LAN, uma transferência P2P/relay ou um fluxo de gravação do player.
- Não activar comandos mutáveis, não assumir disponibilidade remota e não alterar baseline 0.6.0.
