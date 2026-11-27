package net.bichal.mods.retainui.config;

import net.bichal.mods.retainui.cache.Pacing;
import net.bichal.mods.retainui.cache.RefreshMode;
import net.bichal.mods.retainui.cache.Resolution;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** Client config ({@code config/retainui-client.toml}), editable from the mod list; changes apply live. */
public final class RetainUIConfig {

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue HUD_CACHE;
    public static final ModConfigSpec.EnumValue<Pacing> PACING;
    public static final ModConfigSpec.IntValue CHAT_SLOWDOWN;
    public static final ModConfigSpec.IntValue CONTAINER_SLOWDOWN;
    public static final ModConfigSpec.IntValue MENU_SLOWDOWN;
    public static final ModConfigSpec.IntValue REFRESHES_PER_FRAME;
    public static final ModConfigSpec.IntValue ANIMATION_FPS;
    public static final ModConfigSpec.IntValue IDLE_REFRESH_SECONDS;
    public static final Limit VANILLA;
    public static final Limit DEBUG;
    public static final Limit MODS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> LAYER_RULES;
    public static final Limit JEI;
    public static final Limit EMI;
    public static final Limit CONTAINER;
    public static final Limit ENTITY_PREVIEW;
    public static final Limit PANEL;
    public static final Limit WIDGETS;
    public static final Limit LABELS;
    public static final ModConfigSpec.BooleanValue ITEM_ATLAS;
    public static final ModConfigSpec.BooleanValue PAUSED_WORLD;
    public static final ModConfigSpec.BooleanValue DEBUG_OVERLAY;
    public static final ModConfigSpec.BooleanValue CHECK_CHANGES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_MODS;
    public static final ModConfigSpec.BooleanValue AUTO_DISABLE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ITEM_ATLAS_EXCLUDE;

