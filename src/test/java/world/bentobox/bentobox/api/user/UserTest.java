package world.bentobox.bentobox.api.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.Particle.DustOptions;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.bukkit.util.Vector;
import org.eclipse.jdt.annotation.NonNull;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.stubbing.Answer;

import net.kyori.adventure.text.Component;

import world.bentobox.bentobox.BentoBox;
import world.bentobox.bentobox.CommonTestSetup;
import world.bentobox.bentobox.Settings;
import world.bentobox.bentobox.api.addons.Addon;
import world.bentobox.bentobox.api.addons.AddonDescription;
import world.bentobox.bentobox.api.addons.AddonDescription.Builder;
import world.bentobox.bentobox.api.addons.GameModeAddon;
import world.bentobox.bentobox.api.metadata.MetaDataValue;
import world.bentobox.bentobox.database.objects.Players;
import world.bentobox.bentobox.managers.LocalesManager;
import world.bentobox.bentobox.managers.PlaceholdersManager;
import world.bentobox.bentobox.managers.PlayersManager;

/**
 * @author tastybento
 *
 */
class UserTest extends CommonTestSetup {

    private static final String TEST_TRANSLATION = "mock &a translation &b [test]";
    private static final String TEST_TRANSLATION_WITH_COLOR = "mock §atranslation §b[test]";
    @Mock
    private LocalesManager testLm;

    private User user;

    @Mock
    private CommandSender sender;
    @Mock
    private PlayersManager pm;
    private @Nullable Players players;

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();

        uuid = UUID.randomUUID();
        when(mockPlayer.getUniqueId()).thenReturn(uuid);

        mockedBukkit.when(() -> Bukkit.getPlayer(any(UUID.class))).thenReturn(mockPlayer);

        // Player
        when(mockPlayer.getServer()).thenReturn(server);
        when(sender.spigot()).thenReturn(spigot);
        when(world.getName()).thenReturn("BSkyBlock");
        when(mockPlayer.getWorld()).thenReturn(world);

        // Addon
        when(iwm.getAddon(any())).thenReturn(Optional.empty());
        when(iwm.getFriendlyName(world)).thenReturn("BSkyBlock-Fiendly");

        user = User.getInstance(mockPlayer);

        // Locales
        when(plugin.getLocalesManager()).thenReturn(testLm);
        when(testLm.get(any(), any())).thenReturn(TEST_TRANSLATION);
        when(testLm.get(any())).thenReturn(TEST_TRANSLATION);

        // Placeholders
        PlaceholdersManager placeholdersManager = mock(PlaceholdersManager.class);
        when(plugin.getPlaceholdersManager()).thenReturn(placeholdersManager);
        // This will just return the value of the second argument of replacePlaceholders. i.e., it won't change anything
        when(placeholdersManager.replacePlaceholders(any(), any())).thenAnswer((Answer<String>) invocation -> invocation.getArgument(1, String.class));

