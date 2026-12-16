package fr.neyuux.minigames.database;

import lombok.Getter;
import org.bukkit.configuration.file.FileConfiguration;

@Getter
public class DatabaseConfig {

    private final String host;
    private final int port;
    private final String database;
    private final String username;
    private final String password;
    private final boolean useSsl;

    private final int maximumPoolSize;
    private final int minimumIdle;
    private final long connectionTimeoutMs;
    private final long maxLifetimeMs;

    public DatabaseConfig(FileConfiguration config) {
        this.host = config.getString("database.host", "127.0.0.1");
        this.port = config.getInt("database.port", 3306);
        this.database = config.getString("database.name", "minigames");
        this.username = config.getString("database.username", "root");
        this.password = config.getString("database.password", "");
        this.useSsl = config.getBoolean("database.use-ssl", false);

        this.maximumPoolSize = config.getInt("database.pool.maximum-pool-size", 8);
        this.minimumIdle = config.getInt("database.pool.minimum-idle", 2);
        this.connectionTimeoutMs = config.getLong("database.pool.connection-timeout-ms", 5000L);
        this.maxLifetimeMs = config.getLong("database.pool.max-lifetime-ms", 1800000L);
    }

    public String buildJdbcUrl() {
        return "jdbc:mysql://" + host + ":" + port + "/" + database
                + "?useSSL=" + useSsl
                + "&allowPublicKeyRetrieval=true"
                + "&useUnicode=true"
                + "&characterEncoding=utf8"
                + "&serverTimezone=UTC";
    }
}