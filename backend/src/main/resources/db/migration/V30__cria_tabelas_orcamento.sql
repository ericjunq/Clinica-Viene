-- Financeiro, etapa 2 (CONTEXTO §8.1, D-126, D-128): orçamento do paciente com itens (categoria, profissional, valor)
-- e desconto por item (% ou valor, com motivo). Acima do limite (ou se a clínica ficaria no prejuízo), o desconto
-- espera a aprovação do MASTER. Aberto = editável; fechado = não muda mais (vai para os pagamentos); cancelado fica.

CREATE TABLE orcamento
(
    id                  UUID PRIMARY KEY,
    paciente_id         UUID                     NOT NULL REFERENCES paciente (id),
    situacao            VARCHAR(15)              NOT NULL,
    observacao          VARCHAR(500),
    criado_por          UUID                     NOT NULL REFERENCES usuario (id),
    criado_em           TIMESTAMP WITH TIME ZONE NOT NULL,
    atualizado_em       TIMESTAMP WITH TIME ZONE NOT NULL,
    fechado_por         UUID REFERENCES usuario (id),
    fechado_em          TIMESTAMP WITH TIME ZONE,
    cancelado_por       UUID REFERENCES usuario (id),
    cancelado_em        TIMESTAMP WITH TIME ZONE,
    motivo_cancelamento VARCHAR(300),
    versao              BIGINT                   NOT NULL,
    CONSTRAINT orcamento_situacao_ck CHECK (situacao IN ('ABERTO', 'FECHADO', 'CANCELADO')),
    CONSTRAINT orcamento_fechado_ck CHECK ((situacao = 'FECHADO') = (fechado_em IS NOT NULL)),
    CONSTRAINT orcamento_cancelado_ck CHECK ((situacao = 'CANCELADO') = (cancelado_em IS NOT NULL))
);

CREATE INDEX orcamento_paciente_idx ON orcamento (paciente_id, criado_em DESC);

CREATE TABLE item_orcamento
(
    id                   UUID PRIMARY KEY,
    orcamento_id         UUID                     NOT NULL REFERENCES orcamento (id),
    ordem                SMALLINT                 NOT NULL,
    categoria_id         UUID                     NOT NULL REFERENCES categoria_procedimento (id),
    descricao            VARCHAR(300),
    profissional_id      UUID                     NOT NULL REFERENCES usuario (id),
    valor_procedimento   NUMERIC(12, 2)           NOT NULL,
    desconto_tipo        VARCHAR(15),
    desconto_percentual  NUMERIC(7, 4),
    desconto_informado   NUMERIC(12, 2),
    valor_desconto       NUMERIC(12, 2)           NOT NULL,
    valor_final          NUMERIC(12, 2)           NOT NULL,
    desconto_motivo      VARCHAR(300),
    desconto_situacao    VARCHAR(25)              NOT NULL,
    desconto_pedido_por  UUID REFERENCES usuario (id),
    desconto_decidido_por UUID REFERENCES usuario (id),
    desconto_decidido_em TIMESTAMP WITH TIME ZONE,
    desconto_resposta    VARCHAR(300),
    CONSTRAINT item_orcamento_ordem_uk UNIQUE (orcamento_id, ordem),
    CONSTRAINT item_orcamento_valor_ck CHECK (valor_procedimento > 0),
    CONSTRAINT item_orcamento_desconto_tipo_ck CHECK (desconto_tipo IS NULL OR desconto_tipo IN ('PERCENTUAL', 'VALOR')),
    CONSTRAINT item_orcamento_desconto_ck CHECK (valor_desconto >= 0 AND valor_desconto <= valor_procedimento),
    CONSTRAINT item_orcamento_final_ck CHECK (valor_final = valor_procedimento - valor_desconto),
    CONSTRAINT item_orcamento_motivo_ck CHECK (valor_desconto = 0 OR desconto_motivo IS NOT NULL),
    CONSTRAINT item_orcamento_situacao_ck CHECK (desconto_situacao IN (
        'SEM_DESCONTO', 'DENTRO_DO_LIMITE', 'AGUARDANDO_APROVACAO', 'APROVADO', 'RECUSADO'))
);

CREATE INDEX item_orcamento_desconto_idx ON item_orcamento (desconto_situacao);
