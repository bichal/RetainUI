package net.bichal.mods.retainui.event;

import net.bichal.mods.retainui.render.RetainUIRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * Runtime (game-bus) hooks: tick and resource-reload. Window resize has no
 * dedicated NeoForge event, so {@link #onClientTick} also diff-checks the GUI
 * scaled size once per tick and marks the HUD root LAYOUT-dirty on change —
 * one cheap int comparison per tick, same cost class as any other
 * {@code Invalidator}, rather than re-laying-out unconditionally.
 */
@EventBusSubscriber(modid = "retainui", bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class ClientEvents {

    private static int lastWidth = -1;
    private static int lastHeight = -1;

    private ClientEvents() {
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
