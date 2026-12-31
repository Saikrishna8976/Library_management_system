
package com.library.support;

import com.library.config.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Provides shared test database operations.
 */
public final class TestDatabase {

    /**
     * Prevents utility class instantiation.
     */
    private TestDatabase() {
    }

    /**
     * Creates a verified test database connection provider.
     *
     * @return the test database connection provider
     * @throws SQLException if database verification fails
     */
    public static DatabaseConnection createProvider()
            throws SQLException {

        String url = System.getenv("TEST_DB_URL");
        String username = System.getenv("TEST_DB_USER");
        String password = System.getenv("TEST_DB_PASSWORD");

        assertNotNull(url, "TEST_DB_URL is missing");
        assertNotNull(username, "TEST_DB_USER is missing");
        assertNotNull(password, "TEST_DB_PASSWORD is missing");

        assertEquals(
                "jdbc:postgresql://localhost:5432/library_test_db",
                url);

        assertEquals("library_test_user", username);

        DatabaseConnection database =
                new DatabaseConnection(url, username, password);

        String sql = "SELECT current_database(), current_user";

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            assertTrue(result.next());
            assertEquals("library_test_db", result.getString(1));
            assertEquals("library_test_user", result.getString(2));
        }

        return database;
    }

    /**
     * Deletes a borrowing record from the test database.
     *
     * @param database the test database provider
     * @param recordId the borrow record ID
     * @throws SQLException if deletion fails
     */
    public static void deleteBorrowRecord(
            DatabaseConnection database, long recordId)
            throws SQLException {

        String sql = "DELETE FROM borrow_record WHERE id = ?";

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, recordId);
            statement.executeUpdate();
        }
    }

    /**
     * Deletes borrowing records belonging to a test member.
     *
     * @param database the test database provider
     * @param memberId the member ID
     * @throws SQLException if deletion fails
     */
    public static void deleteBorrowRecordsByMember(
            DatabaseConnection database, long memberId)
            throws SQLException {

        String sql = """
                DELETE FROM borrow_record
                WHERE member_id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, memberId);
            statement.executeUpdate();
        }
    }

    /**
     * Deletes a member from the test database.
     *
     * @param database the test database provider
     * @param memberId the member ID
     * @throws SQLException if deletion fails
     */
    public static void deleteMember(
            DatabaseConnection database, long memberId)
            throws SQLException {

        String sql = "DELETE FROM member WHERE id = ?";

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, memberId);
            statement.executeUpdate();
        }
    }

    /**
     * Deletes a book from the test database.
     *
     * @param database the test database provider
     * @param bookId the book ID
     * @throws SQLException if deletion fails
     */
    public static void deleteBook(
            DatabaseConnection database, long bookId)
            throws SQLException {

        String sql = "DELETE FROM book WHERE id = ?";

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, bookId);
            statement.executeUpdate();
        }
    }

    /**
     * Retrieves the available copy count of a book.
     *
     * @param database the test database provider
     * @param bookId the book ID
     * @return the available copy count
     * @throws SQLException if retrieval fails
     */
    public static int getAvailableCopies(
            DatabaseConnection database, long bookId)
            throws SQLException {

        String sql = """
                SELECT available_copies
                FROM book
                WHERE id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, bookId);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                return result.getInt("available_copies");
            }
        }
    }

    /**
     * Counts active borrowing records for a member.
     *
     * @param database the test database provider
     * @param memberId the member ID
     * @return the active borrowing count
     * @throws SQLException if retrieval fails
     */
    public static long countActiveBorrows(
            DatabaseConnection database, long memberId)
            throws SQLException {

        String sql = """
                SELECT COUNT(*)
                FROM borrow_record
                WHERE member_id = ?
                  AND returned_at IS NULL
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, memberId);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                return result.getLong(1);
            }
        }
    }

    /**
     * Counts all borrowing records for a member.
     *
     * @param database the test database provider
     * @param memberId the member ID
     * @return the borrowing record count
     * @throws SQLException if retrieval fails
     */
    public static long countBorrowRecords(
            DatabaseConnection database, long memberId)
            throws SQLException {

        String sql = """
                SELECT COUNT(*)
                FROM borrow_record
                WHERE member_id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, memberId);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                return result.getLong(1);
            }
        }
    }
}
