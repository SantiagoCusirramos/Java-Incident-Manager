-- Esquema de Java Incident Manager (MySQL 8 / MariaDB 10.5+).
-- Única fuente de verdad: la aplicación lo ejecuta al arrancar (ConexionBD)
-- y se puede aplicar a mano con:  mariadb -u <usuario> sistema_incidentes < schema.sql

CREATE TABLE IF NOT EXISTS usuarios (
    id                INT PRIMARY KEY AUTO_INCREMENT,
    nombre            VARCHAR(100) NOT NULL,
    email             VARCHAR(100) UNIQUE NOT NULL,
    password          VARCHAR(255) NOT NULL,
    rol               ENUM('ADMIN', 'TECNICO', 'USUARIO') NOT NULL,
    telefono          VARCHAR(20),
    activo            BOOLEAN DEFAULT TRUE,
    fecha_registro    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    ultimo_login      TIMESTAMP NULL,
    intentos_fallidos INT NOT NULL DEFAULT 0,
    bloqueado_hasta   TIMESTAMP NULL,
    INDEX idx_rol (rol)
);

CREATE TABLE IF NOT EXISTS incidentes (
    id                  INT PRIMARY KEY AUTO_INCREMENT,
    titulo              VARCHAR(200) NOT NULL,
    descripcion         TEXT NOT NULL,
    fecha_creacion      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion TIMESTAMP NULL,
    fecha_resolucion    TIMESTAMP NULL,
    usuario_id          INT NOT NULL,
    tecnico_id          INT NULL,
    estado              ENUM('PENDIENTE', 'EN_PROCESO', 'RESUELTO', 'CERRADO') NOT NULL DEFAULT 'PENDIENTE',
    prioridad           ENUM('BAJA', 'MEDIA', 'ALTA', 'CRITICA') NOT NULL DEFAULT 'MEDIA',
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE,
    FOREIGN KEY (tecnico_id) REFERENCES usuarios(id) ON DELETE SET NULL,
    INDEX idx_estado (estado),
    INDEX idx_prioridad (prioridad)
);

CREATE TABLE IF NOT EXISTS comentarios (
    id           INT PRIMARY KEY AUTO_INCREMENT,
    incidente_id INT NOT NULL,
    usuario_id   INT NOT NULL,
    mensaje      TEXT NOT NULL,
    es_interno   BOOLEAN DEFAULT FALSE,
    fecha        TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (incidente_id) REFERENCES incidentes(id) ON DELETE CASCADE,
    FOREIGN KEY (usuario_id)   REFERENCES usuarios(id)   ON DELETE CASCADE
);

-- Si se borra al usuario que hizo el cambio, el historial se conserva (usuario_id = NULL).
CREATE TABLE IF NOT EXISTS historial_estados (
    id              INT PRIMARY KEY AUTO_INCREMENT,
    incidente_id    INT NOT NULL,
    estado_anterior ENUM('PENDIENTE', 'EN_PROCESO', 'RESUELTO', 'CERRADO'),
    estado_nuevo    ENUM('PENDIENTE', 'EN_PROCESO', 'RESUELTO', 'CERRADO') NOT NULL,
    usuario_id      INT NULL,
    comentario      TEXT,
    fecha_cambio    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (incidente_id) REFERENCES incidentes(id) ON DELETE CASCADE,
    FOREIGN KEY (usuario_id)   REFERENCES usuarios(id)   ON DELETE SET NULL,
    INDEX idx_incidente_fecha (incidente_id, fecha_cambio)
);

-- Reservada para la futura función de notificaciones (ver ROADMAP.md).
CREATE TABLE IF NOT EXISTS notificaciones (
    id             INT PRIMARY KEY AUTO_INCREMENT,
    usuario_id     INT NOT NULL,
    incidente_id   INT,
    titulo         VARCHAR(200) NOT NULL,
    mensaje        TEXT NOT NULL,
    leido          BOOLEAN DEFAULT FALSE,
    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    fecha_lectura  TIMESTAMP NULL,
    FOREIGN KEY (usuario_id)   REFERENCES usuarios(id)   ON DELETE CASCADE,
    FOREIGN KEY (incidente_id) REFERENCES incidentes(id) ON DELETE SET NULL,
    INDEX idx_usuario_leido (usuario_id, leido)
);
