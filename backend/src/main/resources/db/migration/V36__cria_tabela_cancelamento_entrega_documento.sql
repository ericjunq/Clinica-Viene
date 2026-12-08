-- Fase 6C (D-141): a recepção/MASTER cancela um link de download ainda válido (ex.: enviado ao e-mail errado ou
-- mostrado a quem não devia). Tabela própria, somente inclusão, em vez de uma coluna na entrega_documento — assim a
-- migration só tem CREATE (D-047). Um cancelamento por link.

CREATE TABLE cancelamento_entrega_documento
(
    entrega_id    UUID PRIMARY KEY REFERENCES entrega_documento (id),
    motivo        VARCHAR(300)             NOT NULL,
    cancelado_por UUID                     NOT NULL REFERENCES usuario (id),
    cancelado_em  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TRIGGER cancelamento_entrega_documento_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON cancelamento_entrega_documento
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();
