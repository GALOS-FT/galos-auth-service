package dev.galosft.auth.dominio;

import java.util.Set;

/**
 * Un aplicativo que puede pedir tokens (un "cliente" en OAuth 2.0), por ejemplo {@code app-banca-web}.
 *
 * <p>Es un {@code record}: un objeto inmutable que solo guarda datos. Está en el DOMINIO, así que no
 * sabe nada de bases de datos ni de HTTP (clase 11 del cuaderno, arquitectura por capas).
 *
 * @param clientId          identificador público del aplicativo
 * @param secretoHash       hash bcrypt de su secreto (nunca el secreto en claro)
 * @param activo            si está desactivado, no puede pedir tokens
 * @param grantsPermitidos  qué formas de pedir token puede usar ("client_credentials", "password")
 * @param scopesPermitidos  qué permisos puede pedir
 */
public record Cliente(
        String clientId,
        String secretoHash,
        boolean activo,
        Set<String> grantsPermitidos,
        Set<String> scopesPermitidos) {

    /** ¿Este cliente puede usar ese grant? */
    public boolean puedeUsar(String grantType) {
        return grantsPermitidos.contains(grantType);
    }

    /** ¿Todos los scopes pedidos están entre los permitidos? */
    public boolean puedePedir(Set<String> scopes) {
        return scopesPermitidos.containsAll(scopes);
    }
}
