package com.gap.api.Service;

import com.gap.api.Model.DTO.OrderRequest;
import com.gap.api.Model.DTO.OrderResponse;
import com.gap.api.Model.Entity.Course;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.OrderRepository;
import com.gap.api.Repository.UserRepository;
import com.gap.api.Service.Interface.IOrderStatusService;
import com.gap.api.Service.Interface.IStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/** Regras de abertura da solicitação: protocolo, tipo aberto e dados sensíveis. */
@ExtendWith(MockitoExtension.class)
class OrderOpeningRulesTest {

    @Mock private OrderRepository orderRepository;
    @Mock private UserRepository userRepository;
    @Mock private IStorageService storageService;
    @Mock private WorkflowEngineService workflowEngineService;
    @Mock private ApprovalDecisionService approvalDecisionService;
    @Mock private IOrderStatusService orderStatusService;
    @Mock private NotificationService notificationService;
    @Mock private OrderTypeAvailabilityService orderTypeAvailabilityService;
    @Mock private OrderProtocolService orderProtocolService;
    @Mock private OrderSensitiveDataService orderSensitiveDataService;
    @InjectMocks private OrderService orderService;

    private User user;
    private Course course;

    @BeforeEach
    void setUp() {
        course = new Course();
        course.setId(5L);
        course.setName("Sistemas de Informação");
        course.setAcronym("BSI");
        user = new User();
        user.setId(7L);
        user.setEmail("aluno@edu.unirio.br");
        user.setCourse(course);
    }

    @Test
    @DisplayName("@spec:AC-224 POST /orders grava o protocolo gerado para o curso do aluno e o devolve na resposta")
    void create_assignsProtocolFromStudentCourse() {
        givenUserAndOrderSave();
        when(orderProtocolService.nextProtocol(course)).thenReturn("2026-BSI-000001");

        OrderResponse response = orderService.create(request(null), user.getEmail());

        ArgumentCaptor<Order> saved = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(saved.capture());
        assertEquals("2026-BSI-000001", saved.getValue().getProtocolNumber());
        assertEquals("2026-BSI-000001", response.protocolNumber());
    }

    @Test
    @DisplayName("@spec:AC-230 tipo fechado no curso do aluno impede a abertura com 422 sem persistir")
    void create_closedOrderType_rejectsBeforePersistence() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        doThrow(new ResponseStatusException(HttpStatusCode.valueOf(422), "fechado"))
                .when(orderTypeAvailabilityService).assertOpen(course, Order.OrderType.TRANCAMENTO_DE_MATRICULA);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> orderService.create(request(null), user.getEmail()));

        assertEquals(HttpStatusCode.valueOf(422), exception.getStatusCode());
        verifyNoInteractions(orderRepository, orderProtocolService, workflowEngineService, orderSensitiveDataService);
    }

    @Test
    @DisplayName("@spec:AC-234 dados sensíveis são entregues ao armazenamento separado, vinculados à solicitação")
    void create_storesSensitiveDataSeparately() {
        givenUserAndOrderSave();
        Map<String, Object> sensitive = Map.of("medicalJustification", "CID registrado no atestado");

        orderService.create(request(sensitive), user.getEmail());

        ArgumentCaptor<Order> stored = ArgumentCaptor.forClass(Order.class);
        verify(orderSensitiveDataService).store(stored.capture(), eq(sensitive));
        assertEquals(23L, stored.getValue().getId());
        assertFalse(stored.getValue().getExtraData().containsKey("medicalJustification"));
    }

    @Test
    @DisplayName("@spec:AC-235 a resposta da solicitação não expõe os dados sensíveis")
    void create_responseDoesNotExposeSensitiveData() {
        givenUserAndOrderSave();

        OrderResponse response = orderService.create(
                request(Map.of("medicalJustification", "CID registrado no atestado")), user.getEmail());

        assertTrue(Arrays.stream(OrderResponse.class.getRecordComponents())
                .noneMatch(component -> component.getName().toLowerCase().contains("sensitive")));
        assertFalse(response.toString().contains("CID registrado no atestado"));
    }

    @Test
    @DisplayName("@spec:AC-236 sem dados sensíveis nada é enviado ao armazenamento separado com conteúdo")
    void create_withoutSensitiveData_passesNothing() {
        givenUserAndOrderSave();

        orderService.create(request(null), user.getEmail());

        verify(orderSensitiveDataService).store(any(Order.class), isNull());
    }

    private void givenUserAndOrderSave() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            if (order.getId() == null) order.setId(23L);
            return order;
        });
    }

    private OrderRequest request(Map<String, Object> sensitiveData) {
        return new OrderRequest(7L, Order.OrderType.TRANCAMENTO_DE_MATRICULA, Map.of("reason", "test"),
                List.of(), sensitiveData);
    }
}
