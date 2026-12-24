package net.bichal.mods.retainui;

import net.bichal.mods.retainui.api.RetainUIHooks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Puts a {@link net.bichal.mods.retainui.hud.RetainedLayer} around the layers of the HUD that can be repeated. */
@Mod(value = RetainUI.MOD_ID, dist = Dist.CLIENT)
public final class RetainUI {

    public static final String MOD_ID = "retainui";
    public static final Logger LOGGER = LoggerFactory.getLogger("RetainUI");

    public RetainUI(IEventBus modBus) {
        // Last, to go around what other mods put around them.
        modBus.addListener(EventPriority.LOWEST, RegisterGuiLayersEvent.class, RetainUIHooks::wrapLayers);
    }
}
