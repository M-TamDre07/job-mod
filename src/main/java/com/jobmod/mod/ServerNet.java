package com.jobmod.mod;

import com.google.gson.Gson;
import com.jobmod.core.CharacterId;
import com.jobmod.core.RateLimiter;
import com.jobmod.core.Situation;
import com.jobmod.core.Snapshot;
import com.jobmod.core.Trades;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Semua aksi dari GUI divalidasi di sini (server yang berkuasa). */
public final class ServerNet {
    public static final Identifier ACTION = JobMod.id("action");
    public static final Identifier SNAPSHOT = JobMod.id("snapshot");
    public static final Identifier SPEECH = JobMod.id("speech");
    public static final int MAX_JSON = 262_144;
    public static final Identifier STATUS = JobMod.id("status");
    private static final Gson GSON = new Gson();
    private static final RateLimiter PACKETS = new RateLimiter(12, 6);
    private static final RateLimiter TRUST = new RateLimiter(2, 1.0 / 60);
    private ServerNet() {}

    record Status(String name, float health, float maxHealth, int hunger, String activity, int distance, String direction) {}

    static void sendStatus(ServerPlayerEntity player, CompanionEntity c) {
        double dx = c.getX() - player.getX(), dz = c.getZ() - player.getZ();
        boolean here = c.getWorld() == player.getWorld();
        Status status = new Status(c.characterId().displayName, c.getHealth(), c.getMaxHealth(), c.hunger(),
                c.activity(), here ? (int) Math.sqrt(dx * dx + dz * dz) : -1,
                here ? Situation.direction(dx, dz) : c.getWorld().getRegistryKey().getValue().getPath());
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(GSON.toJson(status), 2000);
        ServerPlayNetworking.send(player, STATUS, buf);
    }

