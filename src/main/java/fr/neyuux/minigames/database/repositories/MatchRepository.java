package fr.neyuux.minigames.database.repositories;

import fr.neyuux.minigames.database.DatabaseManager;
import lombok.AllArgsConstructor;
import lombok.Getter;

import javax.annotation.Nullable;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;

public class MatchRepository {

    private final DatabaseManager db;

    public MatchRepository(DatabaseManager db) {
        this.db = db;
    }

    /**
     * Insère un match et tous ses participants dans une seule transaction.
     *
     * @return L'ID auto-incrémenté du match créé.
     */
    public long insertMatch(MatchInsert match, List<MatchPlayerInsert> players) throws SQLException {
        String insertMatchSql = "INSERT INTO mg_matches "
                + "(game_id, ranked, player_count, duration_seconds, started_at, ended_at, metadata) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        String insertPlayerSql = "INSERT INTO mg_match_players "
                + "(match_id, player_uuid, placement, team_id, points_before, points_after, points_delta, mmr_before, mmr_after, stats) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = db.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            boolean committed = false;

            try {
                long matchId;
                try (PreparedStatement ps = conn.prepareStatement(insertMatchSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, match.getGameId());
                    ps.setBoolean(2, match.isRanked());
                    ps.setInt(3, match.getPlayerCount());
                    ps.setInt(4, match.getDurationSeconds());
                    if (match.getStartedAtMs() > 0) {
                        ps.setTimestamp(5, new Timestamp(match.getStartedAtMs()));
                    } else {
                        ps.setNull(5, Types.TIMESTAMP);
                    }
                    ps.setTimestamp(6, new Timestamp(match.getEndedAtMs()));
                    if (match.getMetadataJson() != null) {
                        ps.setString(7, match.getMetadataJson());
                    } else {
                        ps.setNull(7, Types.VARCHAR);
                    }
                    ps.executeUpdate();

                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Impossible de récupérer l'ID généré pour mg_matches.");
                        }
                        matchId = keys.getLong(1);
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(insertPlayerSql)) {
                    for (MatchPlayerInsert p : players) {
                        ps.setLong(1, matchId);
                        ps.setString(2, p.getPlayerUuid().toString());
                        ps.setInt(3, p.getPlacement());
                        if (p.getTeamId() != null) {
                            ps.setString(4, p.getTeamId());
                        } else {
                            ps.setNull(4, Types.VARCHAR);
                        }
                        ps.setInt(5, p.getPointsBefore());
                        ps.setInt(6, p.getPointsAfter());
                        ps.setInt(7, p.getPointsDelta());
                        ps.setDouble(8, p.getMmrBefore());
                        ps.setDouble(9, p.getMmrAfter());
                        if (p.getStatsJson() != null) {
                            ps.setString(10, p.getStatsJson());
                        } else {
                            ps.setNull(10, Types.VARCHAR);
                        }
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                conn.commit();
                committed = true;
                return matchId;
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

    public List<MatchHistoryRow> findRecentMatchesByPlayer(UUID playerUuid, @Nullable String gameId, int limit) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT m.id, m.game_id, m.ranked, m.player_count, m.duration_seconds, m.ended_at, m.metadata, "
                        + "mp.placement, mp.points_delta, mp.stats "
                        + "FROM mg_match_players mp "
                        + "JOIN mg_matches m ON m.id = mp.match_id "
                        + "WHERE mp.player_uuid = ? "
        );
        if (gameId != null) {
            sql.append("AND m.game_id = ? ");
        }
        sql.append("ORDER BY m.ended_at DESC LIMIT ?");

        List<MatchHistoryRow> history = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            ps.setString(idx++, playerUuid.toString());
            if (gameId != null) {
                ps.setString(idx++, gameId);
            }
            ps.setInt(idx, limit);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp endedAt = rs.getTimestamp("ended_at");
                    history.add(new MatchHistoryRow(
                            rs.getLong("id"),
                            rs.getString("game_id"),
                            rs.getBoolean("ranked"),
                            rs.getInt("player_count"),
                            rs.getInt("duration_seconds"),
                            endedAt != null ? endedAt.getTime() : 0L,
                            rs.getInt("placement"),
                            rs.getInt("points_delta"),
                            rs.getString("metadata"),
                            rs.getString("stats")
                    ));
                }
            }
        }
        return history;
    }

    public List<DetailedMatchHistoryRow> findDetailedMatchesByPlayer(
            UUID playerUuid, @Nullable String gameId, int limit, int offset
    ) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT m.id, m.game_id, m.ranked, m.player_count, m.duration_seconds, m.ended_at, m.metadata, "
                        + "mp.placement, mp.team_id, mp.points_before, mp.points_after, mp.points_delta, mp.stats "
                        + "FROM mg_match_players mp "
                        + "JOIN mg_matches m ON m.id = mp.match_id "
                        + "WHERE mp.player_uuid = ? "
        );
        if (gameId != null) {
            sql.append("AND m.game_id = ? ");
        }
        sql.append("ORDER BY m.ended_at DESC, m.id DESC LIMIT ? OFFSET ?");

        List<DetailedMatchHistoryRow> rows = new ArrayList<>();
        List<Long> matchIds = new ArrayList<>();

        try (Connection conn = db.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                int idx = 1;
                ps.setString(idx++, playerUuid.toString());
                if (gameId != null) {
                    ps.setString(idx++, gameId);
                }
                ps.setInt(idx++, limit);
                ps.setInt(idx, offset);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        long matchId = rs.getLong("id");
                        Timestamp endedAt = rs.getTimestamp("ended_at");
                        matchIds.add(matchId);
                        rows.add(new DetailedMatchHistoryRow(
                                matchId,
                                rs.getString("game_id"),
                                rs.getBoolean("ranked"),
                                rs.getInt("player_count"),
                                rs.getInt("duration_seconds"),
                                endedAt != null ? endedAt.getTime() : 0L,
                                rs.getInt("placement"),
                                rs.getString("team_id"),
                                rs.getInt("points_before"),
                                rs.getInt("points_after"),
                                rs.getInt("points_delta"),
                                rs.getString("metadata"),
                                rs.getString("stats"),
                                new ArrayList<>()
                        ));
                    }
                }
            }

            if (matchIds.isEmpty()) {
                return rows;
            }

            // Récupération groupée des podiums (placement <= 3) sur la même connexion
            StringBuilder placeholders = new StringBuilder();
            for (int i = 0; i < matchIds.size(); i++) {
                if (i > 0) placeholders.append(',');
                placeholders.append('?');
            }

            String podiumSql = "SELECT mp.match_id, mp.player_uuid, mp.placement, p.last_name, mp.team_id "
                    + "FROM mg_match_players mp "
                    + "JOIN mg_players p ON p.uuid = mp.player_uuid "
                    + "WHERE mp.match_id IN (" + placeholders + ") AND mp.placement <= 3 "
                    + "ORDER BY mp.placement ASC, p.last_name ASC";

            Map<Long, List<PodiumEntry>> podiumByMatch = new HashMap<>();
            try (PreparedStatement ps = conn.prepareStatement(podiumSql)) {
                for (int i = 0; i < matchIds.size(); i++) {
                    ps.setLong(i + 1, matchIds.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        long matchId = rs.getLong("match_id");
                        podiumByMatch.computeIfAbsent(matchId, k -> new ArrayList<>())
                                .add(new PodiumEntry(
                                        UUID.fromString(rs.getString("player_uuid")),
                                        rs.getInt("placement"),
                                        rs.getString("last_name"),
                                        rs.getString("team_id")
                                ));
                    }
                }
            }

            for (DetailedMatchHistoryRow row : rows) {
                List<PodiumEntry> podium = podiumByMatch.get(row.getMatchId());
                if (podium != null) {
                    row.getPodium().addAll(podium);
                }
            }
        }

        return rows;
    }

    public List<MatchPlayerDetailRow> findMatchPlayers(long matchId) throws SQLException {
        String sql = "SELECT mp.player_uuid, p.last_name, mp.placement, mp.team_id, "
                + "mp.points_before, mp.points_after, mp.points_delta, mp.stats "
                + "FROM mg_match_players mp "
                + "JOIN mg_players p ON p.uuid = mp.player_uuid "
                + "WHERE mp.match_id = ? "
                + "ORDER BY mp.placement ASC, p.last_name ASC";

        List<MatchPlayerDetailRow> players = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, matchId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    players.add(new MatchPlayerDetailRow(
                            UUID.fromString(rs.getString("player_uuid")),
                            rs.getString("last_name"),
                            rs.getInt("placement"),
                            rs.getString("team_id"),
                            rs.getInt("points_before"),
                            rs.getInt("points_after"),
                            rs.getInt("points_delta"),
                            rs.getString("stats")
                    ));
                }
            }
        }
        return players;
    }

    @Getter
    @AllArgsConstructor
    public static class MatchPlayerDetailRow {
        private final UUID playerUuid;
        private final String playerName;
        private final int placement;
        @Nullable
        private final String teamId;
        private final int pointsBefore;
        private final int pointsAfter;
        private final int pointsDelta;
        @Nullable
        private final String statsJson;
    }

    @Getter
    @AllArgsConstructor
    public static class PodiumEntry {
        private final UUID playerUuid;
        private final int placement;
        private final String playerName;
        @Nullable
        private final String teamId;
    }

    @Getter
    @AllArgsConstructor
    public static class DetailedMatchHistoryRow {
        private final long matchId;
        private final String gameId;
        private final boolean ranked;
        private final int playerCount;
        private final int durationSeconds;
        private final long endedAtMs;
        private final int placement;
        @Nullable
        private final String teamId;
        private final int pointsBefore;
        private final int pointsAfter;
        private final int pointsDelta;
        @Nullable
        private final String metadataJson;
        @Nullable
        private final String statsJson;
        private final List<PodiumEntry> podium;
    }

    @Getter
    @AllArgsConstructor
    public static class MatchInsert {
        private final String gameId;
        private final boolean ranked;
        private final int playerCount;
        private final int durationSeconds;
        private final long startedAtMs;
        private final long endedAtMs;
        @Nullable
        private final String metadataJson;
    }

    @Getter
    @AllArgsConstructor
    public static class MatchPlayerInsert {
        private final UUID playerUuid;
        private final int placement;
        @Nullable
        private final String teamId;
        private final int pointsBefore;
        private final int pointsAfter;
        private final int pointsDelta;
        private final double mmrBefore;
        private final double mmrAfter;
        @Nullable
        private final String statsJson;
    }

    @Getter
    @AllArgsConstructor
    public static class MatchHistoryRow {
        private final long matchId;
        private final String gameId;
        private final boolean ranked;
        private final int playerCount;
        private final int durationSeconds;
        private final long endedAtMs;
        private final int placement;
        private final int pointsDelta;
        @Nullable
        private final String metadataJson;
        @Nullable
        private final String statsJson;
    }
}