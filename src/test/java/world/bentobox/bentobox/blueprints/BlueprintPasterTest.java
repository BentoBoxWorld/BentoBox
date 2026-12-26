package world.bentobox.bentobox.blueprints;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import world.bentobox.bentobox.CommonTestSetup;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.blueprints.dataobjects.BlueprintBlock;
import world.bentobox.bentobox.blueprints.dataobjects.BlueprintEntity;
import world.bentobox.bentobox.nms.PasteHandler;
import world.bentobox.bentobox.nms.fallback.PasteHandlerImpl;
import world.bentobox.bentobox.util.DefaultPasteUtil;
import world.bentobox.bentobox.util.Util;

/**
 * @author tastybento
 */
class BlueprintPasterTest extends CommonTestSetup {

    private BlueprintPaster bp;
    private BlueprintPaster bp2;

    @Mock
    private Blueprint blueprint;
    @Mock
    private BlueprintClipboard clipboard;
    // Not @Mock — PasteHandler has a static Bukkit.createBlockData() initializer that must not
    // run before MockBukkit is set up. We create this mock manually after super.setUp().
    private PasteHandler mockPaster;
    @Mock
    private BukkitTask mockTask;

    private MockedConstruction<PasteHandlerImpl> mockedFallback;

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();

        // Create PasteHandler mock manually — must happen after super.setUp() sets up MockBukkit,
        // otherwise PasteHandler's static Bukkit.createBlockData() initializer fails.
        mockPaster = mock(PasteHandler.class);

