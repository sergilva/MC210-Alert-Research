# MC210 Alert 0.9.0 — requisitos corrigidos e arquitectura de download directo

Data: 2026-12-16  
Branch: `feature/direct-cloud-download-0.9.0`  
Base experimental: `feature/automatic-download-reconstruction-0.8.0`

## 1. Objectivo único

Ao receber uma notificação de movimento/pessoa da MERCUSYS MC210, a MC210 Alert deve descarregar automaticamente a gravação SD que corresponde ao evento e preservá-la no telefone, sem qualquer acção manual do utilizador.

O resultado final exigido é o MP4 no álbum do Pixel, no mesmo destino usado pela exportação manual da MERCUSYS: `DCIM/Halo`.

Não é requisito copiar o MP4 para `DCIM/MC210`. Essa cópia é redundante e deve ser removida da arquitectura final.

O resultado só pode ser considerado concluído quando:
1. o evento exacto for correlacionado com a gravação certa;
2. a transferência integral terminar;
3. o MP4 final for publicado em `DCIM/Halo`;
4. o ficheiro passar validações de contentor/duração/tamanho;
5. o estado de sucesso ficar registado de forma persistente.

Um MP4 temporário, parcial ou ainda existente apenas na área privada da MERCUSYS não conta como preservação concluída.

## 2. O fluxo manual oficial tem duas operações

A FAQ oficial MERCUSYS 1180 distingue claramente:

- Download do evento SD para a aplicação MERCUSYS, onde fica temporariamente disponível para reprodução local.
- Exportação posterior desse vídeo da área `Playback & Download > Download` para o álbum do telefone.

Fonte oficial: https://www.mercusys.com/cac/faq-1180/ (secções “SD card recordings” e “How to export videos to the phone”).

Portanto, accionar o botão `tool_clip` do leitor não basta, por si só, para provar que o vídeo chegou a `DCIM/Halo`. A 0.8.0 automatiza uma acção do leitor, mas ainda não demonstrou nem a transferência completa nem a segunda fase de exportação para o álbum.

O mecanismo final tem de reproduzir a sequência completa de obtenção e publicação do MP4, e não observar uma cópia posterior.

Nota: a FAQ pública descreve a descarga SD com o telefone na mesma Wi-Fi. O utilizador confirmou no Pixel 10 Pro que, na sua instalação actual da MERCUSYS 2.4.931, consegue reproduzir e descarregar gravações por dados móveis. Para a configuração concreta, esse teste real prevalece sobre a limitação genérica descrita na FAQ, mas a diferença deve ser registada.

## 3. Requisito de execução com ecrã bloqueado

A aplicação tem de continuar a tratar o evento quando:
- está fora das aplicações recentes;
- o Pixel está em segundo plano;
- o ecrã está desligado;
- o Pixel apresenta ecrã de bloqueio seguro.

Não é aceitável que o mecanismo principal dependa de abrir uma Activity da MERCUSYS e simular toques com Acessibilidade. Essa abordagem falha o requisito de bloqueio seguro e está sujeita às regras Android de Background Activity Launch.

Android 15+ exige que o criador de um PendingIntent que tenha target SDK 35+ delegue explicitamente os privilégios BAL, salvo excepções. A aplicação que envia o token não consegue alterar retroactivamente as opções com que a MERCUSYS o criou. A MERCUSYS 2.4.931 declara target SDK 36 no Manifest auditado; a auditoria DEX de criação de PendingIntent está em curso.

A API KeyguardManager confirma também que, se o ecrã de bloqueio for seguro e o dispositivo não estiver num estado de confiança, pedir a sua dispensa apresenta a interface para o utilizador introduzir as credenciais. A MC210 Alert não pode, nem deve, contornar o PIN/padrão/biometria.

Referências:
- https://developer.android.com/guide/components/activities/secure-bal
- https://developer.android.com/reference/android/app/KeyguardManager

