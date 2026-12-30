package com.jobmod.mod;

import com.jobmod.core.CharacterId;
import com.jobmod.core.MemoryDatabase;
import com.jobmod.core.Situation;
import com.jobmod.core.ThreatAssessment;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.block.CropBlock;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Peringatan, memori otomatis (bahaya, temuan, isi peti), dan perintah lewat obrolan game. */
final class Watcher {
    private static final Pattern ADDRESSED = Pattern.compile("(?i)^(job|taska|kalian)[\\s,:]+(.+)$");
    private static final Map<String, Long> COOLDOWN = new HashMap<>();
    private static final Map<UUID, Opened> OPENED = new HashMap<>();
    private static final Set<CharacterId> AUTO_CAMP = EnumSet.noneOf(CharacterId.class);
    private record Opened(String dimension, BlockPos pos, int tick) {}
    private Watcher() {}
    static void reset() { COOLDOWN.clear(); OPENED.clear(); AUTO_CAMP.clear(); }

    static void register() {
        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            Matcher m = ADDRESSED.matcher(message.getContent().getString().trim());
            if (!m.matches()) return;
            sender.getServer().execute(() -> {
                for (CharacterId id : CharacterId.values()) {
                    if (id == CharacterId.TASKA && !Services.config().twinEnabled) continue;
                    if (m.group(1).equalsIgnoreCase("kalian") || m.group(1).equalsIgnoreCase(id.key())) Brain.say(sender, id, m.group(2));
                }
            });
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.isClient && player instanceof ServerPlayerEntity p && !p.isSpectator()) {
                BlockEntity be = world.getBlockEntity(hit.getBlockPos());
                if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) {
                    OPENED.put(p.getUuid(), new Opened(world.getRegistryKey().getValue().getPath(),
                            hit.getBlockPos().toImmutable(), p.getServer().getTicks()));
                }
            }
            return ActionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(Watcher::tick);
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world.isClient || Services.database() == null || player.getServer() == null) return;
            CompanionEntity job = Services.find(player.getServer(), CharacterId.JOB);
            if (job == null || !job.isOwner(player)) return;
            String id = Work.id(state);
            if (id.endsWith("_ore")) {
                Services.database().observe(player.getUuid(), "MINING_Y",
                        "menambang " + id.replace("deepslate_", "") + " di sekitar Y " + Math.round(pos.getY() / 8.0f) * 8,
                        world.getTime());
            } else if (state.getBlock() instanceof CropBlock) Services.database().observe(player.getUuid(), "FARM_CROP", "memanen " + id, world.getTime());
        });
    }

    private static void tick(MinecraftServer server) {
        if (Services.database() == null || Services.registry() == null) return;
        if (server.getTicks() % 10 == 0) rememberChests(server);
        if (server.getTicks() % 10 == 0) {
            for (CharacterId id : CharacterId.values()) {
                CompanionEntity c = Services.find(server, id);
                ServerPlayerEntity owner = c == null || c.owner() == null ? null : server.getPlayerManager().getPlayer(c.owner());
                if (owner != null) ServerNet.sendStatus(owner, c);
            }
        }
        if (server.getTicks() % 40 != 0) return;
        for (CharacterId id : CharacterId.values()) {
            CompanionEntity c = Services.find(server, id);
            if (c == null || c.owner() == null) continue;
            ServerPlayerEntity owner = server.getPlayerManager().getPlayer(c.owner());
            if (owner == null || owner.getWorld() != c.getWorld() || c.squaredDistanceTo(owner) > 2304) continue;
            camping(c, owner);
            Situation s = Senses.scan(c, owner);
            int closestThreat = s.threats.isEmpty() ? Integer.MAX_VALUE : s.threats.get(0).distance();
            double companionHealthRatio = c.getMaxHealth() <= 0 ? 0.0 : c.getHealth() / c.getMaxHealth();
            double ownerHealthRatio = s.ownerMaxHealth <= 0 ? 0.0 : s.ownerHealth / s.ownerMaxHealth;
            boolean routeToOwner = s.ownerNear && c.getNavigation().findPathTo(owner, 0) != null;
            ThreatAssessment.Decision risk = ThreatAssessment.evaluate(new ThreatAssessment.Observation(
                    s.threats.size(), closestThreat, companionHealthRatio, s.lavaNear, c.isOnFire(),
                    s.ownerNear, ownerHealthRatio, s.ownerOnFire, routeToOwner));
            switch (risk.response()) {
                case RETREAT_TO_OWNER -> {
                    if (ready(server, "retreat-" + id, 400)) {
                        c.retreatToOwner(200);
                        c.say("Aku menghentikan pekerjaan dan menyusulmu dulu agar tetap aman.");
                    }
                }
                case HOLD_POSITION -> {
                    if (ready(server, "safety-hold-" + id, 400)) {
                        c.holdPositionForSafety(160);
                        c.say("Aku berhenti bekerja sementara karena kondisi sekitar terlalu berbahaya.");
                    }
                }
                case WARN_OWNER -> {
                    if (Services.config().warnings && ready(server, "risk-" + id, 1200)) {
                        c.say("Perlu diperhatikan: " + risk.reason() + ".");
                    }
                }
                case CONTINUE -> { }
            }
            if (Services.config().warnings) for (Situation.Alert alert : s.alerts()) {
                int wait = alert.key().equals("creeper") || alert.key().equals("sekarat") ? 200 : 1200;
                if (ready(server, id + alert.key(), wait)) c.say(alert.message());
            }
            if (s.threats.size() >= 4) {
                String name = s.threats.get(0).name();
                Services.database().saveNote(owner.getUuid(), new MemoryDatabase.Note("bahaya",
                        "banyak musuh (" + name + ") di sini", s.dimension,
                        c.getBlockX() & ~15, c.getBlockY() & ~15, c.getBlockZ() & ~15));
            }
            for (Situation.Seen r : s.resources.stream().limit(3).toList()) {
                if (!r.name().contains("diamond") && !r.name().equals("ancient_debris")) continue;
                if (ready(server, "temuan" + r.x() + "," + r.y() + "," + r.z(), 72000)) {
                    Services.database().saveNote(owner.getUuid(), new MemoryDatabase.Note("temuan",
                            "terlihat " + r.name(), s.dimension, r.x(), r.y(), r.z()));
                    c.say("Aku melihat " + r.name() + " di " + r.direction() + ", " + r.distance() + " blok.");
                }
            }
        }
    }

    private static void camping(CompanionEntity c, ServerPlayerEntity owner) {
        if (!Services.config().autoCamp || c.hasTasks() || c.inCombat()) return;
        long time = c.getWorld().getTimeOfDay() % 24000;
        boolean night = time >= 13000 && time < 22000;
        if (c.mode() == CompanionEntity.Mode.WANDER && night && !c.hasCamp() && CampTask.coverCount(c) >= 14
                && ready(c.getServer(), "kemah" + c.characterId(), 6000)) {
            c.setMode(CompanionEntity.Mode.STAY); c.queue(new CampTask()); AUTO_CAMP.add(c.characterId());
            c.say("Sudah malam, aku pasang kemah dulu.");
        } else if (AUTO_CAMP.contains(c.characterId()) && c.hasCamp() && !night && c.mode() == CompanionEntity.Mode.STAY) {
            AUTO_CAMP.remove(c.characterId()); c.setMode(CompanionEntity.Mode.WANDER); c.queue(new PackTask());
            c.say("Sudah pagi, kubongkar kemahnya.");
        } else if (c.hasCamp() && c.mode() == CompanionEntity.Mode.FOLLOW && c.camp().isWithinDistance(c.getBlockPos(), 16)
                && ready(c.getServer(), "bongkar" + c.characterId(), 600)) {
            c.queue(new PackTask()); c.say("Aku bongkar kemah dulu, lalu menyusul.");
        }
    }
    private static boolean ready(MinecraftServer server, String key, int wait) {
        Long last = COOLDOWN.get(key);
        if (last != null && server.getTicks() - last < wait) return false;
        COOLDOWN.put(key, (long) server.getTicks());
        return true;
    }

    private static void rememberChests(MinecraftServer server) {
        for (var it = OPENED.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            Opened o = entry.getValue();
            if (player == null) { it.remove(); continue; }
            if (player.currentScreenHandler != player.playerScreenHandler || server.getTicks() - o.tick() < 10) continue;
            it.remove();
            boolean witnessed = Arrays.stream(CharacterId.values()).map(id -> Services.find(server, id))
                    .anyMatch(c -> c != null && c.isOwner(player) && c.getWorld() == player.getWorld()
                            && c.getBlockPos().isWithinDistance(o.pos(), 32));
            if (!witnessed || !(player.getServerWorld().getBlockEntity(o.pos()) instanceof Inventory chest)) continue;
            Map<String, Integer> contents = new HashMap<>();
            for (int i = 0; i < chest.size(); i++) {
                ItemStack stack = chest.getStack(i);
                if (!stack.isEmpty()) contents.merge(Registries.ITEM.getId(stack.getItem()).getPath(), stack.getCount(), Integer::sum);
            }
            String summary = contents.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(8)
                    .map(e -> e.getKey() + " x" + e.getValue()).reduce((a, b) -> a + ", " + b).orElse("kosong");
            Services.database().saveNote(player.getUuid(), new MemoryDatabase.Note("peti", "peti berisi " + summary,
                    o.dimension(), o.pos().getX(), o.pos().getY(), o.pos().getZ()));
        }
    }
}