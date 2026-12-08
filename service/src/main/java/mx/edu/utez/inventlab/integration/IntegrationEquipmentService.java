package mx.edu.utez.inventlab.integration;

import java.util.List;
import mx.edu.utez.inventlab.equipment.EquipmentRepository;
import mx.edu.utez.inventlab.equipment.EquipmentStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IntegrationEquipmentService {
    private final EquipmentRepository equipment;
    public IntegrationEquipmentService(EquipmentRepository equipment) { this.equipment = equipment; }

    @Transactional(readOnly = true)
    public List<IntegrationEquipmentController.EquipmentView> list(EquipmentStatus status) {
        return equipment.findAll((root, query, cb) -> status == null ? cb.conjunction() : cb.equal(root.get("status"), status))
                .stream().map(IntegrationEquipmentController.EquipmentView::from).toList();
    }

    @Transactional(readOnly = true)
    public IntegrationEquipmentController.EquipmentView get(Long id) {
        return IntegrationEquipmentController.EquipmentView.from(equipment.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }
}
