package mx.edu.utez.inventlab.integration;

import java.util.List;
import mx.edu.utez.inventlab.equipment.Equipment;
import mx.edu.utez.inventlab.equipment.EquipmentStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/integrations/equipment")
public class IntegrationEquipmentController {
    private final IntegrationEquipmentService service;
    public IntegrationEquipmentController(IntegrationEquipmentService service) { this.service = service; }

    @GetMapping
    public List<EquipmentView> list(@RequestParam(required = false) EquipmentStatus status) { return service.list(status); }

    @GetMapping("/{id}")
    public EquipmentView get(@PathVariable Long id) { return service.get(id); }

    public record EquipmentView(Long id, String code, String name, String category, String laboratory, EquipmentStatus status) {
        static EquipmentView from(Equipment item) {
            return new EquipmentView(item.getId(), item.getCode(), item.getName(), item.getCategory().getName(),
                    item.getLaboratory().getName(), item.getStatus());
        }
    }
}
