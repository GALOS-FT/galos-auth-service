package dev.galosft.auth.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * PRUEBA DE INTEGRACIÓN: el servicio entero, de verdad.
 *
 * <p>{@code @QuarkusTest} arranca la aplicación con el perfil %test. Como no hay URL de base de datos,
 * Dev Services levanta un PostgreSQL 18.7 en Docker, Flyway crea las tablas y carga los datos de
 * laboratorio (db/laboratorio), y se genera una llave de firma temporal. Cada prueba hace una
 * petición HTTP real con REST Assured.
 *
 * <p>Lo más importante: {@link #elTokenEstaBienFirmadoYLlevaLosClaimsCorrectos()} verifica la firma
 * con la llave PÚBLICA que publica el propio servicio en /.well-known/jwks.json. Es exactamente lo
 * que harán los demás microservicios en la fase 5.
 */
@QuarkusTest
class TokenRecursoTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    // ------------------------------------------------------------------ casos correctos

    @Test
    void elTokenEstaBienFirmadoYLlevaLosClaimsCorrectos() throws Exception {
        Response respuesta = pedirToken("client_credentials", "app-reportes", "lab-secreto-reportes",
                "accounts:read", null, null);

        respuesta.then()
                .statusCode(200)
                .header("Cache-Control", "no-store")             // la norma: nadie guarda el token
                .body("token_type", is("Bearer"))
                .body("expires_in", is(900))
                .body("scope", is("accounts:read"));

        String[] partes = respuesta.path("access_token").toString().split("\\.");
        assertEquals(3, partes.length, "un JWT tiene 3 partes: cabecera.contenido.firma");

        JsonNode cabecera = decodificar(partes[0]);
        JsonNode claims = decodificar(partes[1]);
        JsonNode jwk = JSON.readTree(given().get("/.well-known/jwks.json").asString()).get("keys").get(0);

        // Cabecera: algoritmo y el kid de la llave publicada
        assertEquals("RS256", cabecera.get("alg").asText());
        assertEquals(jwk.get("kid").asText(), cabecera.get("kid").asText());

        // Claims
        assertEquals("https://auth.galos-ft.dev", claims.get("iss").asText());
        assertEquals("app-reportes", claims.get("sub").asText());
        assertEquals(List.of("galos-accounts-service"), audiencia(claims));
        assertEquals("accounts:read", claims.get("scope").asText());
        assertEquals(900, claims.get("exp").asLong() - claims.get("iat").asLong());
        assertNotNull(claims.get("jti"));

        // La firma: se verifica con la llave PÚBLICA del JWKS, como hará cualquier otro servicio
        assertTrue(firmaValida(partes, jwk), "la firma debe verificarse con la llave pública publicada");
    }

    @Test
    void conPasswordElSujetoEsElUsuarioYLaAudienciaJuntaLosServicios() throws Exception {
        String token = pedirToken("password", "app-banca-web", "lab-secreto-banca-web",
                "accounts:read transfers:write", "kevin.lab", "lab-clave-kevin")
                .then().statusCode(200).extract().path("access_token");

        JsonNode claims = decodificar(token.split("\\.")[1]);
        assertEquals("kevin.lab", claims.get("sub").asText());
        assertEquals(List.of("galos-accounts-service", "galos-transfers-service"), audiencia(claims));
    }

    // ------------------------------------------------------------------ errores de la norma

    @Test
    void secretoIncorrectoDa401InvalidClient() {
        pedirToken("client_credentials", "app-reportes", "secreto-equivocado", "accounts:read", null, null)
                .then().statusCode(401)
                .header("Cache-Control", "no-store")
                .body("error", is("invalid_client"))
                .body("error_description", is("Aplicativo no autenticado."));
    }

    @Test
    void unAplicativoDesactivadoDa401InvalidClient() {
        pedirToken("client_credentials", "app-desactivada", "lab-secreto-desactivada", "accounts:read", null, null)
                .then().statusCode(401).body("error", is("invalid_client"));
    }

    @Test
    void pedirUnScopeNoPermitidoDa400InvalidScope() {
        pedirToken("client_credentials", "app-reportes", "lab-secreto-reportes", "transfers:write", null, null)
                .then().statusCode(400)
                .body("error", is("invalid_scope"))
                .body("error_description", containsString("transfers:write"));
    }

    @Test
    void unGrantNoPermitidoAlAplicativoDa400UnauthorizedClient() {
        pedirToken("password", "app-reportes", "lab-secreto-reportes", "accounts:read", "kevin.lab", "lab-clave-kevin")
                .then().statusCode(400).body("error", is("unauthorized_client"));
    }

    @Test
    void unUsuarioBloqueadoDa400InvalidGrant() {
        pedirToken("password", "app-banca-web", "lab-secreto-banca-web", "accounts:read",
                "bloqueado.lab", "lab-clave-bloqueado")
                .then().statusCode(400).body("error", is("invalid_grant"));
    }

    @Test
    void sinGrantTypeDa400InvalidRequest() {
        pedirToken(null, "app-reportes", "lab-secreto-reportes", "accounts:read", null, null)
                .then().statusCode(400).body("error", is("invalid_request"));
    }

    // ------------------------------------------------------------------ JWKS y versión

    @Test
    void elJwksPublicaUnaLlaveRsaParaVerificarFirmas() {
        given().get("/.well-known/jwks.json").then()
                .statusCode(200)
                .body("keys.size()", is(1))
                .body("keys[0].kty", is("RSA"))
                .body("keys[0].use", is("sig"))
                .body("keys[0].alg", is("RS256"));
    }

    @Test
    void qInfoMuestraLaVersionDelPom() {
        // "proyecto.version" la pasa Maven desde el pom (surefire, systemPropertyVariables). Así la
        // prueba no depende de un número escrito a mano: si cambia el pom, cambia lo esperado.
        given().get("/q/info").then()
                .statusCode(200)
                .body("build.version", equalTo(System.getProperty("proyecto.version")));
    }

    // ------------------------------------------------------------------ ayudas

    /** POST /auth/token como formulario OAuth 2.0. Los parámetros null no se envían. */
    private static Response pedirToken(String grantType, String clientId, String secreto, String scope,
                                       String usuario, String contrasena) {
        var peticion = given().contentType("application/x-www-form-urlencoded");
        if (grantType != null) peticion.formParam("grant_type", grantType);
        if (clientId != null) peticion.formParam("client_id", clientId);
        if (secreto != null) peticion.formParam("client_secret", secreto);
        if (scope != null) peticion.formParam("scope", scope);
        if (usuario != null) peticion.formParam("username", usuario);
        if (contrasena != null) peticion.formParam("password", contrasena);
        return peticion.post("/auth/token");
    }

    /** base64url -> JSON. El contenido de un JWT NO está cifrado: cualquiera lo puede leer. */
    private static JsonNode decodificar(String parte) throws Exception {
        return JSON.readTree(new String(Base64.getUrlDecoder().decode(parte), StandardCharsets.UTF_8));
    }

    /** "aud" puede venir como texto (un servicio) o como lista (varios): se normaliza a lista. */
    private static List<String> audiencia(JsonNode claims) {
        List<String> lista = new ArrayList<>();
        JsonNode aud = claims.get("aud");
        if (aud.isArray()) aud.forEach(a -> lista.add(a.asText()));
        else lista.add(aud.asText());
        return lista;
    }

    /** RS256 = firma RSA sobre el SHA-256 de "cabecera.contenido". Se verifica con n y e del JWK. */
    private static boolean firmaValida(String[] partes, JsonNode jwk) throws Exception {
        PublicKey publica = KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(
                new BigInteger(1, Base64.getUrlDecoder().decode(jwk.get("n").asText())),
                new BigInteger(1, Base64.getUrlDecoder().decode(jwk.get("e").asText()))));
        Signature verificador = Signature.getInstance("SHA256withRSA");
        verificador.initVerify(publica);
        verificador.update((partes[0] + "." + partes[1]).getBytes(StandardCharsets.US_ASCII));
        return verificador.verify(Base64.getUrlDecoder().decode(partes[2]));
    }
}
