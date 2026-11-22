package dev.galosft.auth;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;

/**
 * Comprueba que el servicio arranca y responde a sus sondas de salud (clase 06).
 *
 * <p>{@code @QuarkusTest} arranca la aplicación DE VERDAD (perfil %test, puerto al azar) antes de
 * las pruebas, y la apaga al final. No es una simulación: si la aplicación no arranca, esto falla.
 *
 * <ul>
 *   <li><b>live</b>: "¿el proceso está vivo?". Si falla, Kubernetes reinicia el Pod (fase 3).</li>
 *   <li><b>ready</b>: "¿puede atender peticiones?". Desde la fase 1 incluye, SIN escribir código,
 *       la comprobación de la base de datos que añade la extensión de PostgreSQL (clase 06.5).</li>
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
    void elServicioEstaListoYComproboLaBaseDeDatos() {
        given()
            .when().get("/q/health/ready")
            .then()
            .statusCode(200)
            .body("status", is("UP"))
            // En la fase 0 "checks" estaba vacío. Ahora aparece la base de datos sola.
            .body("checks.name", hasItem("Database connections health check"));
    }
}
