package devMario.example.kioscoLaMadrina.integration;

import com.jayway.jsonpath.JsonPath;
import devMario.example.kioscoLaMadrina.config.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.Map;
import java.util.UUID;

/**
 * En producción las conexiones llegan a través del proxy de Railway, que informa la IP del cliente en
 * X-Forwarded-For. Corre contra el servidor real porque esa lógica vive en Tomcat (MockMvc no la ejecuta).
 * El test se conecta desde 127.0.0.1, una dirección interna que Tomcat trata como proxy de confianza.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class ClientIpBehindProxyIntegrationTest extends AbstractIntegrationTest {

    private static final String EMPLOYEE_PASSWORD = "EmployeePass123";

    @Autowired
    private RestTestClient rest;

    @Test
    void clientsBehindTheProxyAreLimitedSeparately() {
        String username = createEmployee();
        failFiveTimes(username, "203.0.113.10");

        // Otro cliente detrás del mismo proxy no hereda el bloqueo.
        login(username, "incorrecta", "203.0.113.20").expectStatus().isUnauthorized();
    }

    @Test
    void aSpoofedForwardedForCannotDodgeTheLimit() {
        String username = createEmployee();
        // El atacante inventa una IP distinta en cada intento; el proxy agrega la real al final.
        for (int i = 0; i < 5; i++) {
            login(username, "incorrecta", "1.1.1." + i + ", 198.51.100.7");
        }

        login(username, "incorrecta", "9.9.9.9, 198.51.100.7").expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    private void failFiveTimes(String username, String forwardedFor) {
        for (int i = 0; i < 5; i++) {
            login(username, "incorrecta", forwardedFor).expectStatus().isUnauthorized();
        }
        login(username, "incorrecta", forwardedFor).expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    private String createEmployee() {
        String adminBody = login("admin", "AdminPass123!", "203.0.113.99")
                .expectStatus().isOk()
                .expectBody(String.class)
                .returnResult()
                .getResponseBody();
        String adminToken = JsonPath.read(adminBody, "$.token");
        String username = "emp_" + UUID.randomUUID().toString().substring(0, 8);

        rest.post().uri("/api/users")
                .headers(headers -> headers.setBearerAuth(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", username, "email", username + "@kiosco.test",
                        "password", EMPLOYEE_PASSWORD, "role", "EMPLOYEE"))
                .exchange()
                .expectStatus().isCreated();
        return username;
    }

    private RestTestClient.ResponseSpec login(String username, String password, String forwardedFor) {
        return rest.post().uri("/api/auth/signin")
                .header("X-Forwarded-For", forwardedFor)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", username, "password", password))
                .exchange();
    }
}
