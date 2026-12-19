-- Protocolo da solicitação no formato AAAA-SIGLA-NNNNNN (RF03).
-- A sigla vem do curso do aluno e o sequencial reinicia por curso e por ano.
ALTER TABLE courses
    ADD COLUMN acronym varchar(10);

ALTER TABLE courses
    ADD CONSTRAINT uk_courses_acronym UNIQUE (acronym);

CREATE TABLE protocol_counters (
    course_id bigint NOT NULL,
    year integer NOT NULL,
    last_value bigint NOT NULL,
    CONSTRAINT pk_protocol_counters PRIMARY KEY (course_id, year),
    CONSTRAINT fk_protocol_counters_course FOREIGN KEY (course_id) REFERENCES courses (id)
);

-- Solicitações anteriores a esta migration continuam sem protocolo.
ALTER TABLE orders
    ADD COLUMN protocol_number varchar(30);

ALTER TABLE orders
    ADD CONSTRAINT uk_orders_protocol_number UNIQUE (protocol_number);
