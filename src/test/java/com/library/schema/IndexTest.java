
package com.library.schema;

import com.library.config.DatabaseConnection;
import com.library.support.TestDatabase;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests required database indexes.
 */
class IndexTest {

    private DatabaseConnection database;

    /**
     * Initializes the test database provider.
     *
     * @throws SQLException if database verification fails
     */
    @BeforeEach
    void setUp() throws SQLException {

        database = TestDatabase.createProvider();
    }

    /**
     * Checks whether a valid index exists for a column.
     *
     * @param tableName the database table name
     * @param indexName the database index name
     * @param columnName the indexed column name
     * @return true if the required index exists
     * @throws SQLException if retrieval fails
     */
    private boolean indexExists(
            String tableName,
            String indexName,
            String columnName)
            throws SQLException {

        String sql = """
                SELECT 1
                FROM pg_index i
                INNER JOIN pg_class t
                    ON t.oid = i.indrelid
                INNER JOIN pg_class idx
                    ON idx.oid = i.indexrelid
                INNER JOIN pg_namespace n
                    ON n.oid = t.relnamespace
                INNER JOIN pg_attribute a
                    ON a.attrelid = t.oid
                   AND a.attnum = i.indkey[0]
                WHERE n.nspname = ?
                  AND t.relname = ?
                  AND idx.relname = ?
                  AND a.attname = ?
                  AND i.indisvalid = TRUE
                  AND i.indisready = TRUE
                  AND i.indpred IS NULL
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, "public");
            statement.setString(2, tableName);
            statement.setString(3, indexName);
            statement.setString(4, columnName);

            try (ResultSet result = statement.executeQuery()) {

                return result.next();
            }
        }
    }

    /**
     * Checks whether a column has a valid unique index.
     *
     * @param tableName the database table name
     * @param columnName the database column name
     * @return true if a unique index exists
     * @throws SQLException if retrieval fails
     */
    private boolean uniqueIndexExists(
            String tableName, String columnName)
            throws SQLException {

        String sql = """
                SELECT 1
                FROM pg_index i
                INNER JOIN pg_class t
                    ON t.oid = i.indrelid
                INNER JOIN pg_namespace n
                    ON n.oid = t.relnamespace
                INNER JOIN pg_attribute a
                    ON a.attrelid = t.oid
                   AND a.attnum = i.indkey[0]
                WHERE n.nspname = ?
                  AND t.relname = ?
                  AND a.attname = ?
                  AND i.indisunique = TRUE
                  AND i.indisvalid = TRUE
                  AND i.indisready = TRUE
                  AND i.indnkeyatts = 1
                  AND i.indpred IS NULL
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, "public");
            statement.setString(2, tableName);
            statement.setString(3, columnName);

            try (ResultSet result = statement.executeQuery()) {

                return result.next();
            }
        }
    }

    /**
     * Verifies the member foreign key index exists.
     *
     * @throws SQLException if retrieval fails
     */
    @Test
    void shouldHaveMemberIdIndex() throws SQLException {

        assertTrue(indexExists(
                "borrow_record",
                "idx_borrow_record_member_id",
                "member_id"));
    }

    /**
     * Verifies the book foreign key index exists.
     *
     * @throws SQLException if retrieval fails
     */
    @Test
    void shouldHaveBookIdIndex() throws SQLException {

        assertTrue(indexExists(
                "borrow_record",
                "idx_borrow_record_book_id",
                "book_id"));
    }

    /**
     * Verifies email uniqueness is supported by an index.
     *
     * @throws SQLException if retrieval fails
     */
    @Test
    void shouldHaveUniqueEmailIndex() throws SQLException {

        assertTrue(uniqueIndexExists(
                "member", "email"));
    }

    /**
     * Verifies the member primary key index exists.
     *
     * @throws SQLException if retrieval fails
     */
    @Test
    void shouldHaveMemberPrimaryKeyIndex()
            throws SQLException {

        assertTrue(uniqueIndexExists(
                "member", "id"));
    }

    /**
     * Verifies the book primary key index exists.
     *
     * @throws SQLException if retrieval fails
     */
    @Test
    void shouldHaveBookPrimaryKeyIndex()
            throws SQLException {

        assertTrue(uniqueIndexExists(
                "book", "id"));
    }

    /**
     * Verifies the borrowing record primary key index exists.
     *
     * @throws SQLException if retrieval fails
     */
    @Test
    void shouldHaveBorrowRecordPrimaryKeyIndex()
            throws SQLException {

        assertTrue(uniqueIndexExists(
                "borrow_record", "id"));
    }
}
