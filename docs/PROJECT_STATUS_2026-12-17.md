

### 13.45.7 — classes internas e origem da lista Thing Cloud (22-12-2026)

- Run `51127397876`, commit `8556e6b656d3863cc3224a88e9805c31accacbd8`: completed / success; job `157888729482`.
- Artefacto `17574534127`, `mc210-sd-repository-inner-callgraph`; SHA-256 ZIP `4ac76562df7c748700d91896459bdbd6e9c1a23813873bfe4a4324d4d0e14b27`.
- Foram extraídos 1693 métodos DEX nas classes-alvo e classes internas. Análise exclusivamente estática.
- `TPIoTClientManager.g4(deviceTypes, refreshInfo)` chama `A2(deviceTypes)`, aplica a lambda `Li81/o` à sequência e termina no callback `TPIoTClientManager$p0`. O corpo de `Li81/o` não foi incluído no artefacto; não inferir a transformação.
- `ThingCloudRepository.R0` e `U0` chamam `L1(ThingListPageParams, username, flags)` e agregam resultados/páginas.
- `ThingCloudRepository.L1` usa a classe interna `ThingCloudRepository$v`; a lambda `ThingCloudRepository$v$a` chama explicitamente `ThingApi.getThingList(username, page, pageSize, ..., flags)`. Os booleanos finais vêm dos métodos internos `q0()` e `r0()`; não os fixar nem fabricar.
- Fica identificado o percurso cloud Thing até à API: `g4 → A2/Li81/o → ThingCloudRepository.R0/U0/L1 → ThingApi.getThingList`. Ainda não se provou a resposta efectiva para a MC210 nem a sua conversão final para `ALCameraDevice`.
- O artefacto também inclui o repositório `TCDeviceRepository`, com conversões de `DeviceInfoResult` para `TCDeviceBean` e paginação de `DeviceListPageResult`. O ramo concreto usado pela MC210 permanece por determinar.
- Relatório detalhado: `docs/MC210_SD_REPOSITORY_INNER_CALLGRAPH_AUDIT_2026-12-22.md`.
- Próxima acção: alargar a extracção a todo o pacote obfuscado `i81/`, à interface `ThingApi`, DTOs Thing e conversores/callbacks de `TPIoTClientManager`; comparar com o ramo `TCDeviceRepository`.
- Nenhuma alteração ao motor/ponte de exportação; nenhuma APK nova. A integração directa continua por implementar. A análise não executou runtime nem contactou a câmara.
