package dev.galosft.auth.infraestructura.persistencia;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** La tabla {@code usuario} vista desde Java (clase 10). */
@Entity
@Table(name = "usuario")
public class UsuarioEntidad extends PanacheEntityBase {

    @Id
    public String nombre;

    @Column(name = "contrasena_hash", nullable = false)
    public String contrasenaHash;

    @Column(nullable = false)
    public boolean activo;
}
