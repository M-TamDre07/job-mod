package com.jobmod.core;

import com.jobmod.core.Order.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Perintah bahasa sehari-hari tanpa LLM. Sengaja hati-hati: kalau ragu, tidak ada aksi. */
public final class CommandParser {
    private static final Pattern COORDS = Pattern.compile("\\bke\\s+(-?\\d{1,8})\\s+(-?\\d{1,4})\\s+(-?\\d{1,8})\\b");
    private static final Pattern NUMBER = Pattern.compile("\\b(\\d{1,4})\\b");
    private CommandParser() {}

    public static List<Order> parse(String message) {
        List<Order> out = new ArrayList<>();
        String text = message.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-?\\s]", " ")
                .replaceAll("\\s+", " ").trim();
        Matcher teach = Pattern.compile("^\\s*(?:ajari:?|kalau aku bilang|kalo aku bilang|kalo gue bilang|kalau gue bilang)\\s+"
                + "(.{2,40}?)\\s*(?:=|artinya|maksudnya)\\s*(.{2,80})$", Pattern.CASE_INSENSITIVE).matcher(message);
        if (teach.find()) return List.of(Order.of(Type.TEACH, phrase(teach.group(1)) + "\t" + teach.group(2).trim(), 0));
        Matcher note = Pattern.compile("^(?:tolong )?(?:ingat|catat|tandai)(?: ya)?(?: bahwa| kalau)? (.+)$").matcher(text);
        if (note.find() && !note.group(1).endsWith("?")) return List.of(Order.of(Type.REMEMBER, note.group(1), 0));
        for (String part : text.split("\\b(?:lalu|terus|kemudian|habis itu|setelah itu)\\b")) {
            Order order = one(part.trim());
            if (order != null) out.add(order);
        }
        return out;
    }

    public static String phrase(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();
    }
    private static boolean find(String text, String regex) {
        return Pattern.compile("\\b(?:" + regex + ")\\b").matcher(text).find();
    }
    private static int count(String text, int fallback) {
        Matcher m = NUMBER.matcher(text);
        return m.find() ? Math.max(1, Math.min(256, Integer.parseInt(m.group(1)))) : fallback;
    }
    private static Order one(String raw) {
        String t = raw.replace("?", "").replaceAll("\\b(tolong|dong|deh|coba|ya|yuk|ayo)\\b", " ")
                .replaceAll("^\\s*(bisa|aku mau kamu|aku minta kamu)\\b", " ").replaceAll("\\s+", " ").trim();
        if (t.isEmpty()) return null;
        if (find(t, "kebiasaanku|kebiasaan aku|kebiasaan gue")) return Order.of(Type.HABIT);
        if (find(t, "di ?mana|kamu ingat|masih ingat")) {
            if (find(t, "saudara\\w*|kembar\\w*")) return null;
            return Order.of(Type.RECALL, t, 0);
        }
        if (find(t, "jangan (bergerak|ke mana|kemana)\\w*")) return Order.of(Type.STAY);
        // Negasi umum tidak boleh berubah menjadi aksi positif (mis. "jangan tebang pohon").
        if (find(t, "jangan|gak usah|ga usah|nggak usah|enggak usah|tidak usah")) return null;
        if (t.matches("^(cara|resep|berapa|gak usah|nggak usah|tidak usah|aku|saya|tadi|kemarin|apa|apakah|kenapa|gimana|bagaimana)\\b.*")
                || find(t, "apa") || find(t, "gak|nggak|tidak")) return null;
        Matcher xyz = COORDS.matcher(t);
        if (xyz.find()) return new Order(Type.GOTO, "", 0, new int[]{Integer.parseInt(xyz.group(1)),
                Integer.parseInt(xyz.group(2)), Integer.parseInt(xyz.group(3))});
        if (find(t, "berhenti|stop|batalkan|batal")) return Order.of(Type.STOP);
        if (find(t, "sifat|jadilah|jadi"))
            for (Personality p : Personality.values()) if (find(t, p.key())) return Order.of(Type.PERSONA, p.key(), 0);
        if (find(t, "(lindungi|jaga) (area|tempat|rumah|daerah)( ini)?")) return Order.of(Type.PROTECT, "", count(t, 16));
        if (find(t, "(hapus|buka|cabut) (perlindungan|lindungan)")) return Order.of(Type.UNPROTECT);
        if (find(t, "ikut|ikuti|follow")) return Order.of(Type.FOLLOW);
        if (find(t, "diam|tunggu( di)? sini|stay")) return Order.of(Type.STAY);
        if (find(t, "jalan bebas|bebas saja|jalan jalan")) return Order.of(Type.WANDER);
        if (find(t, "ke sini|kesini|kemari|^sini")) return Order.of(Type.COME);
        if (find(t, "(bongkar|beresin|gulung|lipat|angkat|cabut|tutup|kemasi|rapikan) (tenda|kemah|camp|perkemahan)\\w*")) return Order.of(Type.PACK_CAMP);
        if (find(t, "(buat|bikin|dirikan|pasang|bangun|siapkan|gelar)(kan|in)? (tenda|kemah|camp|perkemahan)|berkemah|kemah di sini")) return Order.of(Type.CAMP);
        if (find(t, "(cari|jinakkan|jinakin|ambil|bawa|tangkap|ajak)(kan|in)? kuda")) return Order.of(Type.HORSE);
        if (find(t, "tebang\\w*|(cari|ambil|kumpulkan) (\\d+ )?kayu")) return Order.of(Type.CHOP, "", count(t, 16));
        if (find(t, "terowongan|strip ?mine|strip mining")) return Order.of(Type.STRIP_MINE, "", count(t, 24));
        if (find(t, "(buat|bikin|craft)(kan|in)?")) {
            String item = ItemNames.item(t);
            return item == null ? null : Order.of(Type.CRAFT, item, count(t, 1));
        }
        if (find(t, "lebur(kan)?|masak(in|kan)?|bakar|panggang|smelt")) {
            String item = ItemNames.item(t);
            if (item == null) item = ItemNames.ore(t);
            return item == null ? null : Order.of(Type.SMELT, item, count(t, 8));
        }
        if (find(t, "mancing|memancing|pancing ikan")) return Order.of(Type.FISH, "", count(t, 5));
        if (find(t, "pasang(kan)? obor|terangi")) return Order.of(Type.TORCH);
        if (find(t, "(tambang|tambangkan|menambang|gali|cari|ambil)(kan|in)?")) {
            String ore = ItemNames.ore(t);
            if (ore != null) return Order.of(Type.MINE, ore, count(t, 8));
        }
        if (find(t, "panen|bertani|tani|rawat ladang")) return Order.of(Type.FARM);
        if (find(t, "(kumpulkan|pungut|ambil) (\\d+ )?(barang|item|drop)\\w*")) return Order.of(Type.COLLECT);
        if (find(t, "serang|lawan|bunuh|bantu aku|lindungi aku|jaga aku")) return Order.of(Type.DEFEND);
        return null;
    }
}