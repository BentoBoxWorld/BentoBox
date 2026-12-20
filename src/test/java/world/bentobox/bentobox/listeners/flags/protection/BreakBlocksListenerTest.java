package world.bentobox.bentobox.listeners.flags.protection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.CaveVinesPlant;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.Event.Result;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent.RemoveCause;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

import world.bentobox.bentobox.CommonTestSetup;
import world.bentobox.bentobox.api.addons.GameModeAddon;
import world.bentobox.bentobox.api.flags.Flag;
import world.bentobox.bentobox.lists.Flags;
import world.bentobox.bentobox.TestEvents;

/**
 * @author tastybento
 *
 */
class BreakBlocksListenerTest extends CommonTestSetup {

    private BreakBlocksListener bbl;
    @Mock
    private Block mockBlock;
    @Mock
    private ItemStack mockItem;

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();

        // Island manager
        // Default is that everything is allowed
        when(island.isAllowed(any(), any())).thenReturn(true);

        // Listener
        bbl = new BreakBlocksListener();
    }
    
    @Override
    @AfterEach
    public void tearDown() throws Exception {
        super.tearDown();
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onBlockBreak(org.bukkit.event.block.BlockBreakEvent)}.
     */
    @Test
    void testOnBlockBreakAllowed() {
        Block block = mock(Block.class);
        when(block.getLocation()).thenReturn(location);
        when(block.getType()).thenReturn(Material.DIRT);
        BlockBreakEvent e = new BlockBreakEvent(block, mockPlayer);
        bbl.onBlockBreak(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Makes the game mode guard the block at the test location with a flag of its own.
     * @return that flag
     */
    private Flag gameModeBreakFlag() {
        Flag own = new Flag.Builder("OWN_BLOCK", Material.GRASS_BLOCK).build();
        GameModeAddon gameMode = mock(GameModeAddon.class);
        when(gameMode.getBreakFlag(location)).thenReturn(Optional.of(own));
        when(iwm.getAddon(any())).thenReturn(Optional.of(gameMode));
        return own;
    }

    /**
     * The game mode's own flag allows the break although BREAK_BLOCKS, HARVEST and the rest do not.
     */
    @Test
    void testOnBlockBreakGameModeFlagAllows() {
        Flag own = gameModeBreakFlag();
        when(island.isAllowed(any(), any())).thenReturn(false);
        when(island.isAllowed(any(), eq(own))).thenReturn(true);
        for (Material material : new Material[] { Material.DIRT, Material.MELON, Material.CHEST }) {
            Block block = mock(Block.class);
            when(block.getLocation()).thenReturn(location);
            when(block.getType()).thenReturn(material);
            BlockBreakEvent e = new BlockBreakEvent(block, mockPlayer);
            bbl.onBlockBreak(e);
            new BlockInteractionListener().onBlockBreak(e);
            assertFalse(e.isCancelled(), material.name());
        }
        // Hitting a block that has a flag for being hit
        when(mockBlock.getLocation()).thenReturn(location);
        for (Material material : new Material[] { Material.CAKE, Material.SPAWNER, Material.TRIAL_SPAWNER,
                Material.DRAGON_EGG, Material.HOPPER }) {
            when(mockBlock.getType()).thenReturn(material);
            PlayerInteractEvent e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_BLOCK, mockItem, mockBlock, BlockFace.EAST);
            bbl.onPlayerInteract(e);
            assertSame(Result.ALLOW, e.useInteractedBlock(), material.name());
        }
    }

    /**
     * The game mode's own flag refuses the break although BREAK_BLOCKS allows it.
     */
    @Test
    void testOnBlockBreakGameModeFlagRefuses() {
        Flag own = gameModeBreakFlag();
        when(island.isAllowed(any(), eq(own))).thenReturn(false);
        Block block = mock(Block.class);
        when(block.getLocation()).thenReturn(location);
        when(block.getType()).thenReturn(Material.DIRT);
        BlockBreakEvent e = new BlockBreakEvent(block, mockPlayer);
        bbl.onBlockBreak(e);
        assertTrue(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onBlockBreak(org.bukkit.event.block.BlockBreakEvent)}.
     */
    @Test
    void testOnBlockBreakNotAllowed() {
        when(island.isAllowed(any(), any())).thenReturn(false);
        Block block = mock(Block.class);
        when(block.getType()).thenReturn(Material.DIRT);
        when(block.getLocation()).thenReturn(location);
        BlockBreakEvent e = new BlockBreakEvent(block, mockPlayer);
        bbl.onBlockBreak(e);
        assertTrue(e.isCancelled());
        verify(notifier).notify(any(), eq("protection.protected"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onBlockBreak(org.bukkit.event.block.BlockBreakEvent)}.
     */
    @Test
    void testOnBlockHarvestNotAllowed() {
        when(island.isAllowed(any(), 
                eq(Flags.HARVEST))).thenReturn(false);
        Block block = mock(Block.class);
        when(block.getType()).thenReturn(Material.PUMPKIN);
        when(block.getLocation()).thenReturn(location);
        BlockBreakEvent e = new BlockBreakEvent(block, mockPlayer);
        bbl.onBlockBreak(e);
        assertTrue(e.isCancelled());
        verify(notifier).notify(any(), eq("protection.protected"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onBlockBreak(org.bukkit.event.block.BlockBreakEvent)}.
     */
    @Test
    void testOnBlockHarvestAllowed() {
        when(island.isAllowed(any(), eq(Flags.BREAK_BLOCKS))).thenReturn(false);
        when(island.isAllowed(any(), eq(Flags.HARVEST))).thenReturn(true);
        Block block = mock(Block.class);
        when(block.getType()).thenReturn(Material.PUMPKIN);
        when(block.getLocation()).thenReturn(location);
        BlockBreakEvent e = new BlockBreakEvent(block, mockPlayer);
        bbl.onBlockBreak(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onBlockBreak(org.bukkit.event.block.BlockBreakEvent)}.
     * Ensures that breaking sugar cane is governed by the HARVEST flag, not BREAK_BLOCKS.
     */
    @Test
    void testOnBlockSugarCaneHarvestNotAllowed() {
        when(island.isAllowed(any(), eq(Flags.HARVEST))).thenReturn(false);
        Block block = mock(Block.class);
        when(block.getType()).thenReturn(Material.SUGAR_CANE);
        when(block.getLocation()).thenReturn(location);
        BlockBreakEvent e = new BlockBreakEvent(block, mockPlayer);
        bbl.onBlockBreak(e);
        assertTrue(e.isCancelled());
        verify(notifier).notify(any(), eq("protection.protected"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onBlockBreak(org.bukkit.event.block.BlockBreakEvent)}.
     * Ensures that breaking sugar cane is allowed when HARVEST is allowed (even if BREAK_BLOCKS is not).
     */
    @Test
    void testOnBlockSugarCaneHarvestAllowed() {
        when(island.isAllowed(any(), eq(Flags.BREAK_BLOCKS))).thenReturn(false);
        when(island.isAllowed(any(), eq(Flags.HARVEST))).thenReturn(true);
        Block block = mock(Block.class);
        when(block.getType()).thenReturn(Material.SUGAR_CANE);
        when(block.getLocation()).thenReturn(location);
        BlockBreakEvent e = new BlockBreakEvent(block, mockPlayer);
        bbl.onBlockBreak(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onBreakHanging(org.bukkit.event.hanging.HangingBreakByEntityEvent)}.
     */
    @Test
    void testOnBreakHangingAllowed() {
        Hanging hanging = mock(Hanging.class);
        when(hanging.getLocation()).thenReturn(location);
        RemoveCause cause = RemoveCause.ENTITY;
        HangingBreakByEntityEvent e = new HangingBreakByEntityEvent(hanging, mockPlayer, mock(DamageSource.class), cause);
        bbl.onBreakHanging(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onBreakHanging(org.bukkit.event.hanging.HangingBreakByEntityEvent)}.
     */
    @Test
    void testOnBreakHangingNotAllowed() {
        when(island.isAllowed(any(), any())).thenReturn(false);
        Hanging hanging = mock(Hanging.class);
        when(hanging.getLocation()).thenReturn(location);
        RemoveCause cause = RemoveCause.ENTITY;
        HangingBreakByEntityEvent e = new HangingBreakByEntityEvent(hanging, mockPlayer, mock(DamageSource.class), cause);
        bbl.onBreakHanging(e);
        assertTrue(e.isCancelled());
        verify(notifier).notify(any(), eq("protection.protected"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onBreakHanging(org.bukkit.event.hanging.HangingBreakByEntityEvent)}.
     */
    @Test
    void testOnBreakHangingNotPlayer() {
        Hanging hanging = mock(Hanging.class);
        when(hanging.getLocation()).thenReturn(location);
        RemoveCause cause = RemoveCause.EXPLOSION;
        HangingBreakByEntityEvent e = new HangingBreakByEntityEvent(hanging, mock(Creeper.class), mock(DamageSource.class), cause);
        bbl.onBreakHanging(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onBreakHanging(org.bukkit.event.hanging.HangingBreakByEntityEvent)}.
     */
    @Test
    void testOnBreakHangingNotPlayerProjectile() {
        Hanging hanging = mock(Hanging.class);
        when(hanging.getLocation()).thenReturn(location);
        RemoveCause cause = RemoveCause.PHYSICS;
        Arrow arrow = mock(Arrow.class);
        Skeleton skeletonMock = mock(Skeleton.class);
        when(arrow.getShooter()).thenReturn(skeletonMock);
        HangingBreakByEntityEvent e = new HangingBreakByEntityEvent(hanging, arrow, mock(DamageSource.class), cause);
        bbl.onBreakHanging(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onBreakHanging(org.bukkit.event.hanging.HangingBreakByEntityEvent)}.
     */
    @Test
    void testOnBreakHangingPlayerProjectileNotAllowed() {
        when(island.isAllowed(any(), any())).thenReturn(false);
        Hanging hanging = mock(Hanging.class);
        when(hanging.getLocation()).thenReturn(location);
        RemoveCause cause = RemoveCause.PHYSICS;
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(mockPlayer);
        HangingBreakByEntityEvent e = new HangingBreakByEntityEvent(hanging, arrow, mock(DamageSource.class), cause);
        bbl.onBreakHanging(e);
        assertTrue(e.isCancelled());
        verify(notifier).notify(any(), eq("protection.protected"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onBreakHanging(org.bukkit.event.hanging.HangingBreakByEntityEvent)}.
     */
    @Test
    void testOnBreakHangingPlayerProjectileAllowed() {
        Hanging hanging = mock(Hanging.class);
        when(hanging.getLocation()).thenReturn(location);
        RemoveCause cause = RemoveCause.PHYSICS;
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(mockPlayer);
        HangingBreakByEntityEvent e = new HangingBreakByEntityEvent(hanging, arrow, mock(DamageSource.class), cause);
        bbl.onBreakHanging(e);
        assertFalse(e.isCancelled());
        verify(notifier, never()).notify(any(), eq("protection.protected"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onPlayerInteract(org.bukkit.event.player.PlayerInteractEvent)}.
     */
    @Test
    void testOnPlayerInteractNotHit() {
        ItemStack item = mock(ItemStack.class);
        Block block = mock(Block.class);
        when(block.getLocation()).thenReturn(location);
        PlayerInteractEvent e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_AIR, item, block, BlockFace.EAST);
        bbl.onPlayerInteract(e);
        assertEquals(Result.ALLOW, e.useInteractedBlock());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onPlayerInteract(org.bukkit.event.player.PlayerInteractEvent)}.
     */
    @Test
    void testOnPlayerInteractHitWrongType() {
        ItemStack item = mock(ItemStack.class);
        Block block = mock(Block.class);
        when(block.getLocation()).thenReturn(location);
        when(block.getType()).thenReturn(Material.STONE);
        PlayerInteractEvent e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_BLOCK, item, block,
                BlockFace.EAST);
        bbl.onPlayerInteract(e);
        assertEquals(Result.ALLOW, e.useInteractedBlock());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onPlayerInteract(org.bukkit.event.player.PlayerInteractEvent)}.
     */
    @SuppressWarnings("deprecation")
    @Test
    void testOnPlayerInteractHitCakeSpawnerDragonEggOK() {
        ItemStack item = mock(ItemStack.class);
        Block block = mock(Block.class);
        when(block.getLocation()).thenReturn(location);
        when(block.getType()).thenReturn(Material.CAKE);
        PlayerInteractEvent e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_BLOCK, item, block,
                BlockFace.EAST);
        bbl.onPlayerInteract(e);
        assertFalse(e.isCancelled());
        when(block.getType()).thenReturn(Material.SPAWNER);
        e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_BLOCK, item, block, BlockFace.EAST);
        bbl.onPlayerInteract(e);
        assertFalse(e.isCancelled());
        when(block.getType()).thenReturn(Material.DRAGON_EGG);
        e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_BLOCK, item, block, BlockFace.EAST);
        bbl.onPlayerInteract(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onPlayerInteract(org.bukkit.event.player.PlayerInteractEvent)}.
     */
    @Test
    void testOnPlayerInteractHitCakeSpawnerDragonEggNotOK() {
        when(island.isAllowed(any(), any())).thenReturn(false);
        ItemStack item = mock(ItemStack.class);
        Block block = mock(Block.class);
        when(block.getLocation()).thenReturn(location);
        when(block.getType()).thenReturn(Material.CAKE);
        PlayerInteractEvent e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_BLOCK, item, block,
                BlockFace.EAST);
        bbl.onPlayerInteract(e);
        assertEquals(Result.DENY, e.useInteractedBlock());
        when(block.getType()).thenReturn(Material.SPAWNER);
        e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_BLOCK, item, block, BlockFace.EAST);
        bbl.onPlayerInteract(e);
        assertEquals(Result.DENY, e.useInteractedBlock());
        when(block.getType()).thenReturn(Material.DRAGON_EGG);
        e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_BLOCK, item, block, BlockFace.EAST);
        bbl.onPlayerInteract(e);
        assertEquals(Result.DENY, e.useInteractedBlock());
        verify(notifier, times(3)).notify(any(), eq("protection.protected"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onVehicleDamageEvent(org.bukkit.event.vehicle.VehicleDamageEvent)}.
     */
    @Test
    void testOnVehicleDamageEventAllowed() {
        Vehicle vehicle = mock(Vehicle.class);
        when(vehicle.getLocation()).thenReturn(location);
        when(vehicle.getType()).thenReturn(EntityType.MINECART);
        VehicleDamageEvent e = new VehicleDamageEvent(vehicle, mock(DamageSource.class), mockPlayer, 10);
        bbl.onVehicleDamageEvent(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onVehicleDamageEvent(org.bukkit.event.vehicle.VehicleDamageEvent)}.
     */
    @Test
    void testOnVehicleDamageEventNotAllowedMinecart() {
        when(island.isAllowed(any(), any())).thenReturn(false);
        Vehicle vehicle = mock(Vehicle.class);
        when(vehicle.getLocation()).thenReturn(location);
        when(vehicle.getType()).thenReturn(EntityType.MINECART);
        VehicleDamageEvent e = new VehicleDamageEvent(vehicle, mock(DamageSource.class), mockPlayer, 10);
        bbl.onVehicleDamageEvent(e);
        assertTrue(e.isCancelled());
        verify(notifier).notify(any(), eq("protection.protected"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onVehicleDamageEvent(org.bukkit.event.vehicle.VehicleDamageEvent)}.
     */
    @Test
    void testOnVehicleDamageEventNotAllowedBoat() {
        when(island.isAllowed(any(), any())).thenReturn(false);
        Vehicle vehicle = mock(Vehicle.class);
        when(vehicle.getLocation()).thenReturn(location);
        when(vehicle.getType()).thenReturn(EntityType.ACACIA_BOAT);
        VehicleDamageEvent e = new VehicleDamageEvent(vehicle, mock(DamageSource.class), mockPlayer, 10);
        bbl.onVehicleDamageEvent(e);
        assertTrue(e.isCancelled());
        verify(notifier).notify(any(), eq("protection.protected"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onVehicleDamageEvent(org.bukkit.event.vehicle.VehicleDamageEvent)}.
     */
    @Test
    void testOnVehicleDamageEventNotAllowedElse() {
        when(island.isAllowed(any(), any())).thenReturn(false);
        Vehicle vehicle = mock(Vehicle.class);
        when(vehicle.getLocation()).thenReturn(location);
        when(vehicle.getType()).thenReturn(EntityType.TRIDENT);
        VehicleDamageEvent e = new VehicleDamageEvent(vehicle, mock(DamageSource.class), mockPlayer, 10);
        bbl.onVehicleDamageEvent(e);
        assertTrue(e.isCancelled());
        verify(notifier).notify(any(), eq("protection.protected"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onVehicleDamageEvent(org.bukkit.event.vehicle.VehicleDamageEvent)}.
     */
    @Test
    void testOnVehicleDamageEventWrongWorld() {
        when(iwm.inWorld(any(Location.class))).thenReturn(false);
        Vehicle vehicle = mock(Vehicle.class);
        when(vehicle.getLocation()).thenReturn(location);
        VehicleDamageEvent e = new VehicleDamageEvent(vehicle, mock(DamageSource.class), mockPlayer, 10);
        bbl.onVehicleDamageEvent(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onVehicleDamageEvent(org.bukkit.event.vehicle.VehicleDamageEvent)}.
     */
    @Test
    void testOnVehicleDamageEventNotPlayer() {
        Vehicle vehicle = mock(Vehicle.class);
        when(vehicle.getLocation()).thenReturn(location);
        VehicleDamageEvent e = new VehicleDamageEvent(vehicle, mock(DamageSource.class), mock(Creeper.class), 10);
        bbl.onVehicleDamageEvent(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onEntityDamage(org.bukkit.event.entity.EntityDamageByEntityEvent)}.
     */
    @Test
    void testOnEntityDamageNotCovered() {
        DamageCause cause = DamageCause.ENTITY_ATTACK;
        Entity damagee = mockPlayer;
        Entity damager = mockPlayer;
        EntityDamageByEntityEvent e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onEntityDamage(org.bukkit.event.entity.EntityDamageByEntityEvent)}.
     */
    @Test
    void testOnEntityDamageAllowed() {
        DamageCause cause = DamageCause.ENTITY_ATTACK;
        Entity damagee = mock(ArmorStand.class);
        Entity damager = mockPlayer;
        EntityDamageByEntityEvent e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertFalse(e.isCancelled());
        damagee = mock(ItemFrame.class);
        e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertFalse(e.isCancelled());
        damagee = mock(EnderCrystal.class);
        e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onEntityDamage(org.bukkit.event.entity.EntityDamageByEntityEvent)}.
     */
    @Test
    void testOnEntityDamageNotAllowed() {
        when(island.isAllowed(any(), any())).thenReturn(false);
        DamageCause cause = DamageCause.ENTITY_ATTACK;
        Entity damagee = mock(ArmorStand.class);
        when(damagee.getLocation()).thenReturn(location);
        Entity damager = mockPlayer;
        EntityDamageByEntityEvent e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertTrue(e.isCancelled());
        damagee = mock(ItemFrame.class);
        when(damagee.getLocation()).thenReturn(location);
        e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertTrue(e.isCancelled());
        damagee = mock(EnderCrystal.class);
        when(damagee.getLocation()).thenReturn(location);
        e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertTrue(e.isCancelled());
        verify(notifier, times(3)).notify(any(), eq("protection.protected"));
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onEntityDamage(org.bukkit.event.entity.EntityDamageByEntityEvent)}.
     */
    @Test
    void testOnEntityDamageAllowedProjectile() {
        DamageCause cause = DamageCause.ENTITY_ATTACK;
        Entity damagee = mock(ArmorStand.class);
        Projectile damager = mock(Projectile.class);
        when(damager.getShooter()).thenReturn(mockPlayer);
        EntityDamageByEntityEvent e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertFalse(e.isCancelled());
        damagee = mock(ItemFrame.class);
        e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertFalse(e.isCancelled());
        damagee = mock(EnderCrystal.class);
        e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onEntityDamage(org.bukkit.event.entity.EntityDamageByEntityEvent)}.
     */
    @Test
    void testOnEntityDamageAllowedProjectileNotPlayer() {
        DamageCause cause = DamageCause.ENTITY_ATTACK;
        Entity damagee = mock(ArmorStand.class);
        Projectile damager = mock(Projectile.class);
        Skeleton skeletonMock = mock(Skeleton.class);
        when(damager.getShooter()).thenReturn(skeletonMock);
        EntityDamageByEntityEvent e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertFalse(e.isCancelled());
        damagee = mock(ItemFrame.class);
        e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertFalse(e.isCancelled());
        damagee = mock(EnderCrystal.class);
        e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertFalse(e.isCancelled());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onEntityDamage(org.bukkit.event.entity.EntityDamageByEntityEvent)}.
     */
    @Test
    void testOnEntityDamageNotAllowedProjectile() {
        when(island.isAllowed(any(), any())).thenReturn(false);
        DamageCause cause = DamageCause.ENTITY_ATTACK;
        Entity damagee = mock(ArmorStand.class);
        when(damagee.getLocation()).thenReturn(location);
        Projectile damager = mock(Projectile.class);
        when(damager.getShooter()).thenReturn(mockPlayer);
        EntityDamageByEntityEvent e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertTrue(e.isCancelled());
        verify(damagee).setFireTicks(0);

        damagee = mock(ItemFrame.class);
        when(damagee.getLocation()).thenReturn(location);
        e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertTrue(e.isCancelled());
        verify(damagee).setFireTicks(0);

        damagee = mock(EnderCrystal.class);
        when(damagee.getLocation()).thenReturn(location);
        e = TestEvents.damageByEntity(damager, damagee, cause, 10);
        bbl.onEntityDamage(e);
        assertTrue(e.isCancelled());
        verify(notifier, times(3)).notify(any(), eq("protection.protected"));
        verify(damagee).setFireTicks(0);
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onPlayerInteract(PlayerInteractEvent)}
     */
    @Test
    void testRightClickCaveVinesWithBerries() {
        when(mockBlock.getType()).thenReturn(Material.CAVE_VINES);
        when(mockBlock.getLocation()).thenReturn(location);
        CaveVinesPlant mockCaveVinesPlant = mock(CaveVinesPlant.class);
        when(mockBlock.getBlockData()).thenReturn(mockCaveVinesPlant);
        when(mockCaveVinesPlant.isBerries()).thenReturn(true);

        PlayerInteractEvent e = new PlayerInteractEvent(mockPlayer, Action.RIGHT_CLICK_BLOCK, mockItem, mockBlock,
                BlockFace.UP);
        bbl.onPlayerInteract(e);

        assertSame(Result.ALLOW, e.useInteractedBlock());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onPlayerInteract(PlayerInteractEvent)}
     */
    @Test
    void testRightClickSweetBerryBush() {
        when(mockBlock.getType()).thenReturn(Material.SWEET_BERRY_BUSH);
        when(mockBlock.getLocation()).thenReturn(location);
        PlayerInteractEvent e = new PlayerInteractEvent(mockPlayer, Action.RIGHT_CLICK_BLOCK, mockItem, mockBlock,
                BlockFace.UP);
        bbl.onPlayerInteract(e);

        assertSame(Result.ALLOW, e.useInteractedBlock());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onPlayerInteract(PlayerInteractEvent)}
     */
    @Test
    void testRightClickRootedDirt() {
        when(mockBlock.getType()).thenReturn(Material.ROOTED_DIRT);
        when(mockBlock.getLocation()).thenReturn(location);
        PlayerInteractEvent e = new PlayerInteractEvent(mockPlayer, Action.RIGHT_CLICK_BLOCK, mockItem, mockBlock,
                BlockFace.UP);
        bbl.onPlayerInteract(e);

        assertSame(Result.ALLOW, e.useInteractedBlock());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onPlayerInteract(PlayerInteractEvent)}
     */
    @Test
    void testLeftClickCake() {
        when(mockBlock.getType()).thenReturn(Material.CAKE);
        when(mockBlock.getLocation()).thenReturn(location);
        PlayerInteractEvent e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_BLOCK, mockItem, mockBlock,
                BlockFace.UP);
        bbl.onPlayerInteract(e);
        assertSame(Result.ALLOW, e.useInteractedBlock());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onPlayerInteract(PlayerInteractEvent)}
     */
    @Test
    void testLeftClickSpawner() {
        when(mockBlock.getType()).thenReturn(Material.SPAWNER);
        when(mockBlock.getLocation()).thenReturn(location);
        PlayerInteractEvent e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_BLOCK, mockItem, mockBlock,
                BlockFace.UP);
        bbl.onPlayerInteract(e);

        assertSame(Result.ALLOW, e.useInteractedBlock());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onPlayerInteract(PlayerInteractEvent)}
     */
    @Test
    void testLeftClickDragonEgg() {
        when(mockBlock.getType()).thenReturn(Material.DRAGON_EGG);
        when(mockBlock.getLocation()).thenReturn(location);
        PlayerInteractEvent e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_BLOCK, mockItem, mockBlock,
                BlockFace.UP);
        bbl.onPlayerInteract(e);

        assertSame(Result.ALLOW, e.useInteractedBlock());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onPlayerInteract(PlayerInteractEvent)}
     */
    @Test
    void testLeftClickHopper() {
        when(mockBlock.getType()).thenReturn(Material.HOPPER);
        when(mockBlock.getLocation()).thenReturn(location);
        PlayerInteractEvent e = new PlayerInteractEvent(mockPlayer, Action.LEFT_CLICK_BLOCK, mockItem, mockBlock,
                BlockFace.UP);
        bbl.onPlayerInteract(e);

        assertSame(Result.ALLOW, e.useInteractedBlock());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.listeners.flags.protection.BreakBlocksListener#onPlayerInteract(PlayerInteractEvent)}
     */
    @Test
    void testNoClick() {
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getClickedBlock()).thenReturn(null);
        bbl.onPlayerInteract(e);
        verify(e).getClickedBlock();
    }
}
