package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.AcessoClinicoResponse;
import br.com.clinicaviene.dto.AcessoEmergenciaResponse;
import br.com.clinicaviene.dto.ConferirAcessoEmergenciaRequest;
import br.com.clinicaviene.dto.NovoAcessoEmergenciaRequest;
import br.com.clinicaviene.service.AcessoProntuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Acesso ao conteúdo clínico e acesso de emergência (D-122). */
@RestController
@RequiredArgsConstructor
public class AcessoEmergenciaController {

    private final AcessoProntuarioService acessoService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    /** Para o profissional: tem vínculo? há emergência vigente? a área permite? */
    @GetMapping("/api/v1/pacientes/{pacienteId}/acesso-clinico")
    public AcessoClinicoResponse situacao(@PathVariable UUID pacienteId) {
        return acessoService.situacao(pacienteId, usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/api/v1/pacientes/{pacienteId}/acesso-emergencia")
    @ResponseStatus(HttpStatus.CREATED)
    public AcessoEmergenciaResponse abrir(
            @PathVariable UUID pacienteId,
            @Valid @RequestBody NovoAcessoEmergenciaRequest request,
            HttpServletRequest http) {
        return acessoService.abrirEmergencia(
                pacienteId,
                request.justificativa(),
                usuarioAutenticadoProvider.obter(),
                http.getRemoteAddr(),
                http.getHeader(HttpHeaders.USER_AGENT));
    }

    /** Para o MASTER: acessos de emergência dos últimos 90 dias, com motivo, usos e conferência (D-125). */
    @GetMapping("/api/v1/acessos-emergencia")
    public List<AcessoEmergenciaResponse> listar() {
        return acessoService.listarParaMaster(usuarioAutenticadoProvider.obter());
    }

    /** O MASTER confere o acesso: CONFERIDO ou QUESTIONADO (com comentário). */
    @PostMapping("/api/v1/acessos-emergencia/{id}/conferencia")
    public AcessoEmergenciaResponse conferir(
            @PathVariable UUID id, @Valid @RequestBody ConferirAcessoEmergenciaRequest request) {
        return acessoService.conferir(id, request.situacao(), request.comentario(), usuarioAutenticadoProvider.obter());
    }
}
