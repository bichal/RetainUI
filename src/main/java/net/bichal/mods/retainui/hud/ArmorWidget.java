package net.bichal.mods.retainui.hud;

import net.bichal.mods.retainui.render.IconAtlas;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.invalidate.Invalidator;
import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.StasisWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.nio.ByteBuffer;

/** Ten-point armor row, mirroring {@link HealthWidget}'s structure one row below it. */
public final class ArmorWidget extends StasisWidget {

    public static final int MAX_QUADS = 10;
    private static final float ICON_SIZE = 9f;
    private static final float SPACING = 8f;

    public ArmorWidget(QuadMesh mesh, int firstVertex, int quadCapacity) {
        super(mesh, firstVertex, quadCapacity);
        bindTrigger(Invalidator.ofInt(this::currentArmor, DirtyFlag.CONTENT));
    }

    private int currentArmor() {
        Player player = Minecraft.getInstance().player;
        return player == null ? 0 : player.getArmorValue();
    }

    @Override
    protected void writeQuads(ByteBuffer staging) {
        int armor = currentArmor();
        for (int i = 0; i < MAX_QUADS; i++) {
            float iconX = x() + i * SPACING;
            int remaining = armor - i * 2;
            var sprite = remaining >= 2 ? IconAtlas.ARMOR_FULL
                    : remaining == 1 ? IconAtlas.ARMOR_HALF
                    : IconAtlas.ARMOR_EMPTY;
            if (remaining <= 0 && armor == 0) {
                IconQuadWriter.writeDegenerate(staging); // no armor worn: row is absent, not drawn empty
            } else {
                IconQuadWriter.writeIcon(staging, sprite, iconX, y(), ICON_SIZE);
            }
        }
    }
}
