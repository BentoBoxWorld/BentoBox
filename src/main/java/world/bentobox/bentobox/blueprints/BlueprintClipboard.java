package world.bentobox.bentobox.blueprints;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Banner;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.block.Sign;
import org.bukkit.block.TrialSpawner;
import org.bukkit.block.data.Attachable;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.eclipse.jdt.annotation.NonNull;
import org.eclipse.jdt.annotation.Nullable;

import world.bentobox.bentobox.BentoBox;
import world.bentobox.bentobox.api.localization.TextVariables;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.blueprints.dataobjects.BlueprintBlock;
import world.bentobox.bentobox.blueprints.dataobjects.BlueprintCreatureSpawner;
import world.bentobox.bentobox.blueprints.dataobjects.BlueprintEntity;
import world.bentobox.bentobox.blueprints.dataobjects.BlueprintTrialSpawner;
import world.bentobox.bentobox.hooks.FancyNpcsHook;
import world.bentobox.bentobox.hooks.ItemsAdderHook;
import world.bentobox.bentobox.hooks.MythicMobsHook;
import world.bentobox.bentobox.hooks.ZNPCsPlusHook;

/**
 * The clipboard provides the holding spot for an active blueprint that is being
 * manipulated by a user. It supports copying from the world and setting of coordinates
 * such as the bounding box around the cuboid copy area.
 * Pasting is done by the {@link BlueprintPaster} class.
 * @author tastybento
 * @since 1.5.0
 */
public class BlueprintClipboard {

    /**
     * Used to filter out hidden DisplayEntity armor stands when copying
     */
    private @Nullable Blueprint blueprint;
    private @Nullable Location pos1;
    private @Nullable Location pos2;
    private @Nullable Vector origin;
    private BukkitTask copyTask;
    private int count;
    /**
     * True from the start of a copy until it finishes, so that a second copy cannot start meanwhile
     */
    private volatile boolean copying;
    private int index;
    private int lastPercentage;
    private final Map<Vector, List<BlueprintEntity>> bpEntities = new LinkedHashMap<>();
    private final Map<Vector, BlueprintBlock> bpAttachable = new LinkedHashMap<>();
    private final Map<Vector, BlueprintBlock> bpBlocks = new LinkedHashMap<>();
    private final BentoBox plugin = BentoBox.getInstance();
    private final Optional<MythicMobsHook> mmh;
    private final Optional<FancyNpcsHook> npc;
    private final Optional<ZNPCsPlusHook> znpc;
    private final Optional<?> itemsAdder;


    /**
     * Create a clipboard for blueprint
     * @param blueprint - the blueprint to load into the clipboard
     */
    public BlueprintClipboard(@NonNull Blueprint blueprint) {
        this();
        this.blueprint = blueprint;
    }

    public BlueprintClipboard() {
        // Fancy NPCs Hook
        npc = plugin.getHooks().getHook("FancyNpcs").filter(FancyNpcsHook.class::isInstance)
                .map(FancyNpcsHook.class::cast);
        // MythicMobs Hook
        mmh = plugin.getHooks().getHook("MythicMobs").filter(MythicMobsHook.class::isInstance)
                .map(MythicMobsHook.class::cast);
        // ZNPCs Plus Hook
        znpc = plugin.getHooks().getHook("ZNPCsPlus").filter(ZNPCsPlusHook.class::isInstance)
                .map(ZNPCsPlusHook.class::cast);
        // ItemsAdder hook, looked up once rather than for every copied block
        itemsAdder = plugin.getHooks().getHook("ItemsAdder");
    }

