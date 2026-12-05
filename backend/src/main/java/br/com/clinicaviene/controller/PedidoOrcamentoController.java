package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.AtenderPedidoOrcamentoRequest;
import br.com.clinicaviene.dto.EnviarPedidoOrcamentoRequest;
import br.com.clinicaviene.dto.OrcamentoResponse;
import br.com.clinicaviene.dto.PedidoOrcamentoResponse;
import br.com.clinicaviene.service.PedidoOrcamentoService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Pedido de orçamento do profissional à recepção (D-140). */
@RestController
@RequiredArgsConstructor
public class PedidoOrcamentoController {

    private final PedidoOrcamentoService pedidoService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    /** O profissional envia os procedimentos do registro, com o valor sugerido (opcional) de cada um. */
    @PostMapping("/api/v1/registros-atendimento/{registroId}/pedido-orcamento")
    @ResponseStatus(HttpStatus.CREATED)
    public PedidoOrcamentoResponse enviar(
            @PathVariable UUID registroId, @Valid @RequestBody(required = false) EnviarPedidoOrcamentoRequest request) {
        return pedidoService.enviar(
                registroId, request == null ? null : request.valores(), usuarioAutenticadoProvider.obter());
    }

    /** Recepção/MASTER: pedidos do paciente esperando virar orçamento. */
    @GetMapping("/api/v1/pacientes/{pacienteId}/pedidos-orcamento")
    public List<PedidoOrcamentoResponse> pendentes(@PathVariable UUID pacienteId) {
        return pedidoService.pendentesDoPaciente(pacienteId, usuarioAutenticadoProvider.obter());
    }

    /** Recepção/MASTER: cria o orçamento com os itens do pedido e os valores finais. */
    @PostMapping("/api/v1/pedidos-orcamento/{pedidoId}/orcamento")
    @ResponseStatus(HttpStatus.CREATED)
    public OrcamentoResponse atender(
            @PathVariable UUID pedidoId, @Valid @RequestBody AtenderPedidoOrcamentoRequest request) {
        return pedidoService.atender(pedidoId, request.valores(), usuarioAutenticadoProvider.obter());
    }
}
