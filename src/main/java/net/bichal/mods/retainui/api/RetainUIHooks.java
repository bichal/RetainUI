package net.bichal.mods.retainui.api;

import net.bichal.mods.retainui.cache.ChangeTracker;
import net.bichal.mods.stasis.api.StasisApi;
import net.bichal.mods.stasis.api.StasisExtensionPoint;
import net.minecraft.resources.ResourceLocation;

/**
 * What other mods can ask of RetainUI.
 *
 * <p>{@link #requestRedraw()}: RetainUI keeps the HUD and screens in images
 * and redraws them when it sees them change. A mod that changes what it draws
 * in a way that can't be seen from the drawing alone (it draws from a
 * framebuffer or a texture of its own, or reads data RetainUI doesn't follow)
 * can ask for a redraw instead of waiting for the next one.
 *
 * <p>The HUD extension calls are a thin wrapper over {@link StasisApi} for
 * third-party HUD elements (minimaps, status bars). They exist separately from
 * calling {@link StasisApi} directly so RetainUI can, in the future, add
 * HUD-specific concerns (corner anchoring, a declared z-order) to the
 * registration call without changing Stasis API's own host-agnostic contract.
 */
public final class RetainUIHooks {

    private RetainUIHooks() {
    }

    /**
     * Redraws every cached image (HUD, screen, overlays) on the next frame, without first
     * checking whether it changed. Cheap to call; calling it every frame turns the caches
     * into plain redraws, so call it when something actually changed. Any thread.
     */
    public static void requestRedraw() {
        ChangeTracker.invalidateAll();
    }

    /** Registers a HUD extension; {@code point} is called each time the HUD tree is built (first tick, every resource reload). */
    public static void registerHudExtension(ResourceLocation id, StasisExtensionPoint point) {
        StasisApi.register(id, point);
    }

    public static void unregisterHudExtension(ResourceLocation id) {
        StasisApi.unregister(id);
    }
}
