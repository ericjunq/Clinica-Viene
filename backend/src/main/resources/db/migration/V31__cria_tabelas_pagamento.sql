-- Financeiro, etapa 4 (CONTEXTO §8.1–8.4, D-130): pagamentos de um orçamento fechado (vários = pagamento misto),
-- com o snapshot da taxa, do modo de cálculo e dos juros usados (nunca recalcular o passado). Boleto à vista e carnê
-- têm parcelas com vencimento; recebimentos e estornos ficam em lançamentos (somente inclusão).

CREATE TABLE pagamento
(
    id                  UUID PRIMARY KEY,
    orcamento_id        UUID                     NOT NULL REFERENCES orcamento (id),
    forma               VARCHAR(15)              NOT NULL,
    numero_parcelas     SMALLINT                 NOT NULL,
    carne               BOOLEAN                  NOT NULL,
    base                NUMERIC(12, 2)           NOT NULL,
    valor_cobrado       NUMERIC(12, 2)           NOT NULL,
    valor_taxa          NUMERIC(12, 2)           NOT NULL,
    valor_juros         NUMERIC(12, 2)           NOT NULL,
    valor_recebido      NUMERIC(12, 2)           NOT NULL,
    taxa_id             UUID                     NOT NULL REFERENCES configuracao_taxa (id),
    taxa_percentual     NUMERIC(7, 4)            NOT NULL,
    taxa_valor_fixo     NUMERIC(12, 2)           NOT NULL,
    taxa_provedor       VARCHAR(100),
    modo_calculo        VARCHAR(20)              NOT NULL,
    juros_carne_mensal  NUMERIC(7, 4)            NOT NULL,
    situacao            VARCHAR(15)              NOT NULL,
    registrado_por      UUID                     NOT NULL REFERENCES usuario (id),
    registrado_em       TIMESTAMP WITH TIME ZONE NOT NULL,
    cancelado_por       UUID REFERENCES usuario (id),
    cancelado_em        TIMESTAMP WITH TIME ZONE,
    motivo_cancelamento VARCHAR(300),
    versao              BIGINT                   NOT NULL,
    CONSTRAINT pagamento_forma_ck CHECK (forma IN ('PIX', 'DEBITO', 'CREDITO', 'BOLETO', 'DINHEIRO')),
    CONSTRAINT pagamento_parcelas_ck CHECK (numero_parcelas BETWEEN 1 AND 12
        AND (numero_parcelas = 1 OR forma IN ('CREDITO', 'BOLETO'))),
    CONSTRAINT pagamento_carne_ck CHECK (carne = (forma = 'BOLETO' AND numero_parcelas > 1)),
    CONSTRAINT pagamento_valores_ck CHECK (base > 0 AND valor_cobrado >= base AND valor_taxa >= 0 AND valor_juros >= 0
        AND valor_cobrado = base + valor_taxa + valor_juros),
    CONSTRAINT pagamento_recebido_ck CHECK (valor_recebido >= 0 AND valor_recebido <= valor_cobrado),
    CONSTRAINT pagamento_modo_ck CHECK (modo_calculo IN ('GARANTIR_LIQUIDO', 'ACRESCIMO_SIMPLES')),
    CONSTRAINT pagamento_situacao_ck CHECK (situacao IN ('PENDENTE', 'PARCIAL', 'QUITADO', 'CANCELADO', 'ESTORNADO')),
    CONSTRAINT pagamento_cancelado_ck CHECK ((situacao IN ('CANCELADO', 'ESTORNADO')) = (cancelado_em IS NOT NULL)
        AND (cancelado_em IS NULL OR motivo_cancelamento IS NOT NULL))
);

CREATE INDEX pagamento_orcamento_idx ON pagamento (orcamento_id, registrado_em);

CREATE TABLE parcela
(
    id           UUID PRIMARY KEY,
    pagamento_id UUID                     NOT NULL REFERENCES pagamento (id),
    numero       SMALLINT                 NOT NULL,
    valor        NUMERIC(12, 2)           NOT NULL,
    valor_pago   NUMERIC(12, 2)           NOT NULL,
    vencimento   DATE                     NOT NULL,
    situacao     VARCHAR(15)              NOT NULL,
    quitada_em   TIMESTAMP WITH TIME ZONE,
    CONSTRAINT parcela_numero_uk UNIQUE (pagamento_id, numero),
    CONSTRAINT parcela_valor_ck CHECK (valor > 0 AND valor_pago >= 0 AND valor_pago <= valor),
    CONSTRAINT parcela_situacao_ck CHECK (situacao IN ('PENDENTE', 'PAGA', 'CANCELADA')),
    CONSTRAINT parcela_paga_ck CHECK ((situacao = 'PAGA') = (valor_pago = valor AND quitada_em IS NOT NULL))
);

CREATE INDEX parcela_vencimento_idx ON parcela (situacao, vencimento);

CREATE TABLE lancamento_pagamento
(
    id             UUID PRIMARY KEY,
    pagamento_id   UUID                     NOT NULL REFERENCES pagamento (id),
    parcela_id     UUID REFERENCES parcela (id),
    tipo           VARCHAR(15)              NOT NULL,
    valor          NUMERIC(12, 2)           NOT NULL,
    observacao     VARCHAR(300),
    registrado_por UUID                     NOT NULL REFERENCES usuario (id),
    registrado_em  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT lancamento_pagamento_tipo_ck CHECK (tipo IN ('RECEBIMENTO', 'ESTORNO')),
    CONSTRAINT lancamento_pagamento_valor_ck CHECK (valor > 0)
);

CREATE INDEX lancamento_pagamento_idx ON lancamento_pagamento (pagamento_id, registrado_em);

CREATE TRIGGER lancamento_pagamento_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON lancamento_pagamento
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();
