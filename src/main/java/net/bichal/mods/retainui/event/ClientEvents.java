package net.bichal.mods.retainui.event;

import net.bichal.mods.retainui.RetainUI;
import net.bichal.mods.retainui.atlas.ItemIconAtlas;
import net.bichal.mods.retainui.cache.CaptureTarget;
import net.bichal.mods.retainui.cache.ChangeTracker;
import net.bichal.mods.retainui.cache.DebugOverlay;
import net.bichal.mods.retainui.cache.FrameProbe;
import net.bichal.mods.retainui.cache.EntityPreviewCache;
import net.bichal.mods.retainui.cache.HudCache;
import net.bichal.mods.retainui.cache.MenuBackdrop;
import net.bichal.mods.retainui.cache.PausedWorld;
import net.bichal.mods.retainui.cache.ScreenCache;
import net.bichal.mods.retainui.cache.SlotGridCache;
import net.bichal.mods.retainui.tuning.ConfigScreens;
import net.bichal.mods.retainui.tuning.TuningScreen;
import net.bichal.mods.retainui.hud.HudGates;
import net.bichal.mods.retainui.render.RetainUIRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.lwjgl.glfw.GLFW;

/**
 * Client hooks: tick, resource reload, the HUD layer swap, and the change
 * signals the caches refresh on (frame state, ticks, input).
 *
 * <p>Only the vanilla layers RetainUI redraws are cancelled, and only while
 * {@link HudGates} says RetainUI draws them; every other layer (hotbar, chat,
 * boss bar, air, effects...) is still drawn by its owner. A cancelled row still claims its
 * height ({@code Gui.leftHeight}/{@code rightHeight}), as the vanilla row would,
 * so the rows stacked above it (air bubbles, other mods' bars) stay in place.
 * RetainUI's own rows are drawn once, by its own layer registered right above
 * the food row, so everything vanilla stacks later (air bubbles, the XP level
 * number, effects, chat...) still renders on top of them, as it would over the
 * vanilla rows.
 *
 * <p>The layer handlers run last on the way in and first on the way out, so the
 * {@link HudCache} only sees layers no other mod cancelled, and its image is
 * on screen before other mods draw on {@code RenderGuiEvent.Post}. The frame
 * starts first, so drawing other mods wrap as a layer of their own from
 * {@code RenderGuiEvent.Pre} (JourneyMap's minimap) is part of it.
 */
@EventBusSubscriber(modid = RetainUI.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {

    private static final int ROW_HEIGHT = 10;
    private static final ResourceLocation HUD_LAYER =
            ResourceLocation.fromNamespaceAndPath(RetainUI.MOD_ID, "hud_rows");

    private ClientEvents() {
    }

    @SubscribeEvent
    public static void onLegendScroll(ScreenEvent.MouseScrolled.Pre event) {
        if (DebugOverlay.scroll(event.getMouseX(), event.getMouseY(), event.getScrollDeltaX(), event.getScrollDeltaY())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLegendArrow(ScreenEvent.KeyPressed.Pre event) {
        if (DebugOverlay.arrow(event.getKeyCode(), true)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        ConfigScreens.onInit(event);
    }

    @SubscribeEvent
    public static void onFrameStart(RenderFrameEvent.Pre event) {
        TuningScreen.restore();
        ChangeTracker.onFrame();
    }

    @SubscribeEvent
    public static void onFrameEnd(RenderFrameEvent.Post event) {
        TuningScreen.restore();
        FrameProbe.endFrame();
        DebugOverlay.drawLegend();
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        ChangeTracker.onInput();
        if (event.getAction() != GLFW.GLFW_RELEASE && Minecraft.getInstance().screen == null) {
            DebugOverlay.arrow(event.getKey(), false);
        }
    }

    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Post event) {
        ChangeTracker.onInput();
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        ChangeTracker.onInput();
    }

    @SubscribeEvent
    public static void onScreenScroll(ScreenEvent.MouseScrolled.Post event) {
        ChangeTracker.onInput();
    }

    @SubscribeEvent
    public static void onScreenTyped(ScreenEvent.CharacterTyped.Post event) {
        ChangeTracker.onInput();
    }

    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        SlotGridCache.release();
        EntityPreviewCache.release();
        ScreenCache.release();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onGuiStart(RenderGuiEvent.Pre event) {
        TuningScreen.hideForHud();
        HudCache.get().beginFrame();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onGuiCancelled(RenderGuiEvent.Pre event) {
        if (event.isCanceled()) {
            TuningScreen.restore(); // no HUD this frame: the screen must still draw
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onGuiDone(RenderGuiEvent.Post event) {
        TuningScreen.restore();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onGuiEnd(RenderGuiEvent.Post event) {
        HudCache.get().endFrame(event.getGuiGraphics());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLayerStart(RenderGuiLayerEvent.Pre event) {
        ResourceLocation layer = event.getName();
        Gui gui = Minecraft.getInstance().gui;
        if (replaceVanillaLayer(layer, gui)
                || HudCache.get().beforeLayer(layer, event.getGuiGraphics(), gui)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLayerEnd(RenderGuiLayerEvent.Post event) {
        HudCache.get().afterLayer(event.getName(), event.getGuiGraphics(), Minecraft.getInstance().gui);
    }

    /** Cancels a vanilla row RetainUI draws itself; it still claims its row height. */
    private static boolean replaceVanillaLayer(ResourceLocation layer, Gui gui) {
        if (layer.equals(VanillaGuiLayers.PLAYER_HEALTH) && HudGates.health()) {
            gui.leftHeight += ROW_HEIGHT;
            return true;
        }
        if (layer.equals(VanillaGuiLayers.ARMOR_LEVEL) && HudGates.armor()) {
            if (Minecraft.getInstance().player.getArmorValue() > 0) {
                gui.leftHeight += ROW_HEIGHT;
            }
            return true;
        }
        if (layer.equals(VanillaGuiLayers.FOOD_LEVEL) && HudGates.food()) {
            gui.rightHeight += ROW_HEIGHT;
            return true;
        }
        return layer.equals(VanillaGuiLayers.EXPERIENCE_BAR) && HudGates.experience();
    }

    /** Registered on the mod bus (see {@link RetainUI}'s constructor). */
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.FOOD_LEVEL, HUD_LAYER, (graphics, partialTick) -> {
            // mod layers don't inherit vanilla's F1 condition
            if (HudGates.any() && !Minecraft.getInstance().options.hideGui) {
                graphics.flush(); // anything vanilla batched so far goes below the rows
                // drawn from a persistent mesh, past the batches: the rows stay in the hotbar's
                // columns (hearts stack upward), which is where a cached image has them
                float center = graphics.guiWidth() / 2f;
                CaptureTarget.drawWithin(center - 92, 0, center + 92, graphics.guiHeight(),
                        RetainUIRenderer.get()::renderHud);
            }
        });
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        ChangeTracker.onTick();
        RetainUIRenderer.get().tick();
    }

    /** Registered on the mod bus (see {@link RetainUI}'s constructor): resource pack reload, F3+T. */
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) (ResourceManager manager) -> {
            RetainUIRenderer.get().onResourcesReloaded();
            ChangeTracker.invalidateAll();
            SlotGridCache.onReload();
            ItemIconAtlas.release();
            PausedWorld.release();
            MenuBackdrop.release();
            ScreenCache.release();
        });
    }
}
