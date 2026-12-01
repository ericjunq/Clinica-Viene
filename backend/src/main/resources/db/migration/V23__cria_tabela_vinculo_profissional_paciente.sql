-- Prontuário (Fase 4A — D-004, D-088, D-116, D-118): vínculo profissional↔paciente. É o que dá ao profissional acesso
-- à ficha de saúde e ao prontuário do paciente. Criado no check-in da primeira consulta com aquele profissional, ou
-- pela recepção/MASTER com motivo; encerrado pela recepção/MASTER (com motivo), por transferência ou, sozinho, após
-- um período sem atendimento e sem consulta futura. Nunca é apagado: o histórico de quem teve acesso fica.

CREATE TABLE vinculo_profissional_paciente
(
    id                    UUID PRIMARY KEY,
    paciente_id           UUID                     NOT NULL REFERENCES paciente (id),
    profissional_id       UUID                     NOT NULL REFERENCES usuario (id),
    origem                VARCHAR(15)              NOT NULL,
    inicio                TIMESTAMP WITH TIME ZONE NOT NULL,
    -- quem criou (no check-in: quem registrou a chegada)
    criado_por            UUID                     NOT NULL REFERENCES usuario (id),
    motivo                VARCHAR(300)             NOT NULL,
    -- vínculo encerrado por transferência que deu origem a este
    vinculo_anterior_id   UUID REFERENCES vinculo_profissional_paciente (id),
    fim                   TIMESTAMP WITH TIME ZONE,
    -- vazio com fim preenchido = encerrado automaticamente (inatividade)
    encerrado_por         UUID REFERENCES usuario (id),
    motivo_encerramento   VARCHAR(300),
    versao                BIGINT                   NOT NULL,
    CONSTRAINT vinculo_origem_ck CHECK (origem IN ('CHECKIN', 'MANUAL', 'TRANSFERENCIA')),
    CONSTRAINT vinculo_periodo_ck CHECK (fim IS NULL OR fim >= inicio),
    CONSTRAINT vinculo_encerramento_ck CHECK ((fim IS NULL) = (motivo_encerramento IS NULL)),
    CONSTRAINT vinculo_transferencia_ck CHECK ((origem = 'TRANSFERENCIA') = (vinculo_anterior_id IS NOT NULL))
);

-- no máximo um vínculo ativo por paciente e profissional
CREATE UNIQUE INDEX vinculo_ativo_uk ON vinculo_profissional_paciente (paciente_id, profissional_id) WHERE fim IS NULL;
CREATE INDEX vinculo_paciente_idx ON vinculo_profissional_paciente (paciente_id, inicio);
CREATE INDEX vinculo_profissional_ativo_idx ON vinculo_profissional_paciente (profissional_id) WHERE fim IS NULL;
