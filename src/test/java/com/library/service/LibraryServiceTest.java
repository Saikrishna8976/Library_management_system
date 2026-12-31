
package com.library.service;

import com.library.config.DatabaseConnection;
import com.library.dto.BorrowHistory;
import com.library.dto.BookBorrowStatistics;
import com.library.exception.BorrowException;
import com.library.model.Member;
import com.library.model.Book;
import com.library.model.BorrowRecord;
import com.library.repository.MemberRepository;
import com.library.repository.BookRepository;
import com.library.repository.BorrowRepository;
import com.library.support.TestDatabase;
import com.library.util.MessageUtil;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests library service operations.
 */
class LibraryServiceTest {

    private DatabaseConnection database;

    private MemberRepository memberRepository;
    private BookRepository bookRepository;
    private BorrowRepository borrowRepository;

    private LibraryService service;

    private final List<Long> memberIds = new ArrayList<>();
    private final List<Long> bookIds = new ArrayList<>();

    /**
     * Initializes the library service for testing.
     *
     * @throws SQLException if database verification fails
     */
    @BeforeEach
    void setUp() throws SQLException {

        database = TestDatabase.createProvider();

        memberRepository = new MemberRepository(database);
        bookRepository = new BookRepository(database);
        borrowRepository = new BorrowRepository(database);

        service = new LibraryService(
                memberRepository,
                bookRepository,
                borrowRepository);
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

            TestDatabase.deleteMember(
                    database, memberId);
        }

