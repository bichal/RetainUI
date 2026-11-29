package net.bichal.mods.retainui.atlas;

import net.bichal.mods.retainui.cache.DebugOverlay;
import net.bichal.mods.retainui.compat.ModCompat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.bichal.mods.retainui.cache.CaptureTarget;
import net.bichal.mods.retainui.cache.ItemAnimation;
import net.bichal.mods.retainui.config.RetainUIConfig;
import net.bichal.mods.retainui.mixin.GuiGraphicsInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_NEAREST;
import static org.lwjgl.opengl.GL11.GL_ONE;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL30.GL_FRAMEBUFFER;

/**
 * Draws GUI item icons from an atlas, the way the game itself does from
 * 1.21.6 on: the first time an item model is drawn in the GUI, it is drawn
 * once into a cell of an offscreen atlas at the GUI's pixel size; from then on
 * the icon is a single textured quad, queued with the GUI's other buffered
 * drawing, instead of the model's geometry, a lighting switch and a flush of
 * its own. Inventories, JEI, EMI and the hotbar all draw their items through
 * this one method.
 *
 * <p>The key is the item model as resolved for the stack (so a compass at
 * each angle, or a bow being drawn, is its own icon), the item, and the
 * stack's components (tints: dyed armor, potions, spawn eggs). Items that
 * would look different from one frame to the next are drawn as usual: an
 * enchantment glint, an animated texture, or a model drawn by code of its own
 * (chests, shields, banners, many modded items). So are icons drawn scaled or
 * rotated, and items listed in {@code itemAtlas.exclude}.
 *
 * <p>When the atlas is full it starts over. It is dropped when the GUI scale
 * changes and when resources reload.
 */
public final class ItemIconAtlas {

    private static final int SIZE = 2048;

    private record Key(BakedModel model, Item item, DataComponentPatch components) {
    }

    private static final Map<Key, int[]> CELLS = new HashMap<>();
    @Nullable
    private static RenderTarget atlas;
    private static int cellPixels;
    private static int perRow;
    private static int next;
    private static boolean drawingIntoAtlas;
    /** Icons queued in the GUI's buffers and not drawn yet. */
    private static boolean queued;
    private static List<? extends String> excludeSource = List.of();
    private static java.util.Set<String> exclude = java.util.Set.of();

    private static final RenderStateShard.TransparencyStateShard PREMULTIPLIED = new RenderStateShard.TransparencyStateShard(
            "retainui_premultiplied",
            () -> {
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            },
            () -> {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            });

