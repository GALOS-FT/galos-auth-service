package dev.galosft.auth.dominio;

import java.time.Instant;
import java.util.Set;

/**
 * Todo lo que irá DENTRO del token, ya decidido por el negocio, antes de firmarlo.
 * Cada campo es un "claim" del JWT (clase 09 del cuaderno).
 *
 * @param emisor     claim {@code iss}: quién lo emite
 * @param sujeto     claim {@code sub}: para quién es (un usuario o un aplicativo)
 * @param audiencia  claim {@code aud}: para qué microservicios sirve (se calcula de los scopes)
 * @param scopes     claim {@code scope}: qué puede hacer
 * @param emitidoEn  claim {@code iat}: cuándo se emitió
 * @param expiraEn   claim {@code exp}: cuándo deja de valer
 * @param id         claim {@code jti}: identificador único (sirve para auditar o revocar un token concreto)
 */
public record DatosDelToken(
        String emisor,
        String sujeto,
        Set<String> audiencia,
        Set<String> scopes,
        Instant emitidoEn,
        Instant expiraEn,
        String id) {
}
