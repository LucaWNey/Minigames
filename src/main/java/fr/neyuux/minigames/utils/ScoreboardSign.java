package fr.neyuux.minigames.utils;

import net.minecraft.server.v1_8_R3.*;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * @author zyuiop (updated by Neyuux_)
 */
public class ScoreboardSign {

    private static final Field OBJ_NAME = getDeclaredField(PacketPlayOutScoreboardObjective.class, "a");
    private static final Field OBJ_DISPLAY = getDeclaredField(PacketPlayOutScoreboardObjective.class, "b");
    private static final Field OBJ_CRITERIA = getDeclaredField(PacketPlayOutScoreboardObjective.class, "c");
    private static final Field OBJ_MODE = getDeclaredField(PacketPlayOutScoreboardObjective.class, "d");

    private static final Field DISP_SLOT = getDeclaredField(PacketPlayOutScoreboardDisplayObjective.class, "a");
    private static final Field DISP_NAME = getDeclaredField(PacketPlayOutScoreboardDisplayObjective.class, "b");

    private static final Field SCORE_OBJ = getDeclaredField(PacketPlayOutScoreboardScore.class, "b");
    private static final Field SCORE_VALUE = getDeclaredField(PacketPlayOutScoreboardScore.class, "c");
    private static final Field SCORE_ACTION = getDeclaredField(PacketPlayOutScoreboardScore.class, "d");

    private static final Field TEAM_NAME = getDeclaredField(PacketPlayOutScoreboardTeam.class, "a");
    private static final Field TEAM_DISPLAY = getDeclaredField(PacketPlayOutScoreboardTeam.class, "b");
    private static final Field TEAM_PREFIX = getDeclaredField(PacketPlayOutScoreboardTeam.class, "c");
    private static final Field TEAM_SUFFIX = getDeclaredField(PacketPlayOutScoreboardTeam.class, "d");
    private static final Field TEAM_NAMETAG = getDeclaredField(PacketPlayOutScoreboardTeam.class, "e");
    private static final Field TEAM_COLOR = getDeclaredField(PacketPlayOutScoreboardTeam.class, "f");
    private static final Field TEAM_PLAYERS = getDeclaredField(PacketPlayOutScoreboardTeam.class, "g");
    private static final Field TEAM_MODE = getDeclaredField(PacketPlayOutScoreboardTeam.class, "h");
    private static final Field TEAM_FRIENDLY = getDeclaredField(PacketPlayOutScoreboardTeam.class, "i");

    private boolean created = false;
    private final VirtualTeam[] lines = new VirtualTeam[15];
    private final Player player;
    private String objectiveName;

    public ScoreboardSign(Player player, String objectiveName) {
        this.player = player;
        this.objectiveName = truncate(objectiveName, 32);
    }

