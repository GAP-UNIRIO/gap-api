package com.gap.api.Service;

import com.gap.api.Model.Entity.Course;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatusCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderProtocolServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-19T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));

    @Mock private JdbcTemplate jdbcTemplate;

    private OrderProtocolService service;
    private Course course;

    @BeforeEach
    void setUp() {
        service = new OrderProtocolService(jdbcTemplate, CLOCK);
        course = new Course();
        course.setId(5L);
        course.setName("Sistemas de Informação");
        course.setAcronym("BSI");
    }

    @Test
    @DisplayName("@spec:AC-224 gera protocolo com ano, sigla do curso e sequencial de 6 dígitos")
    void nextProtocol_formatsYearAcronymAndSequence() {
        when(jdbcTemplate.queryForObject(contains("protocol_counters"), eq(Long.class), eq(5L), eq(2026))).thenReturn(1L);

        assertEquals("2026-BSI-000001", service.nextProtocol(course));
    }

    @Test
    @DisplayName("@spec:AC-224 usa o valor devolvido pelo contador do curso no ano corrente")
    void nextProtocol_usesCounterValueForCourseAndYear() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), eq(5L), eq(2026))).thenReturn(42L);

        assertEquals("2026-BSI-000042", service.nextProtocol(course));
    }

    @Test
    @DisplayName("@spec:AC-226 curso sem sigla usa C seguido do id do curso no protocolo")
    void nextProtocol_courseWithoutAcronym_usesCourseIdCode() {
        course.setId(12L);
        course.setAcronym(null);
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), eq(12L), eq(2026))).thenReturn(1L);

        assertEquals("2026-C12-000001", service.nextProtocol(course));
    }

    @Test
    @DisplayName("@spec:AC-226 recusa com 422 quando o usuário não tem curso")
    void nextProtocol_rejectsMissingCourse() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.nextProtocol(null));

        assertEquals(HttpStatusCode.valueOf(422), exception.getStatusCode());
        verifyNoInteractions(jdbcTemplate);
    }
}
