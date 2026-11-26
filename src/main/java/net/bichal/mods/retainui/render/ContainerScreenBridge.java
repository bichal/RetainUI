package net.bichal.mods.retainui.render;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Opt-in registry of Stasis-baked container backgrounds, by exact screen class.
 * {@code AbstractContainerScreenMixin} skips vanilla's {@code renderBg} only for
 * a class registered here; every other container screen (vanilla's and other
 * mods') renders exactly as before. RetainUI registers none itself: this is the
 * hook for mods that bake their own panels.
 */
public final class ContainerScreenBridge {

    private static final Map<Class<?>, Consumer<AbstractContainerScreen<?>>> BACKGROUNDS = new ConcurrentHashMap<>();

    private ContainerScreenBridge() {
    }

    /** Draws {@code renderer} instead of {@code screenClass}'s vanilla background panel. */
    public static <T extends AbstractContainerScreen<?>> void register(Class<T> screenClass, Consumer<AbstractContainerScreen<?>> renderer) {
        BACKGROUNDS.put(screenClass, renderer);
    }

    public static void unregister(Class<? extends AbstractContainerScreen<?>> screenClass) {
        BACKGROUNDS.remove(screenClass);
    }

    /** Draws the registered background of {@code screen}'s class; false (nothing drawn) if there is none. */
    public static boolean renderStasisBackground(AbstractContainerScreen<?> screen) {
        Consumer<AbstractContainerScreen<?>> renderer = BACKGROUNDS.get(screen.getClass());
        if (renderer == null) {
            return false;
        }
        renderer.accept(screen);
        return true;
    }
}
