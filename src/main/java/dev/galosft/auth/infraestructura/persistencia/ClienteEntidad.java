package dev.galosft.auth.infraestructura.persistencia;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.util.Set;

/**
 * La tabla {@code cliente} vista desde Java (una ENTIDAD de JPA/Hibernate, clase 10).
 *
 * <p>Vive en infraestructura, no en el dominio: sabe de tablas y columnas. El adaptador
 * {@code RepositoriosPanache.ClientesPanache} la convierte en el {@code Cliente} del dominio.
 *
 * <p>Los campos son públicos a propósito: es el estilo de Panache, que genera por debajo los
 * getters y setters que necesita Hibernate.
 */
@Entity
@Table(name = "cliente")
public class ClienteEntidad extends PanacheEntityBase {

    @Id
    @Column(name = "client_id")
    public String clientId;

    @Column(name = "secreto_hash", nullable = false)
    public String secretoHash;

    @Column(nullable = false)
    public boolean activo;

    /** "client_credentials,password": se separa por comas al pasarlo al dominio. */
    @Column(name = "grants_permitidos", nullable = false)
    public String grantsPermitidos;

    /**
     * La tabla {@code cliente_scope}: una fila por cada scope que el cliente puede pedir.
     * EAGER = se carga junto con el cliente (siempre la necesitamos y son pocas filas).
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "cliente_scope", joinColumns = @JoinColumn(name = "client_id"))
    @Column(name = "scope")
    public Set<String> scopesPermitidos;
}
