package br.com.clinicaviene.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * Registro de atendimento (D-121). Só os campos ligados na configuração da área podem vir preenchidos.
 *
 * @param agendamentoId consulta atendida (opcional)
 * @param cienteAlertaFicha confirmação de que viu o alerta da ficha de saúde (exigida antes de cirurgia/implante
 *     quando a ficha falta, venceu ou não foi revisada)
 */
public record NovoRegistroAtendimentoRequest(
        UUID agendamentoId,
        @Size(max = 10_000) String queixa,
        @Size(max = 10_000) String evolucao,
        @Size(max = 10_000) String conduta,
        @Size(max = 10_000) String encaminhamento,
        @Size(max = 30) List<@Valid Procedimento> procedimentos,
        Boolean cienteAlertaFicha) {

    public record Procedimento(
            @NotNull UUID categoriaId,
            @NotBlank @Size(max = 500) String descricao,
            @Size(max = 60) String denteRegiao) {}
}
