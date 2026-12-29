package com.jobmod.mod;

import com.jobmod.core.CharacterId;
import com.jobmod.core.EncounterProbabilityManager;
import com.jobmod.core.EncounterProbabilityManager.DimensionKind;
import com.jobmod.core.EncounterProbabilityManager.EncounterType;
import com.jobmod.core.EncounterProbabilityManager.OverworldZone;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import java.util.List;
import java.util.Random;

/** Perjumpaan alami dan perintah /jobmod. */
public final class Spawner {
    private static final EncounterProbabilityManager ENCOUNTERS = new EncounterProbabilityManager();
    private static final Random RANDOM = new Random();
    private static int nextAttempt;
    private Spawner() {}

    static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> nextAttempt = server.getTicks() + 1200);
        ServerTickEvents.END_SERVER_TICK.register(Spawner::tick);
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(
                CommandManager.literal("jobmod")
                        .then(CommandManager.literal("menu").executes(ctx -> {
                            ServerNet.sendSnapshot(ctx.getSource().getPlayerOrThrow(), CharacterId.JOB, true, "");
                            return 1;
                        }))
                        .then(CommandManager.literal("panggil").requires(s -> s.hasPermissionLevel(2))
                                .then(CommandManager.literal("job").executes(ctx -> summon(ctx, CharacterId.JOB)))
                                .then(CommandManager.literal("taska").executes(ctx -> summon(ctx, CharacterId.TASKA))))));
    }

    private static int summon(CommandContext<ServerCommandSource> ctx, CharacterId id) throws CommandSyntaxException {
        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
        if (!Services.isOperational()) {
            ctx.getSource().sendFeedback(() -> Text.literal("Job Mod tidak aktif: lisensi server belum valid."), false);
            return 0;
        }
        if (id == CharacterId.TASKA && !Services.config().twinEnabled) {
            ctx.getSource().sendFeedback(() -> Text.literal("Taska nonaktif (twin_enabled=false di config.json)."), false);
            return 0;
        }
        boolean done = Services.registry() != null && Services.registry().get(id) == null
                && spawnNear(player.getServerWorld(), player.getBlockPos(), id);
        ctx.getSource().sendFeedback(() -> Text.literal(done ? id.displayName + " muncul."
                : id.displayName + " sudah ada di dunia ini, atau tidak ada tempat kosong."), false);
        return done ? 1 : 0;
    }

    private static void tick(MinecraftServer server) {
        if (!Services.isOperational() || !Services.config().naturalSpawn || Services.registry() == null
                || server.getTicks() < nextAttempt) return;
        nextAttempt = server.getTicks() + Services.config().spawnCooldownSeconds * 20;
        List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList();
        if (players.isEmpty()) return;
        ServerPlayerEntity player = players.get(RANDOM.nextInt(players.size()));
        ServerWorld world = player.getServerWorld();
        DimensionKind dimension = world.getRegistryKey() == World.NETHER ? DimensionKind.NETHER
                : world.getRegistryKey() == World.END ? DimensionKind.THE_END : DimensionKind.OVERWORLD;
        EncounterType roll = ENCOUNTERS.rollEncounter(Services.config(), dimension, zone(world, player.getBlockPos()), RANDOM);
        for (CharacterId id : CharacterId.values()) {
            boolean allowed = id == CharacterId.JOB || Services.config().twinEnabled;
            boolean rolled = Services.config().twinEnabled ? ENCOUNTERS.includes(roll, id) : roll != EncounterType.NONE;
            if (allowed && rolled && Services.registry().get(id) == null) spawnNear(world, player.getBlockPos(), id);
        }
    }

    private static OverworldZone zone(ServerWorld world, BlockPos pos) {
        if (world.isNearOccupiedPointOfInterest(pos)) return OverworldZone.VILLAGE;
        boolean campfire = BlockPos.findClosest(pos, 12, 4, p -> world.getBlockState(p).isOf(Blocks.CAMPFIRE)).isPresent();
        return campfire ? OverworldZone.CAMPSITE : OverworldZone.WILDERNESS;
    }

    private static boolean spawnNear(ServerWorld world, BlockPos center, CharacterId id) {
        EntityType<CompanionEntity> type = id == CharacterId.JOB ? ModContent.JOB : ModContent.TASKA;
        for (int attempt = 0; attempt < 40; attempt++) {
            BlockPos column = center.add(RANDOM.nextInt(13) - 6, 0, RANDOM.nextInt(13) - 6);
            for (int dy = 4; dy >= -6; dy--) {
                BlockPos pos = column.up(dy);
                if (!world.getBlockState(pos.down()).isSolidBlock(world, pos.down())
                        || !world.getBlockState(pos).isAir() || !world.getBlockState(pos.up()).isAir()) continue;
                CompanionEntity entity = type.create(world);
                if (entity == null) return false;
                entity.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, RANDOM.nextFloat() * 360, 0);
                entity.setCustomName(Text.literal(id.displayName));
                entity.setCustomNameVisible(true);
                if (!world.spawnEntity(entity)) return false;
                Services.registry().update(entity, world);
                Services.remember(entity, "muncul", id.displayName + " tiba di dunia", true);
                return true;
            }
        }
        return false;
    }
}