        for (long bookId : bookIds) {

            TestDatabase.deleteBook(
                    database, bookId);
        }
    }

    /**
     * Creates and tracks a library member.
     *
     * @return the created member
     * @throws SQLException if insertion fails
     */
    private Member createMember() throws SQLException {

        Member member = service.addMember(
                "Rahul",
                UUID.randomUUID() + "@example.com");

        memberIds.add(member.getId());

        return member;
    }

    /**
     * Creates and tracks a library book.
     *
     * @param copies the total copies
     * @return the created book
     * @throws SQLException if insertion fails
     */
    private Book createBook(int copies)
            throws SQLException {

        Book book = service.addBook(
                "Test Book " + UUID.randomUUID(),
                "Robert Martin",
                copies);

        bookIds.add(book.getId());

        return book;
    }

    /**
     * Verifies member registration through the service.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAddMember() throws SQLException {

        Member member = createMember();

        assertNotNull(member);
        assertTrue(member.getId() > 0);
        assertEquals("Rahul", member.getName());
        assertNotNull(member.getCreatedAt());
    }

    /**
     * Verifies book registration through the service.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAddBook() throws SQLException {

        Book book = createBook(5);

        assertNotNull(book);
        assertTrue(book.getId() > 0);
        assertEquals(5, book.getTotalCopies());
        assertEquals(5, book.getAvailableCopies());
    }

    /**
     * Verifies inventory updates through the service.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldUpdateBookCopies() throws SQLException {

        Book book = createBook(5);

        Book updated =
                service.updateBookCopies(book.getId(), 10);

        assertEquals(10, updated.getTotalCopies());
        assertEquals(10, updated.getAvailableCopies());
    }

    /**
     * Verifies available book retrieval through the service.
     *
     * @throws SQLException if retrieval fails
     */
    @Test
    void shouldViewAvailableBooks() throws SQLException {

        Book available = createBook(5);
        Book unavailable = createBook(0);

        List<Book> books = service.viewAvailableBooks();

        assertTrue(books.stream()
                .anyMatch(book ->
                        book.getId() == available.getId()));

        assertFalse(books.stream()
                .anyMatch(book ->
                        book.getId() == unavailable.getId()));
    }

    /**
     * Verifies successful borrowing through the service.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if borrowing is rejected
     */
    @Test
    void shouldBorrowBook()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(5);

        BorrowRecord record = service.borrowBook(
                member.getId(), book.getId());

        assertNotNull(record);
        assertTrue(record.getId() > 0);

        assertEquals(
                member.getId(),
                record.getMemberId());

        assertEquals(
                book.getId(),
                record.getBookId());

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
     * Verifies rejection of unavailable books.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectUnavailableBook()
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
     * Verifies rejection of an unknown member.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectUnknownMember() throws SQLException {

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
     * Verifies rejection of an unknown book.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectUnknownBook() throws SQLException {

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
     * Verifies that a member can borrow three books.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if borrowing is rejected
     */
    @Test
    void shouldAllowThreeActiveBorrows()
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
     * Verifies rejection of a fourth active borrowing.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if test setup borrowing fails
     */
    @Test
    void shouldRejectFourthActiveBorrow()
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
                MessageUtil.getMessage(
                        "borrow.limit.exceeded"),
                exception.getMessage());

        assertEquals(
                3L,
                TestDatabase.countActiveBorrows(
                        database, member.getId()));

        assertEquals(
                5,
                TestDatabase.getAvailableCopies(
                        database, fourth.getId()));
    }

    /**
     * Verifies successful book returns.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if a borrowing operation fails
     */
    @Test
    void shouldReturnBook()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(5);

        BorrowRecord borrowed = service.borrowBook(
                member.getId(), book.getId());

        BorrowRecord returned =
                service.returnBook(borrowed.getId());

        assertEquals(borrowed.getId(), returned.getId());
        assertNotNull(returned.getReturnedAt());

        assertFalse(
                returned.getReturnedAt().isBefore(
                        returned.getBorrowedAt()));

        assertEquals(
                5,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));

        assertEquals(
                0L,
                TestDatabase.countActiveBorrows(
                        database, member.getId()));

        assertEquals(
                1L,
                TestDatabase.countBorrowRecords(
                        database, member.getId()));
    }

    /**
     * Verifies rejection of repeated book returns.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if test setup fails
     */
    @Test
    void shouldRejectAlreadyReturnedBook()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(5);

        BorrowRecord borrowed = service.borrowBook(
                member.getId(), book.getId());

        service.returnBook(borrowed.getId());

        BorrowException exception = assertThrows(
                BorrowException.class,
                () -> service.returnBook(borrowed.getId()));

        assertEquals(
                MessageUtil.getMessage(
                        "borrow.already.returned"),
                exception.getMessage());

        assertEquals(
                5,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));
    }

    /**
     * Verifies rejection of an unknown borrowing record.
     */
    @Test
    void shouldRejectUnknownBorrowRecord() {

        BorrowException exception = assertThrows(
                BorrowException.class,
                () -> service.returnBook(-1));

        assertEquals(
                MessageUtil.getMessage("borrow.not.found"),
                exception.getMessage());
    }

    /**
     * Verifies borrowing eligibility after returning a book.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if a borrowing operation fails
     */
    @Test
    void shouldAllowBorrowingAfterReturn()
            throws SQLException, BorrowException {

        Member member = createMember();

        Book first = createBook(5);
        Book second = createBook(5);
        Book third = createBook(5);
        Book fourth = createBook(5);

        BorrowRecord record = service.borrowBook(
                member.getId(), first.getId());

        service.borrowBook(member.getId(), second.getId());
        service.borrowBook(member.getId(), third.getId());

        service.returnBook(record.getId());

        service.borrowBook(member.getId(), fourth.getId());

        assertEquals(
                3L,
                TestDatabase.countActiveBorrows(
                        database, member.getId()));

        assertEquals(
                4L,
                TestDatabase.countBorrowRecords(
                        database, member.getId()));
    }

    /**
     * Verifies inventory updates preserve borrowed copies.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if borrowing fails
     */
    @Test
    void shouldPreserveBorrowedCopiesDuringInventoryUpdate()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(5);

        service.borrowBook(member.getId(), book.getId());

        Book updated =
                service.updateBookCopies(book.getId(), 8);

        assertEquals(8, updated.getTotalCopies());
        assertEquals(7, updated.getAvailableCopies());
    }

    /**
     * Verifies retrieval of borrowing history through the service.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if borrowing fails
     */
    @Test
    void shouldViewBorrowHistoryByMember()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(5);

        BorrowRecord borrowed = service.borrowBook(
                member.getId(), book.getId());

        List<BorrowHistory> history =
                service.viewBorrowHistoryByMember(
                        member.getId());

        assertEquals(1, history.size());

        BorrowHistory record = history.get(0);

        assertEquals(
                borrowed.getId(),
                record.getBorrowRecordId());

        assertEquals(
                member.getName(),
                record.getMemberName());

        assertEquals(
                book.getTitle(),
                record.getBookTitle());

        assertNull(record.getReturnedAt());
    }

    /**
     * Verifies returned books remain in borrowing history.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if a borrowing operation fails
     */
    @Test
    void shouldPreserveReturnedBookHistory()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(5);

        BorrowRecord borrowed = service.borrowBook(
                member.getId(), book.getId());

        service.returnBook(borrowed.getId());

        List<BorrowHistory> history =
                service.viewBorrowHistoryByMember(
                        member.getId());

        assertEquals(1, history.size());
        assertNotNull(history.get(0).getReturnedAt());
    }

    /**
     * Verifies top borrowed book retrieval through the service.
     *
     * @throws SQLException if a database operation fails
     * @throws BorrowException if borrowing fails
     */
    @Test
    void shouldRetrieveTopBorrowedBooks()
            throws SQLException, BorrowException {

        Member member = createMember();
        Book book = createBook(5);

        BorrowRecord record = service.borrowBook(
                member.getId(), book.getId());

        service.returnBook(record.getId());

        service.borrowBook(member.getId(), book.getId());

        List<BookBorrowStatistics> statistics =
                service.getTopThreeMostBorrowedBooks();

        BookBorrowStatistics result = statistics.stream()
                .filter(item ->
                        item.getBookId() == book.getId())
                .findFirst()
                .orElseThrow();

        assertEquals(2L, result.getBorrowCount());
        assertEquals(book.getTitle(), result.getBookTitle());
    }

    /**
     * Verifies rejection of a null member repository.
     */
    @Test
    void shouldRejectNullMemberRepository() {

        assertThrows(
                NullPointerException.class,
                () -> new LibraryService(
                        null,
                        bookRepository,
                        borrowRepository));
    }

    /**
     * Verifies rejection of a null book repository.
     */
    @Test
    void shouldRejectNullBookRepository() {

        assertThrows(
                NullPointerException.class,
                () -> new LibraryService(
                        memberRepository,
                        null,
                        borrowRepository));
    }

    /**
     * Verifies rejection of a null borrow repository.
     */
    @Test
    void shouldRejectNullBorrowRepository() {

        assertThrows(
                NullPointerException.class,
                () -> new LibraryService(
                        memberRepository,
                        bookRepository,
                        null));
    }
}
