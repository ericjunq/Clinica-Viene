-- Prontuário (Fase 4A — D-025, D-118): o profissional registra que revisou a ficha de saúde com o paciente antes do
-- atendimento. Abrir a ficha já é auditado; esta é a afirmação explícita de diligência. Somente inclusão.

CREATE TABLE revisao_anamnese
(
    id              UUID PRIMARY KEY,
    ficha_id        UUID                     NOT NULL REFERENCES ficha_anamnese (id),
    profissional_id UUID                     NOT NULL REFERENCES usuario (id),
    -- consulta em que a revisão foi feita (opcional)
    agendamento_id  UUID REFERENCES agendamento (id),
    revisada_em     TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX revisao_anamnese_ficha_idx ON revisao_anamnese (ficha_id, revisada_em);

CREATE TRIGGER revisao_anamnese_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON revisao_anamnese
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();
