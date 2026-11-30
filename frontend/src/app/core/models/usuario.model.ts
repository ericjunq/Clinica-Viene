export type Perfil = 'DEV' | 'MASTER' | 'ADMIN' | 'PROFISSIONAL';
export type StatusUsuario = 'ATIVO' | 'INATIVO';
export type AreaAtuacao =
  | 'ODONTOLOGIA'
  | 'PSICOLOGIA'
  | 'MEDICINA'
  | 'NUTRICAO'
  | 'FISIOTERAPIA'
  | 'FONOAUDIOLOGIA'
  | 'ENFERMAGEM'
  | 'OUTRA';
export type ConselhoProfissional =
  'CRO' | 'CRP' | 'CRM' | 'CRN' | 'CREFITO' | 'CRFA' | 'COREN' | 'OUTRO';

/** Usuário como a API devolve (CPF sempre mascarado). */
export interface Usuario {
  id: string;
  nomeCompleto: string;
  cpfMascarado: string | null;
  email: string;
  telefone: string | null;
  perfil: Perfil;
  status: StatusUsuario;
  areaAtuacao: AreaAtuacao | null;
  conselho: ConselhoProfissional | null;
  numeroRegistro: string | null;
  ufRegistro: string | null;
  trocarSenha: boolean;
  doisFatoresAtivo: boolean;
  criadoEm: string;
}

export interface RegistroProfissional {
  areaAtuacao: AreaAtuacao | null;
  conselho: ConselhoProfissional | null;
  numeroRegistro: string | null;
  ufRegistro: string | null;
}

export interface AtualizacaoUsuario extends RegistroProfissional {
  nomeCompleto: string;
  email: string;
  telefone: string | null;
}

export interface NovoUsuario {
  nomeCompleto: string;
  cpf: string;
  email: string;
  telefone: string | null;
  perfil: Perfil;
  areaAtuacao: AreaAtuacao | null;
  conselho: ConselhoProfissional | null;
  numeroRegistro: string | null;
  ufRegistro: string | null;
  senhaProvisoria: string;
}

export type SituacaoSolicitacaoMaster = 'PENDENTE' | 'ATENDIDA' | 'RECUSADA' | 'CANCELADA';

/** NOVO: criar um MASTER; PROMOCAO: promover um ADMIN existente (D-117). */
export type TipoSolicitacaoMaster = 'NOVO' | 'PROMOCAO';

/** Pedido de um MASTER para o DEV criar outro MASTER ou promover um ADMIN (D-114, D-117). CPF sempre mascarado. */
export interface SolicitacaoMaster {
  id: string;
  tipo: TipoSolicitacaoMaster;
  /** ADMIN a promover (só no tipo PROMOCAO). */
  usuarioAlvoId: string | null;
  nomeCompleto: string;
  cpfMascarado: string | null;
  email: string;
  telefone: string | null;
  justificativa: string;
  situacao: SituacaoSolicitacaoMaster;
  solicitadoPor: string | null;
  solicitadoEm: string;
  respondidoPor: string | null;
  respondidoEm: string | null;
  respostaMotivo: string | null;
  usuarioCriadoId: string | null;
}

export interface NovaSolicitacaoMaster {
  nomeCompleto: string;
  cpf: string;
  email: string;
  telefone: string | null;
  justificativa: string;
}
