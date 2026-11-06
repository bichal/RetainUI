package net.bichal.mods.retainui.hud;

import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.invalidate.Invalidator;
import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.StasisWidget;
import net.bichal.mods.retainui.render.IconAtlas;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.nio.ByteBuffer;

/**
 * Ten-heart row, rebaked only when health or max-health changes (bound via an
 * int {@link Invalidator} polled once per client tick, never per frame).
 */
public final class HealthWidget extends StasisWidget {

    public static final int MAX_QUADS = 10; // 10 hearts, one quad each (half-heart handled by sprite choice)
    private static final float ICON_SIZE = 9f;
    private static final float SPACING = 8f;

    public HealthWidget(QuadMesh mesh, int firstVertex, int quadCapacity) {
        super(mesh, firstVertex, quadCapacity);
        bindTrigger(Invalidator.ofInt(this::currentHealthUnits, DirtyFlag.CONTENT));
    }

    private int currentHealthUnits() {
        Player player = Minecraft.getInstance().player;
        return player == null ? 0 : Math.round(player.getHealth() * 2f); // half-heart resolution
    }

    @Override
    protected void writeQuads(ByteBuffer staging) {
        int halfHearts = currentHealthUnits();
        for (int i = 0; i < MAX_QUADS; i++) {
            float iconX = x() + i * SPACING;
            int remaining = halfHearts - i * 2;
            var sprite = remaining >= 2 ? IconAtlas.HEART_FULL
                    : remaining == 1 ? IconAtlas.HEART_HALF
                    : IconAtlas.HEART_CONTAINER;
            IconQuadWriter.writeIcon(staging, sprite, iconX, y(), ICON_SIZE);
        }
    }
}
