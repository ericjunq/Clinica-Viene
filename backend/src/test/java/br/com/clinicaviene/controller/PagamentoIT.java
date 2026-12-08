package br.com.clinicaviene.controller;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;

import br.com.clinicaviene.CpfsFicticios;
import br.com.clinicaviene.TestcontainersConfiguration;
import br.com.clinicaviene.dto.NovoUsuarioDto;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.ConselhoProfissional;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.service.SessaoService;
import br.com.clinicaviene.util.CpfHasher;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/** Pagamentos (D-130): misto, snapshot, carnê com adiantamento, cancelamento e estorno. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class PagamentoIT {

    private static final ZoneId BAHIA = ZoneId.of("America/Bahia");

    @Value("${local.server.port}")
    private int porta;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private SessaoService sessaoService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private CpfHasher cpfHasher;

    private Usuario recepcao;
    private Usuario master;
    private Usuario profissional;
    private String categoria;
    private String paciente;

    @BeforeEach
    void preparar() {
        recepcao = usuario(Perfil.ADMIN);
        master = usuario(Perfil.MASTER);
        profissional = usuario(Perfil.PROFISSIONAL);
        // taxas e configuração de hoje (as gravadas por último valem: o banco é compartilhado com outros testes)
        taxa("PIX", 1, "0");
        taxa("DINHEIRO", 1, "0");
        taxa("CREDITO", 3, "6.12");
        taxa("BOLETO", 1, "0");
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "limiteDescontoPercentual",
                        "10",
                        "modoCalculo",
                        "GARANTIR_LIQUIDO",
                        "momentoRepasseCarne",
                        "CONFORME_PAGAMENTO",
                        "jurosCarneMensal",
                        "0",
                        "adminPodeEstornar",
                        false))
                .put("/api/v1/financeiro/configuracao/geral")
                .then()
                .statusCode(200);
        categoria = como(master)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "areaAtuacao",
                        "ODONTOLOGIA",
                        "codigo",
                        "PAG_" + System.nanoTime(),
                        "nome",
                        "Pag " + System.nanoTime()))
                .post("/api/v1/categorias-procedimento")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        paciente = como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "nomeCompleto",
                        "Paciente Pagamento " + UUID.randomUUID(),
                        "cpf",
                        CpfsFicticios.gerar(),
                        "dataNascimento",
                        "1990-05-20",
                        "telefone",
                        "77999990000"))
                .post("/api/v1/pacientes")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }

    @Test
    void pagamentoMistoComSnapshotENaoPassaDoTotal() {
        String orcamento = orcamentoFechado("1000");
        pagar(recepcao, orcamento, "PIX", 1, "400", null)
                .statusCode(201)
                .body("pagamentos[0].situacao", equalTo("QUITADO"))
                .body("pagamentos[0].valorRecebido", equalTo(400.0f))
                .body("pagamentos[0].lancamentos", hasSize(1))
                .body("semPagamento", equalTo(600.0f));
        pagar(recepcao, orcamento, "CREDITO", 3, "600", null)
                .statusCode(201)
                .body("pagamentos[1].situacao", equalTo("QUITADO"))
                .body("pagamentos[1].valorCobrado", equalTo(639.11f))
                .body("pagamentos[1].valorTaxa", equalTo(39.11f))
                .body("pagamentos[1].percentualTaxa", equalTo(6.12f))
                .body("pagamentos[1].modoCalculo", equalTo("GARANTIR_LIQUIDO"))
                .body("pagamentos[1].valoresParcelas", contains(213.04f, 213.04f, 213.03f))
                .body("semPagamento", equalTo(0.0f))
                .body("totalCobrado", equalTo(1039.11f))
                .body("totalRecebido", equalTo(1039.11f));

        // a taxa muda depois: o pagamento guardou a que usou
        taxa("CREDITO", 3, "9");
        como(recepcao)
                .get("/api/v1/orcamentos/" + orcamento + "/pagamentos")
                .then()
                .statusCode(200)
                .body("pagamentos[1].percentualTaxa", equalTo(6.12f));

        pagar(recepcao, orcamento, "PIX", 1, "0.01", null).statusCode(422).body("detail", startsWith("O valor passa"));
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "Desistiu"))
                .post("/api/v1/orcamentos/" + orcamento + "/cancelar")
                .then()
                .statusCode(422)
                .body("detail", startsWith("O orçamento tem pagamento"));
    }

    @Test
    void carneComAdiantamentoQueAbateAsUltimasEEstornoSoPeloMaster() {
        String orcamento = orcamentoFechado("1000");
        String vencimento = LocalDate.now(BAHIA).plusDays(10).toString();
        String pagamento = pagar(recepcao, orcamento, "BOLETO", 4, "1000", vencimento)
                .statusCode(201)
                .body("pagamentos[0].carne", equalTo(true))
                .body("pagamentos[0].situacao", equalTo("PENDENTE"))
                .body("pagamentos[0].parcelas", hasSize(4))
                .body("pagamentos[0].proximoVencimento", equalTo(vencimento))
                .body("totalEmAberto", equalTo(1000.0f))
                .extract()
                .path("pagamentos[0].id");

        receber(recepcao, pagamento, "250").statusCode(200).body("pagamentos[0].situacao", equalTo("PARCIAL"));
        receber(recepcao, pagamento, "400")
                .statusCode(200)
                .body("pagamentos[0].parcelas.valorPago", contains(250.0f, 250.0f, 0.0f, 150.0f))
                .body("pagamentos[0].parcelasPagas", equalTo(2))
                .body("pagamentos[0].valorEmAberto", equalTo(350.0f))
                .body("pagamentos[0].lancamentos.parcela", contains(1, 2, 4));
        receber(recepcao, pagamento, "350.01").statusCode(422);

        String cancelar = "/api/v1/pagamentos/" + pagamento + "/cancelar";
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "Erro"))
                .post(cancelar)
                .then()
                .statusCode(403);
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "Paciente desistiu do tratamento"))
                .post(cancelar)
                .then()
                .statusCode(200)
                .body("pagamentos[0].situacao", equalTo("ESTORNADO"))
                .body(
                        "pagamentos[0].lancamentos.tipo",
                        contains("RECEBIMENTO", "RECEBIMENTO", "RECEBIMENTO", "ESTORNO"))
                .body("pagamentos[0].lancamentos[3].valor", equalTo(650.0f))
                .body("pagamentos[0].parcelas.situacao", contains("PAGA", "PAGA", "CANCELADA", "CANCELADA"))
                .body("semPagamento", equalTo(1000.0f))
                .body("totalRecebido", equalTo(0.0f));
    }

    @Test
    void boletoSemRecebimentoARecepcaoCancela() {
        String orcamento = orcamentoFechado("300");
        String pagamento = pagar(
                        recepcao,
                        orcamento,
                        "BOLETO",
                        1,
                        "300",
                        LocalDate.now(BAHIA).toString())
                .statusCode(201)
                .body("pagamentos[0].carne", equalTo(false))
                .extract()
                .path("pagamentos[0].id");
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("motivo", "Vai pagar no PIX"))
                .post("/api/v1/pagamentos/" + pagamento + "/cancelar")
                .then()
                .statusCode(200)
                .body("pagamentos[0].situacao", equalTo("CANCELADO"))
                .body("semPagamento", equalTo(300.0f));
        pagar(recepcao, orcamento, "PIX", 1, "300", null).statusCode(201);
    }

    @Test
    void validacoesEPermissoes() {
        String aberto = novoOrcamento("100");
        pagar(recepcao, aberto, "PIX", 1, "100", null)
                .statusCode(422)
                .body("detail", startsWith("Só um orçamento fechado"));
        String orcamento = orcamentoFechado("100");
        pagar(recepcao, orcamento, "DINHEIRO", 2, "100", null).statusCode(422);
        pagar(recepcao, orcamento, "BOLETO", 1, "100", null)
                .statusCode(422)
                .body("detail", startsWith("Informe o primeiro vencimento"));
        pagar(
                        recepcao,
                        orcamento,
                        "BOLETO",
                        1,
                        "100",
                        LocalDate.now(BAHIA).minusDays(1).toString())
                .statusCode(422);
        pagar(recepcao, orcamento, "PIX", 1, "10.001", null).statusCode(400);
        pagar(usuario(Perfil.PROFISSIONAL), orcamento, "PIX", 1, "100", null).statusCode(403);
        como(usuario(Perfil.DEV))
                .get("/api/v1/orcamentos/" + orcamento + "/pagamentos")
                .then()
                .statusCode(403);
        String pix = pagar(recepcao, orcamento, "PIX", 1, "100", null)
                .statusCode(201)
                .extract()
                .path("pagamentos[0].id");
        receber(recepcao, pix, "1").statusCode(422);
    }

    // --- apoio ---

    private String novoOrcamento(String valor) {
        String id = como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of("pacienteId", paciente))
                .post("/api/v1/orcamentos")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        como(recepcao)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "categoriaId",
                        categoria,
                        "profissionalId",
                        profissional.getId().toString(),
                        "valorProcedimento",
                        valor))
                .post("/api/v1/orcamentos/" + id + "/itens")
                .then()
                .statusCode(201);
        return id;
    }

    private String orcamentoFechado(String valor) {
        String id = novoOrcamento(valor);
        como(recepcao).post("/api/v1/orcamentos/" + id + "/fechar").then().statusCode(200);
        return id;
    }

    private ValidatableResponse pagar(
            Usuario quem, String orcamento, String forma, int parcelas, String valor, String vencimento) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("forma", forma);
        corpo.put("numeroParcelas", parcelas);
        corpo.put("valor", valor);
        if (vencimento != null) {
            corpo.put("primeiroVencimento", vencimento);
        }
        return como(quem)
                .contentType(ContentType.JSON)
                .body(corpo)
                .post("/api/v1/orcamentos/" + orcamento + "/pagamentos")
                .then();
    }

    private ValidatableResponse receber(Usuario quem, String pagamento, String valor) {
        return como(quem)
                .contentType(ContentType.JSON)
                .body(Map.of("valor", valor))
                .post("/api/v1/pagamentos/" + pagamento + "/recebimentos")
                .then();
    }

    private void taxa(String forma, int parcelas, String percentual) {
        como(master)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "forma",
                        forma,
                        "parcelas",
                        parcelas,
                        "percentual",
                        percentual,
                        "valorFixo",
                        "0",
                        "vigenciaInicio",
                        LocalDate.now(BAHIA).toString()))
                .post("/api/v1/financeiro/configuracao/taxas")
                .then()
                .statusCode(201);
    }

    private Usuario usuario(Perfil perfil) {
        boolean prof = perfil == Perfil.PROFISSIONAL;
        NovoUsuarioDto dados = new NovoUsuarioDto(
                "Pessoa " + perfil + " " + UUID.randomUUID(),
                CpfsFicticios.gerar(),
                "pag." + UUID.randomUUID() + "@exemplo.com",
                null,
                perfil,
                prof ? AreaAtuacao.ODONTOLOGIA : null,
                prof ? ConselhoProfissional.CRO : null,
                prof ? String.valueOf(System.nanoTime() % 1_000_000_000L) : null,
                prof ? "BA" : null,
                "Senha#Provisoria1");
        Instant agora = Instant.now();
        Usuario u = new Usuario(dados, cpfHasher.calcular(dados.cpf()), passwordEncoder.encode("x"), null, agora);
        u.definirSenha(passwordEncoder.encode("Senha#Provisoria1"), false, agora);
        return usuarioRepository.saveAndFlush(u);
    }

    private RequestSpecification como(Usuario usuario) {
        return given().port(porta).auth().oauth2(sessaoService.iniciar(usuario).tokenAcesso());
    }
}
