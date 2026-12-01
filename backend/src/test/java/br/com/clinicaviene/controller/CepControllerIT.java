package br.com.clinicaviene.controller;

import static io.restassured.RestAssured.given;

import br.com.clinicaviene.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** Endereço pelo CEP (D-119): rota pública com limite, rota interna só logado; nos testes o serviço está desligado. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class CepControllerIT {

    @Value("${local.server.port}")
    private int porta;

    @Test
    void publicaRespondeSemConteudoQuandoNaoAchaERecusaCepInvalido() {
        given().port(porta).get("/api/v1/publico/cep/45000-000").then().statusCode(204);
        given().port(porta).get("/api/v1/publico/cep/123").then().statusCode(422);
    }

    @Test
    void internaExigeLogin() {
        given().port(porta).get("/api/v1/cep/45000000").then().statusCode(401);
    }
}
