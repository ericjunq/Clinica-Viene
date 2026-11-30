-- Solicitação de MASTER (D-114, D-117): só o DEV cria ou promove MASTER; o MASTER pede ao DEV um novo MASTER (tipo
-- NOVO: o DEV cria o usuário com estes dados) ou a promoção de um ADMIN (tipo PROMOCAO: o DEV muda o perfil dele), ou
-- o DEV recusa. O registro nunca é apagado: só muda de situação. CPF cifrado (D-052) + hash; na promoção, nome, CPF e
-- e-mail são copiados do ADMIN no momento do pedido.

CREATE TABLE solicitacao_master
(
    id                UUID PRIMARY KEY,
    tipo              VARCHAR(10)              NOT NULL,
    -- ADMIN a promover (só no tipo PROMOCAO)
    usuario_alvo_id   UUID REFERENCES usuario (id),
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
    CONSTRAINT solicitacao_master_tipo_ck CHECK (tipo IN ('NOVO', 'PROMOCAO')),
    CONSTRAINT solicitacao_master_alvo_ck CHECK ((tipo = 'PROMOCAO') = (usuario_alvo_id IS NOT NULL)),
    CONSTRAINT solicitacao_master_situacao_ck CHECK (situacao IN ('PENDENTE', 'ATENDIDA', 'RECUSADA', 'CANCELADA')),
    CONSTRAINT solicitacao_master_resposta_ck CHECK ((situacao = 'PENDENTE') = (respondido_em IS NULL)),
    -- usuário criado só existe num pedido de novo MASTER atendido (na promoção, o usuário é o alvo)
    CONSTRAINT solicitacao_master_usuario_ck CHECK ((situacao = 'ATENDIDA' AND tipo = 'NOVO') = (usuario_criado_id IS NOT NULL))
);

CREATE INDEX solicitacao_master_situacao_idx ON solicitacao_master (situacao, solicitado_em);
-- no máximo uma solicitação pendente por pessoa (CPF), de qualquer tipo
CREATE UNIQUE INDEX solicitacao_master_pendente_cpf_uk ON solicitacao_master (cpf_hash) WHERE situacao = 'PENDENTE';
