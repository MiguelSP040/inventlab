package mx.edu.utez.inventlab;

import mx.edu.utez.inventlab.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@Import(SecurityConfig.class)
class SecurityConfigTest {
    @Autowired
    private MockMvc mvc;

    @Test
    void deniesRequestsBeforeAuthenticationIsImplemented() throws Exception {
        mvc.perform(get("/api/v1/equipment")).andExpect(status().isForbidden());
    }
}
