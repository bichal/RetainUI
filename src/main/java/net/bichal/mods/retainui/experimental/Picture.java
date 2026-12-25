package net.bichal.mods.retainui.experimental;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;

/**
 * One see-through layer of a {@link Snapshot}. In place of how much it covers, its alpha is how much of what is below
 * shows: something opaque can then leave a zero, whatever alpha it has itself.
 */
final class Picture {

    final RenderTarget target;
    /** Null if it fills the window anyway. */
    private final Coverage coverage;

    Picture(int width, int height, boolean sparse) {
        target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
        coverage = sparse ? new Coverage() : null;
    }

    /** Empties it, to be drawn into. */
    void begin() {
        target.setClearColor(0, 0, 0, 1);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
    }

    /** The framebuffer is the caller's to restore. */
    void complete() {
        if (coverage != null) {
            coverage.look(target.getColorTextureId(), target.width, target.height);
        }
    }

    /** Over what there is. The state is the caller's to restore. */
    void show() {
        RenderSystem.enableBlend();
        // Its colors are already multiplied by their alpha, from being blended into black.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.SRC_ALPHA);
        if (coverage == null || !coverage.known()) {
            target.blitToScreen(target.width, target.height, false);
            return;
        }
        BufferBuilder quads = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLIT_SCREEN);
        if (coverage.emit(quads) == 0) {
            quads.build();
            return;
        }
        // As blitToScreen, but for the size.
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        ShaderInstance shader = Minecraft.getInstance().gameRenderer.blitShader;
        shader.setSampler("DiffuseSampler", target.getColorTextureId());
        shader.apply();
        BufferUploader.draw(quads.buildOrThrow());
        shader.clear();
    }

    /** It leaves no framebuffer bound. */
    void close() {
        target.destroyBuffers();
        if (coverage != null) {
            coverage.close();
        }
    }
}
