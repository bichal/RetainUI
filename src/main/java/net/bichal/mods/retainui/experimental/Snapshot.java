package net.bichal.mods.retainui.experimental;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.bichal.mods.retainui.RetainUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * See-through pictures the size of the window, of anything that draws. Unlike a Stasis recording it takes whatever ends
 * up as pixels: entities, scissors, shaders of other mods. What it cannot take is what depends on the pixels below, for
 * there are none: {@code GlStateManagerMixin} tells when something asks for those, and the snapshot is no good.
 */
public final class Snapshot {

    private static final String READS = "it reads what is on the screen", CHANGES = "it changes the colors below";
    /** Pictures one may be cut into. More would take too much video memory. */
    private static final int MOST_PARTS = 8;

    /** The one being taken, or null. */
    private static Snapshot taking;
    /** What the game believes OpenGL blends with, while one is taken. */
    private static boolean blending;
    private static int source, destination, sourceAlpha, destinationAlpha;
    /** A mod draws into a framebuffer of its own. */
    private static boolean elsewhere;

    private final boolean screen;
    /** From the bottom up. There may be more than are used. */
    private final List<Picture> pictures = new ArrayList<>();
    private int parts;
    private String trouble;
    private boolean taken;
    /** Whether it has saved any work yet. */
    private boolean reused;
    /** What is behind has to be blurred first. */
    private boolean blurs;
    /** With it already done, which costs more than the rest. Nobody sees that something blurred lags behind. */
    private final FrameCopy blurred = new FrameCopy();
    private boolean blurredOnce;

    /** @param screen whether it is of a screen, not of the HUD, most of which is empty */
    Snapshot(boolean screen) {
        this.screen = screen;
    }

    /** @return why it is no good, or null if it is. Then {@link #show} does nothing until the next. */
    String take(Consumer<GuiGraphics> content) {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        taken = false;
        reused = false;
        trouble = null;
        blurs = blurredOnce = false;
        parts = 0;
        try {
            if (!pictures.isEmpty() && !fits(main)) {
                close();
            }
            nextPart(main);
            GuiGraphics graphics = new GuiGraphics(mc, buffers);
            beginBlending();
            taking = this;
            try {
                apply();
                content.accept(graphics);
                graphics.flush();
                check();
            } catch (RuntimeException | LinkageError e) {
                RetainUI.LOGGER.warn("A picture of the GUI failed", e);
                trouble("it failed: " + e);
                drain(buffers);
            } finally {
                taking = null;
                endBlending();
            }
            for (int part = 0; part < parts && trouble == null; part++) {
                pictures.get(part).complete();
            }
        } catch (RuntimeException | LinkageError e) {
            Experimental.fail(e);
            trouble = "it is not possible here";
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableScissor();
            main.bindWrite(true);
        }
        taken = trouble == null;
        return trouble;
    }

    /**
     * What is drawn from here on goes into another picture, so that something can be drawn between the two.
     *
     * @return how many are complete, and belong below it
     */
    int cut(GuiGraphics graphics) {
        if (parts == MOST_PARTS) {
            trouble("too much of it cannot be in a picture");
        } else if (trouble == null) {
            graphics.flush();
            check();
            taking = null;
            try {
                nextPart(Minecraft.getInstance().getMainRenderTarget());
            } finally {
                taking = this;
                elsewhere = false;
            }
        }
        return parts - 1;
    }

    private void nextPart(RenderTarget main) {
        if (parts == pictures.size()) {
            pictures.add(new Picture(main.width, main.height, !screen));
        }
        pictures.get(parts++).begin();
    }

    private Picture current() {
        return pictures.get(parts - 1);
    }

    /** What was not drawn yet when something failed must not turn up in what is drawn next. */
    private static void drain(MultiBufferSource.BufferSource buffers) {
        for (int attempt = 0; attempt < 8; attempt++) {
            try {
                buffers.endBatch();
                return;
            } catch (RuntimeException e) {
                // Each attempt gets rid of one render type left halfway.
            }
        }
    }

