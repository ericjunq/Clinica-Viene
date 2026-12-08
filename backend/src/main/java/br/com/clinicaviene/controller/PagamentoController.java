package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.CancelarPagamentoRequest;
import br.com.clinicaviene.dto.NovoPagamentoRequest;
import br.com.clinicaviene.dto.PagamentosOrcamentoResponse;
import br.com.clinicaviene.dto.RecebimentoRequest;
import br.com.clinicaviene.service.PagamentoService;
import jakarta.validation.Valid;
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

/** Pagamentos (D-130): {@code /api/v1/orcamentos/{id}/pagamentos} e {@code /api/v1/pagamentos/{id}}. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class PagamentoController {

    private final PagamentoService pagamentoService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    @GetMapping("/orcamentos/{orcamentoId}/pagamentos")
    public PagamentosOrcamentoResponse doOrcamento(@PathVariable UUID orcamentoId) {
        return pagamentoService.doOrcamento(orcamentoId, usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/orcamentos/{orcamentoId}/pagamentos")
    @ResponseStatus(HttpStatus.CREATED)
    public PagamentosOrcamentoResponse registrar(
            @PathVariable UUID orcamentoId, @Valid @RequestBody NovoPagamentoRequest request) {
        return pagamentoService.registrar(orcamentoId, request, usuarioAutenticadoProvider.obter());
    }

    /** Recebimento de boleto/carnê (valor maior que a parcela = adiantamento). */
    @PostMapping("/pagamentos/{id}/recebimentos")
    public PagamentosOrcamentoResponse receber(@PathVariable UUID id, @Valid @RequestBody RecebimentoRequest request) {
        return pagamentoService.receber(id, request.valor(), request.observacao(), usuarioAutenticadoProvider.obter());
    }

    /** Cancela (nada recebido) ou estorna (já recebido — só o MASTER). */
    @PostMapping("/pagamentos/{id}/cancelar")
    public PagamentosOrcamentoResponse cancelar(
            @PathVariable UUID id, @Valid @RequestBody CancelarPagamentoRequest request) {
        return pagamentoService.cancelar(id, request.motivo(), usuarioAutenticadoProvider.obter());
    }
}
