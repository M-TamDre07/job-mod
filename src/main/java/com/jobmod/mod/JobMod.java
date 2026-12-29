package com.jobmod.mod;

import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;

public final class JobMod implements ModInitializer {
    public static final String ID = "job_mod";

    public static Identifier id(String path) { return new Identifier(ID, path); }

    @Override
    public void onInitialize() {
        ModContent.register();
        Services.register();
        ServerNet.register();
        Spawner.register();
        Watcher.register();
    }
}