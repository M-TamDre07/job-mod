package com.jobmod.api.compat;

import net.minecraft.entity.Entity;
import java.util.Optional;

/**
 * Optional integration SPI for other Fabric mods.
 * A provider may describe its own entity data for Job Mod's contextual AI.
 * It must not mutate the entity or take over its goals.
 */
public interface CompatProvider {
    /** Namespace/mod id this provider handles, for example "examplemod". */
    String modId();

    /** Optional short, plain-text context for an entity; return empty when unsupported. */
    default Optional<String> describeEntity(Entity entity) {
        return Optional.empty();
    }
}
