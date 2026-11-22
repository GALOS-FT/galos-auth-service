package dev.galosft.auth;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;

/**
 * Primera prueba del servicio: comprueba que arranca y que responde a sus sondas de salud.
 *
 * <p>{@code @QuarkusTest} arranca la aplicación DE VERDAD (perfil %test, puerto al azar) antes de
 * las pruebas, y la apaga al final. No es una simulación: si la aplicación no arranca, esto falla.
 *
 * <p>Las dos sondas las da la extensión quarkus-smallrye-health, sin escribir código:
 * <ul>
 *   <li><b>live</b>: "¿el proceso está vivo?". Si falla, Kubernetes reinicia el Pod (fase 3).</li>
 *   <li><b>ready</b>: "¿puede atender peticiones?". Si falla, Kubernetes deja de enviarle tráfico.
 *       Cuando haya base de datos (fase 1), ready fallará si la base no responde.</li>
 * </ul>
 */
@QuarkusTest
class SaludTest {

    @Test
    void elServicioEstaVivo() {
        given()
            .when().get("/q/health/live")      // petición GET a la sonda de vida
            .then()
            .statusCode(200)                    // 200 = sano (503 sería "enfermo")
            .body("status", is("UP"));         // el JSON trae {"status":"UP", ...}
    }

    @Test
    void elServicioEstaListoParaAtender() {
        given()
            .when().get("/q/health/ready")
            .then()
            .statusCode(200)
            .body("status", is("UP"));
    }
}
