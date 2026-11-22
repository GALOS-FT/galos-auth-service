# galos-auth-service

Servicio de token de GALOS-FT: da de alta a los usuarios, hace el login y emite JWT RS256. Es la fase 1.

**Estado:** solo el esqueleto (fase 0, paso 0.9). Arranca, responde a sus sondas de salud y pasa sus pruebas.

**Versiones:** Quarkus 3.40.1.2 LTS, Java 21 y Maven 3.9.16, mediante `./mvnw` (ADR 0004).

## Uso, en la terminal del Codespace

| Qué | Comando |
|---|---|
| Compilar y pasar las pruebas | `./mvnw verify` |
| Arrancar en desarrollo, con recarga en caliente | `./mvnw quarkus:dev` |
| ¿Está vivo? | `curl -s localhost:8080/q/health/live` |

Los pasos completos y los porqués están en [la bitácora](https://github.com/GALOS-FT/galos-bitacora/blob/main/fases/00-preparacion.md).
