# Tasks: Order query

> feature: order-query

## T-056 — Implementar consultas e autorização no serviço e repositório [concluida]
- Refs: US-055, AC-216, AC-217, AC-218, AC-219, AC-220, AC-221, AC-222, AC-223
- Arquivos: src/main/java/com/gap/api/Repository/OrderRepository.java, src/main/java/com/gap/api/Service/Interface/IOrderService.java, src/main/java/com/gap/api/Service/OrderService.java, src/test/java/com/gap/api/Service/OrderServiceTest.java
- Notas: Consultas devem limitar dados no repositório e autorizar dono, unidades e ROLE_ADMIN sem expor pedido alheio.
- Modelo: gpt-5.6-luna
- Esforço: baixo

## T-057 — Expor endpoints e validar filtros [concluida]
- Refs: US-055, AC-216, AC-217, AC-218, AC-219, AC-220, AC-221, AC-223
- Arquivos: src/main/java/com/gap/api/Controller/OrderController.java, src/test/java/com/gap/api/Controller/OrderControllerTest.java
- Notas: Manter BaseResponse e respostas de erro existentes.
- Modelo: gpt-5.6-luna
- Esforço: baixo

## T-058 — Auditar acesso aos novos endpoints [concluida]
- Refs: US-055, AC-216, AC-218, AC-220, AC-221, AC-222
- Arquivos: src/test/java/com/gap/api/Controller/AccessControlTest.java
- Notas: Cobrir chamada autenticada e não autenticada e a matriz de autorização por papel.
- Modelo: gpt-5.6-luna
- Esforço: baixo
