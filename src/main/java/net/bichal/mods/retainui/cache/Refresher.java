package net.bichal.mods.retainui.cache;

import net.bichal.mods.retainui.config.RetainUIConfig;
import net.minecraft.client.Minecraft;

/**
 * Refresh limiter for one cached image: it is redrawn only once something its
 * {@link RefreshMode} follows has changed, and never more often than its
 * limit. A change that arrives too early is kept pending until the limit
 * allows it.
 *
 * <p>In {@link RefreshMode#CHANGES}, a running HUD animation is capped
 * separately, by the animation limit.
 *
 * <p>The limit is measured in real time or in whole frames (see {@link Pacing}),
 * and can be stretched by a slowdown factor; a factor of 0 freezes the image
 * except for state changes.
 */
final class Refresher {

    private RefreshMode mode = RefreshMode.TICK;
    private int maxFps = 60;
    private int minFps;
    private boolean floorReached;
    private long lastNanos;
    private long lastFrame;
    private long seenState = -1;
    private long seenTicks = -1;
    private long seenCamera = -1;
    private long seenContent = -1;
    private long seenInput = -1;
    private boolean forced = true;
    private boolean followsInput = true;

    void configure(RefreshMode mode, int maxFps) {
        configure(mode, maxFps, 0);
    }

    /** {@code minFps}: redraw at least this often whatever the mode says (0: no floor). */
    void configure(RefreshMode mode, int maxFps, int minFps) {
        this.mode = mode;
        this.maxFps = Math.max(1, maxFps);
        this.minFps = Math.max(0, Math.min(minFps, this.maxFps));
        forced = true;
    }

    /**
     * Whether input (a click, a key) makes the image stale. Off for an image whose owner
     * already tells what the input changed in it, so input alone doesn't redraw it.
     */
    void followInput(boolean follow) {
        followsInput = follow;
    }

    /** True if the last {@link #due} was only because the image reached its fewest redraws per second. */
    boolean floorReached() {
        return floorReached;
    }

    RefreshMode mode() {
        return mode;
    }

    /** Marks the image stale, e.g. because its input moved. */
    void force() {
        forced = true;
    }

    /** True if the image is stale for a reason that must not wait a frame: a state change, input or a forced refresh. */
    boolean urgent() {
        return forced || ChangeTracker.state() != seenState || followsInput && ChangeTracker.input() != seenInput;
    }

    /** True if something changed that redraws every image (a resize, a resource reload, a forced redraw). */
    boolean stateChanged() {
        return ChangeTracker.state() != seenState;
    }

    boolean due(long now, int slowdown) {
        boolean frozen = slowdown <= 0;
        boolean animation = false;
        boolean stale = forced
                || ChangeTracker.state() != seenState
                || !frozen && (mode == RefreshMode.FRAME
                || followsInput && ChangeTracker.input() != seenInput
                || mode.followsTicks() && ChangeTracker.ticks() != seenTicks
                || mode.followsCamera() && ChangeTracker.camera() != seenCamera
                || mode == RefreshMode.CHANGES && (ChangeTracker.content() != seenContent || idleExpired(now)));
        if (!stale && !frozen && mode == RefreshMode.CHANGES && HudState.animating()) {
            stale = true;
            animation = true;
        }
        floorReached = false;
        if (!stale && !frozen && minFps > 0 && now - lastNanos >= 1_000_000_000L / minFps) {
            floorReached = true;
            return true; // the floor is below the limit: no need to pace it
        }
        if (!stale) {
            return false;
        }
        int fps = animation ? Math.min(maxFps, RetainUIConfig.ANIMATION_FPS.get()) : maxFps;
        int factor = Math.max(1, slowdown);
        if (framePaced()) {
            int displayHz = ChangeTracker.displayHz();
            long frames = Math.max(1, Math.round((double) displayHz / fps)) * factor;
            return ChangeTracker.frames() - lastFrame >= frames;
        }
        return now - lastNanos >= 1_000_000_000L / fps * factor;
    }

    private boolean idleExpired(long now) {
        int seconds = RetainUIConfig.IDLE_REFRESH_SECONDS.get();
        return seconds > 0 && now - lastNanos >= seconds * 1_000_000_000L;
    }

    void refreshed(long now) {
        lastNanos = now;
        lastFrame = ChangeTracker.frames();
        seenState = ChangeTracker.state();
        seenTicks = ChangeTracker.ticks();
        seenCamera = ChangeTracker.camera();
        seenContent = ChangeTracker.content();
        seenInput = ChangeTracker.input();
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
