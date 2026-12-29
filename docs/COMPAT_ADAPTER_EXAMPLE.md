# Optional compatibility adapter example

Job Mod can discover third-party adapters through the Fabric entrypoint key `job_mod:compat`. This is a small Java interface for metadata about entities owned by another mod. It is not a generic hook into every feature of that mod.

## Third-party mod metadata

A mod that depends on Job Mod's API can register its adapter in its own `fabric.mod.json`:

```json
{
  "entrypoints": {
    "job_mod:compat": [
      "com.examplemod.compat.ExampleJobCompat"
    ]
  },
  "depends": {
    "job_mod": "*"
  }
}
```

The dependency version should be pinned to the Job Mod API version that the adapter was compiled against in a production integration.

## Adapter class

```java
package com.examplemod.compat;

import com.jobmod.api.compat.CompatProvider;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;

import java.util.Optional;

public final class ExampleJobCompat implements CompatProvider {
    @Override
    public String modId() {
        return "examplemod";
    }

    @Override
    public Optional<String> describeEntity(Entity entity) {
        // Use only the mod's documented public registry/API.
        String entityId = Registries.ENTITY_TYPE.getId(entity.getType()).toString();

        if (entityId.equals("examplemod:example_creature")) {
            return Optional.of("Makhluk dari Example Mod; amati dari jarak aman dan jangan ubah inventarisnya.");
        }
        return Optional.empty();
    }
}
```

Replace the example namespace and entity ID with values that actually exist in the target mod. Do not rely on internal class names, access private fields, or mutate another mod's entity goals, inventory, ownership, or target.

## What the adapter currently supports

- A mod can provide a short descriptive string for an entity in its own namespace.
- Job Mod sanitizes control characters, normalizes whitespace, truncates the description, and marks external metadata as untrusted context for the language model.
- If no adapter exists, Job Mod falls back to the entity's live registry ID and display name.

It does **not** currently integrate block inventories, item registries, recipes, machine control, modded quest systems, or the AI logic of the other mod. Each such capability needs a separately designed and tested adapter contract. There are no bundled adapters for specific third-party mods in this release.
