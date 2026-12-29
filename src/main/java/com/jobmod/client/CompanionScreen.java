package com.jobmod.client;

import com.jobmod.core.CharacterId;
import com.jobmod.core.Snapshot;
import com.jobmod.mod.CompanionEntity;
import com.jobmod.mod.ModContent;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Menu utama: pratinjau 3D di kiri, tujuh tab di kanan. */
public class CompanionScreen extends Screen {
    private static final String[] TABS = {"Status", "Aksi", "Skill", "Memori", "Obrol", "Dagang", "Atur"};
    private static final String[] MODE_IDS = {"WANDER", "FOLLOW", "STAY", "CHOP", "FARM", "TORCH", "COLLECT"};
    private static final String[] MODE_NAMES = {"Jalan bebas", "Ikuti aku", "Diam", "Tebang pohon", "Bertani", "Pasang obor", "Kumpulkan"};
    private static final Map<String, String> SKILL_NAMES = Map.of("mining", "Tebang pohon", "farming", "Bertani",
            "torch_lighting", "Obor", "inventory", "Mengumpulkan", "combat_defense", "Bertarung");

    private static int tab;
    private int left, top, panelW, panelH, ticks, scroll, chatScroll;
    private float rotation = 25;
    private boolean previewArmor;
    private CompanionEntity preview;
    private TextFieldWidget input;
    private String inputText = "";
    private String layoutKey = "";

    public CompanionScreen() { super(Text.literal("Job Mod")); }
    @Override public boolean shouldPause() { return false; }

    @Override
    protected void init() {
        panelW = Math.min(width - 8, 380);
        panelH = Math.min(height - 8, 232);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;
        input = null;
        layoutKey = layoutKey();

        int tabW = (panelW - 8) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            button(TABS[i], left + 4 + i * tabW, top + 4, tabW - 1, 16, tab != t, () -> {
                tab = t; scroll = 0; inputText = ""; clearAndInit();
            });
        }
        for (CharacterId id : CharacterId.values()) {
            if (id == CharacterId.TASKA && (JobModClient.latest == null || !JobModClient.latest.twin)) continue;
            button(id.displayName, left + 4 + id.ordinal() * 52, top + 23, 50, 16, JobModClient.selected != id, () -> {
                JobModClient.selected = id; JobModClient.latest = null; preview = null; scroll = 0;
                JobModClient.send("sync", ""); clearAndInit();
            });
        }
        button(previewArmor ? "Armor: tempur" : "Armor: asli", left + 4, top + panelH - 32, 102, 16, true, () -> {
            previewArmor = !previewArmor; clearAndInit();
        });

        Snapshot s = JobModClient.latest;
        int cx = left + 112, cw = panelW - 118, cy = top + 26;
        if (tab == 3 || tab == 4) {
            input = new TextFieldWidget(textRenderer, cx, tab == 3 ? cy : top + panelH - 78,
                    tab == 3 ? cw : cw - 44, 16, Text.literal(tab == 3 ? "Cari" : "Pesan"));
            input.setMaxLength(200);
            input.setText(inputText);
            input.setChangedListener(v -> { inputText = v; if (tab == 3) scroll = 0; });
            addDrawableChild(input);
        }
        if (s == null) return;

