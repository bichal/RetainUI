package net.bichal.mods.retainui.api;

import net.bichal.mods.stasis.api.StasisApi;
import net.bichal.mods.stasis.api.StasisExtensionPoint;
import net.minecraft.resources.ResourceLocation;

/**
 * RetainUI's own thin wrapper over {@link StasisApi} for third-party HUD
 * elements (minimaps, status bars). Exists separately from calling
 * {@link StasisApi} directly so RetainUI can, in the future, add HUD-specific
 * concerns (corner anchoring, a declared z-order) to the registration call
 * without changing Stasis API's own host-agnostic contract.
 */
public final class RetainUIHooks {

    private RetainUIHooks() {
    }

    /** Registers a HUD extension; {@code point} is called each time the HUD tree is built (first tick, every resource reload). */
    public static void registerHudExtension(ResourceLocation id, StasisExtensionPoint point) {
        StasisApi.register(id, point);
    }

    public static void unregisterHudExtension(ResourceLocation id) {
        StasisApi.unregister(id);
    }
}
