package com.jobmod.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.UUID;

/**
 * Pemeriksaan lisensi Ed25519 offline.
 * Public key ditanam ketika build; private key penerbit tidak pernah disimpan di mod/repo.
 */
public final class LicenseManager {
    public record Verdict(boolean configured, boolean valid, String reason) {}

    private static volatile Verdict verdict = new Verdict(false, true, "development build");

    private LicenseManager() {}

    public static void initialize(Path configDirectory) {
        try {
            Files.createDirectories(configDirectory);
            String installId = installationId(configDirectory);
            String publicKey = readBundledPublicKey();
            if (publicKey.isBlank()) {
                verdict = new Verdict(false, true, "development build; license key belum dipasang");
                return;
            }
            Path licenseFile = configDirectory.resolve("license.json");
            if (!Files.exists(licenseFile)) {
                verdict = new Verdict(true, false, "license.json tidak ditemukan");
                return;
            }
            verdict = verify(publicKey, Files.readString(licenseFile), installId, System.currentTimeMillis() / 1000L);
        } catch (Exception e) {
            verdict = new Verdict(true, false, "pemeriksaan lisensi gagal");
        }
    }

    public static Verdict verify(String publicKeyBase64, String licenseJson, String installationId, long nowEpochSeconds) {
        if (publicKeyBase64 == null || publicKeyBase64.isBlank()) {
            return new Verdict(false, true, "development build; license key belum dipasang");
        }
        try {
            JsonObject envelope = JsonParser.parseString(licenseJson).getAsJsonObject();
            byte[] payloadBytes = Base64.getDecoder().decode(envelope.get("payload").getAsString());
            byte[] signedBytes = Base64.getDecoder().decode(envelope.get("signature").getAsString());
            byte[] publicBytes = Base64.getDecoder().decode(publicKeyBase64.trim());
            var publicKey = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(publicBytes));
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(publicKey);
            verifier.update(payloadBytes);
            if (!verifier.verify(signedBytes)) return new Verdict(true, false, "tanda tangan lisensi tidak valid");

            JsonObject payload = JsonParser.parseString(new String(payloadBytes, StandardCharsets.UTF_8)).getAsJsonObject();
            String licenseId = payload.get("license_id").getAsString();
            String owner = payload.get("owner").getAsString();
            String boundInstall = payload.get("installation_id").getAsString();
            long issuedAt = payload.get("issued_at_epoch").getAsLong();
            long expiresAt = payload.get("expires_at_epoch").getAsLong();
            if (licenseId.isBlank() || owner.isBlank()) return new Verdict(true, false, "metadata lisensi tidak lengkap");
            if (!boundInstall.equals(installationId)) return new Verdict(true, false, "lisensi terikat ke instalasi lain");
            if (issuedAt > nowEpochSeconds + 300 || expiresAt <= issuedAt) return new Verdict(true, false, "rentang waktu lisensi tidak valid");
            if (expiresAt <= nowEpochSeconds) return new Verdict(true, false, "lisensi kedaluwarsa");
            return new Verdict(true, true, "lisensi valid untuk " + owner);
        } catch (Exception e) {
            return new Verdict(true, false, "format atau tanda tangan lisensi tidak valid");
        }
    }

    public static boolean operational() { return verdict.valid(); }
    public static Verdict verdict() { return verdict; }

    private static String readBundledPublicKey() throws IOException {
        try (InputStream in = LicenseManager.class.getResourceAsStream("/job_mod/license_public_key.txt")) {
            return in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        }
    }

    private static String installationId(Path configDirectory) throws IOException {
        Path file = configDirectory.resolve("installation.id");
        if (Files.exists(file)) {
            String value = Files.readString(file, StandardCharsets.UTF_8).trim();
            try { return UUID.fromString(value).toString(); }
            catch (IllegalArgumentException ignored) { }
        }
        String value = UUID.randomUUID().toString();
        Files.writeString(file, value + System.lineSeparator(), StandardCharsets.UTF_8);
        return value;
    }
}
