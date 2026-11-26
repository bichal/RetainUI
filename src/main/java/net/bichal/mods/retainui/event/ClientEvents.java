package net.bichal.mods.retainui.event;

import net.bichal.mods.retainui.RetainUI;
import net.bichal.mods.retainui.hud.HudGates;
import net.bichal.mods.retainui.render.RetainUIRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Client hooks: tick, resource reload, and the HUD layer swap.
 *
 * <p>Only the vanilla layers RetainUI redraws are cancelled, and only while
 * {@link HudGates} says RetainUI draws them; every other layer (hotbar, chat,
 * boss bar, air, effects...) renders untouched. A cancelled row still claims its
 * height ({@code Gui.leftHeight}/{@code rightHeight}), as the vanilla row would,
 * so the rows stacked above it (air bubbles, other mods' bars) stay in place.
 * RetainUI's own rows are drawn once, after every layer, on {@code RenderGuiEvent.Post}.
 */
@EventBusSubscriber(modid = RetainUI.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {

    private static final int ROW_HEIGHT = 10;

    private ClientEvents() {
    }

    @SubscribeEvent
    public static void onReplaceVanillaLayer(RenderGuiLayerEvent.Pre event) {
        ResourceLocation layer = event.getName();
        Gui gui = Minecraft.getInstance().gui;
        if (layer.equals(VanillaGuiLayers.PLAYER_HEALTH) && HudGates.health()) {
            gui.leftHeight += ROW_HEIGHT;
            event.setCanceled(true);
        } else if (layer.equals(VanillaGuiLayers.ARMOR_LEVEL) && HudGates.armor()) {
            if (Minecraft.getInstance().player.getArmorValue() > 0) {
                gui.leftHeight += ROW_HEIGHT;
            }
            event.setCanceled(true);
        } else if (layer.equals(VanillaGuiLayers.FOOD_LEVEL) && HudGates.food()) {
            gui.rightHeight += ROW_HEIGHT;
            event.setCanceled(true);
        } else if (layer.equals(VanillaGuiLayers.EXPERIENCE_BAR) && HudGates.experience()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onDrawReplacementLayers(RenderGuiEvent.Post event) {
        if (HudGates.any() && !Minecraft.getInstance().options.hideGui) {
            RetainUIRenderer.get().renderHud();
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        RetainUIRenderer.get().tick();
    }

    /** Registered on the mod bus (see {@link RetainUI}'s constructor): resource pack reload, F3+T. */
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) (ResourceManager manager) ->
                RetainUIRenderer.get().onResourcesReloaded());
    }
}
