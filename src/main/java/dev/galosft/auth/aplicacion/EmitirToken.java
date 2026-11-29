package dev.galosft.auth.aplicacion;

import dev.galosft.auth.dominio.Cliente;
import dev.galosft.auth.dominio.DatosDelToken;
import dev.galosft.auth.dominio.ErrorOAuth;
import dev.galosft.auth.dominio.ErrorOAuth.Codigo;
import dev.galosft.auth.dominio.Puertos.ClientesRepositorio;
import dev.galosft.auth.dominio.Puertos.FirmadorDeTokens;
import dev.galosft.auth.dominio.Puertos.ScopesRepositorio;
import dev.galosft.auth.dominio.Puertos.UsuariosRepositorio;
import dev.galosft.auth.dominio.Puertos.VerificadorDeHash;
import dev.galosft.auth.dominio.SolicitudDeToken;
import dev.galosft.auth.dominio.Usuario;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * CASO DE USO: emitir un token OAuth 2.0 (ADR 0006).
 *
 * <p>
 * Aquí están TODAS las reglas del negocio, en orden. No hay ni una línea de
 * HTTP ni de SQL: solo
 * usa los puertos del dominio. Por eso se prueba con objetos falsos, sin
 * arrancar Quarkus ni la base
 * (ver EmitirTokenTest). Es una clase Java normal; la crea Quarkus en
 * ConfiguracionDeBeans.
 *
 * <p>
 * Orden de las comprobaciones:
 * <ol>
 * <li>grant_type: que venga y que lo conozcamos.</li>
 * <li>El aplicativo: que exista, esté activo y su secreto coincida.</li>
 * <li>Que ese aplicativo pueda usar ese grant_type.</li>
 * <li>Los scopes: que vengan, existan y el aplicativo pueda pedirlos.</li>
 * <li>Solo en "password": el usuario y su contraseña.</li>
 * <li>Calcular aud a partir de los scopes y firmar.</li>
 * </ol>
 */
public class EmitirToken {

    public static final String CLIENT_CREDENTIALS = "client_credentials";
    public static final String PASSWORD = "password";

    /**
     * Hash bcrypt de un texto al azar que nadie conoce. Se usa cuando el aplicativo
     * o el usuario
     * NO existe, para gastar el mismo tiempo que si existiera (🛡️ clase 12): si
     * respondiéramos más
     * rápido a "no existe" que a "secreto incorrecto", un atacante podría averiguar
     * qué nombres
     * existen midiendo el tiempo de respuesta.
     */
    static final String HASH_FICTICIO = "$2a$10$3KIQf9en.dNVEgpXVEd9duwWeSQo878SIPM7eXr2xDg0PRA5E0nWq";

    private final ClientesRepositorio clientes;
    private final UsuariosRepositorio usuarios;
    private final ScopesRepositorio scopes;
    private final VerificadorDeHash verificador;
    private final FirmadorDeTokens firmador;
    private final String emisor;
    private final Duration duracion;
    private final Clock reloj;

    /**
     * Recibe TODO lo que necesita (inyección por constructor). Así se ve de un
     * vistazo de qué
     * depende, y en las pruebas se le pasan versiones falsas, incluido un reloj
     * fijo.
     */
    public EmitirToken(ClientesRepositorio clientes, UsuariosRepositorio usuarios, ScopesRepositorio scopes,
            VerificadorDeHash verificador, FirmadorDeTokens firmador,
            String emisor, Duration duracion, Clock reloj) {
        this.clientes = clientes;
        this.usuarios = usuarios;
        this.scopes = scopes;
        this.verificador = verificador;
        this.firmador = firmador;
        this.emisor = emisor;
        this.duracion = duracion;
        this.reloj = reloj;
    }

