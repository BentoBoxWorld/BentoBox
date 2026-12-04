package world.bentobox.bentobox.api.addons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

/**
 * Tests for how a {@link Pladdon} handles being dropped into the wrong folder.
 */
class PladdonTest {

    @TempDir
    Path plugins;

    private Pladdon pladdon;
    private Addon addon;

    @BeforeEach
    void setUp() {
        pladdon = mock(Pladdon.class, Mockito.CALLS_REAL_METHODS);
        addon = mock(Addon.class);
        doReturn(addon).when(pladdon).getAddon();
        doReturn(Logger.getAnonymousLogger()).when(pladdon).getLogger();
    }

    private File jarIn(Path folder) throws IOException {
        Files.createDirectories(folder);
        File jar = folder.resolve("BSkyBlock-1.0.jar").toFile();
        Files.writeString(jar.toPath(), "jar");
        doReturn(jar).when(pladdon).getJarFile();
        return jar;
    }

    @Test
    void testIsInAddonsFolder() {
        assertTrue(Pladdon.isInAddonsFolder(new File("plugins/BentoBox/addons/a.jar")));
        assertFalse(Pladdon.isInAddonsFolder(new File("plugins/a.jar")));
        assertFalse(Pladdon.isInAddonsFolder(new File("plugins/Other/addons/a.jar")));
        assertFalse(Pladdon.isInAddonsFolder(new File("a.jar")));
    }

    @Test
    void testOnLoadInAddonsFolderDoesNothing() throws IOException {
        File jar = jarIn(plugins.resolve("BentoBox").resolve("addons"));
        pladdon.onLoad();
        assertFalse(pladdon.isMisplaced());
        assertTrue(jar.exists());
        pladdon.onDisable();
        verify(addon).onDisable();
    }

    @Test
    void testOnLoadInPluginsFolderMovesJar() throws IOException {
        File jar = jarIn(plugins);
        pladdon.onLoad();
        assertTrue(pladdon.isMisplaced());
        assertFalse(jar.exists());
        assertTrue(plugins.resolve("BentoBox/addons/BSkyBlock-1.0.jar").toFile().exists());
        assertEquals("general.misplaced-addon.moved", pladdon.getMisplacedMessageKey());
        // The addon never ran, so it must not be disabled
        pladdon.onDisable();
        verify(addon, never()).onDisable();
    }

    @Test
    void testOnLoadWithCopyAlreadyInAddonsFolder() throws IOException {
        Path addons = plugins.resolve("BentoBox").resolve("addons");
        Files.createDirectories(addons);
        Files.writeString(addons.resolve("BSkyBlock-1.0.jar"), "other");
        File jar = jarIn(plugins);
        pladdon.onLoad();
        assertTrue(pladdon.isMisplaced());
        assertTrue(jar.exists());
        assertEquals("other", Files.readString(addons.resolve("BSkyBlock-1.0.jar")));
        assertEquals("general.misplaced-addon.duplicate", pladdon.getMisplacedMessageKey());
    }

    @Test
    void testSourceJar() {
        File plain = new File("plugins/a.jar");
        assertEquals(plain, Pladdon.sourceJar(plain));
        assertEquals(new File("plugins/a.jar"), Pladdon.sourceJar(new File("plugins/.paper-remapped/a.jar")));
        assertNull(Pladdon.sourceJar(new File("plugins/.paper-remapped/unknown-origin/a-1796357134252.jar")));
        assertNull(Pladdon.sourceJar(new File("plugins/.paper-remapped/extra-plugins/a-1796357134252.jar")));
    }

    /**
     * Paper before 26.1 remaps a Pladdon that BentoBox loads from its addons folder into
     * {@code .paper-remapped/unknown-origin}. That is not a misplaced jar.
     */
    @Test
    void testOnLoadRemappedFromAddonsFolderDoesNothing() throws IOException {
        Path addons = plugins.resolve("BentoBox").resolve("addons");
        Files.createDirectories(addons);
        Files.writeString(addons.resolve("BSkyBlock-1.0.jar"), "jar");
        File remapped = jarIn(plugins.resolve(".paper-remapped").resolve("unknown-origin"));
        pladdon.onLoad();
        assertFalse(pladdon.isMisplaced());
        assertTrue(remapped.exists());
        assertTrue(addons.resolve("BSkyBlock-1.0.jar").toFile().exists());
        assertFalse(plugins.resolve(".paper-remapped/unknown-origin/BentoBox").toFile().exists());
        pladdon.onDisable();
        verify(addon).onDisable();
    }

    /**
     * A jar in the plugins folder on Paper before 26.1 is loaded from its remapped copy in
     * {@code .paper-remapped}. The jar the admin installed is the one that must move.
     */
    @Test
    void testOnLoadRemappedFromPluginsFolderMovesOriginalJar() throws IOException {
        Files.writeString(plugins.resolve("BSkyBlock-1.0.jar"), "jar");
        File remapped = jarIn(plugins.resolve(".paper-remapped"));
        pladdon.onLoad();
        assertTrue(pladdon.isMisplaced());
        assertTrue(remapped.exists());
        assertFalse(plugins.resolve("BSkyBlock-1.0.jar").toFile().exists());
        assertTrue(plugins.resolve("BentoBox/addons/BSkyBlock-1.0.jar").toFile().exists());
        assertEquals("general.misplaced-addon.moved", pladdon.getMisplacedMessageKey());
    }
}
