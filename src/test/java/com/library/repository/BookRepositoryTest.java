
package com.library.repository;

import com.library.config.DatabaseConnection;
import com.library.model.Book;
import com.library.support.TestDatabase;
import com.library.util.MessageUtil;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests book persistence operations.
 */
class BookRepositoryTest {

    private DatabaseConnection database;
    private BookRepository repository;
    private String title;

    private final List<Long> bookIds = new ArrayList<>();

    /**
     * Initializes the book repository for testing.
     *
     * @throws SQLException if database verification fails
     */
    @BeforeEach
    void setUp() throws SQLException {

        database = TestDatabase.createProvider();
        repository = new BookRepository(database);

        title = "Test Book " + UUID.randomUUID();
    }

    /**
     * Removes book data created during testing.
     *
     * @throws SQLException if cleanup fails
     */
    @AfterEach
    void tearDown() throws SQLException {

        if (database == null) {
            return;
        }

        for (long bookId : bookIds) {
            TestDatabase.deleteBook(database, bookId);
        }

        if (title != null) {

            String sql = "DELETE FROM book WHERE title = ?";

            try (Connection connection = database.getConnection();
                 PreparedStatement statement =
                         connection.prepareStatement(sql)) {

                statement.setString(1, title);
                statement.executeUpdate();
            }
        }
    }

    /**
     * Creates and tracks a test book.
     *
     * @param title the book title
     * @param author the book author
     * @param copies the total copies
     * @return the created book
     * @throws SQLException if insertion fails
     */
    private Book createBook(
            String title, String author, int copies)
            throws SQLException {

        Book book = repository.addBook(title, author, copies);

        assertNotNull(book);

        bookIds.add(book.getId());

        return book;
    }

    /**
     * Creates a test book with default details.
     *
     * @param copies the total copies
     * @return the created book
     * @throws SQLException if insertion fails
     */
    private Book createBook(int copies) throws SQLException {

        return createBook(title, "Robert Martin", copies);
    }

    /**
     * Creates an additional uniquely named test book.
     *
     * @param copies the total copies
     * @return the created book
     * @throws SQLException if insertion fails
     */
    private Book createAdditionalBook(int copies)
            throws SQLException {

        return createBook(
                "Test Book " + UUID.randomUUID(),
                "Robert Martin",
                copies);
    }

    /**
     * Simulates unavailable copies for inventory testing.
     *
     * @param bookId the book ID
     * @param availableCopies the available copies
     * @throws SQLException if the update fails
     */
    private void setAvailableCopies(
            long bookId, int availableCopies)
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

