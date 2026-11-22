package dev.galosft.auth.aplicacion;

/**
 * El resultado de emitir un token, listo para devolverlo al cliente.
 *
 * @param accessToken  el JWT firmado
 * @param expiraEnSegundos cuántos segundos vale (900 = 15 minutos)
 * @param scope        los scopes concedidos, separados por espacios y en orden alfabético
 */
public record TokenEmitido(String accessToken, long expiraEnSegundos, String scope) {
}
