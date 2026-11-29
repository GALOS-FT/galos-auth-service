package dev.galosft.auth.aplicacion;

import dev.galosft.auth.dominio.Cliente;
import dev.galosft.auth.dominio.DatosDelToken;
import dev.galosft.auth.dominio.ErrorOAuth;
import dev.galosft.auth.dominio.ErrorOAuth.Codigo;
import dev.galosft.auth.dominio.SolicitudDeToken;
import dev.galosft.auth.dominio.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * PRUEBA UNITARIA del caso de uso: las reglas, sin Quarkus, sin base de datos y
 * sin HTTP.
 *
 * <p>
 * Cada puerto se sustituye por una versión FALSA en memoria (un "fake"): un Map
 * hace de base de
 * datos, el "hash" es el propio texto y la "firma" devuelve un texto fijo. Así
 * cada prueba tarda
 * milisegundos y comprueba SOLO la lógica. Es la gran ventaja de la
 * arquitectura por capas (clase 11).
 * La prueba de integración (TokenRecursoTest) comprueba luego que todo junto
 * funciona.
 */
class EmitirTokenTest {

    /**
     * Reloj fijo: así "iat" y "exp" son predecibles y se pueden comprobar exactos.
     */
    private static final Instant AHORA = Instant.parse("2026-11-22T10:00:00Z");

    private final Map<String, Cliente> clientes = Map.of(
            "app-reportes", new Cliente("app-reportes", "hash:secreto", true,
                    Set.of("client_credentials"), Set.of("accounts:read")),
            "app-banca-web", new Cliente("app-banca-web", "hash:secreto", true,
                    Set.of("password"), Set.of("accounts:read", "transfers:write")),
            "app-apagada", new Cliente("app-apagada", "hash:secreto", false,
                    Set.of("client_credentials"), Set.of("accounts:read")));

    private final Map<String, Usuario> usuarios = Map.of(
            "kevin.lab", new Usuario("kevin.lab", "hash:clave", true),
            "bloqueado.lab", new Usuario("bloqueado.lab", "hash:clave", false));

    private final Map<String, String> catalogo = Map.of(
            "accounts:read", "galos-accounts-service",
            "transfers:write", "galos-transfers-service");

    /**
     * Lo que recibió el firmador: para comprobar qué claims habría llevado el
     * token.
     */
    private DatosDelToken firmado;
    /** Contra qué hashes se verificó: para comprobar que se usa HASH_FICTICIO. */
    private final List<String> hashesVerificados = new ArrayList<>();

    private EmitirToken casoDeUso;

