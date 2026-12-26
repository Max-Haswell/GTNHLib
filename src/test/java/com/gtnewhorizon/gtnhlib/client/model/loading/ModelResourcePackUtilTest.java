package com.gtnewhorizon.gtnhlib.client.model.loading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.gtnewhorizon.gtnhlib.client.model.unbaked.JSONModel;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

class ModelResourcePackUtilTest {

    @Test
    void recognizesOnlyModelResourcesUnderAssets() {
        assertTrue(ModelResourcePackUtil.isModelResource("assets/minecraft/blockstates/stone.json"));
        assertTrue(ModelResourcePackUtil.isModelResource("assets/example/models/block/custom.json"));
        assertFalse(ModelResourcePackUtil.isModelResource("other/example/models/block.json"));
        assertFalse(ModelResourcePackUtil.isModelResource("assets/example/textures/block.json"));
        assertFalse(ModelResourcePackUtil.isModelResource("assets//blockstates/stone.json"));
        assertFalse(ModelResourcePackUtil.isModelResource("assets/example/blockstates/.json"));
        assertFalse(ModelResourcePackUtil.isModelResource("assets/example/models/block.png"));
    }

    @Test
    void modeledBlocksPreserveNamespacesAndNestedPaths() {
        assertEquals(
                "minecraft:stone",
                ModelResourcePackUtil.getModeledBlock("assets/minecraft/blockstates/stone.json"));
        assertEquals(
                "example:group/stone.alt",
                ModelResourcePackUtil.getModeledBlock("assets/example/blockstates/group/stone.alt.json"));
        assertNull(ModelResourcePackUtil.getModeledBlock("assets/example/models/stone.json"));
    }

    @Test
    void oldOrInvalidMetadataDefaultsToLegacy() {
        assertEquals(1, ModelResourcePackUtil.readPackFormat(null));
        assertEquals(1, format("{}"));
        assertEquals(1, format("{\"pack\":{}}"));
        assertEquals(1, format("{\"pack\":{\"pack_format\":\"invalid\"}}"));
        assertEquals(1, format("not json"));
        assertEquals(3, format("{\"pack\":{\"pack_format\":3}}"));
        assertEquals(4, format("{\"pack\":{\"pack_format\":4}}"));
        assertEquals(64, format("{\"pack\":{\"pack_format\":64}}"));
    }

    @Test
    void modelStreamsAreClosedAfterReading() {
        TrackingStream stream = new TrackingStream("{}".getBytes(StandardCharsets.UTF_8));
        ModelResourcePack pack = parser -> new RPInfo(Collections.emptyList(), Collections.emptyList());
        Object2ObjectOpenHashMap<String, String> textures = new Object2ObjectOpenHashMap<>();
        textures.put("#texture", "minecraft:stone");
        textures.put("#reference", "#texture");
        List<String> result = pack.nhlib$getReferencedTextures(
                Stream.of(stream),
                reader -> new JSONModel(null, true, null, Collections.emptyMap(), textures, Collections.emptyList()));
        assertEquals(Collections.singletonList("minecraft:stone"), result);
        assertTrue(stream.closed);
    }

    private static int format(String value) {
        return ModelResourcePackUtil.readPackFormat(new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8)));
    }

    private static final class TrackingStream extends ByteArrayInputStream {

        boolean closed;

        TrackingStream(byte[] bytes) {
            super(bytes);
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}
