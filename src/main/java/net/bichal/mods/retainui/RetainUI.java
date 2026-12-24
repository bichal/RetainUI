package net.bichal.mods.retainui;

import net.bichal.mods.retainui.api.RetainUIHooks;
import net.bichal.mods.retainui.render.SlotGrid;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Puts a {@link net.bichal.mods.retainui.hud.RetainedLayer} around the layers of the HUD that can be repeated, and tells
 * the {@link SlotGrid} of container screens about input.
 */
@Mod(value = RetainUI.MOD_ID, dist = Dist.CLIENT)
public final class RetainUI {

    public static final String MOD_ID = "retainui";
    public static final Logger LOGGER = LoggerFactory.getLogger("RetainUI");

    public RetainUI(IEventBus modBus) {
        // Last, to go around what other mods put around them.
        modBus.addListener(EventPriority.LOWEST, RegisterGuiLayersEvent.class, RetainUIHooks::wrapLayers);
        // Before the screen gets to see them, which it does before the next frame. Canceled or not.
        slotsFollow(ScreenEvent.MouseButtonPressed.Pre.class);
        slotsFollow(ScreenEvent.MouseButtonReleased.Pre.class);
        slotsFollow(ScreenEvent.MouseDragged.Pre.class);
        slotsFollow(ScreenEvent.MouseScrolled.Pre.class);
        slotsFollow(ScreenEvent.KeyPressed.Pre.class);
        slotsFollow(ScreenEvent.KeyReleased.Pre.class);
        slotsFollow(ScreenEvent.CharacterTyped.Pre.class);
    }

    private static <T extends ScreenEvent> void slotsFollow(Class<T> input) {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, input, event -> SlotGrid.onInput());
    }
}
