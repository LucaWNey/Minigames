package fr.neyuux.minigames.database.repositories;

import fr.neyuux.minigames.database.DatabaseManager;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

public class PlayerRepository {

    private final DatabaseManager db;

    public PlayerRepository(DatabaseManager db) {
        this.db = db;
    }

    public void upsertPlayer(UUID uuid, String name) throws SQLException {
        String sql = "INSERT INTO mg_players (uuid, last_name) VALUES (?, ?) "
                + "ON DUPLICATE KEY UPDATE last_name = VALUES(last_name), last_seen = CURRENT_TIMESTAMP";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, name);
            ps.executeUpdate();
        }
    }

    public Optional<PlayerIdentity> findByName(String name) throws SQLException {
        String sql = "SELECT uuid, last_name FROM mg_players WHERE last_name = ? ORDER BY last_seen DESC LIMIT 1";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new PlayerIdentity(
                            UUID.fromString(rs.getString("uuid")),
                            rs.getString("last_name")
                    ));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<String> findNameByUuid(UUID uuid) throws SQLException {
        String sql = "SELECT last_name FROM mg_players WHERE uuid = ? LIMIT 1";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(rs.getString("last_name"));
                }
            }
        }
        return Optional.empty();
    }

    @Getter
    @AllArgsConstructor
    public static class PlayerIdentity {
        private final UUID uuid;
        private final String lastName;
    }
}