
package com.library.repository;

import com.library.config.DatabaseConnection;
import com.library.model.Member;
import com.library.util.MessageUtil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Objects;

/**
 * Manages member persistence operations.
 */
public class MemberRepository {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(MemberRepository.class);

    private static final String INSERT_MEMBER = """
            INSERT INTO member (name, email)
            VALUES (?, ?)
            RETURNING id, name, email, created_at
            """;

    private final DatabaseConnection database;

    /**
     * Initializes the member repository.
     *
     * @param database the database connection provider
     * @throws NullPointerException if the provider is null
     */
    public MemberRepository(DatabaseConnection database) {
        this.database = Objects.requireNonNull(database);
    }

    /**
     * Registers a new library member.
     *
     * @param name the member name
     * @param email the member email
     * @return the registered member
     * @throws IllegalArgumentException if input is invalid
     * @throws SQLException if insertion fails
     */
    public Member addMember(String name, String email)
            throws SQLException {

        validateMember(name, email);

        Member member;

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(INSERT_MEMBER)) {

            statement.setString(1, name);
            statement.setString(2, email);

            try (ResultSet result = statement.executeQuery()) {

                if (!result.next()) {
                    throw new SQLException(
                            MessageUtil.getMessage(
                                    "member.add.failed"));
                }

                member = mapMember(result);
            }

        } catch (SQLException exception) {

            if ("23505".equals(exception.getSQLState())) {

                LOGGER.warn(MessageUtil.getMessage(
                        "member.email.duplicate"));

            } else {

                LOGGER.error("{} SQLSTATE: {}",
                        MessageUtil.getMessage(
                                "member.add.failed"),
                        exception.getSQLState());
            }

            throw exception;
        }

        LOGGER.info("{} Member ID: {}",
                MessageUtil.getMessage("member.add.success"),
                member.getId());

        return member;
    }

    /**
     * Validates member registration details.
     *
     * @param name the member name
     * @param email the member email
     * @throws IllegalArgumentException if input is invalid
     */
    private void validateMember(String name, String email) {

        if (name == null || name.isBlank()) {

            throw new IllegalArgumentException(
                    MessageUtil.getMessage(
                            "member.name.invalid"));
        }

        if (email == null || email.isBlank()) {

            throw new IllegalArgumentException(
                    MessageUtil.getMessage(
                            "member.email.invalid"));
        }
    }

    /**
     * Maps a database row to a member object.
     *
     * @param result the database result set
     * @return the mapped member
     * @throws SQLException if reading the row fails
     */
    private Member mapMember(ResultSet result)
            throws SQLException {

        return new Member(
                result.getLong("id"),
                result.getString("name"),
                result.getString("email"),
                result.getObject(
                        "created_at", OffsetDateTime.class));
    }
}
