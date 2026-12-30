package com.jobmod.mod;

import com.jobmod.core.AtomicJsonStore;
import com.google.gson.JsonParser;
import com.jobmod.core.CharacterId;
import com.jobmod.core.LicenseManager;
import com.jobmod.core.LlmProtocol;
import com.jobmod.core.MemoryDatabase;
import com.jobmod.core.ModConfig;
import com.jobmod.core.Snapshot;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.text.Text;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.WorldSavePath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.Locale;
import java.util.Map;

/** Layanan server: konfigurasi, basis data, registri identitas. */
public final class Services {
    static final Logger LOG = LoggerFactory.getLogger("job_mod");
    private static ModConfig config = new ModConfig();
    private static MemoryDatabase database;
    private static CompanionRegistry registry;
    private Services() {}

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(Services::tickRecalls);
        ServerLifecycleEvents.SERVER_STARTED.register(Services::start);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (database != null) database.close();
            database = null; registry = null;
            Brain.reset(); Watcher.reset(); Workshop.reset();
            LEVELS.clear(); RECALLS.clear();
        });
        // Totem tanpa batas dan tanpa jeda. /kill dan void tetap mematikan.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof CompanionEntity c) || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
            c.setHealth(c.getMaxHealth()); c.extinguish(); c.setAir(c.getMaxAir()); c.fallDistance = 0;
            c.timeUntilRegen = 20;
            c.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 900, 1));
            c.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 100, 1));
            c.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 800, 0));
            c.getWorld().sendEntityStatus(c, EntityStatuses.USE_TOTEM_OF_UNDYING);
            long now = c.getWorld().getTime();
            if (now - c.lastTotemTick >= 200) remember(c, "totem", "Selamat dari kematian berkat totem", true);
            c.lastTotemTick = now;
            return false;
        });
    }

    private static void start(MinecraftServer server) {
        config = AtomicJsonStore.loadOrDefault(configPath(), ModConfig.class, ModConfig::new).clamp();
        saveConfig();
        LicenseManager.initialize(configPath().getParent());
        LOG.info("Job Mod license state: {}", LicenseManager.verdict().reason());
        loadSecrets();
        ModCompatibility.initialize();
        registry = server.getOverworld().getPersistentStateManager()
                .getOrCreate(CompanionRegistry::fromNbt, CompanionRegistry::new, "job_mod_registry");
        try {
            database = new MemoryDatabase(server.getSavePath(WorldSavePath.ROOT).resolve("job_mod").resolve("memory.db"));
        } catch (Exception e) {
            LOG.error("Basis data tidak bisa dibuka; memori tidak akan disimpan", e);
        }
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("job_mod").resolve("config.json");
    }
    static void saveConfig() {
        try { AtomicJsonStore.saveAtomic(configPath(), config); }
        catch (IOException e) { LOG.error("Konfigurasi gagal disimpan", e); }
    }
    public static ModConfig config() { return config; }
    public static MemoryDatabase database() { return database; }
    public static CompanionRegistry registry() { return registry; }
    public static boolean isOperational() { return LicenseManager.operational(); }

    public static Snapshot.ClientConfig clientConfig() {
        Snapshot.ClientConfig out = new Snapshot.ClientConfig();
        out.hireCostEmeralds = config.hireCostEmeralds;
        out.hireDurationDays = config.hireDurationDays;
        out.maxHireDays = config.maxHireDays;
        out.naturalSpawn = config.naturalSpawn;
        out.llmProvider = config.llmProvider;
        out.cloudConsent = config.cloudConsent;
        out.onlineKnowledgeEnabled = config.onlineKnowledgeEnabled;
        out.autoCamp = config.autoCamp;
        out.twinEnabled = config.twinEnabled;
        return out;
    }

    private static Map<String, String> secrets = new HashMap<>();

    /** Kunci API hanya ada di server: variabel lingkungan atau config/job_mod/secrets.json. */
    private static void loadSecrets() {
        Path file = configPath().resolveSibling("secrets.json");
        secrets = new HashMap<>();
        try {
            if (Files.exists(file)) {
                JsonParser.parseString(Files.readString(file)).getAsJsonObject().entrySet()
                        .forEach(e -> secrets.put(e.getKey(), e.getValue().getAsString().trim()));
            } else {
                Files.writeString(file, "{\n  \"openai\": \"\",\n  \"gemini\": \"\",\n  \"claude\": \"\",\n  \"openrouter\": \"\"\n}\n");
            }
        } catch (IOException | RuntimeException e) { LOG.error("secrets.json tidak bisa dibaca", e); }
    }

    static String apiKey(LlmProtocol.Provider provider) {
        String env = System.getenv(switch (provider) {
            case OPENAI -> "OPENAI_API_KEY";
            case GEMINI -> "GEMINI_API_KEY";
            case CLAUDE -> "ANTHROPIC_API_KEY";
            case OPENROUTER -> "OPENROUTER_API_KEY";
            default -> "JOBMOD_API_KEY";
        });
        String key = secrets.getOrDefault(provider.name().toLowerCase(Locale.ROOT), "");
        return !key.isEmpty() || env == null ? key : env;
    }

    static CompanionEntity find(MinecraftServer server, CharacterId id) {
        CompanionRegistry.Entry entry = registry == null ? null : registry.get(id);
        if (entry == null) return null;
        for (ServerWorld world : server.getWorlds()) {
            Entity entity = world.getEntity(entry.uuid());
            if (entity instanceof CompanionEntity c && c.isAlive()) return c;
        }
        return null;
    }
    static void remember(CompanionEntity c, String type, String summary, boolean success) {
        if (database == null) return;
        database.recordEpisode(c.characterId(), type, summary, c.getWorld().getRegistryKey().getValue().getPath(),
                c.getBlockX(), c.getBlockY(), c.getBlockZ(), success, c.getWorld().getTime());
    }
    static void reward(CompanionEntity c, String skill, int xp) {
        if (database != null) database.addSkillResult(c.characterId(), skill, true, xp);
        LEVELS.remove(c.characterId() + skill);
    }
    private static final Map<String, Integer> LEVELS = new HashMap<>();
    static int level(CompanionEntity c, String skill) {
        if (database == null) return 1;
        return LEVELS.computeIfAbsent(c.characterId() + skill, k -> database.skills(c.characterId()).stream()
                .filter(s -> s.id.equals(skill)).mapToInt(s -> s.level).findFirst().orElse(1));
    }
    private record Recall(UUID player, CharacterId id, long deadline) {}
    private static final List<Recall> RECALLS = new ArrayList<>();
    private static final ChunkTicketType<ChunkPos> RECALL_TICKET =
            ChunkTicketType.create("job_mod_recall", Comparator.comparingLong(ChunkPos::toLong), 300);

    static boolean recall(ServerPlayerEntity player, CharacterId id) {
        CompanionRegistry.Entry entry = registry == null ? null : registry.get(id);
        if (entry == null) return false;
        for (ServerWorld world : player.getServer().getWorlds()) {
            if (!world.getRegistryKey().getValue().getPath().equals(entry.dimension())) continue;
            ChunkPos chunk = new ChunkPos(entry.pos());
            world.getChunkManager().addTicket(RECALL_TICKET, chunk, 2, chunk);
            RECALLS.removeIf(r -> r.id() == id);
            RECALLS.add(new Recall(player.getUuid(), id, player.getServer().getTicks() + 200L));
            return true;
        }
        return false;
    }

    private static void tickRecalls(MinecraftServer server) {
        for (var it = RECALLS.iterator(); it.hasNext(); ) {
            Recall r = it.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(r.player());
            CompanionEntity c = find(server, r.id());
            if (player != null && c != null) {
                if (c.isOwner(player)) summonTo(c, player);
                it.remove();
            } else if (player == null || server.getTicks() > r.deadline()) {
                if (player != null) player.sendMessage(Text.literal(r.id().displayName + " tidak bisa dipanggil."), true);
                it.remove();
            }
        }
    }

    static void summonTo(CompanionEntity c, ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        c.getNavigation().stop();
        if (c.getWorld() == world) c.requestTeleport(player.getX(), player.getY(), player.getZ());
        else c.teleport(world, player.getX(), player.getY(), player.getZ(), Set.of(), c.getYaw(), 0);
    }
    static Snapshot.Relation relation(ServerPlayerEntity player) {
        return database == null ? new Snapshot.Relation() : database.relation(player.getUuid());
    }
    static Snapshot.Relation trust(ServerPlayerEntity player, double delta, String incident) {
        if (database == null) return new Snapshot.Relation();
        return database.adjustTrust(player.getUuid(), delta, incident, player.getServerWorld().getTime());
    }
}