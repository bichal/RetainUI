package net.bichal.mods.retainui.hud;

import net.bichal.mods.retainui.render.IconAtlas;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.invalidate.Invalidator;
import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.StasisWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.nio.ByteBuffer;

/**
 * XP bar: background + a progress quad whose width is re-baked only when
 * {@code experienceProgress} crosses a visually meaningful threshold (bound
 * via the float {@link Invalidator} with a small epsilon) rather than every
 * tick it ticks up fractionally — "movement threshold cross" from the spec,
 * applied to a progress bar instead of player position.
 */
public final class ExperienceWidget extends StasisWidget {

    public static final int MAX_QUADS = 2; // background + progress fill
    private static final float BAR_WIDTH = 182f;
    private static final float BAR_HEIGHT = 5f;
    private static final float EPSILON = 1f / BAR_WIDTH; // ~1px of visual change

    public ExperienceWidget(QuadMesh mesh, int firstVertex, int quadCapacity) {
        super(mesh, firstVertex, quadCapacity);
        bindTrigger(Invalidator.ofFloat(this::currentProgress, EPSILON, DirtyFlag.CONTENT));
    }

    private float currentProgress() {
        Player player = Minecraft.getInstance().player;
        return player == null ? 0f : player.experienceProgress;
    }

    @Override
    protected void writeQuads(ByteBuffer staging) {
        IconQuadWriter.writeIcon(staging, IconAtlas.XP_BAR_BACKGROUND, x(), y(), BAR_WIDTH, BAR_HEIGHT, 0xFFFFFFFF);
        float progressWidth = BAR_WIDTH * Math.max(0f, Math.min(1f, currentProgress()));
        if (progressWidth > 0f) {
            IconQuadWriter.writeIcon(staging, IconAtlas.XP_BAR_PROGRESS, x(), y(), progressWidth, BAR_HEIGHT, 0xFFFFFFFF);
        } else {
            IconQuadWriter.writeDegenerate(staging);
        }
    }
}
