-- Fase 6B (D-137): link para o paciente assinar o registro de procedimento depois — só alternativa para quando não
-- deu para assinar na hora (D-135). O token fica só como hash; a página pede o CPF de quem assina. Gerar um link novo
-- cancela o anterior.

CREATE TABLE pedido_assinatura_registro
(
    id             UUID PRIMARY KEY,
    registro_id    UUID                     NOT NULL REFERENCES registro_atendimento (id),
    token_hash     VARCHAR(64)              NOT NULL,
    criado_por     UUID                     NOT NULL REFERENCES usuario (id),
    criado_em      TIMESTAMP WITH TIME ZONE NOT NULL,
    expira_em      TIMESTAMP WITH TIME ZONE NOT NULL,
    -- e-mail (mascarado) que recebeu o link; vazio = link mostrado na tela pelo profissional
    enviado_para   VARCHAR(120),
    tentativas_cpf INT                      NOT NULL,
    usado_em       TIMESTAMP WITH TIME ZONE,
    cancelado_em   TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pedido_assinatura_registro_token_uk UNIQUE (token_hash)
);

CREATE INDEX pedido_assinatura_registro_registro_idx ON pedido_assinatura_registro (registro_id);
