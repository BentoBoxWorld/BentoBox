package world.bentobox.bentobox.api.flags;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.eclipse.jdt.annotation.NonNull;
import org.eclipse.jdt.annotation.Nullable;

import world.bentobox.bentobox.BentoBox;
import world.bentobox.bentobox.api.addons.Addon;
import world.bentobox.bentobox.api.addons.GameModeAddon;
import world.bentobox.bentobox.api.configuration.WorldSettings;
import world.bentobox.bentobox.api.flags.clicklisteners.CycleClick;
import world.bentobox.bentobox.api.flags.clicklisteners.IslandToggleClick;
import world.bentobox.bentobox.api.flags.clicklisteners.WorldToggleClick;
import world.bentobox.bentobox.api.localization.TextVariables;
import world.bentobox.bentobox.api.panels.PanelItem;
import world.bentobox.bentobox.api.panels.builders.PanelItemBuilder;
import world.bentobox.bentobox.api.panels.reader.ItemTemplateRecord;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.bentobox.managers.IslandWorldManager;
import world.bentobox.bentobox.managers.RanksManager;
import world.bentobox.bentobox.util.ItemParser;
import world.bentobox.bentobox.util.Util;


public class Flag implements Comparable<Flag> {

    /**
     * Defines the behavior and operation of the flag.
     */
    public enum Type {
        /**
         * Flag protecting an island.
         * It can be modified by the players (island owner).
         * It applies differently depending on the rank of the player who performs the action protected by the flag.
         */
        PROTECTION(Material.SHIELD),
        /**
         * Flag modifying parameters of the island.
         * It can be modified by the players (island owner).
         * This is usually an on/off setting.
         */
        SETTING(Material.COMPARATOR),
        /**
         * Flag applying to the world.
         * It can only be modified by administrators (permission or operator).
         * This is usually an on/off setting.
         */
        WORLD_SETTING(Material.GRASS_BLOCK);

        @NonNull
        private final Material icon;

        Type(@NonNull Material icon) {
            this.icon = icon;
        }

        @NonNull
        public Material getIcon() {
            return icon;
        }
    }

    /**
     * Defines the flag mode
     * @author tastybento
     * @since 1.6.0
     */
    public enum Mode {
        /**
         * Flag should be shown in the basic settings
         */
        BASIC,
        /**
         * Flag should be shown in the advanced settings
         */
        ADVANCED,
        /**
         * Flag should be shown in the expert settings
         */
        EXPERT,
        /**
         * Flag should be shown in the top row if applicable
         */
        TOP_ROW;

        /**
         * Get the next ranking mode above this one. If at the top, it cycles back to the bottom mode
         * @return next ranking mode
         */
        public Mode getNext() {
            return switch (this) {
            case ADVANCED -> EXPERT;
            case BASIC -> ADVANCED;
            default -> BASIC;
            };
        }

        /**
         * Get a list of ranks that are ranked greater than this rank
         * @param rank - rank to compare
         * @return true if ranked greater
         */
        public boolean isGreaterThan(Mode rank) {
            return switch (this) {
            case EXPERT -> rank.equals(BASIC) || rank.equals(ADVANCED);
            case ADVANCED -> rank.equals(BASIC);
            default -> false;
            };
        }
    }

    /**
     * Options for hiding of sub flags
     * @since 2.4.3
     */
    public enum HideWhen {
        /**
         * Never hide sub-flags
         */
        NEVER,
        /**
         * Hide subflags if the setting of the parent flag is true
         */
        SETTING_TRUE,
        /**
         * Hide subflags if the setting of the parent flag is false
         */
        SETTING_FALSE
    }

    private static final String PROTECTION_FLAGS = "protection.flags.";
    private static final String FLAG_ITEM = "protection.panel.flag-item.";

    private final String id;
    private final Material icon;
    private final Listener listener;
    private final Type type;
    private boolean setting;
    private final int defaultRank;
    private final int minimumRank;
    private final PanelItem.ClickHandler clickHandler;
    private final boolean subPanel;
    private Set<GameModeAddon> gameModes = new HashSet<>();
    private final Addon addon;
    private final int cooldown;
    private final Mode mode;
    private final Set<Flag> subflags;
    private final HideWhen hideWhen;
    private final boolean hiddenByDefault;
    private boolean isSubFlag;
    private Flag parentFlag;