Consequência arquitectural: o download tem de ser executado por código próprio da MC210 Alert, em serviço de transferência em segundo plano, sem lançar nem manipular a interface MERCUSYS. O bloqueio do ecrã deixa de ser uma dependência de UI; não se promete, porém, imunidade absoluta a force-stop, perda de rede, encerramento pelo utilizador, reinício ou políticas energéticas do Android.

## 4. Arquitectura prioritária: cliente de download independente

O cliente independente deve implementar o equivalente funcional do mecanismo oficial:
1. receber/normalizar a notificação e persistir o instante do evento;
2. autenticar por sessão cloud própria, iniciada pelo titular da conta e armazenada no Android Keystore;
3. resolver o dispositivo e a gravação exacta a partir do instante do evento e da resposta de Playback/DetectionList;
4. criar o pedido de download da gravação SD;
5. negociar e consumir o transporte de stream usado pelo dispositivo;
6. descodificar/desmuxar o fluxo e produzir MP4;
7. publicar atomicamente o MP4 em `DCIM/Halo`;
8. verificar e registar o resultado, com re-tentativas e fila persistente.

Não extrair do sandbox da MERCUSYS passwords, tokens, cookies, chaves ou bases de dados privadas. Não depender de Activities não exportadas, reflection, nem de Accessibility para iniciar ou concluir a transferência. A autenticação tem de decorrer de um fluxo de login próprio e autorizado, ou de um SDK/API oficial se existir.

O protocolo já identificado no APK MERCUSYS 2.4.931 inclui:
- `DetectionList` / `SnapshotPlaybackItem` para descobrir o ficheiro;
- `SnapshotBean` → `DownloadBean` → `VideoDownloadManager` no mecanismo manual;
- `GetDownloadRequest` / `GetDownloadResponse`;
- `VideoStreamConnection`, Digest, negociação de cifragem/HMAC e stream MPEG-TS;
- remux para MP4.

Ainda falta obter uma sessão cloud/relay independente e validar a compatibilidade em execução com a MC210 concreta.

## 5. Nova pista técnica: protocolo cloud Tapo/TP-Link

Foi identificada a biblioteca pública OnTapo (PyPI 0.1.0; repositório noriellecruz/ontapo), que implementa login de conta TP-Link com MFA, descoberta de câmaras, pesquisa de gravações SD e download por cloud relay sem acesso à LAN.

- Página: https://pypi.org/project/ontapo/
- Repositório: https://github.com/noriellecruz/ontapo

O projecto foi validado pelos seus autores em duas câmaras Tapo (C216 e TC65), incluindo download SD por cloud relay; não foi testado na MERCUSYS MC210. O próprio autor declara que o protocolo é não documentado, reverse-engineered, sem garantia, e que o projecto não deve ser usado como dependência para alarmes ou preservação de prova.

Logo, OnTapo é uma pista de investigação para comparar endpoints, autenticação cloud, passthrough e relay com o APK MERCUSYS; não é uma dependência pronta nem uma prova de compatibilidade da MC210.

A primeira validação deve ser read-only: login próprio, descoberta do dispositivo, estado/capacidades do SD e listagem de gravações. Só depois de confirmar a MC210 e o mesmo ficheiro/evento deve ser tentado o download.

## 6. Execução em segundo plano

Quando houver uma sessão própria e um downloader independente, o trabalho de rede deve correr num serviço de transferência em primeiro plano ou mecanismo Android equivalente, com:
- tipo de serviço apropriado para data sync;
- notificação persistente de transferência;
- fila persistente de eventos;
- controlo de concorrência (uma transferência SD por câmara de cada vez);
- retry/backoff para gravação ainda não pronta, relay ocupado ou falhas transitórias;
- pedido ao utilizador para excluir a aplicação de optimizações agressivas da bateria, quando necessário;
- recuperação após processo morto/reinício, sem repetir ou perder eventos.

Os limites Android para iniciar foreground services a partir do background e os timeouts dos tipos de serviço têm de ser respeitados. O requisito significa não depender da interface/estado do ecrã; não significa contornar as protecções do sistema operativo.

