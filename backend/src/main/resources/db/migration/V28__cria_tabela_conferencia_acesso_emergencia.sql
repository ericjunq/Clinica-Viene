-- Prontuário (D-125): o MASTER confere cada acesso de emergência depois de aberto — "conferido" ou "questionado"
-- (com comentário). Uma conferência por acesso; somente inclusão.

CREATE TABLE conferencia_acesso_emergencia
(
    id            UUID PRIMARY KEY,
    acesso_id     UUID                     NOT NULL REFERENCES acesso_emergencia (id),
    situacao      VARCHAR(20)              NOT NULL,
    comentario    VARCHAR(1000),
    conferido_por UUID                     NOT NULL REFERENCES usuario (id),
    conferido_em  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT conferencia_acesso_emergencia_acesso_uk UNIQUE (acesso_id),
    CONSTRAINT conferencia_acesso_emergencia_questionado_ck CHECK (situacao <> 'QUESTIONADO' OR comentario IS NOT NULL)
);

CREATE TRIGGER conferencia_acesso_emergencia_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON conferencia_acesso_emergencia
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();
