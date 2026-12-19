package com.gap.api.Service;

import com.gap.api.Model.Entity.Course;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatusCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Year;

/**
 * Gera o número de protocolo da solicitação no formato {@code AAAA-SIGLA-NNNNNN}, na lógica do NUP
 * (Portaria Interministerial 11/2019): código da unidade, sequencial reiniciado a cada ano e ano.
 * O sequencial é por curso e por ano, incrementado de forma atômica no PostgreSQL;
 * como roda na transação da criação, uma falha posterior também desfaz o incremento.
 */
@Service
@RequiredArgsConstructor
public class OrderProtocolService {

    private static final HttpStatusCode UNPROCESSABLE_ENTITY = HttpStatusCode.valueOf(422);
    private static final String NEXT_VALUE_SQL = """
            INSERT INTO protocol_counters (course_id, year, last_value)
            VALUES (?, ?, 1)
            ON CONFLICT (course_id, year)
            DO UPDATE SET last_value = protocol_counters.last_value + 1
            RETURNING last_value
            """;

    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    public String nextProtocol(Course course) {
        return nextProtocol(course, Year.now(clock).getValue());
    }

    /**
     * Código do curso no protocolo: a sigla cadastrada ou, enquanto não houver sigla, {@code C} seguido do
     * id do curso (ex.: {@code C12}). Siglas nesse formato são recusadas no cadastro para não colidir.
     */
    static String protocolCode(Course course) {
        String acronym = course.getAcronym();
        return acronym == null || acronym.isBlank() ? "C" + course.getId() : acronym;
    }

    /** Gera o protocolo para um ano específico; o sequencial é independente por curso e por ano. */
    public String nextProtocol(Course course, int year) {
        if (course == null) {
            throw new ResponseStatusException(UNPROCESSABLE_ENTITY,
                    "O usuário não tem curso vinculado; complete o cadastro antes de abrir a solicitação.");
        }
        Long sequence = jdbcTemplate.queryForObject(NEXT_VALUE_SQL, Long.class, course.getId(), year);
        return String.format("%d-%s-%06d", year, protocolCode(course), sequence);
    }
}
