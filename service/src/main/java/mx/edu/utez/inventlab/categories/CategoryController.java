package mx.edu.utez.inventlab.categories;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {
    private final CategoryService service;

    public CategoryController(CategoryService service) { this.service = service; }

    @GetMapping
    public List<View> list() { return service.list().stream().map(View::from).toList(); }

    @GetMapping("/{id}")
    public View get(@PathVariable Long id) { return View.from(service.get(id)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public View create(@Valid @RequestBody CreateRequest request) { return View.from(service.create(request)); }

    @PatchMapping("/{id}")
    public View update(@PathVariable Long id, @Valid @RequestBody UpdateRequest request) { return View.from(service.update(id, request)); }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable Long id) { service.deactivate(id); }

    public record CreateRequest(@NotBlank @Size(max = 100) String name) {}
    public record UpdateRequest(@Size(min = 1, max = 100) String name) {}
    public record View(Long id, String name, boolean active) {
        static View from(Category item) { return new View(item.getId(), item.getName(), item.isActive()); }
    }
}
