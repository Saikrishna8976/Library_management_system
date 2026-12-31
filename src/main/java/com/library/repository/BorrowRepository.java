
package com.library.repository;

import com.library.config.DatabaseConnection;
import com.library.dto.BookBorrowStatistics;
import com.library.dto.BorrowHistory;
import com.library.exception.BorrowException;
import com.library.model.BorrowRecord;
import com.library.util.MessageUtil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.time.OffsetDateTime;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Manages transactional borrowing and borrowing history.
 */
public class BorrowRepository {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(BorrowRepository.class);

    private static final int MAX_ACTIVE_BORROWS = 3;

    private static final int TOP_BOOK_LIMIT = 3;

    private static final String LOCK_MEMBER = """
            SELECT id
            FROM member
            WHERE id = ?
            FOR UPDATE
            """;

    private static final String LOCK_BOOK = """
            SELECT available_copies
            FROM book
            WHERE id = ?
            FOR UPDATE
            """;

    private static final String COUNT_ACTIVE_BORROWS = """
            SELECT COUNT(*)
            FROM borrow_record
            WHERE member_id = ?
              AND returned_at IS NULL
            """;

    private static final String INSERT_BORROW_RECORD = """
            INSERT INTO borrow_record (member_id, book_id)
            VALUES (?, ?)
            RETURNING id, member_id, book_id,
                      borrowed_at, returned_at
            """;

    private static final String DECREASE_AVAILABLE_COPIES = """
            UPDATE book
            SET available_copies = available_copies - 1
            WHERE id = ?
              AND available_copies > 0
            """;

    private static final String INCREASE_AVAILABLE_COPIES = """
            UPDATE book
            SET available_copies = available_copies + 1
            WHERE id = ?
              AND available_copies < total_copies
            """;

    private static final String SELECT_BORROW_RECORD = """
            SELECT id, member_id, book_id,
                   borrowed_at, returned_at
            FROM borrow_record
            WHERE id = ?
            """;

    private static final String LOCK_BORROW_RECORD = """
            SELECT id, member_id, book_id,
                   borrowed_at, returned_at
            FROM borrow_record
            WHERE id = ?
            FOR UPDATE
            """;

    private static final String RETURN_BORROW_RECORD = """
            UPDATE borrow_record
            SET returned_at =
                GREATEST(clock_timestamp(), borrowed_at)
            WHERE id = ?
              AND returned_at IS NULL
            RETURNING id, member_id, book_id,
                      borrowed_at, returned_at
            """;

    private static final String SELECT_BORROW_HISTORY = """
            SELECT br.id AS borrow_record_id,
                   m.id AS member_id,
                   m.name AS member_name,
                   b.id AS book_id,
                   b.title AS book_title,
                   br.borrowed_at,
                   br.returned_at
            FROM borrow_record br
            INNER JOIN member m
                ON br.member_id = m.id
            INNER JOIN book b
                ON br.book_id = b.id
            WHERE br.member_id = ?
            ORDER BY br.borrowed_at DESC, br.id DESC
            """;

    private static final String SELECT_TOP_BORROWED_BOOKS = """
            SELECT b.id AS book_id,
                   b.title AS book_title,
                   b.author,
                   COUNT(br.id) AS borrow_count
            FROM book b
            INNER JOIN borrow_record br
                ON b.id = br.book_id
            GROUP BY b.id, b.title, b.author
            ORDER BY borrow_count DESC, b.id ASC
            LIMIT ?
            """;

    private final DatabaseConnection database;

    /**
     * Initializes the borrowing repository.
     *
     * @param database the database connection provider
     * @throws NullPointerException if the provider is null
     */
    public BorrowRepository(DatabaseConnection database) {
        this.database = Objects.requireNonNull(database);
    }

