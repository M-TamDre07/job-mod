package com.jobmod.core;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

/**
 * Basis data belajar (SQLite) memakai skema dari Gemini.
 * Kegagalan SQL dicatat di log dan tidak menjatuhkan server.
 */
public final class MemoryDatabase implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger("job_mod");
    private static final int EPISODE_LIMIT = 500;
    private static final int PREFERENCE_LIMIT = 32;
    private static final Gson JSON = new Gson();

    private final Connection db;

    public MemoryDatabase(Path file) throws SQLException, IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        // Driver dipanggil langsung: DriverManager sering tidak menemukan driver di classloader mod.
        db = new org.sqlite.JDBC().connect("jdbc:sqlite:" + file.toAbsolutePath(), new Properties());
        try (InputStream in = MemoryDatabase.class.getResourceAsStream("/job_mod_schema.sql")) {
            if (in == null) throw new IOException("Skema job_mod_schema.sql tidak ditemukan");
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("--[^\\n]*", "");
            try (Statement st = db.createStatement()) {
                for (String part : sql.split(";")) {
                    if (!part.isBlank()) st.execute(part);
                }
            }
        }
    }

    public synchronized void recordEpisode(CharacterId who, String type, String summary, String dimension,
                                           int x, int y, int z, boolean success, long tick) {
        update("INSERT INTO episodic_memory(character_id,event_type,summary,dimension,pos_x,pos_y,pos_z,"
                        + "outcome_success,game_tick,created_at_ms) VALUES(?,?,?,?,?,?,?,?,?,?)",
                who.key(), type, summary, dimension, x, y, z, success ? 1 : 0, tick, System.currentTimeMillis());
        update("DELETE FROM episodic_memory WHERE character_id=? AND id NOT IN "
                        + "(SELECT id FROM episodic_memory WHERE character_id=? ORDER BY id DESC LIMIT " + EPISODE_LIMIT + ")",
                who.key(), who.key());
    }

    public synchronized List<Snapshot.Memory> episodes(CharacterId who, int limit) {
        List<Snapshot.Memory> out = new ArrayList<>();
        try (PreparedStatement ps = prepare("SELECT event_type,summary,outcome_success,game_tick FROM episodic_memory "
                + "WHERE character_id=? ORDER BY id DESC LIMIT ?", who.key(), limit);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Snapshot.Memory m = new Snapshot.Memory();
                m.type = rs.getString(1);
                m.summary = rs.getString(2);
                m.success = rs.getInt(3) != 0;
                m.tick = rs.getLong(4);
                out.add(m);
            }
        } catch (SQLException e) {
            LOG.error("Gagal membaca memori", e);
        }
        return out;
    }

    public synchronized int countEpisodes(CharacterId who, String type) {
        try (PreparedStatement ps = prepare("SELECT COUNT(*) FROM episodic_memory WHERE character_id=? AND event_type=?",
                who.key(), type); ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            LOG.error("Gagal menghitung memori", e);
            return 0;
        }
    }

    public synchronized void addSkillResult(CharacterId who, String skill, boolean success, int xp) {
        update("INSERT INTO skill_memory(character_id,skill_id,level,xp,success_total,failure_total,updated_at_ms) "
                        + "VALUES(?,?,1,?,?,?,?) ON CONFLICT(character_id,skill_id) DO UPDATE SET "
                        + "xp=xp+excluded.xp, level=1+(xp+excluded.xp)/100, "
                        + "success_total=success_total+excluded.success_total, "
                        + "failure_total=failure_total+excluded.failure_total, updated_at_ms=excluded.updated_at_ms",
                who.key(), skill, xp, success ? 1 : 0, success ? 0 : 1, System.currentTimeMillis());
    }

    public synchronized List<Snapshot.Skill> skills(CharacterId who) {
        List<Snapshot.Skill> out = new ArrayList<>();
        try (PreparedStatement ps = prepare("SELECT skill_id,level,xp,success_total,failure_total FROM skill_memory "
                + "WHERE character_id=? ORDER BY skill_id", who.key()); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Snapshot.Skill s = new Snapshot.Skill();
                s.id = rs.getString(1);
                s.level = rs.getInt(2);
                s.xp = rs.getInt(3);
                s.success = rs.getInt(4);
                s.failure = rs.getInt(5);
                out.add(s);
            }
        } catch (SQLException e) {
            LOG.error("Gagal membaca skill", e);
        }
        return out;
    }

    /** Hubungan sosial dibagi Job dan Taska (sesuai skema: satu baris per pemain). */
    /** Social memory is shared by Job and Taska and keyed by the player's stable UUID. */
    public synchronized Snapshot.Relation relation(UUID player) {
        Snapshot.Relation r = new Snapshot.Relation();
        try (PreparedStatement ps = prepare("SELECT trust_score,familiarity,relation_state,preferences_json "
                + "FROM social_memory WHERE player_uuid=?", player.toString());
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                r.trust = rs.getDouble(1);
                r.familiarity = rs.getDouble(2);
                r.state = rs.getString(3);
                r.preferences.putAll(parsePreferences(rs.getString(4)));
                r.preferences.forEach((key, score) -> {
                    if (score >= 2) r.likes.add(key);
                    else if (score <= -2) r.dislikes.add(key);
                });
            }
        } catch (SQLException e) {
            LOG.error("Gagal membaca hubungan", e);
        }
        return r;
    }

    /** Preferences are learned only from explicit, meaningful in-game events. */
    public synchronized Snapshot.Relation recordPreference(UUID player, String key, int delta, long tick) {
        String normalized = key == null ? "" : key.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9_.:-]", "_").trim();
        if (normalized.isBlank()) return relation(player);
        if (normalized.length() > 48) normalized = normalized.substring(0, 48);
        final String preferenceKey = normalized;
        int change = Math.max(-2, Math.min(2, delta));
        Snapshot.Relation r = relation(player);
        int score = Math.max(-10, Math.min(10, r.preferences.getOrDefault(preferenceKey, 0) + change));
        r.preferences.put(preferenceKey, score);
        while (r.preferences.size() > PREFERENCE_LIMIT) {
            String oldest = r.preferences.keySet().iterator().next();
            if (oldest.equals(preferenceKey) && r.preferences.size() > 1) {
                oldest = r.preferences.keySet().stream().filter(k -> !k.equals(preferenceKey)).findFirst().orElse(oldest);
            }
            r.preferences.remove(oldest);
        }
        String json = JSON.toJson(r.preferences);
        update("INSERT INTO social_memory(player_uuid,trust_score,familiarity,relation_state,hostile,preferences_json,updated_tick) "
                        + "VALUES(?,?,?,?,?,?,?) ON CONFLICT(player_uuid) DO UPDATE SET "
                        + "preferences_json=excluded.preferences_json, updated_tick=excluded.updated_tick",
                player.toString(), r.trust, r.familiarity, r.state, "HOSTILE".equals(r.state) ? 1 : 0, json, tick);
        return relation(player);
    }

    private static java.util.Map<String, Integer> parsePreferences(String json) {
        java.util.Map<String, Integer> values = new java.util.LinkedHashMap<>();
        if (json == null || json.isBlank()) return values;
        try {
            JsonObject object = JsonParser.parseString(json).getAsJsonObject();
            for (var entry : object.entrySet()) {
                JsonElement value = entry.getValue();
                if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                    values.put(entry.getKey(), Math.max(-10, Math.min(10, value.getAsInt())));
                }
            }
        } catch (RuntimeException ignored) {
            // A malformed optional preference blob must not break the relationship row.
        }
        return values;
    }

    public synchronized Snapshot.Relation adjustTrust(UUID player, double delta, String incident, long tick) {
        Snapshot.Relation r = relation(player);
        r.trust = Math.max(0, Math.min(100, r.trust + delta));
        r.familiarity = Math.min(100, r.familiarity + 1);
        r.state = stateFor(r.trust);
        // UPSERT, not REPLACE: REPLACE used to reset preferences_json and social counters.
        update("INSERT INTO social_memory(player_uuid,trust_score,familiarity,relation_state,hostile,"
                        + "last_incident_summary,updated_tick) VALUES(?,?,?,?,?,?,?) "
                        + "ON CONFLICT(player_uuid) DO UPDATE SET trust_score=excluded.trust_score, "
                        + "familiarity=excluded.familiarity, relation_state=excluded.relation_state, "
                        + "hostile=excluded.hostile, last_incident_summary=excluded.last_incident_summary, "
                        + "updated_tick=excluded.updated_tick",
                player.toString(), r.trust, r.familiarity, r.state, "HOSTILE".equals(r.state) ? 1 : 0, incident, tick);
        return relation(player);
    }

    public record Note(String kind, String text, String dimension, int x, int y, int z) {
        public String line() { return text + " (" + dimension + " " + x + " " + y + " " + z + ")"; }
    }

    private static final int NOTE_LIMIT = 300;

    /** Memori jangka panjang per pemain, dipakai bersama Job dan Taska. Satu catatan per jenis per posisi. */
    public synchronized void saveNote(UUID player, Note n) {
        update("DELETE FROM notes WHERE player_uuid=? AND kind=? AND dimension=? AND pos_x=? AND pos_y=? AND pos_z=?",
                player.toString(), n.kind(), n.dimension(), n.x(), n.y(), n.z());
        update("INSERT INTO notes(player_uuid,kind,text,dimension,pos_x,pos_y,pos_z,updated_at_ms) VALUES(?,?,?,?,?,?,?,?)",
                player.toString(), n.kind(), n.text(), n.dimension(), n.x(), n.y(), n.z(), System.currentTimeMillis());
        update("DELETE FROM notes WHERE player_uuid=? AND id NOT IN (SELECT id FROM notes WHERE player_uuid=? "
                + "ORDER BY id DESC LIMIT " + NOTE_LIMIT + ")", player.toString(), player.toString());
    }

    /** Pencarian kata kunci (RAG ringan): skor = jumlah kata yang cocok, lalu yang terbaru. */
    public synchronized List<Note> searchNotes(UUID player, String query, int limit) {
        List<String> words = new ArrayList<>();
        for (String w : query.toLowerCase(java.util.Locale.ROOT).split("[^a-z0-9_]+")) {
            if (w.length() < 3 || "mana dimana kamu ingat masih tadi kita yang ada peti".contains(w)) continue;
            words.add(w);
            String ore = ItemNames.ore(w);
            if (ore != null) words.add(ore);
        }
        if (query.contains("peti")) words.add("peti");
        record Scored(Note note, int score) {}
        List<Scored> found = new ArrayList<>();
        try (PreparedStatement ps = prepare("SELECT kind,text,dimension,pos_x,pos_y,pos_z FROM notes "
                + "WHERE player_uuid=? ORDER BY id DESC", player.toString()); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Note n = new Note(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getInt(5), rs.getInt(6));
                String hay = n.text().toLowerCase(java.util.Locale.ROOT);
                int score = (int) words.stream().filter(hay::contains).count();
                if (score > 0) found.add(new Scored(n, score));
            }
        } catch (SQLException e) {
            LOG.error("Gagal mencari catatan", e);
        }
        found.sort((a, b) -> Integer.compare(b.score(), a.score()));
        return found.stream().limit(limit).map(Scored::note).toList();
    }

    public synchronized void saveAlias(UUID player, String phrase, String command) {
        update("DELETE FROM aliases WHERE player_uuid=? AND phrase=?", player.toString(), phrase);
        update("INSERT INTO aliases(player_uuid,phrase,command) VALUES(?,?,?)", player.toString(), phrase, command);
        update("DELETE FROM aliases WHERE player_uuid=? AND rowid NOT IN (SELECT rowid FROM aliases WHERE player_uuid=? "
                + "ORDER BY rowid DESC LIMIT 100)", player.toString(), player.toString());
    }

    public synchronized String alias(UUID player, String phrase) {
        try (PreparedStatement ps = prepare("SELECT command FROM aliases WHERE player_uuid=? AND phrase=?",
                player.toString(), phrase); ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getString(1) : null;
        } catch (SQLException e) {
            LOG.error("Gagal membaca alias", e);
            return null;
        }
    }

    /** Menghitung kebiasaan pemain (mis. bijih yang ditambang pada ketinggian berapa). */
    public synchronized void observe(UUID player, String type, String key) {
        observe(player, type, key, System.currentTimeMillis());
    }

    public synchronized void observe(UUID player, String type, String key, long gameTick) {
        update("INSERT INTO player_behavior_patterns(player_uuid,pattern_type,pattern_key,confidence,"
                + "sample_count,last_observed_tick) VALUES(?,?,?,0.2,1,?) "
                + "ON CONFLICT(player_uuid,pattern_type,pattern_key) DO UPDATE SET "
                + "sample_count=sample_count+1, confidence=MIN(0.95,confidence+0.05), "
                + "last_observed_tick=excluded.last_observed_tick", player.toString(), type, key, gameTick);
    }

    public synchronized List<String> habits(UUID player, int limit) {
        List<String> out = new ArrayList<>();
        try (PreparedStatement ps = prepare("SELECT pattern_key,sample_count FROM player_behavior_patterns "
                + "WHERE player_uuid=? AND sample_count>=5 ORDER BY sample_count DESC LIMIT " + Math.max(1, limit),
                player.toString()); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(rs.getString(1) + " (" + rs.getInt(2) + " kali)");
        } catch (SQLException e) {
            LOG.error("Gagal membaca kebiasaan", e);
        }
        return out;
    }

    /** Keahlian karakter from digabung ke to, sekali saja (baris asal dihapus). */
    public synchronized void mergeSkills(CharacterId from, CharacterId to) {
        for (var k : skills(from)) {
            update("INSERT INTO skill_memory(character_id,skill_id,level,xp,success_total,failure_total,updated_at_ms) "
                            + "VALUES(?,?,?,?,?,?,?) ON CONFLICT(character_id,skill_id) DO UPDATE SET "
                            + "level=MAX(level,excluded.level), xp=MAX(xp,excluded.xp), "
                            + "success_total=success_total+excluded.success_total, "
                            + "failure_total=failure_total+excluded.failure_total",
                    to.key(), k.id, k.level, k.xp, k.success, k.failure, System.currentTimeMillis());
        }
        update("DELETE FROM skill_memory WHERE character_id=?", from.key());
    }

    public static String stateFor(double trust) {
        return trust < 20 ? "HOSTILE" : trust >= 70 ? "FRIEND" : "NEUTRAL";
    }

    private PreparedStatement prepare(String sql, Object... args) throws SQLException {
        PreparedStatement ps = db.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
        return ps;
    }

    private void update(String sql, Object... args) {
        try (PreparedStatement ps = prepare(sql, args)) {
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.error("Gagal menulis basis data", e);
        }
    }

    @Override
    public synchronized void close() {
        try {
            db.close();
        } catch (SQLException e) {
            LOG.error("Gagal menutup basis data", e);
        }
    }
}