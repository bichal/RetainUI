package net.bichal.mods.retainui.cache;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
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
import net.bichal.mods.retainui.compat.ModCompat;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import static org.lwjgl.opengl.GL11.GL_LINEAR;
import static org.lwjgl.opengl.GL11.GL_NEAREST;
import static org.lwjgl.opengl.GL11.GL_ONE;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;

/**
 * An offscreen image of some GUI elements, the window's size or a fraction of
 * it (see {@link Resolution}): drawn into while {@link #bind bound}, then
 * composited over the screen.
 *
 * <p>While a target is bound, {@code GlStateManagerMixin} keeps the elements
 * drawing into it:
 * <ul>
 *   <li>the alpha half of the blend function becomes "over" ({@code ONE, ONE_MINUS_SRC_ALPHA}),
 *       so the image holds premultiplied color with correct coverage, matching {@link #composite};</li>
 *   <li>binding the main framebuffer (as a mod does after drawing into a framebuffer of
 *       its own, e.g. a minimap) binds this image instead;</li>
 *   <li>while this image is the framebuffer being drawn to, viewports and scissor boxes,
 *       given in window pixels, are scaled down to a smaller image.</li>
 * </ul>
 */
public final class CaptureTarget {

    @Nullable
    private static CaptureTarget bound;
    /** True while this class itself binds or sizes a framebuffer: the redirects stand aside. */
    private static boolean internal;
    /** The framebuffer drawing currently goes to, as bound through {@code GlStateManager}. */
    private static int drawFramebuffer;

    @Nullable
    private RenderTarget target;
    private boolean hasImage;
    private int divisor = 1;

    /** What the image holds, for {@link DebugOverlay}. */
    private final String name;

    CaptureTarget(String name) {
        this.name = name;
    }

    /** True while drawing goes into an image of a cache, or is being probed for one (see {@link FrameProbe}). */
    public static boolean isCapturing() {
        return bound != null || FrameProbe.probing();
    }

    /** Set while GUI drawing goes into some image of this mod (a capture or the item atlas). */
    private static boolean drawingImage;

    /** True while drawing goes into an image, whose alpha must be blended "over" (premultiplied). */
    public static boolean writesImage() {
        return bound != null || drawingImage;
    }

    public static void setDrawingImage(boolean drawing) {
        drawingImage = drawing;
    }

    private static boolean scissorTest;
    private static final int[] scissorBox = new int[4];

    public static void recordScissorTest(boolean enabled) {
        scissorTest = enabled;
    }

    public static void recordScissorBox(int x, int y, int width, int height) {
        scissorBox[0] = x;
        scissorBox[1] = y;
        scissorBox[2] = width;
        scissorBox[3] = height;
    }

    /** Puts back the scissor state recorded before something of this mod changed it. */
    public static void restoreScissor(boolean enabled, int[] box) {
        GlStateManager._scissorBox(box[0], box[1], box[2], box[3]);
        if (enabled) {
            GlStateManager._enableScissorTest();
        } else {
            GlStateManager._disableScissorTest();
        }
    }

    /** Puts back a viewport read from {@code GlStateManager}, which already holds it in the image's pixels. */
    public static void restoreViewport(int x, int y, int width, int height) {
        internal = true;
        try {
            RenderSystem.viewport(x, y, width, height);
        } finally {
            internal = false;
        }
    }

    public static boolean scissorTest() {
        return scissorTest;
    }

    public static int[] scissorBox() {
        return scissorBox.clone();
    }

