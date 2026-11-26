package net.bichal.mods.retainui.cache;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.bichal.mods.retainui.config.RetainUIConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.lwjgl.opengl.GL11.GL_ONE;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;

/**
 * Caches the whole HUD in an offscreen buffer and redraws it only a few dozen
 * times per second, instead of on every frame.
 *
 * <p>On a refresh frame every cached GUI layer draws into the buffer instead of
 * the screen; on the frames in between those layers are skipped. Either way the
 * buffer is composited once, at the end of the GUI pass, so what is on screen
 * is the same on both kinds of frame. Uncached layers (see
 * {@link RetainUIConfig#UNCACHED_LAYERS}) draw live, beneath the cached HUD.
 *
 * <p>While capturing, the alpha half of the blend function is switched to
 * "over" ({@code ONE, ONE_MINUS_SRC_ALPHA}, see {@code GlStateManagerMixin}),
 * so the buffer holds premultiplied color with correct coverage, and the
 * composite uses the matching premultiplied blend.
 *
 * <p>A skipped layer still claims the row height it claimed on the last
 * refresh ({@code Gui.leftHeight}/{@code rightHeight}), so a live layer stacked
 * above it lands where it would without the cache.
 */
public final class HudCache {

    private static final HudCache INSTANCE = new HudCache();
    private static boolean capturing;

    private RenderTarget target;
    private boolean active;
    private boolean valid;
    private boolean refreshing;
    private long lastRefreshNanos;

    private List<? extends String> uncachedSource;
    private final Set<ResourceLocation> uncached = new HashSet<>();

    private final Map<ResourceLocation, int[]> heightDeltas = new HashMap<>();
    private int leftBefore;
    private int rightBefore;

    private HudCache() {
    }

    public static HudCache get() {
        return INSTANCE;
    }

    /** True while a cached layer is drawing into the buffer. */
    public static boolean isCapturing() {
        return capturing;
    }

    /** Start of the GUI pass: decides whether this frame redraws the cache. */
    public void beginFrame() {
        active = RetainUIConfig.HUD_CACHE.get();
        if (!active) {
            release();
            return;
        }
        reloadUncachedLayers();
        Window window = Minecraft.getInstance().getWindow();
        int width = window.getWidth();
        int height = window.getHeight();
        if (target == null) {
            target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            target.setClearColor(0f, 0f, 0f, 0f);
            valid = false;
        } else if (target.width != width || target.height != height) {
            target.resize(width, height, Minecraft.ON_OSX);
            valid = false;
        }
        long now = Util.getNanos();
        refreshing = !valid || now - lastRefreshNanos >= 1_000_000_000L / RetainUIConfig.HUD_CACHE_MAX_FPS.get();
        if (refreshing) {
            lastRefreshNanos = now;
            heightDeltas.clear();
            target.clear(Minecraft.ON_OSX); // leaves framebuffer 0 bound
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        }
    }

    /**
     * Before a layer draws. Returns true if the layer must be skipped because
     * its cached image is reused this frame.
     */
    public boolean beforeLayer(ResourceLocation layer, GuiGraphics graphics, Gui gui) {
        if (!active) {
            return false;
        }
        boolean cached = !uncached.contains(layer);
        if (!refreshing) {
            if (cached) {
                int[] delta = heightDeltas.get(layer);
                if (delta != null) {
                    gui.leftHeight += delta[0];
                    gui.rightHeight += delta[1];
                }
            }
            return cached;
        }
        if (cached) {
            bindTarget(graphics);
            leftBefore = gui.leftHeight;
            rightBefore = gui.rightHeight;
        } else {
            bindMain(graphics);
        }
        return false;
    }

    /** After a layer drew: on a refresh, records the row height it claimed. */
    public void afterLayer(ResourceLocation layer, Gui gui) {
        if (capturing) {
            int left = gui.leftHeight - leftBefore;
            int right = gui.rightHeight - rightBefore;
            if (left != 0 || right != 0) {
                heightDeltas.put(layer, new int[]{left, right});
            }
        }
    }

    /** End of the GUI pass: stops capturing and draws the cached HUD. */
    public void endFrame(GuiGraphics graphics) {
        if (!active) {
            return;
        }
        if (refreshing) {
            bindMain(graphics);
            refreshing = false;
            valid = true;
        }
        composite(graphics);
    }

    private void bindTarget(GuiGraphics graphics) {
        if (!capturing) {
            graphics.flush();
            target.bindWrite(true);
            capturing = true;
        }
    }

    private void bindMain(GuiGraphics graphics) {
        if (capturing) {
            graphics.flush();
            capturing = false;
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        }
    }

    private void composite(GuiGraphics graphics) {
        float w = graphics.guiWidth();
        float h = graphics.guiHeight();
        Matrix4f pose = graphics.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA); // the buffer is premultiplied
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, target.getColorTextureId());
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        // the buffer's rows run bottom-up, so the screen's top samples v = 1
        buffer.addVertex(pose, 0, 0, 0).setUv(0, 1);
        buffer.addVertex(pose, 0, h, 0).setUv(0, 0);
        buffer.addVertex(pose, w, h, 0).setUv(1, 0);
        buffer.addVertex(pose, w, 0, 0).setUv(1, 1);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
    }

    private void reloadUncachedLayers() {
        List<? extends String> source = RetainUIConfig.UNCACHED_LAYERS.get();
        if (source != uncachedSource) {
            uncachedSource = source;
            uncached.clear();
            for (String id : source) {
                ResourceLocation layer = ResourceLocation.tryParse(id);
                if (layer != null) {
                    uncached.add(layer);
                }
            }
        }
    }

    private void release() {
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
        valid = false;
        refreshing = false;
    }
}
