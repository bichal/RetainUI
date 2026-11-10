package net.bichal.mods.retainui.hud;

import net.bichal.mods.retainui.render.IconAtlas;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Ten-heart row, left-anchored. See {@link TenPointIconRow}. */
public final class HealthWidget extends TenPointIconRow {

    public HealthWidget(QuadMesh mesh, int firstVertex) {
        super(mesh, firstVertex, HealthWidget::currentHealthUnits,
                IconAtlas.HEART_FULL, IconAtlas.HEART_HALF, IconAtlas.HEART_CONTAINER,
                +1f, false);
    }

    private static int currentHealthUnits() {
        Player player = Minecraft.getInstance().player;
        return player == null ? 0 : Math.round(player.getHealth() * 2f); // half-heart resolution
    }
}