    /**
     * True if, while an image is bound, something bound a framebuffer straight through
     * OpenGL, around {@code GlStateManager} (so the redirect into the image never saw it):
     * what it drew next went past the image. Puts back the framebuffer GL state should hold.
     */
    public static boolean checkBypassed() {
        if (bound == null) {
            return false;
        }
        if (GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) == drawFramebuffer) {
            return false;
        }
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
        return true;
    }

    /** The framebuffer drawing currently goes to. */
    public static int drawFramebuffer() {
        return drawFramebuffer;
    }

    /** True while drawing goes into a smaller image, so window-pixel boxes must be scaled. */
    public static boolean isScaling() {
        return bound != null && !internal && bound.divisor > 1 && drawFramebuffer == bound.target.frameBufferId;
    }

    /** A window-pixel x coordinate (or width) in the bound image's pixels. */
    public static int scaleX(int windowPixels) {
        return (int) Math.round((double) windowPixels * bound.target.width / Minecraft.getInstance().getWindow().getWidth());
    }

    /** A window-pixel y coordinate (or height) in the bound image's pixels. */
    public static int scaleY(int windowPixels) {
        return (int) Math.round((double) windowPixels * bound.target.height / Minecraft.getInstance().getWindow().getHeight());
    }

    /**
     * A framebuffer is about to be bound for drawing: returns the one to bind
     * instead, which is the capturing image when the main framebuffer was asked for.
     */
    public static int redirectFramebuffer(int framebuffer) {
        RenderTarget mainTarget = Minecraft.getInstance().getMainRenderTarget();
        if (mainTarget == null) { // still being created
            drawFramebuffer = framebuffer;
            return framebuffer;
        }
        int main = mainTarget.frameBufferId;
        if (bound != null && !internal && framebuffer == main) {
            framebuffer = bound.target.frameBufferId;
        }
        if (!internal) {
            FrameProbe.offscreen(framebuffer != 0 && framebuffer != main
                    && (bound == null || framebuffer != bound.target.frameBufferId));
        }
        drawFramebuffer = framebuffer;
        return framebuffer;
    }

    /** True if this target holds an image at the size the window and {@code resolution} call for. */
    boolean isValid(Resolution resolution) {
        if (!hasImage || target == null) {
            return false;
        }
        int d = resolution.divisor();
        Window window = Minecraft.getInstance().getWindow();
        return d == divisor && target.width == scaled(window.getWidth(), d) && target.height == scaled(window.getHeight(), d);
    }

    boolean isBound() {
        return bound == this;
    }

    /** Empties the image (resizing it first if needed); the screen stays bound. */
    void clear(GuiGraphics graphics, Resolution resolution) {
        unbind(graphics);
        divisor = resolution.divisor();
        Window window = Minecraft.getInstance().getWindow();
        int width = scaled(window.getWidth(), divisor);
        int height = scaled(window.getHeight(), divisor);
        internal = true;
        try {
            if (target == null) {
                try {
                    target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
                } catch (RuntimeException e) {
                    // the driver can't give us an offscreen image: the caller still draws into the screen
                    ModCompat.framebuffersUnavailable(e);
                    Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
                    hasImage = false;
                    return;
                }
                target.setClearColor(0f, 0f, 0f, 0f);
            } else if (target.width != width || target.height != height) {
                target.resize(width, height, Minecraft.ON_OSX);
            }
            // pixel art stays sharp at whole-GUI-pixel sizes; a half-size image is smoothed
            target.setFilterMode(resolution == Resolution.HALF ? GL_LINEAR : GL_NEAREST);
            target.clear(Minecraft.ON_OSX); // leaves framebuffer 0 bound
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        } finally {
            internal = false;
        }
        hasImage = true;
        DebugOverlay.redrawn(name);
    }

    /** Redirects drawing into this image (after {@link #clear}). */
    void bind(GuiGraphics graphics) {
        if (bound != this && target != null) {
            graphics.flush();
            internal = true;
            try {
                target.bindWrite(true);
            } finally {
                internal = false;
            }
            bound = this;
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
        composite(graphics, graphics.pose().last().pose());
    }

    /** Composites with {@code pose} in place of the current one (e.g. to undo a translation). */
    void composite(GuiGraphics graphics, Matrix4f pose) {
        if (!hasImage || target == null) {
            return;
        }
        float w = graphics.guiWidth();
        float h = graphics.guiHeight();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, target.getColorTextureId());
        Runnable quad = () -> {
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            // the image's rows run bottom-up, so the screen's top samples v = 1
            buffer.addVertex(pose, 0, 0, 0).setUv(0, 1);
            buffer.addVertex(pose, 0, h, 0).setUv(0, 0);
            buffer.addVertex(pose, w, h, 0).setUv(1, 0);
            buffer.addVertex(pose, w, 0, 0).setUv(1, 1);
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        };
        quad.run();
        if (DebugOverlay.enabled()) {
            DebugOverlay.flash(name, target.getColorTextureId(), quad);
        }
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

    private static int scaled(int size, int divisor) {
        return Math.max(1, (size + divisor - 1) / divisor);
    }
}
