package world.bentobox.bentobox;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

class StartupBannerTest {

    @Test
    void testCreate() {
        String expected = """

                \s  ____             _        ____
                \s |  _ \\           | |      |  _ \\             by tastybento and Poslovitch
                \s | |_) | ___ _ __ | |_ ___ | |_) | _____  __  %s
                \s |  _ < / _ \\ '_ \\| __/ _ \\|  _ < / _ \\ \\/ /
                \s | |_) |  __/ | | | || (_) | |_) | (_) >  <   v3.27.0
                \s |____/ \\___|_| |_|\\__\\___/|____/ \\___/_/\\_\\  Loaded in 1234ms."""
                .formatted(StartupBanner.getYears());
        assertEquals(expected,
                PlainTextComponentSerializer.plainText().serialize(StartupBanner.create("3.27.0", 1234)));
    }

    @Test
    void testYearsFollowTheClock() {
        assertEquals("2017 - 2030", StartupBanner.getYears(2030));
    }

    @Test
    void testYearsNeverEndBefore2027() {
        assertEquals("2017 - 2027", StartupBanner.getYears(1970));
    }
}
