package org.ssoggy.ssoggysouls;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PluginContextTest {

    private PluginContext context;
    private Logger logger;
    private File dataFolder;

    @BeforeEach
    void setup() {
        logger = mock(Logger.class);
        dataFolder = new File("build/tmp/plugin-context-test");
        context = mock(PluginContext.class);
        when(context.getLogger()).thenReturn(logger);
        when(context.getDataFolder()).thenReturn(dataFolder);
        when(context.getDefaultLives()).thenReturn(3);
        when(context.isDebugMode()).thenReturn(true);
        when(context.getConfigString("db.host", "localhost")).thenReturn("example.db");
        when(context.getConfigInt("db.port", 3306)).thenReturn(1234);
    }

    @Test
    void testContractAccessors() {
        assertSame(logger, context.getLogger());
        assertSame(dataFolder, context.getDataFolder());
        assertEquals(3, context.getDefaultLives());
        assertTrue(context.isDebugMode());
    }

    @Test
    void testConfigAccessors() {
        assertEquals("example.db", context.getConfigString("db.host", "localhost"));
        assertEquals(1234, context.getConfigInt("db.port", 3306));
    }

    @Test
    void testDebugForwardsMessage() {
        context.debug("hello debug");
        verify(context).debug("hello debug");
    }

    @Test
    void testAnonymousImplementation() {
        PluginContext impl = new PluginContext() {
            @Override
            public Logger getLogger() {
                return logger;
            }

            @Override
            public File getDataFolder() {
                return dataFolder;
            }

            @Override
            public int getDefaultLives() {
                return 5;
            }

            @Override
            public boolean isDebugMode() {
                return false;
            }

            @Override
            public void debug(String message) {
            }

            @Override
            public String getConfigString(String path, String defaultValue) {
                return defaultValue;
            }

            @Override
            public int getConfigInt(String path, int defaultValue) {
                return defaultValue;
            }
        };

        assertSame(logger, impl.getLogger());
        assertSame(dataFolder, impl.getDataFolder());
        assertEquals(5, impl.getDefaultLives());
        assertFalse(impl.isDebugMode());
        assertEquals("fallback", impl.getConfigString("any", "fallback"));
        assertEquals(42, impl.getConfigInt("any", 42));
    }
}
