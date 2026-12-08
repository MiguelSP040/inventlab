package mx.edu.utez.inventlab.integration;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IntegrationSecurityTest {
    @Test
    void refusesEmptyOrIdenticalKeys() {
        IntegrationSecurity security = new IntegrationSecurity();
        assertThrows(IllegalArgumentException.class, () -> security.integrationFilterChain(null, "", "second"));
        assertThrows(IllegalArgumentException.class, () -> security.integrationFilterChain(null, "first", " "));
        assertThrows(IllegalArgumentException.class, () -> security.integrationFilterChain(null, "same", "same"));
    }
}
