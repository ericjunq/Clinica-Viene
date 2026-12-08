package br.com.clinicaviene.service;

import br.com.clinicaviene.config.CepProperties;
import br.com.clinicaviene.dto.EnderecoCepResponse;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import java.net.http.HttpClient;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Endereço pelo CEP (D-119), consultado pelo backend no ViaCEP (ou outro serviço compatível): o serviço externo recebe
 * só os 8 dígitos — nunca o IP nem outro dado do paciente. Falha, demora ou CEP inexistente não atrapalham: devolve
 * vazio e a pessoa digita o endereço. Nada é guardado nem registrado em log (nem o CEP).
 */
@Slf4j
@Service
public class CepService {

    private static final ParameterizedTypeReference<Map<String, Object>> MAPA = new ParameterizedTypeReference<>() {};

    private final CepProperties propriedades;
    private final RestClient http;

    public CepService(CepProperties propriedades) {
        this.propriedades = propriedades;
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(propriedades.tempoLimite())
                .build());
        fabrica.setReadTimeout(propriedades.tempoLimite());
        this.http = RestClient.builder()
                .baseUrl(propriedades.urlBase())
                .requestFactory(fabrica)
                .build();
    }

    /** @return o endereço, ou vazio (CEP inexistente, serviço desligado ou indisponível) */
    public Optional<EnderecoCepResponse> consultar(String cep) {
        String digitos = cep == null ? "" : cep.replaceAll("\\D", "");
        if (digitos.length() != 8) {
            throw new RegraNegocioException("CEP inválido: informe os 8 números.");
        }
        if (!propriedades.habilitado()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> r =
                    http.get().uri("/{cep}/json/", digitos).retrieve().body(MAPA);
            if (r == null || Boolean.TRUE.equals(r.get("erro")) || "true".equals(String.valueOf(r.get("erro")))) {
                return Optional.empty();
            }
            return Optional.of(new EnderecoCepResponse(
                    digitos,
                    texto(r.get("logradouro")),
                    texto(r.get("bairro")),
                    texto(r.get("localidade")),
                    texto(r.get("uf"))));
        } catch (RestClientException e) {
            log.warn("Consulta de CEP indisponível: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private static String texto(Object valor) {
        if (valor == null) {
            return null;
        }
        String s = valor.toString().trim();
        return s.isEmpty() ? null : s;
    }
}
