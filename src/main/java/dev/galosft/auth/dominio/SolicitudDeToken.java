package dev.galosft.auth.dominio;

/**
 * Lo que llega al pedir un token, ya sin nada de HTTP: los campos del formulario OAuth 2.0.
 * Cualquiera puede ser {@code null} si no vino; validarlo es trabajo del caso de uso.
 *
 * @param grantType     "client_credentials" o "password"
 * @param clientId      el aplicativo que pide
 * @param clientSecret  su secreto
 * @param scope         los scopes pedidos, separados por espacios: "accounts:read transfers:write"
 * @param usuario       solo en el grant "password"
 * @param contrasena    solo en el grant "password"
 */
public record SolicitudDeToken(
        String grantType,
        String clientId,
        String clientSecret,
        String scope,
        String usuario,
        String contrasena) {
}
