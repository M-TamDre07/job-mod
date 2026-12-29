package com.jobmod.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Intents {
    private static final Map<String, List<String>> KEYWORDS = new LinkedHashMap<>();
    static {
        KEYWORDS.put("status", List.of("status", "kabar", "keadaan", "kondisi", "sehat"));
        KEYWORDS.put("kembar", List.of("kembar", "kembaran", "saudara", "di mana saudaramu"));
        KEYWORDS.put("totem", List.of("totem"));
        KEYWORDS.put("armor", List.of("armor", "zirah", "senjata", "pedang"));
        KEYWORDS.put("nether", List.of("nether", "end", "dimensi"));
        KEYWORDS.put("dagang", List.of("dagang", "jual", "beli", "tukar", "emerald"));
        KEYWORDS.put("ransel", List.of("ransel", "tas", "inventaris", "barang"));
        KEYWORDS.put("obor", List.of("obor", "torch", "gelap", "terang"));
        KEYWORDS.put("skill", List.of("skill", "kemampuan", "bisa apa", "keahlian"));
        KEYWORDS.put("maaf", List.of("maaf", "sorry", "ampun"));
        KEYWORDS.put("halo", List.of("halo", "hai", "hello", "pagi", "siang", "sore", "malam"));
    }
    private Intents() {}

    public static String of(String message) {
        String stem = message.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("(?<=[a-z]{4})(mu|nya|ku|kah|lah)\\b", "");
        return PromptSecurityGuard.matchBestIntent(stem, KEYWORDS);
    }
}