# Optional compatibility adapter example

Job Mod discovers third-party adapters through the Fabric entrypoint key `job_mod:compat`. A provider can supply short, read-only descriptions for entities, items, and blocks registered by its own mod. It is an extension point, not automatic compatibility with every feature of another mod.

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
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Optional;

public final class ExampleJobCompat implements CompatProvider {
    @Override
    public String modId() {
        return "examplemod";
    }

    @Override
    public Optional<String> describeEntity(Entity entity) {
        String id = Registries.ENTITY_TYPE.getId(entity.getType()).toString();
        if (id.equals("examplemod:example_creature")) {
            return Optional.of("Makhluk Example Mod; amati tanpa mengubah AI atau targetnya.");
        }
        return Optional.empty();
    }

    @Override
    public Optional<String> describeItem(ItemStack stack) {
        String id = Registries.ITEM.getId(stack.getItem()).toString();
        if (id.equals("examplemod:example_component")) {
            return Optional.of("Komponen untuk perakitan mesin Example Mod.");
        }
        return Optional.empty();
    }

    @Override
    public Optional<String> describeBlock(BlockState state, World world, BlockPos pos) {
        String id = Registries.BLOCK.getId(state.getBlock()).toString();
        if (id.equals("examplemod:example_machine")) {
            return Optional.of("Mesin Example Mod; jangan aktifkan atau ubah tanpa perintah pemain.");
        }
        return Optional.empty();
    }
}
```

Replace the example namespace and registry IDs with values that actually exist in the target mod. Use only the mod's documented public API. The callbacks should only read metadata and return a short description; they must not mutate the entity, item stack, block state, block entity, inventory, goals, target, ownership, or trade state.

## What Job Mod currently does with the adapter

- Entity descriptions enrich the nearby-mob context.
- Item descriptions enrich the context for modded items inside Job's own backpack.
- Block descriptions enrich a bounded scan of nearby modded block types. The scan checks that a chunk is already loaded and does not force-load neighboring chunks.
- Adapter output is normalized, control characters are removed, and the text is capped at 240 characters before it is passed to the language model.
- If an adapter is absent or returns no description, Job Mod falls back to the live registry ID and a generic observation.

This does **not** integrate custom block inventories, recipes, machine controls, quest systems, or another mod's AI. Those capabilities require separate, documented adapter contracts and dedicated tests. There are no bundled adapters for specific third-party mods in this development branch.
