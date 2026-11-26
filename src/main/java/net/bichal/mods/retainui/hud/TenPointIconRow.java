package net.bichal.mods.retainui.hud;

import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.gpu.VertexFormat;
import net.bichal.mods.stasis.invalidate.Invalidator;
import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.StasisWidget;
import net.minecraft.resources.ResourceLocation;

import java.nio.ByteBuffer;
import java.util.function.IntSupplier;

/**
 * Vanilla's "row of ten icons, two points per icon" HUD rows: health, armor
 * and food. The row reads {@code units} (0-20, or {@link #HIDDEN} when vanilla
 * draws the row instead, see {@link HudGates}) and re-bakes only when it changes.
 *
 * <p>Hearts and food are layered like vanilla draws them: the empty sprite in
 * every slot, with the full or half sprite on top (their half sprites are
 * transparent on one side). Armor's three sprites are complete on their own.
 */
public abstract class TenPointIconRow extends StasisWidget {

    public static final int ICONS = 10;
    /** {@code units} value that hides the row. */
    public static final int HIDDEN = -1;
    static final int EMPTY = 0;
    static final int HALF = 1;
    static final int FULL = 2;

    private static final float ICON_SIZE = 9f;
    private static final float SPACING = 8f;

    private final IntSupplier units;
    private final ResourceLocation fullSprite;
    private final ResourceLocation halfSprite;
    private final ResourceLocation emptySprite;
    private final float direction;
    private final boolean layered;
    private final boolean hideRowWhenZero;

    /**
     * @param direction {@code +1} fills left to right from {@code x()}, {@code -1} right to left
     * @param layered   draw {@code emptySprite} under every full/half icon (hearts, food)
     */
    protected TenPointIconRow(QuadMesh mesh, int firstVertex, IntSupplier units,
                              ResourceLocation fullSprite, ResourceLocation halfSprite, ResourceLocation emptySprite,
                              float direction, boolean layered, boolean hideRowWhenZero) {
        super(mesh, firstVertex, quadCount(layered));
        this.units = units;
        this.fullSprite = fullSprite;
        this.halfSprite = halfSprite;
        this.emptySprite = emptySprite;
        this.direction = direction;
        this.layered = layered;
        this.hideRowWhenZero = hideRowWhenZero;
        bindTrigger(Invalidator.ofInt(units, DirtyFlag.CONTENT));
    }

    /** Quads a row reserves: one per icon, two when an icon may sit on its empty background. */
    public static int quadCount(boolean layered) {
        return layered ? ICONS * 2 : ICONS;
    }

    /** {@link #FULL}, {@link #HALF} or {@link #EMPTY} for icon {@code index} of a row showing {@code units} points. */
    static int iconState(int units, int index) {
        int remaining = units - index * 2;
        return remaining >= 2 ? FULL : remaining == 1 ? HALF : EMPTY;
    }

    @Override
    protected final void writeQuads(ByteBuffer staging) {
        int current = units.getAsInt();
        int written = 0;
        if (current != HIDDEN && !(hideRowWhenZero && current == 0)) {
            for (int i = 0; i < ICONS; i++) {
                float iconX = x() + i * SPACING * direction;
                int state = iconState(current, i);
                if (layered || state == EMPTY) {
                    IconQuadWriter.writeIcon(staging, emptySprite, iconX, y(), ICON_SIZE, ICON_SIZE);
                    written++;
                }
                if (state != EMPTY) {
                    IconQuadWriter.writeIcon(staging, state == FULL ? fullSprite : halfSprite, iconX, y(), ICON_SIZE, ICON_SIZE);
                    written++;
                }
            }
        }
        for (; written < quadCapacity; written++) {
            VertexFormat.writeDegenerateQuad(staging);
        }
    }
}
