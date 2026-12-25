package net.bichal.mods.retainui.experimental;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.bichal.mods.retainui.RetainUI;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;

import java.nio.ByteBuffer;
import java.util.List;

/**
 * Which tiles of a picture have anything in them. Most of the HUD is empty, and blending emptiness over the whole
 * window in every frame would cost the graphics card more than the picture saves. The card itself finds out, and says so
 * a frame or two later: waiting for it would cost more still.
 */
final class Coverage {

    private static final int TILE = 32;
    private static final String VERTEX = """
            #version 150
            void main() {
                gl_Position = vec4(gl_VertexID == 1 ? 3.0 : -1.0, gl_VertexID == 2 ? 3.0 : -1.0, 0.0, 1.0);
            }
            """;
    private static final String FRAGMENT = """
            #version 150
            uniform sampler2D Picture;
            out vec4 fragColor;
            void main() {
                ivec2 from = ivec2(gl_FragCoord.xy) * TILE;
                ivec2 to = min(from + TILE, textureSize(Picture, 0));
                fragColor = vec4(0.0);
                for (int y = from.y; y < to.y; y++) {
                    for (int x = from.x; x < to.x; x++) {
                        if (texelFetch(Picture, ivec2(x, y), 0) != vec4(0.0, 0.0, 0.0, 1.0)) {
                            fragColor = vec4(1.0);
                            return;
                        }
                    }
                }
            }
            """.replace("TILE", Integer.toString(TILE));

    private static int program, vertexArray;
    private static boolean broken;

    private int width, height, columns, rows;
    private int texture, framebuffer, buffer;
    private long fence;
    /** From the bottom up, as OpenGL has it. Null while not known. */
    private boolean[] tiles;

    /** Has the card look at a picture. The framebuffer and viewport are the caller's to restore. */
    void look(int picture, int width, int height) {
        tiles = null;
        if (broken || program == 0 && !link()) {
            return;
        }
        if (this.width != width || this.height != height) {
            close();
            allocate(width, height);
        }
        forgetFence();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
        if (GlStateManager.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
            broken = true;
            return;
        }
        GlStateManager._viewport(0, 0, columns, rows);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        GlStateManager._glUseProgram(program);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(picture);
        BufferUploader.reset();
        GlStateManager._glBindVertexArray(vertexArray);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
        GlStateManager._glBindVertexArray(0);
        GlStateManager._glUseProgram(0);
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffer);
        GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, 1);
        // Other mods may have left these.
        GlStateManager._pixelStore(GL11.GL_PACK_ROW_LENGTH, 0);
        GlStateManager._pixelStore(GL11.GL_PACK_SKIP_ROWS, 0);
        GlStateManager._pixelStore(GL11.GL_PACK_SKIP_PIXELS, 0);
        GL11.glReadPixels(0, 0, columns, rows, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, 0);
        GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, 4);
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
        fence = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    /** Whether it is known where the picture has something. */
    boolean known() {
        if (tiles == null && fence != 0) {
            int state = GL32.glClientWaitSync(fence, 0, 0);
            if (state == GL32.GL_ALREADY_SIGNALED || state == GL32.GL_CONDITION_SATISFIED) {
                forgetFence();
                GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffer);
                ByteBuffer read = GL15.glMapBuffer(GL21.GL_PIXEL_PACK_BUFFER, GL15.GL_READ_ONLY);
                if (read != null) {
                    tiles = new boolean[columns * rows];
                    for (int i = 0; i < tiles.length; i++) {
                        tiles[i] = read.get(i) != 0;
                    }
                    if (!GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER)) {
                        tiles = null;
                    }
                }
                GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            }
        }
        return tiles != null;
    }

    /** Quads over the tiles that have something, in parts of the picture. Returns how many. */
    int emit(VertexConsumer to) {
        int quads = 0;
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                if (tiles[row * columns + column]) {
                    int end = column;
                    while (end < columns && tiles[row * columns + end]) {
                        end++;
                    }
                    float left = part(column, width), right = part(end, width), bottom = part(row, height), top = part(row + 1, height);
                    to.addVertex(left, bottom, 0);
                    to.addVertex(right, bottom, 0);
                    to.addVertex(right, top, 0);
                    to.addVertex(left, top, 0);
                    quads++;
                    column = end;
                }
            }
        }
        return quads;
    }

    private static float part(int tile, int size) {
        return Math.min(1, (float) (tile * TILE) / size);
    }

    void close() {
        forgetFence();
        if (texture != 0) {
            GlStateManager._deleteTexture(texture);
            GlStateManager._glDeleteFramebuffers(framebuffer);
            GlStateManager._glDeleteBuffers(buffer);
            texture = framebuffer = buffer = 0;
        }
        width = height = 0;
        tiles = null;
    }

    private void allocate(int width, int height) {
        this.width = width;
        this.height = height;
        columns = (width + TILE - 1) / TILE;
        rows = (height + TILE - 1) / TILE;
        texture = GlStateManager._genTexture();
        GlStateManager._bindTexture(texture);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R8, columns, rows, 0, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, null);
        framebuffer = GlStateManager.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
        buffer = GlStateManager._glGenBuffers();
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffer);
        GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, (long) columns * rows, GL15.GL_STREAM_READ);
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
    }

    private void forgetFence() {
        if (fence != 0) {
            GL32.glDeleteSync(fence);
            fence = 0;
        }
    }

    /** Without it the whole picture is drawn, which looks the same. */
    private static boolean link() {
        int vertex = compile(GL20.GL_VERTEX_SHADER, VERTEX), fragment = compile(GL20.GL_FRAGMENT_SHADER, FRAGMENT);
        int linked = GlStateManager.glCreateProgram();
        GlStateManager.glAttachShader(linked, vertex);
        GlStateManager.glAttachShader(linked, fragment);
        GlStateManager.glLinkProgram(linked);
        broken = GlStateManager.glGetProgrami(linked, GL20.GL_LINK_STATUS) == 0;
        GlStateManager.glDeleteShader(vertex);
        GlStateManager.glDeleteShader(fragment);
        if (broken) {
            RetainUI.LOGGER.warn("The empty parts of pictures are drawn too: {}", GlStateManager.glGetProgramInfoLog(linked, 4096));
            GlStateManager.glDeleteProgram(linked);
            return false;
        }
        program = linked;
        vertexArray = GlStateManager._glGenVertexArrays();
        return true;
    }

    private static int compile(int type, String source) {
        int shader = GlStateManager.glCreateShader(type);
        GlStateManager.glShaderSource(shader, List.of(source));
        GlStateManager.glCompileShader(shader);
        return shader;
    }
}
