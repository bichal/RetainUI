package net.bichal.mods.retainui.tuning;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

/**
 * A screen for tuning the HUD while looking at it. Many HUD mods hide while any
 * screen is open (minimaps, Jade), so while the HUD is drawn under one of these the
 * screen is set aside ({@link #hideForHud}), and put back before it is drawn itself
 * ({@link #restore}): the HUD then draws, and refreshes, as with no screen open.
 */
public interface TuningScreen {

    final class Hidden {
        @Nullable
        private static Screen screen;

        private Hidden() {
        }
    }

    /** Start of the HUD: a tuning screen on display is set aside. */
    static void hideForHud() {
        Minecraft mc = Minecraft.getInstance();
        if (Hidden.screen == null && mc.screen instanceof TuningScreen) {
            Hidden.screen = mc.screen;
            mc.screen = null;
        }
    }

    /** End of the HUD (or of the frame, should the HUD not finish): the screen is back. */
    static void restore() {
        if (Hidden.screen != null) {
            Minecraft.getInstance().screen = Hidden.screen;
            Hidden.screen = null;
        }
    }
}
