package com.jobmod.mod;

import com.jobmod.api.compat.CompatProvider;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Safe, optional mod discovery. Job Mod does not hard-depend on other gameplay mods.
 * Third parties may contribute a job_mod:compat entrypoint implementing CompatProvider.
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
        try {
            for (CompatProvider provider : loader.getEntrypoints("job_mod:compat", CompatProvider.class)) {
                if (provider == null || provider.modId() == null || provider.modId().isBlank()) continue;
                if (!loader.isModLoaded(provider.modId())) continue;
                PROVIDERS.put(provider.modId(), provider);
            }
        } catch (Throwable error) {
            LOG.warn("Optional compatibility providers could not be loaded: {}", error.toString());
        }
        LOG.info("Detected {} Fabric mods; loaded {} optional Job Mod compatibility providers",
                detectedModCount, PROVIDERS.size());
    }

    static Optional<String> describeEntity(Entity entity) {
        String namespace = Registries.ENTITY_TYPE.getId(entity.getType()).getNamespace();
        if ("minecraft".equals(namespace)) return Optional.empty();
        CompatProvider provider = PROVIDERS.get(namespace);
        if (provider == null) return Optional.empty();
        try {
            return provider.describeEntity(entity)
                    .map(value -> value.replaceAll("[\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim())
                    .filter(value -> !value.isBlank())
                    .map(value -> value.length() > 240 ? value.substring(0, 240) : value);
        } catch (Throwable error) {
            LOG.warn("Compatibility provider '{}' failed safely: {}", namespace, error.toString());
            return Optional.empty();
        }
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
                + ". Jangan menganggap semua fitur mod lain dapat dipakai tanpa adapter yang sesuai.";
    }
}
