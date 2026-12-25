package fr.neyuux.minigames.database.repositories;

import fr.neyuux.minigames.database.DatabaseManager;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

public class RatingRepository {

    private final DatabaseManager db;

    public RatingRepository(DatabaseManager db) {
        this.db = db;
    }

    public Map<String, RatingRow> findAllByPlayer(UUID playerUuid) throws SQLException {
        String sql = "SELECT game_id, rank_points, peak_points, hidden_mmr, games_played, wins, podiums "
                + "FROM mg_player_ratings WHERE player_uuid = ?";
        Map<String, RatingRow> map = new HashMap<>();

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, playerUuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String gameId = rs.getString("game_id");
                    map.put(gameId, new RatingRow(
                            playerUuid,
                            gameId,
                            rs.getInt("rank_points"),
                            rs.getInt("peak_points"),
                            rs.getDouble("hidden_mmr"),
                            rs.getInt("games_played"),
                            rs.getInt("wins"),
                            rs.getInt("podiums")
                    ));
                }
            }
        }
        return map;
    }

    public Map<UUID, Map<String, RatingRow>> findAllGroupedByPlayer() throws SQLException {
        String sql = "SELECT player_uuid, game_id, rank_points, peak_points, hidden_mmr, games_played, wins, podiums "
                + "FROM mg_player_ratings";
        Map<UUID, Map<String, RatingRow>> result = new HashMap<>();

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                UUID playerUuid = UUID.fromString(rs.getString("player_uuid"));
                String gameId = rs.getString("game_id");
                result.computeIfAbsent(playerUuid, k -> new HashMap<>()).put(gameId, new RatingRow(
                        playerUuid,
                        gameId,
                        rs.getInt("rank_points"),
                        rs.getInt("peak_points"),
                        rs.getDouble("hidden_mmr"),
                        rs.getInt("games_played"),
                        rs.getInt("wins"),
                        rs.getInt("podiums")
                ));
            }
        }
        return result;
    }

    public void upsertBatch(Collection<RatingRow> rows) throws SQLException {
        if (rows == null || rows.isEmpty()) return;

        String sql = "INSERT INTO mg_player_ratings "
                + "(player_uuid, game_id, rank_points, peak_points, hidden_mmr, games_played, wins, podiums) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE "
                + "rank_points = VALUES(rank_points), "
                + "peak_points = VALUES(peak_points), "
                + "hidden_mmr = VALUES(hidden_mmr), "
                + "games_played = VALUES(games_played), "
                + "wins = VALUES(wins), "
                + "podiums = VALUES(podiums)";

        List<RatingRow> sortedRows = new ArrayList<>(rows);
        sortedRows.sort(Comparator.comparing((RatingRow r) -> r.getPlayerUuid().toString())
                .thenComparing(RatingRow::getGameId));

        try (Connection conn = db.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            boolean committed = false;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (RatingRow row : sortedRows) {
                    ps.setString(1, row.getPlayerUuid().toString());
                    ps.setString(2, row.getGameId());
                    ps.setInt(3, row.getRankPoints());
                    ps.setInt(4, row.getPeakPoints());
                    ps.setDouble(5, row.getHiddenMmr());
                    ps.setInt(6, row.getGamesPlayed());
                    ps.setInt(7, row.getWins());
                    ps.setInt(8, row.getPodiums());
                    ps.addBatch();
                }
                ps.executeBatch();
                conn.commit();
                committed = true;
            } catch (Throwable e) {
                if (!committed) {
                    try {
                        conn.rollback();
                    } catch (SQLException re) {
                        e.addSuppressed(re);
                    }
                }
                if (e instanceof SQLException) throw (SQLException) e;
                if (e instanceof RuntimeException) throw (RuntimeException) e;
                throw (Error) e;
            } finally {
                try {
                    conn.setAutoCommit(previousAutoCommit);
                } catch (SQLException ignored) {
                }
            }
        }
    }

    public List<LeaderboardRow> findTop(String gameId, int limit, long offset) throws SQLException {
        String sql = "SELECT r.player_uuid, p.last_name, r.rank_points, r.peak_points, r.hidden_mmr, "
                + "r.games_played, r.wins, r.podiums "
                + "FROM mg_player_ratings r "
                + "JOIN mg_players p ON p.uuid = r.player_uuid "
                + "WHERE r.game_id = ? AND (r.games_played > 0 OR r.rank_points > 0) "
                + "ORDER BY r.rank_points DESC, r.hidden_mmr DESC, r.player_uuid ASC "
                + "LIMIT ? OFFSET ?";

        List<LeaderboardRow> result = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, gameId);
            ps.setInt(2, limit);
            ps.setLong(3, offset);
            try (ResultSet rs = ps.executeQuery()) {
                int pos = (int) Math.min(Integer.MAX_VALUE, offset + 1L);
                while (rs.next()) {
                    result.add(new LeaderboardRow(
                            pos++,
                            UUID.fromString(rs.getString("player_uuid")),
                            rs.getString("last_name"),
                            rs.getInt("rank_points"),
                            rs.getInt("peak_points"),
                            rs.getDouble("hidden_mmr"),
                            rs.getInt("games_played"),
                            rs.getInt("wins"),
                            rs.getInt("podiums")
                    ));
                }
            }
        }
        return result;
    }

    /**
     * Récupère les joueurs éligibles aux rangs dynamiques (The One / Paragon) pour un jeu donné,
     * triés par rank_points décroissant.
     */
    public List<HighRankCandidate> findHighRankCandidates(String gameId, int minRankPoints) throws SQLException {
        String sql = "SELECT player_uuid, rank_points, hidden_mmr "
                + "FROM mg_player_ratings "
                + "WHERE game_id = ? AND rank_points >= ? "
                + "ORDER BY rank_points DESC, hidden_mmr DESC, player_uuid ASC";

        List<HighRankCandidate> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, gameId);
            ps.setInt(2, minRankPoints);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new HighRankCandidate(
                            UUID.fromString(rs.getString("player_uuid")),
                            rs.getInt("rank_points"),
                            rs.getDouble("hidden_mmr")
                    ));
                }
            }
        }
        return list;
    }

    @Getter
    @AllArgsConstructor
    public static class RatingRow {
        private final UUID playerUuid;
        private final String gameId;
        private final int rankPoints;
        private final int peakPoints;
        private final double hiddenMmr;
        private final int gamesPlayed;
        private final int wins;
        private final int podiums;
    }

    @Getter
    @AllArgsConstructor
    public static class LeaderboardRow {
        private final int position;
        private final UUID playerUuid;
        private final String lastName;
        private final int rankPoints;
        private final int peakPoints;
        private final double hiddenMmr;
        private final int gamesPlayed;
        private final int wins;
        private final int podiums;
    }

    @Getter
    @AllArgsConstructor
    public static class HighRankCandidate {
        private final UUID playerUuid;
        private final int rankPoints;
        private final double hiddenMmr;
    }
}