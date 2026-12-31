
package com.library.util;

import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * Provides access to application messages.
 */
public final class MessageUtil {

    private static final ResourceBundle MESSAGES =
            ResourceBundle.getBundle("messages");

    /**
     * Prevents utility class instantiation.
     */
    private MessageUtil() {
    }

    /**
     * Retrieves the message for the given key.
     *
     * @param key the message key
     * @return the application message
     * @throws MissingResourceException if the key does not exist
     * @throws NullPointerException if the key is null
     */
    public static String getMessage(String key) {

        return MESSAGES.getString(key);
    }
}
