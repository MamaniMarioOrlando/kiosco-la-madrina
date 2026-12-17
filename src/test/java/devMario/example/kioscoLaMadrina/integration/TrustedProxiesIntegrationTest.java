package devMario.example.kioscoLaMadrina.integration;

import devMario.example.kioscoLaMadrina.config.AbstractIntegrationTest;
import org.apache.catalina.util.NetMaskSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.tomcat.autoconfigure.TomcatServerProperties;
import org.springframework.test.context.ActiveProfiles;

import java.net.UnknownHostException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proxies de los que se acepta X-Forwarded-For con la configuración por defecto (segura).
 * Solo redes privadas: un cliente de internet no puede hacerse pasar por proxy para falsificar su IP.
 * Por eso en Railway, cuyos proxies tienen IPs públicas, hay que habilitarlo con
 * SERVER_TOMCAT_REMOTEIP_INTERNALPROXIES (ver application.yaml).
 */
@ActiveProfiles("test")
class TrustedProxiesIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TomcatServerProperties tomcatProperties;

    private NetMaskSet trustedProxies;

    @BeforeEach
    void loadDefaultNetworks() {
        String defaults = tomcatProperties.getRemoteip().getInternalProxies();
        // Desde Spring Boot 4 el valor por defecto es una lista de redes (CIDR, "10.0.0.0/8, ...") y no una
        // regex. Tomcat elige cómo leerlo según si contiene "/": si el formato vuelve a cambiar, este test
        // tiene que cambiar con él. NetMaskSet es el mismo parser que usa Tomcat para las listas CIDR.
        assertThat(defaults).contains("/");
        trustedProxies = NetMaskSet.parse(defaults);
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.0.0.5", "192.168.1.10", "172.16.0.1", "100.64.0.1", "127.0.0.1", "::1"})
    void privateAddressesAreTrustedByDefault(String address) throws UnknownHostException {
        assertThat(trustedProxies.contains(address)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "152.233.23.193", "152.233.23.194",   // proxies de Railway observados en producción
            "203.0.113.5", "8.8.8.8", "2001:db8::1"
    })
    void publicAddressesAreNotTrustedByDefault(String address) throws UnknownHostException {
        assertThat(trustedProxies.contains(address)).isFalse();
    }
}
