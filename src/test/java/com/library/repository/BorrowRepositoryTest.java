
package com.library.repository;

import com.library.config.DatabaseConnection;
import com.library.dto.BorrowHistory;
import com.library.dto.BookBorrowStatistics;
import com.library.model.Member;
import com.library.model.Book;
import com.library.support.TestDatabase;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests borrowing history and statistics retrieval.
 */
class BorrowRepositoryTest {

    private DatabaseConnection database;
    private MemberRepository memberRepository;
    private BookRepository bookRepository;
    private BorrowRepository borrowRepository;

    private final List<Long> memberIds = new ArrayList<>();
    private final List<Long> bookIds = new ArrayList<>();

    /**
     * Initializes repositories for testing.
     *
     * @throws SQLException if database verification fails
     */
    @BeforeEach
    void setUp() throws SQLException {

        database = TestDatabase.createProvider();

        memberRepository = new MemberRepository(database);
        bookRepository = new BookRepository(database);
        borrowRepository = new BorrowRepository(database);
    }

    /**
     * Removes borrowing records and related test data.
     *
     * @throws SQLException if cleanup fails
     */
    @AfterEach
    void tearDown() throws SQLException {

        if (database == null) {
            return;
        }

        for (long memberId : memberIds) {
            TestDatabase.deleteBorrowRecordsByMember(
                    database, memberId);
        }

        for (long memberId : memberIds) {
            TestDatabase.deleteMember(database, memberId);
        }

        for (long bookId : bookIds) {
            TestDatabase.deleteBook(database, bookId);
        }
    }

    /**
     * Creates and tracks a test member.
     *
     * @param name the member name
     * @return the created member
     * @throws SQLException if insertion fails
     */
    private Member createMember(String name)
            throws SQLException {

        Member member = memberRepository.addMember(
                name,
                UUID.randomUUID() + "@example.com");

        memberIds.add(member.getId());

        return member;
    }

    /**
     * Creates and tracks a test book.
     *
     * @param title the book title
     * @return the created book
     * @throws SQLException if insertion fails
     */
    private Book createBook(String title)
            throws SQLException {

        Book book = bookRepository.addBook(
                title + " " + UUID.randomUUID(),
                "Robert Martin",
                20);

        bookIds.add(book.getId());

        return book;
    }

    /**
     * Inserts a borrowing record for query testing.
     *
     * @param memberId the member ID
     * @param bookId the book ID
     * @param borrowedAt the borrowing timestamp
     * @param returnedAt the return timestamp
     * @return the borrowing record ID
     * @throws SQLException if insertion fails
     */
    private long insertBorrowRecord(
            long memberId,
            long bookId,
            OffsetDateTime borrowedAt,
            OffsetDateTime returnedAt)
            throws SQLException {

        String sql = """
                INSERT INTO borrow_record
                    (member_id, book_id, borrowed_at, returned_at)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """;

        try (Connection connection = database.getConnection()) {

            connection.setAutoCommit(false);

            try {

                long recordId;

                try (PreparedStatement statement =
                             connection.prepareStatement(sql)) {

                    statement.setLong(1, memberId);
                    statement.setLong(2, bookId);
                    statement.setObject(3, borrowedAt);
                    statement.setObject(4, returnedAt,
                            java.sql.Types.TIMESTAMP_WITH_TIMEZONE);

                    try (ResultSet result =
                                 statement.executeQuery()) {

                        assertTrue(result.next());

                        recordId = result.getLong("id");
                    }
                }

                if (returnedAt == null) {

                    String updateSql = """
                            UPDATE book
                            SET available_copies =
                                available_copies - 1
                            WHERE id = ?
                              AND available_copies > 0
                            """;

                    try (PreparedStatement statement =
                                 connection.prepareStatement(
                                         updateSql)) {

                        statement.setLong(1, bookId);

                        assertEquals(
                                1, statement.executeUpdate());
                    }
                }

                connection.commit();

                return recordId;

            } catch (SQLException | RuntimeException
                     | AssertionError exception) {

                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }
        }
    }

    /**
     * Inserts a completed borrowing record.
     *
     * @param memberId the member ID
     * @param bookId the book ID
     * @throws SQLException if insertion fails
     */
    private void insertReturnedBorrow(
            long memberId, long bookId)
            throws SQLException {

        OffsetDateTime borrowedAt =
                OffsetDateTime.now(ZoneOffset.UTC).minusDays(2);

        insertBorrowRecord(
                memberId,
                bookId,
                borrowedAt,
                borrowedAt.plusDays(1));
    }

    /**
     * Verifies that an empty history is returned.
     *
     * @throws SQLException if retrieval fails
     */
    @Test
    void shouldReturnEmptyBorrowHistory()
            throws SQLException {

        Member member = createMember("Rahul");

        List<BorrowHistory> history =
                borrowRepository.viewBorrowHistoryByMember(
                        member.getId());

        assertNotNull(history);
        assertTrue(history.isEmpty());
    }

