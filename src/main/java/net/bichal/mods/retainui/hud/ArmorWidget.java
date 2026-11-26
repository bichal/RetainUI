package net.bichal.mods.retainui.hud;

import net.bichal.mods.retainui.render.IconAtlas;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Ten-point armor row, left-anchored, hidden entirely when wearing no armor. See {@link TenPointIconRow}. */
public final class ArmorWidget extends TenPointIconRow {

    public static final int QUADS = quadCount(false);

    public ArmorWidget(QuadMesh mesh, int firstVertex) {
        super(mesh, firstVertex, ArmorWidget::currentArmor,
                IconAtlas.ARMOR_FULL, IconAtlas.ARMOR_HALF, IconAtlas.ARMOR_EMPTY,
                +1f, false, true);
    }

    private static int currentArmor() {
        Player player = Minecraft.getInstance().player;
        return player == null || !HudGates.armor() ? HIDDEN : player.getArmorValue();
    }
}
