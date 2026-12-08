package br.com.clinicaviene.validation;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.clinicaviene.dto.CondicaoPergunta;
import br.com.clinicaviene.dto.PerguntaAnamneseDto;
import br.com.clinicaviene.enums.TipoPergunta;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import java.util.List;
import org.junit.jupiter.api.Test;

class ModeloAnamneseValidatorTest {

    @Test
    void aceitaModeloConsistente() {
        assertThatCode(() -> ModeloAnamneseValidator.validar(List.of(
                        pergunta("alergia", TipoPergunta.SIM_NAO_DETALHE, null, true),
                        pergunta("fumo", TipoPergunta.ESCOLHA_UNICA, List.of("Nunca", "Sim"), false))))
                .doesNotThrowAnyException();
    }

    @Test
    void recusaModeloVazioCodigoRepetidoOuInvalido() {
        assertThatThrownBy(() -> ModeloAnamneseValidator.validar(List.of())).isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> ModeloAnamneseValidator.validar(List.of(
                        pergunta("a1", TipoPergunta.SIM_NAO, null, false),
                        pergunta("a1", TipoPergunta.SIM_NAO, null, false))))
                .hasMessageContaining("código repetido");
        assertThatThrownBy(() -> ModeloAnamneseValidator.validar(
                        List.of(pergunta("Com Espaço", TipoPergunta.SIM_NAO, null, false))))
                .hasMessageContaining("código");
    }

    @Test
    void opcoesSoEmEscolhaEComPeloMenosDuas() {
        assertThatThrownBy(() -> ModeloAnamneseValidator.validar(
                        List.of(pergunta("e1", TipoPergunta.ESCOLHA_UNICA, List.of("Só uma"), false))))
                .hasMessageContaining("2 opções");
        assertThatThrownBy(() -> ModeloAnamneseValidator.validar(
                        List.of(pergunta("e2", TipoPergunta.TEXTO_CURTO, List.of("a", "b"), false))))
                .hasMessageContaining("só valem para perguntas de escolha");
        assertThatThrownBy(() -> ModeloAnamneseValidator.validar(
                        List.of(pergunta("e3", TipoPergunta.MULTIPLA_ESCOLHA, List.of("a", "a"), false))))
                .hasMessageContaining("repetidas");
    }

    @Test
    void detalheObrigatorioSoEmSimNaoComDetalhe() {
        assertThatThrownBy(() ->
                        ModeloAnamneseValidator.validar(List.of(pergunta("d1", TipoPergunta.SIM_NAO, null, true))))
                .hasMessageContaining("detalhe obrigatório");
    }

    /** D-119: "mostrar só se" aponta para pergunta anterior de Sim/Não ou escolha, com resposta possível. */
    @Test
    void condicaoApontaParaPerguntaAnteriorComRespostaPossivel() {
        PerguntaAnamneseDto dor =
                new PerguntaAnamneseDto("dor", null, "Dor?", TipoPergunta.SIM_NAO, true, null, false, false, null);
        PerguntaAnamneseDto texto =
                new PerguntaAnamneseDto("obs", null, "Obs", TipoPergunta.TEXTO_CURTO, false, null, false, false, null);
        PerguntaAnamneseDto escolha = new PerguntaAnamneseDto(
                "turno",
                null,
                "Turno?",
                TipoPergunta.ESCOLHA_UNICA,
                true,
                List.of("Manhã", "Tarde"),
                false,
                false,
                null);

        ModeloAnamneseValidator.validar(List.of(dor, condicional("dor", "SIM")));
        ModeloAnamneseValidator.validar(List.of(escolha, condicional("turno", "Tarde")));
        // depende de pergunta que vem depois (ou não existe)
        assertThatThrownBy(() -> ModeloAnamneseValidator.validar(List.of(condicional("dor", "SIM"), dor)))
                .hasMessageContaining("pergunta anterior");
        // resposta que a pergunta de base não tem
        assertThatThrownBy(() -> ModeloAnamneseValidator.validar(List.of(dor, condicional("dor", "Talvez"))))
                .hasMessageContaining("Sim ou Não");
        assertThatThrownBy(() -> ModeloAnamneseValidator.validar(List.of(escolha, condicional("turno", "Noite"))))
                .hasMessageContaining("uma das opções");
        // base que não é Sim/Não nem escolha
        assertThatThrownBy(() -> ModeloAnamneseValidator.validar(List.of(texto, condicional("obs", "x"))))
                .hasMessageContaining("só vale para perguntas de Sim/Não ou de escolha");
    }

    private static PerguntaAnamneseDto condicional(String codigoBase, String valor) {
        return new PerguntaAnamneseDto(
                "detalhe_" + codigoBase,
                null,
                "Detalhe",
                TipoPergunta.TEXTO_CURTO,
                true,
                null,
                false,
                false,
                null,
                new CondicaoPergunta(codigoBase, valor));
    }

    private static PerguntaAnamneseDto pergunta(
            String codigo, TipoPergunta tipo, List<String> opcoes, boolean detalhe) {
        return new PerguntaAnamneseDto(
                codigo, "Seção", "Pergunta " + codigo + "?", tipo, true, opcoes, false, detalhe, null);
    }
}