    /**
     * Verifies retrieval of borrowing history.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldRetrieveBorrowHistory() throws SQLException {

        Member member = createMember("Rahul");
        Book book = createBook("Clean Code");

        OffsetDateTime borrowedAt =
                OffsetDateTime.now(ZoneOffset.UTC)
                        .minusDays(1)
                        .withNano(0);

        long recordId = insertBorrowRecord(
                member.getId(),
                book.getId(),
                borrowedAt,
                null);

        List<BorrowHistory> history =
                borrowRepository.viewBorrowHistoryByMember(
                        member.getId());

        assertEquals(1, history.size());

        BorrowHistory record = history.get(0);

        assertEquals(recordId, record.getBorrowRecordId());
        assertEquals(member.getId(), record.getMemberId());
        assertEquals(member.getName(), record.getMemberName());
        assertEquals(book.getId(), record.getBookId());
        assertEquals(book.getTitle(), record.getBookTitle());

        assertEquals(
                borrowedAt.toInstant(),
                record.getBorrowedAt().toInstant());

        assertNull(record.getReturnedAt());
    }

    /**
     * Verifies retrieval of completed borrowing records.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldRetrieveReturnedBookHistory()
            throws SQLException {

        Member member = createMember("Rahul");
        Book book = createBook("Clean Code");

        OffsetDateTime borrowedAt =
                OffsetDateTime.now(ZoneOffset.UTC)
                        .minusDays(2)
                        .withNano(0);

        OffsetDateTime returnedAt =
                borrowedAt.plusDays(1);

        insertBorrowRecord(
                member.getId(),
                book.getId(),
                borrowedAt,
                returnedAt);

        List<BorrowHistory> history =
                borrowRepository.viewBorrowHistoryByMember(
                        member.getId());

        assertEquals(1, history.size());

        assertNotNull(history.get(0).getReturnedAt());

        assertEquals(
                returnedAt.toInstant(),
                history.get(0).getReturnedAt().toInstant());
    }

    /**
     * Verifies retrieval of multiple borrowing records.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldRetrieveMultipleBorrowRecords()
            throws SQLException {

        Member member = createMember("Rahul");

        Book first = createBook("Clean Code");
        Book second = createBook("Effective Java");

        OffsetDateTime now =
                OffsetDateTime.now(ZoneOffset.UTC);

        insertBorrowRecord(
                member.getId(),
                first.getId(),
                now.minusDays(2),
                now.minusDays(1));

        insertBorrowRecord(
                member.getId(),
                second.getId(),
                now,
                null);

        List<BorrowHistory> history =
                borrowRepository.viewBorrowHistoryByMember(
                        member.getId());

        assertEquals(2, history.size());

        assertTrue(history.stream()
                .anyMatch(record ->
                        record.getBookId() == first.getId()));

        assertTrue(history.stream()
                .anyMatch(record ->
                        record.getBookId() == second.getId()));
    }

    /**
     * Verifies filtering by the requested member.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldExcludeOtherMembersHistory()
            throws SQLException {

        Member first = createMember("Rahul");
        Member second = createMember("Priya");

        Book book = createBook("Clean Code");

        insertReturnedBorrow(first.getId(), book.getId());
        insertReturnedBorrow(second.getId(), book.getId());

        List<BorrowHistory> history =
                borrowRepository.viewBorrowHistoryByMember(
                        first.getId());

        assertEquals(1, history.size());
        assertEquals(first.getId(), history.get(0).getMemberId());
    }

    /**
     * Verifies descending borrowing date ordering.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldOrderHistoryByLatestBorrowDate()
            throws SQLException {

        Member member = createMember("Rahul");

        Book first = createBook("First Book");
        Book second = createBook("Second Book");

        OffsetDateTime now =
                OffsetDateTime.now(ZoneOffset.UTC);

        long olderId = insertBorrowRecord(
                member.getId(),
                first.getId(),
                now.minusDays(3),
                now.minusDays(2));

        long newerId = insertBorrowRecord(
                member.getId(),
                second.getId(),
                now.minusDays(1),
                null);

        List<BorrowHistory> history =
                borrowRepository.viewBorrowHistoryByMember(
                        member.getId());

        assertEquals(2, history.size());

        assertEquals(
                newerId,
                history.get(0).getBorrowRecordId());

        assertEquals(
                olderId,
                history.get(1).getBorrowRecordId());
    }

    /**
     * Verifies deterministic ordering for equal timestamps.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldOrderEqualTimestampsByDescendingId()
            throws SQLException {

        Member member = createMember("Rahul");
        Book book = createBook("Clean Code");

        OffsetDateTime borrowedAt =
                OffsetDateTime.now(ZoneOffset.UTC)
                        .minusDays(2)
                        .withNano(0);

        long firstId = insertBorrowRecord(
                member.getId(),
                book.getId(),
                borrowedAt,
                borrowedAt.plusDays(1));

        long secondId = insertBorrowRecord(
                member.getId(),
                book.getId(),
                borrowedAt,
                borrowedAt.plusDays(1));

        List<BorrowHistory> history =
                borrowRepository.viewBorrowHistoryByMember(
                        member.getId());

        assertEquals(2, history.size());

        assertEquals(
                secondId,
                history.get(0).getBorrowRecordId());

        assertEquals(
                firstId,
                history.get(1).getBorrowRecordId());
    }

    /**
     * Verifies empty history for an unknown member.
     *
     * @throws SQLException if retrieval fails
     */
    @Test
    void shouldReturnEmptyHistoryForUnknownMember()
            throws SQLException {

        List<BorrowHistory> history =
                borrowRepository.viewBorrowHistoryByMember(-1);

        assertNotNull(history);
        assertTrue(history.isEmpty());
    }

