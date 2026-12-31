
package com.library.integration;

import com.library.config.DatabaseConnection;
import com.library.exception.BorrowException;
import com.library.model.Book;
import com.library.model.Member;
import com.library.model.BorrowRecord;
import com.library.repository.BookRepository;
import com.library.repository.MemberRepository;
import com.library.repository.BorrowRepository;
import com.library.service.LibraryService;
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
 * Tests transactional borrowing and rollback.
 */
class BorrowTransactionTest {

    private DatabaseConnection database;
    private LibraryService service;

    private final List<Long> memberIds = new ArrayList<>();
    private final List<Long> bookIds = new ArrayList<>();

    /**
     * Initializes transactional test dependencies.
     *
     * @throws SQLException if database verification fails
     */
    @BeforeEach
    void setUp() throws SQLException {

        database = TestDatabase.createProvider();

        service = new LibraryService(
                new MemberRepository(database),
                new BookRepository(database),
                new BorrowRepository(database));
    }

    /**
     * Removes records created during testing.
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
     * @return the created member
     * @throws SQLException if insertion fails
     */
    private Member createMember() throws SQLException {

        Member member = service.addMember(
                "Test Member",
                UUID.randomUUID() + "@example.com");

        memberIds.add(member.getId());

        return member;
    }

    /**
     * Creates and tracks a test book.
     *
     * @param copies the total copies
     * @return the created book
     * @throws SQLException if insertion fails
     */
    private Book createBook(int copies) throws SQLException {

        Book book = service.addBook(
                "Test Book " + UUID.randomUUID(),
                "Test Author",
                copies);

        bookIds.add(book.getId());

        return book;
    }

