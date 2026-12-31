
package com.library.repository;

import com.library.config.DatabaseConnection;
import com.library.model.Member;
import com.library.support.TestDatabase;
import com.library.util.MessageUtil;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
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
     *
     * @throws SQLException if database verification fails
     */
    @BeforeEach
    void setUp() throws SQLException {

        database = TestDatabase.createProvider();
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

                assertEquals(
                        member.getId(),
                        result.getLong("id"));

                assertEquals(
                        "Rahul",
                        result.getString("name"));

                assertEquals(
                        email,
                        result.getString("email"));

                assertEquals(
                        member.getCreatedAt().toInstant(),
                        result.getObject(
                                "created_at",
                                OffsetDateTime.class).toInstant());

                assertFalse(result.next());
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
     * Verifies that duplicate registration preserves existing data.
     *
     * @throws SQLException if a database operation fails
     */
    @Test
    void shouldPreserveMemberAfterDuplicateRegistration()
            throws SQLException {

        Member original = repository.addMember("Rahul", email);

        assertThrows(
                SQLException.class,
                () -> repository.addMember("Arun", email));

        String sql = """
                SELECT id, name
                FROM member
                WHERE email = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, email);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());
                assertEquals(original.getId(), result.getLong("id"));
                assertEquals("Rahul", result.getString("name"));
                assertFalse(result.next());
            }
        }
    }

    /**
     * Verifies rejection of a null member name.
     */
    @Test
    void shouldRejectNullName() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> repository.addMember(null, email));

        assertEquals(
                MessageUtil.getMessage("member.name.invalid"),
                exception.getMessage());
    }

    /**
     * Verifies rejection of an empty member name.
     */
    @Test
    void shouldRejectEmptyName() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addMember("", email));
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

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> repository.addMember("Rahul", null));

        assertEquals(
                MessageUtil.getMessage("member.email.invalid"),
                exception.getMessage());
    }

    /**
     * Verifies rejection of an empty email.
     */
    @Test
    void shouldRejectEmptyEmail() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addMember("Rahul", ""));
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

        Member member = repository.addMember("O'Connor", email);

        assertEquals("O'Connor", member.getName());

        String sql = """
                SELECT name
                FROM member
                WHERE id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, member.getId());

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());
                assertEquals("O'Connor", result.getString("name"));
            }
        }
    }

    /**
     * Verifies handling of Unicode member names.
     *
     * @throws SQLException if insertion fails
     */
    @Test
    void shouldAcceptUnicodeMemberName() throws SQLException {

        String name = "தமிழ்";

        Member member = repository.addMember(name, email);

        assertEquals(name, member.getName());
    }

    /**
     * Verifies rejection of a null database provider.
     */
    @Test
    void shouldRejectNullDatabaseProvider() {

        assertThrows(
                NullPointerException.class,
                () -> new MemberRepository(null));
    }

    /**
     * Verifies that invalid registration does not insert data.
     *
     * @throws SQLException if verification fails
     */
    @Test
    void shouldNotPersistInvalidMember() throws SQLException {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.addMember("   ", email));

        String sql = """
                SELECT COUNT(*)
                FROM member
                WHERE email = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, email);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());
                assertEquals(0, result.getLong(1));
            }
        }
    }
}
