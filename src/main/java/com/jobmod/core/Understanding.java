package com.jobmod.core;

import com.jobmod.core.Order.Type;
import java.util.List;
import java.util.Locale;

/** Aturan dulu (presisi tinggi), model terlatih sebagai cadangan. Larangan tidak pernah jadi aksi. */
public final class Understanding {
    public static final double THRESHOLD = 0.6;
    private static final IntentModel MODEL = IntentModel.load();
    private Understanding() {}

    public static List<Order> interpret(String message) {
        List<Order> rules = CommandParser.parse(message);
        if (!rules.isEmpty() || MODEL == null || blocked(message)) return rules;
        if (!message.trim().contains(" ") && !Intents.of(message).equals("unknown")) return rules;
        IntentModel.Guess g = MODEL.guess(message);
        if (g.confidence() < THRESHOLD) return List.of();
        Order order = order(g.label(), message.toLowerCase(Locale.ROOT));
        return order == null ? List.of() : List.of(order);
    }

    /** Larangan, cerita masa lalu/nanti, dan pertanyaan tidak diserahkan ke model. */
    static boolean blocked(String message) {
        String t = " " + message.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9?\\s]", " ").replaceAll("\\s+", " ").trim() + " ";
        return t.matches(".* (jangan|gak|ga|nggak|enggak|tidak|kagak) .*")
                || t.matches("^ (tadi|kemarin|nanti|besok|menurut\\w*|kenapa|apa|apakah|bagaimana|gimana|cara|berapa|cerita\\w*) .*");
    }

    private static int count(String t, int fallback) {
        var m = java.util.regex.Pattern.compile("\\b(\\d{1,4})\\b").matcher(t);
        return m.find() ? Math.max(1, Math.min(256, Integer.parseInt(m.group(1)))) : fallback;
    }

    private static Order order(String label, String t) {
        return switch (label) {
            case "follow" -> Order.of(Type.FOLLOW);
            case "stay" -> Order.of(Type.STAY);
            case "wander" -> Order.of(Type.WANDER);
            case "come" -> Order.of(Type.COME);
            case "stop" -> Order.of(Type.STOP);
            case "farm" -> Order.of(Type.FARM);
            case "torch" -> Order.of(Type.TORCH);
            case "collect" -> Order.of(Type.COLLECT);
            case "defend" -> Order.of(Type.DEFEND);
            case "camp" -> Order.of(Type.CAMP);
            case "unpack" -> Order.of(Type.PACK_CAMP);
            case "horse" -> Order.of(Type.HORSE);
            case "status" -> Order.of(Type.STATUS);
            case "greet" -> Order.of(Type.GREET);
            case "thanks" -> Order.of(Type.THANKS);
            case "chop" -> Order.of(Type.CHOP, "", count(t, 16));
            case "strip" -> Order.of(Type.STRIP_MINE, "", count(t, 24));
            case "fish" -> Order.of(Type.FISH, "", count(t, 5));
            case "mine" -> {
                String ore = ItemNames.ore(t);
                yield ore == null ? Order.of(Type.CLARIFY, "Mau kutambang apa? Misalnya \"tambang besi 8\".", 0)
                        : Order.of(Type.MINE, ore, count(t, 8));
            }
            case "craft" -> {
                String item = ItemNames.item(t);
                yield item == null ? Order.of(Type.CLARIFY, "Mau kubuatkan apa? Misalnya \"buat pickaxe batu\".", 0)
                        : Order.of(Type.CRAFT, item, count(t, 1));
            }
            case "smelt" -> {
                String item = ItemNames.item(t) != null ? ItemNames.item(t) : ItemNames.ore(t);
                yield item == null ? Order.of(Type.CLARIFY, "Apa yang mau dilebur atau dimasak?", 0)
                        : Order.of(Type.SMELT, item, count(t, 8));
            }
            default -> null;
        };
    }
}
