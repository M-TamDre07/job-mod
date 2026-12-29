package com.jobmod.mod;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

final class Interactions {
    private Interactions() {}

    /** Klik kanan: beri hadiah, buka ransel (jongkok), atau buka menu. */
    static void use(CompanionEntity c, ServerPlayerEntity player) {
        String name = c.characterId().displayName;
        if (c.owner() == null && !"HOSTILE".equals(Services.relation(player).state)) {
            c.setOwner(player);
            Services.remember(c, "teman", "Berteman dengan " + c.ownerName(), true);
            player.sendMessage(Text.literal(name + " sekarang temanmu."), true);
        }
        ItemStack held = player.getMainHandStack();
        if (held.isOf(Items.EMERALD) || held.isFood()) {
            long now = c.getWorld().getTime();
            if (now - c.lastGiftTick < 1200) {
                player.sendMessage(Text.literal(name + " baru saja menerima hadiah. Coba lagi nanti."), true);
                return;
            }
            c.lastGiftTick = now;
            if (held.isFood()) c.feed(held.getItem().getFoodComponent().getHunger());
            if (!player.isCreative()) held.decrement(1);
            Services.trust(player, 4, "Memberi hadiah");
            c.heal(4); c.wave();
            player.getServerWorld().spawnParticles(ParticleTypes.HEART, c.getX(), c.getY() + 2.2, c.getZ(), 6, 0.3, 0.2, 0.3, 0);
            Services.remember(c, "hadiah", "Menerima hadiah dari " + player.getGameProfile().getName(), true);
            player.sendMessage(Text.literal(name + ": Terima kasih!"), true);
        } else if (player.isSneaking()) ServerNet.openBackpack(c, player);
        else ServerNet.sendSnapshot(player, c.characterId(), true, "");
    }
}