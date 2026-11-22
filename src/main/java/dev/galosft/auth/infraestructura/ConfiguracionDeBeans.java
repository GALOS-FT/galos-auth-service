package dev.galosft.auth.infraestructura;

import dev.galosft.auth.aplicacion.EmitirToken;
import dev.galosft.auth.dominio.Puertos.ClientesRepositorio;
import dev.galosft.auth.dominio.Puertos.FirmadorDeTokens;
import dev.galosft.auth.dominio.Puertos.ScopesRepositorio;
import dev.galosft.auth.dominio.Puertos.UsuariosRepositorio;
import dev.galosft.auth.dominio.Puertos.VerificadorDeHash;
import dev.galosft.auth.infraestructura.seguridad.ConfiguracionToken;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;

import java.time.Clock;

/**
 * El "montaje": aquí se conectan los puertos con sus adaptadores (clase 11).
 *
 * <p>EmitirToken es una clase Java normal, sin anotaciones de Quarkus, para que el caso de uso no
 * dependa del framework. Este método {@code @Produces} le dice a Quarkus cómo crearla: con los
 * adaptadores reales (Panache, bcrypt, JWT), la configuración y el reloj del sistema en UTC.
 */
@ApplicationScoped
public class ConfiguracionDeBeans {

    @Produces
    @ApplicationScoped
    EmitirToken emitirToken(ClientesRepositorio clientes, UsuariosRepositorio usuarios, ScopesRepositorio scopes,
                            VerificadorDeHash verificador, FirmadorDeTokens firmador, ConfiguracionToken config) {
        return new EmitirToken(clientes, usuarios, scopes, verificador, firmador,
                config.emisor(), config.duracion(), Clock.systemUTC());
    }
}
