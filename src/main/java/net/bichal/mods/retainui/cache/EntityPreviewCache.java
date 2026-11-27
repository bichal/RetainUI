package net.bichal.mods.retainui.cache;

import net.bichal.mods.retainui.config.RetainUIConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The 3D entity previews of inventory screens (the player in the survival and
 * creative inventories, and in mod screens that draw one the same way), each
 * kept in an image of its own, apart from the slots and the panel. A preview
 * is redrawn when it turns to follow the mouse, once per game tick by default
 * (its idle animation, armor and held items), and never more often than its
 * limit; on the frames in between the image is drawn instead of the model.
 *
 * <p>Driven by {@code InventoryScreenMixin} around
 * {@code InventoryScreen#renderEntityInInventoryFollowsAngle}.
 */
public final class EntityPreviewCache {

    private record Key(int x1, int y1, int x2, int y2, int entity) {
    }

    private static final int MAX_PREVIEWS = 4;
    private static final Map<Key, OverlayCache> CACHES = new LinkedHashMap<>(8, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, OverlayCache> eldest) {
            if (size() > MAX_PREVIEWS) {
                eldest.getValue().release();
                return true;
            }
            return false;
        }
    };

    private static final java.util.ArrayDeque<OverlayCache> drawing = new java.util.ArrayDeque<>();

    private EntityPreviewCache() {
    }

    /** Returns true if the preview must not be drawn: its image was drawn instead. */
    public static boolean begin(GuiGraphics graphics, int x1, int y1, int x2, int y2, float angleX, float angleY,
                                LivingEntity entity) {
        OverlayCache cache = CACHES.computeIfAbsent(new Key(x1, y1, x2, y2, entity.getId()),
                key -> new OverlayCache("Screen/player preview", RetainUIConfig.ENTITY_PREVIEW));
        // the angles stand in for the mouse position: they change exactly when the preview turns
        boolean cached = cache.begin(graphics, Float.floatToIntBits(angleX), Float.floatToIntBits(angleY));
        if (!cached) {
            drawing.push(cache);
        }
        return cached;
    }

    /** After a preview that was not skipped. */
    public static void end(GuiGraphics graphics) {
        OverlayCache cache = drawing.poll();
        if (cache != null) {
            cache.end(graphics);
        }
    }

    /** Screen closed: free the images. */
    public static void release() {
        CACHES.values().forEach(OverlayCache::release);
        CACHES.clear();
        drawing.clear();
    }
}