        when(plugin.getPlayers()).thenReturn(pm);
        players = new Players();
        when(pm.getPlayer(any())).thenReturn(players);
    }

    @Override
    @AfterEach
    public void tearDown() throws Exception {
        super.tearDown();
    }

    @Test
    void testGetInstanceCommandSender() {
        User localUser = User.getInstance(sender);
        assertNotNull(localUser);
        assertEquals(sender,localUser.getSender());
    }

    @Test
    void testGetInstancePlayer() {
        assertSame(mockPlayer, user.getPlayer());
    }

    @Test
    void testGetInstanceUUID() {
        UUID uuid = UUID.randomUUID();
        User localUser = User.getInstance(uuid);
        assertNotNull(localUser);
        assertEquals(uuid,localUser.getUniqueId());
    }

    @Test
    void testRemovePlayer() {
        assertNotNull(User.getInstance(uuid));
        assertSame(user, User.getInstance(uuid));
        User.removePlayer(mockPlayer);
        // If the player has been removed from the cache, then code will ask server for player
        // Return null and check if instance is null will show that the player is not in the cache
        when(Bukkit.getPlayer(any(UUID.class))).thenReturn(null);
    }

    @Test
    void testSetPlugin() {
        BentoBox plugin = mock(BentoBox.class);
        User.setPlugin(plugin);
        user.addPerm("testing123");
        verify(mockPlayer).addAttachment(plugin, "testing123", true);
    }

    @Test
    void testGetEffectivePermissions() {
        Set<PermissionAttachmentInfo> value = new HashSet<>();
        PermissionAttachmentInfo perm = new PermissionAttachmentInfo(sender, "perm", null, false);
        value.add(perm);
        when(sender.getEffectivePermissions()).thenReturn(value );
        User localUser = User.getInstance(sender);
        assertEquals(value, localUser.getEffectivePermissions());
    }

    @Test
    void testGetInventory() {
        PlayerInventory value = mock(PlayerInventory.class);
        when(mockPlayer.getInventory()).thenReturn(value);
        assertEquals(value, mockPlayer.getInventory());
        User localUser = User.getInstance(mockPlayer);
        assertNotNull(localUser.getInventory());
        assertEquals(value, localUser.getInventory());
    }

    @Test
    void testGetLocation() {
        Location loc = mock(Location.class);
        when(mockPlayer.getLocation()).thenReturn(loc);
        User localUser = User.getInstance(mockPlayer);
        assertNotNull(localUser.getLocation());
        assertEquals(loc, localUser.getLocation());
    }

    @Test
    void testGetName() {
        String name = "tastybento";
        when(mockPlayer.getName()).thenReturn(name);
        User localUser = User.getInstance(mockPlayer);
        assertNotNull(localUser.getName());
        assertEquals(name, localUser.getName());

    }

    @Test
    void testGetPlayer() {
        User localUser = User.getInstance(mockPlayer);
        assertSame(mockPlayer, localUser.getPlayer());
    }

    @Test
    void testIsPlayer() {
        User localUser = User.getInstance(sender);
        assertFalse(localUser.isPlayer());
        localUser = User.getInstance(mockPlayer);
        assertTrue(localUser.isPlayer());
    }

    @Test
    void testGetSender() {
        User localUser = User.getInstance(sender);
        assertEquals(sender, localUser.getSender());
    }

    @Test
    void testGetUniqueId() {
        UUID uuid = UUID.randomUUID();
        when(mockPlayer.getUniqueId()).thenReturn(uuid);
        user = User.getInstance(mockPlayer);
        assertEquals(uuid, user.getUniqueId());
    }

    @Test
    void testHasPermission() {
        // default behaviors
        assertTrue(user.hasPermission(""));
        assertTrue(user.hasPermission(null));

        // test if player has the permission
        when(mockPlayer.hasPermission(anyString())).thenReturn(true);
        assertTrue(user.hasPermission("perm"));
    }

    /**
     * Asserts that {@link User#hasPermission(String)} returns true when the user is op.
     * @since 1.3.0
     */
    @Test
    void testHasNotPermissionButIsOp() {
        when(user.isOp()).thenReturn(true);
        assertTrue(user.hasPermission(""));
    }

    @Test
    void testIsOnline() {
        when(mockPlayer.isOnline()).thenReturn(true);
        assertTrue(user.isOnline());
    }

    @Test
    void testIsOp() {
        when(mockPlayer.isOp()).thenReturn(true);
        assertTrue(user.isOp());
    }

    @Test
    void testGetTranslation() {
        assertEquals(TEST_TRANSLATION_WITH_COLOR, user.getTranslation("a.reference"));
    }

    /**
     * Test for {@link User#getTranslationNoColor(String, String...)}
     */
    @Test
    void testGetTranslationNoColor() {
        assertEquals(TEST_TRANSLATION, user.getTranslationNoColor("a.reference"));
    }

    @Test
    void testGetTranslationWithVariable() {
        assertEquals("mock §atranslation §bvariable", user.getTranslation("a.reference", "[test]", "variable"));
    }

    @Test
    void testGetTranslationNoTranslationFound() {
        // Test no translation found
        when(testLm.get(any(), any())).thenReturn(null);
        assertEquals("a.reference", user.getTranslation("a.reference"));

    }

    @Test
    void testGetTranslationOrNothing() {
        // Return the original string to pretend that a translation could not be found
        when(testLm.get(any(), any())).thenReturn("fake.reference");
        when(testLm.get(any())).thenReturn("fake.reference");

        User localUser = User.getInstance(mockPlayer);
        assertEquals("", localUser.getTranslationOrNothing("fake.reference"));
        assertEquals("", localUser.getTranslationOrNothing("fake.reference", "[test]", "variable"));
    }

    @Test
    void testSendMessage() {
        user.sendMessage("a.reference");
        checkSpigotMessage(TEST_TRANSLATION_WITH_COLOR);
    }

    /**
     * The last message key lets a command report why it refused to run. It tracks
     * translated messages only, never raw ones, and can be cleared.
     */
    @Test
    void testLastMessageKey() {
        assertNull(user.getLastMessageKey());
        user.sendMessage("a.reference");
        assertEquals("a.reference", user.getLastMessageKey());
        user.sendMessage("another.reference", "[test]", "variable");
        assertEquals("another.reference", user.getLastMessageKey());
        user.sendRawMessage("raw text");
        assertEquals("another.reference", user.getLastMessageKey());
        user.clearLastMessageKey();
        assertNull(user.getLastMessageKey());
        user.notify("notified.reference");
        assertEquals("notified.reference", user.getLastMessageKey());
    }

    @Test
    void testSendMessageOverrideWithAddon() {
        GameModeAddon addon = mock(GameModeAddon.class);
        AddonDescription desc = new AddonDescription.Builder("mock", "name", "1.0").build();
        when(addon.getDescription()).thenReturn(desc);
        // Set addon context
        user.setAddon(addon);
        Optional<GameModeAddon> optionalAddon = Optional.of(addon);
        when(iwm .getAddon(any())).thenReturn(optionalAddon);
        when(testLm.get(any(), eq("name.a.reference"))).thenReturn("mockmockmock");
        user.sendMessage("a.reference");
        verify(mockPlayer, never()).sendMessage(TEST_TRANSLATION);
        checkSpigotMessage("mockmockmock");
    }

    @Test
    void testSendMessageBlankTranslation() {
        // Nothing - blank translation
        when(testLm.get(any(), any())).thenReturn("");
        user.sendMessage("a.reference");
        checkSpigotMessage("a.reference", 0);
    }

    @SuppressWarnings("deprecation")
    @Test
    void testSendMessageOnlyColors() {
        // Nothing - just color codes
        StringBuilder allColors = new StringBuilder();
        for (@SuppressWarnings("deprecation") ChatColor cc : ChatColor.values()) {
            allColors.append(cc);
        }
        when(testLm.get(any(), any())).thenReturn(allColors.toString());
        user.sendMessage("a.reference");
        verify(mockPlayer, never()).sendMessage(anyString());
    }

    @SuppressWarnings("deprecation")
    @Test
    void testSendMessageColorsAndSpaces() {
        when(testLm.get(any(), any())).thenReturn(ChatColor.COLOR_CHAR + "6 Hello there");
        user.sendMessage("a.reference");
        checkSpigotMessage(ChatColor.COLOR_CHAR + "6Hello there");
    }

    @Test
    void testSendRawMessage() {
        @SuppressWarnings("deprecation")
        String raw = ChatColor.RED + "" + ChatColor.BOLD + "test message";
        user.sendRawMessage(raw);
        checkSpigotMessage(raw);
    }

    @Test
    void testSendRawMessageNullUser() {
        @SuppressWarnings("deprecation")
        String raw = ChatColor.RED + "" + ChatColor.BOLD + "test message";
        user = User.getInstance((CommandSender)null);
        user.sendRawMessage(raw);
        checkSpigotMessage(raw, 0);
    }

    @Test
    void testSendRawMessageActionBar() {
        user.sendRawMessage("[actionbar]Teleporting...");
        verify(mockPlayer).sendActionBar(any(Component.class));
        // Should not be sent as a chat message
        verify(mockPlayer, never()).sendMessage(any(Component.class));
    }

    @Test
    void testSendRawMessageActionBarCaseInsensitive() {
        user.sendRawMessage("[ACTIONBAR]Teleporting...");
        verify(mockPlayer).sendActionBar(any(Component.class));
    }

    @Test
    void testSendRawMessageTitle() {
        user.sendRawMessage("[title]Teleporting...");
        verify(mockPlayer).showTitle(any(net.kyori.adventure.title.Title.class));
        verify(mockPlayer, never()).sendMessage(any(Component.class));
    }

    @Test
    void testSendRawMessageTitleWithSubtitle() {
        user.sendRawMessage("[title]Teleporting...[subtitle]Wait a second.");
        verify(mockPlayer).showTitle(any(net.kyori.adventure.title.Title.class));
        verify(mockPlayer, never()).sendMessage(any(Component.class));
    }

    @Test
    void testSendRawMessageSound() {
        when(mockPlayer.getLocation()).thenReturn(location);
        user.sendRawMessage("[sound:entity_experience_orb_pickup:1:1]Hello!");
        verify(mockPlayer).playSound(any(Location.class), eq("entity.experience.orb.pickup"), eq(1.0f), eq(1.0f));
        // Message should still be sent as chat
        checkSpigotMessage("Hello!");
    }

    @Test
    void testSendRawMessageSoundWithTitle() {
        when(mockPlayer.getLocation()).thenReturn(location);
        user.sendRawMessage("[sound:entity_experience_orb_pickup:1:1][title]Teleporting...[subtitle]Wait a second.");
        verify(mockPlayer).playSound(any(Location.class), eq("entity.experience.orb.pickup"), eq(1.0f), eq(1.0f));
        verify(mockPlayer).showTitle(any(net.kyori.adventure.title.Title.class));
    }

    @Test
    void testSendRawMessageSoundDefaultVolumeAndPitch() {
        when(mockPlayer.getLocation()).thenReturn(location);
        user.sendRawMessage("[sound:entity_experience_orb_pickup]Hello!");
        verify(mockPlayer).playSound(any(Location.class), eq("entity.experience.orb.pickup"), eq(1.0f), eq(1.0f));
    }

    @Test
    void testSendRawMessageInvalidSound() {
        when(mockPlayer.getLocation()).thenReturn(location);
        // Even invalid sound names get passed through - Minecraft will silently ignore them
        user.sendRawMessage("[sound:not_a_real_sound:1:1]Hello!");
        verify(mockPlayer).playSound(any(Location.class), eq("not.a.real.sound"), eq(1.0f), eq(1.0f));
        // Message should still be sent
        checkSpigotMessage("Hello!");
    }

    @Test
    void testSendRawMessageActionBarFallbackForNonPlayer() {
        // Non-player sender should get the message as regular chat
        User senderUser = User.getInstance(sender);
        senderUser.sendRawMessage("[actionbar]Teleporting...");
        verify(sender).sendMessage(any(Component.class));
    }

    @Test
    void testNotifyStringStringArrayNotifyOK() {
        Notifier notifier = mock(Notifier.class);

        when(plugin.getNotifier()).thenReturn(notifier);
        @SuppressWarnings("deprecation")
        String translation = ChatColor.RED + "" + ChatColor.BOLD + "test translation";
        when(testLm.get(any(), any())).thenReturn(translation);

        // Set notify
        when(notifier.notify(any(), eq(translation))).thenReturn(true);

        user.notify("a.reference");
        verify(notifier).notify(user, translation);
    }


    @Test
    void testSetGameMode() {
        for (GameMode gm: GameMode.values()) {
            user.setGameMode(gm);
        }
        verify(mockPlayer, times(GameMode.values().length)).setGameMode(any());
    }

    @Test
    void testTeleport() {
        when(mockPlayer.teleport(any(Location.class))).thenReturn(true);
        Location loc = mock(Location.class);
        user.teleport(loc);
        verify(mockPlayer).teleport(loc);
    }

    @Test
    void testGetWorld() {
        World world = mock(World.class);
        when(mockPlayer.getWorld()).thenReturn(world);
        User localUser = User.getInstance(mockPlayer);
        assertSame(world, localUser.getWorld());
    }

    @Test
    void testCloseInventory() {
        user.closeInventory();
        verify(mockPlayer).closeInventory();
    }

    @Test
    void testGetLocalePlayer() {
        PlayersManager localPm = mock(PlayersManager.class);
        when(plugin.getPlayers()).thenReturn(localPm);
        when(localPm.getLocale(any())).thenReturn("en-US");

        // Confirm that Locale object is correctly obtained
        assertEquals(Locale.US, user.getLocale());
    }

    @Test
    void testGetLocaleConsole() {
        PlayersManager localPm = mock(PlayersManager.class);
        when(plugin.getPlayers()).thenReturn(localPm);
        when(localPm.getLocale(any())).thenReturn("en-US");

        // Confirm that Locale object is correctly obtained
        Locale locale = Locale.US;
        // Try for console
        User console = User.getInstance(mock(CommandSender.class));
        Settings settings = mock(Settings.class);
        when(plugin.getSettings()).thenReturn(settings);
        when(settings.getDefaultLanguage()).thenReturn("en-US");
        assertEquals(locale, console.getLocale());
    }

    @Test
    void testUpdateInventory() {
        user.updateInventory();
        verify(mockPlayer).updateInventory();
    }

    @Test
    void testPerformCommand() {
        user.performCommand("test");
        verify(mockPlayer).performCommand("test");
    }

    @Test
    void testEqualsObject() {
        User user1 = User.getInstance(UUID.randomUUID());
        User user2 = User.getInstance(UUID.randomUUID());
        assertEquals(user1, user1);
        assertNotEquals(user1, user2);
        assertNotEquals(null, user1);
        assertNotEquals(user2, user1);
        assertNotEquals(null, user2);
        assertNotEquals("a string", user2);

        user1 = User.getInstance((UUID)null);
        assertNotEquals(user2, user1);
    }

    @Test
    void testHashCode() {
        UUID uuid = UUID.randomUUID();
        User user1 = User.getInstance(uuid);
        User user2 = User.getInstance(uuid);
        assertEquals(user1, user2);
        assertEquals(user1.hashCode(), user2.hashCode());
    }

    /**
     * Test for {@link User#getPermissionValue(String, int)}
     */
    @Test
    void testGetPermissionValue() {
        User.clearUsers();
        Set<PermissionAttachmentInfo> permSet = new HashSet<>();
        PermissionAttachmentInfo pai = mock(PermissionAttachmentInfo.class);
        when(pai.getPermission()).thenReturn("bskyblock.max.3");
        when(pai.getValue()).thenReturn(true);
        PermissionAttachmentInfo pai2 = mock(PermissionAttachmentInfo.class);
        when(pai2.getPermission()).thenReturn("bskyblock.max.7");
        when(pai2.getValue()).thenReturn(true);
        PermissionAttachmentInfo pai3 = mock(PermissionAttachmentInfo.class);
        when(pai3.getPermission()).thenReturn("bskyblock.max.33");
        when(pai3.getValue()).thenReturn(true);
        permSet.add(pai);
        permSet.add(pai2);
        permSet.add(pai3);
        when(mockPlayer.getEffectivePermissions()).thenReturn(permSet);
        User u = User.getInstance(mockPlayer);
        assertEquals(33, u.getPermissionValue("bskyblock.max", 2));
    }

    /**
     * Test for {@link User#getPermissionValue(String, int)}
     */
    @Test
    void testGetPermissionValueNegativePerm() {
        User.clearUsers();
        Set<PermissionAttachmentInfo> permSet = new HashSet<>();
        PermissionAttachmentInfo pai = mock(PermissionAttachmentInfo.class);
        when(pai.getPermission()).thenReturn("bskyblock.max.3");
        when(pai.getValue()).thenReturn(true);
        PermissionAttachmentInfo pai2 = mock(PermissionAttachmentInfo.class);
        when(pai2.getPermission()).thenReturn("bskyblock.max.7");
        when(pai2.getValue()).thenReturn(true);
        PermissionAttachmentInfo pai3 = mock(PermissionAttachmentInfo.class);
        when(pai3.getPermission()).thenReturn("bskyblock.max.33");
        when(pai3.getValue()).thenReturn(false); // Negative perm
        permSet.add(pai);
        permSet.add(pai2);
        permSet.add(pai3);
        when(mockPlayer.getEffectivePermissions()).thenReturn(permSet);
        User u = User.getInstance(mockPlayer);
        assertEquals(7, u.getPermissionValue("bskyblock.max", 2));
    }

    /**
     * Test for {@link User#getPermissionValue(String, int)}
     */
    @Test
    void testGetPermissionValueConsole() {
        User.clearUsers();
        CommandSender console = mock(CommandSender.class);
        User u = User.getInstance(console);
        assertEquals(35, u.getPermissionValue("bskyblock.max", 35));
    }

    /**
     * Test for {@link User#getPermissionValue(String, int)}
     */
    @Test
    void testGetPermissionValueNegative() {
        User.clearUsers();
        Set<PermissionAttachmentInfo> permSet = new HashSet<>();
        PermissionAttachmentInfo pai = mock(PermissionAttachmentInfo.class);
        when(pai.getPermission()).thenReturn("bskyblock.max.3");
        when(pai.getValue()).thenReturn(true);
        PermissionAttachmentInfo pai2 = mock(PermissionAttachmentInfo.class);
        when(pai2.getPermission()).thenReturn("bskyblock.max.7");
        when(pai2.getValue()).thenReturn(true);
        PermissionAttachmentInfo pai3 = mock(PermissionAttachmentInfo.class);
        when(pai3.getPermission()).thenReturn("bskyblock.max.-1");
        when(pai3.getValue()).thenReturn(true);
        permSet.add(pai);
        permSet.add(pai2);
        permSet.add(pai3);
        when(mockPlayer.getEffectivePermissions()).thenReturn(permSet);
        User u = User.getInstance(mockPlayer);
        assertEquals(-1, u.getPermissionValue("bskyblock.max", 2));
    }

    /**
     * Test for {@link User#getPermissionValue(String, int)}
     */
    @Test
    void testGetPermissionValueStar() {
        User.clearUsers();
        Set<PermissionAttachmentInfo> permSet = new HashSet<>();
        PermissionAttachmentInfo pai = mock(PermissionAttachmentInfo.class);
        when(pai.getPermission()).thenReturn("bskyblock.max.3");
        PermissionAttachmentInfo pai2 = mock(PermissionAttachmentInfo.class);
        when(pai2.getPermission()).thenReturn("bskyblock.max.7");
        PermissionAttachmentInfo pai3 = mock(PermissionAttachmentInfo.class);
        when(pai3.getPermission()).thenReturn("bskyblock.max.*");
        permSet.add(pai);
        permSet.add(pai2);
        permSet.add(pai3);
        when(mockPlayer.getEffectivePermissions()).thenReturn(permSet);
        User u = User.getInstance(mockPlayer);
        assertEquals(22, u.getPermissionValue("bskyblock.max", 22));
    }

    /**
     * Test for {@link User#getPermissionValue(String, int)}
     */
    @Test
    void testGetPermissionValueSmall() {
        User.clearUsers();
        PermissionAttachmentInfo pai = mock(PermissionAttachmentInfo.class);
        when(pai.getPermission()).thenReturn("bskyblock.max.3");
        when(pai.getValue()).thenReturn(true);
        when(mockPlayer.getEffectivePermissions()).thenReturn(Collections.singleton(pai));
        User u = User.getInstance(mockPlayer);
        assertEquals(3, u.getPermissionValue("bskyblock.max", 22));
    }

    @Test
    void testMetaData() {
        User u = User.getInstance(mockPlayer);
        assertTrue(u.getMetaData().get().isEmpty());
        // Store a string in a new key
        assertFalse(u.putMetaData("string", new MetaDataValue("a string")).isPresent());
        // Store an int in a new key
        assertFalse(u.putMetaData("int", new MetaDataValue(1234)).isPresent());
        // Overwrite the string with the same key
        assertEquals("a string", u.putMetaData("string", new MetaDataValue("a new string")).get().asString());
        // Get the new string with the same key
        assertEquals("a new string", u.getMetaData("string").get().asString());
        // Try to get a non-existent key
        assertFalse(u.getMetaData("boogie").isPresent());
        // Remove existing key
        assertEquals(1234, u.removeMetaData("int").get().asInt());
        assertFalse(u.getMetaData("int").isPresent());
        // Try to remove non-existent key
        assertFalse(u.removeMetaData("ggogg").isPresent());
        // Set the meta data as blank
        assertFalse(u.getMetaData().get().isEmpty());
        u.setMetaData(new HashMap<>());
        assertTrue(u.getMetaData().get().isEmpty());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#getInstance(org.bukkit.OfflinePlayer)}.
     */
    @Test
    void testGetInstanceOfflinePlayer() {
        OfflinePlayer op = mock(OfflinePlayer.class);
        when(op.getUniqueId()).thenReturn(uuid);
        @NonNull
        User offlineUser = User.getInstance(op);
        // Get it again and it should be the same because the UUID is the same
        User again = User.getInstance(op);
        assertEquals(offlineUser, again);
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#getOfflinePlayer()}.
     */
    @Test
    void testGetOfflinePlayer() {
        User.clearUsers();
        OfflinePlayer op = mock(OfflinePlayer.class);
        when(op.getUniqueId()).thenReturn(uuid);
        @NonNull
        User offlineUser = User.getInstance(op);
        assertEquals(op, offlineUser.getOfflinePlayer());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#isOfflinePlayer()}.
     */
    @Test
    void testIsOfflinePlayer() {
        User.clearUsers();
        OfflinePlayer op = mock(OfflinePlayer.class);
        when(op.getUniqueId()).thenReturn(uuid);
        @NonNull
        User offlineUser = User.getInstance(op);
        assertTrue(offlineUser.isOfflinePlayer());
        User.clearUsers();
        User s = User.getInstance(sender);
        assertFalse(s.isOfflinePlayer());
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        assertTrue(p.isOfflinePlayer());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#addPerm(java.lang.String)}.
     */
    @Test
    void testAddPerm() {
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        p.addPerm("test.perm");
        verify(mockPlayer).addAttachment(plugin, "test.perm", true);
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#removePerm(java.lang.String)}.
     */
    @Test
    void testRemovePerm() {
        User.clearUsers();
        // No perms to start
        when(mockPlayer.getEffectivePermissions()).thenReturn(Collections.emptySet());
        when(mockPlayer.hasPermission(anyString())).thenReturn(false);
        User p = User.getInstance(mockPlayer);
        assertTrue(p.removePerm("test.perm"));
        verify(mockPlayer).recalculatePermissions();
        // Has the perm
        PermissionAttachmentInfo pi = mock(PermissionAttachmentInfo.class);
        when(pi.getPermission()).thenReturn("test.perm");
        PermissionAttachment attachment = mock(PermissionAttachment.class);
        when(pi.getAttachment()).thenReturn(attachment);
        when(mockPlayer.getEffectivePermissions()).thenReturn(Set.of(pi));
        assertTrue(p.removePerm("test.perm"));
        verify(mockPlayer).removeAttachment(attachment);
    }



    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#getTranslation(org.bukkit.World, java.lang.String, java.lang.String[])}.
     */
    @Test
    void testGetTranslationWorldStringStringArray() {
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        // No addon
        World world = mock(World.class);
        assertEquals("mock §atranslation §btastybento", p.getTranslation(world, "test.ref", "[test]", "tastybento"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#getTranslation(org.bukkit.World, java.lang.String, java.lang.String[])}.
     */
    @Test
    void testGetTranslationWorldStringStringArrayWwithAddon() {
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        World world = mock(World.class);

        GameModeAddon gameAddon = mock(GameModeAddon.class);
        AddonDescription desc = new Builder("main", "gameAddon", "1.0").build();
        when(gameAddon.getDescription()).thenReturn(desc);
        when(iwm.getAddon(any(World.class))).thenReturn(Optional.of(gameAddon));
        assertEquals("mock §atranslation §btastybento", p.getTranslation(world, "test.ref", "[test]", "tastybento"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#getTranslation(java.lang.String, java.lang.String[])}.
     */
    @Test
    void testGetTranslationStringStringArray() {
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        assertEquals("mock §atranslation §btastybento", p.getTranslation("test.ref", "[test]", "tastybento"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#notify(java.lang.String, java.lang.String[])}.
     */
    @Test
    void testNotifyStringStringArray() {
        Notifier notifier = mock(Notifier.class);
        when(plugin.getNotifier()).thenReturn(notifier);
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        p.notify(TEST_TRANSLATION, "[test]", "tastybento");
        verify(notifier).notify(any(User.class), eq("mock §atranslation §btastybento"));

    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#notify(org.bukkit.World, java.lang.String, java.lang.String[])}.
     */
    @Test
    void testNotifyWorldStringStringArray() {
        Notifier notifier = mock(Notifier.class);
        when(plugin.getNotifier()).thenReturn(notifier);
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        World world = mock(World.class);

        GameModeAddon gameAddon = mock(GameModeAddon.class);
        AddonDescription desc = new Builder("main", "gameAddon", "1.0").build();
        when(gameAddon.getDescription()).thenReturn(desc);
        when(iwm.getAddon(any(World.class))).thenReturn(Optional.of(gameAddon));
        p.notify(world, TEST_TRANSLATION, "[test]", "tastybento");
        verify(notifier).notify(any(User.class), eq("mock §atranslation §btastybento"));

    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#getLocale()}.
     */
    @Test
    void testGetLocaleDefaultLanguage() {
        Settings settings = mock(Settings.class);
        when(settings.getDefaultLanguage()).thenReturn("en-US");
        when(plugin.getSettings()).thenReturn(settings);
        User.clearUsers();
        User console = User.getInstance(sender);
        assertEquals(Locale.US, console.getLocale());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#getLocale()}.
     */
    @Test
    void testGetLocale() {
        Settings settings = mock(Settings.class);
        when(settings.getDefaultLanguage()).thenReturn("en-US");
        when(plugin.getSettings()).thenReturn(settings);
        when(pm.getLocale(uuid)).thenReturn("fr-FR");
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        assertEquals(Locale.FRANCE, p.getLocale());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#inWorld()}.
     */
    @Test
    void testInWorld() {
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        Location locationMock = mock(Location.class);
        when(mockPlayer.getLocation()).thenReturn(locationMock);
        when(iwm.inWorld(any(Location.class))).thenReturn(false);
        assertFalse(p.inWorld());
        when(iwm.inWorld(any(Location.class))).thenReturn(true);
        assertTrue(p.inWorld());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#spawnParticle(org.bukkit.Particle, java.lang.Object, double, double, double)}.
     */
    @Test
    void testSpawnParticleParticleObjectDoubleDoubleDoubleError() {
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        try {
            p.spawnParticle(Particle.DUST, 4, 0.0d, 0.0d, 0.0d);
        } catch (Exception e) {
            assertEquals("A non-null DustOptions must be provided when using Particle.DUST as particle.",
                    e.getMessage());
        }
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#spawnParticle(org.bukkit.Particle, java.lang.Object, double, double, double)}.
     */
    @Test
    void testSpawnParticleParticleObjectDoubleDoubleDouble() {
        User.clearUsers();
        Location loc = mock(Location.class);
        when(mockPlayer.getLocation()).thenReturn(loc);
        when(loc.toVector()).thenReturn(new Vector(1,1,1));

        User p = User.getInstance(mockPlayer);
        p.spawnParticle(Particle.SHRIEK, 4, 0.0d, 0.0d, 0.0d);
        verify(mockPlayer).spawnParticle(Particle.SHRIEK, 0.0d, 0.0d, 0.0d, 1, 4);

    }


    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#spawnParticle(org.bukkit.Particle, org.bukkit.Particle.DustOptions, double, double, double)}.
     */
    @Test
    void testSpawnParticleParticleDustOptionsDoubleDoubleDouble() {
        User.clearUsers();
        Location loc = mock(Location.class);
        when(mockPlayer.getLocation()).thenReturn(loc);
        when(loc.toVector()).thenReturn(new Vector(1,1,1));

        User p = User.getInstance(mockPlayer);
        DustOptions dust = mock(DustOptions.class);
        p.spawnParticle(Particle.DUST, dust, 0.0d, 0.0d, 0.0d);
        verify(mockPlayer).spawnParticle(Particle.DUST, 0.0d, 0.0d, 0.0d, 1, 0, 0, 0, 1, dust);

    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#spawnParticle(org.bukkit.Particle, org.bukkit.Particle.DustOptions, int, int, int)}.
     */
    @Test
    void testSpawnParticleParticleDustOptionsIntIntInt() {
        User.clearUsers();
        Location loc = mock(Location.class);
        when(mockPlayer.getLocation()).thenReturn(loc);
        when(loc.toVector()).thenReturn(new Vector(1,1,1));
   
        User p = User.getInstance(mockPlayer);
        DustOptions dust = mock(DustOptions.class);
        p.spawnParticle(Particle.DUST, dust, 0, 0, 0);
        verify(mockPlayer).spawnParticle(Particle.DUST, 0.0d, 0.0d, 0.0d, 1, 0, 0, 0, 1, dust);

    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#setAddon(world.bentobox.bentobox.api.addons.Addon)}.
     */
    @Test
    void testSetAddon() {
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        Addon addon = mock(Addon.class);
        when(addon.getDescription()).thenReturn(new Builder("main", "gameAddon", "1.0").build());
        p.setAddon(addon);
        p.getTranslation(TEST_TRANSLATION);
        // getDescription() is consulted for the addon translation prefix. The [gamemode] token is
        // no longer substituted (and its getDescription() calls skipped) unless the string actually
        // contains it - TEST_TRANSLATION does not - so verify it is simply used at least once.
        verify(addon, atLeastOnce()).getDescription();
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#getMetaData()}.
     */
    @Test
    void testGetMetaData() {
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        when(pm.getPlayer(uuid)).thenReturn(players);
        assertEquals(Optional.of(new HashMap<>()), p.getMetaData());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.user.User#setMetaData(java.util.Map)}.
     */
    @Test
    void testSetMetaData() {
        User.clearUsers();
        User p = User.getInstance(mockPlayer);
        when(pm.getPlayer(uuid)).thenReturn(players);
        Map<String, MetaDataValue> metaData = new HashMap<>();
        p.setMetaData(metaData);
        assertEquals(Optional.of(metaData), p.getMetaData());
    }

    /**
     * Verifies that bold formatting in a prefix does not leak into the
     * surrounding message text after substitution.
     */
    @Test
    void testPrefixBoldDoesNotLeak() {
        // Prefix with bold that should be contained
        String prefix = "<gold><bold>[BentoBox]: </bold></gold>";
        String message = "[prefix_bentobox]Welcome to the island!";

        // Return prefix for "prefixes.bentobox" key, message for the reference
        when(testLm.get(any(), eq("prefixes.bentobox"))).thenReturn(prefix);
        when(testLm.get(any(), eq("a.reference"))).thenReturn(message);
        when(testLm.getAvailablePrefixes(any())).thenReturn(Set.of("bentobox"));

        String result = user.getTranslation("a.reference");

        // The result is a legacy §-coded string.
        // Bold (§l) must NOT appear before "Welcome" — the reset (§r) should separate them.
        int welcomeIdx = result.indexOf("Welcome");
        assertTrue(welcomeIdx > 0, "Expected 'Welcome' in result: " + result);

        // Check that there's a reset (§r) between the prefix and "Welcome"
        String beforeWelcome = result.substring(0, welcomeIdx);
        assertTrue(beforeWelcome.contains("\u00A7r"),
                "Expected §r reset before 'Welcome' to stop bold leakage: " + result);
    }

    /**
     * Metadata is kept in the player's database object, so changing it must save the player.
     */
    @Test
    void testMetaDataIsSavedOnlyWhenItChanges() {
        User u = User.getInstance(mockPlayer);
        clearInvocations(pm);
        u.putMetaData("key", new MetaDataValue(1));
        verify(pm).savePlayer(uuid);
        // Same value, no save
        u.putMetaData("key", new MetaDataValue(1));
        verify(pm).savePlayer(uuid);
        u.putMetaData("key", new MetaDataValue(2));
        verify(pm, times(2)).savePlayer(uuid);
        // A null value removes the key
        u.putMetaData("key", null);
        verify(pm, times(3)).savePlayer(uuid);
        // Nothing to remove, no save
        u.removeMetaData("key");
        verify(pm, times(3)).savePlayer(uuid);
        u.setMetaData(new HashMap<>());
        verify(pm, times(4)).savePlayer(uuid);
    }
}