    private Flag(Builder builder) {
        this.id = builder.id;
        this.icon = builder.icon;
        this.listener = builder.listener;
        this.type = builder.type;
        this.setting = builder.defaultSetting;
        this.defaultRank = builder.defaultRank;
        this.minimumRank = builder.minimumRank;
        this.clickHandler = builder.clickHandler;
        this.subPanel = builder.usePanel;
        if (builder.gameModeAddon != null) {
            this.gameModes.add(builder.gameModeAddon);
        }
        this.cooldown = builder.cooldown;
        this.addon = builder.addon;
        this.mode = builder.mode;
        this.subflags = builder.subflags;
        this.hideWhen = builder.hideWhen;
        this.hiddenByDefault = builder.hiddenByDefault;
        this.isSubFlag = false;
        this.parentFlag = null;
    }

    public String getID() {
        return id;
    }

    public Material getIcon() {
        return icon;
    }

    public Optional<Listener> getListener() {
        return Optional.ofNullable(listener);
    }

    /**
     * @return the cooldown
     */
    public int getCooldown() {
        return cooldown;
    }

    /**
     * Check if a setting is set in this world
     * @param world - world
     * @return world setting or default flag setting if a specific world setting is not set.
     * If world is not a game world, then the result will always be false!
     */
    public boolean isSetForWorld(World world) {
        if (!BentoBox.getInstance().getIWM().inWorld(world)) {
            return false;
        }
        WorldSettings ws = BentoBox.getInstance().getIWM().getWorldSettings(world);
        if (type.equals(Type.WORLD_SETTING) || type.equals(Type.PROTECTION)) {
            Map<String, Boolean> worldFlags = ws.getWorldFlags();
            Boolean worldSetting = worldFlags.get(getID());
            if (worldSetting != null) {
                return worldSetting;
            }
            // Store the default before saving, so that the saved config file includes it
            worldFlags.put(getID(), setting);
            BentoBox.getInstance().getIWM().getAddon(world).ifPresent(GameModeAddon::saveWorldSettings);
        }
        return setting;
    }

    /**
     * Set a world setting
     * @param world - world
     * @param setting - true or false
     */
    public void setSetting(World world, boolean setting) {
        if (getType().equals(Type.WORLD_SETTING) || type.equals(Type.PROTECTION)) {
            BentoBox.getInstance()
            .getIWM()
            .getWorldSettings(world)
            .getWorldFlags()
            .put(getID(), setting);

            // Subflag support
            if (hasSubflags()) {
                subflags.stream()
                .filter(subflag -> subflag.getType().equals(Type.WORLD_SETTING) || subflag.getType().equals(Type.PROTECTION))
                .forEach(subflag -> BentoBox.getInstance()
                        .getIWM()
                        .getWorldSettings(world)
                        .getWorldFlags()
                        .put(subflag.getID(), setting));
            }

            // Save config file
            BentoBox.getInstance().getIWM().getAddon(world).ifPresent(GameModeAddon::saveWorldSettings);
        }
    }

    /**
     * Set the original status of this flag for locations outside of island spaces.
     * May be overridden by the setting for this world.
     * Does not affect subflags.
     * @param defaultSetting - true means it is allowed. false means it is not allowed
     */
    public void setDefaultSetting(boolean defaultSetting) {
        this.setting = defaultSetting;
    }

    /**
     * Set the status of this flag for locations outside of island spaces for a specific world.
     * World must exist and be registered before this method can be called.
     * Does not affect subflags.
     * @param defaultSetting - true means it is allowed. false means it is not allowed
     */
    public void setDefaultSetting(World world, boolean defaultSetting) {
        if (!BentoBox.getInstance().getIWM().inWorld(world)) {
            BentoBox.getInstance().logError("Attempt to set default world setting for unregistered world. Register flags in onEnable.");
            return;
        }
        BentoBox.getInstance().getIWM().getWorldSettings(world).getWorldFlags().put(getID(), defaultSetting);
        // Save config file
        BentoBox.getInstance().getIWM().getAddon(world).ifPresent(GameModeAddon::saveWorldSettings);
    }