    @BeforeEach
    void preparar() {
        casoDeUso = new EmitirToken(
                id -> Optional.ofNullable(clientes.get(id)),
                nombre -> Optional.ofNullable(usuarios.get(nombre)),
                pedidos -> catalogo.entrySet().stream()
                        .filter(e -> pedidos.contains(e.getKey()))
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)),
                (texto, hash) -> { // "hash" falso: "hash:" + texto
                    hashesVerificados.add(hash);
                    return hash.equals("hash:" + texto);
                },
                datos -> { // "firma" falsa
                    firmado = datos;
                    return "token-falso";
                },
                "https://auth.galos-ft.dev", Duration.ofMinutes(15), Clock.fixed(AHORA, ZoneOffset.UTC));
    }

    // ------------------------------------------------------------------ casos
    // correctos

    @Test
    void clientCredentialsCalculaLaAudienciaDesdeLosScopes() {
        TokenEmitido token = casoDeUso.emitir(cc("app-reportes", "secreto", "accounts:read"));

        assertEquals("token-falso", token.accessToken());
        assertEquals(10, token.expiraEnSegundos());
        assertEquals("accounts:read", token.scope());
        assertEquals("app-reportes", firmado.sujeto()); // sub = el aplicativo
        assertEquals(Set.of("galos-accounts-service"), firmado.audiencia()); // aud sale del scope
        assertEquals(AHORA, firmado.emitidoEn());
        // assertEquals(AHORA.plus(Duration.ofMinutes(15)), firmado.expiraEn());
        assertEquals(AHORA.plus(Duration.ofSeconds(10)), firmado.expiraEn());
    }

    @Test
    void passwordPoneAlUsuarioComoSujetoYJuntaLasAudiencias() {
        TokenEmitido token = casoDeUso.emitir(new SolicitudDeToken("password", "app-banca-web", "secreto",
                "transfers:write accounts:read", "kevin.lab", "clave"));

        assertEquals("kevin.lab", firmado.sujeto()); // sub = la persona
        assertEquals(Set.of("galos-accounts-service", "galos-transfers-service"), firmado.audiencia());
        assertEquals("accounts:read transfers:write", token.scope()); // en orden alfabético
    }

    // ------------------------------------------------------------------ errores

    @Test
    void sinGrantTypeEsInvalidRequest() {
        assertCodigo(Codigo.INVALID_REQUEST,
                new SolicitudDeToken(null, "app-reportes", "secreto", "accounts:read", null, null));
    }

    @Test
    void unGrantDesconocidoEsUnsupportedGrantType() {
        assertCodigo(Codigo.UNSUPPORTED_GRANT_TYPE,
                new SolicitudDeToken("implicit", "app-reportes", "secreto", "accounts:read", null, null));
    }

    @Test
    void secretoIncorrectoClienteInexistenteYClienteInactivoDanElMismoError() {
        ErrorOAuth secretoMal = assertCodigo(Codigo.INVALID_CLIENT, cc("app-reportes", "otro", "accounts:read"));
        ErrorOAuth noExiste = assertCodigo(Codigo.INVALID_CLIENT, cc("no-existe", "secreto", "accounts:read"));
        ErrorOAuth inactivo = assertCodigo(Codigo.INVALID_CLIENT, cc("app-apagada", "secreto", "accounts:read"));
        // El MISMO mensaje: no se revela cuál de las tres cosas falló (clase 12).
        assertEquals(secretoMal.getMessage(), noExiste.getMessage());
        assertEquals(secretoMal.getMessage(), inactivo.getMessage());
    }

    @Test
    void siElClienteNoExisteSeVerificaIgualContraElHashFicticio() {
        assertCodigo(Codigo.INVALID_CLIENT, cc("no-existe", "secreto", "accounts:read"));
        assertTrue(hashesVerificados.contains(EmitirToken.HASH_FICTICIO));
    }

    @Test
    void unGrantNoPermitidoAlClienteEsUnauthorizedClient() {
        assertCodigo(Codigo.UNAUTHORIZED_CLIENT,
                new SolicitudDeToken("password", "app-reportes", "secreto", "accounts:read", "kevin.lab", "clave"));
    }

    @Test
    void sinScopeEsInvalidScope() {
        assertCodigo(Codigo.INVALID_SCOPE, cc("app-reportes", "secreto", "  "));
    }

    @Test
    void unScopeInventadoEsInvalidScope() {
        ErrorOAuth e = assertCodigo(Codigo.INVALID_SCOPE, cc("app-reportes", "secreto", "accounts:read banco:todo"));
        assertTrue(e.getMessage().contains("banco:todo"));
    }

    @Test
    void unScopeQueElClienteNoPuedePedirEsInvalidScope() {
        ErrorOAuth e = assertCodigo(Codigo.INVALID_SCOPE, cc("app-reportes", "secreto", "transfers:write"));
        assertTrue(e.getMessage().contains("transfers:write"));
    }

    @Test
    void usuarioBloqueadoYContrasenaIncorrectaDanElMismoError() {
        ErrorOAuth bloqueado = assertCodigo(Codigo.INVALID_GRANT, new SolicitudDeToken("password", "app-banca-web",
                "secreto", "accounts:read", "bloqueado.lab", "clave"));
        ErrorOAuth claveMal = assertCodigo(Codigo.INVALID_GRANT, new SolicitudDeToken("password", "app-banca-web",
                "secreto", "accounts:read", "kevin.lab", "otra"));
        assertEquals(bloqueado.getMessage(), claveMal.getMessage());
    }

    @Test
    void enPasswordSinUsuarioEsInvalidRequest() {
        assertCodigo(Codigo.INVALID_REQUEST,
                new SolicitudDeToken("password", "app-banca-web", "secreto", "accounts:read", null, null));
    }

    // ------------------------------------------------------------------ ayudas

    private static SolicitudDeToken cc(String clientId, String secreto, String scope) {
        return new SolicitudDeToken("client_credentials", clientId, secreto, scope, null, null);
    }

    private ErrorOAuth assertCodigo(Codigo esperado, SolicitudDeToken solicitud) {
        ErrorOAuth e = assertThrows(ErrorOAuth.class, () -> casoDeUso.emitir(solicitud));
        assertEquals(esperado, e.codigo());
        return e;
    }
}
