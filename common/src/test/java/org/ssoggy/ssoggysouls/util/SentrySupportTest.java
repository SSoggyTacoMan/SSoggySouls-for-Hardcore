package org.ssoggy.ssoggysouls.util;

import org.junit.jupiter.api.Test;

import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class SentrySupportTest {

    @Test
    void testInitWithoutDsnIsNoop() {
        // SENTRY_DSN must be absent for this test; skip if the environment sets it.
        assumeTrue(System.getenv("SENTRY_DSN") == null || System.getenv("SENTRY_DSN").isBlank());

        Logger logger = mock(Logger.class);
        assertDoesNotThrow(() -> SentrySupport.init(logger, "test-release"));

        // No DSN means Sentry.init is never reached, so nothing can fail and
        // the logger must stay quiet.
        verify(logger, never()).warning(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void testCloseWithoutInitIsNoop() {
        // close() early-returns when init never ran; must not touch the Sentry API.
        assertDoesNotThrow(SentrySupport::close);
    }
}
