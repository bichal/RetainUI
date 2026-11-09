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
 * Hotbar frame + selection cursor. Item icons themselves (which must reflect
 * live inventory contents, durability bars and stack-count text) are
 * deliberately left to vanilla's {@code ItemRenderer}/{@code GuiGraphics} per
 * frame rather than baked here — that is live, per-item GL state the spec's
 * "zero-allocation" complaint is not about (item icon draws are not the
 * geometry-rebuild-every-frame cost center; a 9-slot bar is cheap regardless).
 * Only the static frame and the selection highlight — which really do redraw
 * identically most frames — are Stasis-baked.
 */
public final class HotbarWidget extends StasisWidget {

    public static final int MAX_QUADS = 2; // frame + selection cursor
    private static final float FRAME_WIDTH = 182f;
    private static final float FRAME_HEIGHT = 22f;
    private static final float SLOT_WIDTH = 20f;

    public HotbarWidget(QuadMesh mesh, int firstVertex, int quadCapacity) {
        super(mesh, firstVertex, quadCapacity);
        bindTrigger(Invalidator.ofInt(this::selectedSlot, DirtyFlag.CONTENT));
    }

    private int selectedSlot() {
        Player player = Minecraft.getInstance().player;
        // Inventory.selected is a public field in this version, not a getter
        // (confirmed via a real compile error, not guessed).
        return player == null ? 0 : player.getInventory().selected;
    }

    @Override
    protected void writeQuads(ByteBuffer staging) {
        IconQuadWriter.writeIcon(staging, IconAtlas.HOTBAR, x(), y(), FRAME_WIDTH, FRAME_HEIGHT, 0xFFFFFFFF);
        float cursorX = x() - 1f + selectedSlot() * SLOT_WIDTH;
        IconQuadWriter.writeIcon(staging, IconAtlas.HOTBAR_SELECTION, cursorX, y() - 1f, SLOT_WIDTH + 2f, FRAME_HEIGHT + 2f, 0xFFFFFFFF);
    }
}
