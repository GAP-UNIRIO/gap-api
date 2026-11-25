# Spec: Notifications

> feature: notifications
> status: implementada

## Contexto

Quem solicita ou aprova uma solicitação precisa saber quando há uma ação pendente ou quando uma decisão foi tomada. Os avisos ficam disponíveis como notificações internas vinculadas à solicitação.

## Histórias

### US-053 — Acompanhar solicitações e aprovações

Como usuário do sistema, quero receber notificações quando uma solicitação exigir minha atenção ou uma decisão alterar seu andamento, para acompanhar o fluxo sem consultar cada etapa manualmente.

#### AC-208 — Responsáveis recebem aviso de nova aprovação pendente

- **Dado** uma solicitação válida com etapas de aprovação e responsáveis vinculados às unidades
- **Quando** a solicitação é criada
- **Então** cada membro da unidade responsável pela primeira etapa recebe uma notificação vinculada à solicitação informando que há uma aprovação pendente

#### AC-209 — Aprovação informa solicitante e próximo responsável

- **Dado** uma solicitação com etapa pendente e uma etapa seguinte
- **Quando** o responsável aprova a etapa atual
- **Então** o solicitante recebe uma notificação da aprovação e cada membro da unidade da próxima etapa recebe uma notificação de aprovação pendente

#### AC-210 — Aprovação final informa solicitante

- **Dado** uma solicitação cuja etapa pendente é a última
- **Quando** o responsável aprova essa etapa
- **Então** o solicitante recebe uma notificação da aprovação e nenhum responsável de próxima etapa é notificado

#### AC-211 — Recusa informa solicitante

- **Dado** uma solicitação com etapa pendente
- **Quando** o responsável recusa a etapa com justificativa
- **Então** o solicitante recebe uma notificação informando que a solicitação foi recusada

## Fora de escopo

- Envio por e-mail, SMS, push ou entrega em tempo real.
- Endpoints de consulta, leitura ou gerenciamento das notificações.
- Notificação de usuários sem associação à unidade responsável.

## Suposições

| ID | Suposição | Status | Resolução |
|---|---|---|---|
| ASM-043 | Notificações são registros internos persistidos na tabela `notifications` existente. | confirmada | A entidade e a tabela já existem; o pedido trata da lógica do sistema. |
| ASM-044 | Cada usuário vinculado à unidade responsável recebe sua própria notificação; notificações não são atribuídas diretamente a um usuário específico do estágio. | confirmada | O estágio é atribuído a uma unidade e usuários podem estar vinculados a várias unidades. |
| ASM-045 | A primeira etapa é a etapa pendente de menor `stepOrder`, e a próxima etapa é a pendente seguinte por essa ordem. | confirmada | O fluxo de aprovação já exige decisão sequencial por `stepOrder`. |
| ASM-046 | A notificação é persistida na mesma transação da criação ou decisão que a origina. | confirmada | Mantém os registros consistentes com a transação principal. |

## Perguntas em aberto

Nenhuma.

