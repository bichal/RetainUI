package net.bichal.mods.retainui.cache;

import net.bichal.mods.retainui.compat.ModCompat;
import net.bichal.mods.retainui.config.RetainUIConfig.Limit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Caches one block of screen drawing (a mod's overlay) in place: the caller
 * wraps the drawing in {@link #begin}/{@link #end} and skips it whenever
 * {@code begin} returns true, in which case the cached image has already been
 * drawn where the overlay would have been. Mouse movement counts as a change,
 * since overlays highlight what is under the cursor.
 */
public final class OverlayCache {

    private static final int SETTLE_FRAMES = 3;
    private static final Matrix4f SCREEN = new Matrix4f();

    private final Limit limit;
    private final boolean screenSpace;
    @Nullable
    private final String owner;
    private final Refresher refresher = new Refresher();
    private final CaptureTarget target;
    private List<Object> configSnapshot = List.of();
    private int lastMouseX = Integer.MIN_VALUE;
    private int lastMouseY = Integer.MIN_VALUE;
    private int settleFrames;

    public OverlayCache(String name, Limit limit) {
        this(name, limit, false, null);
    }

    public OverlayCache(String name, Limit limit, boolean screenSpace) {
        this(name, limit, screenSpace, null);
    }

    /**
     * @param name        what it holds, for the debug overlay
     * @param screenSpace composite the image without the current pose: for drawing that
     *                    happens under a translation (e.g. a container's labels), which the
     *                    captured image already holds
     * @param owner       the mod that draws what is cached, or null for the screen on display's mod
     */
    public OverlayCache(String name, Limit limit, boolean screenSpace, @Nullable String owner) {
        this.target = new CaptureTarget(name);
        this.limit = limit;
        this.screenSpace = screenSpace;
        this.owner = owner;
    }

    /** Returns true if the overlay must not draw this frame: its cached image was drawn instead. */
    public boolean begin(GuiGraphics graphics, int mouseX, int mouseY) {
        RefreshMode mode = limit.mode().get();
        int maxFps = limit.maxFps().get();
        List<Object> snapshot = List.of(mode, maxFps);
        if (!snapshot.equals(configSnapshot)) {
            configSnapshot = snapshot;
            refresher.configure(mode, maxFps);
        }
        if (mode == RefreshMode.LIVE || CaptureTarget.isCapturing() || !allowed()) {
            target.release();
            return false;
        }
        if (mouseX != lastMouseX || mouseY != lastMouseY) {
            lastMouseX = mouseX;
            lastMouseY = mouseY;
            settleFrames = SETTLE_FRAMES;
        }
        if (settleFrames > 0) {
            // overlays may update what is hovered a frame late: keep redrawing until it settles
            settleFrames--;
            refresher.force();
        }
        long now = Util.getNanos();
        if (refresher.due(now, 1) || !target.isValid(Resolution.FULL)) {
            target.clear(graphics, Resolution.FULL);
            target.bind(graphics);
            refresher.refreshed(now);
            return false;
        }
        composite(graphics);
        return true;
    }

    /** After the overlay drew: if it drew into the image, puts the image on screen. */
    public void end(GuiGraphics graphics) {
        if (target.isBound()) {
            if (CaptureTarget.checkBypassed()) {
                caught();
            }
            CaptureTarget.unbind(graphics);
            composite(graphics);
        }
    }

    private boolean allowed() {
        return owner == null ? ModCompat.screenAllowed() : ModCompat.guiCachesEnabled() && ModCompat.allowed(owner);
    }

    private void caught() {
        Screen screen = Minecraft.getInstance().screen;
        if (owner != null) {
            ModCompat.caught(owner, owner, owner);
        } else if (screen != null) {
            ModCompat.caught(ModCompat.modOf(screen.getClass()), screen.getClass().getName(), "screen");
        }
    }

    /** True between a {@link #begin} that returned false and {@link #end}, if the drawing goes into the image. */
    public boolean isCapturing() {
        return target.isBound();
    }

    private void composite(GuiGraphics graphics) {
        if (screenSpace) {
            target.composite(graphics, SCREEN);
        } else {
            target.composite(graphics);
        }
    }

    /** Frees the image. */
    public void release() {
        target.release();
    }
}
