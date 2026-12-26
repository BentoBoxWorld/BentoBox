package world.bentobox.bentobox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.lang.reflect.Field;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;

import world.bentobox.bentobox.api.configuration.Config;
import world.bentobox.bentobox.database.DatabaseSetup.DatabaseType;

/**
 * Tests that {@link BentoBox#loadSettings()} refuses database types that are no longer supported.
 */
class BentoBoxLoadSettingsTest extends CommonTestSetup {

    @TempDir
    private File dataFolder;
    @Mock
    private Config<Settings> config;

    private Settings loaded;

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        loaded = new Settings();
        when(config.loadConfigObject()).thenReturn(loaded);
        when(plugin.getDataFolder()).thenReturn(dataFolder);
        Field field = BentoBox.class.getDeclaredField("configObject");
        field.setAccessible(true);
        field.set(plugin, config);
        doCallRealMethod().when(plugin).loadSettings();
    }

    @ParameterizedTest
    @EnumSource(DatabaseType.class)
    void testOnlyYamlTypesAreRefused(DatabaseType type) {
        loaded.setDatabaseType(type);
        boolean yaml = type.name().startsWith("YAML");

        assertEquals(yaml, type.isDiscontinued());
        if (yaml) {
            assertFalse(plugin.loadSettings());
            verify(plugin).logError(contains("YAML databases are no longer supported"));
        } else {
            assertTrue(plugin.loadSettings());
            verify(plugin, never()).logError(anyString());
        }
    }
}
