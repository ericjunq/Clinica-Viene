package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.NovoAdendoRequest;
import br.com.clinicaviene.dto.NovoRegistroAtendimentoRequest;
import br.com.clinicaviene.dto.ProntuarioResponse;
import br.com.clinicaviene.service.ProntuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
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

/** Prontuário do paciente, registros de atendimento e adendos (D-121). Só o profissional vinculado. */
@RestController
@RequiredArgsConstructor
public class ProntuarioController {

    private final ProntuarioService prontuarioService;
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
}
