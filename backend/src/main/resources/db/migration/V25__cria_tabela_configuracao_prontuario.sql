-- Prontuário (Fase 4B — D-116, D-120): o que o registro de atendimento pede em cada área de atuação, definido pelo
-- MASTER (campos pré-definidos ligados/desligados, aviso de sigilo reforçado e se o acesso de emergência é permitido).
-- Cada alteração é uma nova linha (somente inclusão, fica o histórico); vale a mais recente da área. O registro de
-- atendimento guarda os campos que valiam na hora: mudar a configuração não altera o passado.

CREATE TABLE configuracao_prontuario
(
    id                   UUID PRIMARY KEY,
    area_atuacao         VARCHAR(30)              NOT NULL,
    campo_queixa         BOOLEAN                  NOT NULL,
    campo_evolucao       BOOLEAN                  NOT NULL,
    campo_conduta        BOOLEAN                  NOT NULL,
    campo_procedimentos  BOOLEAN                  NOT NULL,
    campo_dente_regiao   BOOLEAN                  NOT NULL,
    campo_encaminhamento BOOLEAN                  NOT NULL,
    sigilo_reforcado     BOOLEAN                  NOT NULL,
    emergencia_permitida BOOLEAN                  NOT NULL,
    criado_por           UUID                     NOT NULL REFERENCES usuario (id),
    criado_em            TIMESTAMP WITH TIME ZONE NOT NULL,
    -- dente/região é um detalhe do procedimento
    CONSTRAINT configuracao_prontuario_dente_ck CHECK (NOT campo_dente_regiao OR campo_procedimentos),
    CONSTRAINT configuracao_prontuario_algum_campo_ck CHECK (
        campo_queixa OR campo_evolucao OR campo_conduta OR campo_procedimentos OR campo_encaminhamento)
);

CREATE INDEX configuracao_prontuario_area_idx ON configuracao_prontuario (area_atuacao, criado_em DESC);

CREATE TRIGGER configuracao_prontuario_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON configuracao_prontuario
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();
