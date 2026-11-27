package net.bichal.mods.retainui.cache;

import net.bichal.mods.retainui.compat.ModCompat;
import net.bichal.mods.retainui.config.RetainUIConfig;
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
 *
 * <p>When its refresh mode calls for a redraw, the overlay is first only
 * checked ({@link FrameProbe}): its drawing runs without being drawn and is
 * compared with what went into the image. Only if it differs is the image
 * redrawn, on the next frame (the image on hand is shown meanwhile). An image
 * holding drawing that can't be compared is redrawn directly, as is any image
 * after a state change or a {@link #redraw requested} redraw. So is an image
 * whose checks keep finding changes (an animation): it skips checking for a
 * while, longer each time, until a check finds it unchanged.
 */
public final class OverlayCache {

    private static final int SETTLE_FRAMES = 3;
    private static final int MAX_UNCHECKED = 16;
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
    private final String name;
    /** What went into the image, to compare probes with. */
    private FrameProbe.Result image = FrameProbe.Result.NONE;
    /** A probe found a change, or the image must be redrawn without checking. */
    private boolean redraw = true;
    /** 0: not drawing; 1: drawing into the image; 2: probing. */
    private int phase;
    /** Checks in a row that found a change, and redraws left before checking again. */
    private int changedChecks;
    private int unchecked;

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
        this.name = name;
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
            redraw = true;
        }
        if (FrameProbe.probing()) {
            return false; // inside another cache's probe: part of what it checks
        }
        if (mode == RefreshMode.LIVE || CaptureTarget.isCapturing() || !allowed()) {
            release();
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
        boolean valid = target.isValid(Resolution.FULL);
        if (!valid || refresher.due(now, 1)) {
            boolean check = valid && !redraw && !image.isVolatile() && !refresher.stateChanged()
                    && RetainUIConfig.CHECK_CHANGES.get();
            if (check && unchecked > 0) {
                unchecked--;
                check = false;
            }
            refresher.refreshed(now);
            if (check) {
                graphics.flush();
                FrameProbe.start(true);
                phase = 2;
                DebugOverlay.checked(name);
                return false;
            }
            redraw = false;
            target.clear(graphics, Resolution.FULL);
            target.bind(graphics);
            FrameProbe.start(false);
            phase = 1;
            return false;
        }
        composite(graphics);
        return true;
    }

    /** Redraws the image the next time it is due, without checking it first. */
    public void redraw() {
        redraw = true;
        refresher.force();
    }

    /** After the overlay drew: if it drew into the image, puts the image on screen. */
    public void end(GuiGraphics graphics) {
        if (phase == 2) {
            graphics.flush();
            phase = 0;
            if (FrameProbe.stop().sameAs(image)) {
                changedChecks = 0;
            } else {
                redraw();
                changedChecks++;
                unchecked = Math.min(MAX_UNCHECKED, (1 << Math.min(changedChecks, 5)) - 1);
            }
            composite(graphics);
        } else if (phase == 1) {
            graphics.flush();
            phase = 0;
            image = FrameProbe.stop();
            if (target.isBound()) {
                if (CaptureTarget.checkBypassed()) {
                    caught();
                }
                CaptureTarget.unbind(graphics);
                composite(graphics);
            }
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

    /**
     * True between a {@link #begin} that returned false and {@link #end}, if the drawing goes into
     * the image or is being checked against it (either way, it is not seen on screen as drawn).
     */
    public boolean isCapturing() {
        return phase != 0;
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
        if (phase != 0) {
            FrameProbe.stop();
            phase = 0;
        }
        target.release();
        image = FrameProbe.Result.NONE;
        redraw = true;
        changedChecks = 0;
        unchecked = 0;
    }
}
