package net.bichal.mods.retainui.cache;

import net.minecraft.client.Minecraft;

/**
 * Size of a cached image relative to the window. Smaller images take less
 * video memory and fill time; GUI sprites and text are pixel art, so at
 * {@link #GUI} they look the same, while scaled content (3D block items, maps,
 * smooth fonts) loses detail.
 */
public enum Resolution {
    /** One texel per screen pixel. */
    FULL,
    /** Half the width and height: a quarter of the memory, smoothed when shown. */
    HALF,
    /** One texel per GUI pixel: the GUI scale squared times smaller (9x at scale 3). */
    GUI;

    int divisor() {
        return switch (this) {
            case FULL -> 1;
            case HALF -> 2;
            case GUI -> Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
        };
    }
}
