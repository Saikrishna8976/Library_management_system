
package com.library;

import com.library.config.DatabaseConnection;
import com.library.dto.BookBorrowStatistics;
import com.library.dto.BorrowHistory;
import com.library.exception.BorrowException;
import com.library.model.Book;
import com.library.model.BorrowRecord;
import com.library.model.Member;
import com.library.repository.BookRepository;
import com.library.repository.BorrowRepository;
import com.library.repository.MemberRepository;
import com.library.service.LibraryService;
import com.library.util.MessageUtil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

/**
 * Provides the library management application entry point.
 */
public final class Main {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(Main.class);

    /**
     * Prevents application class instantiation.
     */
    private Main() {
    }

    /**
     * Starts the library management application.
     *
     * @param args the command-line arguments
     */
    public static void main(String[] args) {

        LOGGER.info(MessageUtil.getMessage("application.start"));

        try {

            if (args.length == 0) {

                LOGGER.info(MessageUtil.getMessage(
                        "application.run.instructions"));

                return;
            }

            if (!"--interactive".equals(args[0])) {

                LOGGER.warn(MessageUtil.getMessage(
                        "application.argument.invalid"));

                return;
            }

            DatabaseConnection database =
                    DatabaseConnection.fromEnvironment();

            LibraryService service = new LibraryService(
                    new MemberRepository(database),
                    new BookRepository(database),
                    new BorrowRepository(database));

            try (Scanner scanner = new Scanner(System.in)) {

                runMenu(service, scanner);
            }

        } catch (IllegalArgumentException exception) {

            LOGGER.error("{} {}",
                    MessageUtil.getMessage(
                            "application.configuration.failed"),
                    exception.getMessage());

        } finally {

            LOGGER.info(MessageUtil.getMessage(
                    "application.stop"));
        }
    }

    /**
     * Runs the interactive library menu.
     *
     * @param service the library service
     * @param scanner the input scanner
     */
    private static void runMenu(
            LibraryService service, Scanner scanner) {

        boolean running = true;

        while (running && scanner.hasNextLine()) {

            displayMenu();

            try {

                int choice = readInt(
                        scanner, "menu.choice");

                switch (choice) {

                    case 1 -> addMember(service, scanner);

                    case 2 -> addBook(service, scanner);

                    case 3 -> updateBookCopies(service, scanner);

                    case 4 -> viewAvailableBooks(service);

                    case 5 -> borrowBook(service, scanner);

                    case 6 -> returnBook(service, scanner);

                    case 7 -> viewBorrowHistory(service, scanner);

                    case 8 -> viewTopBorrowedBooks(service);

                    case 0 -> running = false;

                    default -> LOGGER.warn(
                            MessageUtil.getMessage(
                                    "menu.choice.invalid"));
                }

            } catch (BorrowException exception) {

                LOGGER.warn("{}", exception.getMessage());

            } catch (SQLException exception) {

                LOGGER.error("{} SQLSTATE: {}",
                        MessageUtil.getMessage(
                                "database.operation.failed"),
                        exception.getSQLState());

            } catch (IllegalArgumentException exception) {

                LOGGER.warn("{}", exception.getMessage());

            } catch (java.util.NoSuchElementException exception) {

                running = false;
            }
        }
    }

    /**
     * Displays the available library operations.
     */
    private static void displayMenu() {

        LOGGER.info("\n{}\n{}\n{}\n{}\n{}\n{}\n{}\n{}\n{}\n{}",
                MessageUtil.getMessage("menu.title"),
                MessageUtil.getMessage("menu.add.member"),
                MessageUtil.getMessage("menu.add.book"),
                MessageUtil.getMessage("menu.update.copies"),
                MessageUtil.getMessage("menu.available.books"),
                MessageUtil.getMessage("menu.borrow.book"),
                MessageUtil.getMessage("menu.return.book"),
                MessageUtil.getMessage("menu.borrow.history"),
                MessageUtil.getMessage("menu.top.books"),
                MessageUtil.getMessage("menu.exit"));
    }

    /**
     * Registers a member using console input.
     *
     * @param service the library service
     * @param scanner the input scanner
     * @throws SQLException if registration fails
     */
    private static void addMember(
            LibraryService service, Scanner scanner)
            throws SQLException {

        String name = readString(
                scanner, "input.member.name");

        String email = readString(
                scanner, "input.member.email");

        Member member = service.addMember(name, email);

        LOGGER.info("{} {}",
                MessageUtil.getMessage("output.member.id"),
                member.getId());
    }

    /**
     * Adds a book using console input.
     *
     * @param service the library service
     * @param scanner the input scanner
     * @throws SQLException if insertion fails
     */
    private static void addBook(
            LibraryService service, Scanner scanner)
            throws SQLException {

        String title = readString(
                scanner, "input.book.title");

        String author = readString(
                scanner, "input.book.author");

        int copies = readInt(
                scanner, "input.book.copies");

        Book book = service.addBook(
                title, author, copies);

        displayBook(book);
    }

    /**
     * Updates book inventory using console input.
     *
     * @param service the library service
     * @param scanner the input scanner
     * @throws SQLException if the update fails
     */
    private static void updateBookCopies(
            LibraryService service, Scanner scanner)
            throws SQLException {

        long bookId = readLong(
                scanner, "input.book.id");

        int copies = readInt(
                scanner, "input.book.new.copies");

        Book book = service.updateBookCopies(
                bookId, copies);

        displayBook(book);
    }

