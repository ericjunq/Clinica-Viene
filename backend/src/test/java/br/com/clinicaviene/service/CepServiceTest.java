package br.com.clinicaviene.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.clinicaviene.config.CepProperties;
import br.com.clinicaviene.dto.EnderecoCepResponse;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Endereço pelo CEP (D-119) contra um servidor local que imita o ViaCEP — nenhum teste sai para a internet. */
class CepServiceTest {

    private HttpServer servidor;
    private final List<String> caminhos = new ArrayList<>();

    @BeforeEach
    void subirServidor() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/ws", troca -> {
            String caminho = troca.getRequestURI().getPath();
            caminhos.add(caminho);
            String corpo;
            int status = 200;
            if (caminho.equals("/ws/45000000/json/")) {
                corpo = """
                        {"cep":"45000-000","logradouro":"Rua Fictícia","complemento":"","bairro":"Centro",
                         "localidade":"Vitória da Conquista","uf":"BA"}""";
            } else if (caminho.equals("/ws/99999999/json/")) {
                corpo = "{\"erro\": \"true\"}";
            } else {
                status = 500;
                corpo = "{}";
            }
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            troca.sendResponseHeaders(status, bytes.length);
            troca.getResponseBody().write(bytes);
            troca.close();
        });
        servidor.start();
    }

    @AfterEach
    void derrubarServidor() {
        servidor.stop(0);
    }

    private CepService servico(boolean habilitado) {
        return new CepService(new CepProperties(
                habilitado, "http://127.0.0.1:" + servidor.getAddress().getPort() + "/ws", Duration.ofSeconds(2)));
    }

    @Test
    void achaOEnderecoMandandoSoOsDigitos() {
        assertThat(servico(true).consultar("45000-000"))
                .contains(new EnderecoCepResponse("45000000", "Rua Fictícia", "Centro", "Vitória da Conquista", "BA"));
        assertThat(caminhos).containsExactly("/ws/45000000/json/");
    }

    @Test
    void cepInexistenteOuServicoForaDevolvemVazio() {
        assertThat(servico(true).consultar("99999-999")).isEmpty();
        assertThat(servico(true).consultar("12345-678")).isEmpty(); // servidor responde 500
    }

    @Test
    void desligadoNaoConsultaNinguem() {
        assertThat(servico(false).consultar("45000-000")).isEmpty();
        assertThat(caminhos).isEmpty();
    }

    @Test
    void cepComTamanhoErradoERecusado() {
        assertThatThrownBy(() -> servico(true).consultar("4500"))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("8 números");
        assertThat(caminhos).isEmpty();
    }
}
