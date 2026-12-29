package com.jobmod.mod;

import net.minecraft.entity.passive.HorseEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import java.util.Comparator;
import java.util.List;

/** Menjinakkan kuda liar. Kuda milik orang, bernama, terikat, atau di kandang tidak diambil. */
final class HorseTask implements Task {
    private static final List<Item> FOOD = List.of(Items.SUGAR, Items.WHEAT, Items.APPLE);
    private final Travel travel = new Travel();
    private HorseEntity horse;
    private int tries, wait;
    @Override public String describe() { return "menjinakkan kuda"; }
    @Override public NbtCompound save() { return Task.data("horse"); }

    static boolean wild(ServerWorld world, HorseEntity h) {
        return h.isAlive() && !h.isBaby() && !h.isTame() && !h.isLeashed() && !h.hasCustomName() && !h.hasPassengers()
                && !Work.builtNearby(world, h.getBlockPos(), 5);
    }

    @Override
    public boolean tick(CompanionEntity c, ServerWorld world) {
        if (c.owner() == null) throw new TaskFailed("Aku perlu teman dulu");
        if (horse == null || !wild(world, horse)) {
            horse = world.getEntitiesByClass(HorseEntity.class, c.getBoundingBox().expand(24), h -> wild(world, h))
                    .stream().min(Comparator.comparingDouble(c::squaredDistanceTo))
                    .orElseThrow(() -> new TaskFailed("Tidak ada kuda liar di dekat sini"));
        }
        BlockPos at = horse.getBlockPos();
        if (!travel.reach(c, world, at, 2.2, false)) return false;
        c.getLookControl().lookAt(horse, 30, 30);
        if (++wait < 30) return false;
        wait = 0; c.swingHand(Hand.MAIN_HAND);
        boolean fed = FOOD.stream().anyMatch(food -> c.take(food, 1) == 1);
        tries++;
        if (c.getRandom().nextInt(fed ? 3 : 8) != 0 && tries < 10) {
            world.spawnParticles(ParticleTypes.SMOKE, horse.getX(), horse.getY() + 1.6, horse.getZ(), 6, 0.3, 0.2, 0.3, 0);
            return false;
        }
        horse.setTame(true); horse.setOwnerUuid(c.owner());
        horse.setCustomName(Text.literal("Kuda " + c.characterId().displayName));
        if (c.take(Items.SADDLE, 1) == 1) horse.saddle(SoundCategory.NEUTRAL);
        ItemStack armor = c.stack(Items.IRON_HORSE_ARMOR);
        if (!armor.isEmpty() && horse.getStackReference(401).set(armor.copyWithCount(1))) c.take(Items.IRON_HORSE_ARMOR, 1);
        world.spawnParticles(ParticleTypes.HEART, horse.getX(), horse.getY() + 1.8, horse.getZ(), 8, 0.4, 0.3, 0.4, 0);
        c.adopt(horse.getUuid()); Services.reward(c, "horse_management", 15);
        return true;
    }
}