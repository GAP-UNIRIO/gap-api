package com.gap.api.Service;

import com.gap.api.Model.DTO.OrderSensitiveDataResponse;
import com.gap.api.Model.Entity.ApprovalStage;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.OrderSensitiveData;
import com.gap.api.Model.Entity.OrgUnit;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.OrderRepository;
import com.gap.api.Repository.OrderSensitiveDataRepository;
import com.gap.api.Repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderSensitiveDataServiceTest {

    @Mock private OrderSensitiveDataRepository repository;
    @Mock private OrderRepository orderRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private OrderSensitiveDataService service;

    private User reader;
    private Order order;
    private OrgUnit secretaria;

    @BeforeEach
    void setUp() {
        secretaria = new OrgUnit();
        secretaria.setId(9L);
        reader = new User();
        reader.setId(3L);
        reader.setEmail("servidor@edu.unirio.br");
        order = new Order();
        order.setId(23L);
        ApprovalStage stage = new ApprovalStage();
        stage.setOrder(order);
        stage.setResponsibleUnit(secretaria);
        order.getApprovalStages().add(stage);
        lenient().when(userRepository.findByEmail(reader.getEmail())).thenReturn(Optional.of(reader));
        lenient().when(orderRepository.findById(23L)).thenReturn(Optional.of(order));
    }

    @Test
    @DisplayName("@spec:AC-234 grava os dados sensíveis em registro próprio ligado à solicitação")
    void store_savesRecordLinkedToOrder() {
        service.store(order, Map.of("medicalJustification", "CID registrado no atestado"));

        ArgumentCaptor<OrderSensitiveData> saved = ArgumentCaptor.forClass(OrderSensitiveData.class);
        verify(repository).save(saved.capture());
        assertSame(order, saved.getValue().getOrder());
        assertEquals("CID registrado no atestado", saved.getValue().getData().get("medicalJustification"));
    }

    @Test
    @DisplayName("@spec:AC-236 sem dados sensíveis nenhum registro é criado")
    void store_nullOrEmpty_createsNothing() {
        service.store(new Order(), null);
        service.store(new Order(), Map.of());

        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("@spec:AC-238 administrador de unidade que recebe a solicitação lê os dados sensíveis")
    void read_adminOfResponsibleUnit_returnsData() {
        reader.getOrgUnits().add(secretaria);
        OrderSensitiveData stored = new OrderSensitiveData();
        stored.setOrder(order);
        stored.setData(Map.of("medicalJustification", "atestado"));
        when(repository.findById(23L)).thenReturn(Optional.of(stored));

        OrderSensitiveDataResponse response = service.read(23L, reader.getEmail(), true);

        assertEquals(23L, response.orderId());
        assertEquals("atestado", response.data().get("medicalJustification"));
    }

    @Test
    @DisplayName("@spec:AC-239 administrador sem vínculo com as unidades da solicitação recebe 404")
    void read_adminOutsideResponsibleUnits_returnsNotFound() {
        OrgUnit otherUnit = new OrgUnit();
        otherUnit.setId(10L);
        reader.getOrgUnits().add(otherUnit);

        assertNotFound(() -> service.read(23L, reader.getEmail(), true));
        verify(repository, never()).findById(anyLong());
    }

    @Test
    @DisplayName("@spec:AC-239 membro da unidade sem papel de administrador recebe 404")
    void read_nonAdminMember_returnsNotFound() {
        reader.getOrgUnits().add(secretaria);

        assertNotFound(() -> service.read(23L, reader.getEmail(), false));
        verify(repository, never()).findById(anyLong());
    }

    @Test
    @DisplayName("@spec:AC-239 solicitação inexistente ou sem dados sensíveis responde 404")
    void read_missingOrderOrData_returnsNotFound() {
        reader.getOrgUnits().add(secretaria);
        when(orderRepository.findById(99L)).thenReturn(Optional.empty());
        when(repository.findById(23L)).thenReturn(Optional.empty());

        assertNotFound(() -> service.read(99L, reader.getEmail(), true));
        assertNotFound(() -> service.read(23L, reader.getEmail(), true));
    }

    private void assertNotFound(org.junit.jupiter.api.function.Executable call) {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class, call);
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }
}
