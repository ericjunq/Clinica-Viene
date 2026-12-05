package br.com.clinicaviene.service;

import br.com.clinicaviene.dto.AssinaturaColetada;
import br.com.clinicaviene.dto.AssinaturaRequest;
import br.com.clinicaviene.dto.ConteudoRegistro;
import br.com.clinicaviene.dto.ProntuarioResponse;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.RegistroParaAssinaturaDto;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.Assinatura;
import br.com.clinicaviene.entity.AssinaturaRegistroAtendimento;
import br.com.clinicaviene.entity.Documento;
import br.com.clinicaviene.entity.Paciente;
import br.com.clinicaviene.entity.RegistroAtendimento;
import br.com.clinicaviene.entity.ResponsavelLegal;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.MetodoAssinatura;
import br.com.clinicaviene.enums.TipoDocumento;
import br.com.clinicaviene.enums.TipoSignatario;
import br.com.clinicaviene.exceptions.ConflitoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.AssinaturaRegistroAtendimentoRepository;
import br.com.clinicaviene.repository.AssinaturaRepository;
import br.com.clinicaviene.repository.DocumentoRepository;
import br.com.clinicaviene.repository.ResponsavelLegalRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Assinatura do paciente no registro de atendimento com procedimentos (Fase 6A — D-135, D-136). O fluxo natural é na
 * hora: o profissional registra e passa o aparelho ao paciente, que assina (desenho ou nome digitado) — o paciente, ou
 * o responsável legal se for menor. A identidade é a presença diante do profissional, na sessão autenticada dele.
 * Gera o PDF "Registro de procedimento" com as duas assinaturas e a trilha de evidências, guarda cifrado e liga ao
 * registro. O PDF traz os procedimentos — não as anotações clínicas (queixa, evolução, conduta), que ficam no
 * prontuário.
 */
@Service
@RequiredArgsConstructor
public class AssinaturaProcedimentoService {

