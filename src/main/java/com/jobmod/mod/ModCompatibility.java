package com.jobmod.mod;

import com.jobmod.api.compat.CompatProvider;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Safe, optional, read-only mod discovery. Job Mod does not hard-depend on
 * other gameplay mods. Third parties may contribute a job_mod:compat entrypoint.
 */
public final class ModCompatibility {
    private static final Logger LOG = LoggerFactory.getLogger("job_mod");
    private static final Map<String, CompatProvider> PROVIDERS = new HashMap<>();
    private static int detectedModCount;

    private ModCompatibility() {}

    static void initialize() {
        PROVIDERS.clear();
        FabricLoader loader = FabricLoader.getInstance();
        detectedModCount = loader.getAllMods().size();

        final List<CompatProvider> entrypoints;
        try {
            entrypoints = loader.getEntrypoints("job_mod:compat", CompatProvider.class);
        } catch (Throwable error) {
            LOG.warn("Optional compatibility entrypoints could not be enumerated: {}", error.toString());
            return;
        }

        for (CompatProvider provider : entrypoints) {
            try {
                if (provider == null) continue;
                String id = provider.modId();
                if (id == null || !id.matches("[a-z0-9_.-]{1,64}")) {
                    LOG.warn("Ignoring compatibility provider with an invalid mod id");
                    continue;
                }
                if (!loader.isModLoaded(id)) {
                    LOG.warn("Ignoring compatibility provider for unloaded mod '{}'", id);
                    continue;
                }
                if (PROVIDERS.putIfAbsent(id, provider) != null) {
                    LOG.warn("Ignoring duplicate Job Mod compatibility provider for '{}'", id);
                }
            } catch (Throwable error) {
                LOG.warn("Ignoring a faulty optional compatibility provider: {}", error.toString());
            }
        }

        LOG.info("Detected {} Fabric mods; loaded {} optional Job Mod compatibility providers",
                detectedModCount, PROVIDERS.size());
    }

    static Optional<String> describeEntity(Entity entity) {
        if (entity == null) return Optional.empty();
        String namespace = Registries.ENTITY_TYPE.getId(entity.getType()).getNamespace();
        return describe(namespace, "entity", provider -> provider.describeEntity(entity));
    }

    static Optional<String> describeItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Optional.empty();
        String namespace = Registries.ITEM.getId(stack.getItem()).getNamespace();
        return describe(namespace, "item", provider -> provider.describeItem(stack));
    }

    static Optional<String> describeBlock(BlockState state, World world, BlockPos pos) {
        if (state == null || world == null || pos == null || state.isAir()) return Optional.empty();
        String namespace = Registries.BLOCK.getId(state.getBlock()).getNamespace();
        return describe(namespace, "block", provider -> provider.describeBlock(state, world, pos));
    }

    private static Optional<String> describe(
            String namespace,
            String capability,
            Function<CompatProvider, Optional<String>> lookup
    ) {
        if (namespace == null || namespace.isBlank() || "minecraft".equals(namespace)) {
            return Optional.empty();
        }
        CompatProvider provider = PROVIDERS.get(namespace);
        if (provider == null) return Optional.empty();
        try {
            return sanitizeDescription(lookup.apply(provider));
        } catch (Throwable error) {
            LOG.warn("Compatibility provider '{}' failed while describing {}: {}",
                    namespace, capability, error.toString());
            return Optional.empty();
        }
    }

    /** Shared sanitation rule for all untrusted adapter output. */
    static Optional<String> sanitizeDescription(Optional<String> source) {
        if (source == null || source.isEmpty()) return Optional.empty();
        String value = source.get();
        if (value == null) return Optional.empty();
        String sanitized = value.replaceAll("[\\p{Cntrl}]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (sanitized.isEmpty()) return Optional.empty();
        if (sanitized.length() > 240) sanitized = sanitized.substring(0, 240).trim();
        return sanitized.isEmpty() ? Optional.empty() : Optional.of(sanitized);
    }

    static String promptContext() {
        FabricLoader loader = FabricLoader.getInstance();
        List<String> modIds = loader.getAllMods().stream()
                .map(ModContainer::getMetadata)
                .map(metadata -> metadata.getId())
                .filter(id -> !id.equals("minecraft") && !id.equals("fabricloader") && !id.equals("fabric-api"))
                .sorted()
                .limit(10)
                .collect(Collectors.toList());
        String ids = modIds.isEmpty() ? "tidak ada mod tambahan yang terdeteksi" : String.join(", ", modIds);
        return "Kompatibilitas mod: " + detectedModCount + " mod Fabric terdeteksi; "
                + PROVIDERS.size() + " adapter opsional Job Mod aktif. ID mod yang terlihat: " + ids
                + ". Data adapter hanya konteks deskriptif; ini bukan izin untuk memakai atau mengubah konten mod lain. "
                + "Jangan menganggap semua fitur mod lain dapat dipakai tanpa adapter yang sesuai.";
    }
}
