package net.bichal.mods.retainui;

import net.bichal.mods.retainui.event.ClientEvents;
import net.bichal.mods.retainui.render.RetainUIRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Replaces vanilla's immediate-mode HUD/Screen rendering with persistent
 * Stasis API retained-mode widgets. See {@code ClientEvents} for the
 * per-layer replacement (only the layers RetainUI reimplements are
 * cancelled; every other vanilla layer renders untouched) and
 * {@code RetainUIRenderer} for the owned Stasis tree.
 */
@Mod(RetainUI.MOD_ID)
public final class RetainUI {

    public static final String MOD_ID = "retainui";
    public static final Logger LOGGER = LoggerFactory.getLogger("RetainUI");

    public RetainUI(IEventBus modBus, ModContainer container) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            modBus.addListener(this::onClientSetup);
            modBus.addListener(ClientEvents::onRegisterReloadListeners);
        }
        LOGGER.info("RetainUI loaded");
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        // Build happens lazily on RetainUIRenderer.get()'s first use (tick/render),
        // but build it here too so the HUD tree exists before the first frame
        // rather than being built mid-render on first Gui.render() cancellation.
        event.enqueueWork(() -> RetainUIRenderer.get().buildHudRoot());
    }
}
