package net.bichal.mods.retainui.render;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Backgrounds for container screens in place of their own {@code renderBg}, by the exact class of the screen. None is
 * registered by RetainUI: vanilla's are one or two quads, which there is nothing to gain from repeating.
 */
public final class ContainerScreenBridge {

    /** Draws what {@code renderBg} would, with what it is given. A Stasis {@code Recording} makes it cheap to repeat. */
    @FunctionalInterface
    public interface Background<T extends AbstractContainerScreen<?>> {
        void render(T screen, GuiGraphics graphics, float partialTick, int mouseX, int mouseY);
    }

    private static final Map<Class<?>, Background<AbstractContainerScreen<?>>> BACKGROUNDS = new ConcurrentHashMap<>();

    private ContainerScreenBridge() {
    }

    public static <T extends AbstractContainerScreen<?>> void register(Class<T> screen, Background<? super T> background) {
        BACKGROUNDS.put(screen, (instance, graphics, partialTick, mouseX, mouseY) ->
                background.render(screen.cast(instance), graphics, partialTick, mouseX, mouseY));
    }

    /** Draws the background registered for {@code screen}. False if there is none. */
    public static boolean render(AbstractContainerScreen<?> screen, GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Background<AbstractContainerScreen<?>> background = BACKGROUNDS.get(screen.getClass());
        if (background == null) {
            return false;
        }
        background.render(screen, graphics, partialTick, mouseX, mouseY);
        return true;
    }
}
