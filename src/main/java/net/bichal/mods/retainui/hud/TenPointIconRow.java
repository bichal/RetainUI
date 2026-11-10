package net.bichal.mods.retainui.hud;

import net.bichal.mods.stasis.gpu.QuadMesh;
import net.bichal.mods.stasis.invalidate.Invalidator;
import net.bichal.mods.stasis.tree.DirtyFlag;
import net.bichal.mods.stasis.tree.StasisWidget;
import net.minecraft.resources.ResourceLocation;

import java.nio.ByteBuffer;
import java.util.function.IntSupplier;

/**
 * Shared layout for vanilla's three "row of up to 10 icons, full/half/empty by
 * a 2-units-per-icon threshold" HUD rows: health, armor and food. Direction
 * (health/armor are left-anchored, food is right-anchored) and whether a
 * zero reading hides the whole row (armor only) are the only real
 * differences between the three -- see {@link HealthWidget},
 * {@link ArmorWidget} and {@link FoodWidget} for the thin subclasses.
 */
public abstract class TenPointIconRow extends StasisWidget {

    public static final int MAX_QUADS = 10;
    private static final float ICON_SIZE = 9f;
    private static final float SPACING = 8f;

    private final IntSupplier units;
    private final ResourceLocation fullSprite;
    private final ResourceLocation halfSprite;
    private final ResourceLocation emptySprite;
    private final float direction;
    private final boolean hideRowWhenZero;

    protected TenPointIconRow(QuadMesh mesh, int firstVertex, IntSupplier units,
                               ResourceLocation fullSprite, ResourceLocation halfSprite, ResourceLocation emptySprite,
                               float direction, boolean hideRowWhenZero) {
        super(mesh, firstVertex, MAX_QUADS);
        this.units = units;
        this.fullSprite = fullSprite;
        this.halfSprite = halfSprite;
        this.emptySprite = emptySprite;
        this.direction = direction;
        this.hideRowWhenZero = hideRowWhenZero;
        bindTrigger(Invalidator.ofInt(units, DirtyFlag.CONTENT));
    }

    @Override
    protected final void writeQuads(ByteBuffer staging) {
        int current = units.getAsInt();
        boolean hideRow = hideRowWhenZero && current == 0;
        for (int i = 0; i < MAX_QUADS; i++) {
            if (hideRow) {
                IconQuadWriter.writeDegenerate(staging);
                continue;
            }
            float iconX = x() + i * SPACING * direction;
            int remaining = current - i * 2;
            var sprite = remaining >= 2 ? fullSprite : remaining == 1 ? halfSprite : emptySprite;
            IconQuadWriter.writeIcon(staging, sprite, iconX, y(), ICON_SIZE);
        }
    }
}
