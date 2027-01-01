package world.bentobox.bentobox.listeners;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerQuitEvent.QuitReason;
import org.bukkit.inventory.Inventory;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.stubbing.Answer;

import net.kyori.adventure.text.Component;
import world.bentobox.bentobox.RanksManagerTestSetup;
import world.bentobox.bentobox.Settings;
import world.bentobox.bentobox.api.addons.AddonDescription;
import world.bentobox.bentobox.api.addons.GameModeAddon;
import world.bentobox.bentobox.api.commands.CompositeCommand;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.bentobox.database.objects.Players;
import world.bentobox.bentobox.managers.AddonsManager;
import world.bentobox.bentobox.managers.PlayersManager;
import world.bentobox.bentobox.managers.RanksManager;
import world.bentobox.bentobox.util.Util;

/**
 * @author tastybento
 *
 */
class JoinLeaveListenerTest extends RanksManagerTestSetup {

    private static final String[] NAMES = { "adam", "ben", "cara", "dave", "ed", "frank", "freddy", "george", "harry",
            "ian", "joe" };

    @Mock
    private PlayersManager pm;
    @Mock
    private Player coopPlayer;

    private JoinLeaveListener jll;
    @Mock
    private Players pls;
    @Mock
    private Inventory chest;
    @Mock
    private Settings settings;
    private Set<String> set;

    private @Nullable Island testIsland;
    @Mock
    private GameModeAddon gameMode;

    @Mock
    private AddonsManager am;

    private AddonDescription desc;
    
    // Adventure 5 seals Component, so join/quit messages are real components now
    private final Component component = Component.empty();

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();

        // World
        when(world.getName()).thenReturn("worldname");

        // IWM
        // Reset everything
        when(iwm.isOnLeaveResetEnderChest(any())).thenReturn(true);
        when(iwm.isOnLeaveResetInventory(any())).thenReturn(true);
        when(iwm.getOverWorlds()).thenReturn(Collections.singletonList(world));
        when(iwm.getResetEpoch(any())).thenReturn(20L);
        desc = new AddonDescription.Builder("main", "BSkyBlock", "1.0.0").build();
        when(gameMode.getDescription()).thenReturn(desc);
        Optional<GameModeAddon> opGm = Optional.of(gameMode);
        when(iwm.getAddon(any())).thenReturn(opGm);
        when(gameMode.getPermissionPrefix()).thenReturn("acidisland.");
        when(iwm.getIslandDistance(any())).thenReturn(100);
        when(iwm.getFriendlyName(any())).thenReturn("BSkyBlock");

        // Player
        when(mockPlayer.getEnderChest()).thenReturn(chest);
        when(mockPlayer.getName()).thenReturn("tastybento");
        when(mockPlayer.getInventory()).thenReturn(inv);
        when(mockPlayer.getEffectivePermissions()).thenReturn(Collections.emptySet());

        // Player is pending kicks
        set = new HashSet<>();
        set.add("worldname");
        when(pls.getPendingKicks()).thenReturn(set);

        // Player Manager
        when(pm.getPlayer(any())).thenReturn(pls);
        when(pm.isKnown(any())).thenReturn(false);
        when(plugin.getPlayers()).thenReturn(pm);
        when(pm.getName(uuid)).thenReturn("tastybento");

        // Settings
        when(plugin.getSettings()).thenReturn(settings);

        // Island
        testIsland = new Island(location, uuid, 50);
        testIsland.setWorld(world);

        when(im.getIsland(any(), any(User.class))).thenReturn(testIsland);
        when(im.getIsland(any(), any(UUID.class))).thenReturn(testIsland);
        when(im.getIslands()).thenReturn(Collections.singletonList(testIsland));
        when(im.getIslands(any(UUID.class))).thenReturn(Collections.singletonList(testIsland));
        Map<UUID, Integer> memberMap = new HashMap<>();

        memberMap.put(uuid, RanksManager.OWNER_RANK);
        // Add a coop member
        UUID uuid2 = UUID.randomUUID();
        when(coopPlayer.getUniqueId()).thenReturn(uuid2);
        when(coopPlayer.spigot()).thenReturn(spigot);
        when(coopPlayer.getWorld()).thenReturn(world);
        User.getInstance(coopPlayer);
        memberMap.put(uuid2, RanksManager.COOP_RANK);
        testIsland.setMembers(memberMap);


        // Bukkit - online players
        server.setPlayers(10);