    /** Emite el token o lanza {@link ErrorOAuth} con el código de la norma. */
    public TokenEmitido emitir(SolicitudDeToken solicitud) {
        // 1. grant_type
        String grant = solicitud.grantType();
        if (estaVacio(grant)) {
            throw new ErrorOAuth(Codigo.INVALID_REQUEST, "Falta grant_type.");
        }
        if (!grant.equals(CLIENT_CREDENTIALS) && !grant.equals(PASSWORD)) {
            throw new ErrorOAuth(Codigo.UNSUPPORTED_GRANT_TYPE, "grant_type no soportado: " + grant);
        }

        // 2. El aplicativo
        Cliente cliente = autenticarCliente(solicitud.clientId(), solicitud.clientSecret());

        // 3. ¿Puede usar este grant?
        if (!cliente.puedeUsar(grant)) {
            throw new ErrorOAuth(Codigo.UNAUTHORIZED_CLIENT,
                    "El aplicativo no tiene permitido el grant_type " + grant + ".");
        }

        // 4. Los scopes
        Set<String> pedidos = separarScopes(solicitud.scope());
        if (pedidos.isEmpty()) {
            throw new ErrorOAuth(Codigo.INVALID_SCOPE, "Falta scope.");
        }
        Map<String, String> servicioDeCadaScope = scopes.serviciosDe(pedidos);
        Set<String> desconocidos = new TreeSet<>(pedidos);
        desconocidos.removeAll(servicioDeCadaScope.keySet());
        if (!desconocidos.isEmpty()) {
            throw new ErrorOAuth(Codigo.INVALID_SCOPE, "Scope desconocido: " + String.join(" ", desconocidos));
        }
        if (!cliente.puedePedir(pedidos)) {
            Set<String> noPermitidos = new TreeSet<>(pedidos);
            noPermitidos.removeAll(cliente.scopesPermitidos());
            throw new ErrorOAuth(Codigo.INVALID_SCOPE,
                    "El aplicativo no puede pedir:zzz " + String.join(" ", noPermitidos));
        }

        // 5. Para quién es el token: el aplicativo, o el usuario en el grant "password"
        String sujeto = grant.equals(PASSWORD)
                ? autenticarUsuario(solicitud.usuario(), solicitud.contrasena()).nombre()
                : cliente.clientId();

        // 6. aud = los servicios dueños de los scopes, sin repetir y en orden (TreeSet)
        Set<String> audiencia = new TreeSet<>(servicioDeCadaScope.values());
        Instant ahora = reloj.instant();
        DatosDelToken datos = new DatosDelToken(
                emisor, sujeto, audiencia, pedidos, ahora, ahora.plus(duracion), UUID.randomUUID().toString());

        return new TokenEmitido(firmador.firmar(datos), duracion.toSeconds(), String.join(" ", pedidos));
    }

    /**
     * Comprueba el aplicativo. El MISMO error, "invalid_client", para "no existe",
     * "inactivo" y
     * "secreto incorrecto": no le decimos a un atacante cuál de las tres falló (🛡️
     * clase 12).
     */
    private Cliente autenticarCliente(String clientId, String clientSecret) {
        if (estaVacio(clientId) || estaVacio(clientSecret)) {
            throw new ErrorOAuth(Codigo.INVALID_CLIENT, "Faltan client_id o client_secret.");
        }
        Optional<Cliente> encontrado = clientes.buscar(clientId);
        // Se verifica SIEMPRE el hash, exista o no, para tardar lo mismo (ver
        // HASH_FICTICIO).
        boolean secretoCorrecto = verificador.coincide(clientSecret,
                encontrado.map(Cliente::secretoHash).orElse(HASH_FICTICIO));
        if (encontrado.isEmpty() || !secretoCorrecto || !encontrado.get().activo()) {
            throw new ErrorOAuth(Codigo.INVALID_CLIENT, "Aplicativo no autenticado.");
        }
        return encontrado.get();
    }

    /**
     * Igual que con el aplicativo: un solo mensaje para "no existe", "bloqueado" y
     * "contraseña mal".
     */
    private Usuario autenticarUsuario(String nombre, String contrasena) {
        if (estaVacio(nombre) || estaVacio(contrasena)) {
            throw new ErrorOAuth(Codigo.INVALID_REQUEST, "En el grant password faltan username o password.");
        }
        Optional<Usuario> encontrado = usuarios.buscar(nombre);
        boolean contrasenaCorrecta = verificador.coincide(contrasena,
                encontrado.map(Usuario::contrasenaHash).orElse(HASH_FICTICIO));
        if (encontrado.isEmpty() || !contrasenaCorrecta || !encontrado.get().activo()) {
            throw new ErrorOAuth(Codigo.INVALID_GRANT, "Credenciales de usuario no válidas.");
        }
        return encontrado.get();
    }

    /**
     * "accounts:read transfers:write" -> {accounts:read, transfers:write}, en orden
     * alfabético.
     */
    private static Set<String> separarScopes(String scope) {
        if (estaVacio(scope)) {
            return Set.of();
        }
        return Arrays.stream(scope.trim().split("\\s+")).collect(Collectors.toCollection(TreeSet::new));
    }

    private static boolean estaVacio(String texto) {
        return texto == null || texto.isBlank();
    }
}
