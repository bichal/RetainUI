package net.bichal.mods.retainui.text;

import net.bichal.mods.stasis.text.GlyphQuad;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code VertexConsumer}'s contract says nothing about which order a caller
 * emits a quad's four corners in -- these tests feed the same quad in several
 * plausible orders (row-major, column-major, reversed) and check every one
 * decodes to the same {@link GlyphQuad}, since {@code BakedGlyph.render}'s
 * actual emission order isn't part of any public contract this project can
 * pin to.
 */
class TextCaptureConsumerTest {

    private static final float TL_X = 10, TL_Y = 20, TL_U = 0.1f, TL_V = 0.2f;
    private static final float BR_X = 30, BR_Y = 50, BR_U = 0.4f, BR_V = 0.6f;

    private static void feed(TextCaptureConsumer c, float x, float y, float u, float v) {
        c.addVertex(x, y, 0f);
        c.setUv(u, v);
    }

    private static void assertDecodesToTheExpectedQuad(GlyphQuad quad) {
        assertEquals(TL_X, quad.x0(), 0.001f);
        assertEquals(TL_Y, quad.y0(), 0.001f);
        assertEquals(BR_X, quad.x1(), 0.001f);
        assertEquals(BR_Y, quad.y1(), 0.001f);
        assertEquals(TL_U, quad.u0(), 0.001f);
        assertEquals(TL_V, quad.v0(), 0.001f);
        assertEquals(BR_U, quad.u1(), 0.001f);
        assertEquals(BR_V, quad.v1(), 0.001f);
    }

    @Test
    void rowMajorOrderDecodesCorrectly() {
        // top-left, top-right, bottom-left, bottom-right
        TextCaptureConsumer c = new TextCaptureConsumer();
        feed(c, TL_X, TL_Y, TL_U, TL_V);
        feed(c, BR_X, TL_Y, BR_U, TL_V);
        feed(c, TL_X, BR_Y, TL_U, BR_V);
        feed(c, BR_X, BR_Y, BR_U, BR_V);

        List<GlyphQuad> quads = c.finishAndCollectQuads();
        assertEquals(1, quads.size());
        assertDecodesToTheExpectedQuad(quads.get(0));
    }

    @Test
    void columnMajorOrderDecodesCorrectly() {
        // top-left, bottom-left, top-right, bottom-right
        TextCaptureConsumer c = new TextCaptureConsumer();
        feed(c, TL_X, TL_Y, TL_U, TL_V);
        feed(c, TL_X, BR_Y, TL_U, BR_V);
        feed(c, BR_X, TL_Y, BR_U, TL_V);
        feed(c, BR_X, BR_Y, BR_U, BR_V);

        List<GlyphQuad> quads = c.finishAndCollectQuads();
        assertEquals(1, quads.size());
        assertDecodesToTheExpectedQuad(quads.get(0));
    }

    @Test
    void reversedOrderDecodesCorrectly() {
        // bottom-right, bottom-left, top-right, top-left
        TextCaptureConsumer c = new TextCaptureConsumer();
        feed(c, BR_X, BR_Y, BR_U, BR_V);
        feed(c, TL_X, BR_Y, TL_U, BR_V);
        feed(c, BR_X, TL_Y, BR_U, TL_V);
        feed(c, TL_X, TL_Y, TL_U, TL_V);

        List<GlyphQuad> quads = c.finishAndCollectQuads();
        assertEquals(1, quads.size());
        assertDecodesToTheExpectedQuad(quads.get(0));
    }

    @Test
    void multipleQuadsAreGroupedInEmissionOrder() {
        TextCaptureConsumer c = new TextCaptureConsumer();
        // first quad (the one under test above)
        feed(c, TL_X, TL_Y, TL_U, TL_V);
        feed(c, BR_X, TL_Y, BR_U, TL_V);
        feed(c, TL_X, BR_Y, TL_U, BR_V);
        feed(c, BR_X, BR_Y, BR_U, BR_V);
        // second quad, shifted +100 on x
        feed(c, TL_X + 100, TL_Y, TL_U, TL_V);
        feed(c, BR_X + 100, TL_Y, BR_U, TL_V);
        feed(c, TL_X + 100, BR_Y, TL_U, BR_V);
        feed(c, BR_X + 100, BR_Y, BR_U, BR_V);

        List<GlyphQuad> quads = c.finishAndCollectQuads();
        assertEquals(2, quads.size());
        assertDecodesToTheExpectedQuad(quads.get(0));
        assertEquals(TL_X + 100, quads.get(1).x0(), 0.001f);
        assertEquals(BR_X + 100, quads.get(1).x1(), 0.001f);
    }

    @Test
    void collectingClearsStateForTheNextString() {
        TextCaptureConsumer c = new TextCaptureConsumer();
        feed(c, TL_X, TL_Y, TL_U, TL_V);
        feed(c, BR_X, TL_Y, BR_U, TL_V);
        feed(c, TL_X, BR_Y, TL_U, BR_V);
        feed(c, BR_X, BR_Y, BR_U, BR_V);
        c.finishAndCollectQuads();

        List<GlyphQuad> second = c.finishAndCollectQuads();

        assertTrue(second.isEmpty(), "a second call with nothing newly fed must return no quads, not replay the first string's");
    }

    @Test
    void colorAndNormalSettersDoNotAffectCapturedGeometry() {
        TextCaptureConsumer c = new TextCaptureConsumer();
        c.addVertex(TL_X, TL_Y, 0f).setColor(255, 0, 0, 255).setUv(TL_U, TL_V).setNormal(0, 0, 1).setUv1(1, 1).setUv2(15, 15);
        c.addVertex(BR_X, TL_Y, 0f).setUv(BR_U, TL_V);
        c.addVertex(TL_X, BR_Y, 0f).setUv(TL_U, BR_V);
        c.addVertex(BR_X, BR_Y, 0f).setUv(BR_U, BR_V);

        List<GlyphQuad> quads = c.finishAndCollectQuads();
        assertEquals(1, quads.size());
        assertDecodesToTheExpectedQuad(quads.get(0));
    }
}
