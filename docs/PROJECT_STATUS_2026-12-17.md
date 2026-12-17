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
