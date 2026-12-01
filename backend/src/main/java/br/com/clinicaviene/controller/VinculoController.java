package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.EncerrarVinculoRequest;
import br.com.clinicaviene.dto.NovoVinculoRequest;
import br.com.clinicaviene.dto.VinculoResponse;
import br.com.clinicaviene.service.VinculoService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Vínculos profissional↔paciente (D-118). */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class VinculoController {

    private final VinculoService vinculoService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    @GetMapping("/pacientes/{pacienteId}/vinculos")
    public List<VinculoResponse> listar(@PathVariable UUID pacienteId) {
        return vinculoService.listar(pacienteId, usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/pacientes/{pacienteId}/vinculos")
    @ResponseStatus(HttpStatus.CREATED)
    public VinculoResponse criar(@PathVariable UUID pacienteId, @Valid @RequestBody NovoVinculoRequest request) {
        return vinculoService.criarManual(
                pacienteId, request.profissionalId(), request.motivo(), usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/vinculos/{id}/encerrar")
    public VinculoResponse encerrar(@PathVariable UUID id, @Valid @RequestBody EncerrarVinculoRequest request) {
        return vinculoService.encerrar(id, request.motivo(), usuarioAutenticadoProvider.obter());
    }

    /** Encerra este vínculo e abre outro com o novo profissional (D-004). */
    @PostMapping("/vinculos/{id}/transferir")
    @ResponseStatus(HttpStatus.CREATED)
    public VinculoResponse transferir(@PathVariable UUID id, @Valid @RequestBody NovoVinculoRequest request) {
        return vinculoService.transferir(
                id, request.profissionalId(), request.motivo(), usuarioAutenticadoProvider.obter());
    }
}
