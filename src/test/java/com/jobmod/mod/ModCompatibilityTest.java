package com.jobmod.mod;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ModCompatibilityTest {
    @Test
    void adapterTextHasControlCharactersAndWhitespaceNormalized() {
        assertEquals("Batu modded untuk konstruksi.",
                ModCompatibility.sanitizeDescription(Optional.of("  Batu\\nmodded\\tuntuk  konstruksi. ")).orElseThrow());
    }

    @Test
    void emptyAndBlankAdapterTextIsIgnored() {
        assertTrue(ModCompatibility.sanitizeDescription(Optional.empty()).isEmpty());
        assertTrue(ModCompatibility.sanitizeDescription(Optional.of(" \\n \\t ")).isEmpty());
        assertTrue(ModCompatibility.sanitizeDescription(null).isEmpty());
    }

    @Test
    void adapterTextIsBoundedToTwoHundredFortyCharacters() {
        String longText = "a".repeat(300);
        String result = ModCompatibility.sanitizeDescription(Optional.of(longText)).orElseThrow();
        assertEquals(240, result.length());
    }
}
