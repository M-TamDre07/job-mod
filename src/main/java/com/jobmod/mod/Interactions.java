package com.jobmod.mod;

import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

final class Interactions {
    private Interactions() {}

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