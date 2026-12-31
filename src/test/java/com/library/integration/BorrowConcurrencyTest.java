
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
import org.junit.jupiter.api.Timeout;

import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests concurrent borrowing and returning operations.
 */
@Timeout(60)
class BorrowConcurrencyTest {

    private DatabaseConnection database;
    private LibraryService service;

    private final List<Long> memberIds = new ArrayList<>();
    private final List<Long> bookIds = new ArrayList<>();

    /**
     * Initializes concurrency test dependencies.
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
     * Removes records created during concurrency testing.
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
     * Creates and tracks a test member.
     *
     * @return the created member
     * @throws SQLException if insertion fails
     */
    private Member createMember() throws SQLException {

        Member member = service.addMember(
                "Concurrent Member",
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
                "Concurrent Book " + UUID.randomUUID(),
                "Test Author",
                copies);

        bookIds.add(book.getId());

        return book;
    }

    /**
     * Represents the outcome of a concurrent operation.
     *
     * @param success whether the operation succeeded
     * @param message the rejection message
     */
    private record OperationResult(
            boolean success, String message) {
    }

    /**
     * Attempts to borrow a book.
     *
     * @param memberId the member ID
     * @param bookId the book ID
     * @return the operation result
     * @throws SQLException if a database operation fails
     */
    private OperationResult attemptBorrow(
            long memberId, long bookId)
            throws SQLException {

        try {

            service.borrowBook(memberId, bookId);

            return new OperationResult(true, null);

        } catch (BorrowException exception) {

            return new OperationResult(
                    false, exception.getMessage());
        }
    }

    /**
     * Attempts to return a book.
     *
     * @param recordId the borrowing record ID
     * @return the operation result
     * @throws SQLException if a database operation fails
     */
    private OperationResult attemptReturn(long recordId)
            throws SQLException {

        try {

            service.returnBook(recordId);

            return new OperationResult(true, null);

        } catch (BorrowException exception) {

            return new OperationResult(
                    false, exception.getMessage());
        }
    }

