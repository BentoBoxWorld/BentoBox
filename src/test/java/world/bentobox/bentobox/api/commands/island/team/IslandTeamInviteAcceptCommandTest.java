package world.bentobox.bentobox.api.commands.island.team;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.HashMap;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.google.common.collect.ImmutableSet;

import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import world.bentobox.bentobox.RanksManagerTestSetup;
import world.bentobox.bentobox.Settings;
import world.bentobox.bentobox.TestWorldSettings;
import world.bentobox.bentobox.api.configuration.WorldSettings;
import world.bentobox.bentobox.api.events.IslandBaseEvent;
import world.bentobox.bentobox.api.events.island.IslandRankChangeEvent;
import world.bentobox.bentobox.api.events.team.TeamEvent;
import world.bentobox.bentobox.api.events.team.TeamEvent.TeamEventBuilder;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.bentobox.database.objects.TeamInvite;
import world.bentobox.bentobox.database.objects.TeamInvite.Type;
import world.bentobox.bentobox.managers.CommandsManager;
import world.bentobox.bentobox.managers.LocalesManager;
import world.bentobox.bentobox.managers.PlayersManager;
import world.bentobox.bentobox.managers.RanksManager;

/**
 * @author tastybento
 *
 */
class IslandTeamInviteAcceptCommandTest extends RanksManagerTestSetup {

    @Mock
    private IslandTeamCommand itc;
    @Mock
    private User user;
    @Mock
    private PlayersManager pm;
    private UUID notUUID;
    @Mock
    private Settings s;
    @Mock
    private IslandTeamInviteAcceptCommand c;
    @Mock
    private TeamInvite invite;

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();

        // Command manager
        CommandsManager cm = mock(CommandsManager.class);
        when(plugin.getCommandsManager()).thenReturn(cm);

        // Settings
        when(plugin.getSettings()).thenReturn(s);

        // Player
        when(user.isOp()).thenReturn(false);
        uuid = UUID.randomUUID();
        notUUID = UUID.randomUUID();
        while (notUUID.equals(uuid)) {
            notUUID = UUID.randomUUID();
        }
        when(user.getUniqueId()).thenReturn(uuid);
        when(user.getPlayer()).thenReturn(mockPlayer);
        when(user.getName()).thenReturn("tastybento");
        User.setPlugin(plugin);

        // Parent command has no aliases
        when(itc.getSubCommandAliases()).thenReturn(new HashMap<>());
        when(itc.getPermissionPrefix()).thenReturn("bskyblock.");
        when(itc.getInvite(any())).thenReturn(invite);
        when(itc.getInviter(any())).thenReturn(notUUID);

        // Player has island to begin with
        when(im.hasIsland(any(), any(UUID.class))).thenReturn(true);
        when(im.inTeam(any(), any(UUID.class))).thenReturn(true);
        when(im.getIsland(any(), any(UUID.class))).thenReturn(island);
        // Island
        when(island.getRank(any(User.class))).thenReturn(RanksManager.OWNER_RANK);
        when(island.getRank(any(UUID.class))).thenReturn(RanksManager.OWNER_RANK);
        when(island.getRankCommand(anyString())).thenReturn(RanksManager.OWNER_RANK);
        when(im.getIsland(any(), any(User.class))).thenReturn(island);

        // Has team
        when(im.inTeam(any(), eq(uuid))).thenReturn(true);

        // Player Manager
        when(plugin.getPlayers()).thenReturn(pm);

        // Locales
        LocalesManager lm = mock(LocalesManager.class);
        when(lm.get(any(), any())).thenReturn("mock translation");
        when(plugin.getLocalesManager()).thenReturn(lm);
        when(user.getTranslation(anyString())).thenReturn("mock translation2");

        // IWM friendly name
        when(iwm.getFriendlyName(any())).thenReturn("BSkyBlock");
        TestWorldSettings worldSettings = new TestWorldSettings();
        when(iwm.getWorldSettings(any())).thenReturn(worldSettings);

        // Invite
        when(invite.getType()).thenReturn(Type.TEAM);

