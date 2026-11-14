package jairo.investviewapi.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jairo.investviewapi.entity.Role;
import jairo.investviewapi.entity.User;
import jairo.investviewapi.repository.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ErrorResponseContractTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    void shouldReturnErrorResponseForUnauthenticatedRequest() throws Exception {
        mockMvc.perform(get("/graph").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Autenticação necessária: token ausente ou inválido"))
                .andExpect(jsonPath("$.path").value("/graph"))
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void shouldReturnErrorResponseWhenAccessIsDenied() throws Exception {
        User owner = newUser("Owner", Role.USER);
        User other = newUser("Other", Role.USER);

        mockMvc.perform(get("/users/{id}/portfolio", other.getId()).with(jwtFor(owner)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").value("/users/" + other.getId() + "/portfolio"))
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void shouldReturnErrorResponseForValidationErrors() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Erro de validação"))
                .andExpect(jsonPath("$.errors.length()").value(2));
    }

    @Test
    void shouldReturnErrorResponseForNotFound() throws Exception {
        User requester = newUser("Requester", Role.USER);
        String symbol = "NAOEXISTE" + UUID.randomUUID().toString().substring(0, 8);

        mockMvc.perform(get("/graph/assets/{symbol}/neighbors", symbol).with(jwtFor(requester)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value("/graph/assets/" + symbol + "/neighbors"))
                .andExpect(jsonPath("$.errors").isArray());
    }

    private User newUser(String name, Role role) {
        return userRepository.save(User.builder()
                .name(name)
                .email(name.toLowerCase() + "-" + UUID.randomUUID() + "@example.com")
                .role(role)
                .build());
    }

    private static JwtRequestPostProcessor jwtFor(User user) {
        return jwt().jwt(jwt -> jwt
                .subject("error-" + user.getId())
                .claim("email", user.getEmail())
                .claim("email_verified", true)
                .claim("name", user.getName()));
    }
}
