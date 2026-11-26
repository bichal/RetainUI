package net.bichal.mods.retainui.cache;

/**
 * What makes a cached image stale, from least to most often. Every mode except
 * {@link #LIVE} is also capped by its own refresh-rate limit.
 */
public enum RefreshMode {
    /** Not cached: drawn every frame. */
    LIVE,
    /** Only on a state change: window, GUI scale, F1/F3, screen, hotbar slot, key or mouse input. */
    STATIC,
    /** {@link #STATIC}, plus every client tick (20 per second): game-state HUDs. */
    TICK,
    /** {@link #TICK}, plus whenever the camera moves or turns: minimaps, compasses. */
    VIEW,
    /** Every frame, up to the refresh-rate limit. */
    FRAME;

    boolean followsTicks() {
        return compareTo(TICK) >= 0;
    }

    boolean followsCamera() {
        return compareTo(VIEW) >= 0;
    }
}
