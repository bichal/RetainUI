package net.bichal.mods.retainui.cache;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.bichal.mods.retainui.compat.ModCompat;
import net.bichal.mods.retainui.config.RetainUIConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL30;

import static org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_NEAREST;
import static org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER;
import static org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER;

/**
 * While the game is paused behind a menu, nothing in the world moves: the
 * world is rendered once, kept (color and depth), and copied back on the
 * frames after instead of being rendered again. It is rendered again on any
 * state change or input (a video setting changed from the menu, the window
 * resized), at least once per idle interval, and as soon as the game resumes.
 * Driven by {@code GameRendererMixin}.
 */
public final class PausedWorld {

    @Nullable
    private static RenderTarget frame;
    private static boolean valid;
    private static long seenState = -1;
    private static long lastRender;
    private static long reusedFrame = -1;

    private PausedWorld() {
    }

    /** True if the world need not be rendered this frame: the kept frame has been put on screen. */
    public static boolean reuse() {
        Minecraft mc = Minecraft.getInstance();
        if (!RetainUIConfig.PAUSED_WORLD.get() || !mc.isPaused() || mc.screen == null || !ModCompat.cachesEnabled()) {
            if (frame != null) {
                release();
            }
            return false;
        }
        RenderTarget main = mc.getMainRenderTarget();
        long now = Util.getNanos();
        int idle = RetainUIConfig.IDLE_REFRESH_SECONDS.get();
        if (!valid || frame == null || frame.width != main.width || frame.height != main.height
                || ChangeTracker.state() != seenState
                || idle > 0 && now - lastRender >= idle * 1_000_000_000L) {
            valid = false;
            return false;
        }
        copy(frame, main);
        DebugOverlay.shown("World (paused)");
        reusedFrame = ChangeTracker.frames();
        return true;
    }

    /** The world was just rendered while paused: keep it. */
    public static void rendered() {
        Minecraft mc = Minecraft.getInstance();
        if (!RetainUIConfig.PAUSED_WORLD.get() || !mc.isPaused() || mc.screen == null) {
            return;
        }
        RenderTarget main = mc.getMainRenderTarget();
        if (frame == null || frame.width != main.width || frame.height != main.height) {
            release();
            frame = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            if (main.isStencilEnabled()) {
                frame.enableStencil();
            }
            main.bindWrite(true);
        }
        copy(main, frame);
        DebugOverlay.redrawn("World (paused)");
        valid = true;
        seenState = ChangeTracker.state();
        lastRender = Util.getNanos();
    }

    /** True if this frame's world is the kept one, unchanged since the last frame. */
    public static boolean reusedThisFrame() {
        return frame != null && reusedFrame == ChangeTracker.frames();
    }

    static void copy(RenderTarget from, RenderTarget to) {
        GL30.glBindFramebuffer(GL_READ_FRAMEBUFFER, from.frameBufferId);
        GL30.glBindFramebuffer(GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GL30.glBlitFramebuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height,
                GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT, GL_NEAREST);
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    public static void release() {
        valid = false;
        if (frame != null) {
            frame.destroyBuffers();
            frame = null;
        }
    }
}