    private static final RenderType ICONS = RenderType.create(
            "retainui_item_icons", DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS, 4096, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_TEX_SHADER)
                    .setTextureState(new RenderStateShard.EmptyTextureStateShard(
                            () -> RenderSystem.setShaderTexture(0, atlas == null ? 0 : atlas.getColorTextureId()),
                            () -> {
                            }))
                    .setTransparencyState(PREMULTIPLIED)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_DEPTH_WRITE)
                    .createCompositeState(false));

    private ItemIconAtlas() {
    }

    /**
     * Called where {@code GuiGraphics} is about to draw an item. Returns true
     * if the icon was queued from the atlas, so the item must not be drawn.
     */
    public static boolean draw(GuiGraphics graphics, @Nullable LivingEntity entity, @Nullable Level level, ItemStack stack,
                               int x, int y, int seed, int guiOffset) {
        if (drawingIntoAtlas || stack.isEmpty() || !RetainUIConfig.ITEM_ATLAS.get() || !ModCompat.cachesEnabled()) {
            return false;
        }
        Matrix4f pose = graphics.pose().last().pose();
        if (pose.m00() != 1f || pose.m11() != 1f || pose.m01() != 0f || pose.m10() != 0f) {
            return false; // drawn scaled or rotated: the icon would not match pixel for pixel
        }
        if (stack.hasFoil() || isExcluded(stack.getItem())
                || !ModCompat.allowed(stack.getItemHolder().unwrapKey().map(k -> k.location().getNamespace()).orElse(""))) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getItemRenderer().getModel(stack, level, entity, seed);
        if (model.isCustomRenderer() || ItemAnimation.hasAnimatedTexture(model)) {
            return false;
        }
        int scale = (int) mc.getWindow().getGuiScale();
        if (scale != mc.getWindow().getGuiScale() || scale < 1) {
            return false;
        }
        if (atlas == null || cellPixels != 16 * scale) {
            reset(16 * scale);
        }
        Key key = new Key(model, stack.getItem(), stack.getComponentsPatch());
        int[] cell = CELLS.get(key);
        if (cell == null) {
            if (next >= perRow * perRow) {
                CELLS.clear(); // full: start over
                next = 0;
            }
            cell = new int[]{(next % perRow) * cellPixels, (next / perRow) * cellPixels};
            next++;
            if (!drawIntoAtlas(graphics, entity, level, stack, seed, cell)) {
                next--;
                return false;
            }
            CELLS.put(key, cell);
            DebugOverlay.redrawn("Item atlas/new icons");
        } else {
            DebugOverlay.shown("Item atlas/new icons");
        }
        float z = 150 + (model.isGui3d() ? guiOffset : 0);
        float u0 = cell[0] / (float) SIZE;
        float u1 = (cell[0] + cellPixels) / (float) SIZE;
        float vTop = (cell[1] + cellPixels) / (float) SIZE; // the atlas's rows run bottom-up
        float vBottom = cell[1] / (float) SIZE;
        VertexConsumer buffer = graphics.bufferSource().getBuffer(ICONS);
        buffer.addVertex(pose, x, y, z).setUv(u0, vTop);
        buffer.addVertex(pose, x, y + 16, z).setUv(u0, vBottom);
        buffer.addVertex(pose, x + 16, y + 16, z).setUv(u1, vBottom);
        buffer.addVertex(pose, x + 16, y, z).setUv(u1, vTop);
        queued = true;
        return true;
    }

    /**
     * Draws the icons queued so far. Vanilla draws each item at once, so a screen may change
     * the scissor box right after drawing items (the advancement tree's window, a scrolled
     * list) without flushing: the icons queued inside it must be drawn before that.
     */
    public static void flushQueued() {
        if (queued) {
            queued = false;
            Minecraft.getInstance().renderBuffers().bufferSource().endBatch(ICONS);
        }
    }

    /** Draws the item into its cell, exactly as the game would draw it at (0, 0). */
    private static boolean drawIntoAtlas(GuiGraphics graphics, @Nullable LivingEntity entity, @Nullable Level level,
                                         ItemStack stack, int seed, int[] cell) {
        graphics.flush();
        queued = false;
        Minecraft mc = Minecraft.getInstance();
        int windowWidth = mc.getWindow().getWidth();
        int windowHeight = mc.getWindow().getHeight();
        int previousFramebuffer = CaptureTarget.drawFramebuffer();
        int vx = GlStateManager.Viewport.x();
        int vy = GlStateManager.Viewport.y();
        int vw = GlStateManager.Viewport.width();
        int vh = GlStateManager.Viewport.height();
        boolean scissor = CaptureTarget.scissorTest();
        int[] scissorBox = CaptureTarget.scissorBox();
        boolean ok = true;
        drawingIntoAtlas = true;
        CaptureTarget.setDrawingImage(true);
        try {
            GlStateManager._glBindFramebuffer(GL_FRAMEBUFFER, atlas.frameBufferId);
            // the GUI projection spans the window: shift a window-sized viewport so GUI (0, 0)-(16, 16) lands on the cell
            RenderSystem.viewport(cell[0], cell[1] + cellPixels - windowHeight, windowWidth, windowHeight);
            GlStateManager._enableScissorTest();
            GlStateManager._scissorBox(cell[0], cell[1], cellPixels, cellPixels);
            RenderSystem.clearColor(0f, 0f, 0f, 0f);
            RenderSystem.clear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            PoseStack poseStack = graphics.pose();
            poseStack.pushPose();
            poseStack.setIdentity();
            try {
                ((GuiGraphicsInvoker) graphics).retainui$renderItem(entity, level, stack, 0, 0, seed, 0);
                graphics.flush();
            } finally {
                poseStack.popPose();
            }
        } catch (RuntimeException e) {
            ok = false;
        } finally {
            CaptureTarget.setDrawingImage(false);
            drawingIntoAtlas = false;
            GlStateManager._glBindFramebuffer(GL_FRAMEBUFFER, previousFramebuffer);
            CaptureTarget.restoreViewport(vx, vy, vw, vh);
            CaptureTarget.restoreScissor(scissor, scissorBox);
        }
        return ok;
    }

    private static void reset(int pixels) {
        release();
        cellPixels = pixels;
        perRow = SIZE / pixels;
        atlas = new TextureTarget(SIZE, SIZE, true, Minecraft.ON_OSX);
        atlas.setClearColor(0f, 0f, 0f, 0f);
        atlas.setFilterMode(GL_NEAREST);
        int previous = CaptureTarget.drawFramebuffer();
        atlas.clear(Minecraft.ON_OSX);
        GlStateManager._glBindFramebuffer(GL_FRAMEBUFFER, previous);
    }

    private static boolean isExcluded(Item item) {
        List<? extends String> source = RetainUIConfig.ITEM_ATLAS_EXCLUDE.get();
        if (source != excludeSource) {
            excludeSource = source;
            exclude = java.util.Set.copyOf(source);
        }
        if (exclude.isEmpty()) {
            return false;
        }
        var id = BuiltInRegistries.ITEM.getKey(item);
        return exclude.contains(id.toString()) || exclude.contains(id.getNamespace() + ":*");
    }

    /** Frees the atlas (resources reloaded, or the feature turned off). */
    public static void release() {
        CELLS.clear();
        next = 0;
        if (atlas != null) {
            atlas.destroyBuffers();
            atlas = null;
        }
    }
}
