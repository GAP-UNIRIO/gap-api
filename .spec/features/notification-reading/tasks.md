# Tasks: Notification reading

> feature: notification-reading

## T-065 — Criar testes de aceitação para consulta e leitura [concluida]
- Refs: US-054, AC-212, AC-213, AC-214, AC-215
- Arquivos: src/test/java/com/gap/api/Service/NotificationServiceTest.java, src/test/java/com/gap/api/Controller/NotificationControllerTest.java, test/run-onp-tests.mjs, .agents/skills/onp-spec-driven/scripts/lib/src/core/verify.js
- Notas: cobrir ordenação, isolamento por usuário, lista vazia, mudança idempotente do estado e 404 para notificação alheia.

## T-066 — Expor consulta e atualização segura de notificações [concluida]
- Refs: US-054, AC-212, AC-213, AC-214, AC-215
- Arquivos: src/main/java/com/gap/api/Model/DTO/NotificationResponse.java, src/main/java/com/gap/api/Repository/NotificationRepository.java, src/main/java/com/gap/api/Service/NotificationService.java, src/main/java/com/gap/api/Controller/NotificationController.java, .agents/skills/onp-spec-driven/scripts/lib/src/core/verify.js
- Notas: resolver o usuário pela identidade autenticada, retornar DTOs e envelope BaseResponse, restringir as buscas ao dono e manter a tabela existente sem migration.
