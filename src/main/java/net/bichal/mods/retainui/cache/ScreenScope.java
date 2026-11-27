package net.bichal.mods.retainui.cache;

import net.bichal.mods.retainui.config.RetainUIConfig;
import net.bichal.mods.retainui.tuning.TuningScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * How much the HUD is slowed down by what covers it: nothing, the chat, an
 * inventory, or a menu (or F1). The result is a divisor for every HUD group's
 * refresh limit; 0 freezes the HUD: it is redrawn only on state changes (the
 * screen opening or closing, a resize...), never for ticks, camera or frames.
 */
public final class ScreenScope {

    private ScreenScope() {
    }

    public static int slowdown() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) {
            return 0; // nothing of the HUD is on screen
        }
        Screen screen = mc.screen;
        if (screen == null || screen instanceof TuningScreen) {
            return 1; // a HUD element being tuned must show its real refresh rate
        }
        if (screen instanceof ChatScreen) {
            return RetainUIConfig.CHAT_SLOWDOWN.get();
        }
        if (screen instanceof AbstractContainerScreen<?>) {
            return RetainUIConfig.CONTAINER_SLOWDOWN.get();
        }
        return RetainUIConfig.MENU_SLOWDOWN.get();
    }
}
