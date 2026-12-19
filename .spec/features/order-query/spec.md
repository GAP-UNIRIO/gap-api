# Spec: Order query

> feature: order-query
> status: implementada

## Contexto

Solicitantes e servidores precisam localizar solicitações e acompanhar o fluxo, respeitando a propriedade do pedido, as unidades responsáveis e o papel administrativo global.

## Histórias

### US-055 — Consultar solicitações autorizadas

Como usuário da API, quero listar e consultar solicitações com filtros, para acompanhar pedidos próprios ou atuar nos pedidos sob responsabilidade da minha unidade.

#### AC-216 — Listar somente minhas solicitações

- **Dado** um usuário autenticado com solicitações próprias e solicitações de outras pessoas
- **Quando** consulta `GET /orders?scope=mine`
- **Então** recebe somente solicitações cujo proprietário é o usuário autenticado, com envelope `BaseResponse`

#### AC-217 — Filtrar minhas solicitações por status

- **Dado** um usuário com solicitações próprias em vários status
- **Quando** consulta `GET /orders?scope=mine&status={status}`
- **Então** recebe somente solicitações próprias que correspondam ao status informado

#### AC-218 — Listar solicitações da unidade

- **Dado** um usuário vinculado a uma unidade com solicitações contendo etapas atribuídas a essa unidade, pendentes ou já decididas
- **Quando** consulta `GET /orders?scope=unit`
- **Então** recebe somente solicitações que tenham qualquer etapa atribuída a uma unidade à qual o usuário está vinculado, sem duplicar solicitações

#### AC-219 — Filtrar solicitações da unidade por status

- **Dado** solicitações com etapas de unidades em diferentes status
- **Quando** um usuário autenticado vinculado à unidade filtra `scope=unit` por status
- **Então** recebe somente solicitações que atendam simultaneamente ao filtro de status e à existência de etapa atribuída à unidade do usuário

#### AC-220 — Consultar uma solicitação permitida

- **Dado** uma solicitação existente pertencente ao usuário ou com etapa atribuída a uma unidade vinculada a ele
- **Quando** o usuário consulta `GET /orders/{id}`
- **Então** recebe os dados da solicitação no DTO existente e no envelope `BaseResponse`

#### AC-221 — Ocultar solicitação sem acesso ou inexistente

- **Dado** uma solicitação inexistente ou sem relação autorizadora para o usuário autenticado
- **Quando** consulta `GET /orders/{id}`
- **Então** recebe HTTP 404 com mensagem clara e envelope `BaseResponse`, sem revelar se uma solicitação alheia existe

#### AC-222 — Administrador consulta qualquer solicitação

- **Dado** um usuário autenticado com `ROLE_ADMIN`
- **Quando** lista ou consulta solicitações
- **Então** pode consultar solicitações de qualquer proprietário ou unidade, aplicando filtros fornecidos

#### AC-223 — Rejeitar filtros inválidos

- **Dado** um usuário autenticado
- **Quando** consulta solicitações com escopo ou status inválido
- **Então** recebe HTTP 400 com mensagem clara no envelope `BaseResponse`

## Fora de escopo

- Paginação, ordenação configurável, exportação e inclusão de novos campos no DTO de solicitação.
- Alterações de schema ou migrations.

## Suposições

| ID | Suposição | Status | Resolução |
|---|---|---|---|
| ASM-056 | Listagens exigem um escopo explícito `mine` ou `unit`, evitando listagem global implícita. | confirmada | Escopo explícito limita listagens sem filtro global. |
| ASM-057 | Consulta individual sem permissão retorna 404 para não revelar a existência do pedido. | confirmada | Usuário confirmou essa resposta. |
| ASM-058 | Administradores globais são usuários autenticados com `ROLE_ADMIN`, conforme a matriz de acesso existente. | confirmada | Confirmado pela matriz atual de controle de acesso. |

## Perguntas em aberto

| ID | Pergunta | Status | Resposta |
|---|---|---|---|
| Q-059 | A fila da unidade deve incluir etapas já decididas além das pendentes? | respondida | Sim, inclui solicitações com qualquer etapa atribuída à unidade, mesmo que já decidida. |
