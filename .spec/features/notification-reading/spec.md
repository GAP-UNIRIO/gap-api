# Spec: Notification reading

> feature: notification-reading
> status: implementada

## Contexto

Usuários precisam consultar as notificações que receberam e acompanhar quais ainda não foram lidas, sem acessar avisos de outras pessoas.

## Histórias

### US-054 — Consultar e atualizar as próprias notificações

Como usuário autenticado, quero consultar minhas notificações e marcá-las como lidas, para acompanhar os avisos do sistema e manter meu estado de leitura atualizado.

#### AC-212 — Consultar notificações próprias

- **Dado** um usuário autenticado com notificações próprias e notificações de outros usuários existentes
- **Quando** consulta `GET /notifications`
- **Então** recebe somente suas notificações, ordenadas da mais recente para a mais antiga, com identificador, conteúdo, estado de leitura, URL de ação, data e solicitação associada no envelope padrão da API

#### AC-213 — Consultar quando não há notificações

- **Dado** um usuário autenticado sem notificações
- **Quando** consulta `GET /notifications`
- **Então** recebe sucesso com uma lista vazia no envelope padrão da API

#### AC-214 — Marcar notificação própria como lida

- **Dado** uma notificação não lida pertencente ao usuário autenticado
- **Quando** envia `PATCH /notifications/{id}/read`
- **Então** recebe a notificação com estado de leitura atualizado para lida, e repetir a operação mantém o estado lido

#### AC-215 — Impedir leitura de notificação de outra pessoa

- **Dado** uma notificação pertencente a outro usuário
- **Quando** o usuário autenticado tenta marcá-la como lida
- **Então** recebe indicação de que a notificação não foi encontrada e o estado dela não é alterado

## Fora de escopo

- Marcar todas as notificações como lidas em uma única operação.
- Paginação, filtros ou busca de notificações.
- Exclusão de notificações.

## Suposições

| ID | Suposição | Status | Resolução |
|---|---|---|---|
| ASM-047 | A leitura lista notificações pela rota `GET /notifications` e a mudança explícita do estado é feita por `PATCH /notifications/{id}/read`. | confirmada | O usuário confirmou o escopo recomendado de listar e marcar como lida. |
| ASM-048 | Uma notificação inexistente ou pertencente a outra pessoa retorna a mesma resposta 404, sem revelar a existência de IDs alheios. | confirmada | Protege a privacidade e mantém a resposta indistinguível. |

## Perguntas em aberto

Nenhuma.

