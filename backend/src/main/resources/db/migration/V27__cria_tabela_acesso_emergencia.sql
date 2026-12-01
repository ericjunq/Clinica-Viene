-- Prontuário (Fase 4D — D-007, D-088, D-116, D-122): acesso de emergência ("break-glass") de um profissional sem
-- vínculo, com justificativa (cifrada), prazo e aviso ao MASTER. Somente inclusão: o acesso vence sozinho.

CREATE TABLE acesso_emergencia
(
    id              UUID PRIMARY KEY,
    paciente_id     UUID                     NOT NULL REFERENCES paciente (id),
    profissional_id UUID                     NOT NULL REFERENCES usuario (id),
    justificativa   TEXT                     NOT NULL,
    inicio          TIMESTAMP WITH TIME ZONE NOT NULL,
    fim             TIMESTAMP WITH TIME ZONE NOT NULL,
    ip              VARCHAR(45),
    dispositivo     VARCHAR(300),
    CONSTRAINT acesso_emergencia_periodo_ck CHECK (fim > inicio)
);

CREATE INDEX acesso_emergencia_par_idx ON acesso_emergencia (paciente_id, profissional_id, fim DESC);
CREATE INDEX acesso_emergencia_inicio_idx ON acesso_emergencia (inicio DESC);

CREATE TRIGGER acesso_emergencia_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON acesso_emergencia
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();
