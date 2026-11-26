package net.bichal.mods.retainui.hud;

import net.bichal.mods.retainui.render.IconAtlas;
import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.gpu.VertexFormat;
import net.bichal.mods.stasis.invalidate.Invalidator;
import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.StasisWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.nio.ByteBuffer;

/**
 * XP bar: the background and the filled part, re-baked only when the filled
 * width changes by a whole pixel (vanilla draws {@code (int) (progress * 183)}
 * pixels of the 182-pixel progress sprite, cropped, not scaled). The level
 * number above the bar is vanilla's own layer and is left alone.
 */
public final class ExperienceWidget extends StasisWidget {

    public static final int QUADS = 2; // background + progress fill
    private static final float BAR_WIDTH = 182f;
    private static final float BAR_HEIGHT = 5f;

    public ExperienceWidget(QuadMesh mesh, int firstVertex) {
        super(mesh, firstVertex, QUADS);
        bindTrigger(Invalidator.ofInt(ExperienceWidget::filledPixels, DirtyFlag.CONTENT));
    }

    /** Filled width in pixels, or -1 while vanilla draws the bar. */
    private static int filledPixels() {
        Player player = Minecraft.getInstance().player;
        if (player == null || !HudGates.experience()) {
            return -1;
        }
        return Math.min((int) BAR_WIDTH, (int) (player.experienceProgress * (BAR_WIDTH + 1f)));
    }

    @Override
    protected void writeQuads(ByteBuffer staging) {
        int filled = filledPixels();
        if (filled < 0) {
            VertexFormat.writeDegenerateQuad(staging);
        } else {
            IconQuadWriter.writeIcon(staging, IconAtlas.XP_BAR_BACKGROUND, x(), y(), BAR_WIDTH, BAR_HEIGHT);
        }
        if (filled > 0) {
            IconQuadWriter.writeIconCropped(staging, IconAtlas.XP_BAR_PROGRESS, x(), y(), BAR_WIDTH, BAR_HEIGHT, filled / BAR_WIDTH);
        } else {
            VertexFormat.writeDegenerateQuad(staging);
        }
    }
}
