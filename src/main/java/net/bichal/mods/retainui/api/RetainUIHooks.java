package net.bichal.mods.retainui.api;

import net.bichal.mods.retainui.RetainUI;
import net.bichal.mods.retainui.hud.MovingItems;
import net.bichal.mods.retainui.hud.RetainedLayer;
import net.bichal.mods.retainui.render.SlotGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.jetbrains.annotations.ApiStatus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** For other mods. Call it from the constructor of yours. */
public final class RetainUIHooks {

    /**
     * Those of vanilla that only change from one tick to the next. The others move with every frame (crosshair, boss
     * bars, titles, action bar, jump and sleep overlays) or are too small to matter.
     */
    private static final Map<ResourceLocation, BooleanSupplier> LAYERS = new LinkedHashMap<>();

    static {
        LAYERS.put(VanillaGuiLayers.HOTBAR, MovingItems::inHotbar);
        LAYERS.put(VanillaGuiLayers.DEBUG_OVERLAY, () -> {
            DebugScreenOverlay debug = Minecraft.getInstance().getDebugOverlay();
            return debug.showFpsCharts() || debug.showNetworkCharts();
        });
        for (ResourceLocation still : List.of(
                VanillaGuiLayers.EXPERIENCE_BAR,
                VanillaGuiLayers.PLAYER_HEALTH,
                VanillaGuiLayers.ARMOR_LEVEL,
                VanillaGuiLayers.FOOD_LEVEL,
                VanillaGuiLayers.VEHICLE_HEALTH,
                VanillaGuiLayers.AIR_LEVEL,
                VanillaGuiLayers.SELECTED_ITEM_NAME,
                VanillaGuiLayers.EXPERIENCE_LEVEL,
                VanillaGuiLayers.EFFECTS,
                VanillaGuiLayers.SCOREBOARD_SIDEBAR,
                VanillaGuiLayers.CHAT,
                VanillaGuiLayers.TAB_LIST)) {
            retain(still);
        }
    }

    private static final List<RetainedLayer> RETAINED = new ArrayList<>();

    private RetainUIHooks() {
    }

    /** Those in the HUD, once it is made. */
    public static synchronized List<RetainedLayer> retained() {
        return List.copyOf(RETAINED);
    }

    /**
     * Has RetainUI repeat a layer of yours too. It has to look the same for the whole of a tick, and draw with
     * {@code GuiGraphics}: one that turns out not to draw with it is left as it was.
     */
    public static synchronized void retain(ResourceLocation layer) {
        retain(layer, () -> false);
    }

    /**
     * The same for one that moves with every frame now and then.
     *
     * @param moving asked at least once per tick: whether the layer has to run in every frame until it says otherwise
     */
    public static synchronized void retain(ResourceLocation layer, BooleanSupplier moving) {
        LAYERS.put(layer, moving);
    }

    /**
     * Has RetainUI leave a layer alone, because you animate it or need its events, such as
     * {@code CustomizeGuiOverlayEvent.Chat}, in every frame.
     */
    public static synchronized void leave(ResourceLocation layer) {
        LAYERS.remove(layer);
    }

    /** Has RetainUI leave the slots of a container screen alone, because it animates them. Subclasses do not count. */
    public static void leave(Class<? extends AbstractContainerScreen<?>> screen) {
        SlotGrid.leave(screen);
    }

    @ApiStatus.Internal
    public static synchronized void wrapLayers(RegisterGuiLayersEvent event) {
        for (ResourceLocation id : LAYERS.keySet()) {
            try {
                event.wrapLayer(id, layer -> {
                    RetainedLayer retained = new RetainedLayer(id, layer, LAYERS.get(id));
                    RETAINED.add(retained);
                    return retained;
                });
            } catch (IllegalArgumentException missing) {
                RetainUI.LOGGER.warn("There is no HUD layer {} to retain", id);
            }
        }
    }
}
