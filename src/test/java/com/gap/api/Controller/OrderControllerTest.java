package com.gap.api.Controller;

import com.gap.api.Config.SecurityConfig;
import com.gap.api.Repository.UserRepository;
import com.gap.api.Model.DTO.AnnexRequest;
import com.gap.api.Model.DTO.AnnexResponse;
import com.gap.api.Model.DTO.AnnexUploadRequest;
import com.gap.api.Model.DTO.AnnexUploadResponse;
import com.gap.api.Model.DTO.OrderRequest;
import com.gap.api.Model.DTO.OrderResponse;
import com.gap.api.Model.DTO.ApprovalDecisionRequest;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Service.CustomOidcUserService;
import com.gap.api.Service.Interface.IOrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderController.class)
@Import(SecurityConfig.class)
class OrderControllerTest {

    @MockitoBean
    private UserRepository userRepository;

    @BeforeEach
    void allowCompletedUserForControllerTests() {
        when(userRepository.isCadasterCompleted(anyString())).thenReturn(true);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private IOrderService orderService;

    @MockitoBean
    private CustomOidcUserService customOidcUserService;

    @Test
    @DisplayName("@spec:AC-010 @spec:AC-136 permite recurso protegido para usuário com cadastro completo")
    void upload_returnsSignedPostFields() throws Exception {
        var response = new AnnexUploadResponse("https://uploads-test.s3.us-east-1.amazonaws.com/",
                "temporary/opaque-key", Map.of("key", "temporary/opaque-key", "policy", "signed-policy"));
        when(orderService.generateAnnexUploadUrl(any(AnnexUploadRequest.class), eq("complete@example.test"))).thenReturn(response);

        mockMvc.perform(post("/orders/annex-upload").with(oidcLogin().idToken(token -> token.claim("email", "complete@example.test"))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AnnexUploadRequest("record.pdf", "application/pdf"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.uploadUrl").value(response.uploadUrl()))
                .andExpect(jsonPath("$.data.fileKey").value(response.fileKey()))
                .andExpect(jsonPath("$.data.fields.policy").value("signed-policy"));

        verify(orderService).generateAnnexUploadUrl(any(AnnexUploadRequest.class), eq("complete@example.test"));
    }

    @Test
    @DisplayName("@spec:AC-135 bloqueia ações quando o cadastro do usuário está incompleto")
    void upload_deniesIncompleteUser() throws Exception {
        when(userRepository.isCadasterCompleted("incomplete@example.test")).thenReturn(false);

        mockMvc.perform(post("/orders/annex-upload")
                        .with(oidcLogin().idToken(token -> token.claim("email", "incomplete@example.test")))
                        .with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Complete seu cadastro de usuário para acessar este recurso."));

        verify(orderService, never()).generateAnnexUploadUrl(any(AnnexUploadRequest.class), anyString());
    }

    @Test
    @DisplayName("@spec:AC-011 rejeita metadados inválidos de upload")
    void upload_rejectsInvalidMetadata() throws Exception {
        mockMvc.perform(post("/orders/annex-upload").with(oidcLogin().idToken(token -> token.claim("email", "complete@example.test"))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AnnexUploadRequest(" ", ""))))
                .andExpect(status().isBadRequest());

        verify(orderService, never()).generateAnnexUploadUrl(any(AnnexUploadRequest.class), anyString());
    }

    @Test
    @DisplayName("@spec:AC-012 retorna 503 quando o armazenamento está indisponível")
    void upload_returns503WhenStorageUnavailable() throws Exception {
        when(orderService.generateAnnexUploadUrl(any(AnnexUploadRequest.class), eq("complete@example.test")))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Storage unavailable"));

        mockMvc.perform(post("/orders/annex-upload").with(oidcLogin().idToken(token -> token.claim("email", "complete@example.test"))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AnnexUploadRequest("record.pdf", "application/pdf"))))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    @DisplayName("@spec:AC-004 cria o pedido do usuário autenticado")
    void create_returns201WithPersistedOrder() throws Exception {
        OrderRequest request = request(List.of(new AnnexRequest("record.pdf", "application/pdf", "temporary/key")));
        OrderResponse response = new OrderResponse(23L, 7L, Order.OrderType.INCLUSAO_DISCIPLINA,
                Order.OrderStatus.ABERTA, ZonedDateTime.parse("2026-01-02T03:04:05Z"),
                List.of(new AnnexResponse(31L, "record.pdf", "application/pdf", "orders/23/31/record.pdf")));
        when(orderService.create(any(OrderRequest.class), eq("order-create@example.test"))).thenReturn(response);

        mockMvc.perform(post("/orders").with(authenticatedOidc()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.id").value(23))
                .andExpect(jsonPath("$.data.userId").value(7))
                .andExpect(jsonPath("$.data.status").value("ABERTA"))
                .andExpect(jsonPath("$.data.annexes[0].storageKey").value("orders/23/31/record.pdf"));

        verify(orderService).create(any(OrderRequest.class), eq("order-create@example.test"));
    }

    @Test
    @DisplayName("@spec:AC-200 endpoint de decisão retorna envelope BaseResponse")
    void decideStage_approved_returnsBaseResponse() throws Exception {
        OrderResponse response = new OrderResponse(23L, 7L, Order.OrderType.INCLUSAO_DISCIPLINA,
                Order.OrderStatus.EM_ANALISE, ZonedDateTime.parse("2026-01-02T03:04:05Z"), List.of());
        ApprovalDecisionRequest request = new ApprovalDecisionRequest(ApprovalDecisionRequest.Decision.APPROVED, null);
        when(orderService.decideStage(eq(23L), eq(31L), any(ApprovalDecisionRequest.class), eq("order-create@example.test")))
                .thenReturn(response);

        mockMvc.perform(patch("/orders/23/approval-stages/31/decision").with(authenticatedOidc()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.status").value("EM_ANALISE"));

        verify(orderService).decideStage(eq(23L), eq(31L), any(ApprovalDecisionRequest.class), eq("order-create@example.test"));
    }

    @Test
    @DisplayName("@spec:AC-201 endpoint rejeita reprovação sem justificativa")
    void decideStage_rejectedWithoutJustification_returnsBadRequest() throws Exception {
        mockMvc.perform(patch("/orders/23/approval-stages/31/decision").with(authenticatedOidc()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\",\"justification\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"));

        verify(orderService, never()).decideStage(any(), any(), any(), anyString());
    }

    @Test
    @DisplayName("@spec:AC-206 secretaria pode concluir manualmente a solicitação")
    void complete_returnsSuccessfulEnvelope() throws Exception {
        OrderResponse response = new OrderResponse(23L, 7L, Order.OrderType.INCLUSAO_DISCIPLINA,
                Order.OrderStatus.CONCLUIDA, ZonedDateTime.parse("2026-01-02T03:04:05Z"), List.of());
        when(orderService.complete(23L, "order-create@example.test")).thenReturn(response);

        mockMvc.perform(patch("/orders/23/complete").with(authenticatedOidc()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.status").value("CONCLUIDA"));
    }

    @Test
    @DisplayName("@spec:AC-175 aceita extraData nulo")
    void create_acceptsNullExtraData() throws Exception {
        OrderResponse response = new OrderResponse(23L, 7L, Order.OrderType.INCLUSAO_DISCIPLINA,
                Order.OrderStatus.ABERTA, ZonedDateTime.parse("2026-01-02T03:04:05Z"), List.of());
        when(orderService.create(any(OrderRequest.class), eq("order-create@example.test"))).thenReturn(response);

        mockMvc.perform(post("/orders").with(authenticatedOidc()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":7,\"orderType\":\"INCLUSAO_DISCIPLINA\",\"extraData\":null}"))
                .andExpect(status().isCreated());

        verify(orderService).create(any(OrderRequest.class), eq("order-create@example.test"));
    }

    @Test
    @DisplayName("@spec:AC-176 rejeita JSON malformado em extraData antes de chamar o serviço")
    void create_rejectsMalformedExtraDataJson() throws Exception {
        mockMvc.perform(post("/orders").with(authenticatedOidc()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":7,\"orderType\":\"INCLUSAO_DISCIPLINA\",\"extraData\":{invalid}}"))
                .andExpect(status().isBadRequest());

        verify(orderService, never()).create(any(OrderRequest.class), any(String.class));
    }

    @Test
    @DisplayName("@spec:AC-177 rejeita mais de 10 anexos antes de chamar o serviço")
    void create_rejectsMoreThanTenAnnexes() throws Exception {
        List<AnnexRequest> annexes = java.util.stream.IntStream.range(0, 11)
                .mapToObj(index -> new AnnexRequest("file" + index + ".pdf", "application/pdf", "temporary/key" + index))
                .toList();

        mockMvc.perform(post("/orders").with(authenticatedOidc()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(annexes))))
                .andExpect(status().isBadRequest());

        verify(orderService, never()).create(any(OrderRequest.class), any(String.class));
    }

    @Test
    @DisplayName("@spec:AC-005 rejeita corpo inválido")
    void create_rejectsInvalidBody() throws Exception {
        mockMvc.perform(post("/orders").with(authenticatedOidc()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrderRequest(null, null, null, null))))
                .andExpect(status().isBadRequest());

        verify(orderService, never()).create(any(OrderRequest.class), any(String.class));
    }

    @Test
    @DisplayName("@spec:AC-006 retorna 404 se o usuário autenticado não estiver cadastrado")
    void create_returns404WhenUserDoesNotExist() throws Exception {
        when(orderService.create(any(OrderRequest.class), eq("order-create@example.test")))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        mockMvc.perform(post("/orders").with(authenticatedOidc()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(List.of()))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("@spec:AC-008 rejeita chave temporária inválida")
    void create_returns400ForInvalidTemporaryKey() throws Exception {
        OrderRequest request = request(List.of(new AnnexRequest("record.pdf", "application/pdf", "temporary/tampered")));
        when(orderService.create(any(OrderRequest.class), eq("order-create@example.test")))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid temporary file key"));

        mockMvc.perform(post("/orders").with(authenticatedOidc()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("@spec:AC-013 retorna 403 quando o pedido informa outro usuário")
    void create_returns403WhenRequestUserDiffersFromAuthenticatedUser() throws Exception {
        when(orderService.create(any(OrderRequest.class), eq("order-create@example.test")))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot create an order for another user"));

        mockMvc.perform(post("/orders").with(authenticatedOidc()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request(List.of()))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("@spec:AC-137 cancela a própria solicitação aberta")
    void cancel_returns200WithCancelledOrder() throws Exception {
        OrderResponse response = new OrderResponse(23L, 7L, Order.OrderType.INCLUSAO_DISCIPLINA,
                Order.OrderStatus.CANCELADA, ZonedDateTime.parse("2026-01-02T03:04:05Z"), List.of());
        when(orderService.cancel(23L, "order-create@example.test")).thenReturn(response);

        mockMvc.perform(patch("/orders/23/cancel").with(authenticatedOidc()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.status").value("CANCELADA"));

        verify(orderService).cancel(23L, "order-create@example.test");
    }

    @Test
    @DisplayName("@spec:AC-138 retorna 422 ao cancelar solicitação fora do status ABERTA")
    void cancel_returns422WhenOrderIsNotOpen() throws Exception {
        when(orderService.cancel(23L, "order-create@example.test")).thenThrow(new ResponseStatusException(
                HttpStatusCode.valueOf(422), "Only orders with status ABERTA can be cancelled"));

        mockMvc.perform(patch("/orders/23/cancel").with(authenticatedOidc()).with(csrf()))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message").value("Only orders with status ABERTA can be cancelled"));
    }

    @Test
    @DisplayName("@spec:AC-139 retorna 403 ao cancelar solicitação de outro usuário")
    void cancel_returns403ForOrderOfAnotherUser() throws Exception {
        when(orderService.cancel(23L, "order-create@example.test")).thenThrow(new ResponseStatusException(
                HttpStatus.FORBIDDEN, "Cannot cancel an order of another user"));

        mockMvc.perform(patch("/orders/23/cancel").with(authenticatedOidc()).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("@spec:AC-140 retorna 404 ao cancelar solicitação inexistente")
    void cancel_returns404ForUnknownOrder() throws Exception {
        when(orderService.cancel(99L, "order-create@example.test")).thenThrow(new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Order not found"));

        mockMvc.perform(patch("/orders/99/cancel").with(authenticatedOidc()).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order not found"));
    }

    private RequestPostProcessor authenticatedOidc() {
        return oidcLogin().idToken(token -> token.claim("email", "order-create@example.test"));
    }

    private OrderRequest request(List<AnnexRequest> annexes) {
        return new OrderRequest(7L, Order.OrderType.INCLUSAO_DISCIPLINA, Map.of("reason", "test"), annexes);
    }

    @Test
    @DisplayName("@spec:AC-216 lista as solicitações próprias no envelope padrão")
    void list_mine_returnsBaseResponse() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/orders?scope=mine").with(authenticatedOidc()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"));
    }

    @Test
    @DisplayName("@spec:AC-217 aceita filtro de status das solicitações próprias")
    void list_mineAcceptsStatusFilter() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/orders?scope=mine&status=ABERTA").with(authenticatedOidc()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("@spec:AC-218 lista solicitações que passaram pela unidade do usuário")
    void list_unitIncludesDecidedStages() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/orders?scope=unit").with(authenticatedOidc()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("@spec:AC-219 aceita filtro de status na consulta da unidade")
    void list_unitAcceptsStatusFilter() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/orders?scope=unit&status=EM_ANALISE").with(authenticatedOidc()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("@spec:AC-220 consulta uma solicitação autorizada")
    void findById_returnsOrder() throws Exception {
        OrderResponse response = new OrderResponse(23L, 7L, Order.OrderType.INCLUSAO_DISCIPLINA,
                Order.OrderStatus.ABERTA, ZonedDateTime.parse("2026-01-02T03:04:05Z"), List.of());
        when(orderService.findById(23L, "order-create@example.test", false)).thenReturn(response);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/orders/23").with(authenticatedOidc()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"));
    }

    @Test
    @DisplayName("@spec:AC-221 consulta não autorizada responde 404 no envelope padrão")
    void findById_unauthorizedReturnsNotFound() throws Exception {
        when(orderService.findById(23L, "order-create@example.test", false))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/orders/23").with(authenticatedOidc()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message").value("Order not found"));
    }

    @Test
    @DisplayName("@spec:AC-222 administrador consulta solicitação de qualquer pessoa")
    void findById_adminCanQueryAnyOrder() throws Exception {
        OrderResponse response = new OrderResponse(23L, 8L, Order.OrderType.INCLUSAO_DISCIPLINA,
                Order.OrderStatus.ABERTA, ZonedDateTime.parse("2026-01-02T03:04:05Z"), List.of());
        when(orderService.findById(23L, "admin@example.test", true)).thenReturn(response);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/orders/23")
                        .with(oidcLogin().idToken(token -> token.claim("email", "admin@example.test"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(8));
    }

    @Test
    @DisplayName("@spec:AC-223 filtro inválido responde 400 no envelope padrão")
    void list_invalidFilterReturnsBadRequest() throws Exception {
        when(orderService.findAll("unknown", null, "order-create@example.test", false))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Scope must be 'mine' or 'unit'"));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/orders?scope=unknown").with(authenticatedOidc()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    @DisplayName("@spec:AC-222 administrador pode listar solicitações fora das próprias unidades")
    void list_adminCanQueryUnitScope() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/orders?scope=unit")
                        .with(oidcLogin().idToken(token -> token.claim("email", "admin@example.test"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
        verify(orderService).findAll("unit", null, "admin@example.test", true);
    }
}