    /** One cached image's refresh policy, and its size ({@code null}: always full size). */
    public record Limit(ModConfigSpec.EnumValue<RefreshMode> mode, ModConfigSpec.IntValue maxFps,
                        ModConfigSpec.EnumValue<Resolution> resolution) {
    }

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("The HUD is split into groups, each drawn into its own cached image and redrawn",
                        "only when its refresh mode says it changed, at most maxFps times per second.",
                        "Modes: LIVE (not cached), STATIC (state/input changes only), CHANGES (also when",
                        "what the HUD shows changes, checked every tick, and while an animation runs),",
                        "TICK (also every game tick), VIEW (also when the camera moves: minimaps),",
                        "FRAME (every frame).")
                .push("hudCache");
        HUD_CACHE = builder.comment("Cache the HUD at all.").define("enabled", true);
        PACING = builder
                .comment("How refresh limits are measured: TIME (redraws per second), FRAMES (a redraw every",
                        "display-refresh/maxFps frames: evenly spaced under vsync, slower when the game is),",
                        "AUTO (FRAMES with vsync on, TIME otherwise).")
                .defineEnum("pacing", Pacing.AUTO);
        builder.comment("How many times slower the HUD refreshes while something covers it; 0 freezes it",
                        "(redrawn only when the screen opens or closes). F1 always freezes it.")
                .push("slowdown");
        CHAT_SLOWDOWN = builder.defineInRange("chat", 1, 0, 100);
        CONTAINER_SLOWDOWN = builder.defineInRange("inventories", 4, 0, 100);
        MENU_SLOWDOWN = builder.defineInRange("menus", 0, 0, 100);
        builder.pop();
        REFRESHES_PER_FRAME = builder
                .comment("Most groups redrawn in one frame; the rest wait for the next frames (at most 3), so",
                        "their redraws don't pile up in the same frame. State changes never wait. 0: no limit.")
                .defineInRange("refreshesPerFrame", 1, 0, 64);
        ANIMATION_FPS = builder
                .comment("CHANGES mode: most redraws per second while a HUD animation runs (a title, a fading",
                        "chat line or item name, blinking hearts, a cooldown, a boss bar...).")
                .defineInRange("animationFps", 20, 1, 1000);
        IDLE_REFRESH_SECONDS = builder
                .comment("CHANGES mode: redraw at least this often (seconds) for changes the check can't see,",
                        "e.g. a mod's HUD reading data of its own; 0 never.")
                .defineInRange("idleRefresh", 1, 0, 60);
        VANILLA = limit(builder, "vanilla", "Vanilla HUD layers (hotbar, chat, effects, boss bars...).", RefreshMode.CHANGES, 60);
        DEBUG = limit(builder, "debug", "The F3 debug screen.", RefreshMode.FRAME, 20);
        MODS = limit(builder, "mods", "Every other mod's HUD layer without a rule of its own.", RefreshMode.VIEW, 30);
        LAYER_RULES = builder
                .comment("Per-layer rules, \"<layer id> <mode> [maxFps] [resolution] [min=<minFps>] [nocheck]\": the",
                        "layer gets an image and limits of its own (or is drawn live). \"<mod id>:*\" puts all of a",
                        "mod's layers in one image. min= redraws it at least that many times per second; nocheck",
                        "redraws it without checking for changes first. Layers drawn live end up beneath the",
                        "cached HUD. With debugOverlay on, the config screen can also pick a HUD element on",
                        "screen and edit its rule live. e.g. \"xaerohud:hud VIEW 60\", \"inventoryhud:* CHANGES\"")
                .defineListAllowEmpty("layerRules",
                        List.of("minecraft:camera_overlays LIVE", "minecraft:crosshair LIVE", "inventoryhud:* CHANGES 60",
                                "appleskin:* CHANGES 60", "xaerohud:hud VIEW 60", "journeymap:minimap VIEW 60"),
                        () -> "modid:layer TICK 20",
                        value -> value instanceof String s && LayerRule.parse(s) != null);
        builder.pop();
        builder.comment("JEI's ingredient list and bookmarks, cached the same way inside inventory screens.",
                        "Mouse movement over the screen also counts as a change (hover highlight).")
                .push("jeiCache");
        JEI = limitValues(builder, RefreshMode.STATIC, 60, null);
        builder.pop();
        builder.comment("EMI's sidebars (index, favorites, craftables...), cached the same way. Mouse movement",
                        "over the screen also counts as a change.")
                .push("emiCache");
        EMI = limitValues(builder, RefreshMode.STATIC, 60, null);
        builder.pop();
        builder.comment("The items in a container screen's slots (inventories, chests, machines, storage terminals),",
                        "drawn one by one every frame without the cache. CHANGES redraws them when a slot's",
                        "contents change, on input, and once per idle interval. Animated items (glint, cooldown,",
                        "compass, animated textures) and the hovered slot's highlight stay live.")
                .push("containerCache");
        CONTAINER = limitValues(builder, RefreshMode.CHANGES, 60, null);
        builder.pop();
        builder.comment("The 3D player (or entity) preview of inventory screens, kept apart from the slots. It is",
                        "redrawn when it turns to follow the mouse, plus whatever the mode adds: TICK (default)",
                        "keeps its idle animation and armor up to date at the game's tick rate.")
                .push("entityPreviewCache");
        ENTITY_PREVIEW = limitValues(builder, RefreshMode.TICK, 60, null);
        builder.pop();
        builder.comment("A container screen's panel: its background texture, the dimmed world behind it, and what",
                        "it draws on top (furnace flames and arrows, machine gauges). TICK (default) keeps gauges",
                        "up to date at the game's tick rate (with checkChanges, only the ticks where one moved",
                        "redraw it). The entity preview is drawn apart, on top of it.")
                .push("panelCache");
        PANEL = limitValues(builder, RefreshMode.TICK, 60, null);
        builder.pop();
        builder.comment("A screen's widgets (buttons, text fields, lists, mod widgets), in any screen. They are",
                        "drawn as usual while the mouse is over one of them, so hover effects and tooltips stay",
                        "live; otherwise their image is reused.")
                .push("widgetCache");
        WIDGETS = limitValues(builder, RefreshMode.TICK, 60, null);
        builder.pop();
        builder.comment("A container screen's labels (its title, \"Inventory\", and whatever a mod writes there).")
                .push("labelCache");
        LABELS = limitValues(builder, RefreshMode.TICK, 60, null);
        builder.pop();
        CHECK_CHANGES = builder
                .comment("Before redrawing a HUD group or a screen's panel, widgets, labels, entity preview or",
                        "JEI/EMI overlay, run its drawing without drawing it and compare it with the image held: the image is",
                        "redrawn only if something in it changed. Each refresh mode then says how often to check.",
                        "Drawing that can't be compared (a framebuffer of a mod's own) is redrawn as without it.")
                .define("checkChanges", true);
        PAUSED_WORLD = builder
                .comment("While the game is paused behind a menu, render the world once and reuse that frame,",
                        "rendering it again only on input, a state change or the idle refresh. The menu's",
                        "blurred backdrop is kept too, so the blur is not computed again either.")
                .define("pausedWorld", true);
        DEBUG_OVERLAY = builder
                .comment("Show what the caches redraw: each cached image flashes in its own shape when it is",
                        "redrawn (white; yellow or red when it is redrawn often), and a list in the",
                        "bottom-right corner gives each one's redraws per second (scrolled with the arrow keys",
                        "or, with the chat or a menu open, the mouse wheel, Shift for sideways).")
                .define("debugOverlay", false);
        builder.comment("Item icons in the GUI (inventories, JEI, EMI, the hotbar) drawn from an atlas: each item is",
                        "drawn once at the GUI's pixel size, then reused as a single quad. Glinting, animated and",
                        "code-drawn items are drawn as usual.")
                .push("itemAtlas");
        ITEM_ATLAS = builder.define("enabled", true);
        ITEM_ATLAS_EXCLUDE = builder
                .comment("Items always drawn as usual: \"modid:item\", or \"modid:*\" for a whole mod.")
                .defineListAllowEmpty("exclude", List.of(), () -> "modid:item",
                        value -> value instanceof String s && (ResourceLocation.tryParse(s.replace(":*", ":x")) != null));
        builder.pop();
        builder.comment("Mods RetainUI leaves alone, for when one misbehaves with the caches. RetainUI also steps",
                        "aside by itself under renderers it can't work with (VulkanMod, Vivecraft) and leaves the",
                        "HUD and screens to another GUI cache (Exordium).")
                .push("compatibility");
        DISABLED_MODS = builder
                .comment("Mod ids whose HUD layers, screens, overlays and items are drawn as usual, never cached.")
                .defineListAllowEmpty("disabledMods", List.of(), () -> "modid",
                        value -> value instanceof String s && !s.isBlank());
        AUTO_DISABLE = builder
                .comment("Leave a mod alone for the rest of the session when it is caught drawing around a cache",
                        "(binding a framebuffer directly), which would make it flicker or vanish. Logged as a warning.")
                .define("autoDisable", true);
        builder.pop();
        SPEC = builder.build();
    }

    private static Limit limit(ModConfigSpec.Builder builder, String name, String what, RefreshMode mode, int fps) {
        builder.comment(what).push(name);
        Limit limit = limitValues(builder, mode, fps, Resolution.FULL);
        builder.pop();
        return limit;
    }

    private static Limit limitValues(ModConfigSpec.Builder builder, RefreshMode mode, int fps, Resolution resolution) {
        return new Limit(
                builder.comment("What makes the image stale.").defineEnum("mode", mode),
                builder.comment("Most redraws per second.").defineInRange("maxFps", fps, 1, 1000),
                resolution == null ? null : builder
                        .comment("Image size: FULL, HALF, or GUI (one texel per GUI pixel: far less video",
                                "memory, same look for sprites and text, less detail on 3D items and maps).")
                        .defineEnum("resolution", resolution));
    }

    /**
     * A parsed {@link #LAYER_RULES} entry: for one layer, or ({@code layer} null)
     * for every layer of the mod {@code namespace}, which then share one image.
     *
     * <p>Written {@code "<layer id> <mode> [maxFps] [resolution] [min=<minFps>] [nocheck]"}:
     * after the mode, a number is the most redraws per second, a resolution the image's
     * size, {@code min=} the fewest redraws per second (0: none), and {@code nocheck}
     * redraws without checking for changes first.
     */
    public record LayerRule(String namespace, @Nullable ResourceLocation layer, RefreshMode mode, int maxFps,
                            Resolution resolution, int minFps, boolean checks) {

        public static final int DEFAULT_FPS = 30;

        @Nullable
        public static LayerRule parse(String rule) {
            String[] parts = rule.trim().split("\\s+");
            if (parts.length < 2) {
                return null;
            }
            String target = parts[0];
            ResourceLocation layer = null;
            String namespace;
            if (target.endsWith(":*")) {
                namespace = target.substring(0, target.length() - 2);
                if (!ResourceLocation.isValidNamespace(namespace) || namespace.isEmpty()) {
                    return null;
                }
            } else {
                layer = ResourceLocation.tryParse(target);
                if (layer == null) {
                    return null;
                }
                namespace = layer.getNamespace();
            }
            RefreshMode mode;
            try {
                mode = RefreshMode.valueOf(parts[1].toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return null;
            }
            int fps = DEFAULT_FPS;
            int minFps = 0;
            boolean checks = true;
            Resolution resolution = Resolution.FULL;
            for (int i = 2; i < parts.length; i++) {
                String part = parts[i].toLowerCase(Locale.ROOT);
                try {
                    if (part.equals("nocheck")) {
                        checks = false;
                    } else if (part.startsWith("min=")) {
                        minFps = Integer.parseInt(part.substring(4));
                    } else if (Character.isDigit(part.charAt(0))) {
                        fps = Integer.parseInt(part);
                    } else {
                        resolution = Resolution.valueOf(part.toUpperCase(Locale.ROOT));
                    }
                } catch (IllegalArgumentException e) {
                    return null;
                }
            }
            if (fps < 1 || fps > 1000 || minFps < 0 || minFps > fps) {
                return null;
            }
            return new LayerRule(namespace, layer, mode, fps, resolution, minFps, checks);
        }

        /** What the rule applies to: a layer id, or {@code "<mod id>:*"}. */
        public String target() {
            return layer != null ? layer.toString() : namespace + ":*";
        }

        /** The rule as written in the config. */
        @Override
        public String toString() {
            StringBuilder text = new StringBuilder(target()).append(' ').append(mode).append(' ').append(maxFps);
            if (resolution != Resolution.FULL) {
                text.append(' ').append(resolution);
            }
            if (minFps > 0) {
                text.append(" min=").append(minFps);
            }
            if (!checks) {
                text.append(" nocheck");
            }
            return text.toString();
        }
    }

    private RetainUIConfig() {
    }
}
