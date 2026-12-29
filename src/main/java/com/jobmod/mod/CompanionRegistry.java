package com.jobmod.mod;

import com.jobmod.core.CharacterId;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/** Satu Job dan satu Taska per dunia, beserta posisi terakhirnya. */
public final class CompanionRegistry extends PersistentState {
    public record Entry(UUID uuid, String dimension, BlockPos pos) {}

    private final Map<CharacterId, Entry> entries = new EnumMap<>(CharacterId.class);
    private final Map<CharacterId, Integer> activeEntityIds = new EnumMap<>(CharacterId.class);
    private UUID worldIdentity = UUID.randomUUID();

    public static CompanionRegistry fromNbt(NbtCompound nbt) {
        CompanionRegistry registry = new CompanionRegistry();
        if (nbt.containsUuid("world_identity")) registry.worldIdentity = nbt.getUuid("world_identity");
        for (CharacterId id : CharacterId.values()) {
            if (!nbt.contains(id.key())) continue;
            NbtCompound e = nbt.getCompound(id.key());
            registry.entries.put(id, new Entry(e.getUuid("uuid"), e.getString("dim"), BlockPos.fromLong(e.getLong("pos"))));
        }
        return registry;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        nbt.putUuid("world_identity", worldIdentity);
        entries.forEach((id, entry) -> {
            NbtCompound e = new NbtCompound();
            e.putUuid("uuid", entry.uuid());
            e.putString("dim", entry.dimension());
            e.putLong("pos", entry.pos().asLong());
            nbt.put(id.key(), e);
        });
        return nbt;
    }

    public Entry get(CharacterId id) { return entries.get(id); }
    public UUID worldIdentity() { return worldIdentity; }

    /** Menolak entitas yang dipindahkan dari save lain atau menduplikasi identitas Job/Taska. */
    public boolean claim(CompanionEntity entity) {
        if (!entity.bindWorldIdentity(worldIdentity)) return false;
        CharacterId id = entity.characterId();
        Integer activeId = activeEntityIds.putIfAbsent(id, entity.getId());
        if (activeId != null && activeId != entity.getId()) return false;
        Entry entry = entries.get(id);
        if (entry == null) {
            update(entity, (ServerWorld) entity.getWorld());
            return true;
        }
        if (entry.uuid().equals(entity.getUuid())) return true;
        activeEntityIds.remove(id, entity.getId());
        return false;
    }

    /** Lepas klaim runtime ketika entitas keluar dari chunk, tanpa menghapus identitas persisten. */
    public void releaseRuntime(CompanionEntity entity) {
        activeEntityIds.remove(entity.characterId(), entity.getId());
    }

    public void update(CompanionEntity entity, ServerWorld world) {
        entries.put(entity.characterId(), new Entry(entity.getUuid(),
                world.getRegistryKey().getValue().getPath(), entity.getBlockPos().toImmutable()));
        markDirty();
    }

    public void release(CompanionEntity entity) {
        CharacterId id = entity.characterId();
        Integer activeId = activeEntityIds.get(id);
        if (activeId == null || activeId != entity.getId()) return;
        activeEntityIds.remove(id, entity.getId());
        Entry entry = entries.get(id);
        if (entry != null && entry.uuid().equals(entity.getUuid())) {
            entries.remove(id);
            markDirty();
        }
    }
}