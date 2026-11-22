package dev.galosft.auth.api;

import dev.galosft.auth.aplicacion.EmitirToken;
import dev.galosft.auth.aplicacion.TokenEmitido;
import dev.galosft.auth.dominio.SolicitudDeToken;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/**
 * {@code POST /auth/token}: la puerta de entrada para pedir un token (ADR 0006, clase 09).
 *
 * <p>Esta capa SOLO traduce HTTP: lee el formulario, llama al caso de uso y arma la respuesta.
 * Las reglas están en {@link EmitirToken}. Si el caso de uso lanza un ErrorOAuth, lo convierte en
 * respuesta {@link ManejadorErrorOAuth}.
 *
 * <p>Como el método no es reactivo (devuelve Response, no Uni), Quarkus lo ejecuta en un hilo
 * "worker", donde se permite bloquear: consultar la base y calcular bcrypt son operaciones lentas.
 */
@Path("/auth/token")
public class TokenRecurso {

    private final EmitirToken emitirToken;

    public TokenRecurso(EmitirToken emitirToken) {
        this.emitirToken = emitirToken;
    }

    /**
     * La norma OAuth 2.0 exige el cuerpo como formulario ({@code application/x-www-form-urlencoded}),
     * no como JSON. Por eso {@code @FormParam}, con los nombres exactos de la norma.
     */
    @POST
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    @Produces(MediaType.APPLICATION_JSON)
    public Response emitir(@FormParam("grant_type") String grantType,
                           @FormParam("client_id") String clientId,
                           @FormParam("client_secret") String clientSecret,
                           @FormParam("scope") String scope,
                           @FormParam("username") String username,
                           @FormParam("password") String password) {
        TokenEmitido token = emitirToken.emitir(
                new SolicitudDeToken(grantType, clientId, clientSecret, scope, username, password));

        return Response.ok(new TokenRespuesta(token.accessToken(), "Bearer", token.expiraEnSegundos(), token.scope()))
                // La norma obliga a que NADIE guarde en caché una respuesta con un token (🛡️):
                .header("Cache-Control", "no-store")
                .header("Pragma", "no-cache")
                .build();
    }
}
