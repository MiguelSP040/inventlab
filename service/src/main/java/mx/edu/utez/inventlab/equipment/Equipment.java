package mx.edu.utez.inventlab.equipment;

import jakarta.persistence.*;
import java.time.Instant;
import mx.edu.utez.inventlab.categories.Category;
import mx.edu.utez.inventlab.laboratories.Laboratory;

@Entity
@Table(name = "equipment")
public class Equipment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 100, updatable = false)
    private String code;
    @Column(nullable = false, length = 150)
    private String name;
    @Column(length = 2000)
    private String description;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "laboratory_id", nullable = false)
    private Laboratory laboratory;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EquipmentStatus status;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Equipment() {}

    public Equipment(String code, String name, String description, Category category, Laboratory laboratory) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.category = category;
        this.laboratory = laboratory;
        this.status = EquipmentStatus.AVAILABLE;
    }

    @PrePersist
    void onCreate() { createdAt = Instant.now(); updatedAt = createdAt; }
    @PreUpdate
    void onUpdate() { updatedAt = Instant.now(); }
    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Category getCategory() { return category; }
    public Laboratory getLaboratory() { return laboratory; }
    public EquipmentStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setName(String name) { this.name = name; }
    public void setDescription(String description) { this.description = description; }
    public void setCategory(Category category) { this.category = category; }
    public void setLaboratory(Laboratory laboratory) { this.laboratory = laboratory; }
    public void retire() { this.status = EquipmentStatus.RETIRED; }
}
