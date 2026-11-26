package net.bichal.mods.retainui.config;

import net.bichal.mods.retainui.cache.RefreshMode;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/** Client config ({@code config/retainui-client.toml}), editable from the mod list; changes apply live. */
public final class RetainUIConfig {

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue HUD_CACHE;
    public static final Limit VANILLA;
    public static final Limit DEBUG;
    public static final Limit MODS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> LAYER_RULES;
    public static final Limit JEI;

    /** One cached image's refresh policy. */
    public record Limit(ModConfigSpec.EnumValue<RefreshMode> mode, ModConfigSpec.IntValue maxFps) {
    }

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("The HUD is split into groups, each drawn into its own cached image and redrawn",
                        "only when its refresh mode says it changed, at most maxFps times per second.",
                        "Modes: LIVE (not cached), STATIC (state/input changes only), TICK (also every",
                        "game tick), VIEW (also when the camera moves: minimaps), FRAME (every frame).")
                .push("hudCache");
        HUD_CACHE = builder.comment("Cache the HUD at all.").define("enabled", true);
        VANILLA = limit(builder, "vanilla", "Vanilla HUD layers (hotbar, chat, effects, boss bars...).", RefreshMode.TICK, 60);
        DEBUG = limit(builder, "debug", "The F3 debug screen.", RefreshMode.FRAME, 20);
        MODS = limit(builder, "mods", "Every other mod's HUD layer without a rule of its own.", RefreshMode.VIEW, 30);
        LAYER_RULES = builder
                .comment("Per-layer rules, \"<layer id> <mode> [maxFps]\": the layer gets an image and a",
                        "limit of its own (or is drawn live). Layers drawn live end up beneath the cached HUD.",
                        "e.g. \"xaerominimap:minimap VIEW 30\"")
                .defineListAllowEmpty("layerRules",
                        List.of("minecraft:camera_overlays LIVE", "minecraft:crosshair LIVE"),
                        () -> "modid:layer TICK 20",
                        value -> value instanceof String s && LayerRule.parse(s) != null);
        builder.pop();
        builder.comment("JEI's ingredient list and bookmarks, cached the same way inside inventory screens.",
                        "Mouse movement over the screen also counts as a change (hover highlight).")
                .push("jeiCache");
        JEI = limitValues(builder, RefreshMode.STATIC, 60);
        builder.pop();
        SPEC = builder.build();
    }

    private static Limit limit(ModConfigSpec.Builder builder, String name, String what, RefreshMode mode, int fps) {
        builder.comment(what).push(name);
        Limit limit = limitValues(builder, mode, fps);
        builder.pop();
        return limit;
    }

    private static Limit limitValues(ModConfigSpec.Builder builder, RefreshMode mode, int fps) {
        return new Limit(
                builder.comment("What makes the image stale.").defineEnum("mode", mode),
                builder.comment("Most redraws per second.").defineInRange("maxFps", fps, 1, 1000));
    }

    /** A parsed {@link #LAYER_RULES} entry. */
    public record LayerRule(ResourceLocation layer, RefreshMode mode, int maxFps) {

        public static LayerRule parse(String rule) {
            String[] parts = rule.trim().split("\\s+");
            if (parts.length < 2 || parts.length > 3) {
                return null;
            }
            ResourceLocation layer = ResourceLocation.tryParse(parts[0]);
            if (layer == null) {
                return null;
            }
            try {
                RefreshMode mode = RefreshMode.valueOf(parts[1].toUpperCase(java.util.Locale.ROOT));
                int fps = parts.length == 3 ? Integer.parseInt(parts[2]) : 30;
                return fps < 1 ? null : new LayerRule(layer, mode, fps);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }

    private RetainUIConfig() {
    }
}
