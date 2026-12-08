package mx.edu.utez.inventlab.categories;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CategoryService {
    private final CategoryRepository repository;

    public CategoryService(CategoryRepository repository) { this.repository = repository; }

    @Transactional(readOnly = true)
    public List<Category> list() { return repository.findAll(); }

    @Transactional(readOnly = true)
    public Category get(Long id) { return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)); }

    @Transactional
    public Category create(CategoryController.CreateRequest request) {
        return repository.saveAndFlush(new Category(nonBlank(request.name())));
    }

    @Transactional
    public Category update(Long id, CategoryController.UpdateRequest request) {
        Category item = get(id);
        if (request.name() != null) item.setName(nonBlank(request.name()));
        return repository.saveAndFlush(item);
    }

    @Transactional
    public void deactivate(Long id) { get(id).deactivate(); }

    private String nonBlank(String value) {
        if (value.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return value.strip();
    }
}
