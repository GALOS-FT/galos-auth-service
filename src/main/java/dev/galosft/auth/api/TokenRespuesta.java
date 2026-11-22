package dev.galosft.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * El cuerpo JSON de una respuesta correcta de {@code POST /auth/token}, con los nombres que exige
 * OAuth 2.0 (RFC 6749, apartado 5.1). Es un DTO (Data Transfer Object): solo transporta datos hacia
 * fuera; no es el dominio (clase 11).
 *
 * <p>{@code @JsonProperty}: en Java usamos camelCase, pero la norma pide snake_case en el JSON.
 */
public record TokenRespuesta(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("token_type") String tokenType,
        @JsonProperty("expires_in") long expiresIn,
        @JsonProperty("scope") String scope) {
}
