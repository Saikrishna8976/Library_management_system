
package com.library;

import com.library.util.MessageUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Provides the application entry point.
 */
public class Main {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(Main.class);

    /**
     * Starts the application.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {

        LOGGER.info(MessageUtil.getMessage("application.start"));

        LOGGER.info(MessageUtil.getMessage("application.stop"));
    }
}
