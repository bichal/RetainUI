package net.bichal.mods.retainui.hud;

import net.bichal.mods.retainui.render.IconAtlas;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.invalidate.Invalidator;
import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.StasisWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.nio.ByteBuffer;

/** Ten-drumstick row, drawn right-to-left from the HUD's right edge (vanilla convention). */
public final class FoodWidget extends StasisWidget {

    public static final int MAX_QUADS = 10;
    private static final float ICON_SIZE = 9f;
    private static final float SPACING = 8f;

    public FoodWidget(QuadMesh mesh, int firstVertex, int quadCapacity) {
        super(mesh, firstVertex, quadCapacity);
        bindTrigger(Invalidator.ofInt(this::currentFoodUnits, DirtyFlag.CONTENT));
    }

    private int currentFoodUnits() {
        Player player = Minecraft.getInstance().player;
        return player == null ? 0 : player.getFoodData().getFoodLevel() * 2;
    }

    @Override
    protected void writeQuads(ByteBuffer staging) {
        int halfDrumsticks = currentFoodUnits();
        for (int i = 0; i < MAX_QUADS; i++) {
            float iconX = x() - i * SPACING; // right-anchored: index 0 is rightmost
            int remaining = halfDrumsticks - i * 2;
            var sprite = remaining >= 2 ? IconAtlas.FOOD_FULL
                    : remaining == 1 ? IconAtlas.FOOD_HALF
                    : IconAtlas.FOOD_EMPTY;
            IconQuadWriter.writeIcon(staging, sprite, iconX, y(), ICON_SIZE);
        }
    }
}
