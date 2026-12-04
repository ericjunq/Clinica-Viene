package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.ConfiguracaoFinanceiraRequest;
import br.com.clinicaviene.dto.ConfiguracaoFinanceiraResponse;
import br.com.clinicaviene.dto.ExemplosFinanceiroResponse;
import br.com.clinicaviene.dto.NovaTaxaRequest;
import br.com.clinicaviene.dto.NovoRepasseRequest;
import br.com.clinicaviene.dto.RepasseResponse;
import br.com.clinicaviene.dto.TaxaResponse;
import br.com.clinicaviene.service.ConfiguracaoFinanceiraService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Configurações do financeiro (D-126): {@code /api/v1/financeiro/configuracao}. */
@RestController
@RequestMapping("/api/v1/financeiro/configuracao")
@RequiredArgsConstructor
public class ConfiguracaoFinanceiraController {

    private final ConfiguracaoFinanceiraService configuracaoService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    @GetMapping("/taxas")
    public List<TaxaResponse> taxas() {
        return configuracaoService.taxas(usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/taxas")
    @ResponseStatus(HttpStatus.CREATED)
    public TaxaResponse criarTaxa(@Valid @RequestBody NovaTaxaRequest request) {
        return configuracaoService.criarTaxa(request, usuarioAutenticadoProvider.obter());
    }

    @GetMapping("/repasses")
    public List<RepasseResponse> repasses() {
        return configuracaoService.repasses(usuarioAutenticadoProvider.obter());
    }

    @PostMapping("/repasses")
    @ResponseStatus(HttpStatus.CREATED)
    public RepasseResponse criarRepasse(@Valid @RequestBody NovoRepasseRequest request) {
        return configuracaoService.criarRepasse(request, usuarioAutenticadoProvider.obter());
    }

    @GetMapping("/geral")
    public ConfiguracaoFinanceiraResponse geral() {
        return configuracaoService.geral(usuarioAutenticadoProvider.obter());
    }

    @PutMapping("/geral")
    public ConfiguracaoFinanceiraResponse salvarGeral(@Valid @RequestBody ConfiguracaoFinanceiraRequest request) {
        return configuracaoService.salvarGeral(request, usuarioAutenticadoProvider.obter());
    }

    /** Taxas de referência, % de repasse da odontologia e configuração geral padrão — só o que ainda não existe. */
    @PostMapping("/exemplos")
    public ExemplosFinanceiroResponse carregarExemplo() {
        return configuracaoService.carregarExemplo(usuarioAutenticadoProvider.obter());
    }
}
