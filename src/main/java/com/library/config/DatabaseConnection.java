
package com.library.config;

import com.library.util.MessageUtil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Provides PostgreSQL database connections.
 */
public class DatabaseConnection {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(DatabaseConnection.class);

    private final String url;
    private final String username;
    private final String password;

    /**
     * Initializes database connection settings.
     *
     * @param url the database URL
     * @param username the database username
     * @param password the database password
     * @throws IllegalArgumentException if settings are invalid
     */
    public DatabaseConnection(
            String url, String username, String password) {

        if (url == null || url.isBlank()) {

            throw new IllegalArgumentException(
                    MessageUtil.getMessage(
                            "database.url.invalid"));
        }

        if (username == null || username.isBlank()) {

            throw new IllegalArgumentException(
                    MessageUtil.getMessage(
                            "database.username.invalid"));
        }

        if (password == null || password.isBlank()) {

            throw new IllegalArgumentException(
                    MessageUtil.getMessage(
                            "database.password.invalid"));
        }

        this.url = url;
        this.username = username;
        this.password = password;
    }

    /**
     * Creates a connection provider using environment variables.
     *
     * @return the application database connection provider
     * @throws IllegalArgumentException if configuration is invalid
     */
    public static DatabaseConnection fromEnvironment() {

        return new DatabaseConnection(
                System.getenv("DB_URL"),
                System.getenv("DB_USER"),
                System.getenv("DB_PASSWORD"));
    }

    /**
     * Establishes a new database connection.
     *
     * @return the database connection
     * @throws SQLException if the connection fails
     */
    public Connection getConnection() throws SQLException {

        String successMessage = MessageUtil.getMessage(
                "database.connection.success");

        try {

            Connection connection =
                    DriverManager.getConnection(
                            url, username, password);

            LOGGER.debug(successMessage);

            return connection;

        } catch (SQLException exception) {

            LOGGER.error("{} SQLSTATE: {}",
                    MessageUtil.getMessage(
                            "database.connection.failed"),
                    exception.getSQLState());

            throw exception;
        }
    }
}
