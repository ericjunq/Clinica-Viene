package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.PedidoBloqueioResponse;
import br.com.clinicaviene.dto.RecusarPedidoBloqueioRequest;
import br.com.clinicaviene.service.PedidoBloqueioService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Resposta aos pedidos de bloqueio: {@code /api/v1/pedidos-bloqueio/{id}} (D-113). */
@RestController
@RequestMapping("/api/v1/pedidos-bloqueio")
@RequiredArgsConstructor
public class PedidoBloqueioController {

    private final PedidoBloqueioService pedidoBloqueioService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    /** O profissional aprova: o horário vira ausência. */
    @PostMapping("/{id}/aprovar")
    public PedidoBloqueioResponse aprovar(@PathVariable UUID id) {
        return pedidoBloqueioService.aprovar(id, usuarioAutenticadoProvider.obter());
    }

    /** O profissional recusa (motivo opcional). */
    @PostMapping("/{id}/recusar")
    public PedidoBloqueioResponse recusar(
            @PathVariable UUID id, @Valid @RequestBody(required = false) RecusarPedidoBloqueioRequest request) {
        return pedidoBloqueioService.recusar(
                id, request == null ? null : request.motivo(), usuarioAutenticadoProvider.obter());
    }

    /** Quem pediu (recepção/MASTER) desiste enquanto está pendente. */
    @PostMapping("/{id}/cancelar")
    public PedidoBloqueioResponse cancelar(@PathVariable UUID id) {
        return pedidoBloqueioService.cancelar(id, usuarioAutenticadoProvider.obter());
    }
}
