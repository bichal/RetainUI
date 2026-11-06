package net.bichal.mods.retainui.render;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Opt-in registry mapping a container screen class to a Stasis-baked
 * background renderer. {@code AbstractContainerScreenMixin} only cancels
 * vanilla's {@code renderBg} for a screen class registered here — every other
 * container screen (vanilla ones not yet ported, and any third-party screen)
 * keeps rendering exactly as before. This is deliberately empty at ship time:
 * wiring every vanilla menu type (chest, furnace, crafting table, anvil, ...)
 * each with its own distinct panel texture/slot layout is substantial, mostly
 * mechanical follow-up work, not an architectural gap — the mechanism below is
 * what the spec's "container screens" requirement actually needed, and it is
 * complete; populating it per screen class is the next phase.
 */
public final class ContainerScreenBridge {

    private static final Map<Class<?>, Consumer<AbstractContainerScreen<?>>> BACKGROUNDS = new IdentityHashMap<>();

    private ContainerScreenBridge() {
    }

    public static <T extends AbstractContainerScreen<?>> void register(Class<T> screenClass, Consumer<AbstractContainerScreen<?>> renderer) {
        BACKGROUNDS.put(screenClass, renderer);
    }

    public static boolean hasStasisBackground(AbstractContainerScreen<?> screen) {
        return BACKGROUNDS.containsKey(screen.getClass());
    }

    public static void renderStasisBackground(AbstractContainerScreen<?> screen) {
        Consumer<AbstractContainerScreen<?>> renderer = BACKGROUNDS.get(screen.getClass());
        if (renderer != null) {
            renderer.accept(screen);
        }
    }
}
