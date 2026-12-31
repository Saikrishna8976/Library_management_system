
package com.library.schema;

import com.library.support.TestDatabase;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests relational database schema constraints.
 */
class SchemaTest {

    private Connection connection;
    private String email;

    /**
     * Opens an isolated test database transaction.
     *
     * @throws SQLException if connection fails
     */
    @BeforeEach
    void setUp() throws SQLException {

        connection = TestDatabase.createProvider().getConnection();
        connection.setAutoCommit(false);

        email = UUID.randomUUID() + "@example.com";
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
     * @param title the book title
     * @param author the book author
     * @param totalCopies the total copies
     * @param availableCopies the available copies
     * @return the generated book ID
     * @throws SQLException if insertion fails
     */
    private long insertBook(
            String title, String author,
            int totalCopies, int availableCopies)
            throws SQLException {

        String sql = """
                INSERT INTO book
                    (title, author, total_copies, available_copies)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, title);
            statement.setString(2, author);
            statement.setInt(3, totalCopies);
            statement.setInt(4, availableCopies);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                return result.getLong("id");
            }
        }
    }

    /**
     * Inserts a book with default test details.
     *
     * @param totalCopies the total copies
     * @param availableCopies the available copies
     * @return the generated book ID
     * @throws SQLException if insertion fails
     */
    private long insertBook(int totalCopies, int availableCopies)
            throws SQLException {

        return insertBook(
                "Clean Code",
                "Robert Martin",
                totalCopies,
                availableCopies);
    }

    /**
     * Inserts a borrowing record for testing.
     *
     * @param memberId the member ID
     * @param bookId the book ID
     * @return the generated borrowing record ID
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

        long id = insertMember("Rahul", email);

        assertTrue(id > 0);
    }

    /**
     * Verifies rejection of duplicate email addresses.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectDuplicateEmail() throws SQLException {

        insertMember("Rahul", email);

        SQLException exception = assertThrows(
                SQLException.class,
                () -> insertMember("Arun", email));

        assertEquals("23505", exception.getSQLState());
    }

    /**
     * Verifies rejection of a null member name.
     */
    @Test
    void shouldRejectNullMemberName() {

        SQLException exception = assertThrows(
                SQLException.class,
                () -> insertMember(null, email));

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
     * Verifies automatic member creation timestamps.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldGenerateMemberCreationTimestamp()
            throws SQLException {

        long memberId = insertMember("Rahul", email);

        String sql = """
                SELECT created_at
                FROM member
                WHERE id = ?
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, memberId);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());
                assertNotNull(result.getObject("created_at"));
            }
        }
    }

    /**
     * Verifies successful book insertion.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldInsertValidBook() throws SQLException {

        assertTrue(insertBook(5, 5) > 0);
    }

    /**
     * Verifies rejection of a null book title.
     */
    @Test
    void shouldRejectNullBookTitle() {

        SQLException exception = assertThrows(
                SQLException.class,
                () -> insertBook(
                        null, "Robert Martin", 5, 5));

        assertEquals("23502", exception.getSQLState());
    }

    /**
     * Verifies rejection of a null book author.
     */
    @Test
    void shouldRejectNullBookAuthor() {

        SQLException exception = assertThrows(
                SQLException.class,
                () -> insertBook(
                        "Clean Code", null, 5, 5));

        assertEquals("23502", exception.getSQLState());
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

        long memberId = insertMember("Rahul", email);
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

        long memberId = insertMember("Rahul", email);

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

        long memberId = insertMember("Rahul", email);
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
     * Verifies automatic borrowing timestamps.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldGenerateBorrowTimestamp() throws SQLException {

        long memberId = insertMember("Rahul", email);
        long bookId = insertBook(5, 4);
        long recordId = insertBorrowRecord(memberId, bookId);

        String sql = """
                SELECT borrowed_at
                FROM borrow_record
                WHERE id = ?
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, recordId);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());
                assertNotNull(result.getObject("borrowed_at"));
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

        long memberId = insertMember("Rahul", email);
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
     * Verifies acceptance of a valid return date.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldAllowValidReturnDate() throws SQLException {

        long memberId = insertMember("Rahul", email);
        long bookId = insertBook(5, 4);
        long recordId = insertBorrowRecord(memberId, bookId);

        String sql = """
                UPDATE borrow_record
                SET returned_at = borrowed_at + INTERVAL '1 day'
                WHERE id = ?
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, recordId);

            assertEquals(1, statement.executeUpdate());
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

        long memberId = insertMember("Rahul", email);
        long bookId = insertBook(5, 4);

        insertBorrowRecord(memberId, bookId);

        String sql = "DELETE FROM member WHERE id = ?";

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, memberId);

            SQLException exception = assertThrows(
                    SQLException.class,
                    statement::executeUpdate);

            assertTrue(
                    "23001".equals(exception.getSQLState())
                    || "23503".equals(exception.getSQLState()));
        }
    }

    /**
     * Verifies protection of book borrowing history.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldPreventDeletingBookWithBorrowHistory()
            throws SQLException {

        long memberId = insertMember("Rahul", email);
        long bookId = insertBook(5, 4);

        insertBorrowRecord(memberId, bookId);

        String sql = "DELETE FROM book WHERE id = ?";

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, bookId);

            SQLException exception = assertThrows(
                    SQLException.class,
                    statement::executeUpdate);

            assertTrue(
                    "23001".equals(exception.getSQLState())
                    || "23503".equals(exception.getSQLState()));
        }
    }

    /**
     * Verifies rejection of a null member foreign key.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectNullMemberForeignKey()
            throws SQLException {

        long bookId = insertBook(5, 5);

        String sql = """
                INSERT INTO borrow_record (member_id, book_id)
                VALUES (?, ?)
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setNull(1, Types.BIGINT);
            statement.setLong(2, bookId);

            SQLException exception = assertThrows(
                    SQLException.class,
                    statement::executeUpdate);

            assertEquals("23502", exception.getSQLState());
        }
    }

    /**
     * Verifies rejection of a null book foreign key.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectNullBookForeignKey()
            throws SQLException {

        long memberId = insertMember("Rahul", email);

        String sql = """
                INSERT INTO borrow_record (member_id, book_id)
                VALUES (?, ?)
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, memberId);
            statement.setNull(2, Types.BIGINT);

            SQLException exception = assertThrows(
                    SQLException.class,
                    statement::executeUpdate);

            assertEquals("23502", exception.getSQLState());
        }
    }
}
