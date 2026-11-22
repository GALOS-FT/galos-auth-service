-- DATOS DE LABORATORIO: solo se cargan en dev y en pruebas (quarkus.flyway.locations, application.properties).
-- Producción NUNCA tiene estos clientes ni usuarios (clase 12).
--
-- Versión 1000: deja hueco para que las migraciones reales del esquema (V1, V2...) vayan siempre antes.
--
-- Credenciales en claro (SOLO laboratorio; también están en la colección de Postman de la fase 1):
--   app-banca-web       / lab-secreto-banca-web
--   svc-transferencias  / lab-secreto-transferencias
--   app-reportes        / lab-secreto-reportes
--   app-desactivada     / lab-secreto-desactivada   (activo = false)
--   kevin.lab           / lab-clave-kevin
--   bloqueado.lab       / lab-clave-bloqueado       (activo = false)
-- En la base solo se guarda su hash bcrypt, generado con BcryptUtil de Quarkus (coste 10).

-- El catálogo de scopes: cada uno con el servicio que lo atiende (-> claim aud).
INSERT INTO scope (nombre, servicio, descripcion) VALUES
    ('accounts:read',       'galos-accounts-service',      'Consultar cuentas y saldos'),
    ('accounts:write',      'galos-accounts-service',      'Abrir cuentas y cambiar saldos'),
    ('transfers:read',      'galos-transfers-service',     'Consultar transferencias'),
    ('transfers:write',     'galos-transfers-service',     'Hacer transferencias'),
    ('notifications:read',  'galos-notifications-service', 'Consultar notificaciones');

-- Aplicativos cliente.
INSERT INTO cliente (client_id, secreto_hash, activo, grants_permitidos) VALUES
    -- La web de banca: la usa una persona, así que pide tokens con su usuario (grant password).
    ('app-banca-web',      '$2a$10$r2UYxZXiStduzR5UG9S/SeEi4dkImMBQYI9HFHW8Gwis86ne34DC2', TRUE,  'password'),
    -- El servicio de transferencias hablando con el de cuentas: sin usuario (client_credentials).
    ('svc-transferencias', '$2a$10$nzD1kXb38Sb08GPTwgQr8eLywtFfoiuRhGHFehchxSTjCBY822Ci.', TRUE,  'client_credentials'),
    -- Un aplicativo de reportes: solo lee cuentas.
    ('app-reportes',       '$2a$10$iZ2SKn1cZ9T4b.GNtebfyuHjJ1OkxfK5OMvvPWPLKrxJ/CXv8PRc6', TRUE,  'client_credentials'),
    -- Un aplicativo dado de baja: existe, pero ya no puede pedir tokens.
    ('app-desactivada',    '$2a$10$szH6naBJzj5p/FSRdPMjYezd504E1KwyrXkgcEbGxSiRHb4sdUPyy', FALSE, 'client_credentials');

-- Qué puede pedir cada aplicativo.
INSERT INTO cliente_scope (client_id, scope) VALUES
    ('app-banca-web',      'accounts:read'),
    ('app-banca-web',      'transfers:read'),
    ('app-banca-web',      'transfers:write'),
    ('svc-transferencias', 'accounts:read'),
    ('svc-transferencias', 'accounts:write'),
    ('app-reportes',       'accounts:read'),
    ('app-desactivada',    'accounts:read');

-- Usuarios.
INSERT INTO usuario (nombre, contrasena_hash, activo) VALUES
    ('kevin.lab',     '$2a$10$DoFupnOS9bV9Fz.X4mayou40a4GDphZIBLf.oMBQwcBnskDSHV.ZO', TRUE),
    ('bloqueado.lab', '$2a$10$HkIcD8PzNDDIV1oLSugvzemu2CxRxof1G.FyR6GTBQW8azMg3l2zi', FALSE);
