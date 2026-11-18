package net.bichal.mods.retainui.event;

import net.bichal.mods.retainui.render.RetainUIRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.Set;

/**
 * Runtime (game-bus) hooks: tick, resource-reload, and the HUD layer swap.
 *
 * <p>RetainUI used to cancel vanilla's whole {@code Gui.render} at Mixin
 * HEAD, which also silently deleted every vanilla layer it does not
 * reimplement (boss bar, scoreboard, action bar, title/subtitle, sleep
 * overlay, vignette, spectator HUD, ...) -- a real regression, not a
 * "replace what we can" strategy. {@link #onReplaceVanillaLayer} instead
 * cancels only the specific named layers RetainUI actually reimplements
 * (see {@link #REPLACED_LAYERS}, via NeoForge's own per-layer
 * {@code RenderGuiLayerEvent.Pre} -- every other vanilla layer renders
 * completely untouched. {@link #onDrawReplacementLayers} then draws
 * RetainUI's own Stasis-baked versions once, after every vanilla layer
 * (replaced or not) has had its turn, via {@code RenderGuiEvent.Post}.
 */
@EventBusSubscriber(modid = "retainui", bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class ClientEvents {

    private static final Set<net.minecraft.resources.ResourceLocation> REPLACED_LAYERS = Set.of(
            VanillaGuiLayers.PLAYER_HEALTH,
            VanillaGuiLayers.ARMOR_LEVEL,
            VanillaGuiLayers.FOOD_LEVEL,
            VanillaGuiLayers.EXPERIENCE_BAR,
            VanillaGuiLayers.HOTBAR,
            VanillaGuiLayers.CHAT
    );

    private static int lastWidth = -1;
    private static int lastHeight = -1;

    private ClientEvents() {
    }

    @SubscribeEvent
    public static void onReplaceVanillaLayer(RenderGuiLayerEvent.Pre event) {
        if (REPLACED_LAYERS.contains(event.getName())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onDrawReplacementLayers(RenderGuiEvent.Post event) {
        RetainUIRenderer.get().renderHud();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        var window = net.minecraft.client.Minecraft.getInstance().getWindow();
        int width = window.getGuiScaledWidth();
        int height = window.getGuiScaledHeight();
        RetainUIRenderer renderer = RetainUIRenderer.get();
        if (width != lastWidth || height != lastHeight) {
            lastWidth = width;
            lastHeight = height;
            renderer.reload();
        }
        renderer.tick();
    }

    /** Registered on the mod bus (see {@code RetainUI}'s constructor) — resource pack reload / F3+T. */
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new net.minecraft.server.packs.resources.SimplePreparableReloadListener<Void>() {
            @Override
            protected Void prepare(net.minecraft.server.packs.resources.ResourceManager resourceManager,
                                    net.minecraft.util.profiling.ProfilerFiller profiler) {
                return null;
            }

            @Override
            protected void apply(Void object, net.minecraft.server.packs.resources.ResourceManager resourceManager,
                                  net.minecraft.util.profiling.ProfilerFiller profiler) {
                RetainUIRenderer.get().reload();
            }
        });
    }
}
