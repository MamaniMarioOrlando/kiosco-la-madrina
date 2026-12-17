package devMario.example.kioscoLaMadrina.integration;

import com.jayway.jsonpath.JsonPath;
import devMario.example.kioscoLaMadrina.config.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.Map;
import java.util.UUID;

/**
 * Corre contra un servidor HTTP real (no MockMvc).
 * MockMvc no ejecuta el forward interno a /error que hace el contenedor tras un sendError(),
 * así que no detecta bugs donde un 403 termina llegando al cliente como 401.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class RealServerSecurityIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private RestTestClient rest;

    @Test
    void employee_AccessingAdminEndpoint_Gets403_Not401() {
        String adminToken = login("admin", "AdminPass123!");
        String username = "emp_" + UUID.randomUUID().toString().substring(0, 8);
        rest.post().uri("/api/users")
                .headers(headers -> headers.setBearerAuth(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", username, "email", username + "@kiosco.test",
                        "password", "EmployeePass123", "role", "EMPLOYEE"))
                .exchange()
                .expectStatus().isCreated();

        String employeeToken = login(username, "EmployeePass123");
        rest.get().uri("/api/users")
                .headers(headers -> headers.setBearerAuth(employeeToken))
                .exchange()
                // Un 401 haría que el frontend cierre la sesión de un empleado que solo no tiene permiso.
                .expectStatus().isForbidden()
                // Mismo formato JSON que el resto de los errores de la API, con un mensaje apto para mostrar.
                .expectBody()
                .jsonPath("$.message").isEqualTo("No tienes permisos suficientes para realizar esta acción.")
                .jsonPath("$.path").isEqualTo("/api/users");
    }

    @Test
    void requestWithoutToken_Gets401() {
        rest.get().uri("/api/products")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.message").isEqualTo("Tu sesión no es válida o expiró. Iniciá sesión nuevamente.");
    }

    private String login(String username, String password) {
        String body = rest.post().uri("/api/auth/signin")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", username, "password", password))
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .returnResult()
                .getResponseBody();
        return JsonPath.read(body, "$.token");
    }
}
