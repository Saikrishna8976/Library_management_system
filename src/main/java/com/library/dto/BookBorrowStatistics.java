
package com.library.dto;

/**
 * Represents borrowing statistics for a library book.
 */
public final class BookBorrowStatistics {

    private final long bookId;
    private final String bookTitle;
    private final String author;
    private final long borrowCount;

    /**
     * Initializes book borrowing statistics.
     *
     * @param bookId the book ID
     * @param bookTitle the book title
     * @param author the book author
     * @param borrowCount the total borrowing count
     */
    public BookBorrowStatistics(
            long bookId,
            String bookTitle,
            String author,
            long borrowCount) {

        this.bookId = bookId;
        this.bookTitle = bookTitle;
        this.author = author;
        this.borrowCount = borrowCount;
    }

    /**
     * Retrieves the book ID.
     *
     * @return the book ID
     */
    public long getBookId() {
        return bookId;
    }

    /**
     * Retrieves the book title.
     *
     * @return the book title
     */
    public String getBookTitle() {
        return bookTitle;
    }

    /**
     * Retrieves the book author.
     *
     * @return the book author
     */
    public String getAuthor() {
        return author;
    }

    /**
     * Retrieves the total borrowing count.
     *
     * @return the borrowing count
     */
    public long getBorrowCount() {
        return borrowCount;
    }
}
