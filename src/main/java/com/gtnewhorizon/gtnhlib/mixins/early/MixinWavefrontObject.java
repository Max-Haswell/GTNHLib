package com.gtnewhorizon.gtnhlib.mixins.early;

import net.minecraft.client.renderer.Tessellator;
import net.minecraftforge.client.model.obj.GroupObject;
import net.minecraftforge.client.model.obj.WavefrontObject;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import com.gtnewhorizon.gtnhlib.client.renderer.DirectTessellator;
import com.gtnewhorizon.gtnhlib.client.renderer.TessellatorManager;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.IVertexArrayObject;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.VertexBufferType;
import com.gtnewhorizon.gtnhlib.client.renderer.vbo.IModelCustomExt;
import com.gtnewhorizon.gtnhlib.client.renderer.vertex.DefaultVertexFormat;

@Mixin(value = WavefrontObject.class, remap = false)
public abstract class MixinWavefrontObject implements IModelCustomExt {

    @Unique
    private IVertexArrayObject vertexBuffer;

    @Shadow
    private GroupObject currentGroupObject;

    @Shadow
    public abstract void tessellateAll(Tessellator tessellator);

    @Override
    public void rebuildVBO() {
        if (currentGroupObject == null) {
            throw new RuntimeException("No group object selected");
        }
        if (this.vertexBuffer != null) {
            this.vertexBuffer.delete();
            // Forget the deleted VAO now: if the rebuild below fails, renderAllVBO must retry the rebuild
            // instead of rendering a deleted buffer through the stale reference.
            this.vertexBuffer = null;
        }
        final DirectTessellator tess = TessellatorManager
                .startCapturingDirect(DefaultVertexFormat.POSITION_TEXTURE_NORMAL);
        try {
            tess.startDrawing(currentGroupObject.glDrawingMode);
            tessellateAll(tess);
        } catch (RuntimeException | Error e) {
            // Pop the capture so a failed tessellation doesn't leave the manager's direct stack unbalanced.
            TessellatorManager.stopCapturingDirect();
            throw e;
        }
        // Outside the try on purpose: stopCapturingDirectToVBO pops the capture in its own finally if the
        // upload fails, so popping here as well would unbalance an outer capture.
        this.vertexBuffer = DirectTessellator.stopCapturingToVBO(VertexBufferType.IMMUTABLE);
    }

    @Override
    public void renderAllVBO() {
        if (vertexBuffer == null) {
            rebuildVBO();
        }
        vertexBuffer.render();
    }

    @Override
    public void renderAllVAO() {
        renderAllVBO();
    }
}
