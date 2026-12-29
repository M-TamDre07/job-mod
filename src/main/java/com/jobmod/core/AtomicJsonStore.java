package com.jobmod.core;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Supplier;

public final class AtomicJsonStore {
    private static final Gson GSON = new GsonBuilder()
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .serializeNulls()
            .create();

    private AtomicJsonStore() {}

    public static Gson gson() { return GSON; }

    public static <T> T loadOrDefault(Path path, Class<T> clazz, Supplier<T> defaultSupplier) {
        if (path != null && Files.exists(path)) {
            T parsed = tryRead(path, clazz);
            if (parsed != null) return parsed;
            Path backup = backupPathFor(path);
            if (Files.exists(backup)) {
                T recovered = tryRead(backup, clazz);
                if (recovered != null) return recovered;
            }
        }
        return defaultSupplier.get();
    }

    public static <T> T tryRead(Path path, Class<T> clazz) {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return GSON.fromJson(reader, clazz);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static <T> T deepCopy(T source, Class<T> clazz) {
        if (source == null) return null;
        return GSON.fromJson(GSON.toJson(source), clazz);
    }

    public static void saveAtomic(Path path, Object data) throws IOException {
        if (path == null) return;
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        if (Files.exists(path)) {
            try { Files.copy(path, backupPathFor(path), StandardCopyOption.REPLACE_EXISTING); }
            catch (IOException ignored) {}
        }
        Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
        try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            GSON.toJson(data, writer);
            writer.flush();
        }
        try {
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static Path backupPathFor(Path path) {
        return path.resolveSibling(path.getFileName().toString() + ".bak");
    }
}