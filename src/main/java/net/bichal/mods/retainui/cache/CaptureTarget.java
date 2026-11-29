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
import org.joml.Vector4f;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.function.Predicate;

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

    /**
     * Where the image has content, in GUI pixels (x1, y1, x2, y2), widened by every batch
     * drawn into it: only that part is composited, not a quad over the whole screen.
     */
    private final float[] content = new float[4];
    /** Something drew into the image where its vertices can't be seen: composite all of it. */
    private boolean contentUnknown;
    /** True while a batch whose vertices were measured is drawn (its own VAO bind is expected). */
    private static boolean measuredDraw;
    private static final Vector4f corner = new Vector4f();
    private static final float[] drawn = new float[4];
    private static final Matrix4f transform = new Matrix4f();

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
        content[0] = content[1] = Float.MAX_VALUE;
        content[2] = content[3] = -Float.MAX_VALUE;
        contentUnknown = false;
        DebugOverlay.redrawn(name);
    }

    // ---- where the image has content ----

    /** True while drawing lands in the bound image (not in a framebuffer of some mod's own). */
    private static boolean drawingIntoImage() {
        return bound != null && !internal && bound.target != null && drawFramebuffer == bound.target.frameBufferId;
    }

    /**
     * A batch is about to be drawn: widens the bound image's content by where it lands. The
     * box of its vertices is taken through the projection, view and viewport it is drawn
     * with; the box of the transformed corners holds every transformed vertex, so the result
     * is never smaller than what is drawn.
     */
    public static void onBatch(MeshData mesh) {
        if (!drawingIntoImage()) {
            return;
        }
        measuredDraw = true;
        CaptureTarget image = bound;
        if (image.contentUnknown) {
            return;
        }
        MeshData.DrawState state = mesh.drawState();
        com.mojang.blaze3d.vertex.VertexFormat format = state.format();
        if (state.vertexCount() == 0) {
            return;
        }
        if (!format.contains(VertexFormatElement.POSITION)) {
            image.contentUnknown = true;
            return;
        }
        java.nio.ByteBuffer data = mesh.vertexBuffer().duplicate().order(java.nio.ByteOrder.nativeOrder());
        int base = data.position();
        int stride = format.getVertexSize();
        int offset = format.getOffset(VertexFormatElement.POSITION);
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (int v = 0, at = base + offset; v < state.vertexCount(); v++, at += stride) {
            float x = data.getFloat(at);
            float y = data.getFloat(at + 4);
            float z = data.getFloat(at + 8);
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
            minZ = Math.min(minZ, z);
            maxZ = Math.max(maxZ, z);
        }
        RenderSystem.getProjectionMatrix().mul(RenderSystem.getModelViewMatrix(), transform);
        int imageHeight = image.target.height;
        // an image pixel is `divisor` window pixels, a GUI pixel `scale` of them
        float toGui = (float) (image.divisor / Minecraft.getInstance().getWindow().getGuiScale());
        int vx = GlStateManager.Viewport.x();
        int vy = GlStateManager.Viewport.y();
        int vw = GlStateManager.Viewport.width();
        int vh = GlStateManager.Viewport.height();
        float[] box = image.content;
        for (int i = 0; i < 8; i++) {
            transform.transform(corner.set((i & 1) == 0 ? minX : maxX, (i & 2) == 0 ? minY : maxY,
                    (i & 4) == 0 ? minZ : maxZ, 1f));
            if (corner.w <= 0f || !Float.isFinite(corner.x) || !Float.isFinite(corner.y)) {
                image.contentUnknown = true; // behind a perspective camera: can't be bounded this way
                return;
            }
            // clip space -> the image's pixels (the viewport's y runs up) -> GUI pixels
            float px = vx + (corner.x / corner.w + 1f) * 0.5f * vw;
            float py = imageHeight - (vy + (corner.y / corner.w + 1f) * 0.5f * vh);
            float gx = px * toGui;
            float gy = py * toGui;
            box[0] = Math.min(box[0], gx);
            box[1] = Math.min(box[1], gy);
            box[2] = Math.max(box[2], gx);
            box[3] = Math.max(box[3], gy);
        }
    }

    /** After a batch measured by {@link #onBatch}. */
    public static void afterBatch() {
        measuredDraw = false;
    }

    /**
     * Something is about to draw that {@link #onBatch} does not see (a vertex buffer kept
     * from earlier, a vertex array bound for drawing straight through OpenGL): the image
     * bound is composited whole from now on, until it is cleared.
     */
    public static void unmeasuredDraw() {
        if (!measuredDraw && drawingIntoImage()) {
            bound.contentUnknown = true;
        }
    }

    /**
     * Runs drawing that bypasses the batches (RetainUI's own rows, drawn from Stasis's
     * persistent meshes), then widens the bound image's content by what {@code bounds}
     * puts in its array (x1, y1, x2, y2, GUI pixels) once it is done, unless it returns
     * false (nothing drawn).
     */
    public static void drawWithin(Runnable drawing, Predicate<float[]> bounds) {
        boolean was = measuredDraw;
        measuredDraw = true;
        try {
            drawing.run();
        } finally {
            measuredDraw = was;
        }
        if (drawingIntoImage() && !bound.contentUnknown && bounds.test(drawn)) {
            float[] box = bound.content;
            box[0] = Math.min(box[0], drawn[0]);
            box[1] = Math.min(box[1], drawn[1]);
            box[2] = Math.max(box[2], drawn[2]);
            box[3] = Math.max(box[3], drawn[3]);
        }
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
        // the part with content, a GUI pixel wider on each side (filtering, rounding), or all of it
        float x1 = 0, y1 = 0, x2 = w, y2 = h;
        if (!contentUnknown) {
            if (content[0] > content[2] || content[1] > content[3]) {
                return; // nothing was drawn into it
            }
            x1 = Math.max(0, (float) Math.floor(content[0]) - 1);
            y1 = Math.max(0, (float) Math.floor(content[1]) - 1);
            x2 = Math.min(w, (float) Math.ceil(content[2]) + 1);
            y2 = Math.min(h, (float) Math.ceil(content[3]) + 1);
            if (x1 >= x2 || y1 >= y2) {
                return; // all of it off screen
            }
        }
        // The image is the window's pixels (or 1/divisor of them), and the GUI's size is
        // the window's divided by its scale, rounded up: GUI coordinates are mapped through
        // the scale, not through the GUI's size, or a window whose size isn't a multiple of
        // the scale would have its image stretched by up to a pixel or more.
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        float perGuiX = (float) (scale / divisor / target.width);
        float perGuiY = (float) (scale / divisor / target.height);
        float u1 = x1 * perGuiX, u2 = x2 * perGuiX;
        // the image's rows run bottom-up, so the screen's top samples v = 1
        float v1 = 1f - y1 * perGuiY, v2 = 1f - y2 * perGuiY;
        float qx1 = x1, qy1 = y1, qx2 = x2, qy2 = y2;
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, target.getColorTextureId());
        Runnable quad = () -> {
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            buffer.addVertex(pose, qx1, qy1, 0).setUv(u1, v1);
            buffer.addVertex(pose, qx1, qy2, 0).setUv(u1, v2);
            buffer.addVertex(pose, qx2, qy2, 0).setUv(u2, v2);
            buffer.addVertex(pose, qx2, qy1, 0).setUv(u2, v1);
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
