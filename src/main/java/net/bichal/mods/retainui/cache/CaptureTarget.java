package net.bichal.mods.retainui.cache;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import static org.lwjgl.opengl.GL11.GL_ONE;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;

/**
 * A window-sized offscreen image of some GUI elements: drawn into while
 * {@link #bind bound}, then composited over the screen.
 *
 * <p>While any target is bound, the alpha half of the blend function is
 * switched to "over" ({@code ONE, ONE_MINUS_SRC_ALPHA}, see
 * {@code GlStateManagerMixin}), so the image holds premultiplied color with
 * correct coverage, and {@link #composite} uses the matching blend.
 */
public final class CaptureTarget {

    @Nullable
    private static CaptureTarget bound;

    @Nullable
    private RenderTarget target;
    private boolean hasImage;

    CaptureTarget() {
    }

    public static boolean isCapturing() {
        return bound != null;
    }

    /** True if this target holds an image at the current window size. */
    boolean isValid() {
        if (!hasImage || target == null) {
            return false;
        }
        Window window = Minecraft.getInstance().getWindow();
        return target.width == window.getWidth() && target.height == window.getHeight();
    }

    boolean isBound() {
        return bound == this;
    }

    /** Empties the image (resizing it to the window first); the screen stays bound. */
    void clear(GuiGraphics graphics) {
        unbind(graphics);
        Window window = Minecraft.getInstance().getWindow();
        if (target == null) {
            target = new TextureTarget(window.getWidth(), window.getHeight(), true, Minecraft.ON_OSX);
            target.setClearColor(0f, 0f, 0f, 0f);
        } else if (target.width != window.getWidth() || target.height != window.getHeight()) {
            target.resize(window.getWidth(), window.getHeight(), Minecraft.ON_OSX);
        }
        target.clear(Minecraft.ON_OSX); // leaves framebuffer 0 bound
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        hasImage = true;
    }

    /** Redirects drawing into this image (after {@link #clear}). */
    void bind(GuiGraphics graphics) {
        if (bound != this) {
            graphics.flush();
            bound = this;
            target.bindWrite(true);
        }
    }

    /** Sends drawing back to the screen. */
    static void unbind(GuiGraphics graphics) {
        if (bound != null) {
            graphics.flush();
            bound = null;
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        }
    }

    void composite(GuiGraphics graphics) {
        if (!isValid()) {
            return;
        }
        float w = graphics.guiWidth();
        float h = graphics.guiHeight();
        Matrix4f pose = graphics.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, target.getColorTextureId());
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        // the image's rows run bottom-up, so the screen's top samples v = 1
        buffer.addVertex(pose, 0, 0, 0).setUv(0, 1);
        buffer.addVertex(pose, 0, h, 0).setUv(0, 0);
        buffer.addVertex(pose, w, h, 0).setUv(1, 0);
        buffer.addVertex(pose, w, 0, 0).setUv(1, 1);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
    }

    void release() {
        if (bound == this) {
            bound = null;
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        }
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
        hasImage = false;
    }
}
