package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.BloqueioConsultorioResponse;
import br.com.clinicaviene.dto.NovoBloqueioConsultorioRequest;
import br.com.clinicaviene.service.BloqueioConsultorioService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Bloqueios de consultório (manutenção etc.): {@code /api/v1/bloqueios-consultorio} (D-113). */
@RestController
@RequestMapping("/api/v1/bloqueios-consultorio")
@RequiredArgsConstructor
public class BloqueioConsultorioController {

    private final BloqueioConsultorioService bloqueioService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    @GetMapping
    public List<BloqueioConsultorioResponse> listar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return bloqueioService.listar(de, ate, usuarioAutenticadoProvider.obter());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BloqueioConsultorioResponse bloquear(@Valid @RequestBody NovoBloqueioConsultorioRequest request) {
        return bloqueioService.bloquear(request, usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/{id}/cancelar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelar(@PathVariable UUID id) {
        bloqueioService.cancelar(id, usuarioAutenticadoProvider.obter());
    }
}
