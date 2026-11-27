package net.bichal.mods.retainui.compat;

import net.bichal.mods.retainui.cache.ChangeTracker;
import net.bichal.mods.retainui.cache.OverlayCache;
import net.bichal.mods.retainui.config.RetainUIConfig;
import net.minecraft.client.gui.GuiGraphics;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * EMI's sidebars (the index, favorites, craftables...), which EMI redraws
 * stack by stack on every frame a screen with them is open. Hooked by
 * {@code EmiScreenManagerMixin}: the first sidebar drawn in a frame decides
 * whether the cached image is reused (and every sidebar is skipped) or the
 * sidebars draw into it; {@link #end} after the last one. Sidebar buttons,
 * the search box, tooltips and the dragged stack are still drawn by EMI.
 *
 * <p>EMI's draw context is reached reflectively, so EMI is not needed to
 * build or run this mod.
 */
public final class EmiOverlayCache {

    private static final OverlayCache CACHE = new OverlayCache("EMI", RetainUIConfig.EMI, false, "emi");
    private static MethodHandle raw;
    private static boolean broken;

    private static long frame = -1;
    private static boolean skipping;

    private EmiOverlayCache() {
    }

    /** Before a sidebar draws; returns true if it must be skipped. */
    public static boolean beforePanel(Object context, int mouseX, int mouseY) {
        long now = ChangeTracker.frames();
        if (frame != now) {
            frame = now;
            GuiGraphics graphics = graphics(context);
            skipping = graphics != null && CACHE.begin(graphics, mouseX, mouseY);
        }
        return skipping;
    }

    /** After the last sidebar. */
    public static void afterPanels(Object context) {
        GuiGraphics graphics = graphics(context);
        if (graphics != null) {
            CACHE.end(graphics);
        }
    }

    private static GuiGraphics graphics(Object context) {
        if (broken) {
            return null;
        }
        try {
            if (raw == null) {
                raw = MethodHandles.publicLookup().findVirtual(context.getClass(), "raw", MethodType.methodType(GuiGraphics.class));
            }
            return (GuiGraphics) raw.invoke(context);
        } catch (Throwable e) {
            broken = true; // an EMI version without it: leave EMI alone
            return null;
        }
    }
}
