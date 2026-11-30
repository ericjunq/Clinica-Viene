-- Agenda: bloqueio de consultório por um período (ex.: manutenção), sem profissional envolvido (D-113).
-- Recepção ou MASTER, com motivo. No período, o consultório sai da disponibilidade de todos os profissionais.
-- Desfazer = marcar como cancelado (o registro fica).

CREATE TABLE bloqueio_consultorio
(
    id             UUID PRIMARY KEY,
    consultorio_id UUID                     NOT NULL REFERENCES consultorio (id),
    inicio         TIMESTAMP WITH TIME ZONE NOT NULL,
    fim            TIMESTAMP WITH TIME ZONE NOT NULL,
    motivo         VARCHAR(300)             NOT NULL,
    criado_por     UUID                     NOT NULL REFERENCES usuario (id),
    criado_em      TIMESTAMP WITH TIME ZONE NOT NULL,
    cancelado_por  UUID REFERENCES usuario (id),
    cancelado_em   TIMESTAMP WITH TIME ZONE,
    CONSTRAINT bloqueio_consultorio_periodo_ck CHECK (fim > inicio),
    CONSTRAINT bloqueio_consultorio_cancelamento_ck CHECK ((cancelado_por IS NULL) = (cancelado_em IS NULL))
);

CREATE INDEX bloqueio_consultorio_periodo_idx ON bloqueio_consultorio (inicio, fim);
