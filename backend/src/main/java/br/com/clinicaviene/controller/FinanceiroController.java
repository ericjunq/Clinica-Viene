package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.AcertoRepasseRequest;
import br.com.clinicaviene.dto.RelatorioFinanceiroResponse;
import br.com.clinicaviene.dto.RepassesResponse;
import br.com.clinicaviene.service.RelatorioFinanceiroService;
import br.com.clinicaviene.service.RepasseService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Repasses e relatório do financeiro (D-131), só o MASTER: {@code /api/v1/financeiro}. */
@RestController
@RequestMapping("/api/v1/financeiro")
@RequiredArgsConstructor
public class FinanceiroController {

    private final RepasseService repasseService;
    private final RelatorioFinanceiroService relatorioService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    @GetMapping("/repasses")
    public List<RepassesResponse.Resumo> repasses() {
        return repasseService.porProfissional(usuarioAutenticadoProvider.obter());
    }

    @GetMapping("/repasses/{profissionalId}")
    public RepassesResponse.DoProfissional doProfissional(@PathVariable UUID profissionalId) {
        return repasseService.doProfissional(profissionalId, usuarioAutenticadoProvider.obter());
    }

    /** Acerto: paga ao profissional tudo o que está liberado. */
    @PostMapping("/repasses/{profissionalId}/acertos")
    public RepassesResponse.DoProfissional acertar(
            @PathVariable UUID profissionalId, @Valid @RequestBody(required = false) AcertoRepasseRequest request) {
        return repasseService.acertar(
                profissionalId, request == null ? null : request.observacao(), usuarioAutenticadoProvider.obter());
    }

    @GetMapping("/relatorio")
    public RelatorioFinanceiroResponse relatorio(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return relatorioService.gerar(inicio, fim, usuarioAutenticadoProvider.obter());
    }
}