Referências:
- https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- https://developer.android.com/develop/background-work/services/fgs/service-types

## 7. Critérios de aceitação

A versão só será considerada funcional quando, no Pixel 10 Pro:
- a detecção gerar uma tentativa de download sem abrir a MERCUSYS;
- funcionar com dados móveis;
- funcionar com a aplicação removida das recentes;
- funcionar com o ecrã desligado e o bloqueio seguro activo;
- descarregar o ficheiro correspondente ao evento, não um clip próximo;
- publicar o MP4 em `DCIM/Halo`, sem cópia intermédia para outra pasta;
- sobreviver a falhas de rede e repetir sem criar ficheiros duplicados;
- assinalar conclusão apenas depois de o ficheiro final estar integral e verificável.

Para a finalidade probatória, manter o original sem re-encode, preservar timestamps/metadados úteis, registar hash SHA-256 e não substituir silenciosamente ficheiros existentes.

## 8. Estado das versões

- 0.6.0: referência validada para notificação e abertura manual da gravação.
- 0.7.0: experiência de cópia de MP4 já exportados; não é downloader.
- 0.8.0: experiência de accionamento do botão de download da interface MERCUSYS por Acessibilidade. Build validado; não satisfaz o requisito de ecrã seguro e não demonstra exportação completa para `DCIM/Halo`.
- 0.9.0: nova linha de desenvolvimento para downloader independente, iniciado por evento e sem dependência de UI.

A 0.8.0 fica preservada para comparação; não é a base arquitectural da solução final.


## 9. MERCUSYS-owned cloud stack and relay headers — new static evidence (2026-12-16)

A second whole-DEX audit of MERCUSYS 2.4.931 confirms that the APK includes the TP-Link cloud account and device-service stack used for its own cloud sessions:

- `AccountV2Api.loginByAccount` is called by `com.tplink.libtpnetwork.TPCloudNetwork.repository.TCAccountRepository.o0`.
- `AccountV2Api.checkMFACodeAndLogin` is called by the cloud account repository MFA path.
- Login result handling reads `appServerUrl`, `appServerUrlV2`, token, refresh token and region fields.
- `ThingCloudRepository` uses the `passthrough` service over `/v1/things/{thingName}/services-sync`.
- The cloud camera Method catalogue includes `searchDateWithVideo` and `searchVideoOfDay`.
- `SimpleCipcClient.e()` returns `/v2/relay/request`.
- `SimpleCipcClient.d()` builds relay headers including `Authorization`, `X-Source`, `X-Brand`, `X-Ca-Type` and `X-Client-Id`.
- `X-Ca-Type` is selected as `mercusys-self` when `Ly31/m.g()` is true, otherwise `cloud-self`.
- The CIPC hostname selector `Ly31/y.b(region, env)` includes APS, EUW and USE regions, with separate beta/production endpoints.

This gives a concrete provider-specific relay variation to check against OnTapo. It does **not** yet prove that the relay's returned session parameters or its download stream are identical to the Tapo implementation, and does not prove that the user's account can be authenticated outside MERCUSYS.

## 10. Caution: OnTapo is a protocol reference, not an evidence-preservation dependency

The upstream OnTapo README explicitly labels the client educational/research-only, unofficial, reverse-engineered and without warranty; it specifically advises against depending on it for security, alarms or evidence. Its live tests cover Tapo C216 and TC65, not the MC210.

We will therefore use its source to compare protocol structure only. No package/dependency will be embedded in the Android app. MC210 compatibility must be established against the MERCUSYS APK and then verified live on the user's own camera/account before any automatic-preservation claim is made.

## 11. Export helper clarification

Static code shows that `r71.g.Y/w` can copy a completed local file into `DCIM/Halo` and register it in MediaStore. The helper is real. However, the current static direct-caller trace has not established that the manual playback download button is the caller of this helper. The independent downloader does not need to use the MERCUSYS helper: it should stream to a pending MediaStore item under `DCIM/Halo` and publish only after validation.
