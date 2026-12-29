package com.jobmod.mod;

import com.jobmod.core.HireContract;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;

/** Semua transaksi sewa dilakukan di server setelah saldo dan hak pemilik diperiksa. */
final class HireService {
    private HireService() {}

    static String hire(CompanionEntity companion, ServerPlayerEntity player) {
        if (!Services.isOperational()) return "Job Mod belum memiliki lisensi server yang valid.";
        if (companion.isLeaving()) return "Aku sedang berpamitan.";

        long now = companion.getWorld().getTime();
        if (!companion.canTransactHire(now)) return "Tunggu sebentar sebelum transaksi berikutnya.";

        boolean renewal = companion.hasActiveHire();
        if (renewal && !companion.isOwner(player)) return "Aku sedang disewa oleh pemain lain.";
        if (!renewal && companion.owner() != null) return "Aku sedang berpamitan setelah kontrak sebelumnya.";

        int cost = Services.config().hireCostEmeralds;
        int days = Services.config().hireDurationDays;
        int maxDays = Services.config().maxHireDays;
        long expiry = HireContract.extendExpiry(now, renewal ? companion.hireExpiresAt() : 0L, days, maxDays);
        if (renewal && expiry <= companion.hireExpiresAt()) {
            return "Kontrak sudah mencapai batas " + maxDays + " hari. Tidak ada emerald yang diambil.";
        }
        if (!player.isCreative() && player.getInventory().count(Items.EMERALD) < cost) {
            return "Biaya sewa " + cost + " emerald untuk " + days + " hari Minecraft. Emerald-mu belum cukup.";
        }

        if (!player.isCreative() && !debitEmeralds(player, cost)) {
            return "Pembayaran gagal. Emerald tidak jadi diambil.";
        }

        if (renewal) companion.extendHire(expiry);
        else companion.startHire(player, expiry);
        companion.markHireTransaction(now);
        Services.remember(companion, "kontrak", renewal ? "Kontrak sewa diperpanjang" : "Kontrak sewa dimulai", true);

        long remaining = Math.max(0, expiry - now);
        long remainingDays = (remaining + HireContract.TICKS_PER_MINECRAFT_DAY - 1)
                / HireContract.TICKS_PER_MINECRAFT_DAY;
        return (renewal ? "Kontrak diperpanjang." : "Kontrak aktif. Aku akan mengikutimu.")
                + " Sisa kontrak: " + remainingDays + " hari Minecraft.";
    }

    private static boolean debitEmeralds(ServerPlayerEntity player, int amount) {
        if (player.getInventory().count(Items.EMERALD) < amount) return false;
        int remaining = amount;
        for (int slot = 0; slot < player.getInventory().size() && remaining > 0; slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            if (!stack.isOf(Items.EMERALD)) continue;
            int taken = Math.min(remaining, stack.getCount());
            stack.decrement(taken);
            remaining -= taken;
        }
        player.getInventory().markDirty();
        return remaining == 0;
    }
}