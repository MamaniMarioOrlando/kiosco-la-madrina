package devMario.example.kioscoLaMadrina.controller;

import devMario.example.kioscoLaMadrina.dto.ProductDTO;
import devMario.example.kioscoLaMadrina.model.StockLevel;
import devMario.example.kioscoLaMadrina.service.ProductService;
import org.junit.jupiter.api.Test;
import devMario.example.kioscoLaMadrina.security.SecurityErrorResponder;
import devMario.example.kioscoLaMadrina.security.ratelimit.RateLimitConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Arrays;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Prueba el controller (validaciones y JSON), sin la cadena de filtros: la seguridad de estas rutas se prueba
// en ProductControllerSecurityTest. addFilters = false no depende de cómo Spring Boot arma la seguridad por dentro.
@WebMvcTest(controllers = ProductController.class)
@AutoConfigureMockMvc(addFilters = false)
// El filtro de rate limiting (capa web) igual se crea: necesita sus políticas y el formato JSON de errores.
@Import({RateLimitConfig.class, SecurityErrorResponder.class})
public class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc; // Tu "Navegador de Internet" integrado en Java

    @MockitoBean
    private ProductService productService; // Falsificamos el Servicio (ya lo probamos ayer)

    @MockitoBean
    private devMario.example.kioscoLaMadrina.security.jwt.JwtUtils jwtUtils;

    @MockitoBean
    private devMario.example.kioscoLaMadrina.security.services.UserDetailsServiceImpl userDetailsService;

    // PATRÓN PROFESIONAL: ObjectMapper convierte DTOs a JSON
    @Autowired
    private tools.jackson.databind.ObjectMapper objectMapper;

    @Test
    void testGetAllProducts_ReturnsListAndHttp200() throws Exception {
        // 1. ARRANGE
        ProductDTO fakeProduct = new ProductDTO(1L, "12345", "Coca-Cola",
                new BigDecimal("1500"), 10, 1L, "Bebidas", true, StockLevel.OK);
        when(productService.findAll()).thenReturn(Arrays.asList(fakeProduct));

        // 2 & 3. ACT & ASSERT
        // Ordenamos al navegador hacer una petición HTTP GET de verdad,
        // ¡y analizamos los paquetes de internet!
        mockMvc.perform(get("/api/products")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()) // Validamos que Java responda con un maravilloso HTTP 200 (OK)
                .andExpect(content().contentType(MediaType.APPLICATION_JSON)) // Validamos que el Header indique JSON y
                                                                              // no un HTML por error
                .andExpect(jsonPath("$[0].name").value("Coca-Cola")) // Comprobamos que el texto que se le manda a React
                                                                     // esté correcto
                .andExpect(jsonPath("$[0].price").value(1500))
                .andExpect(jsonPath("$[0].stockQuantity").value(10));
    }

    @Test
    void testCreateProduct_InvalidData_ReturnsBadRequest() throws Exception {
        // 1. ARRANGE
        // Creamos un DTO corrupto (Precio negativo, y stock numéricamente imposible)
        // Esto rompe las reglas: @Positive para precio y @Min(0) para stock.
        ProductDTO corruptProduct = new ProductDTO(
                null, 
                "77912345", 
                "Alfajor Roto", 
                new BigDecimal("-500"), // PRECIO INVIABLE (Genera Error)
                -5, // STOCK INVIABLE (Genera Error)
                1L, 
                "Golosinas",
                null, // active: solo lectura, el cliente no lo envía
                null  // stockLevel: también lo calcula el backend
        );

        // Convertimos el objeto Java a un String JSON usando nuestra herramienta ObjectMapper
        String jsonCorrupto = objectMapper.writeValueAsString(corruptProduct);

        // 2 & 3. ACT & ASSERT
        // Simulamos una petición POST hacia tu API enviando la basura JSON
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonCorrupto))
                
                // ASSERTION MAGISTRAL:
                // No revisamos el contenido interno de las variables.
                // Exigimos que el Escudo de Spring Boot (@Valid) haya interceptado el ataque ANTES de llegar al Servicio.
                // Si el escudo funcionó, tu método de Controller jamás se ejecutó y Spring respondió con HTTP 400 (Bad Request).
                .andExpect(status().isBadRequest());
    }

    @Test
    void createProduct_WithZeroPrice_Returns400WithAClearMessage() throws Exception {
        // La base exige price > 0: si el DTO aceptara $0, el usuario recibiría un 500 en vez de este mensaje.
        ProductDTO free = new ProductDTO(null, "779100", "Caramelo", BigDecimal.ZERO, 10, null, null, null, null);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(free)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("price: El precio debe ser mayor a 0"));
    }
}
