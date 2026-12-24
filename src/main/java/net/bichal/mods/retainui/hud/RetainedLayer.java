package net.bichal.mods.retainui.hud;

import net.bichal.mods.stasis.record.Recording;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.resources.ResourceLocation;

import java.util.function.BooleanSupplier;

/**
 * A layer of the HUD that runs once per tick, which is as often as what it shows can change, and is repeated from
 * video memory in the frames between. The layer itself does the drawing, with whatever other mods do to it, so there
 * is nothing about hearts or chat here.
 */
public final class RetainedLayer implements LayeredDraw.Layer {

    /** Off, every layer runs in every frame, as without the mod. */
    public static boolean enabled = true;

    private final ResourceLocation id;
    private final LayeredDraw.Layer layer;
    private final Recording recording;
    private final BooleanSupplier moving;
    private boolean moves;

    /** The {@link HudState} it was recorded in, and where the layers before it had left the two sides of the HUD. */
    private int state;
    private int leftHeight, rightHeight;
    /** How far the layer pushes up the ones after it, on each side of the hotbar. */
    private int leftGrowth, rightGrowth;

    public RetainedLayer(ResourceLocation id, LayeredDraw.Layer layer) {
        this(id, layer, () -> false);
    }

    /** @param moving asked at least once per tick: whether the layer has to run in every frame until it says otherwise */
    public RetainedLayer(ResourceLocation id, LayeredDraw.Layer layer, BooleanSupplier moving) {
        this.id = id;
        this.layer = layer;
        this.moving = moving;
        recording = new Recording("The HUD layer " + id);
    }

    public ResourceLocation id() {
        return id;
    }

    /** Whether it turned out not to be repeatable, so that it runs in every frame after all. */
    public boolean refused() {
        return recording.refused();
    }

    /** Has every layer run in the next frame, whether or not there has been a tick. */
    public static void recordAgain() {
        HudState.forget();
    }

    @Override
    public void render(GuiGraphics graphics, DeltaTracker delta) {
        if (!enabled || recording.refused()) {
            layer.render(graphics, delta);
            return;
        }
        Gui gui = Minecraft.getInstance().gui;
        int now = HudState.current(graphics);
        if (state != now || leftHeight != gui.leftHeight || rightHeight != gui.rightHeight) {
            state = now;
            moves = moving.getAsBoolean();
            leftHeight = gui.leftHeight;
            rightHeight = gui.rightHeight;
            if (!moves) {
                record(gui, delta);
            }
        }
        if (moves || recording.refused()) {
            layer.render(graphics, delta);
            return;
        }
        gui.leftHeight = leftHeight + leftGrowth;
        gui.rightHeight = rightHeight + rightGrowth;
        recording.draw(graphics);
    }

    private void record(Gui gui, DeltaTracker delta) {
        recording.record(recorder -> layer.render(recorder, delta));
        leftGrowth = gui.leftHeight - leftHeight;
        rightGrowth = gui.rightHeight - rightHeight;
        gui.leftHeight = leftHeight;
        gui.rightHeight = rightHeight;
    }
}