    /**
     * Retrieves a borrowing record directly from the database.
     *
     * @param recordId the borrowing record ID
     * @return the persisted borrowing record
     * @throws SQLException if retrieval fails
     */
    private BorrowRecord findBorrowRecord(long recordId)
            throws SQLException {

        String sql = """
                SELECT id, member_id, book_id,
                       borrowed_at, returned_at
                FROM borrow_record
                WHERE id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, recordId);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                return new BorrowRecord(
                        result.getLong("id"),
                        result.getLong("member_id"),
                        result.getLong("book_id"),
                        result.getObject(
                                "borrowed_at",
                                java.time.OffsetDateTime.class),
                        result.getObject(
                                "returned_at",
                                java.time.OffsetDateTime.class));
            }
        }
    }

    /**
     * Creates a connection provider that injects a test failure.
     *
     * @param failurePoint the transaction failure point
     * @return the failure-injecting connection provider
     */
    private DatabaseConnection createFailingProvider(
            FailingConnectionProvider.FailurePoint failurePoint) {

        return new FailingConnectionProvider(
                database, failurePoint);
    }

    /**
     * Verifies successful transactional borrowing.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if borrowing is rejected
     */
    @Test
    void shouldBorrowBookSuccessfully()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(5);

        BorrowRecord record = service.borrowBook(
                member.getId(), book.getId());

        assertNotNull(record);
        assertTrue(record.getId() > 0);

        assertEquals(member.getId(), record.getMemberId());
        assertEquals(book.getId(), record.getBookId());

        assertNotNull(record.getBorrowedAt());
        assertNull(record.getReturnedAt());

        assertEquals(
                4,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));

        assertEquals(
                1L,
                TestDatabase.countActiveBorrows(
                        database, member.getId()));
    }

    /**
     * Verifies that borrowing records are committed.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if borrowing is rejected
     */
    @Test
    void shouldPersistBorrowRecord()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(5);

        BorrowRecord created = service.borrowBook(
                member.getId(), book.getId());

        BorrowRecord persisted =
                findBorrowRecord(created.getId());

        assertEquals(created.getId(), persisted.getId());
        assertEquals(member.getId(), persisted.getMemberId());
        assertEquals(book.getId(), persisted.getBookId());
        assertNull(persisted.getReturnedAt());

        assertEquals(
                created.getBorrowedAt().toInstant(),
                persisted.getBorrowedAt().toInstant());
    }

    /**
     * Verifies that borrowing decreases availability by one.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if borrowing is rejected
     */
    @Test
    void shouldDecreaseAvailableCopiesByOne()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(10);

        service.borrowBook(member.getId(), book.getId());

        assertEquals(
                9,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));
    }

    /**
     * Verifies borrowing the final available copy.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if borrowing is rejected
     */
    @Test
    void shouldAllowBorrowingLastAvailableCopy()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(1);

        service.borrowBook(member.getId(), book.getId());

        assertEquals(
                0,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));

        assertEquals(
                1L,
                TestDatabase.countActiveBorrows(
                        database, member.getId()));
    }

    /**
     * Verifies rollback when no copies are available.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldRejectBorrowingUnavailableBook()
            throws SQLException {

        Member member = createMember();
        Book book = createBook(0);

        BorrowException exception = assertThrows(
                BorrowException.class,
                () -> service.borrowBook(
                        member.getId(), book.getId()));

        assertEquals(
                MessageUtil.getMessage("book.unavailable"),
                exception.getMessage());

        assertEquals(
                0L,
                TestDatabase.countBorrowRecords(
                        database, member.getId()));

        assertEquals(
                0,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));
    }

    /**
     * Verifies that a third active borrowing is allowed.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if borrowing is rejected
     */
    @Test
    void shouldAllowThirdActiveBorrow()
            throws SQLException, BorrowException {

        Member member = createMember();

        Book first = createBook(5);
        Book second = createBook(5);
        Book third = createBook(5);

        service.borrowBook(member.getId(), first.getId());
        service.borrowBook(member.getId(), second.getId());
        service.borrowBook(member.getId(), third.getId());

        assertEquals(
                3L,
                TestDatabase.countActiveBorrows(
                        database, member.getId()));
    }

    /**
     * Verifies rollback when the borrowing limit is reached.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if test setup fails
     */
    @Test
    void shouldRollbackFourthBorrow()
            throws SQLException, BorrowException {

        Member member = createMember();

        Book first = createBook(5);
        Book second = createBook(5);
        Book third = createBook(5);
        Book fourth = createBook(5);

        service.borrowBook(member.getId(), first.getId());
        service.borrowBook(member.getId(), second.getId());
        service.borrowBook(member.getId(), third.getId());

        BorrowException exception = assertThrows(
                BorrowException.class,
                () -> service.borrowBook(
                        member.getId(), fourth.getId()));

        assertEquals(
                MessageUtil.getMessage("borrow.limit.exceeded"),
                exception.getMessage());

        assertEquals(
                3L,
                TestDatabase.countBorrowRecords(
                        database, member.getId()));

        assertEquals(
                5,
                TestDatabase.getAvailableCopies(
                        database, fourth.getId()));
    }

    /**
     * Verifies rollback for an invalid member.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldRollbackForInvalidMember()
            throws SQLException {

        Book book = createBook(5);

        BorrowException exception = assertThrows(
                BorrowException.class,
                () -> service.borrowBook(-1, book.getId()));

        assertEquals(
                MessageUtil.getMessage("member.not.found"),
                exception.getMessage());

        assertEquals(
                5,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));
    }

    /**
     * Verifies rollback for an invalid book.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldRollbackForInvalidBook()
            throws SQLException {

        Member member = createMember();

        BorrowException exception = assertThrows(
                BorrowException.class,
                () -> service.borrowBook(member.getId(), -1));

        assertEquals(
                MessageUtil.getMessage("book.not.found"),
                exception.getMessage());

        assertEquals(
                0L,
                TestDatabase.countBorrowRecords(
                        database, member.getId()));
    }

    /**
     * Verifies that returned records do not count toward the limit.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if a borrowing operation fails
     */
    @Test
    void shouldIgnoreReturnedRecordsForBorrowLimit()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(5);

        for (int i = 0; i < 3; i++) {

            BorrowRecord record = service.borrowBook(
                    member.getId(), book.getId());

            service.returnBook(record.getId());
        }

        service.borrowBook(member.getId(), book.getId());

        assertEquals(
                1L,
                TestDatabase.countActiveBorrows(
                        database, member.getId()));

        assertEquals(
                4L,
                TestDatabase.countBorrowRecords(
                        database, member.getId()));
    }

    /**
     * Verifies rollback after inserting a borrowing record.
     *
     * @throws SQLException if test setup or verification fails
     */
    @Test
    void shouldRollbackAfterBorrowRecordInsertion()
            throws SQLException {

        Member member = createMember();
        Book book = createBook(5);

        BorrowRepository failingRepository =
                new BorrowRepository(
                        createFailingProvider(
                                FailingConnectionProvider.FailurePoint
                                        .BEFORE_INVENTORY_UPDATE));

        SQLException exception = assertThrows(
                SQLException.class,
                () -> failingRepository.borrowBook(
                        member.getId(), book.getId()));

        assertEquals("XX999", exception.getSQLState());

        assertEquals(
                0L,
                TestDatabase.countBorrowRecords(
                        database, member.getId()));

        assertEquals(
                5,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));
    }

    /**
     * Verifies rollback after inventory update but before commit.
     *
     * @throws SQLException if test setup or verification fails
     */
    @Test
    void shouldRollbackAfterInventoryUpdate()
            throws SQLException {

        Member member = createMember();
        Book book = createBook(5);

        BorrowRepository failingRepository =
                new BorrowRepository(
                        createFailingProvider(
                                FailingConnectionProvider.FailurePoint
                                        .BEFORE_COMMIT));

        SQLException exception = assertThrows(
                SQLException.class,
                () -> failingRepository.borrowBook(
                        member.getId(), book.getId()));

        assertEquals("XX999", exception.getSQLState());

        assertEquals(
                0L,
                TestDatabase.countBorrowRecords(
                        database, member.getId()));

        assertEquals(
                5,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));
    }

    /**
     * Verifies borrowing can succeed after a rolled-back operation.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if borrowing is rejected
     */
    @Test
    void shouldAllowBorrowingAfterRollback()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(1);

        BorrowRepository failingRepository =
                new BorrowRepository(
                        createFailingProvider(
                                FailingConnectionProvider.FailurePoint
                                        .BEFORE_COMMIT));

        assertThrows(
                SQLException.class,
                () -> failingRepository.borrowBook(
                        member.getId(), book.getId()));

        BorrowRecord record = service.borrowBook(
                member.getId(), book.getId());

        assertNotNull(record);

        assertEquals(
                1L,
                TestDatabase.countActiveBorrows(
                        database, member.getId()));

        assertEquals(
                0,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));
    }

    /**
     * Verifies transactional book returns.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if a borrowing operation fails
     */
    @Test
    void shouldReturnBookAtomically()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(5);

        BorrowRecord borrowed = service.borrowBook(
                member.getId(), book.getId());

        BorrowRecord returned =
                service.returnBook(borrowed.getId());

        BorrowRecord persisted =
                findBorrowRecord(borrowed.getId());

        assertNotNull(returned.getReturnedAt());
        assertNotNull(persisted.getReturnedAt());

        assertEquals(
                5,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));

        assertEquals(
                0L,
                TestDatabase.countActiveBorrows(
                        database, member.getId()));
    }

    /**
     * Verifies rollback of a failed return operation.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if test setup fails
     */
    @Test
    void shouldRollbackFailedReturn()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(5);

        BorrowRecord borrowed = service.borrowBook(
                member.getId(), book.getId());

        BorrowRepository failingRepository =
                new BorrowRepository(
                        createFailingProvider(
                                FailingConnectionProvider.FailurePoint
                                        .BEFORE_COMMIT));

        SQLException exception = assertThrows(
                SQLException.class,
                () -> failingRepository.returnBook(
                        borrowed.getId()));

        assertEquals("XX999", exception.getSQLState());

        BorrowRecord persisted =
                findBorrowRecord(borrowed.getId());

        assertNull(persisted.getReturnedAt());

        assertEquals(
                4,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));

        assertEquals(
                1L,
                TestDatabase.countActiveBorrows(
                        database, member.getId()));
    }

    /**
     * Verifies duplicate returns do not increase inventory.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if test setup fails
     */
    @Test
    void shouldPreventDuplicateReturnInventoryIncrease()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(1);

        BorrowRecord borrowed = service.borrowBook(
                member.getId(), book.getId());

        service.returnBook(borrowed.getId());

        assertThrows(
                BorrowException.class,
                () -> service.returnBook(borrowed.getId()));

        assertEquals(
                1,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));
    }
}
