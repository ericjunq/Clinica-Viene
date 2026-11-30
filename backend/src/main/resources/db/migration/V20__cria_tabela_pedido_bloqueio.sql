-- Agenda: pedido de bloqueio de horário feito pela recepção, pendente até o profissional aprovar ou recusar (D-113).
-- Aprovado, vira uma ausência (excecao_agenda) ligada ao pedido. O pedido nunca é apagado: só muda de situação.

CREATE TABLE pedido_bloqueio
(
    id              UUID PRIMARY KEY,
    profissional_id UUID                     NOT NULL REFERENCES usuario (id),
    -- vazio = todos os consultórios
    consultorio_id  UUID REFERENCES consultorio (id),
    inicio          TIMESTAMP WITH TIME ZONE NOT NULL,
    fim             TIMESTAMP WITH TIME ZONE NOT NULL,
    motivo          VARCHAR(300)             NOT NULL,
    situacao        VARCHAR(15)              NOT NULL,
    pedido_por      UUID                     NOT NULL REFERENCES usuario (id),
    pedido_em       TIMESTAMP WITH TIME ZONE NOT NULL,
    respondido_por  UUID REFERENCES usuario (id),
    respondido_em   TIMESTAMP WITH TIME ZONE,
    resposta_motivo VARCHAR(300),
    excecao_id      UUID REFERENCES excecao_agenda (id),
    versao          BIGINT                   NOT NULL,
    CONSTRAINT pedido_bloqueio_periodo_ck CHECK (fim > inicio),
    CONSTRAINT pedido_bloqueio_situacao_ck CHECK (situacao IN ('PENDENTE', 'APROVADO', 'RECUSADO', 'CANCELADO')),
    -- aprovado sempre aponta para a ausência criada; só o aprovado aponta
    CONSTRAINT pedido_bloqueio_excecao_ck CHECK ((situacao = 'APROVADO') = (excecao_id IS NOT NULL)),
    CONSTRAINT pedido_bloqueio_resposta_ck CHECK ((situacao = 'PENDENTE') = (respondido_em IS NULL))
);

CREATE INDEX pedido_bloqueio_profissional_idx ON pedido_bloqueio (profissional_id, situacao, inicio);
