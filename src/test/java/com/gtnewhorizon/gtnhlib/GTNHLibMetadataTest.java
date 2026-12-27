package com.gtnewhorizon.gtnhlib;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import cpw.mods.fml.common.ModMetadata;

class GTNHLibMetadataTest {

    @Test
    void forgeDisplaysTheForkTagWithoutChangingTheDependencyVersion() {
        ModMetadata metadata = new ModMetadata();
        metadata.version = Tags.VERSION;

        GTNHLib.setDisplayVersion(metadata);

        assertEquals(Tags.FORK_VERSION, metadata.version);
        assertTrue(Tags.FORK_VERSION.startsWith("v"));
        assertTrue(Tags.VERSION.matches("[0-9]+\\.[0-9]+\\.[0-9]+(?:[-+][0-9A-Za-z.-]+)?"));
        assertNotEquals(Tags.VERSION, metadata.version);
    }
}
