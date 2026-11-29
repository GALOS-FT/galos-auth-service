package dev.galosft.auth.infraestructura.seguridad;

import io.quarkus.runtime.LaunchMode;
import io.quarkus.runtime.Startup;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * El par de llaves RSA con el que se firman los tokens (RS256), y su versión pública en JWKS.
 *
 * <p><b>Firma asimétrica</b> (clase 09): se firma con la llave PRIVADA, que solo tiene este servicio,
 * y cualquiera verifica con la PÚBLICA, que se publica en /.well-known/jwks.json. Así los demás
 * microservicios pueden comprobar un token sin poder fabricar uno.
 *
 * <p>De dónde sale la llave (clase 12):
 * <ul>
 *   <li><b>Producción:</b> del archivo PEM de {@code galos.token.llave-privada} (fase 4: de Vault).
 *       Si no está configurada, el servicio NO arranca: nunca firmaría con una llave improvisada.</li>
 *   <li><b>Dev y pruebas:</b> si no se configura, se genera una TEMPORAL en memoria al arrancar.
 *       Nunca toca el disco ni git, y desaparece al parar. Por eso los tokens de dev dejan de
 *       valer cada vez que reinicias {@code quarkus:dev}.</li>
 * </ul>
 *
 * <p>{@code @Startup}: se crea al arrancar el servicio, no en la primera petición. Así, si falta
 * la llave en producción, el fallo se ve en el arranque (y Kubernetes no le manda tráfico).
 */
@Startup
@ApplicationScoped
public class LlavesDeFirma {

    private static final Logger LOG = Logger.getLogger(LlavesDeFirma.class);

    private final RSAPrivateCrtKey privada;
    private final RSAPublicKey publica;
    private final String kid;

    public LlavesDeFirma(ConfiguracionToken config) {
        KeyPair par = config.llavePrivada().isPresent()
                ? leerDeArchivo(Path.of(config.llavePrivada().get()))
                : generarTemporal();
        this.privada = (RSAPrivateCrtKey) par.getPrivate();
        this.publica = (RSAPublicKey) par.getPublic();
        this.kid = huella(publica);
        LOG.infof("Llave de firma lista (kid=%s).", kid);
    }

    /** La llave privada: SOLO la usa el firmador. Nunca sale del servicio. */
    RSAPrivateCrtKey privada() {
        return privada;
    }

    /** El "Key ID": va en la cabecera de cada token, para saber con qué llave pública verificarlo. */
    public String kid() {
        return kid;
    }

    /**
     * La llave pública en formato JWK (RFC 7517), lista para /.well-known/jwks.json.
     * {@code n} y {@code e} son los dos números que forman una llave pública RSA.
     */
    public Map<String, String> jwkPublica() {
        Map<String, String> jwk = new LinkedHashMap<>();
        jwk.put("kty", "RSA");         // tipo de llave
        jwk.put("use", "sig");         // sirve para verificar FIRMAS (no para cifrar)
        jwk.put("alg", "RS256");       // con este algoritmo
        jwk.put("kid", kid);
        jwk.put("n", base64Url(publica.getModulus()));          // el módulo
        jwk.put("e", base64Url(publica.getPublicExponent()));   // el exponente (casi siempre 65537)
        return jwk;
    }

    // ---------------------------------------------------------------- cómo se obtienen

    /** Solo en dev y pruebas. En producción lanza error: sin llave configurada no se arranca. */
    private static KeyPair generarTemporal() {
        if (LaunchMode.current() == LaunchMode.NORMAL) {
            throw new IllegalStateException(
                    "Falta galos.token.llave-privada: en producción la llave de firma es obligatoria.");
        }
        try {
            KeyPairGenerator generador = KeyPairGenerator.getInstance("RSA");
            generador.initialize(2048);   // 2048 bits: el mínimo recomendado hoy para RSA
            LOG.warn("Llave de firma TEMPORAL (solo dev/pruebas): los tokens no sobreviven a un reinicio.");
            return generador.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo generar la llave temporal.", e);
        }
    }

    /** Lee un PEM PKCS#8 (el que empieza por "BEGIN PRIVATE KEY") y calcula su pública a partir de ella. */
    private static KeyPair leerDeArchivo(Path archivo) {
        try {
            String pem = Files.readString(archivo, StandardCharsets.US_ASCII)
                    .replaceAll("-----(BEGIN|END) PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            KeyFactory fabrica = KeyFactory.getInstance("RSA");
            RSAPrivateCrtKey privada = (RSAPrivateCrtKey) fabrica.generatePrivate(
                    new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
            // Una llave privada RSA "CRT" contiene el módulo y el exponente público: con ellos
            // se reconstruye la pública, así basta con UN archivo.
            RSAPublicKey publica = (RSAPublicKey) fabrica.generatePublic(
                    new RSAPublicKeySpec(privada.getModulus(), privada.getPublicExponent()));
            return new KeyPair(publica, privada);
        } catch (IOException | GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("No se pudo leer la llave privada de " + archivo, e);
        }
    }

    // ---------------------------------------------------------------- utilidades

    /**
     * Huella de la llave pública según RFC 7638: SHA-256 de su JWK mínimo, en base64url.
     * Dos servicios que calculen la huella de la misma llave obtienen el mismo kid.
     */
    private static String huella(RSAPublicKey publica) {
        String jwkMinimo = "{\"e\":\"" + base64Url(publica.getPublicExponent())
                + "\",\"kty\":\"RSA\",\"n\":\"" + base64Url(publica.getModulus()) + "\"}";
        try {
            byte[] sha = MessageDigest.getInstance("SHA-256").digest(jwkMinimo.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(sha);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Un número grande en base64url sin signo (JWK no admite el byte de signo que añade Java). */
    private static String base64Url(BigInteger numero) {
        byte[] bytes = numero.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] sinSigno = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, sinSigno, 0, sinSigno.length);
            bytes = sinSigno;
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
