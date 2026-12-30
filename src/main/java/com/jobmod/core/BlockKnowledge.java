package com.jobmod.core;

/**
 * Platform-independent interpretation of a Minecraft block observation.
 *
 * The loader adapter supplies registry/tag/state facts. Unknown or incomplete
 * information fails closed: a block is not considered safe to alter merely
 * because its registry name looks familiar.
 */
public final class BlockKnowledge {
    public enum Category {
        AIR, FLUID, ORE, NATURAL_LOG, NATURAL_TERRAIN, MATURE_CROP,
        BLOCK_ENTITY, PROTECTED_AREA, HAZARD, UNKNOWN
    }

    public record Facts(
            String registryId,
            boolean air,
            boolean fluid,
            boolean oreTag,
            boolean naturalLog,
            boolean naturalTerrain,
            boolean matureCrop,
            boolean hasBlockEntity,
            boolean replaceable,
            boolean unbreakable,
            boolean protectedArea,
            boolean nearHazard,
            boolean nearPlayerStructure,
            boolean hasSuitableTool,
            boolean toolRequired,
            double hardness,
            double distance,
            double routeCost,
            boolean routeAvailable
    ) {
        public Facts {
            registryId = registryId == null ? "" : registryId;
            hardness = finiteNonNegative(hardness);
            distance = finiteNonNegative(distance);
            routeCost = finiteNonNegative(routeCost);
        }
    }

    public record Assessment(Category category, boolean safeToHarvest, String reason, double priority) {}

    private BlockKnowledge() {}

    public static Assessment assess(Facts facts) {
        if (facts == null || facts.registryId().isBlank()) {
            return denied(Category.UNKNOWN, "identitas blok tidak tersedia");
        }
        if (facts.air()) return denied(Category.AIR, "ruang kosong");
        if (facts.fluid()) return denied(Category.FLUID, "blok berisi cairan");
        if (facts.hasBlockEntity()) return denied(Category.BLOCK_ENTITY, "blok memiliki data atau inventaris");
        if (facts.protectedArea()) return denied(Category.PROTECTED_AREA, "area dilindungi pemain");
        if (facts.nearHazard()) return denied(Category.HAZARD, "terlalu dekat dengan bahaya lingkungan");
        if (facts.nearPlayerStructure()) return denied(Category.PROTECTED_AREA, "terlalu dekat dengan bangunan pemain");
        if (facts.unbreakable() || facts.hardness() < 0) {
            return denied(Category.UNKNOWN, "blok tidak dapat dihancurkan");
        }
        if (!facts.routeAvailable()) return denied(Category.UNKNOWN, "tidak ada jalur yang layak");

        Category category;
        if (facts.oreTag()) category = Category.ORE;
        else if (facts.naturalLog()) category = Category.NATURAL_LOG;
        else if (facts.matureCrop()) category = Category.MATURE_CROP;
        else if (facts.naturalTerrain()) category = Category.NATURAL_TERRAIN;
        else return denied(Category.UNKNOWN, "jenis blok belum dikenali dengan cukup yakin");

        if (facts.replaceable() && !facts.matureCrop()) {
            return denied(category, "blok dapat diganti dan bukan target panen yang stabil");
        }

        double priority = 100.0
                - facts.distance() * 2.0
                - facts.routeCost() * 0.8
                - facts.hardness() * 2.0;
        if (facts.oreTag()) priority += 14.0;
        if (facts.naturalLog()) priority += 8.0;
        if (facts.matureCrop()) priority += 6.0;
        if (facts.hasSuitableTool()) priority += 12.0;
        else if (facts.toolRequired()) priority -= 18.0;
        return new Assessment(category, true, "", priority);
    }

    private static Assessment denied(Category category, String reason) {
        return new Assessment(category, false, reason, Double.NEGATIVE_INFINITY);
    }

    private static double finiteNonNegative(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return 0.0;
        return Math.max(0.0, value);
    }
}
