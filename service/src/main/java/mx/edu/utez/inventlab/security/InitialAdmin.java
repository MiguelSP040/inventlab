package mx.edu.utez.inventlab.security;

import mx.edu.utez.inventlab.users.Role;
import mx.edu.utez.inventlab.users.User;
import mx.edu.utez.inventlab.users.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class InitialAdmin implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String username;
    private final String password;

    public InitialAdmin(UserRepository users, PasswordEncoder passwords,
                        @Value("${security.bootstrap.username:}") String username,
                        @Value("${security.bootstrap.password:}") String password) {
        this.users = users;
        this.passwords = passwords;
        this.username = username;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (username.isEmpty() && password.isEmpty()) return;
        if (username.isBlank() || username.length() > 100 || password.length() < 12 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Invalid initial administrator configuration");
        }
        if (users.count() == 0) users.save(new User(username, passwords.encode(password), Role.SUPER_ADMIN));
    }
}
