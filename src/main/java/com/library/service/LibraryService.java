
package com.library.service;

import com.library.dto.BookBorrowStatistics;
import com.library.dto.BorrowHistory;
import com.library.exception.BorrowException;
import com.library.model.Book;
import com.library.model.BorrowRecord;
import com.library.model.Member;
import com.library.repository.BookRepository;
import com.library.repository.BorrowRepository;
import com.library.repository.MemberRepository;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * Provides library management operations.
 */
public class LibraryService {

    private final MemberRepository memberRepository;
    private final BookRepository bookRepository;
    private final BorrowRepository borrowRepository;

    /**
     * Initializes the library service.
     *
     * @param memberRepository the member repository
     * @param bookRepository the book repository
     * @param borrowRepository the borrowing repository
     * @throws NullPointerException if a repository is null
     */
    public LibraryService(
            MemberRepository memberRepository,
            BookRepository bookRepository,
            BorrowRepository borrowRepository) {

        this.memberRepository =
                Objects.requireNonNull(memberRepository);

        this.bookRepository =
                Objects.requireNonNull(bookRepository);

        this.borrowRepository =
                Objects.requireNonNull(borrowRepository);
    }

    /**
     * Registers a new library member.
     *
     * @param name the member name
     * @param email the member email
     * @return the registered member
     * @throws IllegalArgumentException if input is invalid
     * @throws SQLException if registration fails
     */
    public Member addMember(String name, String email)
            throws SQLException {

        return memberRepository.addMember(name, email);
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

        return bookRepository.addBook(
                title, author, totalCopies);
    }

    /**
     * Updates the total copies of a book.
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

        return bookRepository.updateBookCopies(
                bookId, newTotalCopies);
    }

    /**
     * Retrieves all available books.
     *
     * @return the available books
     * @throws SQLException if retrieval fails
     */
    public List<Book> viewAvailableBooks()
            throws SQLException {

        return bookRepository.viewAvailableBooks();
    }

    /**
     * Borrows a book for a member.
     *
     * @param memberId the member ID
     * @param bookId the book ID
     * @return the created borrowing record
     * @throws BorrowException if a business rule is violated
     * @throws SQLException if borrowing fails
     */
    public BorrowRecord borrowBook(
            long memberId, long bookId)
            throws SQLException, BorrowException {

        return borrowRepository.borrowBook(
                memberId, bookId);
    }

    /**
     * Returns a borrowed book.
     *
     * @param recordId the borrowing record ID
     * @return the updated borrowing record
     * @throws BorrowException if a business rule is violated
     * @throws SQLException if returning fails
     */
    public BorrowRecord returnBook(long recordId)
            throws SQLException, BorrowException {

        return borrowRepository.returnBook(recordId);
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

        return borrowRepository.viewBorrowHistoryByMember(
                memberId);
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

        return borrowRepository.getTopThreeMostBorrowedBooks();
    }
}
