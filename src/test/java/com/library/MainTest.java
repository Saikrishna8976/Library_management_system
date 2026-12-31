
package com.library;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import com.library.util.MessageUtil;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests application lifecycle logging.
 */
class MainTest {

    /**
     * Verifies application startup and shutdown logging.
     */
    @Test
    void shouldLogApplicationLifecycle() {

        Logger logger =
                (Logger) LoggerFactory.getLogger(Main.class);

        ListAppender<ILoggingEvent> appender =
                new ListAppender<>();

        appender.start();
        logger.addAppender(appender);

        try {

            Main.main(new String[0]);

            assertTrue(appender.list.stream()
                    .anyMatch(event ->
                            Level.INFO.equals(event.getLevel())
                            && MessageUtil.getMessage(
                                    "application.start")
                            .equals(event.getFormattedMessage())));

            assertTrue(appender.list.stream()
                    .anyMatch(event ->
                            Level.INFO.equals(event.getLevel())
                            && MessageUtil.getMessage(
                                    "application.stop")
                            .equals(event.getFormattedMessage())));

        } finally {

            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
