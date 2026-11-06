package net.bichal.mods.retainui.hud;

import net.minecraft.resources.ResourceLocation;

import java.nio.ByteBuffer;

import static net.bichal.mods.retainui.render.IconAtlas.u0;
import static net.bichal.mods.retainui.render.IconAtlas.u1;
import static net.bichal.mods.retainui.render.IconAtlas.v0;
import static net.bichal.mods.retainui.render.IconAtlas.v1;

/**
 * Shared "write one 2D axis-aligned icon quad at full opacity" helper used by
 * every vanilla HUD icon widget (health, armor, food). One static method
 * instead of duplicating the six-vertex write six times across widgets.
 */
final class IconQuadWriter {

    private static final int WHITE = 0xFFFFFFFF;

    private IconQuadWriter() {
    }

    static void writeIcon(ByteBuffer out, ResourceLocation sprite, float x, float y, float size) {
        writeIcon(out, sprite, x, y, size, size, WHITE);
    }

    static void writeIcon(ByteBuffer out, ResourceLocation sprite, float x, float y, float w, float h, int rgba) {
        float u0 = u0(sprite), u1 = u1(sprite), v0 = v0(sprite), v1 = v1(sprite);
        vertex(out, x, y, u0, v0, rgba);
        vertex(out, x + w, y, u1, v0, rgba);
        vertex(out, x, y + h, u0, v1, rgba);
        vertex(out, x + w, y, u1, v0, rgba);
        vertex(out, x + w, y + h, u1, v1, rgba);
        vertex(out, x, y + h, u0, v1, rgba);
    }

    static void writeDegenerate(ByteBuffer out) {
        for (int i = 0; i < 6; i++) {
            vertex(out, 0, 0, 0, 0, 0);
        }
    }

    private static void vertex(ByteBuffer out, float x, float y, float u, float v, int rgba) {
        out.putFloat(x).putFloat(y);
        out.putFloat(u).putFloat(v);
        out.putInt(rgba);
        out.putFloat(0f); // atlasLayer: vanilla GUI atlas is a single 2D texture, no array layers
    }
}
