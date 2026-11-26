package net.bichal.mods.retainui.cache;

/** How a refresh-rate limit is measured. */
public enum Pacing {
    /** {@link #FRAMES} while vsync is on, {@link #TIME} otherwise (uncapped or variable refresh rate). */
    AUTO,
    /** Real time: at most maxFps redraws per second, whenever the frames land. */
    TIME,
    /**
     * Whole frames: a redraw every N frames, N = display refresh rate / maxFps, so
     * redraws are evenly spaced under vsync and slow down with the frame rate.
     */
    FRAMES
}
