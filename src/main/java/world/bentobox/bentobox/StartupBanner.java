package world.bentobox.bentobox;

import java.time.Year;
import java.time.ZoneId;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * The logo shown in the console when BentoBox has loaded. It is not in the locale files because
 * those are never overwritten on existing servers, and reformatting them breaks the logo.
 * @author tastybento
 * @since 3.27.0
 */
public final class StartupBanner {

    private static final int FIRST_YEAR = 2017;
    /** The copyright never ends before this year, even if the server's clock is wrong */
    private static final int MIN_LAST_YEAR = 2027;

    private StartupBanner() {
        // Utility class
    }

    /**
     * Gets the years BentoBox has been developed, ending with the current year.
     * @return the years, e.g. "2017 - 2027"
     */
    public static String getYears() {
        return getYears(Year.now(ZoneId.systemDefault()).getValue());
    }

    static String getYears(int currentYear) {
        return FIRST_YEAR + " - " + Math.max(MIN_LAST_YEAR, currentYear);
    }

    /**
     * Creates the banner.
     * @param version BentoBox version
     * @param loadTime time taken to load, in milliseconds
     * @return the banner, over several lines
     */
    static Component create(String version, long loadTime) {
        return Component.text()
                .append(logo("   ____             _        ____"))
                .append(logo("  |  _ \\           | |      |  _ \\             "))
                .append(Component.text("by ", NamedTextColor.GRAY))
                .append(Component.text("tastybento ", NamedTextColor.GREEN))
                .append(Component.text("and ", NamedTextColor.GRAY))
                .append(Component.text("Poslovitch", NamedTextColor.GREEN))
                .append(logo("  | |_) | ___ _ __ | |_ ___ | |_) | _____  __  "))
                .append(Component.text(getYears(), NamedTextColor.GRAY))
                .append(logo("  |  _ < / _ \\ '_ \\| __/ _ \\|  _ < / _ \\ \\/ /"))
                .append(logo("  | |_) |  __/ | | | || (_) | |_) | (_) >  <   "))
                .append(Component.text("v", NamedTextColor.AQUA))
                .append(Component.text(version, NamedTextColor.YELLOW))
                .append(logo("  |____/ \\___|_| |_|\\__\\___/|____/ \\___/_/\\_\\  "))
                .append(Component.text("Loaded in ", NamedTextColor.DARK_GRAY))
                .append(Component.text(loadTime, NamedTextColor.YELLOW))
                .append(Component.text("ms.", NamedTextColor.DARK_GRAY))
                .build();
    }

    /** Starts a new line with part of the logo */
    private static Component logo(String text) {
        return Component.newline().append(Component.text(text, NamedTextColor.GOLD));
    }
}
