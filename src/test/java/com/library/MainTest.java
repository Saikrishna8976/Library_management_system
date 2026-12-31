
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

            assertEquals(2, appender.list.size());

            assertEquals(
                    MessageUtil.getMessage("application.start"),
                    appender.list.get(0).getFormattedMessage());

            assertEquals(
                    MessageUtil.getMessage("application.stop"),
                    appender.list.get(1).getFormattedMessage());

            assertEquals(Level.INFO,
                    appender.list.get(0).getLevel());

            assertEquals(Level.INFO,
                    appender.list.get(1).getLevel());

        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
