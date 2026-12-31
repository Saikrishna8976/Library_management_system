
package com.library.model;

/**
 * Represents a book in the library inventory.
 */
public final class Book {

    private final long id;
    private final String title;
    private final String author;
    private final int totalCopies;
    private final int availableCopies;

    /**
     * Initializes a library book.
     *
     * @param id the book ID
     * @param title the book title
     * @param author the book author
     * @param totalCopies the total copies
     * @param availableCopies the available copies
     */
    public Book(long id, String title, String author,
                int totalCopies, int availableCopies) {

        this.id = id;
        this.title = title;
        this.author = author;
        this.totalCopies = totalCopies;
        this.availableCopies = availableCopies;
    }

    /**
     * Retrieves the book ID.
     *
     * @return the book ID
     */
    public long getId() {
        return id;
    }

    /**
     * Retrieves the book title.
     *
     * @return the book title
     */
    public String getTitle() {
        return title;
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
     * Retrieves the total number of copies.
     *
     * @return the total copies
     */
    public int getTotalCopies() {
        return totalCopies;
    }

    /**
     * Retrieves the available number of copies.
     *
     * @return the available copies
     */
    public int getAvailableCopies() {
        return availableCopies;
    }

    /**
     * Retrieves the number of borrowed copies.
     *
     * @return the borrowed copies
     */
    public int getBorrowedCopies() {
        return totalCopies - availableCopies;
    }

    /**
     * Checks whether the book is available.
     *
     * @return true if at least one copy is available
     */
    public boolean isAvailable() {
        return availableCopies > 0;
    }
}
