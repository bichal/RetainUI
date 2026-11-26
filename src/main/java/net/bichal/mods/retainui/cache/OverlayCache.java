package net.bichal.mods.retainui.cache;

import net.bichal.mods.retainui.config.RetainUIConfig.Limit;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;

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

    private final Limit limit;
    private final Refresher refresher = new Refresher();
    private final CaptureTarget target = new CaptureTarget();
    private List<Object> configSnapshot = List.of();
    private int lastMouseX = Integer.MIN_VALUE;
    private int lastMouseY = Integer.MIN_VALUE;
    private int settleFrames;

    public OverlayCache(Limit limit) {
        this.limit = limit;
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
        if (mode == RefreshMode.LIVE || CaptureTarget.isCapturing()) {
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
        target.composite(graphics);
        return true;
    }

    /** After the overlay drew: if it drew into the image, puts the image on screen. */
    public void end(GuiGraphics graphics) {
        if (target.isBound()) {
            CaptureTarget.unbind(graphics);
            target.composite(graphics);
        }
    }

    /** Frees the image. */
    public void release() {
        target.release();
    }
}
