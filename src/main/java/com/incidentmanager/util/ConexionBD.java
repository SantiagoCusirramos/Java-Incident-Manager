package com.incidentmanager.util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.mindrot.jbcrypt.BCrypt;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class ConexionBD {

    /** Se crea en la primera conexión, no al cargar la clase. */
    private static HikariDataSource dataSource;

    private ConexionBD() {}

    private static synchronized HikariDataSource pool() {
        if (dataSource == null) {
            dataSource = crearPool();
        }
        return dataSource;
    }

    private static HikariDataSource crearPool() {
        String dbUrl  = System.getenv("DB_URL");
        String dbUser = System.getenv("DB_USER");
        String dbPass = System.getenv("DB_PASS");

        if (dbUrl == null || dbUrl.isBlank()) {
            throw new IllegalStateException(
                "Variable de entorno DB_URL no configurada. " +
                "Ejemplo: DB_URL=jdbc:mysql://localhost:3306/sistema_incidentes?serverTimezone=UTC");
        }
        if (dbUser == null || dbUser.isBlank()) {
            throw new IllegalStateException("Variable de entorno DB_USER no configurada.");
        }
        if (dbPass == null) {
            throw new IllegalStateException("Variable de entorno DB_PASS no configurada.");
        }

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(dbUrl);
        config.setUsername(dbUser);
        config.setPassword(dbPass);
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setConnectionTimeout(30_000);
        config.setIdleTimeout(600_000);
        config.setMaxLifetime(1_800_000);
        return new HikariDataSource(config);
    }

    public static Connection getConnection() throws SQLException {
        return pool().getConnection();
    }

    public static synchronized void cerrarPool() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            System.out.println("Pool de conexiones cerrado.");
        }
    }

    private static final String SCHEMA = "/db/schema.sql";

    /**
     * Columnas agregadas después de la primera versión. Las bases creadas con los
     * scripts viejos no las tienen y CREATE TABLE IF NOT EXISTS no las agrega.
     */
    private static final String[][] MIGRACIONES = {
        {"usuarios",   "ultimo_login",      "TIMESTAMP NULL"},
        {"usuarios",   "intentos_fallidos", "INT NOT NULL DEFAULT 0"},
        {"usuarios",   "bloqueado_hasta",   "TIMESTAMP NULL"},
        {"incidentes", "fecha_resolucion",  "TIMESTAMP NULL"},
    };

    /** Crea las tablas desde db/schema.sql, aplica migraciones y crea el admin inicial. */
    public static void inicializarBaseDatos() {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {

            for (String sentencia : leerSentencias(SCHEMA)) {
                stmt.execute(sentencia);
            }
            aplicarMigraciones(conn, stmt);
            insertarAdminInicial(conn);

            System.out.println("Base de datos inicializada correctamente.");

        } catch (SQLException | IOException e) {
            System.err.println("Error al inicializar la base de datos: " + e.getMessage());
            throw new RuntimeException("No se pudo inicializar la base de datos.", e);
        }
    }

    /** Lee un script SQL del classpath y lo separa en sentencias (ignora comentarios "--"). */
    static List<String> leerSentencias(String recurso) throws IOException {
        try (InputStream in = ConexionBD.class.getResourceAsStream(recurso)) {
            if (in == null) throw new IOException("No se encontró " + recurso + " en el classpath");
            String sinComentarios = new String(in.readAllBytes(), StandardCharsets.UTF_8)
                .lines()
                .filter(l -> !l.trim().startsWith("--"))
                .collect(Collectors.joining("\n"));
            return Arrays.stream(sinComentarios.split(";"))
                .map(String::trim)
                .filter(sql -> !sql.isEmpty())
                .collect(Collectors.toList());
        }
    }

    private static void aplicarMigraciones(Connection conn, Statement stmt) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        for (String[] m : MIGRACIONES) {
            try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, m[0], m[1])) {
                if (!rs.next()) {
                    stmt.execute("ALTER TABLE " + m[0] + " ADD COLUMN " + m[1] + " " + m[2]);
                    System.out.println("Migración aplicada: " + m[0] + "." + m[1]);
                }
            }
        }
    }

    private static void insertarAdminInicial(Connection conn) throws SQLException {
        String adminEmail = "admin@sistema.in";

        String checkSql = "SELECT COUNT(*) FROM usuarios WHERE email = ?";
        try (PreparedStatement check = conn.prepareStatement(checkSql)) {
            check.setString(1, adminEmail);
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    System.out.println("Admin inicial ya existe. Saltando creación.");
                    return;
                }
            }
        }

        String adminPass = System.getenv("ADMIN_INITIAL_PASSWORD");
        if (adminPass == null || adminPass.isBlank()) {
            throw new IllegalStateException(
                "Variable de entorno ADMIN_INITIAL_PASSWORD no configurada. " +
                "Ejemplo: export ADMIN_INITIAL_PASSWORD=\"MiContraseña$egura2024\"");
        }

        String hashBcrypt = BCrypt.hashpw(adminPass, BCrypt.gensalt(12));

        String insertSql = """
            INSERT INTO usuarios (nombre, email, password, rol, telefono)
            VALUES (?, ?, ?, 'ADMIN', ?)
            """;
        try (PreparedStatement insert = conn.prepareStatement(insertSql)) {
            insert.setString(1, "Administrador");
            insert.setString(2, adminEmail);
            insert.setString(3, hashBcrypt);
            insert.setString(4, "123456789");
            insert.executeUpdate();
            System.out.println("Admin inicial creado correctamente.");
        }
    }
}
