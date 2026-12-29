package com.jobmod.core;

import java.util.ArrayList;
import java.util.List;

/** Bentuk tenda sederhana: dua dinding setinggi 2 blok dan atap, sedalam 2; api unggun di depan. */
public final class CampPlan {
    public static final int[] CAMPFIRE = {0, 0, -2};

    private CampPlan() {}

    /** Offset {x, y, z} dari titik tengah lantai tenda; urutannya dari bawah ke atas. */
    public static List<int[]> cover() {
        List<int[]> out = new ArrayList<>();
        for (int y = 0; y < 2; y++)
            for (int z = 0; z < 2; z++)
                for (int x : new int[]{-1, 1}) out.add(new int[]{x, y, z});
        for (int z = 0; z < 2; z++)
            for (int x = -1; x <= 1; x++) out.add(new int[]{x, 2, z});
        return out;
    }
}