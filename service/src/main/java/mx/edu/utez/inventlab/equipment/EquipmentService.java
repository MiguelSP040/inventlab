package mx.edu.utez.inventlab.equipment;

import java.util.List;
import mx.edu.utez.inventlab.categories.Category;
import mx.edu.utez.inventlab.categories.CategoryRepository;
import mx.edu.utez.inventlab.laboratories.Laboratory;
import mx.edu.utez.inventlab.laboratories.LaboratoryRepository;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EquipmentService {
    private final EquipmentRepository equipment;
    private final CategoryRepository categories;
    private final LaboratoryRepository laboratories;

    public EquipmentService(EquipmentRepository equipment, CategoryRepository categories, LaboratoryRepository laboratories) {
        this.equipment = equipment;
        this.categories = categories;
        this.laboratories = laboratories;
    }

    @Transactional(readOnly = true)
    public List<EquipmentController.View> list(String search, Long categoryId, Long laboratoryId, EquipmentStatus status) {
        Specification<Equipment> spec = (root, query, cb) -> cb.conjunction();
        if (search != null && !search.isBlank()) {
            String pattern = "%" + search.strip().toLowerCase(java.util.Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.or(cb.like(cb.lower(root.get("name")), pattern), cb.like(cb.lower(root.get("code")), pattern)));
        }
        if (categoryId != null) spec = spec.and((root, query, cb) -> cb.equal(root.get("category").get("id"), categoryId));
        if (laboratoryId != null) spec = spec.and((root, query, cb) -> cb.equal(root.get("laboratory").get("id"), laboratoryId));
        if (status != null) spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        return equipment.findAll(spec).stream().map(EquipmentController.View::from).toList();
    }

    @Transactional(readOnly = true)
    public EquipmentController.View get(Long id) { return EquipmentController.View.from(find(id)); }

    @Transactional
    public EquipmentController.View create(EquipmentController.CreateRequest request) {
        Equipment item = new Equipment(nonBlank(request.code()), nonBlank(request.name()), request.description(),
                category(request.categoryId()), laboratory(request.laboratoryId()));
        return EquipmentController.View.from(equipment.saveAndFlush(item));
    }

    @Transactional
    public EquipmentController.View update(Long id, EquipmentController.UpdateRequest request) {
        Equipment item = find(id);
        if (request.name() != null) item.setName(nonBlank(request.name()));
        if (request.description() != null) item.setDescription(request.description());
        if (request.categoryId() != null) item.setCategory(category(request.categoryId()));
        return EquipmentController.View.from(equipment.saveAndFlush(item));
    }

    @Transactional
    public EquipmentController.View transfer(Long id, Long laboratoryId) {
        Equipment item = find(id);
        if (item.getStatus() == EquipmentStatus.RETIRED) throw new ResponseStatusException(HttpStatus.CONFLICT);
        item.setLaboratory(laboratory(laboratoryId));
        return EquipmentController.View.from(equipment.saveAndFlush(item));
    }

    @Transactional
    public void retire(Long id) {
        Equipment item = find(id);
        if (item.getStatus() == EquipmentStatus.LOANED || item.getStatus() == EquipmentStatus.MAINTENANCE)
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        item.retire();
    }

    private Equipment find(Long id) {
        return equipment.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    private Category category(Long id) {
        return categories.findById(id).filter(Category::isActive).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
    }
    private Laboratory laboratory(Long id) {
        return laboratories.findById(id).filter(Laboratory::isActive).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
    }
    private String nonBlank(String value) {
        if (value.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return value.strip();
    }
}
