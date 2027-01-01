package com.gtnewhorizon.gtnhlib.client.renderer.textures;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.data.AnimationFrame;
import net.minecraft.client.resources.data.AnimationMetadataSection;

public final class SpriteAnimationMetadata {

    public final AnimationMetadataSection metadata;
    public int tickCounter;
    public int frameCounter;
    public int index;

    public SpriteAnimationMetadata(IResource mcmeta, BufferedImage image) {
        this((AnimationMetadataSection) mcmeta.getMetadata("animation"), image);
    }

    public SpriteAnimationMetadata(AnimationMetadataSection metadata, BufferedImage image) {
        if (metadata.getFrameCount() == 0) {
            final int width = image.getWidth();
            final int height = image.getHeight();
            // A sprite wider than tall yields 0 columns, leaving an empty frame list whose frame count is 0 —
            // updateAnimation then divides by it. Clamp to at least the single full frame.
            final int columns = Math.max(1, height / width);
            List<AnimationFrame> list = new ArrayList<>(columns);
            for (int i1 = 0; i1 < columns; i1++) {
                list.add(new AnimationFrame(i1, -1));
            }

            metadata = new AnimationMetadataSection(list, width, height, metadata.getFrameTime());
        }

        this.metadata = metadata;
    }

    public void updateAnimation() {
        int maxCount = this.metadata.getFrameCount();
        if (maxCount == 0) {
            // Nothing to animate (empty frame list from a malformed .mcmeta); avoid % 0 in the render path.
            return;
        }
        if (++this.tickCounter >= this.metadata.getFrameTimeSingle(this.frameCounter)) {
            this.tickCounter = 0;
            this.frameCounter = (this.frameCounter + 1) % maxCount;
            index = this.metadata.getFrameIndex(this.frameCounter);
        }
    }
}
