package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.AlertaFicha;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.MetodoAssinatura;
import br.com.clinicaviene.enums.TipoSignatario;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Prontuário do paciente para o profissional vinculado (D-121).
 *
 * @param alertaFicha situação atual da ficha de saúde que pede atenção antes de cirurgia/implante ({@code null} se
 *     está em dia)
 * @param configuracao o que o registro de atendimento pede na área de quem está lendo
 */
public record ProntuarioResponse(
        UUID pacienteId,
        String pacienteNome,
        Integer pacienteIdade,
        AlertaFicha alertaFicha,
        ConfiguracaoProntuarioResponse configuracao,
        List<Registro> registros) {

    /**
     * @param restrito {@code true}: registro de outra área — só aparece que houve atendimento (sem conteúdo)
     * @param conteudo {@code null} quando restrito
     * @param integro o hash confere com o conteúdo guardado
     * @param pedeAssinaturaPaciente o registro tem procedimentos: o paciente (ou responsável) assina (D-136)
     * @param assinaturaPaciente {@code null} enquanto o paciente não assinou
     * @param enviadoARecepcao os procedimentos já foram enviados à recepção para orçamento (D-140)
     */
    public record Registro(
            UUID id,
            AreaAtuacao area,
            String profissionalNome,
            UUID agendamentoId,
            Instant atendidoEm,
            Instant assinadoEm,
            AlertaFicha alertaFicha,
            boolean restrito,
            ConteudoRegistro conteudo,
            boolean integro,
            boolean meu,
            List<Adendo> adendos,
            boolean pedeAssinaturaPaciente,
            AssinaturaPaciente assinaturaPaciente,
            boolean enviadoARecepcao) {}

    /** Quem assinou pelo paciente (o próprio ou o responsável legal), como e quando (D-136). */
    public record AssinaturaPaciente(
            String nomeSignatario, TipoSignatario tipoSignatario, MetodoAssinatura metodo, Instant assinadoEm) {}

    public record Adendo(UUID id, String profissionalNome, String texto, Instant criadoEm, boolean integro) {}
}
