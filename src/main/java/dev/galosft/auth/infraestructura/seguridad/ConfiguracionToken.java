package dev.galosft.auth.infraestructura.seguridad;

import io.smallrye.config.ConfigMapping;

import java.time.Duration;
import java.util.Optional;

/**
 * Las propiedades {@code galos.token.*} de application.properties, como una interfaz tipada.
 *
 * <p>{@code @ConfigMapping}: Quarkus rellena esta interfaz al arrancar. Si falta una propiedad
 * obligatoria o tiene mal formato (por ejemplo una duración ilegible), el servicio NO arranca,
 * y lo dice claramente. Es mejor fallar al arrancar que a mitad de una petición (clase 05).
 *
 * <p>Como cualquier propiedad, se puede cambiar con una variable de entorno:
 * {@code galos.token.duracion} -> {@code GALOS_TOKEN_DURACION}.
 */
@ConfigMapping(prefix = "galos.token")
public interface ConfiguracionToken {

    /** Claim {@code iss}: quién emite el token. */
    String emisor();

    /** Cuánto vale cada token, por ejemplo PT15M (15 minutos). */
    Duration duracion();

    /**
     * Ruta al archivo PEM de la llave PRIVADA. Vacío en dev y en pruebas (se genera una temporal);
     * obligatorio en producción (clase 12).
     */
    Optional<String> llavePrivada();
}
