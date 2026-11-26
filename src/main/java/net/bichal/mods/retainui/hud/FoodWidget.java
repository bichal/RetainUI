package net.bichal.mods.retainui.hud;

import net.bichal.mods.retainui.render.IconAtlas;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Ten-drumstick row, right-anchored (vanilla convention), over empty drumsticks. See {@link TenPointIconRow}. */
public final class FoodWidget extends TenPointIconRow {

    public static final int QUADS = quadCount(true);

    public FoodWidget(QuadMesh mesh, int firstVertex) {
        super(mesh, firstVertex, FoodWidget::currentFood,
                IconAtlas.FOOD_FULL, IconAtlas.FOOD_HALF, IconAtlas.FOOD_EMPTY,
                -1f, true, false);
    }

    /** Food level, 0-20, two points per drumstick. */
    private static int currentFood() {
        Player player = Minecraft.getInstance().player;
        return player == null || !HudGates.food() ? HIDDEN : player.getFoodData().getFoodLevel();
    }
}
