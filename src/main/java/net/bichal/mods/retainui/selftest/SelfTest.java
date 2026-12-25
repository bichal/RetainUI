package net.bichal.mods.retainui.selftest;

import net.bichal.mods.retainui.RetainUI;
import net.bichal.mods.retainui.api.RetainUIHooks;
import net.bichal.mods.retainui.experimental.Experimental;
import net.bichal.mods.retainui.hud.RetainedLayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Client self-test ({@code -Dretainui.selftest=true}, Gradle task {@code runSelftest}): opens a flat world, renders
 * every {@link Scenario} with and without the retained layers, compares the pixels, measures the cost of
 * {@code Gui.render}, writes {@code retainui-selftest.txt} and quits. The first line ends with PASS or FAIL.
 * {@code -Dretainui.selftest.scenarios=a,b} limits the run.
 */
@EventBusSubscriber(modid = RetainUI.MOD_ID, value = Dist.CLIENT)
public final class SelfTest {

    static final Logger LOGGER = LoggerFactory.getLogger("RetainUI/SelfTest");

    private static final boolean ENABLED = Boolean.getBoolean("retainui.selftest");
    private static final int SETTLE_TICKS = 50, TIMEOUT_TICKS = 20 * 1800;

    private static final List<String> LINES = new ArrayList<>();
    private static List<Scenario> scenarios;
    private static int ticks, index, waited;
    private static boolean opening, prepared, paused, passed = true, done;

    private SelfTest() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED || done) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        guarded(mc, () -> tick(mc));
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Post event) {
        if (!ENABLED || done || !prepared || waited < SETTLE_TICKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        guarded(mc, () -> capture(mc));
    }

    private static void tick(Minecraft mc) {
        if (++ticks > TIMEOUT_TICKS) {
            fail("timed out after " + TIMEOUT_TICKS + " ticks");
            finish(mc);
        } else if (mc.level == null) {
            if (scenarios != null) {
                fail("thrown out of the world");
                finish(mc);
            } else if (!opening && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
                opening = true;
                TestWorld.open(mc);
            }
        } else if (mc.player == null || mc.screen != null && scenarios == null || !TestWorld.ready(mc)) {
            waited = 0;
        } else if (scenarios == null) {
            TestWorld.freeze(mc);
            if (HudCapture.EXPERIMENTAL) {
                Experimental.force();
            }
            scenarios = selected();
        } else if (index == scenarios.size() && HudCapture.EXPERIMENTAL && !paused) {
            pause(mc);
        } else if (index == scenarios.size()) {
            survey(mc);
        } else if (!prepared) {
            scenarios.get(index).prepare(mc);
            prepared = true;
            waited = 0;
        } else {
            waited++;
        }
    }

    /** Pauses the game, which takes a frame or two, and has frames drawn into it. */
    private static void pause(Minecraft mc) {
        if (!mc.isPaused()) {
            if (mc.screen == null || !mc.screen.isPauseScreen()) {
                mc.setScreen(null);
                mc.pauseGame(false);
            }
            return;
        }
        String wrong = HudCapture.pausedFrames();
        LINES.add("paused-frames: " + (wrong == null ? "PASS" : "FAIL " + wrong));
        passed &= wrong == null;
        paused = true;
        mc.setScreen(null);
    }

    private static void survey(Minecraft mc) {
        try {
            boolean more = Survey.tick(mc, directory(mc), LINES);
            write(mc, "INCOMPLETE FAIL");
            if (!more) {
                passed &= Survey.passed();
                finish(mc);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<Scenario> selected() {
        String wanted = System.getProperty("retainui.selftest.scenarios", "");
        if (wanted.isBlank()) {
            return Scenarios.ALL;
        }
        List<String> names = Arrays.asList(wanted.split(","));
        return Scenarios.ALL.stream().filter(s -> names.contains(s.name())).toList();
    }

    private static void capture(Minecraft mc) {
        Scenario scenario = scenarios.get(index);
        LOGGER.info("Scenario {}", scenario.name());
        try {
            HudCapture.Result result = HudCapture.compare(mc, scenario, directory(mc), scenario.name().equals("stasis"));
            passed &= result.pass() || !scenario.steady();
            LINES.add(scenario.name() + (scenario.steady() ? ": " : ": (not compared) ") + result.describe() + " [" + Scenarios.clientState(mc) + "]");
            if (scenario.benchmark()) {
                passed &= Benchmark.run(mc, scenario.name(), LINES);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        prepared = false;
        write(mc, "INCOMPLETE FAIL");
        index++;
    }

    private static void guarded(Minecraft mc, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException | LinkageError e) {
            LOGGER.error("Self-test crashed", e);
            fail("crashed: " + e);
            finish(mc);
        }
    }

    private static void fail(String reason) {
        passed = false;
        LINES.add(reason);
    }

    private static void finish(Minecraft mc) {
        done = true;
        RetainedLayer.enabled = true;
        List<RetainedLayer> layers = RetainUIHooks.retained();
        if (layers.isEmpty()) {
            fail("no layer is retained");
        }
        layers.stream().filter(RetainedLayer::refused).forEach(layer -> fail("not retained after all: " + layer.id()));
        write(mc, passed ? "PASS" : "FAIL");
        LINES.forEach(LOGGER::info);
        mc.stop();
    }

    private static Path directory(Minecraft mc) {
        return mc.gameDirectory.toPath().resolve("selftest");
    }

    private static void write(Minecraft mc, String verdict) {
        List<String> report = new ArrayList<>(LINES);
        report.add(0, "retainui selftest: " + verdict);
        try {
            Files.write(mc.gameDirectory.toPath().resolve("retainui-selftest.txt"), report);
        } catch (IOException e) {
            LOGGER.error("Cannot write the self-test report", e);
        }
    }
}
