-- Pedido de orçamento do profissional à recepção (D-140): ao atender, o profissional envia os procedimentos do registro
-- de atendimento (categoria + descrição, vindos do prontuário, sem as anotações clínicas) e, se quiser, o valor de cada
-- um. A recepção completa os valores que faltarem e cria o orçamento. Um pedido por registro.

CREATE TABLE pedido_orcamento
(
    id              UUID PRIMARY KEY,
    paciente_id     UUID                     NOT NULL REFERENCES paciente (id),
    profissional_id UUID                     NOT NULL REFERENCES usuario (id),
    registro_id     UUID                     NOT NULL REFERENCES registro_atendimento (id),
    enviado_em      TIMESTAMP WITH TIME ZONE NOT NULL,
    situacao        VARCHAR(20)              NOT NULL,
    orcamento_id    UUID REFERENCES orcamento (id),
    atendido_por    UUID REFERENCES usuario (id),
    atendido_em     TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pedido_orcamento_registro_uk UNIQUE (registro_id),
    CONSTRAINT pedido_orcamento_situacao_ck CHECK (situacao IN ('PENDENTE', 'ATENDIDO')),
    CONSTRAINT pedido_orcamento_atendido_ck CHECK (situacao = 'PENDENTE' OR orcamento_id IS NOT NULL)
);

CREATE INDEX pedido_orcamento_paciente_idx ON pedido_orcamento (paciente_id, situacao);

-- Itens do pedido: copiados do registro de atendimento (não mudam).
CREATE TABLE item_pedido_orcamento
(
    id             UUID PRIMARY KEY,
    pedido_id      UUID          NOT NULL REFERENCES pedido_orcamento (id),
    ordem          SMALLINT      NOT NULL,
    categoria_id   UUID          NOT NULL REFERENCES categoria_procedimento (id),
    categoria_nome VARCHAR(80)   NOT NULL,
    descricao      VARCHAR(500)  NOT NULL,
    valor_sugerido NUMERIC(12, 2),
    CONSTRAINT item_pedido_orcamento_ordem_uk UNIQUE (pedido_id, ordem),
    CONSTRAINT item_pedido_orcamento_valor_ck CHECK (valor_sugerido IS NULL OR valor_sugerido > 0)
);

CREATE TRIGGER item_pedido_orcamento_somente_inclusao
    BEFORE UPDATE OR DELETE
    ON item_pedido_orcamento
    FOR EACH ROW
EXECUTE FUNCTION rejeita_alteracao();
