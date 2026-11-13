package net.bichal.mods.retainui.text;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.bichal.mods.stasis.text.GlyphQuad;

import java.util.ArrayList;
import java.util.List;

/**
 * Captures what {@code Font#drawInBatch} would have sent to a real vertex
 * buffer, instead of actually drawing it -- the bridge {@link MinecraftGlyphBaker}
 * uses to turn vanilla's own text shaping (bidi, font fallback, kerning) into
 * Stasis {@link GlyphQuad}s, without reimplementing any of that shaping.
 *
 * <p>Groups every 4 flushed vertices into one quad ({@code BakedGlyph} emits
 * one quad per glyph as 4 vertices). Corners are identified by their (x,y)
 * position -- min/max x and min/max y -- rather than by assuming a fixed
 * emission order, since {@code VertexConsumer}'s contract says nothing about
 * what order a caller emits a quad's corners in. Color is deliberately
 * ignored: {@link net.bichal.mods.stasis.text.StasisText} applies its own
 * {@code rgba} uniformly, so only position and UV are captured.
 */
public final class TextCaptureConsumer implements VertexConsumer {

    private final List<float[]> flushed = new ArrayList<>(); // each: {x, y, u, v}
    private boolean hasPending;
    private float pendingX, pendingY, pendingU, pendingV;

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        flushPending();
        hasPending = true;
        pendingX = x;
        pendingY = y;
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        return this; // ignored -- see class doc
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        pendingU = u;
        pendingV = v;
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        return this; // overlay coordinate, unused for plain text
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        return this; // lightmap coordinate, unused for plain text
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        return this; // text is flat; no lighting normal needed
    }

    private void flushPending() {
        if (hasPending) {
            flushed.add(new float[]{pendingX, pendingY, pendingU, pendingV});
            hasPending = false;
        }
    }

    /** Call once after the {@code Font#drawInBatch} call that fed this consumer returns. */
    public List<GlyphQuad> finishAndCollectQuads() {
        flushPending();
        List<GlyphQuad> quads = new ArrayList<>(flushed.size() / 4);
        for (int i = 0; i + 3 < flushed.size(); i += 4) {
            quads.add(toQuad(flushed.get(i), flushed.get(i + 1), flushed.get(i + 2), flushed.get(i + 3)));
        }
        flushed.clear();
        return quads;
    }

    private static GlyphQuad toQuad(float[] a, float[] b, float[] c, float[] d) {
        float x0 = min4(a[0], b[0], c[0], d[0]);
        float x1 = max4(a[0], b[0], c[0], d[0]);
        float y0 = min4(a[1], b[1], c[1], d[1]);
        float y1 = max4(a[1], b[1], c[1], d[1]);
        // UV for the corner closest to (x0,y0) and (x1,y1) respectively, by
        // matching on position rather than assuming vertex order.
        float u0 = uvAt(a, b, c, d, x0, y0, true);
        float v0 = uvAt(a, b, c, d, x0, y0, false);
        float u1 = uvAt(a, b, c, d, x1, y1, true);
        float v1 = uvAt(a, b, c, d, x1, y1, false);
        return new GlyphQuad(x0, y0, x1, y1, u0, v0, u1, v1);
    }

    private static float uvAt(float[] a, float[] b, float[] c, float[] d, float x, float y, boolean wantU) {
        float best = Float.MAX_VALUE;
        float result = 0f;
        for (float[] v : new float[][]{a, b, c, d}) {
            float dist = Math.abs(v[0] - x) + Math.abs(v[1] - y);
            if (dist < best) {
                best = dist;
                result = wantU ? v[2] : v[3];
            }
        }
        return result;
    }

    private static float min4(float a, float b, float c, float d) {
        return Math.min(Math.min(a, b), Math.min(c, d));
    }

    private static float max4(float a, float b, float c, float d) {
        return Math.max(Math.max(a, b), Math.max(c, d));
    }
}
