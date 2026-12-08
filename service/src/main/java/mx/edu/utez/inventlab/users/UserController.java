package mx.edu.utez.inventlab.users;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {
    private final UserService service;
    public UserController(UserService service) { this.service = service; }

    @GetMapping
    public List<View> list() { return service.list(); }
    @GetMapping("/{id}")
    public View get(@PathVariable Long id) { return service.get(id); }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public View create(@Valid @RequestBody CreateRequest request) { return service.create(request); }
    @PatchMapping("/{id}")
    public View update(@PathVariable Long id, @Valid @RequestBody UpdateRequest request) { return service.update(id, request); }
    @PatchMapping("/{id}/status")
    public View status(@PathVariable Long id, @Valid @RequestBody StatusRequest request) { return service.setStatus(id, request.active()); }

    public record CreateRequest(@NotBlank @Size(max = 100) String username, @NotBlank @Size(min = 10, max = 72) String password, @NotNull Role role) {}
    public record UpdateRequest(@Size(min = 1, max = 100) String username, @Size(min = 10, max = 72) String password, Role role) {}
    public record StatusRequest(@NotNull Boolean active) {}
    public record View(Long id, String username, Role role, boolean active) {
        static View from(User user) { return new View(user.getId(), user.getUsername(), user.getRole(), user.isActive()); }
    }
}
