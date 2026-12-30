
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
     * @param totalCopies the total number of copies
     * @return the created book
     * @throws IllegalArgumentException if input is invalid
     * @throws SQLException if insertion fails
     */
    public Book addBook(String title, String author,
                        int totalCopies) throws SQLException {

        validateBook(title, author, totalCopies);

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
     * Validates book registration details.
     *
     * @param title the book title
     * @param author the book author
     * @param totalCopies the total number of copies
     * @throws IllegalArgumentException if input is invalid
     */
    private void validateBook(String title, String author,
                              int totalCopies) {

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

        if (totalCopies < 0) {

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
