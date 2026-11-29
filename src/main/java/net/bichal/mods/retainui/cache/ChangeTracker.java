package net.bichal.mods.retainui.cache;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * Counters that move when something a cached image may depend on changes; a
 * {@link Refresher} compares them with the values it last refreshed at.
 */
public final class ChangeTracker {

    private static volatile long state;
    private static long ticks;
    private static long camera;
    private static long frames;
    private static long content;
    private static long input;
    private static int displayHz = 60;
    private static long displayHzRead = Long.MIN_VALUE / 2;

    private static int lastStateHash;
    private static double camX, camY, camZ;
    private static float camYaw, camPitch;

    private ChangeTracker() {
    }

    public static long state() {
        return state;
    }

    static long ticks() {
        return ticks;
    }

    static long camera() {
        return camera;
    }

    public static long frames() {
        return frames;
    }

    static long content() {
        return content;
    }

    static long input() {
        return input;
    }

    /**
     * The display's refresh rate, read once a second: GLFW asks the window system for it
     * (a round trip to the X server on Linux), far too slow to ask on every refresh check.
     */
    static int displayHz() {
        return displayHz;
    }

    /** Once per frame, before anything is drawn. */
    public static void onFrame() {
        frames++;
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        if (now - displayHzRead >= 1_000_000_000L) {
            displayHzRead = now;
            displayHz = Math.max(1, mc.getWindow().getRefreshRate());
        }
        // a plain hash over the values (Objects.hash would box each of them every frame)
        int hash = mc.getWindow().getWidth();
        hash = 31 * hash + mc.getWindow().getHeight();
        hash = 31 * hash + Double.hashCode(mc.getWindow().getGuiScale());
        hash = 31 * hash + (mc.options.hideGui ? 1 : 0);
        hash = 31 * hash + (mc.getDebugOverlay().showDebugScreen() ? 1 : 0);
        hash = 31 * hash + System.identityHashCode(mc.screen);
        hash = 31 * hash + System.identityHashCode(mc.level);
        hash = 31 * hash + (mc.player == null ? -1 : mc.player.getInventory().selected);
        if (hash != lastStateHash) {
            lastStateHash = hash;
            state++;
        }
        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 pos = cam.getPosition();
        if (pos.x != camX || pos.y != camY || pos.z != camZ || cam.getYRot() != camYaw || cam.getXRot() != camPitch) {
            camX = pos.x;
            camY = pos.y;
            camZ = pos.z;
            camYaw = cam.getYRot();
            camPitch = cam.getXRot();
            camera++;
        }
    }

    public static void onTick() {
        // while the game is paused nothing a TICK-paced image shows moves: menus, the paused
        // world and the screens over it then follow input and state changes only
        if (!Minecraft.getInstance().isPaused()) {
            ticks++;
        }
        if (HudState.update()) {
            content++;
        }
    }

    /**
     * A key, mouse button or scroll input: anything on screen may react to it, so every
     * image is due, but checked for changes like any other (see {@link ChangeCheck}): only
     * what the input actually changed is redrawn, not every image of the HUD and the screen.
     */
    public static void onInput() {
        input++;
    }

    /** Config change, resource reload: every image is stale. */
    public static void invalidateAll() {
        state++;
    }
}
