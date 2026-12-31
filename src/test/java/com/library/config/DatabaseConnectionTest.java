
package com.library.config;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests PostgreSQL database connectivity.
 */
class DatabaseConnectionTest {

    private static String url;
    private static String username;
    private static String password;

    private DatabaseConnection database;

    /**
     * Loads test database credentials.
     */
    @BeforeAll
    static void loadConfiguration() {

        url = System.getenv("TEST_DB_URL");
        username = System.getenv("TEST_DB_USER");
        password = System.getenv("TEST_DB_PASSWORD");

        assertNotNull(url, "TEST_DB_URL is missing");
        assertNotNull(username, "TEST_DB_USER is missing");
        assertNotNull(password, "TEST_DB_PASSWORD is missing");

        assertEquals(
                "jdbc:postgresql://localhost:5432/library_test_db",
                url);

        assertEquals("library_test_user", username);
    }

    /**
     * Initializes the database connection provider.
     */
    @BeforeEach
    void setUp() {

        database = new DatabaseConnection(
                url, username, password);
    }

    /**
     * Verifies successful database connectivity.
     *
     * @throws SQLException if connection fails
     */
    @Test
    void shouldEstablishConnection() throws SQLException {

        try (Connection connection = database.getConnection()) {

            assertNotNull(connection);
            assertFalse(connection.isClosed());
            assertTrue(connection.isValid(5));
        }
    }

    /**
     * Verifies connection to the correct test database.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldConnectToTestDatabase() throws SQLException {

        String sql = "SELECT current_database(), current_user";

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            assertTrue(result.next());
            assertEquals("library_test_db", result.getString(1));
            assertEquals("library_test_user", result.getString(2));
        }
    }

    /**
     * Verifies successful SQL query execution.
     *
     * @throws SQLException if query execution fails
     */
    @Test
    void shouldExecuteQuery() throws SQLException {

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement("SELECT 1");
             ResultSet result = statement.executeQuery()) {

            assertTrue(result.next());
            assertEquals(1, result.getInt(1));
        }
    }

    /**
     * Verifies rejection of invalid credentials.
     */
    @Test
    void shouldRejectInvalidPassword() {

        DatabaseConnection invalidDatabase =
                new DatabaseConnection(
                        url, username, password + "-invalid");

        SQLException exception = assertThrows(
                SQLException.class,
                () -> {
                    try (Connection ignored =
                                 invalidDatabase.getConnection()) {
                    }
                });

        assertEquals("28P01", exception.getSQLState());
    }

    /**
     * Verifies rejection of a null database URL.
     */
    @Test
    void shouldRejectNullUrl() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatabaseConnection(
                        null, username, password));
    }

    /**
     * Verifies rejection of an empty database URL.
     */
    @Test
    void shouldRejectEmptyUrl() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatabaseConnection(
                        "", username, password));
    }

    /**
     * Verifies rejection of a blank database URL.
     */
    @Test
    void shouldRejectBlankUrl() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatabaseConnection(
                        "   ", username, password));
    }

    /**
     * Verifies rejection of a null database username.
     */
    @Test
    void shouldRejectNullUsername() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatabaseConnection(
                        url, null, password));
    }

    /**
     * Verifies rejection of a blank database username.
     */
    @Test
    void shouldRejectBlankUsername() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatabaseConnection(
                        url, "   ", password));
    }

    /**
     * Verifies rejection of a null database password.
     */
    @Test
    void shouldRejectNullPassword() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatabaseConnection(
                        url, username, null));
    }

    /**
     * Verifies rejection of a blank database password.
     */
    @Test
    void shouldRejectBlankPassword() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DatabaseConnection(
                        url, username, "   "));
    }

    /**
     * Verifies automatic connection closure.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldCloseConnection() throws SQLException {

        Connection connection = database.getConnection();

        try (connection) {
            assertFalse(connection.isClosed());
        }

        assertTrue(connection.isClosed());
    }

    /**
     * Verifies independent database connections.
     *
     * @throws SQLException if connection fails
     */
    @Test
    void shouldProvideIndependentConnections()
            throws SQLException {

        try (Connection first = database.getConnection();
             Connection second = database.getConnection()) {

            assertNotSame(first, second);
            assertTrue(first.isValid(5));
            assertTrue(second.isValid(5));
        }
    }
}
