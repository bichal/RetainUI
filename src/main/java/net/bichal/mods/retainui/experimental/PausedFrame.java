package net.bichal.mods.retainui.experimental;

import net.bichal.mods.retainui.hud.HudState;
import net.minecraft.client.Minecraft;

/**
 * While the game is paused nothing moves in the world, and a copy of the last frame will do for the next ones. A copy,
 * because mods draw over the frame once it is done.
 */
public final class PausedFrame {

    private static final FrameCopy COPY = new FrameCopy();
    private static boolean valid, reused;
    private static long at;
    private static int moment;
    private static double mouseX, mouseY;

    private PausedFrame() {
    }

    /** In place of drawing a frame into the game's render target. */
    public static void draw(Runnable frame) {
        Minecraft mc = Minecraft.getInstance();
        if (!Experimental.on() || !mc.isPaused() || mc.getOverlay() != null) {
            close();
            frame.run();
            return;
        }
        long now = System.nanoTime();
        int nowMoment = HudState.moment();
        if (valid && (!reused || now - at < Experimental.pausedNanos()) && moment == nowMoment
                && mouseX == mc.mouseHandler.xpos() && mouseY == mc.mouseHandler.ypos()
                && COPY.fits()) {
            reused = true;
            COPY.restore();
            return;
        }
        frame.run();
        at = now;
        moment = nowMoment;
        mouseX = mc.mouseHandler.xpos();
        mouseY = mc.mouseHandler.ypos();
        try {
            COPY.save();
            valid = true;
            reused = false;
        } catch (RuntimeException e) {
            valid = false;
            Experimental.fail(e);
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    private static void close() {
        valid = false;
        COPY.close();
    }
}
