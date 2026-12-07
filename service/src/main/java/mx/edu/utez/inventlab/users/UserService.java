package mx.edu.utez.inventlab.users;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    public UserService(UserRepository users, PasswordEncoder passwords) { this.users = users; this.passwords = passwords; }

    @Transactional(readOnly = true)
    public List<UserController.View> list() { return users.findAll().stream().map(UserController.View::from).toList(); }
    @Transactional(readOnly = true)
    public UserController.View get(Long id) { return UserController.View.from(find(id)); }
    @Transactional
    public UserController.View create(UserController.CreateRequest request) {
        return UserController.View.from(users.saveAndFlush(new User(username(request.username()), password(request.password()), request.role())));
    }
    @Transactional
    public UserController.View update(Long id, UserController.UpdateRequest request) {
        List<User> admins = users.findByRoleAndActiveTrue(Role.SUPER_ADMIN);
        User user = find(id);
        if (user.isActive() && user.getRole() == Role.SUPER_ADMIN && request.role() != null
                && request.role() != Role.SUPER_ADMIN && admins.size() == 1) throw new ResponseStatusException(HttpStatus.CONFLICT);
        if (request.username() != null) user.setUsername(username(request.username()));
        if (request.password() != null) user.setPasswordHash(password(request.password()));
        if (request.role() != null) user.setRole(request.role());
        return UserController.View.from(users.saveAndFlush(user));
    }
    @Transactional
    public UserController.View setStatus(Long id, boolean active) {
        List<User> admins = users.findByRoleAndActiveTrue(Role.SUPER_ADMIN);
        User user = find(id);
        if (!active && user.isActive() && user.getRole() == Role.SUPER_ADMIN && admins.size() == 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        user.setActive(active);
        return UserController.View.from(users.saveAndFlush(user));
    }
    private User find(Long id) { return users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)); }
    private String username(String value) {
        if (value.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return value.strip();
    }
    private String password(String value) {
        if (value.isBlank() || value.getBytes(StandardCharsets.UTF_8).length > 72) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return passwords.encode(value);
    }
}
