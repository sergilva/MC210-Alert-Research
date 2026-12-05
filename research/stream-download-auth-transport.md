# MC210 Alert — análise do transporte de download (MERCUSYS 2.4.931)

Data: 2026-12-05  
Base analisada: `base.apk`, pacote `com.mercusys.halo`, descompilação JADX 1.5.7.

## Estado da análise e limitação da descompilação integral

O workflow `Decompile MERCUSYS base.apk (JADX 1.5.7)` chegou a 75 058 / 83 158 classes (90%) e terminou com `java.lang.OutOfMemoryError`. O artefacto parcial contém os fontes produzidos até esse ponto. A classe `i41.c` (StreamConnection), que não estava no artefacto parcial, foi posteriormente descompilada isoladamente a partir de `classes5.dex` com JADX 1.5.7.

Isto é uma descompilação dirigida, não uma descompilação integral concluída.

## 1. Cadeia de download confirmada

- `pc1.g0` é `VideoDownLoader`; escolhe `pc1.f0` (`VideoDataFetcher`) ou `pc1.j` consoante o tipo de câmara.
- `pc1.f0` consome os dados recebidos e passa-os ao demuxer TS.
- `rc1.b` é `VideoStreamConnection`, implementa a ligação e leitura de dados para `StatStreamType.DOWNLOAD_VIDEO`.
- `rc1.b` estende `i41.c` (`StreamConnection`), a classe-base comum que gere parâmetros de ligação, autenticação, negociação de cifragem e descodificação dos blocos.
- O protocolo de controlo usa `GetDownloadRequest` / `GetDownloadParams`; a resposta `GetDownloadResponse` inclui `session_id`, `range`, `image_list` e `seq_image_lens`.
- A classe `GetDownloadParams` define os campos JSON: `audio_config`, `dev_id`, `mac`, `client_id`, `end_time`, `event_type`, `file_id`, `media_type`, `player_id`, `range`, `splmom_snap_id`, `start_time`, `channels` e `streams`.

## 2. Estabelecimento da ligação

A classe `qc1.c` (`VideoConnectionManager`) gere as opções de conectividade. Os tipos identificados no SDK são:

- `16`: P2P;
- `0`: Relay;
- `17`: UPnP;
- `256`: Local.

O método `qc1.c.l(deviceId, WifiCameraParam, AudioConfig)` consulta as capacidades/estado do dispositivo e decide quais as vias a tentar. O método `k(...)` pode iniciar tentativas P2P e Relay; os callbacks guardam o `NatBean` obtido e notificam o gestor de ligações. A disponibilidade de P2P/Relay depende de condições e flags auxiliares (incluindo `c31.a.u/v()`, `h31.c.*`, `jb1.c.*`); não se pode concluir só pelo código que a MC210 concreta usará P2P ou Relay.

A ligação de dados é criada em `i41.c.s(...)`:
- para tipos 0 e 16, usa `ConnectParameter("TCP")`;
- para tipo 17, usa TLS 1.2 com cipher suite PSK `TLS_ECDHE_PSK_WITH_AES_128_CBC_SHA`;
- para outros tipos, consulta a configuração de segurança do dispositivo e prepara o `ConnectParameter` correspondente.

O cliente de transporte é `eb1.a` (`HttpMediaClient`). No modo TCP abre um socket para o endereço/porta fornecidos pelo `NatBean`; no modo PSK cria socket TLS com os parâmetros PSK. O fluxo usa um protocolo HTTP/1.1 sobre esse socket, com caminho `/stream{suffix}` e content-type `multipart/mixed`.

## 3. Autenticação da ligação de stream

Em `rc1.b.call()`, o cliente de stream prepara o utilizador `admin` e obtém a password a partir dos dados de autenticação associados ao dispositivo; se não existir valor e o dispositivo não for um canal/NVR, usa o wrapper nativo `GenKey.a()`.

`GenKey` carrega a biblioteca nativa `tpgenkey`; a geração do utilizador/password predefinidos não está implementada em Java. Não é correcto inferir a password nem tentar adivinhá-la a partir do wrapper.

O método `eb1.a.h(...)` executa o desafio Digest:
1. envia um pedido `POST /stream{suffix}` com `X-Key-Exchange: 1` quando não está no modo TLS-PSK;
2. recebe `401` e o cabeçalho `WWW-Authenticate`;
3. analisa o desafio através de `db1.a`;
4. constrói a resposta Digest através de `db1.c` / `db1.g`;
5. devolve o cabeçalho de autorização calculado;
6. `rc1.b` envia o pedido de stream autenticado.

O código trata separadamente variantes de autenticação/cifragem V3 e um retry com password do utilizador TP em determinadas respostas. A lógica exacta deve ser mantida na implementação, em vez de codificar uma única variante.

