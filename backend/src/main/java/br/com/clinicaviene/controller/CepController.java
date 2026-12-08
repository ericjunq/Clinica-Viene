package br.com.clinicaviene.controller;

import br.com.clinicaviene.dto.EnderecoCepResponse;
import br.com.clinicaviene.service.CepService;
import br.com.clinicaviene.service.LimiteTentativasService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endereço pelo CEP (D-119). 200 com o endereço; 204 quando não achou (ou o serviço está fora) — a tela segue com o
 * endereço digitado à mão.
 */
@RestController
@RequiredArgsConstructor
public class CepController {

    private final CepService cepService;
    private final LimiteTentativasService limiteTentativasService;

    /** Para o cadastro público do paciente: com limite por IP (não vira consulta aberta para qualquer um). */
    @GetMapping("/api/v1/publico/cep/{cep}")
    public ResponseEntity<EnderecoCepResponse> publico(@PathVariable String cep, HttpServletRequest http) {
        limiteTentativasService.verificarCadastroPublico(http.getRemoteAddr());
        return resposta(cep);
    }

    /** Para quem está logado (ex.: recepção corrigindo o endereço do paciente). */
    @GetMapping("/api/v1/cep/{cep}")
    public ResponseEntity<EnderecoCepResponse> interno(@PathVariable String cep) {
        return resposta(cep);
    }

    private ResponseEntity<EnderecoCepResponse> resposta(String cep) {
        return cepService
                .consultar(cep)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
