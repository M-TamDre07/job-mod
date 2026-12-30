package com.jobmod.mod;

import com.jobmod.core.Situation;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import java.util.Comparator;
import java.util.Set;

/** Pemindaian blok, entitas, inventaris, dan kondisi pemain. */
final class Senses {
    private static final Set<String> NOTABLE = Set.of("diamond_ore", "deepslate_diamond_ore", "iron_ore",
            "deepslate_iron_ore", "gold_ore", "deepslate_gold_ore", "emerald_ore", "ancient_debris");
    private Senses() {}
    static Situation scan(CompanionEntity c, ServerPlayerEntity owner) {
        ServerWorld world = (ServerWorld) c.getWorld();
        BlockPos center = c.getBlockPos();
        Situation s = new Situation();
        s.dimension = world.getRegistryKey().getValue().getPath();
        s.biome = world.getBiome(center).getKey().map(k -> k.getValue().getPath()).orElse("?");
        long time = world.getTimeOfDay() % 24000;
        s.night = time >= 13000 && time < 23000;
        s.light = world.getLightLevel(LightType.BLOCK, center);
        for (HostileEntity mob : world.getEntitiesByClass(HostileEntity.class, c.getBoundingBox().expand(16), e -> e.isAlive()))
            s.threats.add(seen(Registries.ENTITY_TYPE.getId(mob.getType()).getPath(), c, mob.getBlockPos()));
        s.threats.sort(Comparator.comparingInt(Situation.Seen::distance));
        for (BlockPos pos : BlockPos.iterate(center.add(-10, -6, -10), center.add(10, 6, 10))) {
            if (world.getFluidState(pos).isIn(FluidTags.LAVA)) {
                if (pos.getSquaredDistance(center) <= 36) s.lavaNear = true;
                continue;
            }
            if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            var state = world.getBlockState(pos);
            String id = Work.id(state);
            if (Work.isOreTag(state) || NOTABLE.contains(id) || "ancient_debris".equals(id)) {
                String registryId = Registries.BLOCK.getId(state.getBlock()).toString();
                s.resources.add(seen(registryId, c, pos));
            }
        }
        s.resources.sort(Comparator.comparingInt(Situation.Seen::distance));
        if (owner != null && owner.getWorld() == world && c.squaredDistanceTo(owner) <= 2304) {
            s.ownerNear = true; s.ownerHealth = owner.getHealth(); s.ownerMaxHealth = owner.getMaxHealth();
            s.ownerFood = owner.getHungerManager().getFoodLevel(); s.ownerAir = owner.getAir();
            s.ownerMaxAir = owner.getMaxAir(); s.ownerOnFire = owner.isOnFire();
        }
        s.health = c.getHealth(); s.maxHealth = c.getMaxHealth(); s.food = c.hunger();
        ItemStack held = c.getMainHandStack();
        if (!held.isEmpty()) {
            s.tool = Registries.ITEM.getId(held.getItem()).getPath();
            ItemStack real = c.stack(held.getItem());
            if (real.isDamageable()) s.toolDurabilityPercent = 100 * (real.getMaxDamage() - real.getDamage()) / real.getMaxDamage();
        }
        s.inventory = c.inventoryMap();
        return s;
    }
    private static Situation.Seen seen(String name, CompanionEntity c, BlockPos pos) {
        double dx = pos.getX() + 0.5 - c.getX(), dy = pos.getY() - c.getY(), dz = pos.getZ() + 0.5 - c.getZ();
        return new Situation.Seen(name, pos.getX(), pos.getY(), pos.getZ(),
                (int) Math.sqrt(dx * dx + dy * dy + dz * dz), Situation.direction(dx, dz));
    }
}