    /**
     * Copy the blocks between pos1 and pos2 into the clipboard for a user.
     * This will erase any previously registered data from the clipboard.
     * Copying is done async.
     * @param user - user
     * @return true if successful, false if pos1 or pos2 are undefined.
     */
    public boolean copy(User user, boolean copyAir, boolean copyBiome, boolean noWater) {
        if (copying) {
            user.sendMessage("commands.admin.blueprint.mid-copy");
            return false;
        }
        if (pos1 == null || pos2 == null) {
            user.sendMessage("commands.admin.blueprint.need-pos1-pos2");
            return false;
        }
        if (origin == null) {
            setOrigin(user.getLocation().toVector());
        }
        user.sendMessage("commands.admin.blueprint.copying");

        // World
        World world = pos1.getWorld();
        if (world == null) {
            return false;
        }
        // Clear the clipboard
        blueprint = new Blueprint();
        bpEntities.clear();
        bpAttachable.clear();
        bpBlocks.clear();

        count = 0;
        index = 0;
        lastPercentage = 0;
        BoundingBox toCopy = BoundingBox.of(pos1, pos2);
        // Count the blocks copied along each side, including both corners (see getVectors)
        blueprint.setxSize(blockCount(toCopy.getMinX(), toCopy.getMaxX()));
        blueprint.setySize(blockCount(toCopy.getMinY(), toCopy.getMaxY()));
        blueprint.setzSize(blockCount(toCopy.getMinZ(), toCopy.getMaxZ()));

        int speed = plugin.getSettings().getPasteSpeed();
        List<Vector> vectorsToCopy = getVectors(toCopy);
        // Entities are found in the box that holds every copied block
        BoundingBox entityBox = new BoundingBox(Math.floor(toCopy.getMinX()), Math.floor(toCopy.getMinY()),
                Math.floor(toCopy.getMinZ()), Math.floor(toCopy.getMaxX()) + 1, Math.floor(toCopy.getMaxY()) + 1,
                Math.floor(toCopy.getMaxZ()) + 1);
        copying = true;
        Bukkit.getScheduler().runTaskAsynchronously(plugin,
                () -> copyAsync(world, user, vectorsToCopy, entityBox, speed, copyAir, copyBiome, noWater));
        return true;
    }

