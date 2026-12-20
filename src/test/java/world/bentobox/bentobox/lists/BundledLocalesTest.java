package world.bentobox.bentobox.lists;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Checks that the bundled locale files hold text under the keys the code looks up.
 */
class BundledLocalesTest {

    private static final File LOCALES = new File("src/main/resources/locales");

    /**
     * The coop text was once filed under uncoop, so players saw the raw key (#3161).
     */
    @ParameterizedTest
    @ValueSource(strings = { "commands.island.team.coop.is-full", "commands.island.team.trust.is-full" })
    void testKeyInEveryLocale(String key) throws Exception {
        File[] files = LOCALES.listFiles((dir, name) -> name.endsWith(".yml"));
        assertNotNull(files);
        assertTrue(files.length > 0);
        for (File file : files) {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(file);
            assertFalse(yaml.getString(key, "").isBlank(), file.getName() + " has no text for " + key);
        }
    }
}