    /**
     * @return the type
     */
    public Type getType() {
        return type;
    }

    /**
     * @return the defaultRank
     */
    public int getDefaultRank() {
        return defaultRank;
    }

    /**
     * @return the minimum rank that may be selected for this flag in the settings
     * cycle click. Defaults to {@link RanksManager#VISITOR_RANK}.
     * @since 3.13.0
     */
    public int getMinimumRank() {
        return minimumRank;
    }

    /**
     * @return the click handler associated with this flag's panel item
     * @since 3.13.0
     */
    public PanelItem.ClickHandler getClickHandler() {
        return clickHandler;
    }

    /**
     * @return whether the flag uses a subpanel or not
     */
    public boolean hasSubPanel() {
        return subPanel;
    }

    /**
     * Get the addon that made this flag
     * @return the addon
     * @since 1.5.0
     */
    public Addon getAddon() {
        return addon;
    }

    /**
     * Get when sub-flags should be hidden
     * @return hideWhen
     */
    public HideWhen getHideWhen() {
        return hideWhen;
    }

    /**
     * A flag that is hidden by default is not shown to players in a world until
     * an admin chooses to show it there.
     * @return true if this flag starts out hidden from players
     * @since 3.24.0
     */
    public boolean isHiddenByDefault() {
        return hiddenByDefault;
    }

    /**
     * Whether this flag is hidden from players in a world. A flag is hidden if an
     * admin has hidden it, or if it is {@link #isHiddenByDefault() hidden by default}
     * and no admin has chosen to show it. Ops always see hidden flags.
     * @param world the world
     * @return true if players should not see this flag in the world
     * @since 3.24.0
     */
    public boolean isHidden(@NonNull World world) {
        IslandWorldManager iwm = BentoBox.getInstance().getIWM();
        return iwm.getHiddenFlags(world).contains(id)
                || (hiddenByDefault && !iwm.getShownFlags(world).contains(id));
    }

    /**
     * Hides this flag from players in a world, or shows it again, and saves the choice.
     * Does nothing if the world is not a game mode world.
     * @param world the world
     * @param hidden true to hide the flag, false to show it
     * @since 3.24.0
     */
    public void setHidden(@NonNull World world, boolean hidden) {
        IslandWorldManager iwm = BentoBox.getInstance().getIWM();
        // Mutate the game mode's live list - IWM#getHiddenFlags returns an immutable
        // empty list when the world is not a game world (java:S6322)
        iwm.getAddon(world).ifPresent(gameModeAddon -> {
            List<String> hiddenFlags = gameModeAddon.getWorldSettings().getHiddenFlags();
            hiddenFlags.remove(id);
            if (hidden) {
                hiddenFlags.add(id);
            }
            gameModeAddon.saveWorldSettings();
            if (hiddenByDefault) {
                // Remember that an admin chose to show a flag that would otherwise stay hidden
                List<String> shownFlags = iwm.getShownFlags(world);
                shownFlags.remove(id);
                if (!hidden) {
                    shownFlags.add(id);
                }
                iwm.saveCoreWorldSettings(world);
            }
        });
    }

    /**
     * @return the isSubFlag
     */
    public boolean isSubFlag() {
        return isSubFlag;
    }

    /**
     * @return the parentFlag
     */
    public Flag getParentFlag() {
        return parentFlag;
    }

