
package com.library.repository;

import com.library.config.DatabaseConnection;
import com.library.model.Member;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests member persistence operations.
 */
class MemberRepositoryTest {

    private DatabaseConnection database;
    private MemberRepository repository;
    private String email;

    /**
     * Initializes the member repository for testing.
     */
    @BeforeEach
    void setUp() {

        String url = System.getenv("TEST_DB_URL");
        String username = System.getenv("TEST_DB_USER");
        String password = System.getenv("TEST_DB_PASSWORD");

        assertEquals(
                "jdbc:postgresql://localhost:5432/library_test_db",
                url);

        assertEquals("library_test_user", username);

        database = new DatabaseConnection(
                url, username, password);

        repository = new MemberRepository(database);

        email = UUID.randomUUID() + "@example.com";
    }

    /**
     * Removes member data created by the current test.
     *
     * @throws SQLException if cleanup fails
     */
    @AfterEach
    void tearDown() throws SQLException {

        if (database == null || email == null) {
            return;
        }

        String sql = "DELETE FROM member WHERE email = ?";

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, email);
            statement.executeUpdate();
        }
    }

    /**
     * Verifies successful member creation.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAddValidMember() throws SQLException {

        Member member = repository.addMember("Rahul", email);

        assertNotNull(member);
        assertTrue(member.getId() > 0);
        assertEquals("Rahul", member.getName());
        assertEquals(email, member.getEmail());
        assertNotNull(member.getCreatedAt());
    }

    /**
     * Verifies that a member is persisted in the database.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldPersistMemberInDatabase() throws SQLException {

        Member member = repository.addMember("Rahul", email);

        String sql = """
                SELECT id, name, email, created_at
                FROM member
                WHERE id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, member.getId());

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());
                assertEquals(member.getId(),
                        result.getLong("id"));
                assertEquals("Rahul",
                        result.getString("name"));
                assertEquals(email,
                        result.getString("email"));
                assertNotNull(result.getObject("created_at"));
            }
        }
    }

    /**
     * Verifies rejection of duplicate email addresses.
     *
     * @throws SQLException if test setup fails
     */
    @Test
    void shouldRejectDuplicateEmail() throws SQLException {

        repository.addMember("Rahul", email);

        SQLException exception = assertThrows(
                SQLException.class,
                () -> repository.addMember("Arun", email));

        assertEquals("23505", exception.getSQLState());
    }

    /**
     * Verifies rejection of a null member name.
     */
    @Test
    void shouldRejectNullName() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addMember(null, email));
    }

    /**
     * Verifies rejection of a blank member name.
     */
    @Test
    void shouldRejectBlankName() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addMember("   ", email));
    }

    /**
     * Verifies rejection of a null email.
     */
    @Test
    void shouldRejectNullEmail() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addMember("Rahul", null));
    }

    /**
     * Verifies rejection of a blank email.
     */
    @Test
    void shouldRejectBlankEmail() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addMember("Rahul", "   "));
    }

    /**
     * Verifies handling of names containing apostrophes.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAcceptNameWithSpecialCharacters()
            throws SQLException {

        Member member =
                repository.addMember("O'Connor", email);

        assertEquals("O'Connor", member.getName());
    }
}
