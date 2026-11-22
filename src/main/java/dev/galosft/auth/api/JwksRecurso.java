package dev.galosft.auth.api;

import dev.galosft.auth.infraestructura.seguridad.LlavesDeFirma;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.Map;

/**
 * {@code GET /.well-known/jwks.json}: publica la llave PÚBLICA con la que se verifican los tokens
 * (JWKS = JSON Web Key Set, RFC 7517; clase 09).
 *
 * <p>Es pública a propósito: con ella solo se puede VERIFICAR, no firmar. Los demás servicios la
 * descargan una vez, la guardan, y buscan en ella el {@code kid} que trae la cabecera de cada token.
 *
 * <p>Es una lista ("keys") para poder ROTAR llaves: durante un tiempo se publican la vieja y la nueva,
 * y así los tokens firmados con cualquiera de las dos siguen valiendo (fase 4).
 */
@Path("/.well-known/jwks.json")
public class JwksRecurso {

    private final LlavesDeFirma llaves;

    public JwksRecurso(LlavesDeFirma llaves) {
        this.llaves = llaves;
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Response jwks() {
        return Response.ok(Map.of("keys", List.of(llaves.jwkPublica())))
                // Se puede guardar en caché 5 minutos: cambia poco, y así no la piden en cada token.
                .header("Cache-Control", "public, max-age=300")
                .build();
    }
}
