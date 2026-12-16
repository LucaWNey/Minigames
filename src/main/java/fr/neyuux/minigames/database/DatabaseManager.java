package fr.neyuux.minigames.database;

import com.mysql.cj.jdbc.Driver;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.Getter;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DatabaseManager {

    private final DatabaseConfig config;
    private final Logger logger;

    @Getter
    private HikariDataSource dataSource;
    private ExecutorService dbExecutor;

    public DatabaseManager(DatabaseConfig config, Logger logger) {
        this.config = config;
        this.logger = logger;
    }

    public void connect() throws SQLException {
        HikariConfig hikari = new HikariConfig();
        // Utilisation de .class.getName() pour garantir la relocation Maven Shade
        hikari.setDriverClassName(Driver.class.getName());
        hikari.setJdbcUrl(config.buildJdbcUrl());
        hikari.setUsername(config.getUsername());
        hikari.setPassword(config.getPassword());

        hikari.setPoolName("Minigames-MySQL-Pool");
        hikari.setMaximumPoolSize(config.getMaximumPoolSize());
        hikari.setMinimumIdle(config.getMinimumIdle());
        hikari.setConnectionTimeout(config.getConnectionTimeoutMs());
        hikari.setMaxLifetime(config.getMaxLifetimeMs());

        // Optimisations recommandées pour MySQL
        hikari.addDataSourceProperty("cachePrepStmts", "true");
        hikari.addDataSourceProperty("prepStmtCacheSize", "250");
        hikari.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        hikari.addDataSourceProperty("useServerPrepStmts", "true");

        this.dataSource = new HikariDataSource(hikari);

        AtomicInteger threadCounter = new AtomicInteger(1);
        this.dbExecutor = Executors.newFixedThreadPool(
                Math.max(2, Math.min(4, config.getMaximumPoolSize())),
                runnable -> {
                    Thread t = new Thread(runnable, "Minigames-DB-" + threadCounter.getAndIncrement());
                    t.setDaemon(true);
                    return t;
                }
        );

        initializeSchema();
        logger.info("[Database] Connexion MySQL établie et schéma vérifié (" + config.getHost() + ":" + config.getPort() + "/" + config.getDatabase() + ").");
    }

    public boolean isConnected() {
        return dataSource != null && !dataSource.isClosed();
    }

    public Connection getConnection() throws SQLException {
        if (!isConnected()) {
            throw new SQLException("Le pool de connexions MySQL n'est pas initialisé ou est fermé.");
        }
        return dataSource.getConnection();
    }

    public <T> CompletableFuture<T> supplyAsync(Supplier<T> task) {
        return CompletableFuture.supplyAsync(task, dbExecutor);
    }

    public CompletableFuture<Void> runAsync(Runnable task) {
        return CompletableFuture.runAsync(task, dbExecutor);
    }

    public void close() {
        if (dbExecutor != null) {
            dbExecutor.shutdown();
            try {
                if (!dbExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    dbExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                dbExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            logger.info("[Database] Pool de connexions MySQL fermé proprement.");
        }
    }

    private void initializeSchema() throws SQLException {
        String[] ddlStatements = {
                "CREATE TABLE IF NOT EXISTS mg_players ("
                        + "uuid CHAR(36) NOT NULL,"
                        + "last_name VARCHAR(16) NOT NULL,"
                        + "first_join TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                        + "last_seen TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,"
                        + "PRIMARY KEY (uuid),"
                        + "INDEX idx_players_name (last_name)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",

                "CREATE TABLE IF NOT EXISTS mg_player_ratings ("
                        + "player_uuid CHAR(36) NOT NULL,"
                        + "game_id VARCHAR(32) NOT NULL,"
                        + "rank_points INT NOT NULL DEFAULT 0,"
                        + "peak_points INT NOT NULL DEFAULT 0,"
                        + "hidden_mmr DOUBLE NOT NULL DEFAULT 1100.0,"
                        + "games_played INT UNSIGNED NOT NULL DEFAULT 0,"
                        + "wins INT UNSIGNED NOT NULL DEFAULT 0,"
                        + "podiums INT UNSIGNED NOT NULL DEFAULT 0,"
                        + "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,"
                        + "PRIMARY KEY (player_uuid, game_id),"
                        + "INDEX idx_leaderboard (game_id, rank_points DESC, hidden_mmr DESC),"
                        + "CONSTRAINT fk_ratings_player FOREIGN KEY (player_uuid) REFERENCES mg_players (uuid) ON DELETE CASCADE"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",

                "CREATE TABLE IF NOT EXISTS mg_matches ("
                        + "id BIGINT NOT NULL AUTO_INCREMENT,"
                        + "game_id VARCHAR(32) NOT NULL,"
                        + "ranked TINYINT(1) NOT NULL DEFAULT 1,"
                        + "player_count SMALLINT UNSIGNED NOT NULL,"
                        + "duration_seconds INT UNSIGNED NOT NULL DEFAULT 0,"
                        + "started_at TIMESTAMP NULL,"
                        + "ended_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                        + "metadata JSON NULL,"
                        + "PRIMARY KEY (id),"
                        + "INDEX idx_matches_game_date (game_id, ended_at DESC)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",

                "CREATE TABLE IF NOT EXISTS mg_match_players ("
                        + "match_id BIGINT NOT NULL,"
                        + "player_uuid CHAR(36) NOT NULL,"
                        + "placement SMALLINT UNSIGNED NOT NULL,"
                        + "team_id VARCHAR(32) NULL,"
                        + "points_before INT NOT NULL,"
                        + "points_after INT NOT NULL,"
                        + "points_delta INT NOT NULL,"
                        + "mmr_before DOUBLE NOT NULL,"
                        + "mmr_after DOUBLE NOT NULL,"
                        + "stats JSON NULL,"
                        + "PRIMARY KEY (match_id, player_uuid),"
                        + "INDEX idx_match_players_history (player_uuid, match_id DESC),"
                        + "CONSTRAINT fk_mp_match FOREIGN KEY (match_id) REFERENCES mg_matches (id) ON DELETE CASCADE,"
                        + "CONSTRAINT fk_mp_player FOREIGN KEY (player_uuid) REFERENCES mg_players (uuid) ON DELETE CASCADE"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci"
        };

        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            for (String ddl : ddlStatements) {
                stmt.execute(ddl);
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[Database] Erreur lors de l'initialisation du schéma SQL.", e);
            throw e;
        }
    }
}