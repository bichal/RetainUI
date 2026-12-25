package net.bichal.mods.retainui.experimental;

import net.bichal.mods.retainui.RetainUI;
import net.bichal.mods.retainui.hud.HudState;
import net.bichal.mods.stasis.Stasis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.Set;

/** A picture of the open screen, with its tooltips and what other mods add to it. */
public final class ScreenSnapshot {

    /** What draws a screen. */
    @FunctionalInterface
    public interface Drawing {
        void draw(GuiGraphics graphics, float delta);
    }

    private static final Snapshot SNAPSHOT = new Snapshot(true);
    private static final Set<Class<?>> REFUSED = new HashSet<>();

    private static WeakReference<Screen> screen = new WeakReference<>(null);
    private static int reload = -1;
    private static long at;
    private static int moment, mouseX, mouseY;
    /** Of the frames since the last picture. Screens animate by it. */
    private static float elapsed;

    private ScreenSnapshot() {
    }

    /** In place of drawing {@code current}. */
    public static void draw(Screen current, GuiGraphics graphics, int x, int y, float delta, Drawing drawing) {
        if (reload != Stasis.reloads()) {
            reload = Stasis.reloads();
            REFUSED.clear();
        }
        // Without a world there is a panorama behind.
        if (!Experimental.on() || Minecraft.getInstance().level == null || REFUSED.contains(current.getClass())) {
            close();
            drawing.draw(graphics, delta);
            return;
        }
        elapsed += delta;
        long now = System.nanoTime();
        boolean mouseMoved = x != mouseX || y != mouseY;
        if (!screen.refersTo(current) || moment != HudState.moment(graphics)
                || !SNAPSHOT.lasts(now - at, Experimental.screenNanos(mouseMoved))) {
            if (!Snapshot.possible()) {
                drawing.draw(graphics, delta);
                return;
            }
            graphics.flush();
            at = now;
            mouseX = x;
            mouseY = y;
            moment = HudState.moment(graphics);
            if (!screen.refersTo(current)) {
                screen = new WeakReference<>(current);
                elapsed = delta;
            }
            float since = elapsed;
            elapsed = 0;
            String trouble = SNAPSHOT.take(picture -> drawing.draw(picture, since));
            if (trouble != null) {
                REFUSED.add(current.getClass());
                RetainUI.LOGGER.info("{} is drawn in every frame: {}", current.getClass().getName(), trouble);
                drawing.draw(graphics, 0);
                return;
            }
        } else if (current instanceof MouseFollower follower) {
            follower.retainui$follow(x, y);
        }
        SNAPSHOT.show(graphics);
    }

    /** Frees the picture. */
    public static void close() {
        SNAPSHOT.close();
        screen = new WeakReference<>(null);
        elapsed = 0;
    }
}