    static final String TEMPLATE = "documentos/registro-procedimento";
    static final String DECLARACAO = "Declaro que os procedimentos descritos acima foram realizados nesta data e que "
            + "recebi as explicações e orientações do profissional.";
    private static final ZoneId FUSO_CLINICA = ZoneId.of("America/Bahia");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm:ss");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ProntuarioService prontuarioService;
    private final ProvedorAssinatura provedorAssinatura;
    private final ResponsavelLegalRepository responsavelRepository;
    private final DocumentoRepository documentoRepository;
    private final AssinaturaRepository assinaturaRepository;
    private final AssinaturaRegistroAtendimentoRepository assinaturaRegistroRepository;
    private final DocumentoPdfService documentoPdfService;
    private final ArmazenamentoService armazenamentoService;
    private final EntregaDocumentoService entregaDocumentoService;
    private final AuditoriaService auditoriaService;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    /**
     * O paciente (ou responsável) assina na hora, no aparelho do profissional autor do registro.
     *
     * @return a assinatura registrada; o PDF segue por e-mail (link + CPF — D-094) se houver e-mail cadastrado
     */
    @Transactional
    public ProntuarioResponse.AssinaturaPaciente assinarNaHora(
            UUID registroId, AssinaturaRequest pedido, Boolean declaracao, UsuarioAutenticado ator, String ip,
            String dispositivo) {
        if (!Boolean.TRUE.equals(declaracao)) {
            throw new RegraNegocioException("Para assinar, confirme a declaração.");
        }
        RegistroParaAssinaturaDto dados = prontuarioService.paraAssinatura(registroId, ator);
        Paciente paciente = dados.paciente();
        Instant agora = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
        LocalDate hoje = LocalDate.ofInstant(agora, FUSO_CLINICA);
        ResponsavelLegal responsavel = responsavelRepository.findByPacienteId(paciente.getId()).orElse(null);
        boolean peloResponsavel = paciente.menorDeIdade(hoje);
        if (peloResponsavel && responsavel == null) {
            throw new RegraNegocioException(
                    "Paciente menor de idade sem responsável legal cadastrado: peça à recepção para cadastrar o responsável.");
        }
        String nomeSignatario = peloResponsavel ? responsavel.getNomeCompleto() : paciente.getNomeCompleto();
        AssinaturaColetada assinatura = provedorAssinatura.coletar(pedido, nomeSignatario);
        String identidade = "Assinatura presencial, na presença de " + dados.profissional().getNomeCompleto()
                + " (sessão autenticada do profissional no sistema da clínica)";

        UUID documentoId = Documento.novoId();
        String hashConteudo = hashConteudo(dados, assinatura, nomeSignatario, agora);
        byte[] pdf = documentoPdfService.gerar(TEMPLATE, modeloPdf(
                dados, assinatura, nomeSignatario, peloResponsavel, responsavel, identidade, agora, ip, dispositivo,
                documentoId, hashConteudo));
        String sha256 = FichaAnamneseService.sha256(pdf);
        String chave = "pacientes/" + paciente.getId() + "/procedimentos/" + documentoId + ".pdf";
        armazenamentoService.guardar(chave, pdf);
        documentoRepository.save(new Documento(
                documentoId, TipoDocumento.REGISTRO_PROCEDIMENTO, paciente.getId(), chave, sha256, pdf.length, agora));
        Map<String, Object> evidencias = new LinkedHashMap<>();
        evidencias.put("identidade", identidade);
        evidencias.put("profissionalId", dados.profissional().getId().toString());
        evidencias.put("registroId", registroId.toString());
        evidencias.put("ip", ip);
        evidencias.put("dispositivo", dispositivo);
        evidencias.put("hashConteudo", hashConteudo);
        evidencias.put("sha256Pdf", sha256);
        TipoSignatario tipo = peloResponsavel ? TipoSignatario.RESPONSAVEL_LEGAL : TipoSignatario.PACIENTE;
        assinaturaRepository.save(new Assinatura(
                documentoId, provedorAssinatura.nome(), assinatura.identificadorProvedor(), tipo, nomeSignatario,
                assinatura.metodo(), jsonMapper.writeValueAsString(evidencias), agora));
        try {
            assinaturaRegistroRepository.saveAndFlush(new AssinaturaRegistroAtendimento(registroId, documentoId, agora));
        } catch (DataIntegrityViolationException corrida) {
            throw new ConflitoException("O paciente já assinou este registro.");
        }
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(), AcaoAuditoria.REGISTRO_ASSINADO_PACIENTE, "RegistroAtendimento", registroId.toString(),
                "documento " + documentoId + " assinado pelo " + (peloResponsavel ? "responsável" : "paciente")));
        entregaDocumentoService.enviarDocumentoAssinado(
                paciente.getId(), documentoId, peloResponsavel, TipoDocumento.REGISTRO_PROCEDIMENTO);
        return new ProntuarioResponse.AssinaturaPaciente(nomeSignatario, tipo, assinatura.metodo(), agora);
    }

    private String hashConteudo(
            RegistroParaAssinaturaDto d, AssinaturaColetada a, String nomeSignatario, Instant assinadoEm) {
        Map<String, Object> conteudo = new LinkedHashMap<>();
        conteudo.put("registro", d.registro().getId().toString());
        conteudo.put("hashRegistro", d.registro().getHashConteudo());
        conteudo.put("procedimentos", d.conteudo().procedimentos());
        conteudo.put("signatario", nomeSignatario);
        conteudo.put("declaracao", DECLARACAO);
        conteudo.put("metodo", a.metodo());
        conteudo.put("assinatura", a.metodo() == MetodoAssinatura.DESENHO
                ? FichaAnamneseService.sha256(a.imagemDataUri().getBytes(StandardCharsets.UTF_8))
                : a.nomeDigitado());
        conteudo.put("assinadoEm", assinadoEm.toString());
        return FichaAnamneseService.sha256(jsonMapper.writeValueAsString(conteudo).getBytes(StandardCharsets.UTF_8));
    }

    private Map<String, Object> modeloPdf(
            RegistroParaAssinaturaDto d, AssinaturaColetada a, String nomeSignatario, boolean peloResponsavel,
            ResponsavelLegal responsavel, String identidade, Instant agora, String ip, String dispositivo,
            UUID documentoId, String hashConteudo) {
        RegistroAtendimento r = d.registro();
        Usuario prof = d.profissional();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("paciente", Map.of(
                "nome", d.paciente().getNomeCompleto(),
                "cpf", d.paciente().getCpf() == null ? "não informado" : FichaAnamneseService.cpfFormatado(d.paciente().getCpf()),
                "nascimento", DATA.format(d.paciente().getDataNascimento())));
        String registroProfissional = prof.getConselho() == null
                ? ""
                : prof.getConselho().name() + " " + prof.getNumeroRegistro() + "/" + prof.getUfRegistro();
        m.put("profissional", Map.of("nome", prof.getNomeCompleto(), "registro", registroProfissional));
        m.put("atendidoEm", DATA_HORA.format(r.getAtendidoEm().atZone(FUSO_CLINICA)) + " (UTC-3)");
        List<Map<String, Object>> procedimentos = new ArrayList<>();
        for (ConteudoRegistro.Procedimento p : d.conteudo().procedimentos()) {
            Map<String, Object> linha = new LinkedHashMap<>();
            linha.put("categoria", p.categoriaNome());
            linha.put("descricao", p.descricao());
            linha.put("dente", p.denteRegiao() == null ? "—" : p.denteRegiao());
            procedimentos.add(linha);
        }
        m.put("procedimentos", procedimentos);
        m.put("mostrarDente", d.conteudo().campos().denteRegiao());
        m.put("assinaturaProfissional", "Registrado e assinado eletronicamente por " + prof.getNomeCompleto()
                + (registroProfissional.isEmpty() ? "" : " (" + registroProfissional + ")") + " em "
                + DATA_HORA.format(r.getAssinadoEm().atZone(FUSO_CLINICA)) + " (UTC-3), na sessão autenticada dele "
                + "no sistema da clínica.");
        m.put("hashRegistro", r.getHashConteudo());
        m.put("declaracao", DECLARACAO);
        Map<String, Object> assinatura = new LinkedHashMap<>();
        assinatura.put("imagem", a.imagemDataUri());
        assinatura.put("nomeDigitado", a.nomeDigitado());
        assinatura.put("signatario", nomeSignatario);
        assinatura.put("papel", peloResponsavel
                ? "Responsável legal (" + FichaAnamneseService.parentesco(responsavel.getParentesco()) + ")"
                : "Paciente");
        assinatura.put("metodo", a.metodo() == MetodoAssinatura.DESENHO ? "assinatura desenhada na tela" : "nome digitado");
        m.put("assinatura", assinatura);
        List<Map<String, Object>> evidencias = new ArrayList<>();
        evidencias.add(evidencia("Confirmação de identidade", identidade, false));
        evidencias.add(evidencia("Data e hora", DATA_HORA.format(agora.atZone(FUSO_CLINICA)) + " (UTC-3) · " + agora, false));
        evidencias.add(evidencia("Endereço IP", ip == null ? "não informado" : ip, false));
        evidencias.add(evidencia("Aparelho / navegador", dispositivo == null ? "não informado" : dispositivo, false));
        evidencias.add(evidencia("Plataforma de assinatura", "Sistema ClinicaViene (provedor " + provedorAssinatura.nome() + ")", false));
        evidencias.add(evidencia("Registro de atendimento", r.getId().toString(), true));
        evidencias.add(evidencia("Documento", documentoId.toString(), true));
        evidencias.add(evidencia("Hash SHA-256 do conteúdo", hashConteudo, true));
        m.put("evidencias", evidencias);
        return m;
    }

    private static Map<String, Object> evidencia(String rotulo, String valor, boolean codigo) {
        return Map.of("rotulo", rotulo, "valor", valor, "codigo", codigo);
    }
}
