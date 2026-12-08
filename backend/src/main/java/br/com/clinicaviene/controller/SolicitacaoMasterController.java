package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.AtenderSolicitacaoMasterRequest;
import br.com.clinicaviene.dto.NovaPromocaoMasterRequest;
import br.com.clinicaviene.dto.NovaSolicitacaoMasterRequest;
import br.com.clinicaviene.dto.RecusarSolicitacaoMasterRequest;
import br.com.clinicaviene.dto.SolicitacaoMasterResponse;
import br.com.clinicaviene.service.SolicitacaoMasterService;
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

/** Solicitações de novo MASTER ao DEV: {@code /api/v1/solicitacoes-master} (D-114). */
@RestController
@RequestMapping("/api/v1/solicitacoes-master")
@RequiredArgsConstructor
public class SolicitacaoMasterController {

    private final SolicitacaoMasterService solicitacaoService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    @GetMapping
    public List<SolicitacaoMasterResponse> listar() {
        return solicitacaoService.listar(usuarioAutenticadoProvider.obter());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitacaoMasterResponse solicitar(@Valid @RequestBody NovaSolicitacaoMasterRequest request) {
        return solicitacaoService.solicitar(request, usuarioAutenticadoProvider.obter());
    }

    /** Promover um ADMIN a MASTER (D-117): o DEV aprova ou recusa como nos demais pedidos. */
    @PostMapping("/promocao")
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitacaoMasterResponse solicitarPromocao(@Valid @RequestBody NovaPromocaoMasterRequest request) {
        return solicitacaoService.solicitarPromocao(
                request.usuarioId(), request.justificativa(), usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/{id}/atender")
    public SolicitacaoMasterResponse atender(
            @PathVariable UUID id, @Valid @RequestBody AtenderSolicitacaoMasterRequest request) {
        return solicitacaoService.atender(id, request.senhaProvisoria(), usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/{id}/recusar")
    public SolicitacaoMasterResponse recusar(
            @PathVariable UUID id, @Valid @RequestBody RecusarSolicitacaoMasterRequest request) {
        return solicitacaoService.recusar(id, request.motivo(), usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/{id}/cancelar")
    public SolicitacaoMasterResponse cancelar(@PathVariable UUID id) {
        return solicitacaoService.cancelar(id, usuarioAutenticadoProvider.obter());
    }
}
