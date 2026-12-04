-- Financeiro (Fase 5 — CONTEXTO §8, D-126): taxas por forma de pagamento, % de repasse por categoria e configurações
-- gerais. Tudo somente inclusão: mudar = nova linha com vigência a partir de uma data (nunca retroativa); vale a de
-- vigência mais recente até a data (empate: a gravada por último). Pagamentos guardam o que usaram (snapshot).

CREATE TABLE configuracao_taxa
(
    id              UUID PRIMARY KEY,
    forma           VARCHAR(20)              NOT NULL,
    parcelas        SMALLINT                 NOT NULL,
    percentual      NUMERIC(7, 4)            NOT NULL,
    valor_fixo      NUMERIC(12, 2)           NOT NULL,
    provedor        VARCHAR(80),
    vigencia_inicio DATE                     NOT NULL,
    criado_por      UUID                     NOT NULL REFERENCES usuario (id),
    criado_em       TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT configuracao_taxa_forma_ck CHECK (forma IN ('PIX', 'DEBITO', 'CREDITO', 'BOLETO', 'DINHEIRO')),
    CONSTRAINT configuracao_taxa_parcelas_ck CHECK (parcelas BETWEEN 1 AND 12 AND (forma = 'CREDITO' OR parcelas = 1)),
    -- abaixo de 100%: no modo "garantir o líquido" o valor cobrado divide por (1 − taxa)
    CONSTRAINT configuracao_taxa_percentual_ck CHECK (percentual >= 0 AND percentual < 100),
    CONSTRAINT configuracao_taxa_valor_fixo_ck CHECK (valor_fixo >= 0)
);

CREATE INDEX configuracao_taxa_vigencia_idx ON configuracao_taxa (forma, parcelas, vigencia_inicio DESC, criado_em DESC);

CREATE TABLE configuracao_repasse
(
    id                      UUID PRIMARY KEY,
    categoria_id            UUID                     NOT NULL REFERENCES categoria_procedimento (id),
    percentual_profissional NUMERIC(7, 4)            NOT NULL,
    vigencia_inicio         DATE                     NOT NULL,
    criado_por              UUID                     NOT NULL REFERENCES usuario (id),
    criado_em               TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT configuracao_repasse_percentual_ck CHECK (percentual_profissional BETWEEN 0 AND 100)
);

CREATE INDEX configuracao_repasse_vigencia_idx ON configuracao_repasse (categoria_id, vigencia_inicio DESC, criado_em DESC);

-- Configurações gerais do financeiro: vale a gravada por último.
CREATE TABLE configuracao_financeira
(
    id                         UUID PRIMARY KEY,
    limite_desconto_percentual NUMERIC(7, 4)            NOT NULL,
    modo_calculo               VARCHAR(20)              NOT NULL,
    momento_repasse_carne      VARCHAR(20)              NOT NULL,
    juros_carne_mensal         NUMERIC(7, 4)            NOT NULL,
    criado_por                 UUID                     NOT NULL REFERENCES usuario (id),
    criado_em                  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT configuracao_financeira_limite_ck CHECK (limite_desconto_percentual BETWEEN 0 AND 100),
    CONSTRAINT configuracao_financeira_modo_ck CHECK (modo_calculo IN ('GARANTIR_LIQUIDO', 'ACRESCIMO_SIMPLES')),
    CONSTRAINT configuracao_financeira_repasse_ck CHECK (momento_repasse_carne IN ('CONFORME_PAGAMENTO', 'NA_CONTRATACAO')),
    CONSTRAINT configuracao_financeira_juros_ck CHECK (juros_carne_mensal >= 0 AND juros_carne_mensal < 100)
);

CREATE INDEX configuracao_financeira_criado_idx ON configuracao_financeira (criado_em DESC);

CREATE TRIGGER configuracao_taxa_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON configuracao_taxa
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();

CREATE TRIGGER configuracao_repasse_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON configuracao_repasse
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();

CREATE TRIGGER configuracao_financeira_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON configuracao_financeira
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();
