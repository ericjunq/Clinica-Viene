import { AreaAtuacao } from './usuario.model';

/** Como o vínculo profissional↔paciente começou (D-118). */
export type OrigemVinculo = 'CHECKIN' | 'MANUAL' | 'TRANSFERENCIA';

export const ROTULO_ORIGEM_VINCULO: Record<OrigemVinculo, string> = {
  CHECKIN: 'chegada à consulta',
  MANUAL: 'criado pela recepção',
  TRANSFERENCIA: 'transferência',
};

/**
 * Vínculo profissional↔paciente (D-118): dá ao profissional acesso à ficha de saúde e ao prontuário. Só metadados.
 * {@code encerradoPorNome} vazio com {@code fim}: encerrado automaticamente por inatividade.
 */
export interface Vinculo {
  id: string;
  pacienteId: string;
  profissionalId: string;
  profissionalNome: string | null;
  areaAtuacao: AreaAtuacao | null;
  origem: OrigemVinculo;
  inicio: string;
  criadoPorNome: string | null;
  motivo: string;
  vinculoAnteriorId: string | null;
  fim: string | null;
  encerradoPorNome: string | null;
  motivoEncerramento: string | null;
  ativo: boolean;
}
