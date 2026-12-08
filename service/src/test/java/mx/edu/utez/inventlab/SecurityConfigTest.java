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
        "security.jwt.issuer=inventlab-test", "security.jwt.audience=inventlab-test",
        "security.integration.prestalab-key=test-prestalab-key", "security.integration.soportelab-key=test-soportelab-key"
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
        mvc.perform(get("/api/v1/unimplemented").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        users.deleteAll();
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @Test
    void healthEndpointExposesOnlyStatus() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP")).andExpect(jsonPath("$.components").doesNotExist());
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

    @Test
    void catalogsEnforceRolesValidationUniquenessAndLogicalDeletion() throws Exception {
        users.save(new User("almacen", passwords.encode("test-password-123"), Role.ALMACENISTA));
        String admin = loginToken("admin");
        String storekeeper = loginToken("almacen");
        mvc.perform(get("/api/v1/categories")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/categories").header("Authorization", "Bearer " + storekeeper)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Computo\"}"))
                .andExpect(status().isForbidden());
        String category = mvc.perform(post("/api/v1/categories").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Computo\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long categoryId = json.readTree(category).get("id").asLong();
        mvc.perform(post("/api/v1/categories").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Computo\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/categories").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/categories/" + categoryId).header("Authorization", "Bearer " + storekeeper))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true));
        mvc.perform(patch("/api/v1/categories/" + categoryId).header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Electronica\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Electronica"));
        mvc.perform(delete("/api/v1/categories/" + categoryId).header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/categories/" + categoryId).header("Authorization", "Bearer " + storekeeper))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        String laboratory = mvc.perform(post("/api/v1/laboratories").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Lab A\",\"location\":\"Edificio A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long laboratoryId = json.readTree(laboratory).get("id").asLong();
        mvc.perform(patch("/api/v1/laboratories/" + laboratoryId).header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"location\":\"Edificio B\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.location").value("Edificio B"));
        mvc.perform(delete("/api/v1/laboratories/" + laboratoryId).header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/laboratories/" + laboratoryId).header("Authorization", "Bearer " + storekeeper))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/v1/laboratories/999999").header("Authorization", "Bearer " + admin))
                .andExpect(status().isNotFound());
    }

    private String loginToken(String username) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("username", username, "password", "test-password-123"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("accessToken").asText();
    }

    @Test
    void equipmentValidatesCatalogsRolesAndRetirement() throws Exception {
        users.save(new User("transfer", passwords.encode("test-password-123"), Role.ALMACENISTA));
        String admin = loginToken("admin");
        String operator = loginToken("transfer");
        String category = mvc.perform(post("/api/v1/categories").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Herramientas\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String lab1 = mvc.perform(post("/api/v1/laboratories").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Lab X\",\"location\":\"X\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String lab2 = mvc.perform(post("/api/v1/laboratories").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Lab Y\",\"location\":\"Y\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long categoryId = json.readTree(category).get("id").asLong();
        long firstLab = json.readTree(lab1).get("id").asLong();
        long secondLab = json.readTree(lab2).get("id").asLong();
        String request = json.writeValueAsString(java.util.Map.of("code", "EQ-123", "name", "Multimetro", "categoryId", categoryId, "laboratoryId", firstLab));
        mvc.perform(post("/api/v1/equipment").header("Authorization", "Bearer " + operator)
                .contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isForbidden());
        String created = mvc.perform(post("/api/v1/equipment").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AVAILABLE")).andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).get("id").asLong();
        mvc.perform(post("/api/v1/equipment").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isConflict());
        mvc.perform(post("/api/v1/equipment").header("Authorization", "Bearer " + admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"EQ-999\",\"name\":\"X\",\"categoryId\":999999,\"laboratoryId\":" + firstLab + "}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/equipment").param("search", "EQ-123").param("laboratoryId", Long.toString(firstLab))
                .header("Authorization", "Bearer " + operator)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(patch("/api/v1/equipment/" + id).header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"CHANGED\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/v1/equipment/" + id + "/location").header("Authorization", "Bearer " + operator)
                .contentType(MediaType.APPLICATION_JSON).content("{\"laboratoryId\":" + secondLab + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.laboratoryId").value(secondLab));
        jdbc.update("UPDATE equipment SET status = 'LOANED' WHERE id = ?", id);
        mvc.perform(delete("/api/v1/equipment/" + id).header("Authorization", "Bearer " + admin))
                .andExpect(status().isConflict());
        jdbc.update("UPDATE equipment SET status = 'AVAILABLE' WHERE id = ?", id);
        mvc.perform(delete("/api/v1/equipment/" + id).header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/equipment/" + id).header("Authorization", "Bearer " + operator))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RETIRED"));
        mvc.perform(patch("/api/v1/equipment/" + id + "/location").header("Authorization", "Bearer " + operator)
                .contentType(MediaType.APPLICATION_JSON).content("{\"laboratoryId\":" + firstLab + "}"))
                .andExpect(status().isConflict());
    }

    @Test
    void userManagementEnforcesRolesAndProtectsLastAdministrator() throws Exception {
        users.save(new User("storekeeper", passwords.encode("test-password-123"), Role.ALMACENISTA));
        String admin = loginToken("admin");
        String operator = loginToken("storekeeper");
        mvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + operator)).andExpect(status().isForbidden());
        long adminId = users.findByUsername("admin").orElseThrow().getId();
        mvc.perform(patch("/api/v1/users/" + adminId + "/status").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}")).andExpect(status().isConflict());
        mvc.perform(patch("/api/v1/users/" + adminId).header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ALMACENISTA\"}")).andExpect(status().isConflict());
        String created = mvc.perform(post("/api/v1/users").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"newadmin\",\"password\":\"another-password\",\"role\":\"SUPER_ADMIN\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).get("id").asLong();
        mvc.perform(post("/api/v1/users").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"newadmin\",\"password\":\"another-password\",\"role\":\"SUPER_ADMIN\"}"))
                .andExpect(status().isConflict());
        mvc.perform(patch("/api/v1/users/" + id + "/status").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(patch("/api/v1/users/" + adminId + "/status").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}")).andExpect(status().isConflict());
    }

    @Test
    void integrationKeysExposeOnlyContractedReadEndpoints() throws Exception {
        String admin = loginToken("admin");
        String category = mvc.perform(post("/api/v1/categories").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Integration category\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String laboratory = mvc.perform(post("/api/v1/laboratories").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Integration lab\",\"location\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long categoryId = json.readTree(category).get("id").asLong();
        long labId = json.readTree(laboratory).get("id").asLong();
        String payload = json.writeValueAsString(java.util.Map.of("code", "INT-42", "name", "Device", "categoryId", categoryId, "laboratoryId", labId));
        String created = mvc.perform(post("/api/v1/equipment").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).get("id").asLong();
        String path = "/api/v1/integrations/equipment";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("X-Integration-Key", "wrong")).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", "Bearer " + admin)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/equipment").header("X-Integration-Key", "test-prestalab-key"))
                .andExpect(status().isUnauthorized());
        for (String key : List.of("test-prestalab-key", "test-soportelab-key")) {
            String response = mvc.perform(get(path + "/" + id).header("X-Integration-Key", key))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value("INT-42"))
                    .andExpect(jsonPath("$.category").value("Integration category"))
                    .andExpect(jsonPath("$.laboratory").value("Integration lab"))
                    .andExpect(jsonPath("$.status").value("AVAILABLE"))
                    .andReturn().getResponse().getContentAsString();
            org.junit.jupiter.api.Assertions.assertEquals(6, json.readTree(response).size());
            mvc.perform(get(path).param("status", "AVAILABLE").header("X-Integration-Key", key)).andExpect(status().isOk());
            mvc.perform(get(path + "/999999").header("X-Integration-Key", key)).andExpect(status().isNotFound());
            mvc.perform(get(path).param("status", "UNKNOWN").header("X-Integration-Key", key)).andExpect(status().isBadRequest());
            mvc.perform(post(path).header("X-Integration-Key", key)).andExpect(status().isForbidden());
        }
        jdbc.update("UPDATE equipment SET status = 'MAINTENANCE' WHERE id = ?", id);
        String filtered = mvc.perform(get(path).param("status", "AVAILABLE").header("X-Integration-Key", "test-prestalab-key"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        for (JsonNode item : json.readTree(filtered)) {
            org.junit.jupiter.api.Assertions.assertNotEquals(id, item.get("id").asLong());
        }
        String maintenance = mvc.perform(get(path).param("status", "MAINTENANCE").header("X-Integration-Key", "test-prestalab-key"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(java.util.stream.StreamSupport.stream(json.readTree(maintenance).spliterator(), false)
                .anyMatch(item -> item.get("id").asLong() == id));
    }

}
