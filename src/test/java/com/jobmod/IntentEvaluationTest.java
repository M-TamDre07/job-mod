package com.jobmod;

import com.jobmod.core.*;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import static org.junit.jupiter.api.Assertions.*;

/** Mengukur pemahaman perintah pada kalimat yang tidak pernah dipakai untuk melatih. */
class IntentEvaluationTest {
    private static String label(List<Order> orders) {
        if (orders.isEmpty()) return "chat";
        Order o = orders.get(0);
        if (o.type() == Order.Type.CLARIFY) {
            return o.target().contains("kutambang") ? "mine" : o.target().contains("kubuatkan") ? "craft" : "smelt";
        }
        return switch (o.type()) {
            case STRIP_MINE -> "strip";
            case PACK_CAMP -> "unpack";
            default -> o.type().name().toLowerCase(Locale.ROOT);
        };
    }
    private static int[] score(List<String[]> rows, Function<String, List<Order>> system, List<String> wrong) {
        int right = 0, falseActions = 0;
        for (String[] row : rows) {
            String got = label(system.apply(row[1]));
            if (got.equals(row[0])) right++;
            else wrong.add(row[0] + " -> " + got + " : " + row[1]);
            if (row[0].equals("chat") && !got.equals("chat")) falseActions++;
        }
        return new int[]{right, falseActions};
    }
    @Test
    void trainedModelImprovesOnRulesAlone() throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (var in = new BufferedReader(new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/intent_test.tsv")), StandardCharsets.UTF_8))) {
            in.lines().forEach(l -> rows.add(l.split("\\t")));
        }
        long chat = rows.stream().filter(r -> r[0].equals("chat")).count();
        List<String> wrongRules = new ArrayList<>(), wrong = new ArrayList<>();
        int[] rules = score(rows, CommandParser::parse, wrongRules);
        int[] hybrid = score(rows, Understanding::interpret, wrong);
        System.out.printf("UJI %d kalimat (%d obrolan). Aturan saja: %d benar, %d aksi salah. Aturan+model: %d benar, %d aksi salah.%n",
                rows.size(), chat, rules[0], rules[1], hybrid[0], hybrid[1]);
        wrong.forEach(w -> System.out.println("  SALAH " + w));
        assertTrue(hybrid[0] > rules[0]);
        assertTrue(hybrid[1] <= chat / 5, "terlalu banyak aksi dari obrolan");
    }
}