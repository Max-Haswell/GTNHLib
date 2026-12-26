package com.gtnewhorizon.gtnhlib.client.model.loading;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;

import org.junit.jupiter.api.Test;

class TexHelperTest {

    @Test
    void bareTexturesUseTheAtlasBaseWithoutChangingTheirRegistrationKey() {
        assertBase("minecraft:planks_oak", true);
        assertBase("planks_oak", true);
        assertBase("example:icon", true);
    }

    @Test
    void texturesWithExplicitFoldersDoNotUseTheAtlasBase() {
        assertBase("blocks/planks_oak", false);
        assertBase("minecraft:blocks/planks_oak", false);
        assertBase("example:items/custom", false);
        assertBase("example:custom/nested/icon", false);
    }

    private static void assertBase(String texture, boolean expected) {
        TextureMap atlas = mock(TextureMap.class);
        TextureAtlasSprite icon = mock(
                TextureAtlasSprite.class,
                withSettings().extraInterfaces(TexHelper.BaseCheckedTex.class));
        when(atlas.registerIcon(texture)).thenReturn(icon);

        assertSame(icon, TexHelper.registerTexture(atlas, texture));
        verify(atlas).registerIcon(texture);
        verify((TexHelper.BaseCheckedTex) icon).nhlib$setHasBase(expected);
    }
}