    /**
     * Displays all available books.
     *
     * @param service the library service
     * @throws SQLException if retrieval fails
     */
    private static void viewAvailableBooks(
            LibraryService service)
            throws SQLException {

        List<Book> books = service.viewAvailableBooks();

        if (books.isEmpty()) {

            LOGGER.info(MessageUtil.getMessage(
                    "book.available.empty"));

            return;
        }

        LOGGER.info(MessageUtil.getMessage(
                "output.available.books"));

        for (Book book : books) {

            displayBook(book);
        }
    }

    /**
     * Borrows a book using console input.
     *
     * @param service the library service
     * @param scanner the input scanner
     * @throws SQLException if borrowing fails
     * @throws BorrowException if borrowing is rejected
     */
    private static void borrowBook(
            LibraryService service, Scanner scanner)
            throws SQLException, BorrowException {

        long memberId = readLong(
                scanner, "input.member.id");

        long bookId = readLong(
                scanner, "input.book.id");

        BorrowRecord record = service.borrowBook(
                memberId, bookId);

        displayBorrowRecord(record);
    }

    /**
     * Returns a book using console input.
     *
     * @param service the library service
     * @param scanner the input scanner
     * @throws SQLException if returning fails
     * @throws BorrowException if returning is rejected
     */
    private static void returnBook(
            LibraryService service, Scanner scanner)
            throws SQLException, BorrowException {

        long recordId = readLong(
                scanner, "input.borrow.record.id");

        BorrowRecord record =
                service.returnBook(recordId);

        displayBorrowRecord(record);
    }

    /**
     * Displays borrowing history for a member.
     *
     * @param service the library service
     * @param scanner the input scanner
     * @throws SQLException if retrieval fails
     */
    private static void viewBorrowHistory(
            LibraryService service, Scanner scanner)
            throws SQLException {

        long memberId = readLong(
                scanner, "input.member.id");

        List<BorrowHistory> history =
                service.viewBorrowHistoryByMember(memberId);

        if (history.isEmpty()) {

            LOGGER.info(MessageUtil.getMessage(
                    "borrow.history.empty"));

            return;
        }

        LOGGER.info(MessageUtil.getMessage(
                "output.borrow.history"));

        for (BorrowHistory record : history) {

            String returnedAt = record.getReturnedAt() == null
                    ? MessageUtil.getMessage(
                            "borrow.status.active")
                    : record.getReturnedAt().toString();

            LOGGER.info(
                    MessageUtil.getMessage(
                            "output.borrow.history.format"),
                    record.getBorrowRecordId(),
                    record.getMemberName(),
                    record.getBookTitle(),
                    record.getBorrowedAt(),
                    returnedAt);
        }
    }

    /**
     * Displays the three most borrowed books.
     *
     * @param service the library service
     * @throws SQLException if retrieval fails
     */
    private static void viewTopBorrowedBooks(
            LibraryService service)
            throws SQLException {

        List<BookBorrowStatistics> statistics =
                service.getTopThreeMostBorrowedBooks();

        if (statistics.isEmpty()) {

            LOGGER.info(MessageUtil.getMessage(
                    "borrow.statistics.empty"));

            return;
        }

        LOGGER.info(MessageUtil.getMessage(
                "output.top.books"));

        for (BookBorrowStatistics item : statistics) {

            LOGGER.info(
                    MessageUtil.getMessage(
                            "output.book.statistics.format"),
                    item.getBookId(),
                    item.getBookTitle(),
                    item.getAuthor(),
                    item.getBorrowCount());
        }
    }

    /**
     * Displays book information.
     *
     * @param book the library book
     */
    private static void displayBook(Book book) {

        LOGGER.info(
                MessageUtil.getMessage("output.book.format"),
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getTotalCopies(),
                book.getAvailableCopies());
    }

    /**
     * Displays borrowing record information.
     *
     * @param record the borrowing record
     */
    private static void displayBorrowRecord(
            BorrowRecord record) {

        String returnedAt = record.getReturnedAt() == null
                ? MessageUtil.getMessage("borrow.status.active")
                : record.getReturnedAt().toString();

        LOGGER.info(
                MessageUtil.getMessage(
                        "output.borrow.record.format"),
                record.getId(),
                record.getMemberId(),
                record.getBookId(),
                record.getBorrowedAt(),
                returnedAt);
    }

    /**
     * Reads a string from console input.
     *
     * @param scanner the input scanner
     * @param messageKey the input prompt key
     * @return the entered string
     * @throws java.util.NoSuchElementException if input ends
     */
    private static String readString(
            Scanner scanner, String messageKey) {

        LOGGER.info(MessageUtil.getMessage(messageKey));

        return scanner.nextLine().strip();
    }

    /**
     * Reads an integer from console input.
     *
     * @param scanner the input scanner
     * @param messageKey the input prompt key
     * @return the entered integer
     * @throws IllegalArgumentException if input is invalid
     * @throws java.util.NoSuchElementException if input ends
     */
    private static int readInt(
            Scanner scanner, String messageKey) {

        String input = readString(scanner, messageKey);

        try {

            return Integer.parseInt(input);

        } catch (NumberFormatException exception) {

            throw new IllegalArgumentException(
                    MessageUtil.getMessage(
                            "input.number.invalid"),
                    exception);
        }
    }

    /**
     * Reads a long integer from console input.
     *
     * @param scanner the input scanner
     * @param messageKey the input prompt key
     * @return the entered long integer
     * @throws IllegalArgumentException if input is invalid
     * @throws java.util.NoSuchElementException if input ends
     */
    private static long readLong(
            Scanner scanner, String messageKey) {

        String input = readString(scanner, messageKey);

        try {

            return Long.parseLong(input);

        } catch (NumberFormatException exception) {

            throw new IllegalArgumentException(
                    MessageUtil.getMessage(
                            "input.number.invalid"),
                    exception);
        }
    }
}
