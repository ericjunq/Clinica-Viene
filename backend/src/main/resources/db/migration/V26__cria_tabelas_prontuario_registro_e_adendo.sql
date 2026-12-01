-- Prontuário (Fase 4C — D-116, D-121): um prontuário por paciente; registros de atendimento assinados pelo
-- profissional (conteúdo cifrado + hash) e adendos para correção. Tudo somente inclusão.

CREATE TABLE prontuario
(
    id          UUID PRIMARY KEY,
    paciente_id UUID                     NOT NULL REFERENCES paciente (id),
    criado_em   TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT prontuario_paciente_uk UNIQUE (paciente_id)
);

CREATE TRIGGER prontuario_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON prontuario
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();

-- Registro de um atendimento. "conteudo" (cifrado, AES-GCM) guarda os campos da configuração da área que valiam na
-- hora e o que foi escrito; "hash_conteudo" (SHA-256) prova que nada mudou desde a assinatura.
CREATE TABLE registro_atendimento
(
    id               UUID PRIMARY KEY,
    prontuario_id    UUID                     NOT NULL REFERENCES prontuario (id),
    paciente_id      UUID                     NOT NULL REFERENCES paciente (id),
    profissional_id  UUID                     NOT NULL REFERENCES usuario (id),
    area_atuacao     VARCHAR(30)              NOT NULL,
    -- consulta atendida (opcional: também há registro sem consulta)
    agendamento_id   UUID REFERENCES agendamento (id),
    -- versão da configuração da área usada (vazia = padrão de área não configurada)
    configuracao_id  UUID REFERENCES configuracao_prontuario (id),
    conteudo         TEXT                     NOT NULL,
    hash_conteudo    VARCHAR(64)              NOT NULL,
    -- alerta da ficha de saúde mostrado antes de cirurgia/implante e confirmado pelo profissional (D-118)
    alerta_ficha     VARCHAR(30),
    atendido_em      TIMESTAMP WITH TIME ZONE NOT NULL,
    assinado_em      TIMESTAMP WITH TIME ZONE NOT NULL,
    ip               VARCHAR(45),
    dispositivo      VARCHAR(300)
);

CREATE INDEX registro_atendimento_paciente_idx ON registro_atendimento (paciente_id, atendido_em DESC);
CREATE UNIQUE INDEX registro_atendimento_agendamento_uk ON registro_atendimento (agendamento_id)
    WHERE agendamento_id IS NOT NULL;

CREATE TRIGGER registro_atendimento_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON registro_atendimento
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();

-- Correção ou complemento de um registro (o registro original nunca muda).
CREATE TABLE adendo_registro
(
    id              UUID PRIMARY KEY,
    registro_id     UUID                     NOT NULL REFERENCES registro_atendimento (id),
    profissional_id UUID                     NOT NULL REFERENCES usuario (id),
    texto           TEXT                     NOT NULL,
    hash_conteudo   VARCHAR(64)              NOT NULL,
    criado_em       TIMESTAMP WITH TIME ZONE NOT NULL,
    ip              VARCHAR(45),
    dispositivo     VARCHAR(300)
);

CREATE INDEX adendo_registro_registro_idx ON adendo_registro (registro_id, criado_em);

CREATE TRIGGER adendo_registro_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON adendo_registro
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();
