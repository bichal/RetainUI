package net.bichal.mods.retainui.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;

/**
 * Resolves a vanilla GUI sprite id to its atlas UV rectangle via Minecraft's own
 * {@code GuiSpriteManager}, so RetainUI's baked quads sample exactly the
 * texture vanilla would have blitted — no separate texture, no extra binds.
 *
 * <p>Sprite ids below match the HUD sprite set introduced by Mojang's 1.21 GUI
 * overhaul ({@code assets/minecraft/textures/gui/sprites/hud/...}). Pinned here
 * as a single lookup point rather than scattered through each widget so a
 * future Minecraft version's renamed sprite only needs updating in one place.
 */
public final class IconAtlas {

    public static final ResourceLocation HEART_FULL = id("hud/heart/full");
    public static final ResourceLocation HEART_HALF = id("hud/heart/half");
    public static final ResourceLocation HEART_CONTAINER = id("hud/heart/container");
    public static final ResourceLocation ARMOR_FULL = id("hud/armor_full");
    public static final ResourceLocation ARMOR_HALF = id("hud/armor_half");
    public static final ResourceLocation ARMOR_EMPTY = id("hud/armor_empty");
    public static final ResourceLocation FOOD_FULL = id("hud/food_full");
    public static final ResourceLocation FOOD_HALF = id("hud/food_half");
    public static final ResourceLocation FOOD_EMPTY = id("hud/food_empty");
    public static final ResourceLocation XP_BAR_BACKGROUND = id("hud/experience_bar_background");
    public static final ResourceLocation XP_BAR_PROGRESS = id("hud/experience_bar_progress");
    public static final ResourceLocation HOTBAR = id("hud/hotbar");
    public static final ResourceLocation HOTBAR_SELECTION = id("hud/hotbar_selection");

    private static ResourceLocation id(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    private IconAtlas() {
    }

    public static TextureAtlasSprite sprite(ResourceLocation id) {
        return Minecraft.getInstance().getGuiSprites().getSprite(id);
    }

    public static float u0(ResourceLocation id) {
        return sprite(id).getU0();
    }

    public static float u1(ResourceLocation id) {
        return sprite(id).getU1();
    }

    public static float v0(ResourceLocation id) {
        return sprite(id).getV0();
    }

    public static float v1(ResourceLocation id) {
        return sprite(id).getV1();
    }
}
