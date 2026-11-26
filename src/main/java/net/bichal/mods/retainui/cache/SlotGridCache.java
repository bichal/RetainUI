package net.bichal.mods.retainui.cache;

import net.bichal.mods.retainui.config.RetainUIConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Caches the item grid of a container screen: every slot's item, count and
 * durability bar, which vanilla draws one item at a time (each its own draw
 * call) on every frame the screen is open. The grid is redrawn into an
 * offscreen image only when a slot's contents or position change, or on
 * input; on every other frame the image is drawn instead. Slots holding an
 * item that animates (enchantment glint, cooldown, compass, animated texture)
 * stay out of the image and are drawn over it every frame, so they don't keep
 * the whole grid redrawing. Once per idle interval the grid is redrawn anyway,
 * for items drawn by code of their own.
 *
 * <p>The hovered slot's highlight stays live: it is drawn after the image,
 * on top of the item, as vanilla does. While items are being dragged across
 * slots the grid is drawn live, since the slots' look then depends on the
 * drag.
 *
 * <p>Driven by {@code AbstractContainerScreenMixin}: {@link #beforeSlots} on
 * the first slot of a frame, {@link #skipSlot} for every slot, and
 * {@link #afterSlots} once all slots are done, followed by the live slots and
 * highlights.
 */
public final class SlotGridCache {

    private static final Refresher REFRESHER = new Refresher();
    private static final CaptureTarget TARGET = new CaptureTarget();
    private static final Matrix4f SCREEN = new Matrix4f();
    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH,
            Direction.WEST, Direction.EAST};
    private static final Map<BakedModel, Boolean> ANIMATED_MODELS = new IdentityHashMap<>();

    private static AbstractContainerScreen<?> screen;
    private static int fingerprint;
    private static long lastRefresh;
    private static boolean inFrame;
    /** True while this frame's slots are skipped because the image is reused. */
    private static boolean reusing;
    private static final List<Slot> highlights = new ArrayList<>();
    private static final List<Slot> liveSlots = new ArrayList<>();
    private static RefreshMode configuredMode;
    private static int configuredFps;

    private SlotGridCache() {
    }

    /**
     * Called before the first slot of a frame. {@code live} is true while the
     * grid must be drawn as is (items being dragged across slots).
     */
    public static void beforeSlots(GuiGraphics graphics, AbstractContainerScreen<?> current, boolean live) {
        inFrame = true;
        reusing = false;
        highlights.clear();
        liveSlots.clear();
        RefreshMode mode = RetainUIConfig.CONTAINER.mode().get();
        int maxFps = RetainUIConfig.CONTAINER.maxFps().get();
        if (mode != configuredMode || maxFps != configuredFps) {
            configuredMode = mode;
            configuredFps = maxFps;
            // CHANGES is this class's own fingerprint below; the refresher only paces it
            REFRESHER.configure(mode == RefreshMode.CHANGES ? RefreshMode.STATIC : mode, maxFps);
        }
        if (mode == RefreshMode.LIVE || live || CaptureTarget.isCapturing()) {
            TARGET.release();
            REFRESHER.force();
            return;
        }
        if (current != screen) {
            screen = current;
            REFRESHER.force();
        }
        long now = Util.getNanos();
        if (mode == RefreshMode.CHANGES) {
            scan(current);
            int idle = RetainUIConfig.IDLE_REFRESH_SECONDS.get();
            if (idle > 0 && now - lastRefresh >= idle * 1_000_000_000L) {
                REFRESHER.force(); // items drawn by code of their own may change unseen
            }
        }
        if (REFRESHER.due(now, 1) || !TARGET.isValid(Resolution.FULL)) {
            TARGET.clear(graphics, Resolution.FULL);
            TARGET.bind(graphics);
            REFRESHER.refreshed(now);
            lastRefresh = now;
        } else {
            reusing = true;
        }
    }

    /**
     * True if the slot must not be drawn now: the image already holds it, or
     * it animates and is drawn over the image instead (see {@link #afterSlots}).
     */
    public static boolean skipSlot(Slot slot) {
        if (!inFrame || !reusing && !TARGET.isBound()) {
            return false;
        }
        if (animates(slot.getItem())) {
            liveSlots.add(slot);
            return true;
        }
        return reusing;
    }

    /**
     * An item whose look changes from frame to frame: enchantment glint,
     * cooldown, a model that depends on time or place (compass, clock, a bow
     * being drawn), or an animated texture (lava, magma, prismarine...).
     */
    private static boolean animates(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (stack.hasFoil() || mc.player != null && mc.player.getCooldowns().isOnCooldown(stack.getItem())) {
            return true;
        }
        BakedModel model = mc.getItemRenderer().getItemModelShaper().getItemModel(stack);
        return ANIMATED_MODELS.computeIfAbsent(model, SlotGridCache::isAnimated);
    }

    private static boolean isAnimated(BakedModel model) {
        if (model.getOverrides() != ItemOverrides.EMPTY) {
            return true;
        }
        RandomSource random = RandomSource.create(42L);
        for (Direction side : SIDES) {
            for (BakedQuad quad : model.getQuads(null, side, random)) {
                if (quad.getSprite().contents().getUniqueFrames().count() > 1) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Resources reloaded: models were rebuilt. */
    public static void onReload() {
        ANIMATED_MODELS.clear();
        release();
    }

    /** True if the hovered slot's highlight must wait until the image is on screen. */
    public static boolean deferHighlight(Slot slot) {
        if (inFrame && (reusing || TARGET.isBound())) {
            highlights.add(slot);
            return true;
        }
        return false;
    }

    /**
     * After the last slot: puts the image on screen. The caller then draws
     * {@link #liveSlots} and {@link #highlights} over it.
     */
    public static void afterSlots(GuiGraphics graphics) {
        if (!inFrame) {
            liveSlots.clear();
            highlights.clear();
            return;
        }
        inFrame = false;
        boolean cached = reusing || TARGET.isBound();
        if (TARGET.isBound()) {
            CaptureTarget.unbind(graphics);
        }
        if (cached) {
            TARGET.composite(graphics, SCREEN);
        }
        reusing = false;
    }

    /** Slots with an animated item, to draw over the image this frame. */
    public static List<Slot> liveSlots() {
        return liveSlots;
    }

    /** Hovered slots whose highlight goes over the image this frame. */
    public static List<Slot> highlights() {
        return highlights;
    }

    /** Screen closed: free the image. */
    public static void release() {
        TARGET.release();
        screen = null;
        inFrame = false;
        reusing = false;
    }

    /** Updates the fingerprint of the grid's contents. */
    private static void scan(AbstractContainerScreen<?> current) {
        int h = 31 * current.getGuiLeft() + current.getGuiTop();
        List<Slot> slots = current.getMenu().slots;
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (!slot.isActive()) {
                continue;
            }
            h = 31 * h + i;
            h = 31 * h + slot.x;
            h = 31 * h + slot.y;
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) {
                continue;
            }
            h = 31 * h + ItemStack.hashItemAndComponents(stack);
            h = 31 * h + stack.getCount();
        }
        if (h != fingerprint) {
            fingerprint = h;
            REFRESHER.force();
        }
    }
}
