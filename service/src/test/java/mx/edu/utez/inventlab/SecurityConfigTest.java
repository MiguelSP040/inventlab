package mx.edu.utez.inventlab;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mx.edu.utez.inventlab.users.Role;
import mx.edu.utez.inventlab.users.User;
import mx.edu.utez.inventlab.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:inventlab;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "security.jwt.secret=test-only-secret-with-at-least-32-bytes",
        "security.jwt.issuer=inventlab-test", "security.jwt.audience=inventlab-test"
})
@AutoConfigureMockMvc
class SecurityConfigTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper json;
    @Autowired JwtEncoder encoder;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void setup() {
        users.deleteAll();
        users.save(new User("admin", passwords.encode("test-password-123"), Role.SUPER_ADMIN));
    }

    @Test
    void loginAndMeUseJwtAndDenyOtherRoutes() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"test-password-123\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user.role").value("SUPER_ADMIN"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist()).andReturn().getResponse().getContentAsString();
        JsonNode response = json.readTree(body);
        String token = response.get("accessToken").asText();
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("admin"));
        mvc.perform(get("/api/v1/equipment").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        users.deleteAll();
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsMissingInvalidAndIncorrectCredentials() throws Exception {
        mvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer invalid")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"wrong\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"\",\"password\":\"wrong\"}")).andExpect(status().isBadRequest());
    }
    @Test
    void rejectsExpiredAndWrongAudienceTokens() throws Exception {
        String id = users.findByUsername("admin").orElseThrow().getId().toString();
        Instant now = Instant.now();
        JwtClaimsSet expired = JwtClaimsSet.builder().subject(id).issuer("inventlab-test")
                .audience(List.of("inventlab-test")).issuedAt(now.minusSeconds(300)).expiresAt(now.minusSeconds(120)).build();
        JwtClaimsSet wrongAudience = JwtClaimsSet.builder().subject(id).issuer("inventlab-test")
                .audience(List.of("other")).issuedAt(now).expiresAt(now.plusSeconds(300)).build();
        for (JwtClaimsSet claims : List.of(expired, wrongAudience)) {
            String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
            mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void almacenistaRoleAndDeactivationAreEnforced() throws Exception {
        users.save(new User("operador", passwords.encode("test-password-123"), Role.ALMACENISTA));
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"operador\",\"password\":\"test-password-123\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user.role").value("ALMACENISTA"))
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(body).get("accessToken").asText();
        jdbc.update("UPDATE users SET active = false WHERE username = ?", "operador");
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"operador\",\"password\":\"test-password-123\"}"))
                .andExpect(status().isUnauthorized());
    }

}
