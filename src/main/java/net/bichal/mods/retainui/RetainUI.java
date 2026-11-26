package net.bichal.mods.retainui;

import net.bichal.mods.retainui.config.RetainUIConfig;
import net.bichal.mods.retainui.event.ClientEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Redraws vanilla's health, armor, food and XP rows as persistent Stasis API
 * widgets that re-bake only when their value changes. Client-only: see
 * {@code ClientEvents} for the per-layer replacement, {@code RetainUIRenderer}
 * for the Stasis tree and {@code HudCache} for the rest of the HUD.
 */
@Mod(value = RetainUI.MOD_ID, dist = Dist.CLIENT)
public final class RetainUI {

    public static final String MOD_ID = "retainui";

    public RetainUI(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, RetainUIConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(ClientEvents::onRegisterReloadListeners);
        modBus.addListener(ClientEvents::onRegisterGuiLayers);
    }
}
