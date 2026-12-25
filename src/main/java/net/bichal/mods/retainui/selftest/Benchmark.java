package net.bichal.mods.retainui.selftest;

import com.sun.management.ThreadMXBean;
import net.bichal.mods.retainui.hud.RetainedLayer;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Cost of drawing the HUD, and the open screen over it, on the render thread, in each {@link Mode}. */
final class Benchmark {

    private static final int ITERATIONS = Integer.getInteger("retainui.selftest.iterations", 2000);
    private static final int ROUNDS = 2;
    private static final ThreadMXBean THREADS = (ThreadMXBean) ManagementFactory.getThreadMXBean();

    private Benchmark() {
    }

    private enum Mode {
        /** Without the mod. */
        VANILLA,
        /** The frames between two ticks, which are most of them. */
        REPEATED,
        /** The first frame of each tick, which records the layers and then draws them. */
        RECORDED;

        void render(Minecraft mc) {
            if (this == RECORDED) {
                RetainedLayer.recordAgain();
            }
            HudCapture.render(mc, this != VANILLA, false);
        }
    }

    /** False when a render left a GL error. */
    static boolean run(Minecraft mc, String scenario, List<String> out) {
        for (Mode mode : Mode.values()) {
            for (int i = 0; i < ITERATIONS; i++) {
                mode.render(mc);
                GL11.glFinish();
            }
        }
        boolean ok = true;
        // Alternating rounds, so a drift of the machine does not favour one side.
        for (int round = 1; round <= ROUNDS; round++) {
            for (Mode mode : Mode.values()) {
                ok &= measure(mc, scenario, mode, round, out);
            }
        }
        RetainedLayer.enabled = true;
        mc.getMainRenderTarget().bindWrite(true);
        return ok;
    }

    private static boolean measure(Minecraft mc, String scenario, Mode mode, int round, List<String> out) {
        long[] wall = new long[ITERATIONS], drawn = new long[ITERATIONS];
        long cpu = 0, allocated = 0;
        long thread = Thread.currentThread().threadId();
        HudCapture.drainErrors();
        for (int i = 0; i < ITERATIONS; i++) {
            // Target setup is the same on both sides and is part of the figures.
            long bytes = THREADS.getThreadAllocatedBytes(thread);
            long cpuStart = THREADS.getCurrentThreadCpuTime();
            long start = System.nanoTime();
            mode.render(mc);
            wall[i] = System.nanoTime() - start;
            cpu += THREADS.getCurrentThreadCpuTime() - cpuStart;
            allocated += THREADS.getThreadAllocatedBytes(thread) - bytes;
            // Until all of it is drawn. It must not pile up either.
            GL11.glFinish();
            drawn[i] = System.nanoTime() - start;
        }
        int error = HudCapture.drainErrors();
        Arrays.sort(wall);
        Arrays.sort(drawn);
        out.add(String.format(Locale.ROOT,
                "%s round %d %s iterations=%d cpuMeanUs=%.1f wallMedianUs=%.1f wallP95Us=%.1f drawnMedianUs=%.1f allocBytesPerFrame=%d glError=%d",
                scenario, round, mode, ITERATIONS, cpu / 1e3 / ITERATIONS, wall[ITERATIONS / 2] / 1e3,
                wall[ITERATIONS * 95 / 100] / 1e3, drawn[ITERATIONS / 2] / 1e3, allocated / ITERATIONS, error));
        return error == GL11.GL_NO_ERROR;
    }
}