    /**
     * Borrows a book within an atomic transaction.
     *
     * @param memberId the member ID
     * @param bookId the book ID
     * @return the created borrowing record
     * @throws BorrowException if a business rule is violated
     * @throws SQLException if a database operation fails
     */
    public BorrowRecord borrowBook(long memberId, long bookId)
            throws SQLException, BorrowException {

        BorrowRecord record;

        String successMessage =
                MessageUtil.getMessage("borrow.success");

        try (Connection connection = database.getConnection()) {

            connection.setTransactionIsolation(
                    Connection.TRANSACTION_READ_COMMITTED);

            connection.setAutoCommit(false);

            try {

                // Lock the member before locking the book.
                lockMember(connection, memberId);

                int availableCopies =
                        lockBook(connection, bookId);

                if (availableCopies <= 0) {

                    throw new BorrowException(
                            MessageUtil.getMessage(
                                    "book.unavailable"));
                }

                long activeBorrows =
                        countActiveBorrows(
                                connection, memberId);

                if (activeBorrows >= MAX_ACTIVE_BORROWS) {

                    throw new BorrowException(
                            MessageUtil.getMessage(
                                    "borrow.limit.exceeded"));
                }

                // Insert the borrowing record.
                record = insertBorrowRecord(
                        connection, memberId, bookId);

                // Update inventory using the same connection.
                decreaseAvailableCopies(
                        connection, bookId);

                // Commit both changes together.
                connection.commit();

            } catch (BorrowException exception) {

                rollbackTransaction(connection, exception);

                LOGGER.warn("{} Member ID: {}, Book ID: {}",
                        exception.getMessage(),
                        memberId,
                        bookId);

                throw exception;

            } catch (SQLException | RuntimeException exception) {

                rollbackTransaction(connection, exception);

                throw exception;
            }

        } catch (SQLException exception) {

            LOGGER.error(
                    "{} Member ID: {}, Book ID: {}, SQLSTATE: {}",
                    MessageUtil.getMessage("borrow.failed"),
                    memberId,
                    bookId,
                    exception.getSQLState());

            throw exception;
        }

        LOGGER.info(
                "{} Record ID: {}, Member ID: {}, Book ID: {}",
                successMessage,
                record.getId(),
                memberId,
                bookId);

        return record;
    }

    /**
     * Returns a borrowed book within an atomic transaction.
     *
     * @param recordId the borrowing record ID
     * @return the updated borrowing record
     * @throws BorrowException if a business rule is violated
     * @throws SQLException if a database operation fails
     */
    public BorrowRecord returnBook(long recordId)
            throws SQLException, BorrowException {

        BorrowRecord returnedRecord;

        String successMessage =
                MessageUtil.getMessage("borrow.return.success");

        try (Connection connection = database.getConnection()) {

            connection.setTransactionIsolation(
                    Connection.TRANSACTION_READ_COMMITTED);

            connection.setAutoCommit(false);

            try {

                // Read the record to identify its member and book.
                BorrowRecord existingRecord =
                        findBorrowRecord(
                                connection, recordId, false);

                // Maintain the same lock order as borrowing.
                lockMember(
                        connection,
                        existingRecord.getMemberId());

                lockBook(
                        connection,
                        existingRecord.getBookId());

                // Re-read the record under a row-level lock.
                BorrowRecord lockedRecord =
                        findBorrowRecord(
                                connection, recordId, true);

                if (!lockedRecord.isActive()) {

                    throw new BorrowException(
                            MessageUtil.getMessage(
                                    "borrow.already.returned"));
                }

                // Mark the borrowing record as returned.
                returnedRecord =
                        markBorrowRecordReturned(
                                connection, recordId);

                // Restore the available copy.
                increaseAvailableCopies(
                        connection,
                        lockedRecord.getBookId());

                // Commit both changes together.
                connection.commit();

            } catch (BorrowException exception) {

                rollbackTransaction(connection, exception);

                LOGGER.warn("{} Record ID: {}",
                        exception.getMessage(),
                        recordId);

                throw exception;

            } catch (SQLException | RuntimeException exception) {

                rollbackTransaction(connection, exception);

                throw exception;
            }

        } catch (SQLException exception) {

            LOGGER.error("{} Record ID: {}, SQLSTATE: {}",
                    MessageUtil.getMessage(
                            "borrow.return.failed"),
                    recordId,
                    exception.getSQLState());

            throw exception;
        }

        LOGGER.info("{} Record ID: {}, Book ID: {}",
                successMessage,
                returnedRecord.getId(),
                returnedRecord.getBookId());

        return returnedRecord;
    }