        switch (tab) {
            case 0 -> {
                boolean canHire = s.companion.loaded && s.companion.near && !s.companion.leaving
                        && (!s.companion.hired || s.companion.mine);
                String hireLabel = s.companion.hired ? "Perpanjang sewa" : "Sewa dengan emerald";
                button(hireLabel, cx, cy + 170, cw, 18, canHire, () -> JobModClient.send("hire", ""));
            }
            case 1 -> {
                boolean can = s.companion.loaded && s.companion.mine;
                int bw = cw / 2 - 2;
                for (int i = 0; i < MODE_IDS.length; i++) {
                    final String mode = MODE_IDS[i];
                    button(MODE_NAMES[i], cx + (i % 2) * (bw + 4), cy + (i / 2) * 20, bw, 18,
                            can && !mode.equals(s.companion.mode), () -> JobModClient.send("mode", mode));
                }
                button("Panggil ke sini", cx, cy + 88, bw, 18, can, () -> JobModClient.send("come", ""));
                button("Buka ransel", cx + bw + 4, cy + 88, bw, 18, can && s.companion.near,
                        () -> JobModClient.send("backpack", ""));
                String[][] extra = {{"Kemah", "buat kemah"}, {"Bongkar", "bongkar kemah"}, {"Kuda", "cari kuda"}, {"Stop", "berhenti"}};
                for (int i = 0; i < extra.length; i++) {
                    final String command = extra[i][1];
                    button(extra[i][0], cx + i * (cw / 4), cy + 108, cw / 4 - 2, 18, can,
                            () -> JobModClient.send("chat", command));
                }
            }
            case 4 -> {
                button("Kirim", cx + cw - 42, top + panelH - 78, 42, 16, !s.llmBusy, this::sendChat);
                String[] quick = {"Status", s.twin ? "Kembar" : "Kebiasaanku", "Totem", "Armor", "Nether", "Dagang", "Ransel", "Obor", "Skill", "Maaf"};
                int bw = cw / 5;
                for (int i = 0; i < quick.length; i++) {
                    final String q = quick[i];
                    button(q, cx + (i % 5) * bw, top + panelH - 58 + (i / 5) * 18, bw - 1, 16, !s.llmBusy,
                            () -> JobModClient.send("chat", q.toLowerCase(Locale.ROOT)));
                }
            }
            case 5 -> {
                int row = 0;
                for (Snapshot.Offer o : s.offers) {
                    String label = o.giveCount + " " + itemName(o.giveItem) + " > " + o.getCount + " " + itemName(o.getItem);
                    button(label, cx, cy + row++ * 22, cw, 20, s.companion.near, () -> JobModClient.send("trade", o.id));
                }
            }
            case 6 -> {
                if (s.config == null) return;
                String[] keys = {"hirecost", "hiredays", "hiremax"};
                String[] labels = {
                        "Harga: " + s.config.hireCostEmeralds + " emerald",
                        "Durasi: " + s.config.hireDurationDays + " hari",
                        "Batas: " + s.config.maxHireDays + " hari"
                };
                for (int i = 0; i < keys.length; i++) {
                    final String key = keys[i];
                    button(labels[i], cx, cy + i * 22, cw - 44, 18, true, () -> {});
                    button("-", cx + cw - 40, cy + i * 22, 18, 16, true,
                            () -> JobModClient.send("config", key + ":-1"));
                    button("+", cx + cw - 20, cy + i * 22, 18, 16, true,
                            () -> JobModClient.send("config", key + ":1"));
                }
                button("Spawn alami: " + (s.config.naturalSpawn ? "aktif" : "mati"), cx, cy + 70, cw, 16, true,
                        () -> JobModClient.send("config", "spawn:1"));
                button("Model AI: " + s.config.llmProvider, cx, cy + 88, cw, 16, true,
                        () -> JobModClient.send("config", "llm:1"));
                button("Data cloud: " + (s.config.cloudConsent ? "diizinkan" : "tidak"), cx, cy + 106, cw, 16,
                        true, () -> JobModClient.send("config", "consent:1"));
                button("Kemah otomatis: " + (s.config.autoCamp ? "aktif" : "mati"), cx, cy + 124, cw / 2 - 2, 16,
                        true, () -> JobModClient.send("config", "autocamp:1"));
                button("Taska: " + (s.config.twinEnabled ? "aktif" : "mati"), cx + cw / 2 + 2, cy + 124,
                        cw / 2 - 2, 16, true, () -> JobModClient.send("config", "twins:1"));
            }
            default -> { }
        }
    }

    private void button(String label, int x, int y, int w, int h, boolean active, Runnable action) {
        ButtonWidget widget = ButtonWidget.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, h).build();
        widget.active = active; addDrawableChild(widget);
    }
    private static String itemName(String id) { return Registries.ITEM.get(new Identifier(id)).getName().getString(); }

    /** Hanya bagian data yang memengaruhi tombol; tombol dibuat ulang bila berubah. */
    private static String layoutKey() {
        Snapshot s = JobModClient.latest;
        if (s == null) return "kosong";
        StringBuilder key = new StringBuilder().append(s.companion.loaded).append(s.companion.mine)
                .append(s.companion.near).append(s.companion.mode).append(s.companion.hired)
                .append(s.companion.leaving).append(s.llmBusy).append(s.relation.state).append(s.twin);
        if (s.config != null) key.append(s.config.naturalSpawn).append(s.config.llmProvider).append(s.config.cloudConsent)
                .append(s.config.autoCamp).append(s.config.twinEnabled).append(s.config.hireCostEmeralds)
                .append(s.config.hireDurationDays).append(s.config.maxHireDays);
        return key.toString();
    }

    void onSnapshot() {
        if (!layoutKey().equals(layoutKey)) {
            boolean typing = input != null && input.isFocused();
            clearAndInit();
            if (typing && input != null) setFocused(input);
        }
    }

    private void sendChat() {
        if (tab != 4 || inputText.isBlank()) return;
        JobModClient.send("chat", inputText); inputText = ""; if (input != null) input.setText("");
    }

    @Override
    public void tick() {
        if (ticks++ % 20 == 0) JobModClient.send("sync", "");
        if (input != null) input.tick();
        if (preview != null) preview.age++;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (tab == 4 && input != null && input.isFocused() && (keyCode == 257 || keyCode == 335)) {
            sendChat(); return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (mouseX >= left + 4 && mouseX <= left + 106 && mouseY >= top + 42 && mouseY <= top + panelH - 34) {
            rotation += (float) deltaX * 2; return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (tab == 3) { scroll = Math.max(0, scroll - (int) Math.signum(amount)); return true; }
        if (tab == 4) { chatScroll = Math.max(0, chatScroll + (int) Math.signum(amount)); return true; }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        context.fill(left, top, left + panelW, top + panelH, 0xF0181C20);
        context.fill(left + 4, top + 42, left + 106, top + panelH - 34, stageColor());
        drawPreview(context); drawContent(context);
        Snapshot s = JobModClient.latest;
        if (s != null && !s.notice.isEmpty()) line(context, s.notice, left + 112, top + panelH - 12, 0xFFFFD75E);
        super.render(context, mouseX, mouseY, delta);
    }

    private int stageColor() {
        Snapshot s = JobModClient.latest;
        String dim = s == null ? "" : s.companion.dimension;
        return dim.equals("the_nether") ? 0xFF4A1F1F : dim.equals("the_end") ? 0xFF2B2140 : 0xFF2E4A38;
    }

    private void drawPreview(DrawContext context) {
        if (client == null || client.world == null) return;
        if (preview == null) preview = new CompanionEntity(
                JobModClient.selected == CharacterId.TASKA ? ModContent.TASKA : ModContent.JOB, client.world);
        CompanionEntity real = null;
        for (Entity entity : client.world.getEntities()) {
            if (entity instanceof CompanionEntity c && c.getType() == preview.getType()) real = c;
        }
        Gear[] combat = {Gear.of(EquipmentSlot.HEAD), Gear.of(EquipmentSlot.CHEST), Gear.of(EquipmentSlot.LEGS),
                Gear.of(EquipmentSlot.FEET), Gear.of(EquipmentSlot.MAINHAND)};
        for (Gear item : combat) {
            ItemStack stack = previewArmor ? item.combat() : real == null ? ItemStack.EMPTY : real.getEquippedStack(item.slot());
            preview.equipStack(item.slot(), stack.copy());
        }
        preview.bodyYaw = preview.prevBodyYaw = 180 + rotation;
        preview.headYaw = preview.prevHeadYaw = 180 + rotation;
        preview.setYaw(180 + rotation); preview.setPitch(0);
        int size = Math.max(30, Math.min(70, (panelH - 90) / 2));
        InventoryScreen.drawEntity(context, left + 55, top + panelH - 44, size,
                new Quaternionf().rotateZ((float) Math.PI), null, preview);
    }

    private record Gear(EquipmentSlot slot) {
        static Gear of(EquipmentSlot slot) { return new Gear(slot); }
        ItemStack combat() {
            return new ItemStack(switch (slot) {
                case HEAD -> Items.NETHERITE_HELMET;
                case CHEST -> Items.NETHERITE_CHESTPLATE;
                case LEGS -> Items.NETHERITE_LEGGINGS;
                case FEET -> Items.NETHERITE_BOOTS;
                default -> Items.NETHERITE_SWORD;
            });
        }
    }

    private void line(DrawContext context, String text, int x, int y, int color) {
        context.drawText(textRenderer, textRenderer.trimToWidth(text, left + panelW - x - 4), x, y, color, false);
    }

    private void drawContent(DrawContext context) {
        int x = left + 112, w = panelW - 118, y = top + 26;
        Snapshot s = JobModClient.latest;
        if (s == null) { line(context, "Menunggu data dari server...", x, y, 0xFFAAAAAA); return; }
        Snapshot.Companion c = s.companion;
        String name = JobModClient.selected.displayName;
        switch (tab) {
            case 0 -> {
                List<String> rows = new ArrayList<>();
                rows.add(name + ": " + (c.loaded ? "aktif" : c.exists ? "di area yang tidak dimuat" : "belum muncul di dunia"));
                if (c.exists) rows.add("Lokasi: " + c.dimension + " " + c.x + ", " + c.y + ", " + c.z);
                if (c.loaded) {
                    rows.add(String.format("Darah: %.0f / %.0f", c.health, c.maxHealth));
                    rows.add("Kegiatan: " + c.activity); rows.add("Lapar: " + c.hunger + " / 20");
                    rows.add("Pemilik kontrak: " + (c.owner.isEmpty() ? "belum ada" : c.owner));
                    rows.add("Status sewa: " + (c.leaving ? "berpamitan" : c.hired
                            ? "aktif · " + ((c.hireTicksRemaining + 23999) / 24000) + " hari Minecraft"
                            : "belum disewa"));
                    rows.add("Ransel: " + c.usedSlots + " / 72");
                    if (!c.note.isEmpty()) rows.add("Kendala: " + c.note);
                }
                rows.add("Totem terpakai: " + c.totems);
                rows.add(String.format("Kepercayaan (berdua): %.0f, %s", s.relation.trust, s.relation.state));
                rows.add("Jawaban obrolan: " + (s.llmEnabled ? "lokal + LLM" : "lokal"));
                for (int i = 0; i < rows.size(); i++) line(context, rows.get(i), x, y + i * 13, 0xFFFFFFFF);
            }
            case 1 -> line(context, c.mine ? "Perintah aktif selama kontrak sewa." : "Sewa dengan emerald untuk mengaktifkan perintah.",
                    x, y + 132, 0xFFAAAAAA);
            case 2 -> {
                if (s.skills.isEmpty()) line(context, "Belum ada pengalaman kerja.", x, y, 0xFFAAAAAA);
                int row = 0;
                for (Snapshot.Skill skill : s.skills) {
                    line(context, SKILL_NAMES.getOrDefault(skill.id, skill.id) + "  Lv " + skill.level, x, y + row, 0xFFFFFFFF);
                    line(context, skill.xp + " XP, berhasil " + skill.success + ", gagal " + skill.failure,
                            x, y + row + 10, 0xFFAAAAAA);
                    row += 24;
                }
            }
            case 3 -> {
                String query = inputText.toLowerCase(Locale.ROOT);
                List<Snapshot.Memory> found = s.memories.stream()
                        .filter(m -> (m.type + " " + m.summary).toLowerCase(Locale.ROOT).contains(query)).toList();
                int visible = Math.max(1, (panelH - 66) / 12);
                scroll = Math.min(scroll, Math.max(0, found.size() - visible));
                if (found.isEmpty()) line(context, "Tidak ada memori.", x, y + 22, 0xFFAAAAAA);
                for (int i = 0; i < visible && i + scroll < found.size(); i++) {
                    Snapshot.Memory m = found.get(i + scroll);
                    line(context, "[" + m.type + "] " + m.summary, x, y + 22 + i * 12,
                            m.success ? 0xFFDDDDDD : 0xFFFF8080);
                }
            }
            case 4 -> {
                List<OrderedText> lines = new ArrayList<>();
                for (String message : s.chat) lines.addAll(textRenderer.wrapLines(Text.literal(message), w));
                if (s.llmBusy) lines.add(Text.literal(name + " sedang berpikir...").asOrderedText());
                int visible = Math.max(1, (panelH - 108) / 10);
                chatScroll = Math.min(chatScroll, Math.max(0, lines.size() - visible));
                int start = Math.max(0, lines.size() - visible - chatScroll);
                for (int i = start; i < Math.min(lines.size(), start + visible); i++)
                    context.drawText(textRenderer, lines.get(i), x, y + (i - start) * 10, 0xFFFFFFFF, false);
            }
            case 5 -> {
                if (s.offers.isEmpty()) line(context, name + " tidak mau berdagang denganmu.", x, y, 0xFFFF8080);
                else if (!c.near) line(context, "Mendekatlah ke " + name + " untuk berdagang.", x, y + 92, 0xFFAAAAAA);
            }
            case 6 -> {
                Snapshot.ClientConfig cfg = s.config;
                if (cfg == null) { line(context, "Hanya operator yang boleh mengatur.", x, y, 0xFFAAAAAA); return; }
                String[] rows = {
                        "Harga: " + cfg.hireCostEmeralds + " emerald",
                        "Durasi pembayaran: " + cfg.hireDurationDays + " hari Minecraft",
                        "Batas kontrak: " + cfg.maxHireDays + " hari Minecraft",
                        "Spawn alami: " + (cfg.naturalSpawn ? "aktif" : "mati"),
                        "Model AI: " + cfg.llmProvider,
                        "Data cloud: " + (cfg.cloudConsent ? "diizinkan" : "tidak"),
                        "Taska: " + (cfg.twinEnabled ? "aktif" : "mati")
                };
                for (int i = 0; i < rows.length; i++) line(context, rows[i], x, y + 4 + i * 18, 0xFFFFFFFF);
            }
            default -> { }
        }
    }
}