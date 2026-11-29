package net.bichal.mods.retainui.cache;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.joml.Matrix4f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Tells whether a block of GUI drawing would come out the same as the image
 * already held for it, without drawing it.
 *
 * <p>While an image is captured, every batch drawn into it through
 * {@code BufferUploader} is folded into a fingerprint: its vertices and the
 * state it is drawn with (shader, textures, color, scissor, matrices). A later
 * <i>probe</i> runs the same drawing with every batch fingerprinted the same
 * way and dropped instead of drawn: the same fingerprint means the image is
 * still right, and nothing needs to be redrawn.
 *
 * <p>Textures are followed by what was uploaded into them: a quad's
 * fingerprint includes how many times the part of its texture it samples was
 * uploaded, so an animated sprite (lava, a magma block in an item list) or a
 * texture filled at runtime (a map, a skin) counts as a change where it is
 * used, and nowhere else on the same atlas. An image that is only redrawn on
 * input ({@link RefreshMode#STATIC}) can leave them out: it doesn't follow
 * time, so a sprite's next frame is no reason to redraw it.
 *
 * <p>A vertex buffer kept from earlier frames is fingerprinted by which upload
 * last filled it (each upload counts as new contents), and the matrices and shader it is
 * drawn with. What a fingerprint can't see makes it <i>volatile</i>: drawing into a
 * framebuffer of its own (a minimap, then shown from its texture), or a vertex
 * buffer drawn some other way than {@code drawWithShader}.
 * A volatile image is redrawn whenever its refresh mode calls for it, as
 * without probes.
 *
 * <p>Hooked by {@code BufferUploaderMixin}, {@code VertexBufferMixin} and {@code GlStateManagerMixin}.
 */
public final class FrameProbe {

    /** What a probe or a capture saw. */
    record Result(long hash, boolean isVolatile) {
        static final Result NONE = new Result(0, true);

        boolean sameAs(Result image) {
            return !isVolatile && !image.isVolatile && hash == image.hash;
        }
    }

    /** Uploads into one texture, counted per {@value #CELL}-texel cell of its base level. */
    private static final class Uploads {
        int width;
        int height;
        int total;
        final Int2IntOpenHashMap cells = new Int2IntOpenHashMap();
    }

    private static final int CELL = 16;
    private static final int MAX_UNITS = 32;

    private static boolean active;
    private static boolean dropping;
    private static boolean offscreen;
    private static boolean immediate;
    private static long hash;
    private static boolean isVolatile;
    private static boolean followUploads;
    private static long uploads;

    private static final Int2ObjectOpenHashMap<Uploads> TEXTURES = new Int2ObjectOpenHashMap<>();
    private static final int[] boundTextures = new int[MAX_UNITS];
    private static int unit;

    private FrameProbe() {
    }

    /** Starts fingerprinting; {@code drop} also keeps the batches from being drawn (a probe). */
    static void start(boolean drop) {
        start(drop, true);
    }

    /** As {@link #start(boolean)}; {@code uploads}: false to leave out what was uploaded into the textures sampled. */
    static void start(boolean drop, boolean uploads) {
        active = true;
        followUploads = uploads;
        dropping = drop;
        immediate = false;
        hash = 0x9E3779B97F4A7C15L;
        isVolatile = offscreen; // started away from the screen: what follows can't be told apart
    }

    static Result stop() {
        active = false;
        dropping = false;
        immediate = false;
        return new Result(hash, isVolatile);
    }

    /** End of the frame: a block whose end was never reached (it threw) must not keep its drawing dropped. */
    public static void endFrame() {
        if (active) {
            stop();
        }
        offscreen = false;
    }

    /** True while a probe runs: drawing is dropped, so nothing must be captured or composited for real. */
    public static boolean probing() {
        return active && dropping;
    }

    private static boolean watching() {
        return active && !offscreen;
    }

    /**
     * Drawing now goes to another framebuffer than the screen's (or back): a minimap
     * drawing into its own, the item atlas filling a cell. That drawing is let through
     * untouched, and what it shows later through its texture can't be fingerprinted.
     */
    /** True while drawing goes to a framebuffer of its own rather than the screen or an image of a cache. */
    static boolean isOffscreen() {
        return offscreen;
    }

    public static void offscreen(boolean elsewhere) {
        if (elsewhere && !offscreen && active) {
            isVolatile = true;
        }
        offscreen = elsewhere;
    }

    // ---- drawing ----

    /**
     * A batch is about to be drawn: fingerprints it. Returns true if it must be
     * dropped (a probe), in which case it has been closed.
     */
    public static boolean onBatch(MeshData mesh) {
        if (!watching()) {
            return false;
        }
        MeshData.DrawState state = mesh.drawState();
        VertexFormat format = state.format();
        mix(System.identityHashCode(format));
        mix(state.mode().ordinal());
        mix(state.vertexCount());
        ByteBuffer vertices = mesh.vertexBuffer();
        mixBytes(vertices);
        mix(System.identityHashCode(RenderSystem.getShader()));
        for (int i = 0; i < 3; i++) {
            mix(RenderSystem.getShaderTexture(i));
        }
        if (followUploads) {
            mixUploads(vertices, format, state);
        }
        for (float f : RenderSystem.getShaderColor()) {
            mix(Float.floatToIntBits(f));
        }
        mix(CaptureTarget.scissorTest() ? 1 : 0);
        for (int v : CaptureTarget.scissorBox()) {
            mix(v);
        }
        mixMatrix(RenderSystem.getModelViewMatrix());
        mixMatrix(RenderSystem.getProjectionMatrix());
        mixMatrix(RenderSystem.getTextureMatrix());
        if (dropping) {
            mesh.close();
            return true;
        }
        immediate = true;
        return false;
    }

    /** After a batch that was drawn. */
    public static void afterBatch() {
        immediate = false;
    }

    /**
     * A vertex buffer was given new contents ({@code VertexBuffer#upload}): returns a number
     * that stands for them, kept with the buffer so drawing it later can be fingerprinted (see
     * {@link #onBufferDraw(long, Matrix4f, Matrix4f, Object)}). Every upload gets a new one,
     * so nothing is read from the vertices (world chunks are uploaded this way too).
     */
    public static long uploaded() {
        return ++uploads;
    }

    /** True if a vertex buffer drawn now would be fingerprinted: not a batch already seen in {@link #onBatch}. */
    public static boolean watchesBuffer() {
        return watching() && !immediate;
    }

    /**
     * A vertex buffer whose contents are known (their fingerprint at upload) is drawn with
     * these matrices and shader: fingerprints it as a batch, so a mod that keeps its drawing
     * in vertex buffers (EMI's sidebars) can still be checked. Returns true to drop it.
     */
    public static boolean onBufferDraw(long contents, Matrix4f modelView, Matrix4f projection, Object shader) {
        if (!watchesBuffer()) {
            return false;
        }
        mix(contents);
        mix(System.identityHashCode(shader));
        for (int i = 0; i < 3; i++) {
            int texture = RenderSystem.getShaderTexture(i);
            mix(texture);
            Uploads uploads = followUploads ? TEXTURES.get(texture) : null;
            if (uploads != null) {
                mix(uploads.total); // the quads' UVs are out of reach: any upload counts
            }
        }
        for (float f : RenderSystem.getShaderColor()) {
            mix(Float.floatToIntBits(f));
        }
        mix(CaptureTarget.scissorTest() ? 1 : 0);
        for (int v : CaptureTarget.scissorBox()) {
            mix(v);
        }
        mixMatrix(modelView);
        mixMatrix(projection);
        mixMatrix(RenderSystem.getTextureMatrix());
        if (dropping) {
            return true;
        }
        immediate = true; // the draw() inside is this one
        return false;
    }

    /** A vertex buffer is drawn: unless it is the batch above, its contents are unseen. Returns true to drop it. */
    public static boolean onBufferDraw() {
        if (!watching() || immediate) {
            return false;
        }
        isVolatile = true;
        return dropping;
    }

    // ---- texture uploads (followed at all times, not only while watching) ----

    public static void textureUnit(int glUnit) {
        int u = glUnit - 0x84C0; // GL_TEXTURE0
        if (u >= 0 && u < MAX_UNITS) {
            unit = u;
        }
    }

    public static void textureBound(int texture) {
        boundTextures[unit] = texture;
    }

    public static void textureDeleted(int texture) {
        TEXTURES.remove(texture);
    }

    /** {@code glTexImage2D} into the bound texture: its size, and all of it changed. */
    public static void textureDefined(int level, int width, int height) {
        Uploads uploads = TEXTURES.computeIfAbsent(boundTextures[unit], t -> new Uploads());
        if (level == 0) {
            uploads.width = width;
            uploads.height = height;
            uploads.cells.clear();
        }
        uploads.total++;
    }

    /** {@code glTexSubImage2D} into the bound texture. */
    public static void textureUploaded(int level, int x, int y, int width, int height) {
        if (level != 0) {
            return; // the mipmaps follow their base level
        }
        Uploads uploads = TEXTURES.computeIfAbsent(boundTextures[unit], t -> new Uploads());
        uploads.total++;
        for (int cy = y / CELL; cy <= (y + height - 1) / CELL; cy++) {
            for (int cx = x / CELL; cx <= (x + width - 1) / CELL; cx++) {
                uploads.cells.addTo(cy << 16 | cx, 1);
            }
        }
    }

    /** For each quad, how often the cell of its texture it samples was uploaded. */
    private static void mixUploads(ByteBuffer vertices, VertexFormat format, MeshData.DrawState state) {
        Uploads uploads = TEXTURES.get(RenderSystem.getShaderTexture(0));
        if (uploads == null || uploads.total == 0) {
            return;
        }
        if (!format.contains(VertexFormatElement.UV0) || state.mode() != VertexFormat.Mode.QUADS
                || uploads.width <= 0 || uploads.height <= 0) {
            mix(uploads.total);
            return;
        }
        if (uploads.cells.isEmpty()) {
            return;
        }
        ByteBuffer data = vertices.duplicate().order(ByteOrder.nativeOrder());
        int stride = format.getVertexSize();
        int uv = format.getOffset(VertexFormatElement.UV0);
        int base = vertices.position();
        for (int v = 0; v + 4 <= state.vertexCount(); v += 4) {
            float u = 0f;
            float w = 0f;
            for (int k = 0; k < 4; k++) {
                int at = base + (v + k) * stride + uv;
                u += data.getFloat(at);
                w += data.getFloat(at + 4);
            }
            int cx = (int) (u / 4f * uploads.width) / CELL;
            int cy = (int) (w / 4f * uploads.height) / CELL;
            int count = uploads.cells.get(cy << 16 | cx);
            if (count != 0) {
                mix((long) v << 32 | count);
            }
        }
    }

    // ---- hashing ----

    private static void mix(long v) {
        hash = (hash ^ v) * 0x100000001B3L;
        hash ^= hash >>> 29;
    }

    private static void mixMatrix(Matrix4f m) {
        mix(Float.floatToIntBits(m.m00()) ^ (long) Float.floatToIntBits(m.m11()) << 32);
        mix(Float.floatToIntBits(m.m30()) ^ (long) Float.floatToIntBits(m.m31()) << 32);
        mix(Float.floatToIntBits(m.m32()) ^ (long) Float.floatToIntBits(m.m22()) << 32);
        mix(Float.floatToIntBits(m.m01()) ^ (long) Float.floatToIntBits(m.m10()) << 32);
        mix(Float.floatToIntBits(m.m02()) ^ (long) Float.floatToIntBits(m.m12()) << 32);
        mix(Float.floatToIntBits(m.m20()) ^ (long) Float.floatToIntBits(m.m21()) << 32);
    }

    private static void mixBytes(ByteBuffer buffer) {
        int end = buffer.limit();
        int i = buffer.position();
        for (; i + 8 <= end; i += 8) {
            mix(buffer.getLong(i));
        }
        for (; i < end; i++) {
            mix(buffer.get(i));
        }
    }
}
