package com.jobmod.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Pengenal maksud hasil latihan tools/train_intent.py; berjalan lokal, tanpa internet. */
public final class IntentModel {
    public record Guess(String label, double confidence) {}
    private final String[] labels;
    private final float[] bias;
    private final float[][] weights;
    private final int dim;

    private IntentModel(String[] labels, float[] bias, float[][] weights, int dim) {
        this.labels = labels; this.bias = bias; this.weights = weights; this.dim = dim;
    }

    /** null bila berkas model tidak ada atau rusak; parser aturan tetap bekerja. */
    public static IntentModel load() {
        try (InputStream raw = IntentModel.class.getResourceAsStream("/job_mod/intent.bin")) {
            if (raw == null) return null;
            DataInputStream in = new DataInputStream(new BufferedInputStream(raw));
            if (in.readInt() != 0x4A4D4931) return null;
            int n = in.readInt(), dim = in.readInt();
            if (n < 2 || n > 64 || dim < 1 || dim > 65536) return null;
            String[] labels = new String[n];
            for (int i = 0; i < n; i++) labels[i] = new String(in.readNBytes(in.readUnsignedShort()), StandardCharsets.UTF_8);
            float[] bias = new float[n];
            for (int i = 0; i < n; i++) bias[i] = in.readFloat();
            float[][] w = new float[n][dim];
            for (float[] row : w) for (int j = 0; j < dim; j++) row[j] = in.readFloat();
            return new IntentModel(labels, bias, w, dim);
        } catch (IOException e) { return null; }
    }

    public Guess guess(String text) {
        String s = text.toLowerCase(Locale.ROOT).replaceAll("[0-9]+", "0").replaceAll("[^a-z0-9]+", " ").trim();
        if (s.isEmpty()) return new Guess("chat", 1);
        Map<Integer, Float> x = new HashMap<>();
        String[] words = s.split(" ");
        for (int i = 0; i < words.length; i++) {
            count(x, "w:" + words[i]);
            if (i > 0) count(x, "b:" + words[i - 1] + " " + words[i]);
            String p = "<" + words[i] + ">";
            for (int n = 2; n <= 4; n++) for (int j = 0; j + n <= p.length(); j++) count(x, p.substring(j, j + n));
        }
        double norm = 0;
        for (float v : x.values()) norm += v * v;
        norm = Math.sqrt(norm);
        double[] z = new double[labels.length];
        double max = -Double.MAX_VALUE;
        for (int c = 0; c < labels.length; c++) {
            z[c] = bias[c];
            for (var e : x.entrySet()) z[c] += weights[c][e.getKey()] * e.getValue() / norm;
            max = Math.max(max, z[c]);
        }
        double sum = 0; int best = 0;
        for (int c = 0; c < labels.length; c++) {
            sum += Math.exp(z[c] - max);
            if (z[c] > z[best]) best = c;
        }
        return new Guess(labels[best], Math.exp(z[best] - max) / sum);
    }

    private void count(Map<Integer, Float> x, String gram) {
        int h = 0x811c9dc5;
        for (byte b : gram.getBytes(StandardCharsets.UTF_8)) h = (h ^ (b & 0xff)) * 16777619;
        x.merge((int) (Integer.toUnsignedLong(h) % dim), 1f, Float::sum);
    }
}