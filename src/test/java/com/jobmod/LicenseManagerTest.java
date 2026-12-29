package com.jobmod;

import com.google.gson.JsonObject;
import com.jobmod.core.LicenseManager;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

class LicenseManagerTest {
    private record Signed(String publicKey, String envelope) {}
    private static Signed signedLicense(String installationId, long now, long expiresAt, boolean corrupt) throws Exception {
        var pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        JsonObject payload = new JsonObject();
        payload.addProperty("license_id", "test-license");
        payload.addProperty("owner", "test-owner");
        payload.addProperty("installation_id", installationId);
        payload.addProperty("issued_at_epoch", now);
        payload.addProperty("expires_at_epoch", expiresAt);
        byte[] payloadBytes = payload.toString().getBytes(StandardCharsets.UTF_8);
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(pair.getPrivate());
        signer.update(payloadBytes);
        byte[] signature = signer.sign();
        if (corrupt) signature[0] ^= 0x01;
        JsonObject envelope = new JsonObject();
        envelope.addProperty("payload", Base64.getEncoder().encodeToString(payloadBytes));
        envelope.addProperty("signature", Base64.getEncoder().encodeToString(signature));
        return new Signed(Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()), envelope.toString());
    }

    @Test void signedLicenseIsBoundToInstallAndExpiry() throws Exception {
        String install = "123e4567-e89b-12d3-a456-426614174000";
        Signed good = signedLicense(install, 1000, 2000, false);
        assertTrue(LicenseManager.verify(good.publicKey(), good.envelope(), install, 1500).valid());
        assertFalse(LicenseManager.verify(good.publicKey(), good.envelope(), "different-install", 1500).valid());
        assertFalse(LicenseManager.verify(good.publicKey(), good.envelope(), install, 2000).valid());
        Signed bad = signedLicense(install, 1000, 2000, true);
        assertFalse(LicenseManager.verify(bad.publicKey(), bad.envelope(), install, 1500).valid());
    }

    @Test void missingPublicKeyIsDevelopmentMode() {
        var v = LicenseManager.verify("", "", "", 1000);
        assertFalse(v.configured());
        assertTrue(v.valid());
    }
}
