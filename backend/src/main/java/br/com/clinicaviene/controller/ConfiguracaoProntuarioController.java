package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.CamposProntuario;
import br.com.clinicaviene.dto.ConfiguracaoProntuarioRequest;
import br.com.clinicaviene.dto.ConfiguracaoProntuarioResponse;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.service.ConfiguracaoProntuarioService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Configuração do prontuário por área (D-120): {@code /api/v1/configuracoes-prontuario}. */
@RestController
@RequestMapping("/api/v1/configuracoes-prontuario")
@RequiredArgsConstructor
public class ConfiguracaoProntuarioController {

    private final ConfiguracaoProntuarioService configuracaoService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    @GetMapping
    public List<ConfiguracaoProntuarioResponse> listar() {
        return configuracaoService.listar(usuarioAutenticadoProvider.obter());
    }

    @GetMapping("/exemplos")
    public Map<AreaAtuacao, CamposProntuario> exemplos() {
        return configuracaoService.exemplos(usuarioAutenticadoProvider.obter());
    }

    @GetMapping("/{area}")
    public ConfiguracaoProntuarioResponse daArea(@PathVariable AreaAtuacao area) {
        return configuracaoService.daArea(area, usuarioAutenticadoProvider.obter());
    }

    @PutMapping("/{area}")
    public ConfiguracaoProntuarioResponse salvar(
            @PathVariable AreaAtuacao area, @Valid @RequestBody ConfiguracaoProntuarioRequest request) {
        return configuracaoService.salvar(area, request.campos(), usuarioAutenticadoProvider.obter());
    }
}
