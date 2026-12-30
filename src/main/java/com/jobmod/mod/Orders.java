package com.jobmod.mod;

import com.jobmod.core.MemoryDatabase;
import com.jobmod.core.ModConfig;
import com.jobmod.core.Order;
import com.jobmod.core.Understanding;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import java.util.List;

/** Menjalankan perintah terstruktur setelah izin diperiksa. */
final class Orders {
    private Orders() {}

    static String run(CompanionEntity c, ServerPlayerEntity player, List<Order> orders) {
        if (orders.isEmpty()) return "";
        boolean social = orders.stream().allMatch(o -> o.type() == Order.Type.GREET || o.type() == Order.Type.THANKS
                || o.type() == Order.Type.STATUS || o.type() == Order.Type.CLARIFY);
        if (!social && !c.isOwner(player)) return "Aku tidak mengikuti atau menerima pekerjaan tanpa kontrak sewa aktif. Bawa emerald untuk menyewa.";
        String dim = player.getServerWorld().getRegistryKey().getValue().getPath();
        BlockPos at = player.getBlockPos();

        boolean queued = false;
        for (Order o : orders) {
            CompanionEntity.Mode mode = switch (o.type()) {
                case STOP, STAY, CAMP -> CompanionEntity.Mode.STAY;
                case FOLLOW, DEFEND -> CompanionEntity.Mode.FOLLOW;
                case WANDER -> CompanionEntity.Mode.WANDER;
                case FARM -> CompanionEntity.Mode.FARM;
                case TORCH -> CompanionEntity.Mode.TORCH;
                case COLLECT -> CompanionEntity.Mode.COLLECT;
                default -> null;
            };
            if (mode != null) { c.setMode(mode); queued = true; }
        }
        boolean cleared = queued;
        StringBuilder reply = new StringBuilder();
        for (Order o : orders) {
            Task task = switch (o.type()) {
                case COME -> Tasks.goTo(at);
                case GOTO -> Tasks.goTo(new BlockPos(o.pos()[0], o.pos()[1], o.pos()[2]));
                case CHOP -> Tasks.chop(o.count(), "");
                case MINE -> Tasks.mine(o.target(), o.count());
                case STRIP_MINE -> Tasks.stripMine(player.getHorizontalFacing(), Math.min(64, o.count()));
                case FISH -> Tasks.fish(Math.min(32, o.count()));
                case CRAFT -> new CraftTask(o.target(), o.count());
                case SMELT -> new CraftTask(smeltOutput(o.target()), o.count());
                case CAMP -> new CampTask();
                case PACK_CAMP -> new PackTask();
                case HORSE -> new HorseTask();
                default -> null;
            };
            if (task != null) {
                if (!cleared) { c.clearTasks(); cleared = true; }
                c.queue(task);
                if (Services.database() != null && isPreferenceWorthy(o.type())) {
                    Services.database().recordPreference(player.getUuid(),
                            "activity." + o.type().name().toLowerCase(java.util.Locale.ROOT),
                            1, player.getServerWorld().getTime());
                }
                reply.append(reply.isEmpty() ? "Oke, aku " : ", lalu ").append(task.describe());
                continue;
            }
            switch (o.type()) {
                case REMEMBER -> {
                    if (Services.database() == null) return "Memoriku sedang tidak bisa dipakai.";
                    c.wave();
                    Services.database().saveNote(player.getUuid(), new MemoryDatabase.Note("catatan", o.target(), dim,
                            at.getX(), at.getY(), at.getZ()));
                    reply.append("Sudah kuingat: ").append(o.target()).append('.');
                }
                case RECALL -> {
                    if (Services.database() == null) break;
                    var found = Services.database().searchNotes(player.getUuid(), o.target(), 3);
                    if (!found.isEmpty()) reply.append("Seingatku: ")
                            .append(String.join("; ", found.stream().map(MemoryDatabase.Note::line).toList())).append('.');
                }
                case PROTECT -> {
                    int radius = Math.min(64, o.count());
                    Services.config().protectedZones.add(new ModConfig.Zone(dim, at.getX(), at.getY(), at.getZ(), radius));
                    Services.saveConfig();
                    reply.append("Area radius ").append(radius).append(" blok di sini tidak akan kuubah.");
                }
                case UNPROTECT -> {
                    if (!ServerNet.canConfigure(player)) return "Hanya operator yang boleh membuka perlindungan.";
                    Services.config().protectedZones.removeIf(z -> z.contains(dim, at.getX(), at.getY(), at.getZ()));
                    Services.saveConfig(); reply.append("Perlindungan di sini dibuka.");
                }
                case PERSONA -> {
                    if (c.characterId() == com.jobmod.core.CharacterId.JOB) Services.config().personalityJob = o.target();
                    else Services.config().personalityTaska = o.target();
                    Services.saveConfig(); reply.append("Baik, sekarang aku ").append(o.target()).append('.');
                }
                case STATUS -> {
                    c.getLookControl().lookAt(player, 30, 30);
                    reply.append(String.format("Darahku %.0f/%.0f, lapar %d/20, sedang %s.", c.getHealth(),
                            c.getMaxHealth(), c.hunger(), c.activity().trim()));
                }
                case GREET -> { c.wave(); reply.append("Halo, ").append(player.getGameProfile().getName()).append('!'); }
                case THANKS -> {
                    c.wave();
                    player.getServerWorld().spawnParticles(ParticleTypes.HEART, c.getX(), c.getY() + 2.2, c.getZ(),
                            5, 0.3, 0.2, 0.3, 0);
                    reply.append("Sama-sama!");
                }
                case CLARIFY -> reply.append(o.target());
                case TEACH -> {
                    String[] parts = o.target().split("\\t", 2);
                    var meaning = Understanding.interpret(parts[1]);
                    if (Services.database() == null || parts[0].isEmpty() || meaning.isEmpty()
                            || meaning.get(0).type() == Order.Type.TEACH || meaning.get(0).type() == Order.Type.CLARIFY) {
                        reply.append("Aku belum paham arti \"").append(parts[1]).append("\", jadi belum kusimpan.");
                    } else {
                        Services.database().saveAlias(player.getUuid(), parts[0], parts[1]);
                        reply.append("Paham. Kalau kamu bilang \"").append(parts[0]).append("\", artinya ")
                                .append(parts[1]).append('.');
                    }
                }
                case HABIT -> {
                    var habits = Services.database() == null ? List.<String>of() : Services.database().habits(player.getUuid(), 3);
                    reply.append(habits.isEmpty() ? "Aku belum cukup lama memperhatikanmu."
                            : "Yang sering kulihat: " + String.join("; ", habits) + ".");
                }
                case STOP -> reply.append("Berhenti.");
                case STAY -> reply.append("Aku tunggu di sini.");
                case FOLLOW, DEFEND -> reply.append("Aku ikut dan menjagamu.");
                case WANDER -> reply.append("Aku jalan-jalan dulu.");
                case FARM -> reply.append("Aku urus ladangnya.");
                case TORCH -> reply.append("Aku pasang obor.");
                case COLLECT -> reply.append("Aku kumpulkan barangnya.");
                default -> { }
            }
        }
        return reply.toString();
    }

    private static boolean isPreferenceWorthy(Order.Type type) {
        return switch (type) {
            case CHOP, MINE, FARM, CRAFT, SMELT, FISH, CAMP, HORSE -> true;
            default -> false;
        };
    }

    private static String smeltOutput(String name) {
        return switch (name) {
            case "iron", "raw_iron", "iron_ore" -> "iron_ingot";
            case "gold", "raw_gold", "gold_ore" -> "gold_ingot";
            case "copper", "raw_copper", "copper_ore" -> "copper_ingot";
            case "sand" -> "glass";
            case "cobblestone" -> "stone";
            case "beef" -> "cooked_beef";
            case "porkchop" -> "cooked_porkchop";
            case "chicken" -> "cooked_chicken";
            case "mutton" -> "cooked_mutton";
            case "cod" -> "cooked_cod";
            case "salmon" -> "cooked_salmon";
            case "potato" -> "baked_potato";
            default -> name;
        };
    }
}