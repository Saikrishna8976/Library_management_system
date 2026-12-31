
package com.library.util;

import org.junit.jupiter.api.Test;

import java.util.MissingResourceException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests application message retrieval.
 */
class MessageUtilTest {

    /**
     * Verifies retrieval of an existing message.
     */
    @Test
    void shouldReturnMessageForValidKey() {
        assertEquals(
                "No copies are available.",
                MessageUtil.getMessage("book.unavailable"));
    }

    /**
     * Verifies rejection of an unknown message key.
     */
    @Test
    void shouldThrowExceptionForInvalidKey() {
        assertThrows(
                MissingResourceException.class,
                () -> MessageUtil.getMessage("invalid.key"));
    }

    /**
     * Verifies rejection of a null message key.
     */
    @Test
    void shouldThrowExceptionForNullKey() {
        assertThrows(
                NullPointerException.class,
                () -> MessageUtil.getMessage(null));
    }

    /**
     * Verifies rejection of an empty message key.
     */
    @Test
    void shouldThrowExceptionForEmptyKey() {
        assertThrows(
                MissingResourceException.class,
                () -> MessageUtil.getMessage(""));
    }
}
