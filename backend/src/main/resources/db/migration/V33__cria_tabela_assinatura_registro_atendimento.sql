-- Fase 6A (D-136): assinatura do paciente no registro de atendimento com procedimentos. O paciente (ou o responsável
-- legal, se menor) assina na hora, junto do profissional; o PDF assinado vira um documento (tabela documento) e esta
-- tabela liga o registro ao documento. Um documento por registro; somente inclusão.

CREATE TABLE assinatura_registro_atendimento
(
    id           UUID PRIMARY KEY,
    registro_id  UUID                     NOT NULL REFERENCES registro_atendimento (id),
    documento_id UUID                     NOT NULL REFERENCES documento (id),
    criado_em    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT assinatura_registro_atendimento_registro_uk UNIQUE (registro_id),
    CONSTRAINT assinatura_registro_atendimento_documento_uk UNIQUE (documento_id)
);

CREATE TRIGGER assinatura_registro_atendimento_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON assinatura_registro_atendimento
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();
