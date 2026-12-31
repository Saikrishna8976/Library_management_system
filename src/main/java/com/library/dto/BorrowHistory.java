
package com.library.dto;

import java.time.OffsetDateTime;

/**
 * Represents borrowing history with member and book details.
 */
public final class BorrowHistory {

    private final long borrowRecordId;
    private final long memberId;
    private final String memberName;
    private final long bookId;
    private final String bookTitle;
    private final OffsetDateTime borrowedAt;
    private final OffsetDateTime returnedAt;

    /**
     * Initializes a borrowing history entry.
     *
     * @param borrowRecordId the borrowing record ID
     * @param memberId the member ID
     * @param memberName the member name
     * @param bookId the book ID
     * @param bookTitle the book title
     * @param borrowedAt the borrowing timestamp
     * @param returnedAt the return timestamp or null
     */
    public BorrowHistory(
            long borrowRecordId,
            long memberId,
            String memberName,
            long bookId,
            String bookTitle,
            OffsetDateTime borrowedAt,
            OffsetDateTime returnedAt) {

        this.borrowRecordId = borrowRecordId;
        this.memberId = memberId;
        this.memberName = memberName;
        this.bookId = bookId;
        this.bookTitle = bookTitle;
        this.borrowedAt = borrowedAt;
        this.returnedAt = returnedAt;
    }

    /**
     * Retrieves the borrowing record ID.
     *
     * @return the borrowing record ID
     */
    public long getBorrowRecordId() {
        return borrowRecordId;
    }

    /**
     * Retrieves the member ID.
     *
     * @return the member ID
     */
    public long getMemberId() {
        return memberId;
    }

    /**
     * Retrieves the member name.
     *
     * @return the member name
     */
    public String getMemberName() {
        return memberName;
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
     * Retrieves the borrowing timestamp.
     *
     * @return the borrowing timestamp
     */
    public OffsetDateTime getBorrowedAt() {
        return borrowedAt;
    }

    /**
     * Retrieves the return timestamp.
     *
     * @return the return timestamp or null
     */
    public OffsetDateTime getReturnedAt() {
        return returnedAt;
    }

    /**
     * Checks whether the borrowing record is active.
     *
     * @return true if the book has not been returned
     */
    public boolean isActive() {
        return returnedAt == null;
    }
}
