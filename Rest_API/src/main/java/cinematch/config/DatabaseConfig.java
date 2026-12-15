package cinematch.config;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public final class DatabaseConfig {

    private DatabaseConfig() {
    }

    public static HikariDataSource createDataSource() {

        String url = requiredEnv("DB_URL");
        String username = requiredEnv("DB_USERNAME");
        String password = requiredEnv("DB_PASSWORD");

        createDatabaseIfMissing(url, username, password);
        HikariConfig config = new HikariConfig();

        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);

        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);

        config.setConnectionTimeout(30000);
        config.setPoolName("CineMatchPool");

        return new HikariDataSource(config);
    }
        /**
     * Creates the database named in DB_URL if it does not exist yet.
     * It connects to PostgreSQL's built-in "postgres" database to do this.
     * Tables are still created by Flyway afterwards.
     */
    private static void createDatabaseIfMissing(String url, String username, String password) {

        // Expected format: jdbc:postgresql://host:port/dbname?optional=params
        String prefix = "jdbc:postgresql://";
        if (!url.startsWith(prefix)) {
            return;
        }

        String rest = url.substring(prefix.length());
        int slash = rest.indexOf('/');
        if (slash < 0) {
            return;
        }

        String hostAndPort = rest.substring(0, slash);
        String dbAndParams = rest.substring(slash + 1);
        int question = dbAndParams.indexOf('?');
        String dbName = question < 0 ? dbAndParams : dbAndParams.substring(0, question);
        String params = question < 0 ? "" : dbAndParams.substring(question);

        if (dbName.isBlank()) {
            return;
        }

        String adminUrl = prefix + hostAndPort + "/postgres" + params;

        Connection connection;
        try {
            connection = DriverManager.getConnection(adminUrl, username, password);
        } catch (SQLException e) {
            // Cannot reach the "postgres" database: skip, and let the normal
            // connection below report the real problem (wrong password, server down...).
            return;
        }

        try (connection;
             PreparedStatement check = connection.prepareStatement(
                     "SELECT 1 FROM pg_database WHERE datname = ?")) {

            check.setString(1, dbName);

            try (ResultSet rs = check.executeQuery()) {
                if (rs.next()) {
                    return; // already exists: do nothing
                }
            }

            try (Statement create = connection.createStatement()) {
                create.executeUpdate(
                        "CREATE DATABASE \"" + dbName.replace("\"", "\"\"") + "\"");
            }

            System.out.println("Database \"" + dbName + "\" did not exist, so it was created.");

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Database \"" + dbName + "\" does not exist and could not be created: "
                            + e.getMessage()
                            + ". Create it manually or use a user that may create databases.",
                    e);
        }
    }

    private static String requiredEnv(String name) {

        String value = System.getenv(name);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                "Missing required environment variable: " + name
            );
        }

        return value;
    }
}

