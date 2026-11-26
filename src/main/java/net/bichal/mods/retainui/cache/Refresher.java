package net.bichal.mods.retainui.cache;

import net.bichal.mods.retainui.config.RetainUIConfig;
import net.minecraft.client.Minecraft;

/**
 * Refresh limiter for one cached image: it is redrawn only once something its
 * {@link RefreshMode} follows has changed, and never more often than its
 * limit. A change that arrives too early is kept pending until the limit
 * allows it.
 *
 * <p>The limit is measured in real time or in whole frames (see {@link Pacing}),
 * and can be stretched by a slowdown factor; a factor of 0 freezes the image
 * except for state changes.
 */
final class Refresher {

    private RefreshMode mode = RefreshMode.TICK;
    private int maxFps = 60;
    private long lastNanos;
    private long lastFrame;
    private long seenState = -1;
    private long seenTicks = -1;
    private long seenCamera = -1;
    private boolean forced = true;

    void configure(RefreshMode mode, int maxFps) {
        this.mode = mode;
        this.maxFps = Math.max(1, maxFps);
        forced = true;
    }

    RefreshMode mode() {
        return mode;
    }

    /** Marks the image stale, e.g. because its input moved. */
    void force() {
        forced = true;
    }

    boolean due(long now, int slowdown) {
        boolean frozen = slowdown <= 0;
        boolean stale = forced
                || ChangeTracker.state() != seenState
                || !frozen && (mode == RefreshMode.FRAME
                || mode.followsTicks() && ChangeTracker.ticks() != seenTicks
                || mode.followsCamera() && ChangeTracker.camera() != seenCamera);
        if (!stale) {
            return false;
        }
        int factor = Math.max(1, slowdown);
        if (framePaced()) {
            int displayHz = Math.max(1, Minecraft.getInstance().getWindow().getRefreshRate());
            long frames = Math.max(1, Math.round((double) displayHz / maxFps)) * factor;
            return ChangeTracker.frames() - lastFrame >= frames;
        }
        return now - lastNanos >= 1_000_000_000L / maxFps * factor;
    }

    void refreshed(long now) {
        lastNanos = now;
        lastFrame = ChangeTracker.frames();
        seenState = ChangeTracker.state();
        seenTicks = ChangeTracker.ticks();
        seenCamera = ChangeTracker.camera();
        forced = false;
    }

    private static boolean framePaced() {
        return switch (RetainUIConfig.PACING.get()) {
            case FRAMES -> true;
            case TIME -> false;
            case AUTO -> Minecraft.getInstance().options.enableVsync().get();
        };
    }
}