    /**
     * Executes two operations concurrently.
     *
     * @param first the first operation
     * @param second the second operation
     * @return the operation results
     * @throws Exception if concurrent execution fails
     */
    private List<OperationResult> executeConcurrently(
            Callable<OperationResult> first,
            Callable<OperationResult> second)
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {

            Future<OperationResult> firstFuture =
                    executor.submit(() -> {

                        ready.countDown();

                        if (!start.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException(
                                    "Start signal timed out");
                        }

                        return first.call();
                    });

            Future<OperationResult> secondFuture =
                    executor.submit(() -> {

                        ready.countDown();

                        if (!start.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException(
                                    "Start signal timed out");
                        }

                        return second.call();
                    });

            assertTrue(ready.await(5, TimeUnit.SECONDS));

            start.countDown();

            return List.of(
                    firstFuture.get(15, TimeUnit.SECONDS),
                    secondFuture.get(15, TimeUnit.SECONDS));

        } finally {

            start.countDown();

            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(
                            20, TimeUnit.SECONDS),
                    "Concurrent operations did not terminate");
        }
    }

    /**
     * Counts successful concurrent operations.
     *
     * @param results the operation results
     * @return the successful operation count
     */
    private long countSuccesses(
            List<OperationResult> results) {

        return results.stream()
                .filter(OperationResult::success)
                .count();
    }

    /**
     * Verifies that only one member can borrow the last copy.
     *
     * @throws Exception if concurrent execution fails
     */
    @Test
    void shouldPreventConcurrentBorrowingOfLastCopy()
            throws Exception {

        Member first = createMember();
        Member second = createMember();

        Book book = createBook(1);

        List<OperationResult> results =
                executeConcurrently(
                        () -> attemptBorrow(
                                first.getId(), book.getId()),
                        () -> attemptBorrow(
                                second.getId(), book.getId()));

        assertEquals(1L, countSuccesses(results));

        OperationResult rejected = results.stream()
                .filter(result -> !result.success())
                .findFirst()
                .orElseThrow();

        assertEquals(
                MessageUtil.getMessage("book.unavailable"),
                rejected.message());

        assertEquals(
                0,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));

        long totalActiveBorrows =
                TestDatabase.countActiveBorrows(
                        database, first.getId())
                + TestDatabase.countActiveBorrows(
                        database, second.getId());

        assertEquals(1L, totalActiveBorrows);
    }

    /**
     * Verifies concurrent borrowing cannot exceed the member limit.
     *
     * @throws Exception if concurrent execution fails
     */
    @Test
    void shouldPreventConcurrentBorrowingBeyondMemberLimit()
            throws Exception {

        Member member = createMember();

        Book first = createBook(5);
        Book second = createBook(5);
        Book third = createBook(5);
        Book fourth = createBook(5);

        service.borrowBook(member.getId(), first.getId());
        service.borrowBook(member.getId(), second.getId());

        List<OperationResult> results =
                executeConcurrently(
                        () -> attemptBorrow(
                                member.getId(), third.getId()),
                        () -> attemptBorrow(
                                member.getId(), fourth.getId()));

        assertEquals(1L, countSuccesses(results));

        OperationResult rejected = results.stream()
                .filter(result -> !result.success())
                .findFirst()
                .orElseThrow();

        assertEquals(
                MessageUtil.getMessage("borrow.limit.exceeded"),
                rejected.message());

        assertEquals(
                3L,
                TestDatabase.countActiveBorrows(
                        database, member.getId()));

        int remainingCopies =
                TestDatabase.getAvailableCopies(
                        database, third.getId())
                + TestDatabase.getAvailableCopies(
                        database, fourth.getId());

        assertEquals(9, remainingCopies);
    }

    /**
     * Verifies concurrent borrowing when sufficient copies exist.
     *
     * @throws Exception if concurrent execution fails
     */
    @Test
    void shouldAllowConcurrentBorrowsWithSufficientCopies()
            throws Exception {

        Member first = createMember();
        Member second = createMember();

        Book book = createBook(2);

        List<OperationResult> results =
                executeConcurrently(
                        () -> attemptBorrow(
                                first.getId(), book.getId()),
                        () -> attemptBorrow(
                                second.getId(), book.getId()));

        assertEquals(2L, countSuccesses(results));

        assertEquals(
                0,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));

        assertEquals(
                1L,
                TestDatabase.countActiveBorrows(
                        database, first.getId()));

        assertEquals(
                1L,
                TestDatabase.countActiveBorrows(
                        database, second.getId()));
    }

    /**
     * Verifies concurrent returns cannot duplicate inventory.
     *
     * @throws Exception if concurrent execution fails
     */
    @Test
    void shouldPreventConcurrentDuplicateReturns()
            throws Exception {

        Member member = createMember();
        Book book = createBook(1);

        BorrowRecord borrowed = service.borrowBook(
                member.getId(), book.getId());

        List<OperationResult> results =
                executeConcurrently(
                        () -> attemptReturn(borrowed.getId()),
                        () -> attemptReturn(borrowed.getId()));

        assertEquals(1L, countSuccesses(results));

        OperationResult rejected = results.stream()
                .filter(result -> !result.success())
                .findFirst()
                .orElseThrow();

        assertEquals(
                MessageUtil.getMessage("borrow.already.returned"),
                rejected.message());

        assertEquals(
                1,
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
     * Verifies inventory updates remain consistent during borrowing.
     *
     * @throws Exception if concurrent execution fails
     */
    @Test
    void shouldPreserveInventoryDuringConcurrentUpdateAndBorrow()
            throws Exception {

        Member member = createMember();
        Book book = createBook(5);

        List<OperationResult> results =
                executeConcurrently(
                        () -> attemptBorrow(
                                member.getId(), book.getId()),
                        () -> {

                            service.updateBookCopies(
                                    book.getId(), 8);

                            return new OperationResult(
                                    true, null);
                        });

        assertEquals(2L, countSuccesses(results));

        assertEquals(
                7,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));

        assertEquals(
                1L,
                TestDatabase.countActiveBorrows(
                        database, member.getId()));
    }

    /**
     * Verifies simultaneous borrowing and returning remain consistent.
     *
     * @throws Exception if concurrent execution fails
     */
    @Test
    void shouldMaintainInventoryDuringBorrowAndReturn()
            throws Exception {

        Member first = createMember();
        Member second = createMember();

        Book book = createBook(2);

        BorrowRecord borrowed = service.borrowBook(
                first.getId(), book.getId());

        List<OperationResult> results =
                executeConcurrently(
                        () -> attemptReturn(borrowed.getId()),
                        () -> attemptBorrow(
                                second.getId(), book.getId()));

        assertEquals(2L, countSuccesses(results));

        assertEquals(
                1,
                TestDatabase.getAvailableCopies(
                        database, book.getId()));

        assertEquals(
                0L,
                TestDatabase.countActiveBorrows(
                        database, first.getId()));

        assertEquals(
                1L,
                TestDatabase.countActiveBorrows(
                        database, second.getId()));
    }

    /**
     * Verifies independent borrowing operations can succeed.
     *
     * @throws Exception if concurrent execution fails
     */
    @Test
    void shouldAllowIndependentConcurrentBorrowOperations()
            throws Exception {

        Member first = createMember();
        Member second = createMember();

        Book firstBook = createBook(5);
        Book secondBook = createBook(5);

        List<OperationResult> results =
                executeConcurrently(
                        () -> attemptBorrow(
                                first.getId(),
                                firstBook.getId()),
                        () -> attemptBorrow(
                                second.getId(),
                                secondBook.getId()));

        assertEquals(2L, countSuccesses(results));

        assertEquals(
                4,
                TestDatabase.getAvailableCopies(
                        database, firstBook.getId()));

        assertEquals(
                4,
                TestDatabase.getAvailableCopies(
                        database, secondBook.getId()));
    }
}