    /**
     * Verifies retrieval of the three most borrowed books.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldReturnTopThreeMostBorrowedBooks()
            throws SQLException {

        Member member = createMember("Rahul");

        Book first = createBook("First Book");
        Book second = createBook("Second Book");
        Book third = createBook("Third Book");
        Book fourth = createBook("Fourth Book");

        for (int i = 0; i < 4; i++) {
            insertReturnedBorrow(
                    member.getId(), first.getId());
        }

        for (int i = 0; i < 3; i++) {
            insertReturnedBorrow(
                    member.getId(), second.getId());
        }

        for (int i = 0; i < 2; i++) {
            insertReturnedBorrow(
                    member.getId(), third.getId());
        }

        insertReturnedBorrow(
                member.getId(), fourth.getId());

        List<BookBorrowStatistics> statistics =
                borrowRepository.getTopThreeMostBorrowedBooks();

        assertEquals(3, statistics.size());

        assertEquals(
                first.getId(),
                statistics.get(0).getBookId());

        assertEquals(
                second.getId(),
                statistics.get(1).getBookId());

        assertEquals(
                third.getId(),
                statistics.get(2).getBookId());

        assertEquals(4L, statistics.get(0).getBorrowCount());
        assertEquals(3L, statistics.get(1).getBorrowCount());
        assertEquals(2L, statistics.get(2).getBorrowCount());
    }

    /**
     * Verifies that returned books contribute to statistics.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldCountReturnedBorrowRecords()
            throws SQLException {

        Member member = createMember("Rahul");
        Book book = createBook("Clean Code");

        insertReturnedBorrow(member.getId(), book.getId());
        insertReturnedBorrow(member.getId(), book.getId());

        BookBorrowStatistics statistics =
                borrowRepository.getTopThreeMostBorrowedBooks()
                        .stream()
                        .filter(item ->
                                item.getBookId() == book.getId())
                        .findFirst()
                        .orElseThrow();

        assertEquals(2L, statistics.getBorrowCount());
        assertEquals(book.getTitle(), statistics.getBookTitle());
        assertEquals(book.getAuthor(), statistics.getAuthor());
    }

    /**
     * Verifies that active borrowing records are counted.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldCountActiveBorrowRecords()
            throws SQLException {

        Member member = createMember("Rahul");
        Book book = createBook("Clean Code");

        insertReturnedBorrow(member.getId(), book.getId());

        insertBorrowRecord(
                member.getId(),
                book.getId(),
                OffsetDateTime.now(ZoneOffset.UTC),
                null);

        BookBorrowStatistics statistics =
                borrowRepository.getTopThreeMostBorrowedBooks()
                        .stream()
                        .filter(item ->
                                item.getBookId() == book.getId())
                        .findFirst()
                        .orElseThrow();

        assertEquals(2L, statistics.getBorrowCount());
    }

    /**
     * Verifies that never-borrowed books are excluded.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldExcludeNeverBorrowedBooks()
            throws SQLException {

        Book book = createBook("Never Borrowed");

        List<BookBorrowStatistics> statistics =
                borrowRepository.getTopThreeMostBorrowedBooks();

        assertFalse(statistics.stream()
                .anyMatch(item ->
                        item.getBookId() == book.getId()));
    }

    /**
     * Verifies deterministic ordering for tied borrowing counts.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldOrderTiedStatisticsByBookId()
            throws SQLException {

        Member member = createMember("Rahul");

        Book first = createBook("First Book");
        Book second = createBook("Second Book");

        insertReturnedBorrow(member.getId(), first.getId());
        insertReturnedBorrow(member.getId(), second.getId());

        List<BookBorrowStatistics> statistics =
                borrowRepository.getTopThreeMostBorrowedBooks();

        assertEquals(2, statistics.size());

        assertEquals(
                first.getId(),
                statistics.get(0).getBookId());

        assertEquals(
                second.getId(),
                statistics.get(1).getBookId());
    }

    /**
     * Verifies empty statistics without borrowing records.
     *
     * @throws SQLException if retrieval fails
     */
    @Test
    void shouldReturnEmptyStatistics()
            throws SQLException {

        createBook("Never Borrowed");

        List<BookBorrowStatistics> statistics =
                borrowRepository.getTopThreeMostBorrowedBooks();

        assertNotNull(statistics);
        assertTrue(statistics.isEmpty());
    }

    /**
     * Verifies rejection of a null database provider.
     */
    @Test
    void shouldRejectNullDatabaseProvider() {

        assertThrows(
                NullPointerException.class,
                () -> new BorrowRepository(null));
    }
}
