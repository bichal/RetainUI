package net.bichal.mods.retainui.hud;

import net.bichal.mods.retainui.render.IconAtlas;
import net.bichal.mods.stasis.gpu.VertexFormat;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;

import java.nio.ByteBuffer;

/**
 * Shared "write one 2D axis-aligned icon quad" helper used by every vanilla
 * HUD icon widget (health, armor, food, xp, hotbar). Looks its sprite up
 * exactly once per quad (the four UV coordinates all come off that one
 * {@link TextureAtlasSprite}, rather than four separate atlas lookups).
 * Vertex serialization itself is {@link VertexFormat#writeVertex} -- the one
 * place that layout is written, shared with Stasis API's own
 * {@code StasisText}.
 */
final class IconQuadWriter {

    private static final int WHITE = 0xFFFFFFFF;

    private IconQuadWriter() {
    }

    static void writeIcon(ByteBuffer out, ResourceLocation spriteId, float x, float y, float size) {
        writeIcon(out, spriteId, x, y, size, size, WHITE);
    }

    static void writeIcon(ByteBuffer out, ResourceLocation spriteId, float x, float y, float w, float h, int rgba) {
        TextureAtlasSprite sprite = IconAtlas.sprite(spriteId);
        float u0 = sprite.getU0(), u1 = sprite.getU1(), v0 = sprite.getV0(), v1 = sprite.getV1();
        VertexFormat.writeVertex(out, x, y, u0, v0, rgba);
        VertexFormat.writeVertex(out, x + w, y, u1, v0, rgba);
        VertexFormat.writeVertex(out, x, y + h, u0, v1, rgba);
        VertexFormat.writeVertex(out, x + w, y, u1, v0, rgba);
        VertexFormat.writeVertex(out, x + w, y + h, u1, v1, rgba);
        VertexFormat.writeVertex(out, x, y + h, u0, v1, rgba);
    }

    static void writeDegenerate(ByteBuffer out) {
        for (int i = 0; i < 6; i++) {
            VertexFormat.writeDegenerateVertex(out);
        }
    }
}
