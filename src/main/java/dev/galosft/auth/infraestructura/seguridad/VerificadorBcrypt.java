package dev.galosft.auth.infraestructura.seguridad;

import dev.galosft.auth.dominio.Puertos.VerificadorDeHash;
import jakarta.enterprise.context.ApplicationScoped;
import org.wildfly.security.password.Password;
import org.wildfly.security.password.PasswordFactory;
import org.wildfly.security.password.WildFlyElytronPasswordProvider;
import org.wildfly.security.password.interfaces.BCryptPassword;
import org.wildfly.security.password.util.ModularCrypt;

import java.security.GeneralSecurityException;

/**
 * ADAPTADOR del puerto {@link VerificadorDeHash} con bcrypt, mediante Elytron (la seguridad de Quarkus).
 *
 * <p><b>bcrypt</b> (clase 12) es un hash LENTO a propósito y con "sal" (un valor al azar distinto en
 * cada hash). Lento = probar millones de contraseñas cuesta mucho. Con sal = dos usuarios con la
 * misma contraseña tienen hashes distintos. El hash se guarda así:
 * {@code $2a$10$<sal y hash>}, donde 10 es el "coste" (2^10 vueltas).
 *
 * <p>Verificar NO es "descifrar": se vuelve a calcular el hash de lo que escribió el usuario, con la
 * misma sal, y se compara. Un hash no se puede deshacer.
 */
@ApplicationScoped
public class VerificadorBcrypt implements VerificadorDeHash {

    private static final WildFlyElytronPasswordProvider PROVEEDOR = WildFlyElytronPasswordProvider.getInstance();

    @Override
    public boolean coincide(String textoEnClaro, String hash) {
        try {
            PasswordFactory fabrica = PasswordFactory.getInstance(BCryptPassword.ALGORITHM_BCRYPT, PROVEEDOR);
            // ModularCrypt entiende el formato "$2a$10$...", y la fábrica lo prepara para verificar.
            Password guardada = fabrica.translate(ModularCrypt.decode(hash));
            return fabrica.verify(guardada, textoEnClaro.toCharArray());
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            // Un hash mal formado en la base cuenta como "no coincide": nunca como "sí".
            return false;
        }
    }
}
