
package com.library.model;

import java.time.OffsetDateTime;

/**
 * Represents a registered library member.
 */
public final class Member {

    private final long id;
    private final String name;
    private final String email;
    private final OffsetDateTime createdAt;

    /**
     * Initializes a library member.
     *
     * @param id the member ID
     * @param name the member name
     * @param email the member email
     * @param createdAt the registration timestamp
     */
    public Member(long id, String name,
                  String email, OffsetDateTime createdAt) {

        this.id = id;
        this.name = name;
        this.email = email;
        this.createdAt = createdAt;
    }

    /**
     * Retrieves the member ID.
     *
     * @return the member ID
     */
    public long getId() {
        return id;
    }

    /**
     * Retrieves the member name.
     *
     * @return the member name
     */
    public String getName() {
        return name;
    }

    /**
     * Retrieves the member email.
     *
     * @return the member email
     */
    public String getEmail() {
        return email;
    }

    /**
     * Retrieves the registration timestamp.
     *
     * @return the registration timestamp
     */
    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
