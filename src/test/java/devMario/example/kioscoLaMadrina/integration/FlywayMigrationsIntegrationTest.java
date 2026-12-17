package devMario.example.kioscoLaMadrina.integration;

import devMario.example.kioscoLaMadrina.config.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cada script de db/migration se aplica al arrancar la app. Protege contra dos fallas silenciosas:
 * - Un archivo mal nombrado (p. ej. "V8_algo.sql", con un solo guion bajo): Flyway lo ignora sin avisar.
 * - Flyway apagado (p. ej. al migrar de Spring Boot falta su starter): en producción la base ya tiene
 *   las tablas, ddl-auto=validate pasa igual y las migraciones nuevas nunca se ejecutan.
 * Consulta la tabla de historial con SQL, sin la API de Flyway: el test no depende de lo que verifica.
 */
@ActiveProfiles("test")
class FlywayMigrationsIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void everyMigrationScriptIsAppliedAtStartup() throws IOException {
        List<String> scripts = Arrays.stream(new PathMatchingResourcePatternResolver()
                        .getResources("classpath:db/migration/*.sql"))
                .map(Resource::getFilename)
                .toList();
        List<String> applied = jdbcTemplate.queryForList(
                "SELECT script FROM flyway_schema_history WHERE type = 'SQL' AND success", String.class);

        // Sin esto, si los scripts cambian de carpeta, dos listas vacías serían "iguales" y el test pasaría.
        assertThat(scripts).isNotEmpty();
        assertThat(applied).containsExactlyInAnyOrderElementsOf(scripts);
    }
}
