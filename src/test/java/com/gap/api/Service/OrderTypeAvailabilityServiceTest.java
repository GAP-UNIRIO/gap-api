package com.gap.api.Service;

import com.gap.api.Model.DTO.OrderTypeAvailabilityResponse;
import com.gap.api.Model.Entity.Course;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.OrderTypeAvailability;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.CourseRepository;
import com.gap.api.Repository.OrderTypeAvailabilityRepository;
import com.gap.api.Repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderTypeAvailabilityServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-19T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));

    @Mock private OrderTypeAvailabilityRepository repository;
    @Mock private CourseRepository courseRepository;
    @Mock private UserRepository userRepository;

    private OrderTypeAvailabilityService service;
    private User admin;
    private Course course;

    @BeforeEach
    void setUp() {
        service = new OrderTypeAvailabilityService(repository, courseRepository, userRepository, CLOCK);
        admin = new User();
        admin.setId(1L);
        admin.setEmail("admin@edu.unirio.br");
        course = new Course();
        course.setId(5L);
        course.setName("Sistemas de Informação");
    }

    @Test
    @DisplayName("@spec:AC-229 administrador fecha um tipo no curso e a resposta traz o novo estado")
    void update_closesOrderTypeForCourse() {
        when(courseRepository.findById(5L)).thenReturn(Optional.of(course));
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(repository.findByCourse_IdAndOrderType(5L, Order.OrderType.TRANCAMENTO_DE_MATRICULA))
                .thenReturn(Optional.empty());
        when(repository.save(any(OrderTypeAvailability.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderTypeAvailabilityResponse response = service.update(5L, Order.OrderType.TRANCAMENTO_DE_MATRICULA, false,
                admin.getEmail());

        ArgumentCaptor<OrderTypeAvailability> saved = ArgumentCaptor.forClass(OrderTypeAvailability.class);
        verify(repository).save(saved.capture());
        assertSame(course, saved.getValue().getCourse());
        assertFalse(saved.getValue().isOpen());
        assertSame(admin, saved.getValue().getUpdatedBy());
        assertEquals(ZonedDateTime.now(CLOCK), saved.getValue().getUpdatedAt());
        assertEquals(5L, response.courseId());
        assertFalse(response.open());
    }

    @Test
    @DisplayName("@spec:AC-229 administrador reabre um tipo fechado reaproveitando o registro do curso")
    void update_reopensExistingOrderType() {
        OrderTypeAvailability closed = availability(Order.OrderType.TRANCAMENTO_DE_MATRICULA, false);
        when(courseRepository.findById(5L)).thenReturn(Optional.of(course));
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(repository.findByCourse_IdAndOrderType(5L, Order.OrderType.TRANCAMENTO_DE_MATRICULA))
                .thenReturn(Optional.of(closed));
        when(repository.save(closed)).thenReturn(closed);

        OrderTypeAvailabilityResponse response = service.update(5L, Order.OrderType.TRANCAMENTO_DE_MATRICULA, true,
                admin.getEmail());

        assertTrue(closed.isOpen());
        assertTrue(response.open());
    }

    @Test
    @DisplayName("@spec:AC-229 curso inexistente responde 404 e nada é gravado")
    void update_unknownCourse_returnsNotFound() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.update(99L, Order.OrderType.REVISAO_DE_PROVA, false, admin.getEmail()));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("@spec:AC-230 tipo fechado no curso do aluno impede a abertura com 422 e mensagem clara")
    void assertOpen_closedTypeForCourse_throwsUnprocessable() {
        when(repository.findByCourse_IdAndOrderType(5L, Order.OrderType.REVISAO_DE_PROVA))
                .thenReturn(Optional.of(availability(Order.OrderType.REVISAO_DE_PROVA, false)));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.assertOpen(course, Order.OrderType.REVISAO_DE_PROVA));

        assertEquals(HttpStatusCode.valueOf(422), exception.getStatusCode());
        assertTrue(exception.getReason().contains("REVISAO_DE_PROVA"));
        assertTrue(exception.getReason().contains("Sistemas de Informação"));
    }

    @Test
    @DisplayName("@spec:AC-231 tipo sem configuração no curso ou reaberto continua aceitando solicitações")
    void assertOpen_unconfiguredOrOpenType_passes() {
        when(repository.findByCourse_IdAndOrderType(5L, Order.OrderType.REVISAO_DE_PROVA)).thenReturn(Optional.empty());
        when(repository.findByCourse_IdAndOrderType(5L, Order.OrderType.MIGRACAO_CURRICULAR))
                .thenReturn(Optional.of(availability(Order.OrderType.MIGRACAO_CURRICULAR, true)));

        assertDoesNotThrow(() -> service.assertOpen(course, Order.OrderType.REVISAO_DE_PROVA));
        assertDoesNotThrow(() -> service.assertOpen(course, Order.OrderType.MIGRACAO_CURRICULAR));
        assertDoesNotThrow(() -> service.assertOpen(null, Order.OrderType.MIGRACAO_CURRICULAR));
    }

    @Test
    @DisplayName("@spec:AC-231 lista todos os tipos do curso, com os não configurados abertos")
    void findAll_listsEveryTypeWithDefaultOpen() {
        when(courseRepository.findById(5L)).thenReturn(Optional.of(course));
        when(repository.findAllByCourse_Id(5L))
                .thenReturn(List.of(availability(Order.OrderType.TRANCAMENTO_DE_MATRICULA, false)));

        List<OrderTypeAvailabilityResponse> result = service.findAll(5L);

        assertEquals(Order.OrderType.values().length, result.size());
        assertTrue(result.stream().allMatch(item -> item.courseId().equals(5L)));
        assertFalse(result.stream().filter(item -> item.orderType() == Order.OrderType.TRANCAMENTO_DE_MATRICULA)
                .findFirst().orElseThrow().open());
        assertTrue(result.stream().filter(item -> item.orderType() != Order.OrderType.TRANCAMENTO_DE_MATRICULA)
                .allMatch(OrderTypeAvailabilityResponse::open));
        assertNull(result.stream().filter(item -> item.orderType() == Order.OrderType.REVISAO_DE_PROVA)
                .findFirst().orElseThrow().updatedAt());
    }

    @Test
    @DisplayName("@spec:AC-231 listagem de curso inexistente responde 404")
    void findAll_unknownCourse_returnsNotFound() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> service.findAll(99L));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    private OrderTypeAvailability availability(Order.OrderType type, boolean open) {
        OrderTypeAvailability availability = new OrderTypeAvailability();
        availability.setCourse(course);
        availability.setOrderType(type);
        availability.setOpen(open);
        availability.setUpdatedAt(ZonedDateTime.now(CLOCK));
        return availability;
    }
}
