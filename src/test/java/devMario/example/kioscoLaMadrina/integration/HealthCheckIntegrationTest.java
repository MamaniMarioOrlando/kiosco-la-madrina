package devMario.example.kioscoLaMadrina.integration;

import devMario.example.kioscoLaMadrina.config.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Health check: Railway consulta /actuator/health después de cada deploy y recién le pasa el tráfico a la
 * versión nueva cuando responde UP. Quien pregunta es Railway, sin usuario ni token: por eso es público.
 *
 * Mínimo privilegio: solo se publica el estado, sin detalles (versión de la base, espacio en disco...), y el
 * resto de Actuator no existe. Endpoints como /actuator/env o /actuator/heapdump mostrarían los secretos.
 */
@ActiveProfiles("test")
class HealthCheckIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void health_IsPublicAndOnlyReportsTheStatus() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist())
                .andExpect(jsonPath("$.details").doesNotExist())
                .andExpect(jsonPath("$.groups").doesNotExist());
    }

    @Test
    void otherActuatorRoutes_RequireToken() throws Exception {
        // El permiso es para la ruta exacta, no para /actuator/**: lo demás sigue la regla general.
        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/actuator",
            "/actuator/health/db",
            "/actuator/health/liveness",
            "/actuator/health/readiness",
            "/actuator/env",
            "/actuator/configprops",
            "/actuator/heapdump",
            "/actuator/threaddump",
            "/actuator/beans",
            "/actuator/mappings",
            "/actuator/loggers",
            "/actuator/metrics",
            "/actuator/info"
    })
    @WithMockUser(username = "admin", authorities = "ADMIN")
    void otherActuatorEndpoints_DoNotExist_EvenForAnAdmin(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isNotFound());
    }
}
