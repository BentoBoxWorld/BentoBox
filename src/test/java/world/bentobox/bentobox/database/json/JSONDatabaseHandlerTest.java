package world.bentobox.bentobox.database.json;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;

import com.google.gson.annotations.Expose;

import world.bentobox.bentobox.CommonTestSetup;
import world.bentobox.bentobox.database.DatabaseConnector;
import world.bentobox.bentobox.database.objects.DataObject;

/**
 * Tests the order in which {@link JSONDatabaseHandler} writes and deletes files.
 */
class JSONDatabaseHandlerTest extends CommonTestSetup {

    public static class TestDataObject implements DataObject {
        @Expose
        private String uniqueId = "test";
        @Expose
        private int count;

        @Override
        public String getUniqueId() { return uniqueId; }
        @Override
        public void setUniqueId(String uniqueId) { this.uniqueId = uniqueId; }
    }

    @TempDir
    private File dataFolder;
    @Mock
    private DatabaseConnector connector;

    private JSONDatabaseHandler<TestDataObject> handler;
    private TestDataObject obj;
    private Path file;

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        when(plugin.getDataFolder()).thenReturn(dataFolder);
        when(plugin.isEnabled()).thenReturn(true);
        handler = new JSONDatabaseHandler<>(plugin, TestDataObject.class, connector);
        obj = new TestDataObject();
        file = dataFolder.toPath().resolve("database/TestDataObject/test.json");
    }

    private void assertSavedCount(int count) throws Exception {
        String json = Files.readString(file).replace(" ", "");
        assertTrue(json.contains("\"count\":" + count), json);
    }

    @Test
    void testSaveObjectNowIsNotOverwrittenByQueuedSave() throws Exception {
        obj.count = 1;
        CompletableFuture<Boolean> queued = handler.saveObject(obj);
        assertFalse(queued.isDone());
        obj.count = 2;

        assertTrue(handler.saveObjectNow(obj).getNow(false));
        handler.flush();

        assertTrue(queued.getNow(false));
        assertSavedCount(2);
    }

    /**
     * Addons are disabled before the shutdown flush, so their saves must not be replaced by older queued ones.
     */
    @Test
    void testSaveWhileDisabledIsNotOverwrittenByQueuedSave() throws Exception {
        obj.count = 1;
        handler.saveObject(obj);
        obj.count = 2;
        when(plugin.isEnabled()).thenReturn(false);

        assertTrue(handler.saveObject(obj).getNow(false));
        handler.flush();

        assertSavedCount(2);
    }

    @Test
    void testDeleteWhileDisabledIsNotUndoneByQueuedSave() throws Exception {
        handler.saveObject(obj);
        when(plugin.isEnabled()).thenReturn(false);

        handler.deleteObject(obj);
        handler.flush();

        assertFalse(Files.exists(file));
    }
}
