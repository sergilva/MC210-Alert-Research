## 13.28 — resultados da auditoria estática do menu Download (21-12-2026)

### Execução da auditoria
- Workflow `.github/workflows/mc210-full-download-menu-audit.yml`: run `50899343673`; job `157115483459`; **success** em todos os passos, incluindo extracção do APK, descodificação de recursos, análise DEX e publicação do artefacto.
- Artefacto `mc210-full-download-menu-audit`: ID `17480566633`; SHA-256 do ZIP `2bf2f35db4e9bfc732f8065e3366e40c2c58e79f388b7eeee8e409da66d6bbdf`.
- O artefacto contém XMLs descodificados e índices/métodos DEX. A auditoria confirma que os recursos oficiais distinguem o menu de acções SD do menu de acções Cloud.

### Identificação de menus relevantes
- O recurso `layout_sd_itemmore_action_pad.xml` contém um menu contextual SD com `tv_download`, texto `@string/memory_download` (**Download**), e `tv_change_type`, texto `@string/correct_event_type`.
- O recurso `layout_cloud_itemmore_action_pad.xml` também contém um item `tv_download`, mas pertence ao menu contextual Cloud e não deve ser confundido com o menu SD.
- O recurso `layout_playback_more_action_menu(_pad).xml` é outro menu, de opções gerais de Reprodução (filtro, selecção/edição em lote e guardar automaticamente no telefone); não é, por si só, prova de que a opção Download do evento SD foi accionada.
- A existência do item SD `tv_download` é uma correspondência forte com a acção pretendida, mas ainda não identifica o listener concreto nem prova que o item inicia a exportação integral para `DCIM/Halo/`.

### Pistas de fluxo e limitações
- O APK contém a actividade comum `PlaybackBabyCamActivity`, fragments separados para `sd_playback` e `cloud_playback`, e um menu contextual SD próprio.
- A análise DEX localizou `SdPlaybackMainBabyCamFragment` e `SdPlaybackPlayerBabyCamFragment`; confirmou também handlers distintos para acções gerais, Cloud e SD.
- A pesquisa automática ainda não isolou o callback que liga `tv_download` do menu SD ao gestor de exportação `Lwn/s` / broker `Lnc1/b`. Não inferir essa ligação apenas porque ambos existem no APK.
- Não está provado se o item SD exporta o evento inteiro, se abre uma confirmação intermédia, se depende de selecção prévia, ou se publica pelo mesmo fluxo do clip manual.
- Não há teste real do menu Download no Pixel nesta fase.

### Próximos passos técnicos
1. Continuar a análise DEX a partir da inflação de `layout_sd_itemmore_action_pad`, localizar o listener/adapter que recebe `tv_download` e seguir as chamadas até ao ViewModel/gestor.
2. Determinar o estado de elegibilidade do item `tv_download` para a MC210 e se o menu é apresentado na lista SD ou no leitor individual.
3. Confirmar se a acção chama o motor SD de transferência integral já mapeado (`GetDownload` → sessão/socket → demux → MP4) ou outro pipeline.
4. Só depois preparar diagnóstico Accessibility limitado ao menu SD e ao evento correcto. Não usar coordenadas, não clicar no item Cloud e não voltar a accionar `tool_clip` como substituto.
5. Fazer teste manual controlado no Pixel, se necessário, e verificar o MP4 final em `DCIM/Halo/`; manter o observador read-only e não duplicar ficheiros.

### Estado
- A auditoria de recursos confirmou a existência de uma opção **Download** específica no menu contextual SD.
- O callback e a ligação ao motor de exportação ainda não foram provados.
- Nenhuma nova APK foi produzida; a 0.11.5 continua sem demonstrar exportação automática.
- A arquitectura final mantém-se a integração directa do motor oficial SD, sujeita à validação do caminho real e aos limites de redistribuição do código/binários.