        Set<Player> onlinePlayers = new HashSet<>();
        for (String name : NAMES) {
            Player p1 = mock(Player.class);
            UUID u = UUID.randomUUID();
            when(p1.getUniqueId()).thenReturn(u);
            when(p1.getName()).thenReturn(name);
            when(p1.getWorld()).thenReturn(world);
            onlinePlayers.add(p1);
        }
        onlinePlayers.add(mockPlayer);
        mockedBukkit.when(Bukkit::getOnlinePlayers).then((Answer<Set<Player>>) invocation -> onlinePlayers);

        User.setPlugin(plugin);
        User.getInstance(mockPlayer);

        // Util
        mockedUtil.when(() -> Util.getWorld(any())).thenReturn(world);
        // Util translate color codes (used in user translate methods)
        mockedUtil.when(() -> Util.translateColorCodes(anyString()))
        .thenAnswer((Answer<String>) invocation -> invocation.getArgument(0, String.class));

        // Addons manager
        when(plugin.getAddonsManager()).thenReturn(am);

        jll = new JoinLeaveListener(plugin);
    }

    @Override
    @AfterEach
    public void tearDown() throws Exception {
        super.tearDown();
    }

    /**
     * Test method for
     * {@link world.bentobox.bentobox.listeners.JoinLeaveListener#onPlayerJoin(org.bukkit.event.player.PlayerJoinEvent)}.
     */
    @Test
    void testOnPlayerJoinNotKnownNoAutoCreate() {
        PlayerJoinEvent event = new PlayerJoinEvent(mockPlayer, component);
        jll.onPlayerJoin(event);
        // Verify
        verify(pm, times(3)).getPlayer(any());
        verify(mockPlayer, never()).sendMessage(anyString());
        // Verify resets
        verify(pm).setResets(eq(world), any(), eq(0));
        // Verify inventory clear because of kick
        // Check inventory cleared
        verify(chest).clear();
        verify(inv).clear();
        assertTrue(set.isEmpty());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.JoinLeaveListener#onPlayerJoin(org.bukkit.event.player.PlayerJoinEvent)}.
     */
    @Test
    void testOnPlayerJoinNullWorld() {
        when(mockPlayer.getWorld()).thenReturn(null); // Null
        when(Util.getWorld(any())).thenReturn(null); // Make null
        PlayerJoinEvent event = new PlayerJoinEvent(mockPlayer, component);
        jll.onPlayerJoin(event);
        // Verify inventory clear because of kick
        // Check inventory cleared
        verify(chest, never()).clear();
        verify(inv, never()).clear();
        assertFalse(set.isEmpty());
    }

    /**
     * Test method for
     * {@link world.bentobox.bentobox.listeners.JoinLeaveListener#onPlayerJoin(org.bukkit.event.player.PlayerJoinEvent)}.
     * Verifies that protection range is updated on join when player has a range permission
     * that differs from the current range. Clamped to island distance (100).
     */
    @ParameterizedTest
    @MethodSource("provideRangeChangePermissions")
    void testOnPlayerJoinRangeChangePerm(int permRange, int expectedRange) {
        PermissionAttachmentInfo pa = mock(PermissionAttachmentInfo.class);
        when(pa.getPermission()).thenReturn("acidisland.island.range." + permRange);
        when(pa.getValue()).thenReturn(true);
        when(mockPlayer.getEffectivePermissions()).thenReturn(Collections.singleton(pa));
        PlayerJoinEvent event = new PlayerJoinEvent(mockPlayer, component);
        jll.onPlayerJoin(event);
        // Verify
        checkSpigotMessage("commands.admin.setrange.range-updated");
        // Verify island setting
        assertEquals(expectedRange, testIsland.getProtectionRange());
        // Verify log
        verify(plugin).log("Island protection range changed from 50 to " + expectedRange + " for tastybento due to permission.");
    }

    static Stream<Arguments> provideRangeChangePermissions() {
        return Stream.of(
                // Too large perm (1000) is clamped to island distance (100)
                Arguments.of(1000, 100),
                // Smaller perm (10) sets range to 10
                Arguments.of(10, 10),
                // Small increase perm (55) sets range to 55
                Arguments.of(55, 55)
        );
    }

    /**
     * Test method for
     * {@link world.bentobox.bentobox.listeners.JoinLeaveListener#onPlayerJoin(org.bukkit.event.player.PlayerJoinEvent)}.
     */
    @Test
    void testOnPlayerJoinRangeChangeSamePerm() {
        PermissionAttachmentInfo pa = mock(PermissionAttachmentInfo.class);
        when(pa.getPermission()).thenReturn("acidisland.island.range.50");
        when(pa.getValue()).thenReturn(true);
        when(mockPlayer.getEffectivePermissions()).thenReturn(Collections.singleton(pa));
        PlayerJoinEvent event = new PlayerJoinEvent(mockPlayer, component);
        jll.onPlayerJoin(event);
        // Verify
        verify(mockPlayer, never()).sendMessage("commands.admin.setrange.range-updated");
        // Verify that the island protection range is not changed if it is already at
        // that value
        assertEquals(50, testIsland.getProtectionRange());
        // Verify log
        verify(plugin, never()).log("Island protection range changed from 50 to 10 for tastybento due to permission.");
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.JoinLeaveListener#onPlayerJoin(org.bukkit.event.player.PlayerJoinEvent)}.
     */
    @Test
    void testOnPlayerJoinNotKnownAutoCreate() {
        when(iwm.isCreateIslandOnFirstLoginEnabled(world)).thenReturn(true);
        PlayerJoinEvent event = new PlayerJoinEvent(mockPlayer, component);
        jll.onPlayerJoin(event);
        // Verify
        verify(pm, times(3)).getPlayer(any());
        checkSpigotMessage("commands.island.create.on-first-login");
    }

    /**
     * With the game-mode selection dialog enabled and several game modes installed, a first
     * join tries to show the dialog; when it cannot be built (as under test) it logs and
     * falls through to the normal first-login handling.
     * Test method for {@link world.bentobox.bentobox.listeners.JoinLeaveListener#onPlayerJoin(PlayerJoinEvent)}.
     */
    @Test
    void testOnPlayerJoinGameModeDialogFallsBack() {
        when(settings.isDialogGameModeSelection()).thenReturn(true);
        AddonDescription bskyDesc = mock(AddonDescription.class);
        when(bskyDesc.getName()).thenReturn("BSkyBlock");
        CompositeCommand cmd = mock(CompositeCommand.class);
        GameModeAddon gm1 = mock(GameModeAddon.class);
        GameModeAddon gm2 = mock(GameModeAddon.class);
        when(gm1.getPlayerCommand()).thenReturn(Optional.of(cmd));
        when(gm2.getPlayerCommand()).thenReturn(Optional.of(cmd));
        when(gm1.getDescription()).thenReturn(bskyDesc);
        when(gm2.getDescription()).thenReturn(bskyDesc);
        when(am.getGameModeAddons()).thenReturn(List.of(gm1, gm2));

        jll.onPlayerJoin(new PlayerJoinEvent(mockPlayer, component));

        verify(plugin).logError(contains("game mode selection dialog"));
    }

    /**
     * Test method for
     * {@link world.bentobox.bentobox.listeners.JoinLeaveListener#onPlayerSwitchWorld(org.bukkit.event.player.PlayerChangedWorldEvent)}.
     */
    @Test
    void testOnPlayerSwitchWorld() {
        PlayerChangedWorldEvent event = new PlayerChangedWorldEvent(mockPlayer, world);
        jll.onPlayerSwitchWorld(event);
        // Check inventory cleared
        verify(chest).clear();
        verify(inv).clear();
        assertTrue(set.isEmpty());
        // Saved, so the inventory is not cleared again later
        verify(pm).savePlayer(any());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.JoinLeaveListener#onPlayerSwitchWorld(org.bukkit.event.player.PlayerChangedWorldEvent)}.
     */
    @Test
    void testOnPlayerSwitchWorldNullWorld() {
        when(Util.getWorld(any())).thenReturn(null);
        PlayerChangedWorldEvent event = new PlayerChangedWorldEvent(mockPlayer, world);
        jll.onPlayerSwitchWorld(event);
        // These should not happen
        verify(chest, never()).clear();
        verify(inv, never()).clear();
        assertFalse(set.isEmpty());
    }

    /**
     * Test method for
     * {@link world.bentobox.bentobox.listeners.JoinLeaveListener#onPlayerQuit(org.bukkit.event.player.PlayerQuitEvent)}.
     */
    @Test
    void testOnPlayerQuit() {
        PlayerQuitEvent event = new PlayerQuitEvent(mockPlayer, component, QuitReason.DISCONNECTED);
        jll.onPlayerQuit(event);
        // Message sent to coopPlayer (not mockPlayer who is quitting)
        verify(coopPlayer).sendMessage(any(net.kyori.adventure.text.Component.class));
        // Team is now only 1 big
        assertEquals(1, testIsland.getMembers().size());
    }

}