    /**
     * Retrieves borrowing history for a member.
     *
     * @param memberId the member ID
     * @return the borrowing history
     * @throws SQLException if retrieval fails
     */
    public List<BorrowHistory> viewBorrowHistoryByMember(
            long memberId) throws SQLException {

        List<BorrowHistory> history = new ArrayList<>();

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(
                             SELECT_BORROW_HISTORY)) {

            statement.setLong(1, memberId);

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    history.add(mapBorrowHistory(result));
                }
            }

        } catch (SQLException exception) {

            LOGGER.error("{} Member ID: {}, SQLSTATE: {}",
                    MessageUtil.getMessage(
                            "borrow.history.fetch.failed"),
                    memberId,
                    exception.getSQLState());

            throw exception;
        }

        LOGGER.debug("{} Member ID: {}, Count: {}",
                MessageUtil.getMessage(
                        "borrow.history.fetch.success"),
                memberId,
                history.size());

        return history;
    }

    /**
     * Retrieves the three most borrowed books.
     *
     * @return the top borrowing statistics
     * @throws SQLException if retrieval fails
     */
    public List<BookBorrowStatistics>
            getTopThreeMostBorrowedBooks()
            throws SQLException {

        List<BookBorrowStatistics> statistics =
                new ArrayList<>();

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(
                             SELECT_TOP_BORROWED_BOOKS)) {

            statement.setInt(1, TOP_BOOK_LIMIT);

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    statistics.add(
                            mapBookBorrowStatistics(result));
                }
            }

        } catch (SQLException exception) {

            LOGGER.error("{} SQLSTATE: {}",
                    MessageUtil.getMessage(
                            "borrow.statistics.fetch.failed"),
                    exception.getSQLState());

            throw exception;
        }

        LOGGER.debug("{} Count: {}",
                MessageUtil.getMessage(
                        "borrow.statistics.fetch.success"),
                statistics.size());

        return statistics;
    }

    /**
     * Locks a member row for transactional operations.
     *
     * @param connection the transaction connection
     * @param memberId the member ID
     * @throws BorrowException if the member does not exist
     * @throws SQLException if locking fails
     */
    private void lockMember(
            Connection connection, long memberId)
            throws SQLException, BorrowException {

        try (PreparedStatement statement =
                     connection.prepareStatement(LOCK_MEMBER)) {

            statement.setLong(1, memberId);

            try (ResultSet result = statement.executeQuery()) {

                if (!result.next()) {

                    throw new BorrowException(
                            MessageUtil.getMessage(
                                    "member.not.found"));
                }
            }
        }
    }

    /**
     * Locks a book row and retrieves its availability.
     *
     * @param connection the transaction connection
     * @param bookId the book ID
     * @return the available copy count
     * @throws BorrowException if the book does not exist
     * @throws SQLException if locking fails
     */
    private int lockBook(
            Connection connection, long bookId)
            throws SQLException, BorrowException {

        try (PreparedStatement statement =
                     connection.prepareStatement(LOCK_BOOK)) {

            statement.setLong(1, bookId);

            try (ResultSet result = statement.executeQuery()) {

                if (!result.next()) {

                    throw new BorrowException(
                            MessageUtil.getMessage(
                                    "book.not.found"));
                }

                return result.getInt("available_copies");
            }
        }
    }

    /**
     * Counts active borrowing records for a member.
     *
     * @param connection the transaction connection
     * @param memberId the member ID
     * @return the active borrowing count
     * @throws SQLException if retrieval fails
     */
    private long countActiveBorrows(
            Connection connection, long memberId)
            throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             COUNT_ACTIVE_BORROWS)) {

            statement.setLong(1, memberId);

            try (ResultSet result = statement.executeQuery()) {

                if (!result.next()) {

                    throw new SQLException(
                            MessageUtil.getMessage(
                                    "borrow.count.failed"));
                }

                return result.getLong(1);
            }
        }
    }

    /**
     * Inserts a borrowing record using the current transaction.
     *
     * @param connection the transaction connection
     * @param memberId the member ID
     * @param bookId the book ID
     * @return the created borrowing record
     * @throws SQLException if insertion fails
     */
    private BorrowRecord insertBorrowRecord(
            Connection connection,
            long memberId,
            long bookId)
            throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             INSERT_BORROW_RECORD)) {

            statement.setLong(1, memberId);
            statement.setLong(2, bookId);

            try (ResultSet result = statement.executeQuery()) {

                if (!result.next()) {

                    throw new SQLException(
                            MessageUtil.getMessage(
                                    "borrow.insert.failed"));
                }

                return mapBorrowRecord(result);
            }
        }
    }

    /**
     * Decreases book availability by one.
     *
     * @param connection the transaction connection
     * @param bookId the book ID
     * @throws SQLException if the update fails
     */
    private void decreaseAvailableCopies(
            Connection connection, long bookId)
            throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             DECREASE_AVAILABLE_COPIES)) {

            statement.setLong(1, bookId);

            int updatedRows = statement.executeUpdate();

            if (updatedRows != 1) {

                throw new SQLException(
                        MessageUtil.getMessage(
                                "borrow.inventory.decrease.failed"));
            }
        }
    }

    /**
     * Increases book availability by one.
     *
     * @param connection the transaction connection
     * @param bookId the book ID
     * @throws SQLException if the update fails
     */
    private void increaseAvailableCopies(
            Connection connection, long bookId)
            throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             INCREASE_AVAILABLE_COPIES)) {

            statement.setLong(1, bookId);

            int updatedRows = statement.executeUpdate();

            if (updatedRows != 1) {

                throw new SQLException(
                        MessageUtil.getMessage(
                                "borrow.inventory.increase.failed"));
            }
        }
    }

    /**
     * Retrieves a borrowing record with optional row locking.
     *
     * @param connection the transaction connection
     * @param recordId the borrowing record ID
     * @param lock whether to acquire a row lock
     * @return the borrowing record
     * @throws BorrowException if the record does not exist
     * @throws SQLException if retrieval fails
     */
    private BorrowRecord findBorrowRecord(
            Connection connection,
            long recordId,
            boolean lock)
            throws SQLException, BorrowException {

        String sql = lock
                ? LOCK_BORROW_RECORD
                : SELECT_BORROW_RECORD;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, recordId);

            try (ResultSet result = statement.executeQuery()) {

                if (!result.next()) {

                    throw new BorrowException(
                            MessageUtil.getMessage(
                                    "borrow.not.found"));
                }

                return mapBorrowRecord(result);
            }
        }
    }

    /**
     * Marks a borrowing record as returned.
     *
     * @param connection the transaction connection
     * @param recordId the borrowing record ID
     * @return the updated borrowing record
     * @throws SQLException if the update fails
     */
    private BorrowRecord markBorrowRecordReturned(
            Connection connection, long recordId)
            throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             RETURN_BORROW_RECORD)) {

            statement.setLong(1, recordId);

            try (ResultSet result = statement.executeQuery()) {

                if (!result.next()) {

                    throw new SQLException(
                            MessageUtil.getMessage(
                                    "borrow.return.failed"));
                }

                return mapBorrowRecord(result);
            }
        }
    }

    /**
     * Rolls back a transaction while preserving the original error.
     *
     * @param connection the transaction connection
     * @param originalException the original operation failure
     */
    private void rollbackTransaction(
            Connection connection,
            Throwable originalException) {

        try {

            connection.rollback();

            LOGGER.debug(MessageUtil.getMessage(
                    "database.transaction.rollback.success"));

        } catch (SQLException rollbackException) {

            originalException.addSuppressed(
                    rollbackException);

            LOGGER.error("{} SQLSTATE: {}",
                    MessageUtil.getMessage(
                            "database.transaction.rollback.failed"),
                    rollbackException.getSQLState());
        }
    }

    /**
     * Maps a database row to a borrowing record.
     *
     * @param result the database result set
     * @return the mapped borrowing record
     * @throws SQLException if reading the row fails
     */
    private BorrowRecord mapBorrowRecord(ResultSet result)
            throws SQLException {

        return new BorrowRecord(
                result.getLong("id"),
                result.getLong("member_id"),
                result.getLong("book_id"),
                result.getObject(
                        "borrowed_at", OffsetDateTime.class),
                result.getObject(
                        "returned_at", OffsetDateTime.class));
    }

    /**
     * Maps a database row to a borrowing history entry.
     *
     * @param result the database result set
     * @return the mapped borrowing history
     * @throws SQLException if reading the row fails
     */
    private BorrowHistory mapBorrowHistory(ResultSet result)
            throws SQLException {

        return new BorrowHistory(
                result.getLong("borrow_record_id"),
                result.getLong("member_id"),
                result.getString("member_name"),
                result.getLong("book_id"),
                result.getString("book_title"),
                result.getObject(
                        "borrowed_at", OffsetDateTime.class),
                result.getObject(
                        "returned_at", OffsetDateTime.class));
    }

    /**
     * Maps a database row to book borrowing statistics.
     *
     * @param result the database result set
     * @return the mapped borrowing statistics
     * @throws SQLException if reading the row fails
     */
    private BookBorrowStatistics mapBookBorrowStatistics(
            ResultSet result) throws SQLException {

        return new BookBorrowStatistics(
                result.getLong("book_id"),
                result.getString("book_title"),
                result.getString("author"),
                result.getLong("borrow_count"));
    }
}
