package dev.galosft.auth.dominio;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Los PUERTOS del dominio: lo que el negocio necesita del mundo exterior, dicho como interfaces.
 *
 * <p>El dominio dice "necesito buscar un cliente", pero NO cómo (SQL, un fichero, otra API...).
 * Eso lo deciden los ADAPTADORES de la capa de infraestructura, que implementan estas interfaces.
 * Así el negocio no cambia si cambia la base de datos, y en las pruebas unitarias se puede
 * sustituir cada puerto por una versión falsa en memoria (clase 11, arquitectura hexagonal).
 */
public final class Puertos {

    private Puertos() {
        // Solo agrupa interfaces; no se instancia.
    }

    /** Buscar aplicativos cliente. */
    public interface ClientesRepositorio {
        Optional<Cliente> buscar(String clientId);
    }

    /** Buscar usuarios. */
    public interface UsuariosRepositorio {
        Optional<Usuario> buscar(String nombre);
    }

    /** El catálogo de scopes: a qué servicio pertenece cada uno. */
    public interface ScopesRepositorio {
        /**
         * Devuelve, para cada scope pedido QUE EXISTA, su servicio. Los que no existen no aparecen:
         * así quien llama puede detectar scopes inventados.
         */
        Map<String, String> serviciosDe(Set<String> scopes);
    }

    /** Comprobar un secreto o contraseña contra su hash (bcrypt). */
    public interface VerificadorDeHash {
        boolean coincide(String textoEnClaro, String hash);
    }

    /** Firmar el token (JWT RS256) con la llave privada. */
    public interface FirmadorDeTokens {
        String firmar(DatosDelToken datos);
    }
}
