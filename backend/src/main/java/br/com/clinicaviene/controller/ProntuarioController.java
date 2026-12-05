package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.AssinarRegistroRequest;
import br.com.clinicaviene.dto.DocumentoBaixadoDto;
import br.com.clinicaviene.dto.LinkAssinaturaResponse;
import br.com.clinicaviene.dto.NovoAdendoRequest;
import br.com.clinicaviene.dto.NovoLinkAssinaturaRequest;
import br.com.clinicaviene.dto.NovoRegistroAtendimentoRequest;
import br.com.clinicaviene.dto.ProntuarioResponse;
import br.com.clinicaviene.service.AssinaturaProcedimentoService;
import br.com.clinicaviene.service.ProntuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Prontuário do paciente, registros de atendimento e adendos (D-121). Só o profissional vinculado. */
@RestController
@RequiredArgsConstructor
public class ProntuarioController {

    private final ProntuarioService prontuarioService;
    private final AssinaturaProcedimentoService assinaturaProcedimentoService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    @GetMapping("/api/v1/pacientes/{pacienteId}/prontuario")
    public ProntuarioResponse ler(@PathVariable UUID pacienteId) {
        return prontuarioService.ler(pacienteId, usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/api/v1/pacientes/{pacienteId}/prontuario/registros")
    @ResponseStatus(HttpStatus.CREATED)
    public ProntuarioResponse.Registro registrar(
            @PathVariable UUID pacienteId,
            @Valid @RequestBody NovoRegistroAtendimentoRequest request,
            HttpServletRequest http) {
        return prontuarioService.registrar(
                pacienteId, request, usuarioAutenticadoProvider.obter(), http.getRemoteAddr(),
                http.getHeader(HttpHeaders.USER_AGENT));
    }

    @PostMapping("/api/v1/registros-atendimento/{registroId}/adendos")
    @ResponseStatus(HttpStatus.CREATED)
    public ProntuarioResponse.Adendo adendo(
            @PathVariable UUID registroId, @Valid @RequestBody NovoAdendoRequest request, HttpServletRequest http) {
        return prontuarioService.adicionarAdendo(
                registroId, request.texto(), usuarioAutenticadoProvider.obter(), http.getRemoteAddr(),
                http.getHeader(HttpHeaders.USER_AGENT));
    }

    /** O paciente (ou o responsável, se menor) assina na hora o registro com procedimentos (D-136). */
    @PostMapping("/api/v1/registros-atendimento/{registroId}/assinatura-paciente")
    @ResponseStatus(HttpStatus.CREATED)
    public ProntuarioResponse.AssinaturaPaciente assinarPeloPaciente(
            @PathVariable UUID registroId, @Valid @RequestBody AssinarRegistroRequest request, HttpServletRequest http) {
        return assinaturaProcedimentoService.assinarNaHora(
                registroId, request.assinatura(), request.declaracao(), usuarioAutenticadoProvider.obter(),
                http.getRemoteAddr(), http.getHeader(HttpHeaders.USER_AGENT));
    }

    /** Link para o paciente assinar depois — só alternativa, quando não deu na hora (D-135, D-137). */
    @PostMapping("/api/v1/registros-atendimento/{registroId}/link-assinatura")
    @ResponseStatus(HttpStatus.CREATED)
    public LinkAssinaturaResponse linkAssinatura(
            @PathVariable UUID registroId, @RequestBody(required = false) NovoLinkAssinaturaRequest request) {
        return assinaturaProcedimentoService.criarLink(
                registroId, request != null && request.enviar(), usuarioAutenticadoProvider.obter());
    }

    /** PDF do registro assinado pelo paciente (D-136). */
    @GetMapping("/api/v1/registros-atendimento/{registroId}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable UUID registroId) {
        DocumentoBaixadoDto documento = prontuarioService.pdf(registroId, usuarioAutenticadoProvider.obter());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(documento.nomeArquivo()).build().toString())
                .body(documento.conteudo());
    }
}
