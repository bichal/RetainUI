package net.bichal.mods.retainui.experimental;

import net.bichal.mods.retainui.RetainUI;
import net.bichal.mods.retainui.hud.RetainedLayer;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The settings of the experimental mode, which is off unless asked for. It takes pictures of the whole HUD and of whole
 * screens, whoever draws them, and shows those for several frames: far less work, for less fluid animations.
 */
public final class Experimental {

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    private static final ModConfigSpec.BooleanValue SNAPSHOTS = BUILDER
            .comment("Takes pictures of the whole HUD and of whole screens, those of other mods too, and shows them for",
                    "several frames. Much faster, but what moves in them does so in steps, and with some mods it may look wrong.")
            .translation("retainui.configuration.snapshots")
            .define("experimental.snapshots", false);
    private static final ModConfigSpec.IntValue HUD_PER_SECOND = perSecond("hudPerSecond", 10, 1,
            "Pictures of the HUD per second. Health, food, the selected slot and the like show at once.");
    private static final ModConfigSpec.IntValue SCREENS_PER_SECOND = perSecond("screensPerSecond", 15, 1,
            "Pictures of the open screen per second while nobody touches it. Clicks and keys show at once.");
    private static final ModConfigSpec.IntValue SCREENS_PER_SECOND_MOUSE = perSecond("screensPerSecondWithMouse", 60, 10,
            "The same while the mouse moves over it.");
    private static final ModConfigSpec.IntValue PAUSED_PER_SECOND = perSecond("pausedPerSecond", 15, 1,
            "Whole frames per second, the world included, while the game is paused and nobody touches anything.");

    public static final ModConfigSpec SPEC = BUILDER.build();

    private static boolean forced, broken;

    private Experimental() {
    }

    private static ModConfigSpec.IntValue perSecond(String name, int value, int least, String comment) {
        return BUILDER.comment(comment).translation("retainui.configuration." + name)
                .defineInRange("experimental." + name, value, least, 240);
    }

    public static boolean on() {
        return RetainedLayer.enabled && !broken && (forced || SPEC.isLoaded() && SNAPSHOTS.getAsBoolean());
    }

    /** On, whatever the file says. For the self-test. */
    public static void force() {
        forced = true;
    }

    /** Off until the game starts again: something that has nothing to do with what is drawn went wrong. */
    static void fail(Throwable cause) {
        broken = true;
        RetainUI.LOGGER.error("The experimental mode does not work here, and is off until the next start", cause);
    }

    static long hudNanos() {
        return nanos(HUD_PER_SECOND);
    }

    static long screenNanos(boolean mouseMoves) {
        return nanos(mouseMoves ? SCREENS_PER_SECOND_MOUSE : SCREENS_PER_SECOND);
    }

    static long pausedNanos() {
        return nanos(PAUSED_PER_SECOND);
    }

    private static long nanos(ModConfigSpec.IntValue perSecond) {
        return 1_000_000_000L / (SPEC.isLoaded() ? perSecond.getAsInt() : perSecond.getDefault());
    }
}
