

### 13.45.8 — extracção ampliada de lambda, API e DTOs (22-12-2026)

- O workflow `.github/workflows/mc210-sd-repository-lambda-audit.yml` foi ampliado para incluir todo o pacote obfuscado `i81/`, a interface `ThingApi`, DTOs Thing, parâmetros/resultados de lista, modelos `TCDeviceBean` e classes de resposta cloud.
- Commit da alteração do workflow: `0ca2785e8ac9f7a9dda187b666bd7dd95426c281`.
- Novo run: `51128901690`, job `157894065256`; no último estado consultado, estava em `in_progress`, ainda no checkout. Ainda sem resultado nem artefacto. Não assumir sucesso.
- Objectivo: obter o corpo de `Li81/o`, fechar a transformação de `deviceTypes` e `refreshInfo`, e ligar `ThingApi.getThingList` aos DTOs e à reconciliação em `TPIoTClientManager`.
- O relatório de resultados do run anterior está em `docs/MC210_SD_REPOSITORY_INNER_CALLGRAPH_AUDIT_2026-12-22.md`. **Documento-mestre para retoma:** este ficheiro `docs/PROJECT_STATUS_2026-12-17.md`; manter aqui, em cada etapa, o estado integral, as decisões, as limitações, os IDs dos runs/artefactos e a próxima acção concreta. Os relatórios auxiliares não substituem este documento.
- Nenhuma alteração ao código de exportação, nenhuma APK nova e nenhuma execução do motor SD autónomo.
