package net.bichal.mods.retainui.hud;

import net.bichal.mods.stasis.Stasis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.Entity;

import java.lang.ref.WeakReference;

/**
 * Numbers the states of what the HUD and container screens show. The tick covers that of the game; the rest are the
 * things of the client that change between two and have to show at once.
 */
public final class HudState {

    private static int number;
    /** The {@link #moment} of it. */
    private static int moment;
    private static int moments;
    private static boolean known;
    private static int tick, reload, change;
    private static int changes;
    private static int width, height;
    private static int selectedSlot;
    private static boolean hidden, listingPlayers, debugging;
    // Weak, not to keep a world one has left.
    private static WeakReference<Screen> screen = new WeakReference<>(null);
    private static WeakReference<Entity> camera = new WeakReference<>(null);

    private HudState() {
    }

    /** Something happened between two ticks that has to show at once: a click or key in a screen, items from the server. */
    public static void changed() {
        changes++;
    }

    /** Has the present state count as another one. */
    static void forget() {
        known = false;
        changes++;
    }

    /** The mouse wheel turns it at any time. */
    private static int selectedSlot(Minecraft mc) {
        return mc.player == null ? 0 : mc.player.getInventory().selected;
    }

    /** The number of the present state: the same as before if nothing changed, and never one of an older state. */
    public static int current(GuiGraphics graphics) {
        int now = moment(graphics);
        if (!known || tick != Stasis.ticks() || moment != now) {
            known = true;
            tick = Stasis.ticks();
            moment = now;
            number++;
        }
        return number;
    }

    /** The same without the tick: it only changes for what has to show at once. */
    public static int moment(GuiGraphics graphics) {
        return moment(graphics.guiWidth(), graphics.guiHeight());
    }

    public static int moment() {
        var window = Minecraft.getInstance().getWindow();
        return moment(window.getGuiScaledWidth(), window.getGuiScaledHeight());
    }

    private static int moment(int nowWidth, int nowHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (reload == Stasis.reloads() && change == changes && width == nowWidth && height == nowHeight
                && hidden == mc.options.hideGui && listingPlayers == mc.options.keyPlayerList.isDown()
                && debugging == mc.getDebugOverlay().showDebugScreen() && selectedSlot == selectedSlot(mc)
                && screen.refersTo(mc.screen) && camera.refersTo(mc.cameraEntity)) {
            return moments;
        }
        reload = Stasis.reloads();
        change = changes;
        width = nowWidth;
        height = nowHeight;
        hidden = mc.options.hideGui;
        listingPlayers = mc.options.keyPlayerList.isDown();
        debugging = mc.getDebugOverlay().showDebugScreen();
        selectedSlot = selectedSlot(mc);
        if (!screen.refersTo(mc.screen)) {
            screen = new WeakReference<>(mc.screen);
        }
        if (!camera.refersTo(mc.cameraEntity)) {
            camera = new WeakReference<>(mc.cameraEntity);
        }
        return ++moments;
    }
}
