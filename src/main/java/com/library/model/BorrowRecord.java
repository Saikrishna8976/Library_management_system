
package com.library.model;

import java.time.OffsetDateTime;

/**
 * Represents a library borrowing record.
 */
public final class BorrowRecord {

    private final long id;
    private final long memberId;
    private final long bookId;
    private final OffsetDateTime borrowedAt;
    private final OffsetDateTime returnedAt;

    /**
     * Initializes a borrowing record.
     *
     * @param id the borrowing record ID
     * @param memberId the member ID
     * @param bookId the book ID
     * @param borrowedAt the borrowing timestamp
     * @param returnedAt the return timestamp or null
     */
    public BorrowRecord(
            long id,
            long memberId,
            long bookId,
            OffsetDateTime borrowedAt,
            OffsetDateTime returnedAt) {

        this.id = id;
        this.memberId = memberId;
        this.bookId = bookId;
        this.borrowedAt = borrowedAt;
        this.returnedAt = returnedAt;
    }

    /**
     * Retrieves the borrowing record ID.
     *
     * @return the borrowing record ID
     */
    public long getId() {
        return id;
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
     * Retrieves the book ID.
     *
     * @return the book ID
     */
    public long getBookId() {
        return bookId;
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