## 4. Negociação e cifragem dos dados

Depois de receber resposta HTTP 200, `rc1.b.call()` verifica o cabeçalho `Key-Exchange`. Se existir, chama `i41.c.C(keyExchange, password)`.

`i41.c.C()` analisa os parâmetros do cabeçalho através de `i41.b.j()` e inicializa os mecanismos criptográficos:
- modo legado: chave/IV derivados por MD5, segundo o método `i41.b.a()`;
- modo HKDF: HKDF-SHA256 com `nonce`, `salt` e password, com contextos `stream_hkdf_aes_key` e `stream_hkdf_hmac_key`;
- quando aplicável, o código também aceita `AesCryptParam` fornecido externamente.

Na recepção, `i41.c.M(headers)`:
- verifica `X-If-Encrypt`;
- actualiza a chave/IV quando recebe `X-Nonce`;
- valida `X-Data-Hmac` quando aplicável;
- descifra os bytes com a chave AES inicializada.

Não se deve desactivar a verificação HMAC nem assumir que todas as câmaras usam sempre HKDF. O ramo efectivo da MC210 ainda precisa de ser observado.

## 5. Protocolo de stream / enquadramento

O cliente `eb1.a` usa mensagens multipart sobre o socket:
- boundary de cliente: `----client-stream-boundary--`;
- cabeçalho de sessão: `X-Session-Id`;
- janela de download: `X-Data-Window-Size: 50`;
- sequenciação: `X-Data-Sequence`, `X-Data-Received`;
- metadados de apresentação: `X-Data-PTS`;
- dados TS: `Content-Type: video/mp2t`.

`rc1.b` envia notificações `stream_sequence` para confirmar dados recebidos. O código de leitura interpreta os cabeçalhos, verifica a sessão e a sequência, trata os dados cifrados e encaminha os blocos para `pc1.f0`. A ligação pode sinalizar `stream_status=finished`.

O `SSLClient` é outro cliente (socket TLS com trust manager/certificados de sistema) presente no SDK. Não deve ser confundido com o `HttpMediaClient` (`eb1.a`) usado pelo percurso de stream que estamos a seguir. Para a via P2P/Relay, o código observado em `i41.c` selecciona TCP; a via UPnP selecciona TLS-PSK.

## 6. O que está confirmado e o que falta testar na MC210

### Confirmado no código da versão 2.4.931
- Existe uma operação dedicada `GetDownloadRequest` que cria uma sessão de download.
- A resposta fornece um `session_id`.
- A transferência usa uma ligação de stream separada da API cloud passthrough.
- O SDK suporta P2P, Relay, UPnP e Local como tipos de ligação.
- A ligação de stream usa autenticação Digest e pode negociar cifragem AES/HKDF/HMAC.
- O stream é segmentado/enquadrado e transporta MPEG-TS; o pipeline de media produz o MP4 final.
- A autenticação predefinida, quando necessária, é mediada por código nativo (`tpgenkey`), não recuperável apenas pelo wrapper Java.

### Ainda não confirmado para esta MC210
- O tipo de ligação realmente seleccionado durante o download remoto por dados móveis (P2P ou Relay).
- O endereço/porta e o sufixo `/stream{suffix}` concretos atribuídos à sessão.
- A variante Digest e os parâmetros efectivos de `Key-Exchange`.
- Se a MC210 anuncia `X-If-Encrypt` e qual a variante AES/HKDF usada.
- A forma exacta como `GetDownloadRequest` é preenchido pela interface de clip para esta câmara.
- Se os mesmos parâmetros e fluxo funcionam para a conta/dispositivo fora da aplicação oficial (ainda não existe cliente independente).

## 7. Próxima validação experimental recomendada

Não pedir nem copiar tokens, passwords, cookies ou chaves para o chat. A validação deve ser feita localmente no Pixel, com os valores secretos redigidos.

Para um único download remoto, recolher apenas:
1. tipo de ligação escolhido (P2P/Relay/UPnP/Local);
2. presença/ausência dos cabeçalhos `Key-Exchange`, `X-If-Encrypt`, `X-Data-Hmac`, `X-Nonce` (sem respectivos valores);
3. nomes dos campos e estrutura JSON de `GetDownloadRequest`, com IDs, MACs, tokens e valores de sessão substituídos por marcadores;
4. sequência de estados HTTP/stream e códigos de resultado;
5. formato dos blocos recebidos (MPEG-TS) e conclusão `finished`.

O objectivo é validar o ramo real utilizado pela MC210, não contornar autenticação nem recolher credenciais. A implementação independente deverá guardar os segredos apenas no Android Keystore/armazenamento seguro e manter a verificação TLS, Digest e HMAC.
