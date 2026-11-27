package net.bichal.mods.retainui.compat;

import net.bichal.mods.retainui.cache.OverlayCache;
import net.bichal.mods.retainui.config.RetainUIConfig;

/**
 * JEI's ingredient list and bookmark grids, which JEI redraws item by item on
 * every frame an inventory screen is open. Hooked by {@code JeiGuiEventHandlerMixin}
 * around the one method that draws both grids; their backgrounds, tooltips and
 * the dragged ingredient are still drawn by JEI every frame.
 */
public final class JeiOverlayCache {

    private static final OverlayCache CACHE = new OverlayCache("JEI", RetainUIConfig.JEI, false, "jei");

    private JeiOverlayCache() {
    }

    public static OverlayCache get() {
        return CACHE;
    }
}