    private void copyAsync(World world, User user, List<Vector> vectorsToCopy, BoundingBox entityBox, int speed,
            boolean copyAir, boolean copyBiome, boolean noWater) {
        try {
            // FancyNpcs
            // Add all the citizens for the area in one go. This is pretty fast.
            npc.ifPresent(fancyNpcsHook -> bpEntities.putAll(fancyNpcsHook.getNpcsInArea(world, vectorsToCopy, origin)));
            // ZNPCsPlus NPCs
            znpc.ifPresent(znpCsPlusHook -> bpEntities.putAll(znpCsPlusHook.getNpcsInArea(world, vectorsToCopy, origin)));
        } catch (RuntimeException e) {
            // The copy will not run, so do not leave it marked as in progress
            copying = false;
            throw e;
        }

        // Entities in the copy area by block position, found once on the main thread at the start of the copy
        Map<Vector, List<Entity>> entitiesByBlock = new HashMap<>();
        // Repeating copy task
        copyTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (index == 0) {
                entitiesByBlock.putAll(getEntitiesByBlock(world, entityBox));
            }
            // Copy batches of blocks until this tick's time budget is used up. A budget of 0 copies one batch per tick.
            final long budget = TimeUnit.MILLISECONDS.toNanos(Math.max(0, plugin.getSettings().getPasteTimeBudget()));
            final long start = System.nanoTime();
            do {
                int end = Math.min(index + speed, vectorsToCopy.size());
                for (; index < end; index++) {
                    Vector v = vectorsToCopy.get(index);
                    if (copyBlock(v.toLocation(world), copyAir, copyBiome, entitiesByBlock.getOrDefault(v, List.of()), noWater)) {
                        count++;
                    }
                }
            } while (index < vectorsToCopy.size() && System.nanoTime() - start < budget);

            reportProgress(user, vectorsToCopy.size());
            if (index >= vectorsToCopy.size()) {
                copyTask.cancel();
                assert blueprint != null;
                blueprint.setAttached(bpAttachable);
                blueprint.setBlocks(bpBlocks);
                blueprint.setEntities(bpEntities);
                // Store the most common plain block (usually air) once instead of at every position
                BlueprintFill.compact(blueprint);
                user.sendMessage("general.success");
                user.sendMessage("commands.admin.blueprint.copied-blocks", TextVariables.NUMBER, String.valueOf(count));
                copying = false;
            }
        }, 0L, 1L);
    }

    /**
     * Finds the entities to copy in the box, indexed by the block they are in. Players and hidden display
     * entities are not copied.
     */
    private Map<Vector, List<Entity>> getEntitiesByBlock(World world, BoundingBox box) {
        NamespacedKey key = new NamespacedKey(BentoBox.getInstance(), "associatedDisplayEntity");
        return world.getNearbyEntities(box).stream()
                .filter(Objects::nonNull)
                .filter(e -> !(e instanceof Player))
                .filter(e -> !e.getPersistentDataContainer().has(key, PersistentDataType.STRING)) // Do not copy hidden display entities
                .collect(Collectors.groupingBy(e -> new Vector(e.getLocation().getBlockX(),
                        e.getLocation().getBlockY(), e.getLocation().getBlockZ())));
    }

    /**
     * Shows the user how far the copy has got, in the action bar, each time the percentage changes
     */
    private void reportProgress(User user, int total) {
        int percent = total == 0 ? 100 : (int) (index * 100L / total);
        if (percent > lastPercentage && percent > 0) {
            user.sendActionBar("commands.admin.blueprint.copied-percent", TextVariables.NUMBER, String.valueOf(percent));
            lastPercentage = percent;
        }
    }

    /**
     * Get all the x,y,z coords that must be copied
     * @param b - bounding box
     * @return - list of vectors
     */
    protected List<Vector> getVectors(BoundingBox b) {
        List<Vector> r = new ArrayList<>();
        for (int y = (int) Math.floor(b.getMinY()); y <= b.getMaxY(); y++) {
            for (int x = (int) Math.floor(b.getMinX()); x <= b.getMaxX(); x++) {
                for (int z = (int) Math.floor(b.getMinZ()); z <= b.getMaxZ(); z++) {
                    r.add(new Vector(x,y,z));
                }
            }
        }
        return r;
    }

    /**
     * @return the number of blocks between two coordinates, including both ends, as copied by {@link #getVectors}
     */
    private static int blockCount(double min, double max) {
        return (int) (Math.floor(max) - Math.floor(min)) + 1;
    }

    private boolean copyBlock(Location l, boolean copyAir, boolean copyBiome, List<Entity> ents, boolean noWater) {
        Block block = l.getBlock();
        if (!copyAir && block.getType().equals(Material.AIR) && ents.isEmpty()) {
            return false;
        }
        if (noWater && block.getType() == Material.WATER && ents.isEmpty()) {
            return false;
        }
        // Create position
        Vector origin2 = origin == null ? new Vector(0,0,0) : origin;
        int x = l.getBlockX() - origin2.getBlockX();
        int y = l.getBlockY() - origin2.getBlockY();
        int z = l.getBlockZ() - origin2.getBlockZ();
        Vector pos = new Vector(x, y, z);

        // Set entities
        List<BlueprintEntity> bpEnts = setEntities(ents);
        // Store
        if (!bpEnts.isEmpty()) {
            bpEntities.put(pos, bpEnts);
        }

        // Return if this is just air block
        if (!copyAir && block.getType().equals(Material.AIR) && !ents.isEmpty()) {
            return true;
        }
        if (noWater && block.getType().equals(Material.WATER) && !ents.isEmpty()) {
            return true;
        }
        BlueprintBlock b = bluePrintBlock(pos, block, copyBiome);
        if (b != null) {
            this.bpBlocks.put(pos, b);
        }
        return true;
    }

    private BlueprintBlock bluePrintBlock(Vector pos, Block block, boolean copyBiome) {
        BlockState blockState = block.getState();
        BlueprintBlock b = new BlueprintBlock(block.getBlockData().getAsString());

        if (copyBiome) {
            b.setBiome(block.getBiome());
        }
        if (blockState instanceof Sign sign) {
            for (Side side : Side.values()) {
                b.setSignLines(side, Arrays.asList(sign.getSide(side).getLines()));
                b.setGlowingText(side, sign.getSide(side).isGlowingText());
            }
        }
        if (blockState.getBlockData() instanceof Attachable) {
            bpBlocks.put(pos, new BlueprintBlock("minecraft:air"));
            setItemsAdder(b, block);
            bpAttachable.put(pos, b);
            return null;
        }

        updateBedrock(pos, block);
        serializeInventory(b, blockState);
        if (blockState instanceof CreatureSpawner spawner) {
            b.setCreatureSpawner(getSpawner(spawner));
        }
        if (blockState instanceof TrialSpawner spawner) {
            b.setTrialSpawner(new BlueprintTrialSpawner(spawner.isOminous(),
                    spawner.isOminous() ? spawner.getOminousConfiguration() : spawner.getNormalConfiguration()));
        }
        if (blockState instanceof Banner banner) {
            b.setBannerPatterns(banner.getPatterns());
        }
        setItemsAdder(b, block);

        return b;
    }

    private void updateBedrock(Vector pos, Block block) {
        if (block.getType().equals(Material.BEDROCK)
                && (blueprint.getBedrock() == null || pos.getBlockY() > blueprint.getBedrock().getBlockY())) {
            blueprint.setBedrock(pos);
        }
    }

    private void serializeInventory(BlueprintBlock b, BlockState blockState) {
        if (blockState instanceof InventoryHolder ih) {
            b.setInventory(new HashMap<>());
            for (int i = 0; i < ih.getInventory().getSize(); i++) {
                ItemStack item = ih.getInventory().getItem(i);
                if (item != null) {
                    b.getInventory().put(i, item);
                }
            }
        }
    }

    private void setItemsAdder(BlueprintBlock b, Block block) {
        itemsAdder.ifPresent(hook -> {
            String iab = ItemsAdderHook.getInCustomRegion(block.getLocation());
            if (iab != null) {
                b.setItemsAdderBlock(iab);
            }
        });
    }

    private BlueprintCreatureSpawner getSpawner(CreatureSpawner spawner) {
        BlueprintCreatureSpawner cs = new BlueprintCreatureSpawner();
        cs.setSpawnedType(spawner.getSpawnedType());
        cs.setDelay(spawner.getDelay());
        cs.setMaxNearbyEntities(spawner.getMaxNearbyEntities());
        cs.setMaxSpawnDelay(spawner.getMaxSpawnDelay());
        cs.setMinSpawnDelay(spawner.getMinSpawnDelay());
        cs.setRequiredPlayerRange(spawner.getRequiredPlayerRange());
        cs.setSpawnRange(spawner.getSpawnRange());
        return cs;
    }

    /**
     * Deals with any entities that are in this block. Technically, this could be more than one, but is usually one.
     * @param ents collection of entities
     * @return Serialized list of entities
     */
    private List<BlueprintEntity> setEntities(List<Entity> ents) {
        List<BlueprintEntity> bpEnts = new ArrayList<>();
        for (Entity entity : ents) {
            BlueprintEntity bpe = new BlueprintEntity(entity);
            // Mythic mob check
            mmh.filter(mm -> mm.isMythicMob(entity)).map(mm -> mm.getMythicMob(entity))
                    .ifPresent(bpe::setMythicMobsRecord);
            bpEnts.add(bpe);
        }
        return bpEnts;
    }

    /**
     * @return the origin
     */
    @Nullable
    public Vector getOrigin() {
        return origin;
    }
    /**
     * @return the pos1
     */
    @Nullable
    public Location getPos1() {
        return pos1;
    }
    /**
     * @return the pos2
     */
    @Nullable
    public Location getPos2() {
        return pos2;
    }

    public boolean isFull() {
        return blueprint != null;
    }

    /**
     * @param origin the origin to set
     */
    public void setOrigin(@Nullable Vector origin) {
        this.origin = origin;
    }

    /**
     * @param pos1 the pos1 to set
     */
    public void setPos1(@Nullable Location pos1) {
        origin = null;
        if (pos1 != null) {
            final int minHeight = pos1.getWorld() == null ? 0 : pos1.getWorld().getMinHeight();
            final int maxHeight = pos1.getWorld() == null ? 255 : pos1.getWorld().getMaxHeight();

            if (pos1.getBlockY() < minHeight)
            {
                pos1.setY(minHeight);
            }

            if (pos1.getBlockY() > maxHeight)
            {
                pos1.setY(maxHeight);
            }
        }
        this.pos1 = pos1;
    }

    /**
     * @param pos2 the pos2 to set
     */
    public void setPos2(@Nullable Location pos2) {
        origin = null;
        if (pos2 != null) {
            final int minHeight = pos2.getWorld() == null ? 0 : pos2.getWorld().getMinHeight();
            final int maxHeight = pos2.getWorld() == null ? 255 : pos2.getWorld().getMaxHeight();

            if (pos2.getBlockY() < minHeight)
            {
                pos2.setY(minHeight);
            }

            if (pos2.getBlockY() > maxHeight)
            {
                pos2.setY(maxHeight);
            }
        }
        this.pos2 = pos2;
    }

    /**
     * @return the blueprint
     */
    public @Nullable Blueprint getBlueprint() {
        return blueprint;
    }

    /**
     * @param blueprint the blueprint to set
     */
    public BlueprintClipboard setBlueprint(Blueprint blueprint) {
        this.blueprint = blueprint;
        return this;
    }
}
