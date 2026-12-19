# Tasks: Regras de abertura da solicitação

> feature: order-opening-rules

## T-165 — Gerar o protocolo da solicitação com sigla do curso [concluida]
- Refs: US-056, AC-224, AC-225, AC-226, AC-227, AC-228
- Arquivos: src/main/resources/db/migration/V10__order_protocol.sql, src/main/java/com/gap/api/Config/ClockConfig.java, src/main/java/com/gap/api/Service/OrderProtocolService.java, src/main/java/com/gap/api/Model/Entity/Course.java, src/main/java/com/gap/api/Model/Entity/Order.java, src/main/java/com/gap/api/Model/DTO/CourseRequest.java, src/main/java/com/gap/api/Model/DTO/CourseResponse.java, src/main/java/com/gap/api/Model/DTO/CourseAcronymRequest.java, src/main/java/com/gap/api/Model/DTO/OrderResponse.java, src/main/java/com/gap/api/Service/CourseService.java, src/main/java/com/gap/api/Service/Interface/ICourseService.java, src/main/java/com/gap/api/Controller/CourseController.java, src/main/java/com/gap/api/Service/OrderService.java
- Notas: Curso sem sigla usa `C` + id (Q-065). Contador atômico com `INSERT ... ON CONFLICT ... RETURNING` em `protocol_counters`, dentro da transação da criação (falha posterior desfaz o incremento). `OrderResponse` e `CourseRequest`/`CourseResponse` mantêm os construtores antigos para não quebrar o PR #59 nem os testes existentes.

## T-166 — Permitir que o administrador abra e feche tipos de solicitação [concluida]
- Refs: US-057, AC-229, AC-230, AC-231, AC-232, AC-233
- Arquivos: src/main/resources/db/migration/V11__order_type_availability.sql, src/main/java/com/gap/api/Model/Entity/OrderTypeAvailability.java, src/main/java/com/gap/api/Repository/OrderTypeAvailabilityRepository.java, src/main/java/com/gap/api/Model/DTO/OrderTypeAvailabilityRequest.java, src/main/java/com/gap/api/Model/DTO/OrderTypeAvailabilityResponse.java, src/main/java/com/gap/api/Service/OrderTypeAvailabilityService.java, src/main/java/com/gap/api/Controller/OrderTypeController.java, src/main/java/com/gap/api/Service/OrderService.java
- Notas: Substitui a validação de prazo por calendário (Q-060); abertura por curso (Q-064). Endpoints sob `/courses/{courseId}/order-types`, cobertos pela regra de cadastros do `SecurityConfig` (sem alteração nele).

## T-167 — Separar os dados sensíveis da solicitação [concluida]
- Refs: US-058, AC-234, AC-235, AC-236, AC-237, AC-238, AC-239
- Arquivos: src/main/resources/db/migration/V12__order_sensitive_data.sql, src/main/java/com/gap/api/Model/Entity/OrderSensitiveData.java, src/main/java/com/gap/api/Repository/OrderSensitiveDataRepository.java, src/main/java/com/gap/api/Service/OrderSensitiveDataService.java, src/main/java/com/gap/api/Model/DTO/OrderRequest.java, src/main/java/com/gap/api/Model/DTO/OrderSensitiveDataResponse.java, src/main/java/com/gap/api/Controller/OrderSensitiveDataController.java, src/main/java/com/gap/api/Service/OrderService.java
- Notas: `OrderSensitiveData` usa `@MapsId` com a solicitação e não tem relação mapeada em `Order`, para não vazar por `toResponse`. Leitura só para administrador que recebe a solicitação (Q-063), em controller próprio para não mexer no `OrderController` do PR #59.

## T-168 — Testar os critérios e registrar no gate [concluida]
- Refs: US-056, AC-224, AC-225, AC-226, AC-227, AC-228, US-057, AC-229, AC-230, AC-231, AC-232, AC-233, US-058, AC-234, AC-235, AC-236, AC-237, AC-238, AC-239
- Arquivos: src/test/java/com/gap/api/Service/OrderProtocolServiceTest.java, src/test/java/com/gap/api/Service/OrderTypeAvailabilityServiceTest.java, src/test/java/com/gap/api/Service/OrderSensitiveDataServiceTest.java, src/test/java/com/gap/api/Service/OrderOpeningRulesTest.java, src/test/java/com/gap/api/Service/CourseAcronymServiceTest.java, src/test/java/com/gap/api/Controller/OrderTypeControllerTest.java, src/test/java/com/gap/api/Controller/CourseAcronymControllerTest.java, src/test/java/com/gap/api/Controller/OrderSensitiveDataControllerTest.java, src/test/java/com/gap/api/Integration/OrderOpeningRulesIntegrationTest.java, src/test/java/com/gap/api/Service/OrderServiceTest.java, src/test/java/com/gap/api/Integration/OrderServiceIntegrationTest.java, test/order-opening-rules-migration.test.js, test/run-onp-tests.mjs
- Notas: `OrderServiceTest` só ganhou os mocks das novas dependências; o teste de integração existente passou a cadastrar sigla no curso. Novos testes ficam em classes próprias para não conflitar com o PR #59.
