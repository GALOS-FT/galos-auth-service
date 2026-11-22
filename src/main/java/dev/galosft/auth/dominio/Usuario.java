package dev.galosft.auth.dominio;

/**
 * Una persona que inicia sesión con usuario y contraseña (solo en el grant "password", de laboratorio:
 * ADR 0006; en la fase 9 lo sustituye el SSO).
 *
 * @param nombre          nombre de usuario, por ejemplo "kevin.lab"
 * @param contrasenaHash  hash bcrypt de la contraseña (nunca la contraseña en claro)
 * @param activo          {@code false} = bloqueado: no puede obtener tokens
 */
public record Usuario(String nombre, String contrasenaHash, boolean activo) {
}
