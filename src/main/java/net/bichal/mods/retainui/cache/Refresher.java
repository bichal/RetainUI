package net.bichal.mods.retainui.cache;

/**
 * Refresh limiter for one cached image: it is redrawn only once something its
 * {@link RefreshMode} follows has changed, and never more often than its
 * refresh-rate limit. A change that arrives too early is kept pending until
 * the limit allows it.
 */
final class Refresher {

    private RefreshMode mode = RefreshMode.TICK;
    private long intervalNanos;
    private long lastNanos;
    private long seenState = -1;
    private long seenTicks = -1;
    private long seenCamera = -1;
    private boolean forced = true;

    void configure(RefreshMode mode, int maxFps) {
        this.mode = mode;
        this.intervalNanos = 1_000_000_000L / Math.max(1, maxFps);
        forced = true;
    }

    RefreshMode mode() {
        return mode;
    }

    /** Marks the image stale, e.g. because its input moved. */
    void force() {
        forced = true;
    }

    boolean due(long now) {
        boolean stale = forced
                || mode == RefreshMode.FRAME
                || ChangeTracker.state() != seenState
                || mode.followsTicks() && ChangeTracker.ticks() != seenTicks
                || mode.followsCamera() && ChangeTracker.camera() != seenCamera;
        return stale && now - lastNanos >= intervalNanos;
    }

    void refreshed(long now) {
        lastNanos = now;
        seenState = ChangeTracker.state();
        seenTicks = ChangeTracker.ticks();
        seenCamera = ChangeTracker.camera();
        forced = false;
    }
}
