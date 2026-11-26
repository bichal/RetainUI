package net.bichal.mods.retainui.hud;

import net.bichal.mods.retainui.render.IconAtlas;
import net.bichal.mods.stasis.gpu.VertexFormat;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;

import java.nio.ByteBuffer;

/**
 * Writes one GUI sprite as a quad, the way vanilla's {@code blitSprite} would
 * draw it: one sprite lookup for all four UVs, then {@link VertexFormat#writeQuad}.
 */
final class IconQuadWriter {

    static final int WHITE = 0xFFFFFFFF;

    private IconQuadWriter() {
    }

    /** The whole sprite stretched over {@code w x h} pixels at {@code (x, y)}. */
    static void writeIcon(ByteBuffer out, ResourceLocation spriteId, float x, float y, float w, float h) {
        writeIconCropped(out, spriteId, x, y, w, h, 1f);
    }

    /**
     * Only the left {@code fraction} of the sprite, unscaled: a {@code w}-pixel
     * sprite cropped to {@code w * fraction} pixels, like vanilla's progress bars.
     */
    static void writeIconCropped(ByteBuffer out, ResourceLocation spriteId, float x, float y, float w, float h, float fraction) {
        TextureAtlasSprite sprite = IconAtlas.sprite(spriteId);
        float u0 = sprite.getU0();
        float u1 = u0 + (sprite.getU1() - u0) * fraction;
        VertexFormat.writeQuad(out, x, y, x + w * fraction, y + h, u0, sprite.getV0(), u1, sprite.getV1(), WHITE);
    }
}
