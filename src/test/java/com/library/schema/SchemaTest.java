
package com.library.schema;

import com.library.config.DatabaseConnection;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests relational database schema constraints.
 */
class SchemaTest {

    private Connection connection;

    /**
     * Opens an isolated test database transaction.
     *
     * @throws SQLException if a database operation fails
     */
    @BeforeEach
    void setUp() throws SQLException {

        String url = System.getenv("TEST_DB_URL");
        String username = System.getenv("TEST_DB_USER");
        String password = System.getenv("TEST_DB_PASSWORD");

        assertEquals(
                "jdbc:postgresql://localhost:5432/library_test_db",
                url);

        assertEquals("library_test_user", username);

        DatabaseConnection database =
                new DatabaseConnection(url, username, password);

        connection = database.getConnection();
        connection.setAutoCommit(false);
    }

    /**
     * Rolls back test data and closes the connection.
     *
     * @throws SQLException if cleanup fails
     */
    @AfterEach
    void tearDown() throws SQLException {

        if (connection != null) {
            try {
                connection.rollback();
            } finally {
                connection.close();
            }
        }
    }

    /**
     * Inserts a member for testing.
     *
     * @param name the member name
     * @param email the member email
     * @return the generated member ID
     * @throws SQLException if insertion fails
     */
    private long insertMember(String name, String email)
            throws SQLException {

        String sql = """
                INSERT INTO member (name, email)
                VALUES (?, ?)
                RETURNING id
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, name);
            statement.setString(2, email);

            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getLong("id");
            }
        }
    }

    /**
     * Inserts a book for testing.
     *
     * @param totalCopies the total number of copies
     * @param availableCopies the available number of copies
     * @return the generated book ID
     * @throws SQLException if insertion fails
     */
    private long insertBook(int totalCopies, int availableCopies)
            throws SQLException {

        String sql = """
                INSERT INTO book
                    (title, author, total_copies, available_copies)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, "Clean Code");
            statement.setString(2, "Robert Martin");
            statement.setInt(3, totalCopies);
            statement.setInt(4, availableCopies);

            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getLong("id");
            }
        }
    }

    /**
     * Inserts a borrowing record for testing.
     *
     * @param memberId the member ID
     * @param bookId the book ID
     * @return the generated borrow record ID
     * @throws SQLException if insertion fails
     */
    private long insertBorrowRecord(long memberId, long bookId)
            throws SQLException {

        String sql = """
                INSERT INTO borrow_record
                    (member_id, book_id, returned_at)
                VALUES (?, ?, ?)
                RETURNING id
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, memberId);
            statement.setLong(2, bookId);
            statement.setNull(3, Types.TIMESTAMP_WITH_TIMEZONE);

            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getLong("id");
            }
        }
    }

    /**
     * Verifies successful member insertion.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldInsertValidMember() throws SQLException {

        long id = insertMember("Rahul", "rahul@example.com");

        assertTrue(id > 0);
    }

    /**
     * Verifies rejection of duplicate email addresses.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectDuplicateEmail() throws SQLException {

        insertMember("Rahul", "rahul@example.com");

        SQLException exception = assertThrows(
                SQLException.class,
                () -> insertMember("Arun", "rahul@example.com"));

        assertEquals("23505", exception.getSQLState());
    }

    /**
     * Verifies rejection of a null member name.
     */
    @Test
    void shouldRejectNullMemberName() {

        SQLException exception = assertThrows(
                SQLException.class,
                () -> insertMember(null, "rahul@example.com"));

        assertEquals("23502", exception.getSQLState());
    }

    /**
     * Verifies rejection of a null member email.
     */
    @Test
    void shouldRejectNullMemberEmail() {

        SQLException exception = assertThrows(
                SQLException.class,
                () -> insertMember("Rahul", null));

        assertEquals("23502", exception.getSQLState());
    }

    /**
     * Verifies successful book insertion.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldInsertValidBook() throws SQLException {

        long id = insertBook(5, 5);

        assertTrue(id > 0);
    }

    /**
     * Verifies rejection of negative total copies.
     */
    @Test
    void shouldRejectNegativeTotalCopies() {

        SQLException exception = assertThrows(
                SQLException.class,
                () -> insertBook(-1, 0));

        assertEquals("23514", exception.getSQLState());
    }

    /**
     * Verifies rejection of negative available copies.
     */
    @Test
    void shouldRejectNegativeAvailableCopies() {

        SQLException exception = assertThrows(
                SQLException.class,
                () -> insertBook(5, -1));

        assertEquals("23514", exception.getSQLState());
    }

    /**
     * Verifies rejection of availability exceeding inventory.
     */
    @Test
    void shouldRejectAvailableCopiesExceedingTotal() {

        SQLException exception = assertThrows(
                SQLException.class,
                () -> insertBook(5, 6));

        assertEquals("23514", exception.getSQLState());
    }

    /**
     * Verifies that zero-copy books are allowed.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAllowZeroCopies() throws SQLException {

        assertTrue(insertBook(0, 0) > 0);
    }

    /**
     * Verifies successful borrowing record insertion.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldInsertValidBorrowRecord() throws SQLException {

        long memberId =
                insertMember("Rahul", "rahul@example.com");

        long bookId = insertBook(5, 4);

        long recordId = insertBorrowRecord(memberId, bookId);

        assertTrue(recordId > 0);
    }

    /**
     * Verifies rejection of an invalid member reference.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectInvalidMemberId() throws SQLException {

        long bookId = insertBook(5, 5);

        SQLException exception = assertThrows(
                SQLException.class,
                () -> insertBorrowRecord(-1, bookId));

        assertEquals("23503", exception.getSQLState());
    }

    /**
     * Verifies rejection of an invalid book reference.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectInvalidBookId() throws SQLException {

        long memberId =
                insertMember("Rahul", "rahul@example.com");

        SQLException exception = assertThrows(
                SQLException.class,
                () -> insertBorrowRecord(memberId, -1));

        assertEquals("23503", exception.getSQLState());
    }

    /**
     * Verifies that an active borrowing has no return date.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldAllowNullReturnDate() throws SQLException {

        long memberId =
                insertMember("Rahul", "rahul@example.com");

        long bookId = insertBook(5, 4);

        long recordId = insertBorrowRecord(memberId, bookId);

        String sql = """
                SELECT returned_at
                FROM borrow_record
                WHERE id = ?
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, recordId);

            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertNull(result.getObject("returned_at"));
            }
        }
    }

    /**
     * Verifies rejection of a return date before borrowing.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectInvalidReturnDate() throws SQLException {

        long memberId =
                insertMember("Rahul", "rahul@example.com");

        long bookId = insertBook(5, 4);

        long recordId = insertBorrowRecord(memberId, bookId);

        String sql = """
                UPDATE borrow_record
                SET returned_at = borrowed_at - INTERVAL '1 day'
                WHERE id = ?
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, recordId);

            SQLException exception = assertThrows(
                    SQLException.class,
                    statement::executeUpdate);

            assertEquals("23514", exception.getSQLState());
        }
    }

    /**
     * Verifies protection of member borrowing history.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldPreventDeletingMemberWithBorrowHistory()
            throws SQLException {

        long memberId =
                insertMember("Rahul", "rahul@example.com");

        long bookId = insertBook(5, 4);

        insertBorrowRecord(memberId, bookId);

        String sql = "DELETE FROM member WHERE id = ?";

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, memberId);

            SQLException exception = assertThrows(
                    SQLException.class,
                    statement::executeUpdate);

            assertEquals("23001", exception.getSQLState());
        }
    }
}
