package net.bichal.mods.retainui.tuning;

import net.bichal.mods.retainui.config.RetainUIConfig;
import net.bichal.mods.retainui.mixin.OptionsSubScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

import java.lang.ref.WeakReference;

/**
 * RetainUI's config screen, with one addition while the debug overlay is on: a button
 * that closes it and lets a HUD element be picked on screen ({@link HudPickerScreen}).
 */
public final class ConfigScreens {

    private static WeakReference<Screen> opened = new WeakReference<>(null);

    private ConfigScreens() {
    }

    /** The mod list's config screen factory. */
    public static Screen create(ModContainer container, Screen parent) {
        Screen screen = new ConfigurationScreen(container, parent);
        opened = new WeakReference<>(screen);
        return screen;
    }

    /**
     * After a screen's widgets are laid out: the pick button on RetainUI's settings, the
     * section screen the config screen opens straight away (RetainUI has one config).
     */
    public static void onInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof ConfigurationScreen.ConfigurationSectionScreen)
                || opened.get() == null
                || ((OptionsSubScreenAccessor) screen).retainui$lastScreen() != opened.get()
                || !RetainUIConfig.DEBUG_OVERLAY.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Button button = Button.builder(Component.translatable("retainui.tuning.pick.button"), b -> {
                    screen.onClose(); // saves the config
                    mc.setScreen(new HudPickerScreen());
                })
                .bounds(screen.width - 116, 6, 110, 20)
                .tooltip(Tooltip.create(Component.translatable(mc.level == null
                        ? "retainui.tuning.pick.button.no_world" : "retainui.tuning.pick.button.tooltip")))
                .build();
        button.active = mc.level != null;
        event.addListener(button);
    }
}