    /**
     * Whether a picture can be taken in place of drawing now: not inside another, nor when a mod has the GUI drawn into a
     * framebuffer of its own.
     */
    static boolean possible() {
        return taking == null
                && GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) == Minecraft.getInstance().getMainRenderTarget().frameBufferId;
    }

    /** All of it, over what there is. */
    void show(GuiGraphics graphics) {
        show(graphics, 0, parts);
    }

    /** The pictures {@code from} to before {@code to}, over what there is. */
    void show(GuiGraphics graphics, int from, int to) {
        if (!taken || from >= to) {
            return;
        }
        graphics.flush();
        Minecraft mc = Minecraft.getInstance();
        try {
            if (blurredOnce) {
                blurred.restore();
                return;
            }
            if (blurs) {
                mc.gameRenderer.processBlurEffect(mc.getTimer().getGameTimeDeltaTicks());
                mc.getMainRenderTarget().bindWrite(true);
            }
            for (int part = from; part < to; part++) {
                pictures.get(part).show();
            }
            if (blurs) {
                blurred.save();
                blurredOnce = true;
            }
        } catch (RuntimeException | LinkageError e) {
            Experimental.fail(e);
            mc.getMainRenderTarget().bindWrite(true);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
        }
    }

    int parts() {
        return parts;
    }

    /**
     * Whether it can be shown for another frame. When frames take longer than {@code nanos}, it still can once: else each
     * would be taken for nothing, on the computers that can afford it the least.
     */
    boolean lasts(long age, long nanos) {
        if (!fits() || reused && age >= nanos) {
            return false;
        }
        reused = true;
        return true;
    }

    private boolean fits() {
        return taken && fits(Minecraft.getInstance().getMainRenderTarget());
    }

    private boolean fits(RenderTarget main) {
        RenderTarget target = pictures.getFirst().target;
        return target.width == main.width && target.height == main.height;
    }

    /** What is wrong with it so far, while it is being taken. */
    String trouble() {
        check();
        return trouble;
    }

    void close() {
        if (!pictures.isEmpty()) {
            pictures.forEach(Picture::close);
            pictures.clear();
            blurred.close();
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        }
        parts = 0;
        taken = false;
    }

    /** Some mods go around vanilla's own calls, and may leave behind what it knows nothing of. */
    private void check() {
        if (GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != current().target.frameBufferId) {
            trouble("it draws somewhere else");
            current().target.bindWrite(true);
        } else if (!GL11.glIsEnabled(GL11.GL_BLEND)) {
            trouble("it goes around the game's rendering code");
        }
    }

    // What the mixins ask.

    public static boolean isTaking() {
        return taking != null;
    }

    public static void trouble(String reason) {
        if (taking != null && taking.trouble == null) {
            taking.trouble = reason;
        }
    }

    /** Screens do it before anything else, so it can be done to what is on the screen before the picture is. */
    public static void blur() {
        if (taking.screen) {
            taking.blurs = true;
        } else {
            trouble("it blurs what is behind");
        }
    }

    /** Mods that draw into a framebuffer of theirs go back to the game's when they are done. Here that is the picture. */
    public static int framebuffer(int use, int bound) {
        if (taking == null || bound != Minecraft.getInstance().getMainRenderTarget().frameBufferId) {
            return bound;
        }
        if (use == GL30.GL_READ_FRAMEBUFFER) {
            trouble(READS);
        }
        return taking.current().target.frameBufferId;
    }

    public static void onFramebuffer(int use, int bound) {
        if (taking != null && use != GL30.GL_READ_FRAMEBUFFER) {
            elsewhere = bound != taking.current().target.frameBufferId;
            apply();
        }
    }

    public static void onBindTexture(int texture) {
        if (taking != null && texture != 0 && texture == Minecraft.getInstance().getMainRenderTarget().getColorTextureId()) {
            trouble(READS);
        }
    }

    /** It works on the alpha too, in place of blending. Vanilla marks selected text with it. */
    public static void onLogicOp() {
        if (!elsewhere) {
            trouble(CHANGES);
        }
    }

    public static void onBlend(boolean on) {
        if (taking != null) {
            blending = on;
            apply();
        }
    }

    public static void onBlend(int nowSource, int nowDestination, int nowSourceAlpha, int nowDestinationAlpha) {
        if (taking != null) {
            source = nowSource;
            destination = nowDestination;
            sourceAlpha = nowSourceAlpha;
            destinationAlpha = nowDestinationAlpha;
            apply();
        }
    }

    // Blending. What the game asks for decides the colors, but the alpha of a picture is its own matter. The game must not
    // notice, so OpenGL is told directly.

    private static void beginBlending() {
        elsewhere = false;
        blending = GL11.glIsEnabled(GL11.GL_BLEND);
        RenderSystem.defaultBlendFunc();
        source = GL11.GL_SRC_ALPHA;
        destination = GL11.GL_ONE_MINUS_SRC_ALPHA;
        sourceAlpha = GL11.GL_ONE;
        destinationAlpha = GL11.GL_ZERO;
    }

    private static void endBlending() {
        elsewhere = true;
        apply();
        // The game only notes the first two in some of its calls. This leaves it and OpenGL of one mind.
        GlStateManager._blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE);
    }

    private static void apply() {
        if (elsewhere) {
            GL14.glBlendFuncSeparate(source, destination, sourceAlpha, destinationAlpha);
            if (!blending) {
                GL11.glDisable(GL11.GL_BLEND);
                return;
            }
        } else if (!blending) {
            GL14.glBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ZERO, GL11.GL_ZERO);
        } else {
            switch (source) {
                case GL11.GL_ZERO, GL11.GL_ONE, GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_SRC_COLOR, GL11.GL_ONE_MINUS_SRC_COLOR -> { }
                default -> trouble(CHANGES);
            }
            switch (destination) {
                // The last one is light, which covers nothing.
                case GL11.GL_ZERO, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE -> { }
                default -> trouble(CHANGES);
            }
            GL14.glBlendFuncSeparate(source, destination, GL11.GL_ZERO, destination);
        }
        GL11.glEnable(GL11.GL_BLEND);
    }
}
