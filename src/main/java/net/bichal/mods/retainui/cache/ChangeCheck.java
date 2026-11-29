package net.bichal.mods.retainui.cache;

import net.bichal.mods.retainui.config.RetainUIConfig;

/**
 * Whether one cached image is checked for changes ({@link FrameProbe}) or
 * redrawn when its refresh mode calls for it, and what the checks found.
 *
 * <p>An image is redrawn without checking when it is missing, after a state
 * change or a requested redraw, when a check found a change, when it holds
 * drawing that can't be compared, or when it is due only because it reached
 * its fewest redraws per second (which stand for changes a check can't see). One whose checks find changes twice in a row (an
 * animation) skips them for a while, longer each time, until a check finds it
 * unchanged; a single change (a blinking cursor) only redraws it once.
 *
 * <p>The drawing of one image may come in parts (the HUD layers of a group):
 * each part's fingerprint is {@link #add added}, and the whole is compared once
 * all parts are in.
 */
final class ChangeCheck {

    private static final int MAX_UNCHECKED = 16;

    private FrameProbe.Result image = FrameProbe.Result.NONE;
    private boolean redraw = true;
    private int changedChecks;
    private int unchecked;
    private long hash;
    private boolean isVolatile;
    private boolean enabled = true;

    /** The image is due: true to check it, false to redraw it. Starts collecting what it draws either way. */
    boolean check(boolean valid, Refresher refresher) {
        hash = 0;
        isVolatile = false;
        boolean check = valid && enabled && !redraw && !image.isVolatile() && !refresher.stateChanged()
                && !refresher.floorReached() && RetainUIConfig.CHECK_CHANGES.get();
        if (check && unchecked > 0) {
            unchecked--;
            check = false;
        }
        if (!check) {
            redraw = false;
        }
        return check;
    }

    /** One part of the drawing, as {@link FrameProbe#stop} saw it. */
    void add(FrameProbe.Result part) {
        hash = hash * 0x9E3779B97F4A7C15L + part.hash();
        isVolatile |= part.isVolatile();
    }

    /** All of a redraw is in: it is what the image now holds. */
    void captured() {
        image = new FrameProbe.Result(hash, isVolatile);
    }

    /** All of a check is in: true if the image differs, and must be redrawn. */
    boolean changed() {
        if (new FrameProbe.Result(hash, isVolatile).sameAs(image)) {
            changedChecks = 0;
            return false;
        }
        redraw = true;
        changedChecks++;
        unchecked = Math.min(MAX_UNCHECKED, (1 << Math.min(changedChecks - 1, 5)) - 1);
        return true;
    }

    /** False: the image is always redrawn when due, never checked (a rule's {@code nocheck}). */
    void enable(boolean enabled) {
        this.enabled = enabled;
    }

    /** The next due refresh redraws without checking. */
    void redraw() {
        redraw = true;
    }

    /** The image is gone. */
    void reset() {
        image = FrameProbe.Result.NONE;
        redraw = true;
        changedChecks = 0;
        unchecked = 0;
    }
}
