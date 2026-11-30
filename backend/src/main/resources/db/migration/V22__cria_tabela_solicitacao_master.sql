-- Solicitação de novo MASTER (D-114): só o DEV cria MASTER; o MASTER pede ao DEV, que atende (cria o usuário com
-- estes dados) ou recusa. O registro nunca é apagado: só muda de situação. CPF cifrado (D-052) + hash.

CREATE TABLE solicitacao_master
(
    id                UUID PRIMARY KEY,
    nome_completo     VARCHAR(150)             NOT NULL,
    cpf               TEXT                     NOT NULL,
    cpf_hash          VARCHAR(64)              NOT NULL,
    email             VARCHAR(254)             NOT NULL,
    telefone          VARCHAR(20),
    justificativa     VARCHAR(500)             NOT NULL,
    situacao          VARCHAR(15)              NOT NULL,
    solicitado_por    UUID                     NOT NULL REFERENCES usuario (id),
    solicitado_em     TIMESTAMP WITH TIME ZONE NOT NULL,
    respondido_por    UUID REFERENCES usuario (id),
    respondido_em     TIMESTAMP WITH TIME ZONE,
    resposta_motivo   VARCHAR(300),
    usuario_criado_id UUID REFERENCES usuario (id),
    versao            BIGINT                   NOT NULL,
    CONSTRAINT solicitacao_master_situacao_ck CHECK (situacao IN ('PENDENTE', 'ATENDIDA', 'RECUSADA', 'CANCELADA')),
    CONSTRAINT solicitacao_master_resposta_ck CHECK ((situacao = 'PENDENTE') = (respondido_em IS NULL)),
    CONSTRAINT solicitacao_master_usuario_ck CHECK ((situacao = 'ATENDIDA') = (usuario_criado_id IS NOT NULL))
);

CREATE INDEX solicitacao_master_situacao_idx ON solicitacao_master (situacao, solicitado_em);
-- no máximo uma solicitação pendente por CPF
CREATE UNIQUE INDEX solicitacao_master_pendente_cpf_uk ON solicitacao_master (cpf_hash) WHERE situacao = 'PENDENTE';
