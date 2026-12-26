package world.bentobox.bentobox.database.yaml;

import world.bentobox.bentobox.BentoBox;
import world.bentobox.bentobox.database.AbstractDatabaseHandler;
import world.bentobox.bentobox.database.DatabaseSetup;

/**
 * Reads and writes YAML config files. YAML is no longer supported as a database, so only
 * {@link #getConfig(Class)} can be used.
 */
public class YamlDatabase implements DatabaseSetup {

    private final YamlDatabaseConnector connector = new YamlDatabaseConnector(BentoBox.getInstance());

    /**
     * Get the config
     * @param <T> - Class type
     * @param type - config object type
     * @return - the config handler
     */
    public <T> AbstractDatabaseHandler<T> getConfig(Class<T> type) {
        return new ConfigHandler<>(BentoBox.getInstance(), type, connector);
    }

    /**
     * YAML is no longer supported as a database.
     * @throws UnsupportedOperationException always
     */
    @Override
    public <T> AbstractDatabaseHandler<T> getHandler(Class<T> type) {
        throw new UnsupportedOperationException("YAML is no longer supported as a database");
    }

}
