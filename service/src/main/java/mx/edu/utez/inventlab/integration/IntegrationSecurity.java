package mx.edu.utez.inventlab.integration;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
public class IntegrationSecurity {
    @Bean
    @Order(1)
    SecurityFilterChain integrationFilterChain(HttpSecurity http,
            @Value("${security.integration.prestalab-key}") String prestalab,
            @Value("${security.integration.soportelab-key}") String soportelab) throws Exception {
        if (prestalab.isBlank() || soportelab.isBlank() || prestalab.equals(soportelab)) {
            throw new IllegalArgumentException("Integration keys must be present and distinct");
        }
        return http.securityMatcher("/api/v1/integrations/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests.requestMatchers(HttpMethod.GET, "/api/v1/integrations/equipment", "/api/v1/integrations/equipment/*").authenticated().anyRequest().denyAll())
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) -> {
                    response.setStatus(401);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"code\":\"UNAUTHORIZED\",\"message\":\"Autenticación requerida\"}");
                }))
                .addFilterBefore(new KeyFilter(prestalab, soportelab), AnonymousAuthenticationFilter.class)
                .build();
    }

    private static byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static class KeyFilter extends OncePerRequestFilter {
        private final byte[] prestalab;
        private final byte[] soportelab;
        KeyFilter(String prestalab, String soportelab) {
            this.prestalab = digest(prestalab);
            this.soportelab = digest(soportelab);
        }
        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            String supplied = request.getHeader("X-Integration-Key");
            byte[] candidate = digest(supplied == null ? "" : supplied);
            boolean pre = MessageDigest.isEqual(prestalab, candidate);
            boolean sop = MessageDigest.isEqual(soportelab, candidate);
            if (pre || sop) {
                String consumer = pre ? "PRESTALAB" : "SOPORTELAB";
                SecurityContextHolder.getContext().setAuthentication(
                        new UsernamePasswordAuthenticationToken(consumer, null, List.of(new SimpleGrantedAuthority("ROLE_" + consumer))));
            }
            chain.doFilter(request, response);
        }
    }
}
