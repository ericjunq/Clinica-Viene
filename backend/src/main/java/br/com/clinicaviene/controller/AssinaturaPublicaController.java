package br.com.clinicaviene.controller;

import br.com.clinicaviene.dto.AssinaturaPublicaRequest;
import br.com.clinicaviene.dto.ProntuarioResponse;
import br.com.clinicaviene.dto.ResumoAssinaturaResponse;
import br.com.clinicaviene.service.AssinaturaProcedimentoService;
import br.com.clinicaviene.service.LimiteTentativasService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Página pública do link para o paciente assinar o registro de procedimento depois (D-137). O token vai no cabeçalho
 * {@value #TOKEN}; o CPF de quem assina, no corpo. Com limite por IP das rotas públicas.
 */
@RestController
@RequestMapping("/api/v1/publico/assinaturas-procedimento")
@RequiredArgsConstructor
public class AssinaturaPublicaController {

    public static final String TOKEN = "X-Assinatura-Procedimento";

    private final AssinaturaProcedimentoService assinaturaService;
    private final LimiteTentativasService limiteTentativasService;

    @PostMapping("/resumo")
    public ResumoAssinaturaResponse resumo(
            @RequestHeader(name = TOKEN, required = false) String token,
            @Valid @RequestBody AssinaturaPublicaRequest request,
            HttpServletRequest http) {
        limiteTentativasService.verificarCadastroPublico(http.getRemoteAddr());
        return assinaturaService.resumo(token, request.cpf());
    }

    @PostMapping("/assinar")
    public ProntuarioResponse.AssinaturaPaciente assinar(
            @RequestHeader(name = TOKEN, required = false) String token,
            @Valid @RequestBody AssinaturaPublicaRequest request,
            HttpServletRequest http) {
        limiteTentativasService.verificarCadastroPublico(http.getRemoteAddr());
        return assinaturaService.assinarPeloLink(
                token,
                request.cpf(),
                request.assinatura(),
                request.declaracao(),
                http.getRemoteAddr(),
                http.getHeader(HttpHeaders.USER_AGENT));
    }
}
