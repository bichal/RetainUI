package net.bichal.mods.retainui.api;

import net.bichal.mods.retainui.RetainUI;
import net.bichal.mods.retainui.hud.RetainedLayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.jetbrains.annotations.ApiStatus;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** For other mods. Call it from the constructor of yours. */
public final class RetainUIHooks {

    /**
     * Those of vanilla that only change from one tick to the next. The others move with every frame (crosshair, boss
     * bars, titles, action bar, jump and sleep overlays), draw items (hotbar) or show frame times (F3).
     */
    private static final Set<ResourceLocation> LAYERS = new LinkedHashSet<>(List.of(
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
            VanillaGuiLayers.TAB_LIST));

    private static final List<RetainedLayer> RETAINED = new ArrayList<>();

    private RetainUIHooks() {
    }

    /** Those in the HUD, once it is made. */
    public static synchronized List<RetainedLayer> retained() {
        return List.copyOf(RETAINED);
    }

    /**
     * Has RetainUI repeat a layer of yours too. It has to look the same for the whole of a tick, and draw with
     * {@code GuiGraphics}: one that turns out not to is left as it was.
     */
    public static synchronized void retain(ResourceLocation layer) {
        LAYERS.add(layer);
    }

    /**
     * Has RetainUI leave a layer alone, because you animate it or need its events, such as
     * {@code CustomizeGuiOverlayEvent.Chat}, in every frame.
     */
    public static synchronized void leave(ResourceLocation layer) {
        LAYERS.remove(layer);
    }

    @ApiStatus.Internal
    public static synchronized void wrapLayers(RegisterGuiLayersEvent event) {
        for (ResourceLocation id : LAYERS) {
            try {
                event.wrapLayer(id, layer -> {
                    RetainedLayer retained = new RetainedLayer(id, layer);
                    RETAINED.add(retained);
                    return retained;
                });
            } catch (IllegalArgumentException missing) {
                RetainUI.LOGGER.warn("There is no HUD layer {} to retain", id);
            }
        }
    }
}
