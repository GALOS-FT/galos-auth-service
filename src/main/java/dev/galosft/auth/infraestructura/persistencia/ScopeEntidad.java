package dev.galosft.auth.infraestructura.persistencia;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** La tabla {@code scope}: cada permiso y el servicio al que pertenece (clase 10). */
@Entity
@Table(name = "scope")
public class ScopeEntidad extends PanacheEntityBase {

    @Id
    public String nombre;

    /** El servicio dueño de este scope: es lo que acaba en el claim {@code aud} del token. */
    @Column(nullable = false)
    public String servicio;

    @Column(nullable = false)
    public String descripcion;
}