        // Team invite accept command
        c = new IslandTeamInviteAcceptCommand(itc);
    }

    @Override
    @AfterEach
    public void tearDown() throws Exception {
        super.tearDown();
    }

    /**
     * Test method for
     * {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#IslandTeamInviteAcceptCommand(world.bentobox.bentobox.api.commands.island.team.IslandTeamCommand)}.
     */
    @Test
    void testIslandTeamInviteAcceptCommand() {
        assertEquals("accept", c.getLabel());
    }

    /**
     * Test method for
     * {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#setup()}.
     */
    @Test
    void testSetup() {
        assertTrue(c.isOnlyPlayer());
        assertEquals("commands.island.team.invite.accept.description", c.getDescription());
    }

    /**
     * Test method for
     * {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#canExecute(world.bentobox.bentobox.api.user.User, java.lang.String, java.util.List)}.
     */
    @Test
    void testCanExecuteNoInvite() {
        assertFalse(c.canExecute(user, "accept", Collections.emptyList()));
        verify(user).sendMessage("commands.island.team.invite.errors.none-invited-you");
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#canExecute(world.bentobox.bentobox.api.user.User, java.lang.String, java.util.List)}.
     */
    @Test
    void testCanExecuteInTeam() {
        when(itc.isInvited(any())).thenReturn(true);
        assertFalse(c.canExecute(user, "accept", Collections.emptyList()));
        verify(user).sendMessage("commands.island.team.invite.errors.you-already-are-in-team");
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#canExecute(world.bentobox.bentobox.api.user.User, java.lang.String, java.util.List)}.
     */
    @Test
    void testCanExecuteInvalidInvite() {
        when(itc.isInvited(any())).thenReturn(true);
        when(im.inTeam(any(), any())).thenReturn(false);
        when(island.getRank(any(UUID.class))).thenReturn(RanksManager.VISITOR_RANK);
        assertFalse(c.canExecute(user, "accept", Collections.emptyList()));
        verify(user, never()).sendMessage("commands.island.team.invite.errors.you-already-are-in-team");
        verify(user).sendMessage("commands.island.team.invite.errors.invalid-invite");
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#canExecute(world.bentobox.bentobox.api.user.User, java.lang.String, java.util.List)}.
     */
    @Test
    void testCanExecuteSubOwnerRankInvite() {
        when(itc.isInvited(any())).thenReturn(true);
        when(im.inTeam(any(), any())).thenReturn(false);
        when(island.getRank(any(UUID.class))).thenReturn(RanksManager.SUB_OWNER_RANK);
        when(island.getRankCommand(anyString())).thenReturn(RanksManager.SUB_OWNER_RANK);
        assertTrue(c.canExecute(user, "accept", Collections.emptyList()));
        verify(user, never()).sendMessage("commands.island.team.invite.errors.you-already-are-in-team");
        verify(user, never()).sendMessage("commands.island.team.invite.errors.invalid-invite");
        verify(pim).callEvent(any());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#canExecute(world.bentobox.bentobox.api.user.User, java.lang.String, java.util.List)}.
     */
    @Test
    void testCanExecuteInvalidInviteNull() {
        when(itc.getInviter(any())).thenReturn(null);
        when(itc.isInvited(any())).thenReturn(true);
        assertFalse(c.canExecute(user, "accept", Collections.emptyList()));
        verify(user, never()).sendMessage("commands.island.team.invite.errors.you-already-are-in-team");
        verify(user).sendMessage("commands.island.team.invite.errors.invalid-invite");
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#canExecute(world.bentobox.bentobox.api.user.User, java.lang.String, java.util.List)}.
     */
    @Test
    void testCanExecuteOkay() {
        when(itc.isInvited(any())).thenReturn(true);
        when(itc.getInviter(any())).thenReturn(notUUID);
        when(itc.getInvite(any())).thenReturn(invite);
        when(im.inTeam(any(), any())).thenReturn(false);
        assertTrue(c.canExecute(user, "accept", Collections.emptyList()));
        verify(user, never()).sendMessage("commands.island.team.invite.errors.you-already-are-in-team");
        verify(user, never()).sendMessage("commands.island.team.invite.errors.invalid-invite");
        verify(pim).callEvent(any());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#canExecute(world.bentobox.bentobox.api.user.User, java.lang.String, java.util.List)}.
     */
    @Test
    void testCanExecuteOkayTrust() {
        when(itc.isInvited(any())).thenReturn(true);
        when(itc.getInviter(any())).thenReturn(notUUID);
        when(itc.getInvite(any())).thenReturn(invite);
        when(invite.getType()).thenReturn(Type.TRUST);
        when(im.inTeam(any(), any())).thenReturn(false);
        assertTrue(c.canExecute(user, "accept", Collections.emptyList()));
        verify(user, never()).sendMessage("commands.island.team.invite.errors.you-already-are-in-team");
        verify(user, never()).sendMessage("commands.island.team.invite.errors.invalid-invite");
        // No event
        verify(pim, never()).callEvent(any());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#canExecute(world.bentobox.bentobox.api.user.User, java.lang.String, java.util.List)}.
     */
    @Test
    void testCanExecuteOkayCoop() {
        when(itc.isInvited(any())).thenReturn(true);
        when(itc.getInviter(any())).thenReturn(notUUID);
        when(itc.getInvite(any())).thenReturn(invite);
        when(invite.getType()).thenReturn(Type.COOP);
        when(im.inTeam(any(), any())).thenReturn(false);
        assertTrue(c.canExecute(user, "accept", Collections.emptyList()));
        verify(user, never()).sendMessage("commands.island.team.invite.errors.you-already-are-in-team");
        verify(user, never()).sendMessage("commands.island.team.invite.errors.invalid-invite");
        // No event
        verify(pim, never()).callEvent(any());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#canExecute(world.bentobox.bentobox.api.user.User, java.lang.String, java.util.List)}.
     */
    @Test
    void testCanExecuteEventBlocked() {
        when(itc.isInvited(any())).thenReturn(true);
        when(itc.getInviter(any())).thenReturn(notUUID);
        when(itc.getInvite(any())).thenReturn(invite);
        when(im.inTeam(any(), any())).thenReturn(false);
        when(im.hasIsland(any(), any(UUID.class))).thenReturn(true);
        // Block event
        MockedStatic<TeamEvent> mockedTeamEvent = Mockito.mockStatic(TeamEvent.class);
        TeamEventBuilder teb = mock(TeamEventBuilder.class);
        when(teb.island(any())).thenReturn(teb);
        when(teb.involvedPlayer(any())).thenReturn(teb);
        when(teb.reason(any())).thenReturn(teb);
        IslandBaseEvent ibe = mock(IslandBaseEvent.class);
        when(ibe.isCancelled()).thenReturn(true);
        when(teb.build()).thenReturn(ibe);
        mockedTeamEvent.when(TeamEvent::builder).thenReturn(teb);
        assertFalse(c.canExecute(user, "accept", Collections.emptyList()));
        verify(user, never()).sendMessage("commands.island.team.invite.errors.you-already-are-in-team");
        verify(user, never()).sendMessage("commands.island.team.invite.errors.invalid-invite");
    }

    /**
     * Test method for
     * {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#execute(world.bentobox.bentobox.api.user.User, java.lang.String, java.util.List)}.
     */
    @Test
    void testExecuteUserStringListOfString() {
        // Team
        assertTrue(c.execute(user, "accept", Collections.emptyList()));
        verify(user).getTranslation("commands.island.team.invite.accept.confirmation");
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#execute(world.bentobox.bentobox.api.user.User, java.lang.String, java.util.List)}.
     */
    @Test
    void testExecuteUserStringListOfStringCoop() {
        // Coop
        when(invite.getType()).thenReturn(Type.COOP);
        assertTrue(c.execute(user, "accept", Collections.emptyList()));
        verify(user).sendMessage("commands.confirmation.confirm", "[seconds]", "0");
    }

    /**
     * Test method for
     * {@link world.bentobox.bentobox.api.commands.island.team.IslandTeamInviteAcceptCommand#execute(world.bentobox.bentobox.api.user.User, java.lang.String, java.util.List)}.
     */
    @Test
    void testExecuteUserStringListOfStringTrust() {
        // Trust
        when(invite.getType()).thenReturn(Type.TRUST);
        assertTrue(c.execute(user, "accept", Collections.emptyList()));
        verify(user).sendMessage("commands.confirmation.confirm", "[seconds]", "0");
    }

    /**
     * Accepting a trust invite reports the rank the player had before being trusted.
     */
    @Test
    void testAcceptTrustInviteRankChangeEvent() {
        Island inviteIsland = mockInviteIsland(RanksManager.VISITOR_RANK);
        Mockito.doAnswer(inv -> when(inviteIsland.getRank(any(User.class))).thenReturn(RanksManager.TRUSTED_RANK))
                .when(inviteIsland).setRank(any(User.class), anyInt());
        c.acceptTrustInvite(user, invite);
        IslandRankChangeEvent e = getRankChangeEvent();
        assertEquals(uuid, e.getPlayerUUID());
        assertEquals(RanksManager.VISITOR_RANK, e.getOldRank());
        assertEquals(RanksManager.TRUSTED_RANK, e.getNewRank());
    }

    /**
     * Accepting a coop invite reports the rank the player had before becoming a coop.
     */
    @Test
    void testAcceptCoopInviteRankChangeEvent() {
        Island inviteIsland = mockInviteIsland(RanksManager.VISITOR_RANK);
        Mockito.doAnswer(inv -> when(inviteIsland.getRank(any(User.class))).thenReturn(RanksManager.COOP_RANK))
                .when(inviteIsland).setRank(any(User.class), anyInt());
        c.acceptCoopInvite(user, invite);
        IslandRankChangeEvent e = getRankChangeEvent();
        assertEquals(uuid, e.getPlayerUUID());
        assertEquals(RanksManager.VISITOR_RANK, e.getOldRank());
        assertEquals(RanksManager.COOP_RANK, e.getNewRank());
    }

    /**
     * Joining a team reports the rank the player had on the island before joining.
     */
    @Test
    void testAcceptTeamInviteRankChangeEvent() {
        when(itc.getWorld()).thenReturn(world);
        when(iwm.getOnJoinCommands(any())).thenReturn(Collections.emptyList());
        Island teamIsland = mockInviteIsland(RanksManager.COOP_RANK);
        when(teamIsland.getOwner()).thenReturn(notUUID);
        when(im.getIslands(any(), any(UUID.class))).thenReturn(Collections.emptyList());
        when(im.homeTeleportAsync(any(World.class), any(Player.class)))
                .thenReturn(CompletableFuture.completedFuture(true));
        Mockito.doAnswer(inv -> when(teamIsland.getRank(any(User.class))).thenReturn(RanksManager.MEMBER_RANK))
                .when(im).setJoinTeam(teamIsland, uuid);
        c.acceptTeamInvite(user, invite);
        IslandRankChangeEvent e = getRankChangeEvent();
        assertEquals(uuid, e.getPlayerUUID());
        assertEquals(RanksManager.COOP_RANK, e.getOldRank());
        assertEquals(RanksManager.MEMBER_RANK, e.getNewRank());
    }

    /**
     * Makes the invite point at a new island on which the player has the given rank.
     */
    private Island mockInviteIsland(int rank) {
        String islandId = UUID.randomUUID().toString();
        when(invite.getIslandID()).thenReturn(islandId);
        when(invite.getInviter()).thenReturn(notUUID);
        Island inviteIsland = mock(Island.class);
        when(inviteIsland.getMemberSet(anyInt(), anyBoolean())).thenReturn(ImmutableSet.of());
        when(inviteIsland.getRank(any(User.class))).thenReturn(rank);
        when(im.getIslandById(islandId)).thenReturn(Optional.of(inviteIsland));
        when(im.getMaxMembers(any(), anyInt())).thenReturn(4);
        return inviteIsland;
    }

    private IslandRankChangeEvent getRankChangeEvent() {
        ArgumentCaptor<Event> events = ArgumentCaptor.forClass(Event.class);
        verify(pim, Mockito.atLeastOnce()).callEvent(events.capture());
        return events.getAllValues().stream().filter(IslandRankChangeEvent.class::isInstance)
                .map(IslandRankChangeEvent.class::cast).findFirst().orElseThrow();
    }

    /**
     * Test that XP is reset when accepting a team invite and isDisallowTeamMemberIslands is true (default).
     */
    @Test
    void testAcceptTeamInvite_xpResetWhenDisallowTeamMemberIslandsTrue() {
        // Set up world settings with isDisallowTeamMemberIslands = true (default) and isOnJoinResetXP = true
        when(itc.getWorld()).thenReturn(world);
        when(iwm.isOnJoinResetXP(any())).thenReturn(true);
        when(iwm.getOnJoinCommands(any())).thenReturn(Collections.emptyList());

        // Set up team island
        String islandId = UUID.randomUUID().toString();
        when(invite.getIslandID()).thenReturn(islandId);
        when(invite.getInviter()).thenReturn(notUUID);
        Island teamIsland = mock(Island.class);
        when(teamIsland.getOwner()).thenReturn(notUUID);
        when(teamIsland.getMemberSet(anyInt(), anyBoolean())).thenReturn(ImmutableSet.of());
        when(im.getIslandById(islandId)).thenReturn(Optional.of(teamIsland));
        when(im.getMaxMembers(any(), anyInt())).thenReturn(4);
        when(im.getIslands(any(), any(UUID.class))).thenReturn(Collections.emptyList());
        when(im.homeTeleportAsync(any(World.class), any(Player.class)))
                .thenReturn(CompletableFuture.completedFuture(true));

        // Execute
        c.acceptTeamInvite(user, invite);

        // Verify XP was reset
        verify(mockPlayer).setLevel(0);
        verify(mockPlayer).setExp(0F);
        verify(mockPlayer).setTotalExperience(0);
    }

    /**
     * Test that XP is reset when accepting a team invite and isDisallowTeamMemberIslands is false.
     * This ensures XP resets also work when players are allowed to keep their own islands in a team.
     */
    @Test
    void testAcceptTeamInvite_xpResetWhenDisallowTeamMemberIslandsFalse() {
        // Override world settings to return isDisallowTeamMemberIslands = false
        WorldSettings ws = new TestWorldSettings() {
            @Override
            public boolean isDisallowTeamMemberIslands() {
                return false;
            }
        };
        when(itc.getWorld()).thenReturn(world);
        when(iwm.getWorldSettings(any())).thenReturn(ws);
        when(iwm.isOnJoinResetXP(any())).thenReturn(true);
        when(iwm.getOnJoinCommands(any())).thenReturn(Collections.emptyList());

        // Set up team island
        String islandId = UUID.randomUUID().toString();
        when(invite.getIslandID()).thenReturn(islandId);
        when(invite.getInviter()).thenReturn(notUUID);
        Island teamIsland = mock(Island.class);
        when(teamIsland.getOwner()).thenReturn(notUUID);
        when(teamIsland.getMemberSet(anyInt(), anyBoolean())).thenReturn(ImmutableSet.of());
        when(im.getIslandById(islandId)).thenReturn(Optional.of(teamIsland));
        when(im.getMaxMembers(any(), anyInt())).thenReturn(4);
        when(im.homeTeleportAsync(any(World.class), any(Player.class)))
                .thenReturn(CompletableFuture.completedFuture(true));

        // Execute
        c.acceptTeamInvite(user, invite);

        // Verify XP was reset even though isDisallowTeamMemberIslands is false
        verify(mockPlayer).setLevel(0);
        verify(mockPlayer).setExp(0F);
        verify(mockPlayer).setTotalExperience(0);
    }

    /**
     * Regression test for the InvSwitcher interaction bug: inventory/XP resets configured by
     * on-join.reset.* must run AFTER the player has been teleported to the island world, not
     * before. Running them earlier clears the inventory while the player is still standing in
     * their previous world, where another plugin (e.g. InvSwitcher) may then save the empty
     * state as that world's stored inventory and overwrite the player's real items.
     */
    @Test
    void testAcceptTeamInvite_inventoryClearWaitsForTeleport() {
        // Set up world settings with isOnJoinResetInventory = true (the trigger condition)
        when(itc.getWorld()).thenReturn(world);
        when(iwm.isOnJoinResetInventory(any())).thenReturn(true);
        when(iwm.isOnJoinResetXP(any())).thenReturn(true);
        when(iwm.getOnJoinCommands(any())).thenReturn(Collections.emptyList());

        // Set up team island
        String islandId = UUID.randomUUID().toString();
        when(invite.getIslandID()).thenReturn(islandId);
        when(invite.getInviter()).thenReturn(notUUID);
        Island teamIsland = mock(Island.class);
        when(teamIsland.getOwner()).thenReturn(notUUID);
        when(teamIsland.getMemberSet(anyInt(), anyBoolean())).thenReturn(ImmutableSet.of());
        when(im.getIslandById(islandId)).thenReturn(Optional.of(teamIsland));
        when(im.getMaxMembers(any(), anyInt())).thenReturn(4);
        when(im.getIslands(any(), any(UUID.class))).thenReturn(Collections.emptyList());

        // Teleport future is deliberately *not* completed yet so we can observe the order
        CompletableFuture<Boolean> pendingTeleport = new CompletableFuture<>();
        when(im.homeTeleportAsync(any(World.class), any(Player.class))).thenReturn(pendingTeleport);

        // Execute
        c.acceptTeamInvite(user, invite);

        // Before the teleport completes, none of the resets must have run.
        // Previously these were called synchronously before homeTeleportAsync, which let
        // them clear the player's inventory while they were still in their old world.
        verify(inv, never()).clear();
        verify(mockPlayer, never()).setLevel(0);
        verify(mockPlayer, never()).setExp(0F);
        verify(mockPlayer, never()).setTotalExperience(0);

        // Complete the teleport — now the on-join resets are allowed to run
        pendingTeleport.complete(true);

        verify(inv).clear();
        verify(mockPlayer).setLevel(0);
        verify(mockPlayer).setExp(0F);
        verify(mockPlayer).setTotalExperience(0);
    }

    /**
     * Test that XP is NOT reset when isOnJoinResetXP is false and isDisallowTeamMemberIslands is false.
     */
    @Test
    void testAcceptTeamInvite_xpNotResetWhenSettingDisabled() {
        // Override world settings to return isDisallowTeamMemberIslands = false
        WorldSettings ws = new TestWorldSettings() {
            @Override
            public boolean isDisallowTeamMemberIslands() {
                return false;
            }
        };
        when(itc.getWorld()).thenReturn(world);
        when(iwm.getWorldSettings(any())).thenReturn(ws);
        when(iwm.isOnJoinResetXP(any())).thenReturn(false);
        when(iwm.getOnJoinCommands(any())).thenReturn(Collections.emptyList());

        // Set up team island
        String islandId = UUID.randomUUID().toString();
        when(invite.getIslandID()).thenReturn(islandId);
        when(invite.getInviter()).thenReturn(notUUID);
        Island teamIsland = mock(Island.class);
        when(teamIsland.getOwner()).thenReturn(notUUID);
        when(teamIsland.getMemberSet(anyInt(), anyBoolean())).thenReturn(ImmutableSet.of());
        when(im.getIslandById(islandId)).thenReturn(Optional.of(teamIsland));
        when(im.getMaxMembers(any(), anyInt())).thenReturn(4);
        when(im.homeTeleportAsync(any(World.class), any(Player.class)))
                .thenReturn(CompletableFuture.completedFuture(true));

        // Execute
        c.acceptTeamInvite(user, invite);

        // Verify XP was NOT reset
        verify(mockPlayer, never()).setLevel(0);
        verify(mockPlayer, never()).setExp(0F);
        verify(mockPlayer, never()).setTotalExperience(0);
    }

    /**
     * An island already at its trust limit cannot gain another by invite.
     */
    @Test
    void testAcceptTrustInviteIslandFull() {
        Island inviteIsland = mockInviteIsland(RanksManager.VISITOR_RANK);
        when(inviteIsland.getMemberSet(RanksManager.TRUSTED_RANK, false)).thenReturn(ImmutableSet.of(notUUID));
        when(im.getMaxMembers(inviteIsland, RanksManager.TRUSTED_RANK)).thenReturn(1);

        c.acceptTrustInvite(user, invite);

        verify(user).sendMessage("commands.island.team.trust.is-full");
        verify(inviteIsland, never()).setRank(any(User.class), anyInt());
    }

    /**
     * An island already at its coop limit cannot gain another by invite.
     */
    @Test
    void testAcceptCoopInviteIslandFull() {
        Island inviteIsland = mockInviteIsland(RanksManager.VISITOR_RANK);
        when(inviteIsland.getMemberSet(RanksManager.COOP_RANK, false)).thenReturn(ImmutableSet.of(notUUID));
        when(im.getMaxMembers(inviteIsland, RanksManager.COOP_RANK)).thenReturn(1);

        c.acceptCoopInvite(user, invite);

        verify(user).sendMessage("commands.island.team.coop.is-full");
        verify(inviteIsland, never()).setRank(any(User.class), anyInt());
    }
}
