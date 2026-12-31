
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
                    MessageUtil.getMessage("database.url.invalid"));
        }

        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException(
                    MessageUtil.getMessage("database.username.invalid"));
        }

        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException(
                    MessageUtil.getMessage("database.password.invalid"));
        }

        this.url = url;
        this.username = username;
        this.password = password;
    }

    /**
     * Establishes a database connection.
     *
     * @return the database connection
     * @throws SQLException if the connection fails
     */
    public Connection getConnection() throws SQLException {
        try {
            Connection connection =
                    DriverManager.getConnection(
                            url, username, password);

            LOGGER.debug(MessageUtil.getMessage(
                    "database.connection.success"));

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
