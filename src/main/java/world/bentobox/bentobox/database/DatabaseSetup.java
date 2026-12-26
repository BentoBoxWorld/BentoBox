package world.bentobox.bentobox.database;

import java.util.Arrays;

import world.bentobox.bentobox.BentoBox;
import world.bentobox.bentobox.database.json.JSONDatabase;
import world.bentobox.bentobox.database.mongodb.MongoDBDatabase;
import world.bentobox.bentobox.database.sql.mariadb.MariaDBDatabase;
import world.bentobox.bentobox.database.sql.mysql.MySQLDatabase;
import world.bentobox.bentobox.database.sql.postgresql.PostgreSQLDatabase;
import world.bentobox.bentobox.database.sql.sqlite.SQLiteDatabase;
import world.bentobox.bentobox.database.transition.Json2MariaDBDatabase;
import world.bentobox.bentobox.database.transition.Json2MongoDBDatabase;
import world.bentobox.bentobox.database.transition.Json2MySQLDatabase;
import world.bentobox.bentobox.database.transition.Json2PostgreSQLDatabase;
import world.bentobox.bentobox.database.transition.Json2SQLiteDatabase;
import world.bentobox.bentobox.database.transition.MariaDB2JsonDatabase;
import world.bentobox.bentobox.database.transition.MongoDB2JsonDatabase;
import world.bentobox.bentobox.database.transition.MySQL2JsonDatabase;
import world.bentobox.bentobox.database.transition.PostgreSQL2JsonDatabase;
import world.bentobox.bentobox.database.transition.SQLite2JsonDatabase;
import world.bentobox.bentobox.database.yaml.YamlDatabase;

/**
 * @author Poslovitch, tastybento
 */
public interface DatabaseSetup {

    /**
     * Gets the type of database being used.
     * Currently supported options are YAML, JSON, MYSQL, MARIADB and MONGODB.
     * Default is JSON.
     * @return Database type
     */
    static DatabaseSetup getDatabase() {
        BentoBox plugin = BentoBox.getInstance();
        return Arrays.stream(DatabaseType.values())
                .filter(plugin.getSettings().getDatabaseType()::equals)
                .findFirst()
                .map(t -> t.database)
                .orElseGet(() -> DatabaseType.JSON.database);
    }

    /**
     * Database types
     *
     */
    enum DatabaseType {
        /**
         * No longer supported. BentoBox does not start if this is configured.
         * @deprecated kept only so that a config that still uses it can be recognized
         */
        @Deprecated(since = "3.27.0", forRemoval = true)
        YAML(new YamlDatabase()),
        /**
         * No longer supported. BentoBox does not start if this is configured.
         * @deprecated kept only so that a config that still uses it can be recognized
         */
        @Deprecated(since = "3.27.0", forRemoval = true)
        YAML2JSON(new YamlDatabase()),
        /**
         * No longer supported. BentoBox does not start if this is configured.
         * @deprecated kept only so that a config that still uses it can be recognized
         */
        @Deprecated(since = "3.27.0", forRemoval = true)
        YAML2MYSQL(new YamlDatabase()),
        /**
         * No longer supported. BentoBox does not start if this is configured.
         * @deprecated kept only so that a config that still uses it can be recognized
         */
        @Deprecated(since = "3.27.0", forRemoval = true)
        YAML2MARIADB(new YamlDatabase()),
        /**
         * No longer supported. BentoBox does not start if this is configured.
         * @deprecated kept only so that a config that still uses it can be recognized
         */
        @Deprecated(since = "3.27.0", forRemoval = true)
        YAML2MONGODB(new YamlDatabase()),
        /**
         * No longer supported. BentoBox does not start if this is configured.
         * @deprecated kept only so that a config that still uses it can be recognized
         */
        @Deprecated(since = "3.27.0", forRemoval = true)
        YAML2SQLITE(new YamlDatabase()),

        JSON(new JSONDatabase()),
        /**
         * Transition database, from JSON to MySQL
         * @since 1.5.0
         */
        JSON2MYSQL(new Json2MySQLDatabase()),
        /**
         * Transition database, from JSON to MySQL (MariaDB)
         * @since 1.5.0
         */
        JSON2MARIADB(new Json2MariaDBDatabase()),

        /**
         * Transition database, from JSON to MongoDB
         * @since 1.6.0
         */
        JSON2MONGODB(new Json2MongoDBDatabase()),

        /**
         * Transition database, from JSON to SQLite
         * @since 1.6.0
         */
        JSON2SQLITE(new Json2SQLiteDatabase()),

        /**
         * Transition database, from JSON to PostgreSQL
         * @since 1.6.0
         */
        JSON2POSTGRESQL(new Json2PostgreSQLDatabase()),

        MYSQL(new MySQLDatabase()),

        /**
         * Transition database, from MySQL to JSON
         * @since 1.5.0
         */
        MYSQL2JSON(new MySQL2JsonDatabase()),
        /**
         * @since 1.1
         */
        MARIADB(new MariaDBDatabase()),

        /**
         * Transition database, from MariaDB to JSON
         * @since 1.6.0
         */
        MARIADB2JSON(new MariaDB2JsonDatabase()),

        MONGODB(new MongoDBDatabase()),

        /**
         * Transition database, from MongoDB to JSON
         * @since 1.6.0
         */
        MONGODB2JSON(new MongoDB2JsonDatabase()),

        /**
         * @since 1.6.0
         */
        SQLITE(new SQLiteDatabase()),

        /**
         * Transition database, from SQLite to JSON
         * @since 1.6.0
         */
        SQLITE2JSON(new SQLite2JsonDatabase()),

        /**
         * @since 1.6.0
         */
        POSTGRESQL(new PostgreSQLDatabase()),

        /**
         * Transition database, from PostgreSQL to JSON
         * @since 1.6.0
         */
        POSTGRESQL2JSON(new PostgreSQL2JsonDatabase());

        final DatabaseSetup database;

        DatabaseType(DatabaseSetup database){
            this.database = database;
        }

        /**
         * Checks if this type stored data in YAML files, which is no longer supported.
         * @return true if this type can no longer be used
         * @since 3.27.0
         */
        public boolean isDiscontinued() {
            return database instanceof YamlDatabase;
        }
    }

    /**
     * Gets a database handler that will store and retrieve classes of type dataObjectClass
     * @param <T> - Class type
     * @param dataObjectClass - class of the object to be stored in the database
     * @return handler for this database object
     */
    <T> AbstractDatabaseHandler<T> getHandler(Class<T> dataObjectClass);

}