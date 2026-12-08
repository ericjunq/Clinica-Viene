package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.CancelarOrcamentoRequest;
import br.com.clinicaviene.dto.DecisaoDescontoRequest;
import br.com.clinicaviene.dto.ItemOrcamentoRequest;
import br.com.clinicaviene.dto.NovoOrcamentoRequest;
import br.com.clinicaviene.dto.ObservacaoOrcamentoRequest;
import br.com.clinicaviene.dto.OrcamentoResponse;
import br.com.clinicaviene.service.OrcamentoService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Orçamentos (D-128): {@code /api/v1/orcamentos} e {@code /api/v1/pacientes/{id}/orcamentos}. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class OrcamentoController {

    private final OrcamentoService orcamentoService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    @GetMapping("/pacientes/{pacienteId}/orcamentos")
    public List<OrcamentoResponse> doPaciente(@PathVariable UUID pacienteId) {
        return orcamentoService.doPaciente(pacienteId, usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/orcamentos")
    @ResponseStatus(HttpStatus.CREATED)
    public OrcamentoResponse criar(@Valid @RequestBody NovoOrcamentoRequest request) {
        return orcamentoService.criar(request.pacienteId(), request.observacao(), usuarioAutenticadoProvider.obter());
    }

    /** Para o MASTER: orçamentos com desconto esperando a decisão dele. */
    @GetMapping("/orcamentos/descontos-aguardando")
    public List<OrcamentoResponse> descontosAguardando() {
        return orcamentoService.descontosAguardando(usuarioAutenticadoProvider.obter());
    }

    @GetMapping("/orcamentos/{id}")
    public OrcamentoResponse buscar(@PathVariable UUID id) {
        return orcamentoService.buscar(id, usuarioAutenticadoProvider.obter());
    }

    @PutMapping("/orcamentos/{id}/observacao")
    public OrcamentoResponse alterarObservacao(
            @PathVariable UUID id, @Valid @RequestBody ObservacaoOrcamentoRequest request) {
        return orcamentoService.alterarObservacao(id, request.observacao(), usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/orcamentos/{id}/itens")
    @ResponseStatus(HttpStatus.CREATED)
    public OrcamentoResponse adicionarItem(@PathVariable UUID id, @Valid @RequestBody ItemOrcamentoRequest request) {
        return orcamentoService.adicionarItem(id, request, usuarioAutenticadoProvider.obter());
    }

    @PutMapping("/orcamentos/{id}/itens/{itemId}")
    public OrcamentoResponse alterarItem(
            @PathVariable UUID id, @PathVariable UUID itemId, @Valid @RequestBody ItemOrcamentoRequest request) {
        return orcamentoService.alterarItem(id, itemId, request, usuarioAutenticadoProvider.obter());
    }

    /** Tira o item de um orçamento ainda aberto (rascunho). */
    @DeleteMapping("/orcamentos/{id}/itens/{itemId}")
    public OrcamentoResponse removerItem(@PathVariable UUID id, @PathVariable UUID itemId) {
        return orcamentoService.removerItem(id, itemId, usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/orcamentos/{id}/itens/{itemId}/desconto/aprovar")
    public OrcamentoResponse aprovarDesconto(
            @PathVariable UUID id,
            @PathVariable UUID itemId,
            @Valid @RequestBody(required = false) DecisaoDescontoRequest request) {
        return orcamentoService.decidirDesconto(
                id, itemId, true, request == null ? null : request.resposta(), usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/orcamentos/{id}/itens/{itemId}/desconto/recusar")
    public OrcamentoResponse recusarDesconto(
            @PathVariable UUID id,
            @PathVariable UUID itemId,
            @Valid @RequestBody(required = false) DecisaoDescontoRequest request) {
        return orcamentoService.decidirDesconto(
                id, itemId, false, request == null ? null : request.resposta(), usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/orcamentos/{id}/fechar")
    public OrcamentoResponse fechar(@PathVariable UUID id) {
        return orcamentoService.fechar(id, usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/orcamentos/{id}/cancelar")
    public OrcamentoResponse cancelar(@PathVariable UUID id, @Valid @RequestBody CancelarOrcamentoRequest request) {
        return orcamentoService.cancelar(id, request.motivo(), usuarioAutenticadoProvider.obter());
    }
}
