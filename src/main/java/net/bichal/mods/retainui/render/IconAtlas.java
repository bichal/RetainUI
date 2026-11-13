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

    /** The texture every one of the sprites above actually lives on -- bind this once per mesh, not per icon. */
    public static ResourceLocation atlasTexture() {
        return sprite(HEART_FULL).atlasLocation(); // every HUD sprite shares one atlas
    }

    /** Binds {@link #atlasTexture()} via the real texture object -- for QuadMesh's per-mesh bindTexture callback. */
    public static void bindAtlasTexture() {
        Minecraft.getInstance().getTextureManager().getTexture(atlasTexture()).bind();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    private IconAtlas() {
    }

    /** One real sprite lookup, reused for all four of its UV coordinates -- see {@link IconQuadWriter}. */
    public static TextureAtlasSprite sprite(ResourceLocation id) {
        return Minecraft.getInstance().getGuiSprites().getSprite(id);
    }
}
