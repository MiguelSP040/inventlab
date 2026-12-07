package mx.edu.utez.inventlab.laboratories;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LaboratoryService {
    private final LaboratoryRepository repository;

    public LaboratoryService(LaboratoryRepository repository) { this.repository = repository; }

    @Transactional(readOnly = true)
    public List<Laboratory> list() { return repository.findAll(); }

    @Transactional(readOnly = true)
    public Laboratory get(Long id) { return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)); }

    @Transactional
    public Laboratory create(LaboratoryController.CreateRequest request) {
        return repository.saveAndFlush(new Laboratory(nonBlank(request.name()), request.location().strip()));
    }

    @Transactional
    public Laboratory update(Long id, LaboratoryController.UpdateRequest request) {
        Laboratory item = get(id);
        if (request.name() != null) item.setName(nonBlank(request.name()));
        if (request.location() != null) item.setLocation(nonBlank(request.location()));
        return repository.saveAndFlush(item);
    }

    @Transactional
    public void deactivate(Long id) { get(id).deactivate(); }

    private String nonBlank(String value) {
        if (value.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return value.strip();
    }
}
