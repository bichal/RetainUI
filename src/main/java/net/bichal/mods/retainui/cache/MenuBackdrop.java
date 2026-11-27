package net.bichal.mods.retainui.cache;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.bichal.mods.retainui.compat.ModCompat;
import net.bichal.mods.retainui.config.RetainUIConfig;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

/**
 * The blurred backdrop of a menu over the paused game. When the world behind
 * it was not rendered again this frame ({@link PausedWorld}) and no HUD image
 * changed, the blur would produce the same picture as last frame: the picture
 * is kept after the blur and put back instead of running the blur again.
 * Driven by {@code ScreenMixin} around {@code Screen#renderBlurredBackground}.
 */
public final class MenuBackdrop {

    @Nullable
    private static RenderTarget frame;
    private static boolean valid;

    private MenuBackdrop() {
    }

    /** True if the blur need not run: the kept backdrop has been put on screen. */
    public static boolean reuse() {
        Minecraft mc = Minecraft.getInstance();
        if (!RetainUIConfig.PAUSED_WORLD.get() || mc.level == null || !ModCompat.screenAllowed()
                || mc.options.getMenuBackgroundBlurriness() < 1 || CaptureTarget.isCapturing()) {
            release();
            return false;
        }
        RenderTarget main = mc.getMainRenderTarget();
        if (!valid || frame == null || frame.width != main.width || frame.height != main.height
                || !PausedWorld.reusedThisFrame() || HudCache.get().refreshedThisFrame()) {
            valid = false;
            return false;
        }
        PausedWorld.copy(frame, main);
        DebugOverlay.shown("Paused/menu blur");
        return true;
    }

    /** The blur just ran: keep its result if it can be reused. */
    public static void blurred() {
        Minecraft mc = Minecraft.getInstance();
        if (!RetainUIConfig.PAUSED_WORLD.get() || mc.level == null || !mc.isPaused() || !ModCompat.screenAllowed()
                || mc.options.getMenuBackgroundBlurriness() < 1 || CaptureTarget.isCapturing()) {
            return;
        }
        RenderTarget main = mc.getMainRenderTarget();
        if (frame == null || frame.width != main.width || frame.height != main.height) {
            release();
            frame = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            main.bindWrite(false);
        }
        PausedWorld.copy(main, frame);
        DebugOverlay.redrawn("Paused/menu blur");
        valid = true;
    }

    public static void release() {
        valid = false;
        if (frame != null) {
            frame.destroyBuffers();
            frame = null;
        }
    }
}
