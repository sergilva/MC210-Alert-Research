

### 13.45.8 — extracção ampliada de lambda, API e DTOs (22-12-2026)

- O workflow `.github/workflows/mc210-sd-repository-lambda-audit.yml` foi ampliado para incluir todo o pacote obfuscado `i81/`, a interface `ThingApi`, DTOs Thing, parâmetros/resultados de lista, modelos `TCDeviceBean` e classes de resposta cloud.
- Commit da alteração do workflow: `0ca2785e8ac9f7a9dda187b666bd7dd95426c281`.
- Novo run: `51128901690`, job `157894065256`; no último estado consultado, estava em `in_progress`; checkout e verificação/extracção do APKM concluídos, passo de extracção DEX/API/DTO/lambdas em execução. Ainda sem resultado nem artefacto. Não assumir sucesso.
- Objectivo: obter o corpo de `Li81/o`, fechar a transformação de `deviceTypes` e `refreshInfo`, e ligar `ThingApi.getThingList` aos DTOs e à reconciliação em `TPIoTClientManager`.
- **Documento único para retoma:** `docs/PROJECT_STATUS_2026-12-17.md`. Todo o contexto necessário para retomar o projecto deve ficar neste ficheiro: decisões, arquitectura, resultados, limitações, IDs dos runs/artefactos, estado da aplicação e próxima acção concreta. Não criar relatórios autónomos de progresso que fragmentem o histórico.
- Nenhuma alteração ao código de exportação, nenhuma APK nova e nenhuma execução do motor SD autónomo.
