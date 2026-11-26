package net.bichal.mods.retainui.config;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/** Client config ({@code config/retainui-client.toml}), editable from the mod list. */
public final class RetainUIConfig {

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue HUD_CACHE;
    public static final ModConfigSpec.IntValue HUD_CACHE_MAX_FPS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> UNCACHED_LAYERS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("hudCache");
        HUD_CACHE = builder
                .comment("Draw the HUD into an offscreen buffer and reuse it between refreshes,",
                        "instead of redrawing every layer on every frame.")
                .define("enabled", true);
        HUD_CACHE_MAX_FPS = builder
                .comment("How many times per second the cached HUD is redrawn.")
                .defineInRange("maxFps", 60, 1, 1000);
        UNCACHED_LAYERS = builder
                .comment("GUI layers drawn live every frame instead of cached, e.g. a layer that",
                        "blends against the world. They draw beneath the cached HUD.")
                .defineListAllowEmpty("uncachedLayers",
                        List.of("minecraft:camera_overlays", "minecraft:crosshair"),
                        () -> "minecraft:",
                        value -> value instanceof String s && ResourceLocation.tryParse(s) != null);
        builder.pop();
        SPEC = builder.build();
    }

    private RetainUIConfig() {
    }
}
