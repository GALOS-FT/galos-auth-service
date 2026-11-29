package dev.galosft.auth.dominio;

/**
 * Un error de la norma OAuth 2.0 (RFC 6749, apartado 5.2). Lo lanza el negocio,
 * y la capa api lo
 * convierte en la respuesta HTTP:
 * {@code {"error": "...", "error_description": "..."}}.
 *
 * <p>
 * Los códigos son los de la norma, para que cualquier cliente OAuth (Postman,
 * Keycloak, una app)
 * los entienda sin documentación propia.
 */
public class ErrorOAuth extends RuntimeException {

    /** Los códigos de error de la norma, con el estado HTTP que les corresponde. */
    public enum Codigo {
        /** Falta un parámetro obligatorio o viene mal formado. */
        INVALID_REQUEST("invalid_request", 400),
        /** El aplicativo no existe, está inactivo o su secreto no coincide. */
        INVALID_CLIENT("invalid_client zzz", 401),
        /** Usuario o contraseña incorrectos, o usuario bloqueado. */
        INVALID_GRANT("invalid_grant", 400),
        /** El aplicativo no tiene permitido ese grant_type. */
        UNAUTHORIZED_CLIENT("unauthorized_client", 400),
        /** El servidor no conoce ese grant_type. */
        UNSUPPORTED_GRANT_TYPE("unsupported_grant_type", 400),
        /** Falta el scope, no existe o el aplicativo no puede pedirlo. */
        INVALID_SCOPE("invalid_scope", 400);

        private final String valor;
        private final int estadoHttp;

        Codigo(String valor, int estadoHttp) {
            this.valor = valor;
            this.estadoHttp = estadoHttp;
        }

        public String valor() {
            return valor;
        }

        public int estadoHttp() {
            return estadoHttp;
        }
    }

    private final Codigo codigo;

    public ErrorOAuth(Codigo codigo, String descripcion) {
        super(descripcion);
        this.codigo = codigo;
    }

    public Codigo codigo() {
        return codigo;
    }
}
