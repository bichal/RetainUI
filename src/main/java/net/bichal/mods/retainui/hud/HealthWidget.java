package net.bichal.mods.retainui.hud;

import net.bichal.mods.retainui.render.IconAtlas;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** Ten-heart row, left-anchored, hearts over their containers. See {@link TenPointIconRow}. */
public final class HealthWidget extends TenPointIconRow {

    public static final int QUADS = quadCount(true);

    public HealthWidget(QuadMesh mesh, int firstVertex) {
        super(mesh, firstVertex, HealthWidget::currentHealth,
                IconAtlas.HEART_FULL, IconAtlas.HEART_HALF, IconAtlas.HEART_CONTAINER,
                +1f, true, false);
    }

    /** Health points as vanilla shows them (rounded up, two per heart). */
    private static int currentHealth() {
        Player player = Minecraft.getInstance().player;
        return player == null || !HudGates.health() ? HIDDEN : Mth.ceil(player.getHealth());
    }
}
