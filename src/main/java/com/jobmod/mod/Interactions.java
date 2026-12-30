package com.jobmod.mod;

import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import net.minecraft.particle.ParticleTypes;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

final class Interactions {
    private static final Map<UUID, Long> GIFT_COOLDOWN = new HashMap<>();
    private static final int GIFT_COOLDOWN_TICKS = 600;

    private Interactions() {}

    /**
     * A simple, explicit food gift. The companion accepts only safe food without
     * status effects, stores one item, and records a preference event on the server.
     */
    private static boolean tryFoodGift(CompanionEntity c, ServerPlayerEntity player) {
        if (c.owner() != null && !c.owner().equals(player.getUuid())) return false;
        ItemStack offered = player.getMainHandStack();
        if (offered.isEmpty()) return false;
        var food = offered.getItem().getFoodComponent();
        if (food == null || !food.getStatusEffects().isEmpty()) return false;

        long now = player.getServerWorld().getTime();
        Long last = GIFT_COOLDOWN.get(player.getUuid());
        if (last != null && now - last >= 0 && now - last < GIFT_COOLDOWN_TICKS) {
            player.sendMessage(Text.literal("Aku masih menyimpan hadiah makananmu. Nanti kita coba lagi."), true);
            return true;
        }

        ItemStack gift = offered.copy();
        gift.setCount(1);
        ItemStack remainder = c.backpack().addStack(gift);
        if (!remainder.isEmpty()) {
            player.sendMessage(Text.literal("Ranselku penuh, jadi aku belum bisa menerima makanan itu."), true);
            return true;
        }

        offered.decrement(1);
        player.getInventory().markDirty();
        GIFT_COOLDOWN.put(player.getUuid(), now);
        String itemId = net.minecraft.registry.Registries.ITEM.getId(gift.getItem()).toString();
        Services.trust(player, 1, "Memberi hadiah makanan: " + itemId);
        if (Services.database() != null) {
            Services.database().recordPreference(player.getUuid(), "gift.food." + itemId.replace(':', '.'), 1, now);
        }
        player.getServerWorld().spawnParticles(ParticleTypes.HEART,
                c.getX(), c.getY() + 2.0, c.getZ(), 3, 0.25, 0.25, 0.25, 0);
        player.sendMessage(Text.literal(c.characterId().displayName + " menerima " + itemId + " dan mengingat pemberianmu."), true);
        return true;
    }

    /** Klik kanan membuka menu, membayar sewa, memperpanjang, atau membuka ransel pemilik aktif. */
    static void use(CompanionEntity c, ServerPlayerEntity player) {
        String name = c.characterId().displayName;
        if (!Services.isOperational()) {
            player.sendMessage(Text.literal("Job Mod tidak aktif: lisensi server belum valid."), true);
            return;
        }
        if (c.isLeaving()) {
            player.sendMessage(Text.literal(name + " sedang berpamitan."), true);
            return;
        }
        if (tryFoodGift(c, player)) return;

        if (c.hasActiveHire()) {
            if (!c.isOwner(player)) {
                player.sendMessage(Text.literal(name + " sedang disewa oleh pemain lain."), true);
                return;
            }
            if (player.getMainHandStack().isOf(Items.EMERALD)) {
                player.sendMessage(Text.literal(HireService.hire(c, player)), true);
                ServerNet.sendSnapshot(player, c.characterId(), false, "");
            } else if (player.isSneaking()) {
                ServerNet.openBackpack(c, player);
            } else {
                ServerNet.sendSnapshot(player, c.characterId(), true, "");
            }
            return;
        }

        if (c.owner() != null) {
            player.sendMessage(Text.literal(name + " sedang menyelesaikan perpisahannya."), true);
            return;
        }
        if (player.getMainHandStack().isOf(Items.EMERALD)) {
            player.sendMessage(Text.literal(HireService.hire(c, player)), true);
            ServerNet.sendSnapshot(player, c.characterId(), true, "");
        } else {
            ServerNet.sendSnapshot(player, c.characterId(), true,
                    "Aku bekerja dengan kontrak: " + Services.config().hireCostEmeralds + " emerald untuk "
                            + Services.config().hireDurationDays + " hari Minecraft. Bawa emerald untuk menyewa.");
        }
    }
}