package world.bentobox.bentobox.api.addons;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

import world.bentobox.bentobox.CommonTestSetup;

/**
 * Tests the defaults that {@link GameModeAddon} gives to game modes.
 */
class GameModeAddonTest extends CommonTestSetup {

    /**
     * A game mode that does not override it has no break flag, so the usual flags apply.
     */
    @Test
    void testGetBreakFlagDefault() {
        GameModeAddon gameMode = mock(GameModeAddon.class, CALLS_REAL_METHODS);
        assertTrue(gameMode.getBreakFlag(location).isEmpty());
    }
}
