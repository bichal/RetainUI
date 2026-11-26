package net.bichal.mods.retainui.cache;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

import java.util.IdentityHashMap;
import java.util.Map;

/** Whether an item model's textures animate (lava, magma, prismarine...), remembered per model until a reload. */
public final class ItemAnimation {

    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH,
            Direction.WEST, Direction.EAST};
    private static final Map<BakedModel, Boolean> ANIMATED = new IdentityHashMap<>();

    private ItemAnimation() {
    }

    public static boolean hasAnimatedTexture(BakedModel model) {
        return ANIMATED.computeIfAbsent(model, ItemAnimation::inspect);
    }

    private static boolean inspect(BakedModel model) {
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
    public static void clear() {
        ANIMATED.clear();
    }
}
