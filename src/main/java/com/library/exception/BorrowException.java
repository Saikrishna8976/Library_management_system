
package com.library.exception;

/**
 * Represents a borrowing or returning business-rule violation.
 */
public class BorrowException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Initializes a borrowing exception.
     *
     * @param message the exception message
     */
    public BorrowException(String message) {
        super(message);
    }

    /**
     * Initializes a borrowing exception with its cause.
     *
     * @param message the exception message
     * @param cause the original exception
     */
    public BorrowException(String message, Throwable cause) {
        super(message, cause);
    }
}
