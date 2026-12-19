# Spec: Regras de abertura da solicitação

> feature: order-opening-rules
> status: implementada

## Contexto

Completa a issue #23 (Abertura de solicitação). Hoje `POST /orders` cria a solicitação sem número de protocolo, aceita qualquer tipo a qualquer momento e mistura dados sensíveis (ex.: justificativa médica do Regime Excepcional) com `extraData`, que volta em todas as respostas.

Esta feature entrega três regras na abertura:

1. **Protocolo (RF03)** no formato `AAAA-SIGLA-NNNNNN`, por exemplo `2026-BSI-000001` (Q-061). Segue a lógica do NUP (Portaria Interministerial 11/2019): código da unidade (aqui, o curso), sequencial reiniciado a cada ano e ano. Curso ainda sem sigla usa `C` + id do curso, ex.: `2026-C12-000001` (Q-065).
2. **Abertura controlada por curso (RF07, revisto)**: em vez de validar prazos automaticamente pelo calendário, o administrador abre e fecha cada tipo de solicitação em cada curso (secretaria), porque o calendário varia (Q-060, Q-064).
3. **Dados sensíveis separados (RN07/LGPD)**: gravados em tabela própria e nunca devolvidos nas respostas de solicitação (Q-062).

Endpoints novos:

| Método | Rota | Quem |
|---|---|---|
| `GET` | `/courses/{courseId}/order-types` | qualquer usuário com cadastro completo |
| `PUT` | `/courses/{courseId}/order-types/{orderType}/availability` | `ROLE_ADMIN` |
| `PATCH` | `/courses/{id}/acronym` | `ROLE_ADMIN` |
| `GET` | `/orders/{orderId}/sensitive-data` | `ROLE_ADMIN` de unidade responsável por alguma etapa da solicitação |

Os três primeiros ficam sob `/courses/**`, que já tem a regra de cadastros no `SecurityConfig` (leitura com cadastro completo, escrita só administrador); por isso o `SecurityConfig` não muda.

`POST /orders` passa a aceitar `sensitiveData` (objeto JSON opcional) e `OrderResponse` passa a trazer `protocolNumber`. `POST`/`PUT /courses` aceitam `acronym` opcional; no `PUT`, sigla ausente mantém a atual.

## Histórias

### US-056 — Receber um protocolo ao abrir a solicitação

Como aluno, quero receber um número de protocolo ao abrir a solicitação, para acompanhá-la e citá-la no contato com a secretaria.

#### AC-224 — Gerar o protocolo na abertura

- **Dado** um aluno cujo curso tem sigla cadastrada
- **Quando** o cliente envia `POST /orders` válido
- **Então** a solicitação é gravada com protocolo `AAAA-SIGLA-NNNNNN` (ano corrente no fuso America/Sao_Paulo, sigla do curso e sequencial de 6 dígitos)
- **E** a resposta traz o campo `protocolNumber`

#### AC-225 — Sequencial por curso e por ano

- **Dado** protocolos já emitidos para um curso em um ano
- **Quando** novos protocolos são gerados
- **Então** o sequencial continua a partir do último daquele curso e ano
- **E** outro curso, ou o mesmo curso em outro ano, começa em `000001`

#### AC-226 — Curso sem sigla e aluno sem curso

- **Dado** um aluno cujo curso ainda não tem sigla cadastrada
- **Quando** o protocolo é gerado
- **Então** o código do curso no protocolo é `C` seguido do id do curso (ex.: `2026-C12-000001`), com o mesmo sequencial do curso
- **E** se o aluno não tiver curso, a abertura responde HTTP 422 e nenhum contador é tocado

#### AC-227 — Cadastrar a sigla do curso

- **Dado** um administrador autenticado
- **Quando** envia `PATCH /courses/{id}/acronym` com uma sigla de 2 a 10 letras ou números
- **Então** a sigla é gravada em maiúsculas e devolvida no campo `acronym` do curso
- **E** sigla inválida ou no formato reservado `C` + números responde 400, usuário sem `ROLE_ADMIN` recebe 403, curso inexistente responde 404 e `PUT /courses` sem `acronym` mantém a sigla atual

#### AC-228 — Migration do protocolo

- **Dado** o banco na versão 9
- **Quando** a migration V10 é aplicada
- **Então** `courses.acronym` (única), `protocol_counters` (chave curso + ano) e `orders.protocol_number` (única) passam a existir
- **E** as solicitações já gravadas continuam sem protocolo (ASM-060)

### US-057 — Abrir e fechar tipos de solicitação por curso

Como administrador, quero abrir e fechar cada tipo de solicitação em cada curso (secretaria), para aceitar pedidos só no período definido por ela, que varia a cada calendário.

#### AC-229 — Fechar e reabrir um tipo no curso

- **Dado** um administrador autenticado e um curso existente
- **Quando** envia `PUT /courses/{courseId}/order-types/{orderType}/availability` com `{"open": false}` (ou `true`)
- **Então** recebe HTTP 200 com o curso, o tipo e o novo estado
- **E** o registro guarda quem alterou e quando; corpo sem `open` ou tipo inexistente responde 400 e curso inexistente responde 404

#### AC-230 — Recusar solicitação de tipo fechado no curso do aluno

- **Dado** um tipo de solicitação fechado no curso do aluno
- **Quando** o aluno envia `POST /orders` desse tipo
- **Então** recebe HTTP 422 com mensagem informando que o tipo está fechado para o curso
- **E** nenhuma solicitação é gravada, nenhum protocolo é consumido e o mesmo tipo continua aberto nos outros cursos

#### AC-231 — Tipos abertos por padrão e listagem por curso

