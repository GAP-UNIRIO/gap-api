# Tasks: Notifications

> feature: notifications

## T-062 — Escrever testes de aceitação para notificações [concluida]
- Refs: US-053, AC-208, AC-209, AC-210, AC-211
- Arquivos: src/test/java/com/gap/api/Service/OrderServiceTest.java, src/test/java/com/gap/api/Service/ApprovalDecisionServiceTest.java, src/test/java/com/gap/api/Service/NotificationServiceTest.java
- Notas: Mockito valida destinatários e conteúdo persistido na criação, aprovação com próxima etapa, última aprovação e recusa.

## T-063 — Persistir notificações no fluxo de solicitações e decisões [concluida]
- Refs: US-053, AC-208, AC-209, AC-210, AC-211
- Arquivos: src/main/java/com/gap/api/Repository/NotificationRepository.java, src/main/java/com/gap/api/Service/NotificationService.java, src/main/java/com/gap/api/Service/OrderService.java, src/main/java/com/gap/api/Service/ApprovalDecisionService.java
- Notas: reutilizar entidade e tabela existentes; persistir notificação interna na transação vigente.

## T-064 — Centralizar persistência genérica das notificações [concluida]
- Refs: US-053, AC-208, AC-209, AC-210, AC-211
- Arquivos: src/main/java/com/gap/api/Repository/UserRepository.java, src/main/java/com/gap/api/Repository/NotificationRepository.java, src/main/java/com/gap/api/Service/NotificationService.java, src/main/java/com/gap/api/Service/OrderService.java, src/main/java/com/gap/api/Service/ApprovalDecisionService.java, src/test/java/com/gap/api/Service/OrderServiceTest.java, src/test/java/com/gap/api/Service/ApprovalDecisionServiceTest.java, src/test/java/com/gap/api/Service/NotificationServiceTest.java
- Notas: callers constroem o conteúdo e definem destinatários; NotificationService mantém uma única operação que mapeia e persiste os campos.
