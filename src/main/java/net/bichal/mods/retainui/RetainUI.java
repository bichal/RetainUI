package net.bichal.mods.retainui;

import net.bichal.mods.retainui.api.RetainUIHooks;
import net.bichal.mods.retainui.experimental.Experimental;
import net.bichal.mods.retainui.hud.HudState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Puts a {@link net.bichal.mods.retainui.hud.RetainedLayer} around the layers of the HUD that can be repeated, and tells
 * {@link HudState} about input.
 */
@Mod(value = RetainUI.MOD_ID, dist = Dist.CLIENT)
public final class RetainUI {

    public static final String MOD_ID = "retainui";
    public static final Logger LOGGER = LoggerFactory.getLogger("RetainUI");

    public RetainUI(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, Experimental.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        // Last, to go around what other mods put around them.
        modBus.addListener(EventPriority.LOWEST, RegisterGuiLayersEvent.class, RetainUIHooks::wrapLayers);
        // Before the screen gets to see them, which it does before the next frame. Canceled or not.
        showAtOnce(ScreenEvent.MouseButtonPressed.Pre.class);
        showAtOnce(ScreenEvent.MouseButtonReleased.Pre.class);
        showAtOnce(ScreenEvent.MouseDragged.Pre.class);
        showAtOnce(ScreenEvent.MouseScrolled.Pre.class);
        showAtOnce(ScreenEvent.KeyPressed.Pre.class);
        showAtOnce(ScreenEvent.KeyReleased.Pre.class);
        showAtOnce(ScreenEvent.CharacterTyped.Pre.class);
    }

    private static <T extends ScreenEvent> void showAtOnce(Class<T> input) {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, input, event -> HudState.changed());
    }
}
