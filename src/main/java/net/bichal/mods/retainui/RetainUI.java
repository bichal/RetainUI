package net.bichal.mods.retainui;

import net.bichal.mods.retainui.event.ClientEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/**
 * Redraws vanilla's health, armor, food and XP rows as persistent Stasis API
 * widgets that re-bake only when their value changes. Client-only: see
 * {@code ClientEvents} for the per-layer replacement and {@code RetainUIRenderer}
 * for the Stasis tree.
 */
@Mod(value = RetainUI.MOD_ID, dist = Dist.CLIENT)
public final class RetainUI {

    public static final String MOD_ID = "retainui";

    public RetainUI(IEventBus modBus) {
        modBus.addListener(ClientEvents::onRegisterReloadListeners);
        modBus.addListener(ClientEvents::onRegisterGuiLayers);
    }
}
