package dev.galosft.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.galosft.auth.dominio.ErrorOAuth;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

/**
 * Convierte un {@link ErrorOAuth} en la respuesta HTTP que pide la norma (RFC 6749, apartado 5.2):
 * el estado (400 o 401) y {@code {"error": "invalid_scope", "error_description": "..."}}.
 *
 * <p>Un {@code ExceptionMapper} atrapa la excepción en un solo sitio: así ningún recurso tiene que
 * repetir try/catch, y TODOS los errores salen con el mismo formato.
 */
@Provider
public class ManejadorErrorOAuth implements ExceptionMapper<ErrorOAuth> {

    private static final Logger LOG = Logger.getLogger(ManejadorErrorOAuth.class);

    /** El cuerpo del error, con los nombres de la norma. */
    public record CuerpoError(
            @JsonProperty("error") String error,
            @JsonProperty("error_description") String descripcion) {
    }

    @Override
    public Response toResponse(ErrorOAuth e) {
        // Se registra a nivel INFO, sin secretos: el código y el motivo bastan para auditar.
        LOG.infof("Token denegado: %s (%s)", e.codigo().valor(), e.getMessage());
        return Response.status(e.codigo().estadoHttp())
                .type(MediaType.APPLICATION_JSON)
                .entity(new CuerpoError(e.codigo().valor(), e.getMessage()))
                .header("Cache-Control", "no-store")
                .header("Pragma", "no-cache")
                .build();
    }
}