    /* (non-Javadoc)
     * @see java.lang.Object#hashCode()
     */
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((id == null) ? 0 : id.hashCode());
        result = prime * result + ((type == null) ? 0 : type.hashCode());
        return result;
    }

    /* (non-Javadoc)
     * @see java.lang.Object#equals(java.lang.Object)
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (!(obj instanceof Flag other)) {
            return false;
        }
        if (id == null) {
            if (other.id != null) {
                return false;
            }
        } else if (!id.equals(other.id)) {
            return false;
        }

        return type == other.type;
    }

    /**
     * @return a locale reference for the name of this protection flag
     */
    public String getNameReference() {
        return PROTECTION_FLAGS + this.id + ".name";
    }

    /**
     * @return a locale reference for the icon of this protection flag
     */
    public String getIconReference() {
        return PROTECTION_FLAGS + this.id + ".icon";
    }

    /**
     * @return a locale reference for the description of this protection flag
     */
    public String getDescriptionReference() {
        return PROTECTION_FLAGS + this.id + ".description";
    }

    /**
     * @return a locale reference for the hint of this protection flag
     */
    public String getHintReference() {
        return PROTECTION_FLAGS + this.id + ".hint";
    }

    /**
     * A set of game mode addons that use this flag. If empty, flag applies to all.
     * @return the gameModeAddon
     */
    public Set<GameModeAddon> getGameModes() {
        return gameModes;
    }

    /**
     * @param gameModeAddon the gameModeAddon to set
     */
    public void setGameModes(Set<GameModeAddon> gameModeAddon) {
        this.gameModes = gameModeAddon;
    }

    /**
     * Add a gameModeAddon to this flag
     * @param gameModeAddon - game mode addon
     */
    public void addGameModeAddon(GameModeAddon gameModeAddon) {
        this.gameModes.add(gameModeAddon);
    }

    /**
     * Remove a gameModeAddon to this flag
     * @param gameModeAddon - game mode addon
     * @return <tt>true</tt> if this set contained the specified element
     */
    public boolean removeGameModeAddon(GameModeAddon gameModeAddon) {
        return this.gameModes.remove(gameModeAddon);
    }

    /**
     * Converts a flag to a panel item. The content of the flag will change depending on whom the user is and where they are.
     * @param plugin - plugin
     * @param user - user that will see this flag
     * @param world - the world this flag is being shown for. If island is present, then world is the same as the island.
     * @param island - target island, if any
     * @param invisible - true if this flag is not visible to players
     * @return - PanelItem for this flag or null if item is invisible to user
     */
    @Nullable
    public PanelItem toPanelItem(BentoBox plugin, User user, World world, @Nullable Island island, boolean invisible) {
        return toPanelItem(plugin, user, world, island, invisible, null);
    }

    /**
     * Converts a flag to a panel item, taking the icon, name layout, lore layout and tooltips from
     * a panel template button wherever the template provides them.
     * <p>
     * The template's {@code icon} overrides the flag's icon. Its {@code title} is used as the name
     * layout in place of {@code protection.panel.flag-item.name-layout}, and its
     * {@code description} as the lore layout in place of the type-specific layout key. The
     * tooltips of its {@code actions} are inserted where the lore layout has a {@code [tooltips]}
     * placeholder, or appended after the lore when it has none. The rank list of a protection
     * flag is likewise inserted at {@code [ranks]} when the layout has that placeholder and
     * appended otherwise, so layouts written before these placeholders existed render as before.
     * @param plugin - plugin
     * @param user - user that will see this flag
     * @param world - the world this flag is being shown for. If island is present, then world is the same as the island.
     * @param island - target island, if any
     * @param invisible - true if this flag is not visible to players
     * @param template - the template button describing this flag, or null for the defaults
     * @return - PanelItem for this flag or null if item is invisible to user
     * @since 3.23.1
     */
    @Nullable
    public PanelItem toPanelItem(BentoBox plugin, User user, World world, @Nullable Island island, boolean invisible,
            @Nullable ItemTemplateRecord template) {
        // Invisibility
        if (!user.isOp() && invisible) {
            return null;
        }
        PanelItemBuilder pib = baseItem(user, invisible, template);
        String layout = template == null ? null : template.description();
        String tooltips = tooltips(user, template);
        if (hasSubPanel()) {
            addLore(user, pib, layoutOrDefault(layout, "menu-layout"), "", "", tooltips, null);
            return pib.build();
        }

        switch (getType()) {
        case PROTECTION -> createProtectionFlag(user, world, island, pib, layout, tooltips);
        case SETTING -> createSettingFlag(user, island, pib, layout, tooltips);
        case WORLD_SETTING -> createWorldSettingFlag(user, world, pib, layout, tooltips);
        }
        return pib.build();
    }

    /**
     * Converts a flag to a panel item that shows it as a protection flag set to the given rank,
     * rather than to any island's rank: for example the default rank that new islands receive.
     * The item keeps the flag's own click handler; callers that change what a click does must
     * replace it. Icon, name layout, lore layout and tooltips come from the template as in
     * {@link #toPanelItem(BentoBox, User, World, Island, boolean, ItemTemplateRecord)}.
     * @param user - user that will see this flag
     * @param rank - the rank to show the flag at
     * @param template - the template button describing this flag, or null for the defaults
     * @return - PanelItem for this flag
     * @since 3.23.1
     */
    @NonNull
    public PanelItem toPanelItemForRank(User user, int rank, @Nullable ItemTemplateRecord template) {
        PanelItemBuilder pib = baseItem(user, false, template);
        String layout = template == null ? null : template.description();
        addLore(user, pib, layoutOrDefault(layout, "description-layout"), "", getRankLines(user, rank),
                tooltips(user, template), null);
        return pib.build();
    }

    /**
     * @return a builder with the flag's icon, name and click handler, taking the icon and name
     * layout from the template where it provides them
     */
    private PanelItemBuilder baseItem(User user, boolean invisible, @Nullable ItemTemplateRecord template) {
        ItemStack iconStack = template != null && template.icon() != null ? template.icon().clone()
                : ItemParser.parse(user.getTranslationOrNothing(this.getIconReference()), new ItemStack(icon));
        String nameLayout = template != null && template.title() != null ? template.title()
                : FLAG_ITEM + "name-layout";
        return new PanelItemBuilder()
                .icon(iconStack)
                .name(user.getTranslation(nameLayout, TextVariables.NAME, user.getTranslation(getNameReference())))
                .clickHandler(clickHandler)
                .invisible(invisible);
    }

    /**
     * @return the translated tooltips of the template's actions, one per line, or empty
     */
    private static String tooltips(User user, @Nullable ItemTemplateRecord template) {
        return template == null ? "" : template.actions().stream()
                .map(ItemTemplateRecord.ActionRecords::tooltip)
                .filter(Objects::nonNull)
                .map(user::getTranslation)
                .filter(t -> !t.isBlank())
                .collect(Collectors.joining("\n"));
    }

    /**
     * @param layout - lore layout from a template, or null
     * @param defaultKey - key under {@code protection.panel.flag-item.} to use when there is none
     * @return the layout reference to translate
     */
    private static String layoutOrDefault(@Nullable String layout, String defaultKey) {
        return layout != null ? layout : FLAG_ITEM + defaultKey;
    }

    /**
     * Adds the lore of a flag item: the layout with the description, setting, ranks and tooltips
     * substituted. Ranks and tooltips that the layout has no placeholder for are appended after
     * it, ranks first, then an empty line and the tooltips.
     * @param user - viewer
     * @param pib - item builder to add the lore to
     * @param layoutKey - locale reference of the lore layout
     * @param setting - value for {@code [setting]}
     * @param ranks - rank lines for {@code [ranks]}, or empty
     * @param tooltips - tooltip lines for {@code [tooltips]}, or empty
     * @param afterLayout - an extra line that follows the layout, or null
     */
    private void addLore(User user, PanelItemBuilder pib, String layoutKey, String setting, String ranks,
            String tooltips, @Nullable String afterLayout) {
        // The untranslated layout tells us which placeholders it carries
        String raw = user.getTranslation(layoutKey);
        pib.description(user.getTranslation(layoutKey,
                TextVariables.DESCRIPTION, user.getTranslation(getDescriptionReference()),
                "[setting]", setting,
                "[ranks]", ranks,
                "[tooltips]", tooltips));
        if (afterLayout != null) {
            pib.description(afterLayout);
        }
        if (!ranks.isEmpty() && !raw.contains("[ranks]")) {
            pib.description(ranks);
        }
        if (!tooltips.isEmpty() && !raw.contains("[tooltips]")) {
            pib.description("");
            pib.description(tooltips);
        }
    }

    private void createWorldSettingFlag(User user, World world, PanelItemBuilder pib, @Nullable String layout,
            String tooltips) {
        String worldSetting = this.isSetForWorld(world)
                ? user.getTranslation(FLAG_ITEM + "setting-active")
                : user.getTranslation(FLAG_ITEM + "setting-disabled");
        addLore(user, pib, layoutOrDefault(layout, "setting-layout"), worldSetting, "", tooltips, null);
    }

    private void createSettingFlag(User user, @Nullable Island island, PanelItemBuilder pib, @Nullable String layout,
            String tooltips) {
        if (island != null) {
            String islandSetting = island.isAllowed(this) ? user.getTranslation(FLAG_ITEM + "setting-active")
                    : user.getTranslation(FLAG_ITEM + "setting-disabled");
            String cooldownLine = this.cooldown > 0 && island.isCooldown(this)
                    ? user.getTranslation(FLAG_ITEM + "setting-cooldown")
                    : null;
            addLore(user, pib, layoutOrDefault(layout, "setting-layout"), islandSetting, "", tooltips, cooldownLine);
        }
    }

    /**
     * Renders a protection flag. With no island - the player is in the wilderness,
     * or looking at a world they have no island in - there are no island ranks to
     * show, so the world's own on/off state for this flag is shown instead. That
     * matches how the flag is actually evaluated off-island: see
     * {@link FlagListener#checkIsland(org.bukkit.event.Event, org.bukkit.entity.Player, org.bukkit.Location, Flag, boolean)},
     * which falls back to {@link #isSetForWorld(World)} when there is no island
     * at the location.
     */
    private void createProtectionFlag(User user, World world, @Nullable Island island, PanelItemBuilder pib,
            @Nullable String layout, String tooltips) {
        if (island == null) {
            // Off-island the world setting decides, not any island's ranks
            createWorldSettingFlag(user, world, pib, layout, tooltips);
            return;
        }
        addLore(user, pib, layoutOrDefault(layout, "description-layout"), "", getRankLines(user, island.getFlag(this)),
                tooltips, null);
    }

    /**
     * Builds the rank list shown in a protection flag's lore: one line per rank, marking it as
     * allowed, blocked, or the minimum rank for the flag.
     * @param user - viewer
     * @param rank - the rank the flag is set to
     * @return the rank lines joined by newlines
     * @since 3.23.1
     */
    public String getRankLines(User user, int rank) {
        List<String> lines = new ArrayList<>();
        RanksManager.getInstance().getRanks().forEach((reference, score) -> {
            String rankName = user.getTranslation(reference);
            if (score > RanksManager.BANNED_RANK && score < rank) {
                lines.add(getRankLine(user, FLAG_ITEM + "blocked-rank", rankName));
            } else if (score <= RanksManager.OWNER_RANK && score > rank) {
                lines.add(getRankLine(user, FLAG_ITEM + "allowed-rank", rankName));
            } else if (score == rank) {
                lines.add(getRankLine(user, FLAG_ITEM + "minimal-rank", rankName));
            }
        });
        return String.join("\n", lines);
    }

    /**
     * Translates one rank line of a rank list, such as {@code protection.panel.flag-item.allowed-rank}.
     * Current locale entries carry a {@code [rank]} placeholder, e.g.
     * {@code <dark_aqua>- </dark_aqua><green>[rank]</green>}. Locale files written before
     * that placeholder existed end in a bare color code instead, e.g. {@code &3 - &a}, and the rank
     * name is appended. The name must be appended <em>before</em> the colors are converted: a color
     * code with no text after it is dropped by the conversion, so translating first and appending
     * after would show every rank in the prefix color, whether allowed or blocked.
     * @param user - viewer
     * @param key - locale reference of the rank line
     * @param rankName - translated rank name
     * @return the rank line, as a legacy color-coded string
     * @since 3.23.7
     */
    public static String getRankLine(User user, String key, String rankName) {
        String translation = user.getTranslation(key, TextVariables.RANK, rankName);
        if (translation.contains(rankName)) {
            return translation;
        }
        // No [rank] placeholder: an old-style locale entry
        String raw = user.getTranslationNoColor(key);
        if (raw == null) {
            return user.getTranslation(key) + rankName;
        }
        return Util.componentToLegacy(Util.parseMiniMessageOrLegacy(raw + rankName));
    }

    /**
     * @return the mode
     * @since 1.6.0
     */
    public Mode getMode() {
        return mode;
    }

    /**
     * @return whether the flag has subflags (and therefore is a parent flag)
     * @since 1.17.0
     */
    public boolean hasSubflags() {
        return !subflags.isEmpty();
    }

    /**
     * @return the subflags, an empty Set if none
     * @since 1.17.0
     */
    public Set<Flag> getSubflags() {
        return subflags;
    }

    /**
     * Set the name of this flag for a specified locale. This enables the flag's name to be assigned via API. It will not be stored anywhere
     * and must be rewritten using this call every time the flag is built.
     * @param locale locale (language) to which this name should be assigned. Assigning to {@code Locale.US} will make this the default
     * @param name the translated name for this flag
     * @return true if successful, false if the locale is unknown to this server.
     * See {@link world.bentobox.bentobox.managers.LocalesManager#getAvailableLocales(boolean sort)}
     * @since 1.22.1
     */
    public boolean setTranslatedName(Locale locale, String name) {
        return BentoBox.getInstance().getLocalesManager().setTranslation(locale, getNameReference(), name);
    }

    /**
     * Set the name of this flag for a specified locale. This enables the flag's name to be assigned via API. It will not be stored anywhere
     * and must be rewritten using this call every time the flag is built.
     * @param locale locale (language) to which this name should be assigned. Assigning to {@code Locale.US} will make this the default
     * @param description the translated description for this flag
     * @return true if successful, false if the locale is unknown to this server.
     * See {@link world.bentobox.bentobox.managers.LocalesManager#getAvailableLocales(boolean sort)}
     * @since 1.22.1
     */

    public boolean setTranslatedDescription(Locale locale, String description) {
        return BentoBox.getInstance().getLocalesManager().setTranslation(locale, getDescriptionReference(), description);
    }

    @Override
    public String toString() {
        return "Flag [id=" + id + "]";
    }

    @Override
    public int compareTo(Flag o) {
        return getID().compareTo(o.getID());
    }

    /**
     * Builder for making flags
     * @author tastybento, Poslovitch
     */
    public static class Builder {
        // Mandatory fields
        private final String id;
        private final Material icon;

        // Listener
        private Listener listener;

        // Type - is defaulted to PROTECTION
        private Type type = Type.PROTECTION;

        // Default settings
        private boolean defaultSetting = false;
        private int defaultRank = RanksManager.MEMBER_RANK;
        private int minimumRank = RanksManager.VISITOR_RANK;

        // ClickHandler - default depends on the type
        private PanelItem.ClickHandler clickHandler;

        // Whether there is a sub-panel or not
        private boolean usePanel = false;

        // GameModeAddon
        private GameModeAddon gameModeAddon;
        private Addon addon;

        // Cooldown
        private int cooldown;

        // Mode
        private Mode mode = Mode.EXPERT;

        // Subflags
        private final Set<Flag> subflags;

        // Hide when indicator
        private HideWhen hideWhen = HideWhen.NEVER;
        private boolean hiddenByDefault;

        /**
         * Builder for making flags
         * @param id - a unique id that MUST be the same as the enum of the flag
         * @param icon - a material that will be used as the icon in the GUI
         */
        public Builder(String id, Material icon) {
            this.id = id;
            this.icon = icon;
            this.subflags = new HashSet<>();
        }

        /**
         * The listener that should be instantiated to handle events this flag cares about.
         * If the listener class already exists, then do not create it again in another flag.
         * @param listener - Bukkit Listener
         * @return Builder
         */
        public Builder listener(Listener listener) {
            this.listener = listener;
            return this;
        }

        /**
         * The type of flag.
         * @param type {@link Type#PROTECTION}, {@link Type#SETTING} or {@link Type#WORLD_SETTING}
         * @return Builder
         */
        public Builder type(Type type) {
            this.type = type;
            return this;
        }

        /**
         * The click handler to use when this icon is clicked
         * @param clickHandler - click handler
         * @return Builder
         */
        public Builder clickHandler(PanelItem.ClickHandler clickHandler) {
            this.clickHandler = clickHandler;
            return this;
        }

        /**
         * Set the default setting for {@link Type#SETTING} or {@link Type#WORLD_SETTING} flags
         * @param defaultSetting - true or false
         * @return Builder
         */
        public Builder defaultSetting(boolean defaultSetting) {
            this.defaultSetting = defaultSetting;
            return this;
        }

        /**
         * Set the default rank for {@link Type#PROTECTION} flags
         * @param defaultRank - default rank
         * @return Builder
         */
        public Builder defaultRank(int defaultRank) {
            this.defaultRank = defaultRank;
            return this;
        }

        /**
         * Set the minimum rank that may be selected for this {@link Type#PROTECTION} flag
         * in the settings cycle click. The default is {@link RanksManager#VISITOR_RANK}.
         * The cycle click listener will not allow ranks below this value to be chosen.
         * @param minimumRank minimum rank value (e.g. {@link RanksManager#MEMBER_RANK})
         * @return Builder
         * @since 3.13.0
         */
        public Builder minimumRank(int minimumRank) {
            this.minimumRank = minimumRank;
            return this;
        }

        /**
         * Set that this flag icon will open up a sub-panel
         * @param usePanel - true or false
         * @return Builder
         */
        public Builder usePanel(boolean usePanel) {
            this.usePanel = usePanel;
            return this;
        }

        /**
         * Make this flag specific to this gameMode
         * @param gameModeAddon game mode addon
         * @return Builder
         */
        public Builder setGameMode(GameModeAddon gameModeAddon) {
            this.gameModeAddon = gameModeAddon;
            return this;
        }

        /**
         * The addon registering this flag. Ensure this is set to enable the addon to be reloaded.
         * @param addon addon
         * @return Builder
         * @since 1.5.0
         */
        public Builder addon(Addon addon) {
            this.addon = addon;
            return this;
        }

        /**
         * Set a cooldown for {@link Type#SETTING} flag. Only applicable for settings.
         * @param cooldown in seconds
         * @return Builder
         * @since 1.6.0
         */
        public Builder cooldown(int cooldown) {
            this.cooldown = cooldown;
            return this;
        }

        /**
         * Set the flag difficulty mode.
         * Defaults to {@link Flag.Mode#EXPERT}.
         * @param mode - difficulty mode
         * @return Builder - flag builder
         * @since 1.6.0
         */
        public Builder mode(Mode mode) {
            this.mode = mode;
            return this;
        }

        /**
         * Add subflags and designate this flag as a parent flag.
         * Subflags have their state simultaneously changed with the parent flag.
         * Take extra care to ensure that subflags have the same number of possible values as the parent flag.
         * @param flags all Flags that are subflags
         * @return Builder - flag builder
         * @since 1.17.1
         */
        public Builder subflags(Flag... flags) {
            this.subflags.addAll(Arrays.asList(flags));
            for (Flag flag : flags) {
                flag.isSubFlag = true;
            }
            return this;
        }

        /**
         * When should sub-flags be hidden, if ever
         * {@see HideWhen}
         * @param hideWhen hide when indicator
         * @return Builder - flag builder
         * @since 2.4.3
         */
        public Builder hideWhen(HideWhen hideWhen) {
            this.hideWhen = hideWhen;
            return this;
        }

        /**
         * Hide this flag from players until an admin chooses to show it. Use this for
         * settings that most servers will not want players to change.
         * @param hiddenByDefault true to start hidden
         * @return Builder - flag builder
         * @since 3.24.0
         */
        public Builder hiddenByDefault(boolean hiddenByDefault) {
            this.hiddenByDefault = hiddenByDefault;
            return this;
        }

        /**
         * Build the flag
         * @return Flag
         */
        public Flag build() {
            // Ensure the default rank is not below the minimum selectable rank.
            // Only applies to PROTECTION flags — SETTING/WORLD_SETTING flags use -1
            // as a valid "disabled" state (Island.isAllowed checks >= 0).
            if (type == Type.PROTECTION && defaultRank < minimumRank) {
                BentoBox.getInstance().logWarning("Flag " + id + " defaultRank (" + defaultRank
                        + ") is below minimumRank (" + minimumRank + "); raising defaultRank to minimumRank.");
                defaultRank = minimumRank;
            }
            // If no clickHandler has been set, then apply default ones
            if (clickHandler == null) {
                clickHandler = switch (type) {
                case SETTING -> new IslandToggleClick(id);
                case WORLD_SETTING -> new WorldToggleClick(id);
                default -> new CycleClick(id, minimumRank, RanksManager.OWNER_RANK);
                };
            }
            Flag flag = new Flag(this);
            subflags.forEach(subflag -> subflag.parentFlag = flag);
            return flag;
        }
    }
}