    static void register() {
        ServerPlayNetworking.registerGlobalReceiver(ACTION, (server, player, handler, buf, sender) -> {
            String action = buf.readString(32);
            CharacterId id = CharacterId.parse(buf.readString(16));
            String arg = buf.readString(600);
            server.execute(() -> {
                if (!PACKETS.allow(player.getUuidAsString(), System.currentTimeMillis())) return;
                handle(player, Services.config().twinEnabled ? id : CharacterId.JOB, action, arg);
            });
        });
    }
    static boolean canConfigure(ServerPlayerEntity player) {
        return player.hasPermissionLevel(2) || player.getServer().isHost(player.getGameProfile());
    }
    private static boolean near(CompanionEntity c, PlayerEntity player) {
        return c.isAlive() && c.getWorld() == player.getWorld() && c.squaredDistanceTo(player) <= 64;
    }
    private static void handle(ServerPlayerEntity player, CharacterId id, String action, String arg) {
        if (!Services.isOperational() && !action.equals("sync")) {
            sendSnapshot(player, id, false, "Job Mod tidak aktif: lisensi server belum valid.");
            return;
        }
        switch (action) {
            case "sync" -> sendSnapshot(player, id, arg.equals("open"), "");
            case "chat" -> Brain.say(player, id, arg);
            case "config" -> configure(player, id, arg);
            case "mode", "come", "backpack", "trade", "hire" -> companionAction(player, id, action, arg);
            default -> { }
        }
    }
    private static void configure(ServerPlayerEntity player, CharacterId id, String arg) {
        if (!canConfigure(player)) {
            sendSnapshot(player, id, false, "Hanya operator yang boleh mengubah pengaturan.");
            return;
        }
        String[] parts = arg.split(":");
        if (parts.length != 2) return;
        try { Services.config().adjust(parts[0], Integer.parseInt(parts[1])); }
        catch (NumberFormatException e) { return; }
        Services.saveConfig();
        sendSnapshot(player, id, false, "Pengaturan disimpan.");
    }
    private static void companionAction(ServerPlayerEntity player, CharacterId id, String action, String arg) {
        CompanionEntity c = Services.find(player.getServer(), id);
        if (c == null) {
            boolean recalling = action.equals("come") && Services.recall(player, id);
            sendSnapshot(player, id, false, id.displayName + (recalling ? " sedang dipanggil..." : " tidak ada di area yang dimuat."));
            return;
        }
        if ("HOSTILE".equals(Services.relation(player).state)) {
            sendSnapshot(player, id, false, id.displayName + " sedang tidak percaya padamu.");
            return;
        }
        if (action.equals("hire")) {
            sendSnapshot(player, id, true, HireService.hire(c, player));
            return;
        }
        if (action.equals("trade")) { sendSnapshot(player, id, false, trade(c, player, arg)); return; }
        if (!c.isOwner(player)) {
            sendSnapshot(player, id, false, "Hanya temannya yang boleh. Klik kanan " + id.displayName + " untuk berteman.");
            return;
        }
        String notice = "";
        switch (action) {
            case "mode" -> {
                for (CompanionEntity.Mode mode : CompanionEntity.Mode.values()) if (mode.name().equals(arg)) {
                    c.setMode(mode);
                    Services.remember(c, "perintah", "Mode diubah ke " + mode, true);
                    notice = "Perintah diterima.";
                }
            }
            case "come" -> { Services.summonTo(c, player); notice = id.displayName + " dipanggil."; }
            case "backpack" -> {
                if (near(c, player)) { openBackpack(c, player); return; }
                notice = "Mendekatlah untuk membuka ransel.";
            }
            default -> { }
        }
        sendSnapshot(player, id, false, notice);
    }
    static void openBackpack(CompanionEntity c, ServerPlayerEntity player) {
        if (!c.isOwner(player)) { player.sendMessage(Text.literal("Hanya temannya yang boleh membuka ransel."), true); return; }
        player.openHandledScreen(new ExtendedScreenHandlerFactory() {
            @Override public void writeScreenOpeningData(ServerPlayerEntity p, PacketByteBuf buf) { }
            @Override public Text getDisplayName() { return Text.literal("Ransel " + c.characterId().displayName); }
            @Override public ScreenHandler createMenu(int syncId, PlayerInventory inventory, PlayerEntity p) {
                return new BackpackScreenHandler(syncId, inventory, c.backpack(),
                        who -> c.isOwner(who) && near(c, who));
            }
        });
    }
    private static String trade(CompanionEntity c, ServerPlayerEntity player, String offerId) {
        if (!near(c, player)) return "Mendekatlah untuk berdagang.";
        for (Snapshot.Offer offer : Trades.offersFor(Services.relation(player).state)) {
            if (!offer.id.equals(offerId)) continue;
            Item give = Registries.ITEM.get(new Identifier(offer.giveItem));
            PlayerInventory inventory = player.getInventory();
            if (inventory.count(give) < offer.giveCount) return "Barangmu tidak cukup.";
            int left = offer.giveCount;
            for (int i = 0; i < inventory.size() && left > 0; i++) {
                ItemStack stack = inventory.getStack(i);
                if (!stack.isOf(give)) continue;
                int take = Math.min(left, stack.getCount());
                stack.decrement(take); left -= take;
            }
            inventory.offerOrDrop(new ItemStack(Registries.ITEM.get(new Identifier(offer.getItem)), offer.getCount));
            inventory.markDirty();
            if (TRUST.allow(player.getUuidAsString(), System.currentTimeMillis())) Services.trust(player, 1, "Berdagang");
            Services.remember(c, "dagang", "Berdagang " + offer.id + " dengan " + player.getGameProfile().getName(), true);
            return "Pertukaran berhasil.";
        }
        return "Tawaran tidak tersedia.";
    }
    static void speak(ServerPlayerEntity player, CharacterId id, String text) {
        String line = text.length() > 400 ? text.substring(0, 400) : text;
        player.sendMessage(Text.literal("<" + id.displayName + "> " + line), false);
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(id.key(), 16); buf.writeString(line, 2000);
        ServerPlayNetworking.send(player, SPEECH, buf);
    }
    static void sendSnapshot(ServerPlayerEntity player, CharacterId id, boolean open, String notice) {
        Snapshot s = new Snapshot();
        s.open = open; s.notice = notice; s.character = id.key();
        CompanionEntity c = Services.find(player.getServer(), id);
        CompanionRegistry.Entry entry = Services.registry() == null ? null : Services.registry().get(id);
        Snapshot.Companion out = s.companion;
        if (entry != null) {
            out.exists = true; out.dimension = entry.dimension();
            out.x = entry.pos().getX(); out.y = entry.pos().getY(); out.z = entry.pos().getZ();
        }
        if (c != null) {
            out.loaded = true; out.mine = c.isOwner(player); out.near = near(c, player); out.combat = c.inCombat();
            out.hired = c.hasActiveHire(); out.leaving = c.isLeaving();
            out.hireTicksRemaining = c.hireTicksRemaining();
            out.hireCostEmeralds = Services.config().hireCostEmeralds;
            out.hireDurationDays = Services.config().hireDurationDays;
            out.owner = c.ownerName(); out.mode = c.mode().name(); out.note = c.note();
            out.health = c.getHealth(); out.maxHealth = c.getMaxHealth();
            out.dimension = c.getWorld().getRegistryKey().getValue().getPath();
            out.x = c.getBlockX(); out.y = c.getBlockY(); out.z = c.getBlockZ();
            out.usedSlots = c.usedSlots(); out.hunger = c.hunger(); out.activity = c.activity();
        }
        s.relation = Services.relation(player);
        if (Services.database() != null) {
            s.skills = Services.database().skills(id);
            s.memories = Services.database().episodes(id, 100);
            out.totems = Services.database().countEpisodes(id, "totem");
        }
        s.chat = Brain.history(player, id);
        s.llmBusy = Brain.busy(player, id);
        s.llmEnabled = Services.isOperational() && !"off".equals(Services.config().llmProvider);
        s.twin = Services.config().twinEnabled;
        s.offers = Trades.offersFor(s.relation.state);
        s.config = canConfigure(player) ? Services.clientConfig() : null;
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(GSON.toJson(s), MAX_JSON);
        ServerPlayNetworking.send(player, SNAPSHOT, buf);
    }
}