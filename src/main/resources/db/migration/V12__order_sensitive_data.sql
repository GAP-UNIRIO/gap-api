-- Dados sensíveis da solicitação (ex.: justificativa médica) guardados fora de orders.extra_data.
CREATE TABLE order_sensitive_data (
    order_id bigint NOT NULL,
    data jsonb NOT NULL,
    created_at timestamp with time zone NOT NULL,
    CONSTRAINT pk_order_sensitive_data PRIMARY KEY (order_id),
    CONSTRAINT fk_order_sensitive_data_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE
);
