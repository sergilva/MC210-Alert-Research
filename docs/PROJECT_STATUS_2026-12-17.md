

## 12.92 — seguimento do gestor de downloads SD e interface de transporte (18-12-2026)

### Reanálise dos corpos já extraídos em 50399850926
- O método `Lwn/s.h(Liy0/a;)Z` não é apenas uma validação. Obtém um objecto `Lpc1/i0` através do método privado `j(Liy0/a;)`, verifica duplicados na colecção de downloads, associa LiveData/callbacks ao bean, guarda o `VideoInfo` no bean e chama a interface `Lpc1/j0.h(Lpc1/i0; Lpc1/a;)`.
- Depois de aceitar o pedido, regista o bean no mapa activo, publica um evento interno e chama `F(Liy0/a;)`, que persiste o `SnapshotBean` na base de dados GreenDAO.
- O método `Lwn/s.G(Context, SnapshotBean)` repõe um pedido pendente a partir da base de dados: reconstrói parâmetros, recupera `VideoInfo`, associa callbacks e volta a chamar `Lpc1/j0.h(...)`. Isto evidencia suporte de recuperação/reinício de downloads pendentes.
- O método `Lwn/s.u(Liy0/b;)` recebe resultados do gestor de transferência, trata o estado do pedido, calcula/associa o caminho final através de um helper privado `E(...)`, actualiza o bean, remove registos persistidos quando aplicável e publica o resultado para a UI. A implementação de `E(...)` e a origem exacta do ficheiro ainda carecem de extracção directa.
- `Liy0/a.onStart()` actualiza o estado observável do bean e consulta `VodMediaAPI.getVodDownloadConnectType(deviceId)`; regista a categoria de ligação usada. `Liy0/a.a(path,bytes)` assinala conclusão, actualiza o estado e envia o resultado ao callback. `Liy0/a.c(Exception)` assinala falha e notifica o callback. Estes métodos são callbacks/estado do download, não o transporte propriamente dito.
- A interface `Lpc1/j0` é, portanto, a fronteira imediata entre o gestor `VideoDownloadManager` e o motor que recebe `VideoInfo` + bean de download. O motor concreto ainda não foi identificado nesta análise.

### Auditoria do motor de transferência
- Workflow criado: `.github/workflows/mc210-sd-clip-download-engine-audit.yml`.
- Commit inicial: `ab6ba0b9daff8a0dd7aee6933f4885e680c8b8ce`; a primeira execução `50401109185` falhou por erro de sintaxe no resumo Python (parêntese em falta), depois da verificação do APKM e extracção dos 17 DEX. Não produziu artefacto.
- Correcção do workflow: commit `db1caa0c32ecd1ff2f5d51822c5a9d412d28afe3`; a execução corrigida `50401124481` estava **in_progress** na última consulta, na etapa de análise dos corpos DEX. Job `155503560425`.
- A auditoria recolhe a interface `Lpc1/j0`, todos os seus implementadores, classes que guardam referências a essa interface, implementadores de `Lpc1/a`, corpos completos de `Lwn/s`, `Liy0/a`, `Liy0/b`, `Lpc1/i0`, `Lpc1/j0` e classes de playback, além dos callsites para APIs de transporte e escrita de ficheiros.
- [Acompanhar a execução corrigida](https://github.com/sergilva/MC210-Alert-Research/actions/runs/50401124481).

### Estado provisório e próximos critérios
- **Confirmado por análise estática:** o pedido de clip é entregue a uma interface de motor de download; o gestor mantém estado, persistência e recuperação de pedidos; há callbacks de início, progresso/conclusão e erro.
- **Ainda não confirmado:** implementador concreto de `Lpc1/j0`, protocolo/endpoint, se usa SD/P2P/relay ou HTTP, formato dos bytes, writer e destino final do vídeo.
- Próximo passo: analisar implementadores e respectivas dependências, seguir a implementação de `Lpc1/j0.h(...)` até ao transporte e writer, e seguir o callback final até ao path/MediaStore. Só então decidir se o motor pode ser reutilizado de forma autónoma após FCM.
- Análise estática apenas; sem pedidos à câmara/cloud. Baseline 0.6.0, autenticação e FCM não foram alterados.
