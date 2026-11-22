package dev.galosft.auth.infraestructura.seguridad;

import dev.galosft.auth.dominio.DatosDelToken;
import dev.galosft.auth.dominio.Puertos.FirmadorDeTokens;
import io.smallrye.jwt.algorithm.SignatureAlgorithm;
import io.smallrye.jwt.build.Jwt;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * ADAPTADOR del puerto {@link FirmadorDeTokens}: construye el JWT con SmallRye JWT y lo firma
 * con RS256 (clase 09).
 *
 * <p>Un JWT tiene tres partes separadas por puntos: {@code cabecera.contenido.firma}.
 * <ul>
 *   <li>cabecera: {@code {"alg":"RS256","kid":"...","typ":"JWT"}}</li>
 *   <li>contenido (claims): iss, sub, aud, scope, iat, exp y jti</li>
 *   <li>firma: hecha con la llave privada sobre las dos primeras partes</li>
 * </ul>
 * Ojo: el contenido va en base64url, NO cifrado. Cualquiera puede leerlo (prueba jwt.io);
 * lo que no puede es MODIFICARLO sin romper la firma. Por eso nunca se mete un secreto en un token.
 */
@ApplicationScoped
public class FirmadorJwt implements FirmadorDeTokens {

    private final LlavesDeFirma llaves;

    public FirmadorJwt(LlavesDeFirma llaves) {
        this.llaves = llaves;
    }

    @Override
    public String firmar(DatosDelToken datos) {
        return Jwt.issuer(datos.emisor())
                .subject(datos.sujeto())
                .audience(datos.audiencia())
                .issuedAt(datos.emitidoEn())
                .expiresAt(datos.expiraEn())
                .claim("jti", datos.id())
                // OAuth 2.0 pone los scopes en UN texto separado por espacios (RFC 8693, 4.2).
                .claim("scope", String.join(" ", datos.scopes()))
                .jws()
                .keyId(llaves.kid())
                .algorithm(SignatureAlgorithm.RS256)
                .sign(llaves.privada());
    }
}