    /**
     * Retrieves a persisted book directly from the database.
     *
     * @param bookId the book ID
     * @return the persisted book
     * @throws SQLException if retrieval fails
     */
    private Book findPersistedBook(long bookId)
            throws SQLException {

        String sql = """
                SELECT id, title, author,
                       total_copies, available_copies
                FROM book
                WHERE id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, bookId);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                return new Book(
                        result.getLong("id"),
                        result.getString("title"),
                        result.getString("author"),
                        result.getInt("total_copies"),
                        result.getInt("available_copies"));
            }
        }
    }

    /**
     * Verifies successful book creation.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAddValidBook() throws SQLException {

        Book book = createBook(5);

        assertTrue(book.getId() > 0);
        assertEquals(title, book.getTitle());
        assertEquals("Robert Martin", book.getAuthor());
        assertEquals(5, book.getTotalCopies());
        assertEquals(5, book.getAvailableCopies());
    }

    /**
     * Verifies that a book is persisted in the database.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldPersistBookInDatabase() throws SQLException {

        Book created = createBook(5);
        Book persisted = findPersistedBook(created.getId());

        assertEquals(created.getId(), persisted.getId());
        assertEquals(title, persisted.getTitle());
        assertEquals("Robert Martin", persisted.getAuthor());
        assertEquals(5, persisted.getTotalCopies());
        assertEquals(5, persisted.getAvailableCopies());
    }

    /**
     * Verifies initial availability equals total copies.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldInitializeAvailableCopies() throws SQLException {

        Book book = createBook(10);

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

        Book book = createBook(0);

        assertEquals(0, book.getTotalCopies());
        assertEquals(0, book.getAvailableCopies());
    }

    /**
     * Verifies rejection of negative copy counts.
     */
    @Test
    void shouldRejectNegativeCopies() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> repository.addBook(
                        title, "Robert Martin", -1));

        assertEquals(
                MessageUtil.getMessage("book.copies.invalid"),
                exception.getMessage());
    }

    /**
     * Verifies rejection of a null book title.
     */
    @Test
    void shouldRejectNullTitle() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> repository.addBook(
                        null, "Robert Martin", 5));

        assertEquals(
                MessageUtil.getMessage("book.title.invalid"),
                exception.getMessage());
    }

    /**
     * Verifies rejection of an empty book title.
     */
    @Test
    void shouldRejectEmptyTitle() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addBook(
                        "", "Robert Martin", 5));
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

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> repository.addBook(title, null, 5));

        assertEquals(
                MessageUtil.getMessage("book.author.invalid"),
                exception.getMessage());
    }

    /**
     * Verifies rejection of an empty author.
     */
    @Test
    void shouldRejectEmptyAuthor() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addBook(title, "", 5));
    }

    /**
     * Verifies rejection of a blank author.
     */
    @Test
    void shouldRejectBlankAuthor() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addBook(title, "   ", 5));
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

        Book book = createBook(5);

        assertEquals(title, book.getTitle());
        assertEquals(
                title,
                findPersistedBook(book.getId()).getTitle());
    }

    /**
     * Verifies handling of authors containing apostrophes.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAcceptAuthorWithSpecialCharacters()
            throws SQLException {

        Book book = createBook(title, "O'Connor", 5);

        assertEquals("O'Connor", book.getAuthor());
    }

    /**
     * Verifies handling of Unicode book titles.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAcceptUnicodeTitle() throws SQLException {

        title = "தமிழ் புத்தகம் " + UUID.randomUUID();

        Book book = createBook(5);

        assertEquals(title, book.getTitle());
    }

    /**
     * Verifies that books can have identical titles.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAllowDuplicateBookTitles() throws SQLException {

        Book first = createBook(title, "First Author", 5);
        Book second = createBook(title, "Second Author", 3);

        assertNotEquals(first.getId(), second.getId());
        assertEquals(first.getTitle(), second.getTitle());
    }

    /**
     * Verifies rejection of a null database provider.
     */
    @Test
    void shouldRejectNullDatabaseProvider() {

        assertThrows(
                NullPointerException.class,
                () -> new BookRepository(null));
    }

    /**
     * Verifies an increase in total book copies.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldIncreaseBookCopies() throws SQLException {

        Book book = createBook(5);

        Book updated =
                repository.updateBookCopies(book.getId(), 8);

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

        Book book = createBook(5);

        Book updated =
                repository.updateBookCopies(book.getId(), 3);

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

        Book book = createBook(5);

        setAvailableCopies(book.getId(), 3);

        Book updated =
                repository.updateBookCopies(book.getId(), 8);

        assertEquals(8, updated.getTotalCopies());
        assertEquals(6, updated.getAvailableCopies());

        assertEquals(
                2,
                updated.getTotalCopies()
                        - updated.getAvailableCopies());
    }

    /**
     * Verifies borrowed copies are preserved during a decrease.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldPreserveBorrowedCopiesWhenDecreasing()
            throws SQLException {

        Book book = createBook(5);

        setAvailableCopies(book.getId(), 3);

        Book updated =
                repository.updateBookCopies(book.getId(), 4);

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

        Book book = createBook(5);

        setAvailableCopies(book.getId(), 3);

        Book updated =
                repository.updateBookCopies(book.getId(), 2);

        assertEquals(2, updated.getTotalCopies());
        assertEquals(0, updated.getAvailableCopies());
    }

    /**
     * Verifies rejection of inventory below borrowed copies.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldRejectTotalBelowBorrowedCopies()
            throws SQLException {

        Book book = createBook(5);

        setAvailableCopies(book.getId(), 3);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> repository.updateBookCopies(
                        book.getId(), 1));

        assertEquals(
                MessageUtil.getMessage(
                        "book.update.below.borrowed"),
                exception.getMessage());

        Book persisted = findPersistedBook(book.getId());

        assertEquals(5, persisted.getTotalCopies());
        assertEquals(3, persisted.getAvailableCopies());
    }

    /**
     * Verifies rejection of negative inventory.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldRejectNegativeUpdatedCopies()
            throws SQLException {

        Book book = createBook(5);

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.updateBookCopies(
                        book.getId(), -1));

        Book persisted = findPersistedBook(book.getId());

        assertEquals(5, persisted.getTotalCopies());
        assertEquals(5, persisted.getAvailableCopies());
    }

    /**
     * Verifies rejection of a nonexistent book.
     */
    @Test
    void shouldRejectNonexistentBookUpdate() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> repository.updateBookCopies(-1, 5));

        assertEquals(
                MessageUtil.getMessage("book.not.found"),
                exception.getMessage());
    }

    /**
     * Verifies inventory can be reduced to zero.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldAllowReducingCopiesToZero()
            throws SQLException {

        Book book = createBook(5);

        Book updated =
                repository.updateBookCopies(book.getId(), 0);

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

        Book book = createBook(5);

        repository.updateBookCopies(book.getId(), 8);

        Book persisted = findPersistedBook(book.getId());

        assertEquals(8, persisted.getTotalCopies());
        assertEquals(8, persisted.getAvailableCopies());
    }

    /**
     * Verifies updating inventory to its existing quantity.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldAllowUnchangedTotalCopies()
            throws SQLException {

        Book book = createBook(5);

        setAvailableCopies(book.getId(), 3);

        Book updated =
                repository.updateBookCopies(book.getId(), 5);

        assertEquals(5, updated.getTotalCopies());
        assertEquals(3, updated.getAvailableCopies());
    }

    /**
     * Verifies inventory can increase from zero.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldIncreaseInventoryFromZero()
            throws SQLException {

        Book book = createBook(0);

        Book updated =
                repository.updateBookCopies(book.getId(), 5);

        assertEquals(5, updated.getTotalCopies());
        assertEquals(5, updated.getAvailableCopies());
    }

    /**
     * Verifies inventory updates preserve book details.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldPreserveBookDetailsDuringUpdate()
            throws SQLException {

        Book book = createBook(5);

        Book updated =
                repository.updateBookCopies(book.getId(), 10);

        assertEquals(book.getId(), updated.getId());
        assertEquals(book.getTitle(), updated.getTitle());
        assertEquals(book.getAuthor(), updated.getAuthor());
    }

    /**
     * Verifies that available books are included.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldIncludeAvailableBooks() throws SQLException {

        Book book = createBook(5);

        List<Book> books = repository.viewAvailableBooks();

        assertTrue(books.stream()
                .anyMatch(item ->
                        item.getId() == book.getId()));
    }

    /**
     * Verifies that unavailable books are excluded.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldExcludeUnavailableBooks() throws SQLException {

        Book book = createBook(0);

        List<Book> books = repository.viewAvailableBooks();

        assertFalse(books.stream()
                .anyMatch(item ->
                        item.getId() == book.getId()));
    }

    /**
     * Verifies retrieval of multiple available books.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldReturnMultipleAvailableBooks()
            throws SQLException {

        Book first = createAdditionalBook(5);
        Book second = createAdditionalBook(3);
        Book third = createAdditionalBook(0);

        List<Long> ids = repository.viewAvailableBooks()
                .stream()
                .map(Book::getId)
                .toList();

        assertTrue(ids.contains(first.getId()));
        assertTrue(ids.contains(second.getId()));
        assertFalse(ids.contains(third.getId()));
    }

    /**
     * Verifies an empty result when no books are available.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldReturnEmptyListWhenNoBooksAvailable()
            throws SQLException {

        String sql = """
                SELECT COUNT(*)
                FROM book
                WHERE available_copies > ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, 0);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                assertEquals(
                        0L,
                        result.getLong(1),
                        "Test database must contain no available books");
            }
        }

        createBook(0);

        List<Book> books = repository.viewAvailableBooks();

        assertNotNull(books);
        assertTrue(books.isEmpty());
    }

    /**
     * Verifies correct mapping of available book details.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldMapAvailableBookDetails() throws SQLException {

        Book created = createBook(5);

        setAvailableCopies(created.getId(), 3);

        Book retrieved = repository.viewAvailableBooks()
                .stream()
                .filter(book ->
                        book.getId() == created.getId())
                .findFirst()
                .orElseThrow();

        assertEquals(created.getId(), retrieved.getId());
        assertEquals(title, retrieved.getTitle());
        assertEquals("Robert Martin", retrieved.getAuthor());
        assertEquals(5, retrieved.getTotalCopies());
        assertEquals(3, retrieved.getAvailableCopies());
    }

    /**
     * Verifies that available books are sorted by ID.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldReturnBooksOrderedById() throws SQLException {

        createAdditionalBook(5);
        createAdditionalBook(3);
        createAdditionalBook(2);

        List<Long> ids = repository.viewAvailableBooks()
                .stream()
                .map(Book::getId)
                .toList();

        List<Long> sortedIds = ids.stream()
                .sorted()
                .toList();

        assertEquals(sortedIds, ids);
    }

    /**
     * Verifies that retrieved books have positive availability.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldReturnOnlyPositiveAvailability()
            throws SQLException {

        createAdditionalBook(5);
        createAdditionalBook(0);
        createAdditionalBook(2);

        List<Book> books = repository.viewAvailableBooks();

        assertFalse(books.isEmpty());

        assertTrue(books.stream()
                .allMatch(book ->
                        book.getAvailableCopies() > 0));
    }

    /**
     * Verifies availability after increasing inventory.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldIncludeBookAfterIncreasingInventory()
            throws SQLException {

        Book book = createBook(0);

        repository.updateBookCopies(book.getId(), 5);

        assertTrue(repository.viewAvailableBooks()
                .stream()
                .anyMatch(item ->
                        item.getId() == book.getId()));
    }

    /**
     * Verifies exclusion after reducing inventory to zero.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldExcludeBookAfterReducingInventoryToZero()
            throws SQLException {

        Book book = createBook(5);

        repository.updateBookCopies(book.getId(), 0);

        assertFalse(repository.viewAvailableBooks()
                .stream()
                .anyMatch(item ->
                        item.getId() == book.getId()));
    }
}
