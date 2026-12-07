package mx.edu.utez.inventlab.laboratories;

import jakarta.persistence.*;

@Entity
@Table(name = "laboratories")
public class Laboratory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 100)
    private String name;
    @Column(nullable = false, length = 200)
    private String location;
    @Column(nullable = false)
    private boolean active;

    protected Laboratory() {}

    public Laboratory(String name, String location) {
        this.name = name;
        this.location = location;
        this.active = true;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getLocation() { return location; }
    public boolean isActive() { return active; }
    public void setName(String name) { this.name = name; }
    public void setLocation(String location) { this.location = location; }
    public void deactivate() { this.active = false; }
}
