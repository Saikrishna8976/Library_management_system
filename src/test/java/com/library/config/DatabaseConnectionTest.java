
package com.library.config;

import org.junit.jupiter.api.BeforeAll;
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

    /**
     * Loads test database credentials.
     */
    @BeforeAll
    static void setUp() {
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
     * Verifies a successful database connection.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldEstablishConnection() throws SQLException {
        DatabaseConnection database =
                new DatabaseConnection(url, username, password);

        try (Connection connection = database.getConnection()) {
            assertNotNull(connection);
            assertFalse(connection.isClosed());
            assertTrue(connection.isValid(5));
        }
    }

    /**
     * Verifies connection to the test database.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldConnectToTestDatabase() throws SQLException {
        DatabaseConnection database =
                new DatabaseConnection(url, username, password);

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT current_database()");
             ResultSet result = statement.executeQuery()) {

            assertTrue(result.next());
            assertEquals("library_test_db", result.getString(1));
        }
    }

    /**
     * Verifies execution of a SQL query.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldExecuteQuery() throws SQLException {
        DatabaseConnection database =
                new DatabaseConnection(url, username, password);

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
        DatabaseConnection database =
                new DatabaseConnection(
                        url, username, password + "-invalid");

        SQLException exception = assertThrows(
                SQLException.class, () -> {
                    try (Connection ignored = database.getConnection()) {
                        // Unexpected successful connection.
                    }
                });

        assertEquals("28P01", exception.getSQLState());
    }

    /**
     * Verifies rejection of a null database URL.
     */
    @Test
    void shouldRejectNullUrl() {
        assertThrows(IllegalArgumentException.class,
                () -> new DatabaseConnection(
                        null, username, password));
    }

    /**
     * Verifies rejection of an empty database URL.
     */
    @Test
    void shouldRejectEmptyUrl() {
        assertThrows(IllegalArgumentException.class,
                () -> new DatabaseConnection(
                        "", username, password));
    }

    /**
     * Verifies that a connection can be closed.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldCloseConnection() throws SQLException {
        DatabaseConnection database =
                new DatabaseConnection(url, username, password);

        Connection connection = database.getConnection();

        try (connection) {
            assertFalse(connection.isClosed());
        }

        assertTrue(connection.isClosed());
    }
}