        // NMS: intercept Util.getPasteHandler() (static call in field initializer)
        mockedUtil.when(Util::getPasteHandler).thenReturn(mockPaster);
        when(mockPaster.pasteBlocks(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        when(mockPaster.pasteEntities(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));

        // Intercept new PasteHandlerImpl() (constructor call in field initializer)
        mockedFallback = Mockito.mockConstruction(PasteHandlerImpl.class, (mock, ctx) -> {
            when(mock.pasteBlocks(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));
            when(mock.pasteEntities(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        });

        // Chunk loading — complete synchronously so thenRun fires in the same call
        mockedUtil.when(() -> Util.getChunkAtAsync(any(Location.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        // Scheduler
        when(sch.runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong())).thenReturn(mockTask);

        // World
        when(world.getMaxHeight()).thenReturn(256);
        when(world.getMinHeight()).thenReturn(0);
        when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);

        // Location — override CommonTestSetup's (0,0,0) with real coords
        when(location.toVector()).thenReturn(new Vector(1, 2, 3));

        // Island
        when(island.getProtectionCenter()).thenReturn(location);
        // island.getOwner() already returns uuid (CommonTestSetup)

        // Clipboard
        when(clipboard.getBlueprint()).thenReturn(blueprint);

        // One batch per tick, so the state machine tests can step through each state
        plugin.getSettings().setPasteTimeBudget(0);

        // Construct instances (after all mocks are ready)
        bp = new BlueprintPaster(plugin, blueprint, world, island);
        bp2 = new BlueprintPaster(plugin, clipboard, location);
    }

    @Override
    @AfterEach
    public void tearDown() throws Exception {
        mockedFallback.close();
        super.tearDown();
    }

    // --- helpers ---

    /** Call paste() on the given paster and capture the scheduled Runnable. */
    private Runnable startPaste(BlueprintPaster paster) {
        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        paster.paste();
        verify(sch).runTaskTimer(eq(plugin), captor.capture(), anyLong(), anyLong());
        return captor.getValue();
    }

    /** Call paste(useNMS) on the given paster and capture the scheduled Runnable. */
    private Runnable startPaste(BlueprintPaster paster, boolean useNMS) {
        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        paster.paste(useNMS);
        verify(sch).runTaskTimer(eq(plugin), captor.capture(), anyLong(), anyLong());
        return captor.getValue();
    }

    // ===================== Constructor Tests =====================

    @Test
    void testConstructorWithClipboard() {
        assertNotNull(bp2);
    }

    @Test
    void testConstructorWithIsland() {
        assertNotNull(bp);
    }

    @Test
    void testConstructorWithIslandAndBedrock() {
        // bedrock (1,1,1) subtracted from center (1,2,3) → paste at (0,1,2)
        when(blueprint.getBedrock()).thenReturn(new Vector(1, 1, 1));
        BlueprintPaster bpBedrock = new BlueprintPaster(plugin, blueprint, world, island);
        assertNotNull(bpBedrock);
    }

    @Test
    void testConstructorYClampedToMaxHeight() {
        // center above world max — should clamp to maxHeight-1
        when(location.toVector()).thenReturn(new Vector(1, 300, 3));
        BlueprintPaster bpHigh = new BlueprintPaster(plugin, blueprint, world, island);
        assertNotNull(bpHigh);
    }

    @Test
    void testConstructorYClampedToMinHeight() {
        // center below world min — should clamp to minHeight
        when(location.toVector()).thenReturn(new Vector(1, -10, 3));
        BlueprintPaster bpLow = new BlueprintPaster(plugin, blueprint, world, island);
        assertNotNull(bpLow);
    }

    // ===================== paste() Tests =====================

    @Test
    void testPasteReturnsNonNullFuture() {
        assertNotNull(bp.paste());
    }

    @Test
    void testPasteSchedulesTimerTask() {
        bp.paste();
        verify(sch).runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong());
    }

    @Test
    void testPasteUseNMSFalse() {
        CompletableFuture<Boolean> result = bp.paste(false);
        assertNotNull(result);
        verify(sch).runTaskTimer(eq(plugin), any(Runnable.class), anyLong(), anyLong());
    }

    @Test
    void testPasteShowsOwnerProgressInActionBarNotChat() {
        // island has owner uuid → User backed by mockPlayer
        Runnable task = startPaste(bp);
        task.run(); // CHUNK_LOAD → BLOCKS
        task.run(); // BLOCKS: progress is shown
        verify(mockPlayer, Mockito.atLeastOnce()).sendActionBar(any(net.kyori.adventure.text.Component.class));
        // Chat is not used for status
        checkSpigotMessage("commands.island.create.pasting.estimated-time", 0);
        checkSpigotMessage("commands.island.create.pasting.blocks", 0);
        checkSpigotMessage("commands.island.create.pasting.progress", 0);
    }

    @Test
    void testClipboardPasteShowsProgressToWatcher() {
        // clipboard paste: island==null → no owner, so only someone named sees progress
        User watcher = mock(User.class);
        Runnable task = startPaste(bp2.withProgress(watcher));
        task.run(); // CHUNK_LOAD → BLOCKS
        task.run(); // BLOCKS: progress is shown
        verify(watcher, Mockito.atLeastOnce()).sendActionBar(eq("commands.island.create.pasting.progress"),
                eq("[number]"), Mockito.anyString());
    }

    @Test
    void testPasteNoOwnerNoMessages() {
        // clipboard paste: island==null → no owner → no messages
        bp2.paste();
        checkSpigotMessage("commands.island.create.pasting.estimated-time", 0);
    }

    @Test
    void testPasteNullBlueprintMapsUseEmptyMaps() {
        // null getBlocks/getAttached/getEntities → uses empty maps → no NPE
        assertDoesNotThrow(() -> bp.paste());
    }

    // ===================== State Machine Tests =====================

    @Test
    void testStateChunkLoadToBlocks() {
        Runnable task = startPaste(bp);
        // Run 1: CHUNK_LOAD → loadChunk() → (thenRun synchronous) → state=BLOCKS
        task.run();
        mockedUtil.verify(() -> Util.getChunkAtAsync(any(Location.class)));
    }

    @Test
    void testStateBlocksEmptyToAttachments() {
        Runnable task = startPaste(bp);
        task.run(); // CHUNK_LOAD → BLOCKS
        task.run(); // BLOCKS (empty) → ATTACHMENTS
        // No exception = state transition succeeded
    }

    @Test
    void testStateAttachmentsEmptyToEntities() {
        Runnable task = startPaste(bp);
        task.run(); // CHUNK_LOAD → BLOCKS
        task.run(); // BLOCKS → ATTACHMENTS
        task.run(); // ATTACHMENTS → ENTITIES
    }

    @Test
    void testStateEntitiesEmptyDone_Overworld() {
        when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);
        Runnable task = startPaste(bp);
        task.run(); task.run(); task.run();
        task.run(); // ENTITIES (empty) → DONE + dimension-done message
        checkSpigotMessage("commands.island.create.pasting.dimension-done", 1);
    }

    @Test
    void testStateEntitiesEmptyDone_Nether() {
        when(world.getEnvironment()).thenReturn(World.Environment.NETHER);
        Runnable task = startPaste(bp);
        task.run(); task.run(); task.run();
        task.run();
        checkSpigotMessage("commands.island.create.pasting.dimension-done", 1);
    }

    @Test
    void testStateEntitiesEmptyDone_End() {
        when(world.getEnvironment()).thenReturn(World.Environment.THE_END);
        Runnable task = startPaste(bp);
        task.run(); task.run(); task.run();
        task.run();
        checkSpigotMessage("commands.island.create.pasting.dimension-done", 1);
    }

    @Test
    void testStateDoneCompletesClipboardPos() {
        // clipboard paste (island==null): cancelTask sets pos1/pos2 on clipboard
        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        bp2.paste();
        verify(sch).runTaskTimer(eq(plugin), captor.capture(), anyLong(), anyLong());
        Runnable task = captor.getValue();

        task.run(); task.run(); task.run(); task.run();
        task.run(); // DONE → cancelTask → setPos1/setPos2

        verify(clipboard).setPos1(any());
        verify(clipboard).setPos2(any());
    }

    @Test
    void testStateDoneIslandNoPosOnClipboard() {
        // island paste (island!=null): cancelTask does NOT touch clipboard
        Runnable task = startPaste(bp);
        task.run(); task.run(); task.run(); task.run();
        task.run(); // DONE → cancelTask

        verify(clipboard, never()).setPos1(any());
        verify(clipboard, never()).setPos2(any());
    }

    @Test
    void testStateCancelCancelsTask() {
        Runnable task = startPaste(bp);
        task.run(); task.run(); task.run(); task.run();
        task.run(); // DONE → CANCEL
        task.run(); // CANCEL → pastingTask.cancel()

        verify(mockTask).cancel();
    }

    @Test
    void testStateCancelCompletesFuture() {
        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        CompletableFuture<Boolean> result = bp.paste();
        verify(sch).runTaskTimer(eq(plugin), captor.capture(), anyLong(), anyLong());
        Runnable task = captor.getValue();

        task.run(); task.run(); task.run(); task.run();
        task.run(); // DONE → complete(true) + state=CANCEL

        assertTrue(result.isDone());
        assertTrue(result.getNow(false));
    }

    // ===================== Block / Entity Pasting Tests =====================

    @Test
    void testPasteWithBlocksCallsPasteHandler() {
        BlueprintBlock mockBlock = mock(BlueprintBlock.class);
        when(blueprint.getBlocks()).thenReturn(Map.of(new Vector(0, 0, 0), mockBlock));

        Runnable task = startPaste(bp, true); // useNMS=true
        task.run(); // CHUNK_LOAD → BLOCKS
        task.run(); // BLOCKS → pasteBlocks via NMS paster

        verify(mockPaster).pasteBlocks(any(), any(), any());
    }

    @Test
    void testPasteWithBlocksFallback() {
        BlueprintBlock mockBlock = mock(BlueprintBlock.class);
        when(blueprint.getBlocks()).thenReturn(Map.of(new Vector(0, 0, 0), mockBlock));

        Runnable task = startPaste(bp, false); // useNMS=false → fallback
        task.run(); // CHUNK_LOAD → BLOCKS
        task.run(); // BLOCKS → pasteBlocks via fallback

        PasteHandlerImpl fallbackMock = mockedFallback.constructed().get(0);
        verify(fallbackMock).pasteBlocks(any(), any(), any());
    }

    @Test
    void testPasteWithEntitiesSendsNoEntitiesMessage() {
        BlueprintEntity mockEntity = mock(BlueprintEntity.class);
        when(blueprint.getEntities()).thenReturn(Map.of(new Vector(0, 0, 0), List.of(mockEntity)));

        Runnable task = startPaste(bp);
        task.run(); // CHUNK_LOAD → BLOCKS
        task.run(); // BLOCKS (empty) → ATTACHMENTS
        task.run(); // ATTACHMENTS (empty) → ENTITIES

        checkSpigotMessage("commands.island.create.pasting.entities", 0);
        verify(mockPlayer, Mockito.atLeastOnce()).sendActionBar(any(net.kyori.adventure.text.Component.class));
    }

    @Test
    void testSinkBlueprintAdjustsY() {
        when(blueprint.isSink()).thenReturn(true);
        when(world.getHighestBlockYAt(any(Location.class), any())).thenReturn(10);

        Runnable task = startPaste(bp);
        task.run(); // CHUNK_LOAD → loadChunk → sink logic fires

        verify(world).getHighestBlockYAt(any(Location.class), any());
    }

    // ===================== Compact (fill) blueprint Tests =====================

    @SuppressWarnings("unchecked")
    private Map<Location, BlueprintBlock> runCompactPaste() {
        Runnable task = startPaste(bp, true);
        task.run(); // CHUNK_LOAD → BLOCKS
        task.run(); // BLOCKS → pasteBlocks
        ArgumentCaptor<Map<Location, BlueprintBlock>> captor = ArgumentCaptor.forClass(Map.class);
        verify(mockPaster).pasteBlocks(any(), any(), captor.capture());
        return captor.getValue();
    }

    private BlueprintBlock setUpCompactBlueprint(BlueprintBlock stone) {
        BlueprintBlock fill = new BlueprintBlock("minecraft:air");
        when(blueprint.getFill()).thenReturn(fill);
        when(blueprint.getFillMin()).thenReturn(new Vector(0, 0, 0));
        when(blueprint.getFillMax()).thenReturn(new Vector(1, 0, 1));
        when(blueprint.getBlocks()).thenReturn(Map.of(new Vector(0, 0, 0), stone));
        return fill;
    }

    @Test
    void testPasteCompactBlueprintPastesFillAndBlocks() {
        BlueprintBlock stone = new BlueprintBlock("minecraft:stone");
        BlueprintBlock fill = setUpCompactBlueprint(stone);

        Map<Location, BlueprintBlock> pasted = runCompactPaste();

        // 2x1x2 box: 1 explicit block + 3 fill positions
        assertEquals(4, pasted.size());
        assertEquals(3, pasted.values().stream().filter(b -> b == fill).count());
        assertEquals(1, pasted.values().stream().filter(b -> b == stone).count());
    }

    @Test
    void testPasteCompactBlueprintSkipsFillAlreadyInPlace() {
        BlueprintBlock stone = new BlueprintBlock("minecraft:stone");
        setUpCompactBlueprint(stone);
        BlockData air = mock(BlockData.class);
        Block worldBlock = mock(Block.class);
        when(worldBlock.getBlockData()).thenReturn(air);
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(worldBlock);

        try (MockedStatic<DefaultPasteUtil> dpu = Mockito.mockStatic(DefaultPasteUtil.class)) {
            dpu.when(() -> DefaultPasteUtil.createBlockData(any())).thenReturn(air);

            Map<Location, BlueprintBlock> pasted = runCompactPaste();

            // The world is already air, so only the stone is pasted
            assertEquals(1, pasted.size());
            assertSame(stone, pasted.values().iterator().next());
        }
    }

    @Test
    void testPasteCompactBlueprintPastesFillWhenChunkNotLoaded() {
        BlueprintBlock stone = new BlueprintBlock("minecraft:stone");
        setUpCompactBlueprint(stone);
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(false);

        assertEquals(4, runCompactPaste().size());
        verify(world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
    }

    // ===================== Time budget =====================

    private Map<Vector, BlueprintBlock> manyBlocks(int n) {
        Map<Vector, BlueprintBlock> blocks = new java.util.HashMap<>();
        for (int i = 0; i < n; i++) {
            blocks.put(new Vector(i, 0, 0), new BlueprintBlock("minecraft:stone"));
        }
        return blocks;
    }

    @Test
    void testNoBudgetPastesOneBatchPerTick() {
        when(blueprint.getBlocks()).thenReturn(manyBlocks(200));
        Runnable task = startPaste(bp, true);
        task.run(); // CHUNK_LOAD → BLOCKS
        task.run(); // one batch of 64
        verify(mockPaster, times(1)).pasteBlocks(any(), any(), any());
    }

    @Test
    void testBudgetPastesManyBatchesInOneTick() {
        plugin.getSettings().setPasteTimeBudget(60_000); // plenty of time
        when(blueprint.getBlocks()).thenReturn(manyBlocks(200));
        Runnable task = startPaste(bp, true);
        task.run(); // CHUNK_LOAD → BLOCKS
        task.run(); // all 200 blocks: 64 + 64 + 64 + 8, then on through the empty states

        verify(mockPaster, times(4)).pasteBlocks(any(), any(), any());
        // Attachments and entities were empty, so the paste finished in the same tick
        checkSpigotMessage("commands.island.create.pasting.dimension-done", 1);
    }

    @Test
    void testBudgetStopsWhileWaitingForChunk() {
        plugin.getSettings().setPasteTimeBudget(60_000);
        when(blueprint.getBlocks()).thenReturn(manyBlocks(200));
        // The first batch waits for a chunk to load
        when(mockPaster.pasteBlocks(any(), any(), any())).thenReturn(new CompletableFuture<>());
        Runnable task = startPaste(bp, true);
        task.run(); // CHUNK_LOAD → BLOCKS
        task.run(); // one batch, then stop because it is not done
        task.run(); // still waiting: nothing happens

        verify(mockPaster, times(1)).pasteBlocks(any(), any(), any());
    }

}