- **Dado** tipos que nunca foram configurados no curso ou que foram reabertos
- **Quando** o aluno abre uma solicitação desses tipos ou alguém consulta `GET /courses/{courseId}/order-types`
- **Então** a abertura é aceita
- **E** a listagem traz todos os tipos de `OrderType` do curso com `open` e `updatedAt` (nulo se nunca configurado); curso inexistente responde 404

#### AC-232 — Somente administrador altera a abertura

- **Dado** um usuário autenticado sem `ROLE_ADMIN`
- **Quando** envia `PUT /courses/{courseId}/order-types/{orderType}/availability`
- **Então** recebe HTTP 403 no envelope `BaseResponse` e nada é alterado

#### AC-233 — Migration da abertura por curso

- **Dado** o banco na versão 10
- **Quando** a migration V11 é aplicada
- **Então** a tabela `order_type_availability` existe com combinação única de curso e tipo, `is_open` obrigatório e referências ao curso e ao usuário que alterou

### US-058 — Proteger dados sensíveis da solicitação

Como aluno, quero que dados sensíveis (como justificativa médica) fiquem separados do resto da solicitação, para que não circulem junto com os dados comuns.

#### AC-234 — Gravar dados sensíveis em separado

- **Dado** um `POST /orders` com `sensitiveData`
- **Quando** a solicitação é criada
- **Então** os dados sensíveis são gravados em `order_sensitive_data`, ligados à solicitação
- **E** não são copiados para `orders.extra_data`

#### AC-235 — Não expor dados sensíveis na resposta

- **Dado** uma solicitação criada com `sensitiveData`
- **Quando** a API devolve a solicitação
- **Então** `OrderResponse` não tem campo de dados sensíveis e não contém os valores enviados

#### AC-236 — Sem dados sensíveis, nenhum registro

- **Dado** um `POST /orders` sem `sensitiveData` ou com objeto vazio
- **Quando** a solicitação é criada
- **Então** nenhum registro é criado em `order_sensitive_data`

#### AC-238 — Administrador que recebe a solicitação lê os dados sensíveis

- **Dado** um usuário com `ROLE_ADMIN` vinculado a uma unidade responsável por alguma etapa da solicitação
- **Quando** envia `GET /orders/{orderId}/sensitive-data`
- **Então** recebe HTTP 200 com os dados sensíveis da solicitação
- **E** a leitura é registrada em log com o usuário e a solicitação (RF56)

#### AC-239 — Ocultar os dados sensíveis dos demais

- **Dado** um usuário sem `ROLE_ADMIN`, um administrador sem vínculo com as unidades da solicitação, uma solicitação inexistente ou sem dados sensíveis
- **Quando** envia `GET /orders/{orderId}/sensitive-data`
- **Então** recebe HTTP 404 com mensagem clara no envelope `BaseResponse`, sem revelar se a solicitação ou os dados existem

#### AC-237 — Migration dos dados sensíveis

- **Dado** o banco na versão 11
- **Quando** a migration V12 é aplicada
- **Então** a tabela `order_sensitive_data` existe com `data jsonb` obrigatório e é apagada junto com a solicitação (`ON DELETE CASCADE`)

## Fora de escopo

- Regras finas de acesso aos dados sensíveis (por papel ou por etapa); na v1 vale Q-063.
- Abertura e fechamento automáticos por data.
- Validações de elegibilidade por tipo (RF06, RF08 a RF12) e catálogo de serviços (#21).
- Protocolo para solicitações gravadas antes da V10.
- Corrigir `CourseService`, que ainda exige os papéis `COORDINATOR`/`DIRECTOR`/`SECRETARY` removidos na feature role-removal; por isso a sigla ganhou um endpoint próprio (`PATCH /courses/{id}/acronym`).

## Suposições

| ID | Suposição | Status | Observação |
|----|-----------|--------|------------|
| ASM-059 | O sequencial do protocolo é por curso e reinicia a cada ano civil; o ano é o da abertura no fuso America/Sao_Paulo. | confirmada | Confirmado pelo Leandro em 19/12/2026 (mesma lógica do NUP). |
| ASM-060 | Solicitações gravadas antes da V10 ficam sem protocolo; a coluna é opcional no banco, mas toda solicitação nova recebe um. | confirmada | Confirmado pelo Leandro em 19/12/2026. |
| ASM-061 | A abertura vale por curso (secretaria) e combinação curso + tipo sem registro está aberta. | confirmada | Confirmado pelo Leandro em 19/12/2026 (Q-064). |
| ASM-062 | Curso sem sigla não bloqueia a abertura: o protocolo usa `C` + id do curso, e siglas nesse formato são recusadas para não colidir. | confirmada | Confirmado pelo Leandro em 19/12/2026 (Q-065). |

## Perguntas em aberto

| ID | Pergunta | Status | Resposta |
|----|----------|--------|----------|
| Q-060 | Validar o prazo pelo calendário acadêmico ou deixar a administração abrir e fechar? | respondida | Administradores abrem e fecham cada tipo, porque o calendário varia. |
| Q-061 | Formato do protocolo? | respondida | `AAAA-SIGLA-NNNNNN`, ex.: `2026-BSI-000001`, sequencial por curso e ano, sem dígito verificador. |
| Q-062 | Onde guardar os dados sensíveis? | respondida | Tabela separada, fora de `extraData` e das respostas. |
| Q-063 | Quem pode ler os dados sensíveis? | respondida | Por enquanto, só os administradores que recebem a solicitação (vinculados a uma unidade responsável por alguma etapa); sem regras mais finas. |
| Q-064 | A abertura é global ou por curso? | respondida | Por secretaria (curso). |
| Q-065 | O que fazer quando o curso não tem sigla? | respondida | Usar o código do curso (`C` + id). |
