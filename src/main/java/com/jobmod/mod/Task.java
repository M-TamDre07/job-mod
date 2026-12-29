package com.jobmod.mod;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;

/** Satu pekerjaan dalam antrean. tick() mengembalikan true bila selesai. */
interface Task {
    boolean tick(CompanionEntity c, ServerWorld world);
    String describe();
    NbtCompound save();
    default String progress() { return ""; }
    static NbtCompound data(String type) {
        NbtCompound n = new NbtCompound();
        n.putString("type", type);
        return n;
    }
}