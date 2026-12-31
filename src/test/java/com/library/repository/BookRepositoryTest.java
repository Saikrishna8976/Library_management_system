
package com.library.repository;

import com.library.config.DatabaseConnection;
import com.library.model.Book;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests book persistence operations.
 */
class BookRepositoryTest {

    private DatabaseConnection database;
    private BookRepository repository;
    private String title;

    /**
     * Initializes the book repository for testing.
     */
    @BeforeEach
    void setUp() {

        String url = System.getenv("TEST_DB_URL");
        String username = System.getenv("TEST_DB_USER");
        String password = System.getenv("TEST_DB_PASSWORD");

        assertEquals(
                "jdbc:postgresql://localhost:5432/library_test_db",
                url);

        assertEquals("library_test_user", username);

        database = new DatabaseConnection(
                url, username, password);

        repository = new BookRepository(database);

        title = "Test Book " + UUID.randomUUID();
    }

    /**
     * Removes book data created by the current test.
     *
     * @throws SQLException if cleanup fails
     */
    @AfterEach
    void tearDown() throws SQLException {

        if (database == null || title == null) {
            return;
        }

        String sql = "DELETE FROM book WHERE title = ?";

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, title);
            statement.executeUpdate();
        }
    }

    /**
     * Verifies successful book creation.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAddValidBook() throws SQLException {

        Book book = repository.addBook(
                title, "Robert Martin", 5);

        assertNotNull(book);
        assertTrue(book.getId() > 0);
        assertEquals(title, book.getTitle());
        assertEquals("Robert Martin", book.getAuthor());
        assertEquals(5, book.getTotalCopies());
    }

    /**
     * Verifies that a book is persisted in the database.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldPersistBookInDatabase() throws SQLException {

        Book book = repository.addBook(
                title, "Robert Martin", 5);

        String sql = """
                SELECT id, title, author,
                       total_copies, available_copies
                FROM book
                WHERE id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, book.getId());

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());
                assertEquals(book.getId(),
                        result.getLong("id"));
                assertEquals(title,
                        result.getString("title"));
                assertEquals("Robert Martin",
                        result.getString("author"));
                assertEquals(5,
                        result.getInt("total_copies"));
                assertEquals(5,
                        result.getInt("available_copies"));
            }
        }
    }

    /**
     * Verifies initial availability equals total copies.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldInitializeAvailableCopies() throws SQLException {

        Book book = repository.addBook(
                title, "Robert Martin", 10);

        assertEquals(
                book.getTotalCopies(),
                book.getAvailableCopies());
    }

    /**
     * Verifies that zero-copy books are allowed.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAllowZeroCopies() throws SQLException {

        Book book = repository.addBook(
                title, "Robert Martin", 0);

        assertEquals(0, book.getTotalCopies());
        assertEquals(0, book.getAvailableCopies());
    }

    /**
     * Verifies rejection of negative copy counts.
     */
    @Test
    void shouldRejectNegativeCopies() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addBook(
                        title, "Robert Martin", -1));
    }

    /**
     * Verifies rejection of a null book title.
     */
    @Test
    void shouldRejectNullTitle() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addBook(
                        null, "Robert Martin", 5));
    }

    /**
     * Verifies rejection of a blank book title.
     */
    @Test
    void shouldRejectBlankTitle() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addBook(
                        "   ", "Robert Martin", 5));
    }

    /**
     * Verifies rejection of a null author.
     */
    @Test
    void shouldRejectNullAuthor() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addBook(
                        title, null, 5));
    }

    /**
     * Verifies rejection of a blank author.
     */
    @Test
    void shouldRejectBlankAuthor() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addBook(
                        title, "   ", 5));
    }

    /**
     * Verifies handling of titles containing apostrophes.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAcceptTitleWithSpecialCharacters()
            throws SQLException {

        title = "Developer's Guide " + UUID.randomUUID();

        Book book = repository.addBook(
                title, "Robert Martin", 5);

        assertEquals(title, book.getTitle());
    }


    /**
     * Verifies an increase in total book copies.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldIncreaseBookCopies() throws SQLException {

        Book book = repository.addBook(title, "Robert Martin", 5);

        Book updated = repository.updateBookCopies(book.getId(), 8);

        assertEquals(8, updated.getTotalCopies());
        assertEquals(8, updated.getAvailableCopies());
    }

    /**
     * Verifies a decrease in total book copies.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldDecreaseBookCopies() throws SQLException {

        Book book = repository.addBook(title, "Robert Martin", 5);

        Book updated = repository.updateBookCopies(book.getId(), 3);

        assertEquals(3, updated.getTotalCopies());
        assertEquals(3, updated.getAvailableCopies());
    }

    /**
     * Verifies borrowed copies are preserved during an increase.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldPreserveBorrowedCopiesWhenIncreasing()
            throws SQLException {

        Book book = repository.addBook(title, "Robert Martin", 5);

        setAvailableCopies(book.getId(), 3);

        Book updated = repository.updateBookCopies(book.getId(), 8);

        assertEquals(8, updated.getTotalCopies());
        assertEquals(6, updated.getAvailableCopies());
    }

    /**
     * Verifies borrowed copies are preserved during a decrease.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldPreserveBorrowedCopiesWhenDecreasing()
            throws SQLException {

        Book book = repository.addBook(title, "Robert Martin", 5);

        setAvailableCopies(book.getId(), 3);

        Book updated = repository.updateBookCopies(book.getId(), 4);

        assertEquals(4, updated.getTotalCopies());
        assertEquals(2, updated.getAvailableCopies());
    }

    /**
     * Verifies inventory can equal the borrowed copy count.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldAllowTotalEqualToBorrowedCopies()
            throws SQLException {

        Book book = repository.addBook(title, "Robert Martin", 5);

        setAvailableCopies(book.getId(), 3);

        Book updated = repository.updateBookCopies(book.getId(), 2);

        assertEquals(2, updated.getTotalCopies());
        assertEquals(0, updated.getAvailableCopies());
    }

    /**
     * Verifies rejection of inventory below borrowed copies.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectTotalBelowBorrowedCopies()
            throws SQLException {

        Book book = repository.addBook(title, "Robert Martin", 5);

        setAvailableCopies(book.getId(), 3);

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.updateBookCopies(book.getId(), 1));

        String sql = """
                SELECT total_copies, available_copies
                FROM book
                WHERE id = ?
                """;

        try (Connection connection = database.getConnection();
            PreparedStatement statement =
                    connection.prepareStatement(sql)) {

            statement.setLong(1, book.getId());

            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals(5, result.getInt("total_copies"));
                assertEquals(3, result.getInt("available_copies"));
            }
        }
    }

    /**
     * Verifies rejection of negative inventory.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectNegativeUpdatedCopies()
            throws SQLException {

        Book book = repository.addBook(title, "Robert Martin", 5);

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.updateBookCopies(book.getId(), -1));
    }

    /**
     * Verifies rejection of a nonexistent book.
     */
    @Test
    void shouldRejectNonexistentBookUpdate() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.updateBookCopies(-1, 5));
    }

    /**
     * Verifies inventory can be reduced to zero.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldAllowReducingCopiesToZero()
            throws SQLException {

        Book book = repository.addBook(title, "Robert Martin", 5);

        Book updated = repository.updateBookCopies(book.getId(), 0);

        assertEquals(0, updated.getTotalCopies());
        assertEquals(0, updated.getAvailableCopies());
    }

    /**
     * Verifies updated inventory is persisted.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldPersistUpdatedCopies() throws SQLException {

        Book book = repository.addBook(title, "Robert Martin", 5);

        repository.updateBookCopies(book.getId(), 8);

        String sql = """
                SELECT total_copies, available_copies
                FROM book
                WHERE id = ?
                """;

        try (Connection connection = database.getConnection();
            PreparedStatement statement =
                    connection.prepareStatement(sql)) {

            statement.setLong(1, book.getId());

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());
                assertEquals(8, result.getInt("total_copies"));
                assertEquals(8, result.getInt("available_copies"));
            }
        }
    }


    /**
     * Simulates unavailable copies for inventory testing.
     *
     * @param bookId the book ID
     * @param availableCopies the available copies
     * @throws SQLException if the update fails
     */
    private void setAvailableCopies(long bookId, int availableCopies)
            throws SQLException {

        String sql = """
                UPDATE book
                SET available_copies = ?
                WHERE id = ?
                """;

        try (Connection connection = database.getConnection();
            PreparedStatement statement =
                    connection.prepareStatement(sql)) {

            statement.setInt(1, availableCopies);
            statement.setLong(2, bookId);

            assertEquals(1, statement.executeUpdate());
        }
    }
}