    public void create() {
        if (created || !player.isOnline()) return;

        PlayerConnection conn = getConnection();
        conn.sendPacket(createObjectivePacket(0, objectiveName));
        conn.sendPacket(setObjectiveSlot());

        created = true;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i] != null) {
                sendLine(i);
            }
        }
    }

    public void destroy() {
        if (!created) return;

        if (player.isOnline()) {
            PlayerConnection conn = getConnection();
            conn.sendPacket(createObjectivePacket(1, null));
            for (VirtualTeam team : lines) {
                if (team != null) {
                    conn.sendPacket(team.removeTeam());
                }
            }
        }
        created = false;
    }

    public void setObjectiveName(String name) {
        String safeName = truncate(name, 32);
        if (safeName.equals(this.objectiveName)) return;

        this.objectiveName = safeName;
        if (created && player.isOnline()) {
            getConnection().sendPacket(createObjectivePacket(2, safeName));
        }
    }

    public void setLine(int line, String value) {
        if (line < 0 || line > 14) return;

        VirtualTeam team = getOrCreateTeam(line);
        String safeValue = value != null ? value : "";

        // Évite le clignotement si la ligne n'a pas changé
        if (team.getCurrentPlayer() != null && safeValue.equals(team.getValue())) {
            return;
        }

        String old = team.getCurrentPlayer();
        team.setValue(safeValue);
        if (old != null && !old.equals(team.getCurrentPlayer()) && created && player.isOnline()) {
            getConnection().sendPacket(removeLinePacket(old));
        }
        sendLine(line);
    }

    public void removeLine(int line) {
        if (line < 0 || line > 14 || lines[line] == null) return;

        VirtualTeam team = lines[line];
        String old = team.getCurrentPlayer();

        if (old != null && created && player.isOnline()) {
            PlayerConnection conn = getConnection();
            conn.sendPacket(removeLinePacket(old));
            conn.sendPacket(team.removeTeam());
        }

        lines[line] = null;
    }

    public String getLine(int line) {
        if (line < 0 || line > 14 || lines[line] == null) return null;
        return lines[line].getValue();
    }

    private PlayerConnection getConnection() {
        return ((CraftPlayer) player).getHandle().playerConnection;
    }

    private void sendLine(int line) {
        if (line < 0 || line > 14 || !created || !player.isOnline()) return;

        int score = 15 - line;
        VirtualTeam val = getOrCreateTeam(line);
        PlayerConnection conn = getConnection();
        boolean sendScorePacket = val.needsScoreUpdate();

        for (Packet<?> packet : val.sendLine()) {
            conn.sendPacket(packet);
        }
        if (sendScorePacket) {
            conn.sendPacket(sendScore(val.getCurrentPlayer(), score));
        }
        val.reset();
    }

    private VirtualTeam getOrCreateTeam(int line) {
        if (lines[line] == null) {
            lines[line] = new VirtualTeam("__fakeScore" + line, line);
        }
        return lines[line];
    }

    private PacketPlayOutScoreboardObjective createObjectivePacket(int mode, String displayName) {
        PacketPlayOutScoreboardObjective packet = new PacketPlayOutScoreboardObjective();
        setFieldValue(OBJ_NAME, packet, player.getName());
        setFieldValue(OBJ_MODE, packet, mode);

        if (mode == 0 || mode == 2) {
            setFieldValue(OBJ_DISPLAY, packet, displayName);
            setFieldValue(OBJ_CRITERIA, packet, IScoreboardCriteria.EnumScoreboardHealthDisplay.INTEGER);
        }
        return packet;
    }

    private PacketPlayOutScoreboardDisplayObjective setObjectiveSlot() {
        PacketPlayOutScoreboardDisplayObjective packet = new PacketPlayOutScoreboardDisplayObjective();
        setFieldValue(DISP_SLOT, packet, 1);
        setFieldValue(DISP_NAME, packet, player.getName());
        return packet;
    }

    private PacketPlayOutScoreboardScore sendScore(String line, int score) {
        PacketPlayOutScoreboardScore packet = new PacketPlayOutScoreboardScore(line);
        setFieldValue(SCORE_OBJ, packet, player.getName());
        setFieldValue(SCORE_VALUE, packet, score);
        setFieldValue(SCORE_ACTION, packet, PacketPlayOutScoreboardScore.EnumScoreboardAction.CHANGE);
        return packet;
    }

    private PacketPlayOutScoreboardScore removeLinePacket(String line) {
        PacketPlayOutScoreboardScore packet = new PacketPlayOutScoreboardScore(line);
        setFieldValue(SCORE_OBJ, packet, player.getName());
        setFieldValue(SCORE_ACTION, packet, PacketPlayOutScoreboardScore.EnumScoreboardAction.REMOVE);
        return packet;
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) return "";
        if (text.length() <= maxLen) return text;
        String cut = text.substring(0, maxLen);
        return cut.endsWith("§") ? cut.substring(0, maxLen - 1) : cut;
    }

    public static class VirtualTeam {
        private final String name;
        private final String entryKey;
        private String prefix = "";
        private String suffix = "";
        private String currentPlayer;
        private String oldPlayer;
        private String rawValue;

        private boolean prefixChanged, suffixChanged, playerChanged = false;
        private boolean first = true;

        private VirtualTeam(String name, int lineIndex) {
            this.name = name;
            this.entryKey = "§" + Integer.toHexString(lineIndex);
        }

        public String getPrefix() { return prefix; }
        public String getSuffix() { return suffix; }
        public String getCurrentPlayer() { return currentPlayer; }

        public String getValue() {
            return rawValue;
        }

        public boolean needsScoreUpdate() {
            return first || playerChanged;
        }

        public void setPrefix(String prefix) {
            if (this.prefix == null || !this.prefix.equals(prefix)) {
                this.prefixChanged = true;
            }
            this.prefix = prefix;
        }

        public void setSuffix(String suffix) {
            if (this.suffix == null || !this.suffix.equals(suffix)) {
                this.suffixChanged = true;
            }
            this.suffix = suffix;
        }

        public void setPlayer(String name) {
            if (this.currentPlayer == null || !this.currentPlayer.equals(name)) {
                this.playerChanged = true;
            }
            this.oldPlayer = this.currentPlayer;
            this.currentPlayer = name;
        }

        public void setValue(String value) {
            String safe = value != null ? value : "";
            this.rawValue = safe;

            if (safe.length() <= 16) {
                setPrefix(safe);
                setPlayer(this.entryKey);
                setSuffix("");
                return;
            }

            // Découpe sans couper au milieu d'un code couleur §
            int split1 = 16;
            if (safe.charAt(split1 - 1) == '§') split1--;
            String part1 = safe.substring(0, split1);
            String rest = safe.substring(split1);

            String color1 = ChatColor.getLastColors(part1);
            if (color1.isEmpty()) color1 = "§r";

            if (color1.length() + rest.length() <= 16) {
                setPrefix(part1);
                setPlayer(this.entryKey);
                setSuffix(color1 + rest);
                return;
            }

            String playerPrefix = this.entryKey + color1;
            int maxMid = Math.min(rest.length(), 40 - playerPrefix.length());
            if (rest.length() <= maxMid) {
                setPrefix(part1);
                setPlayer(playerPrefix + rest);
                setSuffix("");
                return;
            }

            if (maxMid > 0 && rest.charAt(maxMid - 1) == '§') maxMid--;
            String part2 = rest.substring(0, maxMid);
            String rest2 = rest.substring(maxMid);
            String color2 = ChatColor.getLastColors(part1 + part2);
            if (color2.isEmpty()) color2 = "§r";

            setPrefix(part1);
            setPlayer(playerPrefix + part2);
            setSuffix(truncate(color2 + rest2, 16));
        }

        private PacketPlayOutScoreboardTeam createPacket(int mode) {
            PacketPlayOutScoreboardTeam packet = new PacketPlayOutScoreboardTeam();
            setFieldValue(TEAM_NAME, packet, name);
            setFieldValue(TEAM_MODE, packet, mode);
            setFieldValue(TEAM_DISPLAY, packet, "");
            setFieldValue(TEAM_PREFIX, packet, prefix);
            setFieldValue(TEAM_SUFFIX, packet, suffix);
            setFieldValue(TEAM_FRIENDLY, packet, 0);
            setFieldValue(TEAM_NAMETAG, packet, "always");
            setFieldValue(TEAM_COLOR, packet, 0);
            return packet;
        }

        public PacketPlayOutScoreboardTeam removeTeam() {
            PacketPlayOutScoreboardTeam packet = new PacketPlayOutScoreboardTeam();
            setFieldValue(TEAM_NAME, packet, name);
            setFieldValue(TEAM_MODE, packet, 1);
            first = true;
            return packet;
        }

        public Iterable<PacketPlayOutScoreboardTeam> sendLine() {
            List<PacketPlayOutScoreboardTeam> packets = new ArrayList<>();

            if (first) {
                packets.add(createPacket(0));
            } else if (prefixChanged || suffixChanged) {
                packets.add(createPacket(2));
            }

            if (first || playerChanged) {
                if (oldPlayer != null) {
                    packets.add(addOrRemovePlayer(4, oldPlayer));
                }
                packets.add(addOrRemovePlayer(3, currentPlayer));
            }

            if (first) first = false;
            return packets;
        }

        public void reset() {
            prefixChanged = false;
            suffixChanged = false;
            playerChanged = false;
            oldPlayer = null;
        }

        @SuppressWarnings("unchecked")
        public PacketPlayOutScoreboardTeam addOrRemovePlayer(int mode, String playerName) {
            PacketPlayOutScoreboardTeam packet = new PacketPlayOutScoreboardTeam();
            setFieldValue(TEAM_NAME, packet, name);
            setFieldValue(TEAM_MODE, packet, mode);

            try {
                ((List<String>) TEAM_PLAYERS.get(packet)).add(playerName);
            } catch (IllegalAccessException e) {
                Bukkit.getLogger().log(Level.SEVERE, "[ScoreboardSign] Impossible d'ajouter le joueur à la team", e);
            }
            return packet;
        }
    }

    private static Field getDeclaredField(Class<?> clazz, String name) {
        try {
            Field f = clazz.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static void setFieldValue(Field field, Object edit, Object value) {
        try {
            field.set(edit, value);
        } catch (IllegalAccessException e) {
            Bukkit.getLogger().log(Level.SEVERE, "[ScoreboardSign] Impossible de modifier un champ NMS", e);
        }
    }
}