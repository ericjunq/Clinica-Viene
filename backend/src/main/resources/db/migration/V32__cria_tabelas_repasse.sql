-- Financeiro, etapa 5 (CONTEXTO §8.1, §8.6, D-131): permissão de estorno pela recepção (configurável pelo MASTER/DEV),
-- repasse ao profissional por pagamento e item (snapshot do % vigente, sobre o valor cheio — D-012/D-126), liberado
-- conforme o momento configurado, e acertos (pagamentos ao profissional). Configuração e acertos: somente inclusão.

CREATE TABLE configuracao_permissao_financeira
(
    id                  UUID PRIMARY KEY,
    admin_pode_estornar BOOLEAN                  NOT NULL,
    criado_por          UUID                     NOT NULL REFERENCES usuario (id),
    criado_em           TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX configuracao_permissao_financeira_idx ON configuracao_permissao_financeira (criado_em DESC);

CREATE TRIGGER configuracao_permissao_financeira_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON configuracao_permissao_financeira
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();

CREATE TABLE repasse
(
    id                      UUID PRIMARY KEY,
    pagamento_id            UUID                     NOT NULL REFERENCES pagamento (id),
    item_orcamento_id       UUID                     NOT NULL REFERENCES item_orcamento (id),
    profissional_id         UUID                     NOT NULL REFERENCES usuario (id),
    valor_procedimento      NUMERIC(12, 2)           NOT NULL,
    percentual_profissional NUMERIC(7, 4),
    valor                   NUMERIC(12, 2)           NOT NULL,
    momento                 VARCHAR(20)              NOT NULL,
    valor_liberado          NUMERIC(12, 2)           NOT NULL,
    valor_pago              NUMERIC(12, 2)           NOT NULL,
    situacao                VARCHAR(15)              NOT NULL,
    criado_em               TIMESTAMP WITH TIME ZONE NOT NULL,
    atualizado_em           TIMESTAMP WITH TIME ZONE NOT NULL,
    versao                  BIGINT                   NOT NULL,
    CONSTRAINT repasse_pagamento_item_uk UNIQUE (pagamento_id, item_orcamento_id),
    CONSTRAINT repasse_percentual_ck CHECK (percentual_profissional IS NULL
        OR (percentual_profissional >= 0 AND percentual_profissional <= 100)),
    CONSTRAINT repasse_valor_ck CHECK (valor >= 0 AND valor_liberado >= 0 AND valor_liberado <= valor AND valor_pago >= 0),
    CONSTRAINT repasse_momento_ck CHECK (momento IN ('IMEDIATO', 'CONFORME_PAGAMENTO', 'NA_CONTRATACAO')),
    CONSTRAINT repasse_situacao_ck CHECK (situacao IN ('ATIVO', 'CANCELADO'))
);

CREATE INDEX repasse_profissional_idx ON repasse (profissional_id, criado_em);

CREATE TABLE acerto_repasse
(
    id              UUID PRIMARY KEY,
    profissional_id UUID                     NOT NULL REFERENCES usuario (id),
    valor           NUMERIC(12, 2)           NOT NULL,
    observacao      VARCHAR(300),
    registrado_por  UUID                     NOT NULL REFERENCES usuario (id),
    registrado_em   TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT acerto_repasse_valor_ck CHECK (valor > 0)
);

CREATE INDEX acerto_repasse_profissional_idx ON acerto_repasse (profissional_id, registrado_em);

CREATE TRIGGER acerto_repasse_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON acerto_repasse
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();
