package dev.galosft.auth.infraestructura.persistencia;

import dev.galosft.auth.dominio.Cliente;
import dev.galosft.auth.dominio.Puertos.ClientesRepositorio;
import dev.galosft.auth.dominio.Puertos.ScopesRepositorio;
import dev.galosft.auth.dominio.Puertos.UsuariosRepositorio;
import dev.galosft.auth.dominio.Usuario;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * ADAPTADORES de persistencia: implementan los puertos del dominio con Panache y PostgreSQL.
 *
 * <p>Cada uno traduce de ENTIDAD (tabla) a objeto del DOMINIO (record). El dominio nunca ve una
 * entidad: si mañana cambiamos de base de datos, solo cambia este archivo (clase 11).
 *
 * <p>{@code @Transactional}: cada búsqueda va dentro de una transacción de base de datos. Para leer
 * no sería imprescindible, pero así la colección de scopes se carga dentro de la misma conexión.
 */
public final class RepositoriosPanache {

    private RepositoriosPanache() {
    }

    /** Puerto {@link ClientesRepositorio} con Panache. */
    @ApplicationScoped
    public static class ClientesPanache implements ClientesRepositorio {
        @Override
        @Transactional
        public Optional<Cliente> buscar(String clientId) {
            return ClienteEntidad.<ClienteEntidad>findByIdOptional(clientId)
                    .map(e -> new Cliente(
                            e.clientId,
                            e.secretoHash,
                            e.activo,
                            separarPorComas(e.grantsPermitidos),
                            Set.copyOf(e.scopesPermitidos)));
        }

        private static Set<String> separarPorComas(String texto) {
            return Arrays.stream(texto.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toUnmodifiableSet());
        }
    }

    /** Puerto {@link UsuariosRepositorio} con Panache. */
    @ApplicationScoped
    public static class UsuariosPanache implements UsuariosRepositorio {
        @Override
        @Transactional
        public Optional<Usuario> buscar(String nombre) {
            return UsuarioEntidad.<UsuarioEntidad>findByIdOptional(nombre)
                    .map(e -> new Usuario(e.nombre, e.contrasenaHash, e.activo));
        }
    }

    /** Puerto {@link ScopesRepositorio} con Panache. */
    @ApplicationScoped
    public static class ScopesPanache implements ScopesRepositorio {
        @Override
        @Transactional
        public Map<String, String> serviciosDe(Set<String> scopes) {
            // Una sola consulta: SELECT ... FROM scope WHERE nombre IN (...). Panache escribe el SQL.
            List<ScopeEntidad> encontrados = ScopeEntidad.list("nombre in ?1", scopes);
            return encontrados.stream().collect(Collectors.toMap(s -> s.nombre, s -> s.servicio));
        }
    }
}
