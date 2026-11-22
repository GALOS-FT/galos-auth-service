-- V1: esquema inicial de galos-auth-service.
-- Flyway ejecuta este archivo UNA sola vez y apunta en su tabla "flyway_schema_history" que ya lo hizo.
-- REGLA: un script ya aplicado NUNCA se edita; los cambios van en un V2, V3... nuevos (clase 10).

-- Catálogo de permisos. Cada scope pertenece a UN servicio: así se calcula el "aud" del token.
-- Ejemplo: accounts:read -> galos-accounts-service.
CREATE TABLE scope (
    nombre      VARCHAR(100) PRIMARY KEY,           -- "accounts:read"
    servicio    VARCHAR(100) NOT NULL,              -- "galos-accounts-service" (irá al claim aud)
    descripcion VARCHAR(255) NOT NULL
);

-- Aplicativos que pueden pedir tokens (clientes OAuth 2.0).
CREATE TABLE cliente (
    client_id          VARCHAR(100) PRIMARY KEY,    -- "app-banca-web"
    secreto_hash       VARCHAR(100) NOT NULL,       -- bcrypt del secreto. NUNCA el secreto en claro
    activo             BOOLEAN      NOT NULL DEFAULT TRUE,
    -- Grants permitidos, separados por comas: "client_credentials" o "password".
    grants_permitidos  VARCHAR(200) NOT NULL
);

-- Qué scopes puede PEDIR cada cliente. Si pide otro: 400 invalid_scope.
CREATE TABLE cliente_scope (
    client_id  VARCHAR(100) NOT NULL REFERENCES cliente (client_id),
    scope      VARCHAR(100) NOT NULL REFERENCES scope (nombre),
    PRIMARY KEY (client_id, scope)
);

-- Usuarios (solo para el grant "password", de laboratorio: ADR 0006).
CREATE TABLE usuario (
    nombre         VARCHAR(100) PRIMARY KEY,        -- "kevin.lab"
    contrasena_hash VARCHAR(100) NOT NULL,          -- bcrypt. NUNCA la contraseña en claro
    activo         BOOLEAN      NOT NULL DEFAULT TRUE  -- FALSE = bloqueado: no puede obtener tokens
);
