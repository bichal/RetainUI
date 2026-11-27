package net.bichal.mods.retainui.cache;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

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

    /** Once per frame, before anything is drawn. */
    public static void onFrame() {
        frames++;
        Minecraft mc = Minecraft.getInstance();
        int hash = Objects.hash(
                mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.getWindow().getGuiScale(),
                mc.options.hideGui, mc.getDebugOverlay().showDebugScreen(),
                System.identityHashCode(mc.screen), System.identityHashCode(mc.level),
                mc.player == null ? -1 : mc.player.getInventory().selected);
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

    /** A key, mouse button or scroll input: anything on screen may react to it. */
    public static void onInput() {
        state++;
    }

    /** Config change, resource reload: every image is stale. */
    public static void invalidateAll() {
        state++;
    }
}
