package net.bichal.mods.retainui.hud;

import net.bichal.mods.stasis.gpu.VertexFormat;
import net.minecraft.resources.ResourceLocation;

import java.nio.ByteBuffer;

import static net.bichal.mods.retainui.render.IconAtlas.u0;
import static net.bichal.mods.retainui.render.IconAtlas.u1;
import static net.bichal.mods.retainui.render.IconAtlas.v0;
import static net.bichal.mods.retainui.render.IconAtlas.v1;

/**
 * Shared "write one 2D axis-aligned icon quad" helper used by every vanilla
 * HUD icon widget (health, armor, food, xp, hotbar). Vertex serialization
 * itself is {@link VertexFormat#writeVertex} -- the one place that layout is
 * written, shared with Stasis API's own {@code StasisText}.
 */
final class IconQuadWriter {

    private static final int WHITE = 0xFFFFFFFF;
    private static final float GUI_ATLAS_LAYER = 0f; // vanilla GUI atlas is a single 2D texture, no array layers

    private IconQuadWriter() {
    }

    static void writeIcon(ByteBuffer out, ResourceLocation sprite, float x, float y, float size) {
        writeIcon(out, sprite, x, y, size, size, WHITE);
    }

    static void writeIcon(ByteBuffer out, ResourceLocation sprite, float x, float y, float w, float h, int rgba) {
        float u0 = u0(sprite), u1 = u1(sprite), v0 = v0(sprite), v1 = v1(sprite);
        VertexFormat.writeVertex(out, x, y, u0, v0, rgba, GUI_ATLAS_LAYER);
        VertexFormat.writeVertex(out, x + w, y, u1, v0, rgba, GUI_ATLAS_LAYER);
        VertexFormat.writeVertex(out, x, y + h, u0, v1, rgba, GUI_ATLAS_LAYER);
        VertexFormat.writeVertex(out, x + w, y, u1, v0, rgba, GUI_ATLAS_LAYER);
        VertexFormat.writeVertex(out, x + w, y + h, u1, v1, rgba, GUI_ATLAS_LAYER);
        VertexFormat.writeVertex(out, x, y + h, u0, v1, rgba, GUI_ATLAS_LAYER);
    }

    static void writeDegenerate(ByteBuffer out) {
        for (int i = 0; i < 6; i++) {
            VertexFormat.writeDegenerateVertex(out);
        }
    }
}
