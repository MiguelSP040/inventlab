package mx.edu.utez.inventlab.equipment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/equipment")
public class EquipmentController {
    private final EquipmentService service;
    public EquipmentController(EquipmentService service) { this.service = service; }

    @GetMapping
    public List<View> list(@RequestParam(required = false) String search, @RequestParam(required = false) Long categoryId,
                           @RequestParam(required = false) Long laboratoryId, @RequestParam(required = false) EquipmentStatus status) {
        return service.list(search, categoryId, laboratoryId, status);
    }
    @GetMapping("/{id}")
    public View get(@PathVariable Long id) { return service.get(id); }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public View create(@Valid @RequestBody CreateRequest request) { return service.create(request); }
    @PatchMapping("/{id}")
    public View update(@PathVariable Long id, @Valid @RequestBody UpdateRequest request) { return service.update(id, request); }
    @PatchMapping("/{id}/location")
    public View transfer(@PathVariable Long id, @Valid @RequestBody TransferRequest request) { return service.transfer(id, request.laboratoryId()); }
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retire(@PathVariable Long id) { service.retire(id); }

    public record CreateRequest(@NotBlank @Size(max = 100) String code, @NotBlank @Size(max = 150) String name,
                                @Size(max = 2000) String description, @NotNull @Positive Long categoryId, @NotNull @Positive Long laboratoryId) {}
    public record UpdateRequest(@Size(min = 1, max = 150) String name, @Size(max = 2000) String description, @Positive Long categoryId) {}
    public record TransferRequest(@NotNull @Positive Long laboratoryId) {}
    public record View(Long id, String code, String name, String description, Long categoryId, Long laboratoryId,
                       EquipmentStatus status, Instant createdAt, Instant updatedAt) {
        static View from(Equipment item) {
            return new View(item.getId(), item.getCode(), item.getName(), item.getDescription(), item.getCategory().getId(),
                    item.getLaboratory().getId(), item.getStatus(), item.getCreatedAt(), item.getUpdatedAt());
        }
    }
}
