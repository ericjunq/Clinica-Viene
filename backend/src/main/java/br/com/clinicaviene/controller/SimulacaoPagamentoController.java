package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.SimulacaoPagamentoResponse;
import br.com.clinicaviene.service.SimulacaoPagamentoService;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Simulação de pagamento (D-129): calculadora avulsa e simulação do total de um orçamento. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SimulacaoPagamentoController {

    private final SimulacaoPagamentoService simulacaoService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    @GetMapping("/financeiro/simulacao")
    public SimulacaoPagamentoResponse simular(@RequestParam BigDecimal valor) {
        return simulacaoService.simular(valor, usuarioAutenticadoProvider.obter());
    }

    @GetMapping("/orcamentos/{id}/simulacao")
    public SimulacaoPagamentoResponse simularOrcamento(@PathVariable UUID id) {
        return simulacaoService.simularOrcamento(id, usuarioAutenticadoProvider.obter());
    }
}
