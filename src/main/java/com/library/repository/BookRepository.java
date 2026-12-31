
package com.library.repository;

import com.library.config.DatabaseConnection;
import com.library.model.Book;
import com.library.util.MessageUtil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Manages book persistence operations.
 */
public class BookRepository {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(BookRepository.class);

    private static final String INSERT_BOOK = """
            INSERT INTO book
                (title, author, total_copies, available_copies)
            VALUES (?, ?, ?, ?)
            RETURNING id, title, author,
                      total_copies, available_copies
            """;

    private static final String UPDATE_BOOK_COPIES = """
            UPDATE book
            SET total_copies = ?,
                available_copies =
                    ? - (total_copies - available_copies)
            WHERE id = ?
              AND ? >= (total_copies - available_copies)
            RETURNING id, title, author,
                      total_copies, available_copies
            """;

    private static final String CHECK_BOOK_EXISTS = """
            SELECT 1
            FROM book
            WHERE id = ?
            """;

    private static final String SELECT_AVAILABLE_BOOKS = """
            SELECT id, title, author,
                   total_copies, available_copies
            FROM book
            WHERE available_copies > ?
            ORDER BY id ASC
            """;

    private final DatabaseConnection database;

    /**
     * Initializes the book repository.
     *
     * @param database the database connection provider
     * @throws NullPointerException if the provider is null
     */
    public BookRepository(DatabaseConnection database) {
        this.database = Objects.requireNonNull(database);
    }

    /**
     * Adds a book to the library inventory.
     *
     * @param title the book title
     * @param author the book author
     * @param totalCopies the total copies
     * @return the created book
     * @throws IllegalArgumentException if input is invalid
     * @throws SQLException if insertion fails
     */
    public Book addBook(
            String title, String author, int totalCopies)
            throws SQLException {
        
        LOGGER.debug(MessageUtil.getMessage("book.flow.start"));
        validateBook(title, author, totalCopies);
        LOGGER.debug(MessageUtil.getMessage("book.flow.validated"));

        Book book;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(INSERT_BOOK)) {

            statement.setString(1, title);
            statement.setString(2, author);
            statement.setInt(3, totalCopies);
            statement.setInt(4, totalCopies);

            try (ResultSet result = statement.executeQuery()) {

                if (!result.next()) {

                    throw new SQLException(
                            MessageUtil.getMessage(
                                    "book.add.failed"));
                }

                book = mapBook(result);
            }

        } catch (SQLException exception) {

            LOGGER.error("{} SQLSTATE: {}",
                    MessageUtil.getMessage("book.add.failed"),
                    exception.getSQLState());

            throw exception;
        }

        LOGGER.info("{} Book ID: {}, Total copies: {}",
                MessageUtil.getMessage("book.add.success"),
                book.getId(),
                book.getTotalCopies());

        return book;
    }

    /**
     * Updates total copies while preserving borrowed copies.
     *
     * @param bookId the book ID
     * @param newTotalCopies the new total copies
     * @return the updated book
     * @throws IllegalArgumentException if the update is invalid
     * @throws SQLException if the update fails
     */
    public Book updateBookCopies(
            long bookId, int newTotalCopies)
            throws SQLException {

        validateCopies(newTotalCopies);

        Book updatedBook = null;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(
                             UPDATE_BOOK_COPIES)) {

            statement.setInt(1, newTotalCopies);
            statement.setInt(2, newTotalCopies);
            statement.setLong(3, bookId);
            statement.setInt(4, newTotalCopies);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    updatedBook = mapBook(result);
                }
            }

            if (updatedBook == null) {

                String message;

                if (!bookExists(connection, bookId)) {

                    message = MessageUtil.getMessage(
                            "book.not.found");

                } else {

                    message = MessageUtil.getMessage(
                            "book.update.below.borrowed");
                }

                LOGGER.warn("{} Book ID: {}", message, bookId);

                throw new IllegalArgumentException(message);
            }

        } catch (SQLException exception) {

            LOGGER.error("{} Book ID: {}, SQLSTATE: {}",
                    MessageUtil.getMessage(
                            "book.update.failed"),
                    bookId,
                    exception.getSQLState());

            throw exception;
        }

        LOGGER.info("{} Book ID: {}, Total: {}, Available: {}",
                MessageUtil.getMessage("book.update.success"),
                updatedBook.getId(),
                updatedBook.getTotalCopies(),
                updatedBook.getAvailableCopies());

        return updatedBook;
    }

    /**
     * Retrieves all books with available copies.
     *
     * @return the available books
     * @throws SQLException if retrieval fails
     */
    public List<Book> viewAvailableBooks()
            throws SQLException {

        List<Book> books = new ArrayList<>();

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(
                             SELECT_AVAILABLE_BOOKS)) {

            statement.setInt(1, 0);

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {
                    books.add(mapBook(result));
                }
            }

        } catch (SQLException exception) {

            LOGGER.error("{} SQLSTATE: {}",
                    MessageUtil.getMessage(
                            "book.available.fetch.failed"),
                    exception.getSQLState());

            throw exception;
        }

        LOGGER.debug("{} Count: {}",
                MessageUtil.getMessage(
                        "book.available.fetch.success"),
                books.size());

        return books;
    }

    /**
     * Checks whether a book exists.
     *
     * @param connection the database connection
     * @param bookId the book ID
     * @return true if the book exists
     * @throws SQLException if retrieval fails
     */
    private boolean bookExists(
            Connection connection, long bookId)
            throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             CHECK_BOOK_EXISTS)) {

            statement.setLong(1, bookId);

            try (ResultSet result = statement.executeQuery()) {

                return result.next();
            }
        }
    }

    /**
     * Validates book registration details.
     *
     * @param title the book title
     * @param author the book author
     * @param totalCopies the total copies
     * @throws IllegalArgumentException if input is invalid
     */
    private void validateBook(
            String title, String author, int totalCopies) {

        if (title == null || title.isBlank()) {

            throw new IllegalArgumentException(
                    MessageUtil.getMessage(
                            "book.title.invalid"));
        }

        if (author == null || author.isBlank()) {

            throw new IllegalArgumentException(
                    MessageUtil.getMessage(
                            "book.author.invalid"));
        }

        validateCopies(totalCopies);
    }

    /**
     * Validates the book copy count.
     *
     * @param copies the number of copies
     * @throws IllegalArgumentException if copies are negative
     */
    private void validateCopies(int copies) {

        if (copies < 0) {

            throw new IllegalArgumentException(
                    MessageUtil.getMessage(
                            "book.copies.invalid"));
        }
    }

    /**
     * Maps a database row to a book object.
     *
     * @param result the database result set
     * @return the mapped book
     * @throws SQLException if reading the row fails
     */
    private Book mapBook(ResultSet result)
            throws SQLException {

        return new Book(
                result.getLong("id"),
                result.getString("title"),
                result.getString("author"),
                result.getInt("total_copies"),
                result.getInt("available_copies"));
    }
}
