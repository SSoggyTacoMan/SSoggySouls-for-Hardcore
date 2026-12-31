package org.ssoggy.ssoggysouls.hrm.dlc.shared;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.ssoggy.ssoggysouls.PluginContext;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DlcServicesTest {

    private File tempFolder;
    private PluginContext context;
    private Logger logger;

    // NOTE: DlcServices.shutdown() is intentionally not exercised here. It calls
    // DlcStorage.shutdownWriter(), which permanently stops the shared SAVE_EXECUTOR
    // for the whole test JVM and would break every DLC test that runs afterwards.
    // It is a once-per-process server-stop hook.

    @BeforeEach
    void setup() throws IOException {
        tempFolder = Files.createTempDirectory("dlcservices-test").toFile();
        logger = mock(Logger.class);
        context = mock(PluginContext.class);
        when(context.getLogger()).thenReturn(logger);
        when(context.getDataFolder()).thenReturn(tempFolder);
    }

    @AfterEach
    void tearDown() {
        File rplus = new File(tempFolder, "revivalplus");
        if (rplus.exists()) {
            File[] files = rplus.listFiles();
            if (files != null) {
                for (File f : files) {
                    f.delete();
                }
            }
            rplus.delete();
        }
        tempFolder.delete();
    }

    @Test
    void testInitMarksInitializedAndExposesStorages() {
        DlcServices.init(context);

        assertTrue(DlcServices.isInitialized());
        assertNotNull(DlcServices.statsStorage());
        assertNotNull(DlcServices.socialStorage());
        assertNotNull(DlcServices.usernameStorage());
        assertNotNull(DlcServices.deathStorage());
        assertSame(logger, DlcServices.logger());
    }

    @Test
    void testInitCreatesRevivalplusStorageFiles() {
        DlcServices.init(context);

        File rplus = new File(tempFolder, "revivalplus");
        assertTrue(rplus.isDirectory());
        assertTrue(new File(rplus, "stats.properties").isFile());
        assertTrue(new File(rplus, "social.properties").isFile());
        assertTrue(new File(rplus, "usernamecache.properties").isFile());
        assertTrue(new File(rplus, "deaths.properties").isFile());
    }

    @Test
    void testStoragesPersistValues() {
        DlcServices.init(context);

        DlcServices.statsStorage().setValue("table", "key", "value");
        DlcServices.statsStorage().saveNow();

        DlcServices.init(context);

        assertEquals("value", DlcServices.statsStorage().getValue("table", "key"));
    }

    @Test
    void testAccessorsThrowWhenNotInitialized() throws Exception {
        Field initialized = DlcServices.class.getDeclaredField("initialized");
        initialized.setAccessible(true);
        boolean previous = initialized.getBoolean(null);
        initialized.setBoolean(null, false);
        try {
            assertFalse(DlcServices.isInitialized());
            assertThrows(IllegalStateException.class, DlcServices::statsStorage);
            assertThrows(IllegalStateException.class, DlcServices::socialStorage);
            assertThrows(IllegalStateException.class, DlcServices::usernameStorage);
            assertThrows(IllegalStateException.class, DlcServices::deathStorage);
            assertThrows(IllegalStateException.class, DlcServices::logger);
        } finally {
            initialized.setBoolean(null, previous);
        }
    }
}
