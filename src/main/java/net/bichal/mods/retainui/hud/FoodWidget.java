package net.bichal.mods.retainui.hud;

import net.bichal.mods.retainui.render.IconAtlas;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Ten-drumstick row, right-anchored (vanilla convention). See {@link TenPointIconRow}. */
public final class FoodWidget extends TenPointIconRow {

    public FoodWidget(QuadMesh mesh, int firstVertex) {
        super(mesh, firstVertex, FoodWidget::currentFoodUnits,
                IconAtlas.FOOD_FULL, IconAtlas.FOOD_HALF, IconAtlas.FOOD_EMPTY,
                -1f, false);
    }

    private static int currentFoodUnits() {
        Player player = Minecraft.getInstance().player;
        return player == null ? 0 : player.getFoodData().getFoodLevel() * 2;
    }
}
