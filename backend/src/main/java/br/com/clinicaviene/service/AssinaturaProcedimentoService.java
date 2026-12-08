package br.com.clinicaviene.service;

import br.com.clinicaviene.config.ConviteProperties;
import br.com.clinicaviene.config.EntregaDocumentoProperties;
import br.com.clinicaviene.dto.AssinaturaColetada;
import br.com.clinicaviene.dto.AssinaturaRequest;
import br.com.clinicaviene.dto.ConteudoRegistro;
import br.com.clinicaviene.dto.LinkAssinaturaResponse;
import br.com.clinicaviene.dto.ProntuarioResponse;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.RegistroParaAssinaturaDto;
import br.com.clinicaviene.dto.ResumoAssinaturaResponse;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.Assinatura;
import br.com.clinicaviene.entity.AssinaturaRegistroAtendimento;
import br.com.clinicaviene.entity.Documento;
import br.com.clinicaviene.entity.Paciente;
import br.com.clinicaviene.entity.PedidoAssinaturaRegistro;
import br.com.clinicaviene.entity.RegistroAtendimento;
import br.com.clinicaviene.entity.ResponsavelLegal;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.MetodoAssinatura;
import br.com.clinicaviene.enums.TipoDocumento;
import br.com.clinicaviene.enums.TipoSignatario;
import br.com.clinicaviene.exceptions.ConflitoException;
import br.com.clinicaviene.exceptions.CpfNaoConfereException;
import br.com.clinicaviene.exceptions.LinkAssinaturaInvalidoException;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.AssinaturaRegistroAtendimentoRepository;
import br.com.clinicaviene.repository.AssinaturaRepository;
import br.com.clinicaviene.repository.DocumentoRepository;
import br.com.clinicaviene.repository.PedidoAssinaturaRegistroRepository;
import br.com.clinicaviene.repository.ResponsavelLegalRepository;
import br.com.clinicaviene.util.CpfHasher;
import br.com.clinicaviene.util.CpfUtils;
import br.com.clinicaviene.util.QrCodeUtils;
import br.com.clinicaviene.util.TokenUtils;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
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
    private static final String REGISTRO = "RegistroAtendimento";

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
    private final PedidoAssinaturaRegistroRepository pedidoRepository;
    private final EntregaDocumentoProperties entregaProperties;
    private final ConviteProperties conviteProperties;
    private final EmailService emailService;
    private final CpfHasher cpfHasher;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    /**
     * O paciente (ou responsável) assina na hora, no aparelho do profissional autor do registro.
     *
     * @return a assinatura registrada; o PDF segue por e-mail (link + CPF — D-094) se houver e-mail cadastrado
     */
    @Transactional
    public ProntuarioResponse.AssinaturaPaciente assinarNaHora(
            UUID registroId,
            AssinaturaRequest pedido,
            Boolean declaracao,
            UsuarioAutenticado ator,
            String ip,
            String dispositivo) {
        exigirDeclaracao(declaracao);
        RegistroParaAssinaturaDto dados = prontuarioService.paraAssinatura(registroId, ator);
        String identidade =
                "Assinatura presencial, na presença de " + dados.profissional().getNomeCompleto()
                        + " (sessão autenticada do profissional no sistema da clínica)";
        return assinar(dados, pedido, identidade, ator.id(), ip, dispositivo);
    }

    // --- link para assinar depois (D-137) ---

    /**
     * Gera o link para o paciente assinar depois — só alternativa, quando não deu na hora (D-135). Só o autor do
     * registro; gerar outro cancela o anterior. Vai por e-mail a quem assina (se houver e-mail e for pedido) e volta
     * com QR code para mostrar na tela.
     */
    @Transactional
    public LinkAssinaturaResponse criarLink(UUID registroId, boolean enviarEmail, UsuarioAutenticado ator) {
        RegistroParaAssinaturaDto dados = prontuarioService.paraAssinatura(registroId, ator);
        Instant agora = agora();
        Signatario s = signatario(dados.paciente(), agora);
        String destinatario = enviarEmail ? s.email() : null;
        if (enviarEmail && destinatario == null) {
            throw new RegraNegocioException("Sem e-mail cadastrado para quem assina: mostre o QR code ao paciente.");
        }
        pedidoRepository
                .findByRegistroIdAndUsadoEmIsNullAndCanceladoEmIsNull(registroId)
                .forEach(p -> p.cancelar(agora));
        String token = TokenUtils.gerar();
        Instant expiraEm = agora.plus(entregaProperties.validade());
        String mascarado = destinatario == null ? null : ConviteService.mascararEmail(destinatario);
        pedidoRepository.save(new PedidoAssinaturaRegistro(
                registroId, TokenUtils.sha256(token), ator.id(), agora, expiraEm, mascarado));
        String link = conviteProperties.urlPublica().replaceAll("/+$", "") + "/assinar#" + token;
        auditoriaService.registrar(new RegistroAuditoria(
                ator.id(),
                AcaoAuditoria.ASSINATURA_LINK_GERADO,
                REGISTRO,
                registroId.toString(),
                enviarEmail ? "enviado por e-mail" : "mostrado na tela"));
        if (destinatario != null) {
            emailService.enviar(
                    destinatario,
                    "Viene Odontologia & Saúde — assine o registro do seu atendimento",
                    "Olá!\n\nFalta a sua assinatura no registro do atendimento na Viene Odontologia & Saúde. Para"
                            + " conferir e assinar, acesse:\n\n" + link + "\n\n"
                            + "Por segurança, a página vai pedir o CPF de quem assina. O link vale por "
                            + entregaProperties.validade().toDays() + " dias e só pode ser usado uma vez.\n"
                            + "Se você não reconhece este atendimento, ignore esta mensagem e avise a clínica.\n");
        }
        return new LinkAssinaturaResponse(link, QrCodeUtils.pngDataUri(link), expiraEm, mascarado);
    }

    /** Página do link: confere o CPF de quem assina e mostra só os procedimentos (D-137). Auditado. */
    @Transactional(noRollbackFor = CpfNaoConfereException.class)
    public ResumoAssinaturaResponse resumo(String token, String cpf) {
        PedidoAssinaturaRegistro pedido = pedidoValido(token);
        RegistroParaAssinaturaDto dados = prontuarioService.paraAssinaturaPeloLink(pedido.getRegistroId());
        Signatario s = signatario(dados.paciente(), agora());
        conferirCpf(pedido, s, cpf, dados.paciente().getId());
        auditoriaService.registrar(new RegistroAuditoria(
                null,
                AcaoAuditoria.ASSINATURA_LINK_ABERTO,
                REGISTRO,
                pedido.getRegistroId().toString(),
                null));
        return new ResumoAssinaturaResponse(
                dados.paciente().getNomeCompleto(),
                dados.profissional().getNomeCompleto(),
                DATA_HORA.format(dados.registro().getAtendidoEm().atZone(FUSO_CLINICA)),
                dados.conteudo().procedimentos(),
                s.nome(),
                s.peloResponsavel() ? "Responsável legal" : "Paciente",
                DECLARACAO);
    }

    /** Assina pelo link: confere o CPF de novo, grava como na hora e encerra o link (uso único). */
    @Transactional(noRollbackFor = CpfNaoConfereException.class)
    public ProntuarioResponse.AssinaturaPaciente assinarPeloLink(
            String token,
            String cpf,
            AssinaturaRequest pedidoAssinatura,
            Boolean declaracao,
            String ip,
            String dispositivo) {
        PedidoAssinaturaRegistro pedido = pedidoValido(token);
        RegistroParaAssinaturaDto dados = prontuarioService.paraAssinaturaPeloLink(pedido.getRegistroId());
        Signatario s = signatario(dados.paciente(), agora());
        conferirCpf(pedido, s, cpf, dados.paciente().getId());
        exigirDeclaracao(declaracao);
        if (pedidoAssinatura == null) {
            throw new RegraNegocioException("Assine para concluir.");
        }
        String identidade = "Assinatura remota pelo link de uso único "
                + (pedido.getEnviadoPara() == null
                        ? "mostrado na tela pelo profissional"
                        : "enviado ao e-mail " + pedido.getEnviadoPara())
                + "; CPF de quem assinou conferido";
        ProntuarioResponse.AssinaturaPaciente a = assinar(dados, pedidoAssinatura, identidade, null, ip, dispositivo);
        pedido.marcarUsado(agora());
        return a;
    }

    private PedidoAssinaturaRegistro pedidoValido(String token) {
        if (token == null || token.isBlank()) {
            throw new LinkAssinaturaInvalidoException();
        }
        Instant agora = agora();
        return pedidoRepository
                .findByTokenHash(TokenUtils.sha256(token))
                .filter(p -> p.utilizavel(agora, entregaProperties.tentativasCpf()))
                .orElseThrow(LinkAssinaturaInvalidoException::new);
    }

    private void conferirCpf(PedidoAssinaturaRegistro pedido, Signatario s, String cpf, UUID pacienteId) {
        String normalizado = CpfUtils.normalizar(cpf);
        boolean confere = normalizado != null
                && CpfUtils.valido(normalizado)
                && s.cpfHash() != null
                && MessageDigest.isEqual(
                        cpfHasher.calcular(normalizado).getBytes(StandardCharsets.UTF_8),
                        s.cpfHash().getBytes(StandardCharsets.UTF_8));
        if (!confere) {
            pedido.registrarCpfIncorreto();
            auditoriaService.registrar(
                    RegistroAuditoria.sobre(null, AcaoAuditoria.ASSINATURA_LINK_CPF_INCORRETO, "Paciente", pacienteId));
            throw new CpfNaoConfereException();
        }
    }

    /** Quem assina: o paciente; se menor (ou sem CPF), o responsável legal. */
    private record Signatario(
            String nome, String cpfHash, String email, boolean peloResponsavel, ResponsavelLegal responsavel) {}

    private Signatario signatario(Paciente paciente, Instant agora) {
        ResponsavelLegal responsavel =
                responsavelRepository.findByPacienteId(paciente.getId()).orElse(null);
        boolean menor = paciente.menorDeIdade(LocalDate.ofInstant(agora, FUSO_CLINICA));
        if (menor && responsavel == null) {
            throw new RegraNegocioException(
                    "Paciente menor de idade sem responsável legal cadastrado: peça à recepção para cadastrar o responsável.");
        }
        if (menor || (paciente.getCpfHash() == null && responsavel != null)) {
            return new Signatario(
                    responsavel.getNomeCompleto(),
                    responsavel.getCpfHash(),
                    responsavel.getEmail() != null ? responsavel.getEmail() : paciente.getEmail(),
                    true,
                    responsavel);
        }
        return new Signatario(
                paciente.getNomeCompleto(),
                paciente.getCpfHash(),
                paciente.getEmail() != null ? paciente.getEmail() : responsavel == null ? null : responsavel.getEmail(),
                false,
                responsavel);
    }

    private static void exigirDeclaracao(Boolean declaracao) {
        if (!Boolean.TRUE.equals(declaracao)) {
            throw new RegraNegocioException("Para assinar, confirme a declaração.");
        }
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }

    /** Núcleo comum (na hora ou pelo link): gera o PDF com as duas assinaturas, guarda, liga ao registro e avisa. */
    private ProntuarioResponse.AssinaturaPaciente assinar(
            RegistroParaAssinaturaDto dados,
            AssinaturaRequest pedido,
            String identidade,
            UUID atorId,
            String ip,
            String dispositivo) {
        UUID registroId = dados.registro().getId();
        Paciente paciente = dados.paciente();
        Instant agora = agora();
        Signatario s = signatario(paciente, agora);
        boolean peloResponsavel = s.peloResponsavel();
        ResponsavelLegal responsavel = s.responsavel();
        String nomeSignatario = s.nome();
        AssinaturaColetada assinatura = provedorAssinatura.coletar(pedido, nomeSignatario);

        UUID documentoId = Documento.novoId();
        String hashConteudo = hashConteudo(dados, assinatura, nomeSignatario, agora);
        byte[] pdf = documentoPdfService.gerar(
                TEMPLATE,
                modeloPdf(
                        dados,
                        assinatura,
                        nomeSignatario,
                        peloResponsavel,
                        responsavel,
                        identidade,
                        agora,
                        ip,
                        dispositivo,
                        documentoId,
                        hashConteudo));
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
                documentoId,
                provedorAssinatura.nome(),
                assinatura.identificadorProvedor(),
                tipo,
                nomeSignatario,
                assinatura.metodo(),
                jsonMapper.writeValueAsString(evidencias),
                agora));
        try {
            assinaturaRegistroRepository.saveAndFlush(
                    new AssinaturaRegistroAtendimento(registroId, documentoId, agora));
        } catch (DataIntegrityViolationException corrida) {
            throw new ConflitoException("O paciente já assinou este registro.");
        }
        auditoriaService.registrar(new RegistroAuditoria(
                atorId,
                AcaoAuditoria.REGISTRO_ASSINADO_PACIENTE,
                REGISTRO,
                registroId.toString(),
                "documento " + documentoId + " assinado pelo " + (peloResponsavel ? "responsável" : "paciente")
                        + (atorId == null ? " pelo link" : " na hora")));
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
        conteudo.put(
                "assinatura",
                a.metodo() == MetodoAssinatura.DESENHO
                        ? FichaAnamneseService.sha256(a.imagemDataUri().getBytes(StandardCharsets.UTF_8))
                        : a.nomeDigitado());
        conteudo.put("assinadoEm", assinadoEm.toString());
        return FichaAnamneseService.sha256(
                jsonMapper.writeValueAsString(conteudo).getBytes(StandardCharsets.UTF_8));
    }

    private Map<String, Object> modeloPdf(
            RegistroParaAssinaturaDto d,
            AssinaturaColetada a,
            String nomeSignatario,
            boolean peloResponsavel,
            ResponsavelLegal responsavel,
            String identidade,
            Instant agora,
            String ip,
            String dispositivo,
            UUID documentoId,
            String hashConteudo) {
        RegistroAtendimento r = d.registro();
        Usuario prof = d.profissional();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(
                "paciente",
                Map.of(
                        "nome", d.paciente().getNomeCompleto(),
                        "cpf",
                                d.paciente().getCpf() == null
                                        ? "não informado"
                                        : FichaAnamneseService.cpfFormatado(
                                                d.paciente().getCpf()),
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
        m.put(
                "assinaturaProfissional",
                "Registrado e assinado eletronicamente por " + prof.getNomeCompleto()
                        + (registroProfissional.isEmpty() ? "" : " (" + registroProfissional + ")") + " em "
                        + DATA_HORA.format(r.getAssinadoEm().atZone(FUSO_CLINICA))
                        + " (UTC-3), na sessão autenticada dele "
                        + "no sistema da clínica.");
        m.put("hashRegistro", r.getHashConteudo());
        m.put("declaracao", DECLARACAO);
        Map<String, Object> assinatura = new LinkedHashMap<>();
        assinatura.put("imagem", a.imagemDataUri());
        assinatura.put("nomeDigitado", a.nomeDigitado());
        assinatura.put("signatario", nomeSignatario);
        assinatura.put(
                "papel",
                peloResponsavel
                        ? "Responsável legal (" + FichaAnamneseService.parentesco(responsavel.getParentesco()) + ")"
                        : "Paciente");
        assinatura.put(
                "metodo", a.metodo() == MetodoAssinatura.DESENHO ? "assinatura desenhada na tela" : "nome digitado");
        m.put("assinatura", assinatura);
        List<Map<String, Object>> evidencias = new ArrayList<>();
        evidencias.add(evidencia("Confirmação de identidade", identidade, false));
        evidencias.add(
                evidencia("Data e hora", DATA_HORA.format(agora.atZone(FUSO_CLINICA)) + " (UTC-3) · " + agora, false));
        evidencias.add(evidencia("Endereço IP", ip == null ? "não informado" : ip, false));
        evidencias.add(evidencia("Aparelho / navegador", dispositivo == null ? "não informado" : dispositivo, false));
        evidencias.add(evidencia(
                "Plataforma de assinatura",
                "Sistema ClinicaViene (provedor " + provedorAssinatura.nome() + ")",
                false));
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
