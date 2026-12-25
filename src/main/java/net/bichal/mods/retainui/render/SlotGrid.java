package net.bichal.mods.retainui.render;

import net.bichal.mods.retainui.hud.HudState;
import net.bichal.mods.retainui.hud.MovingItems;
import net.bichal.mods.retainui.hud.RetainedLayer;
import net.bichal.mods.stasis.record.Recording;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The slots of the open container screen, drawn by the screen itself once per tick and after each input, and repeated
 * in the frames between. Vanilla draws them one by one, and each item and count with draw calls of its own.
 *
 * <p>The first slot that the screen draws in a frame stands for all, and the others are skipped. The slot under the
 * mouse is drawn in every frame, because mods animate it. Its highlight, the item on the cursor and the tooltip are not
 * part of the slots.
 */
public final class SlotGrid {

    /** What a screen does to draw a slot. */
    @FunctionalInterface
    public interface SlotDrawing {
        void draw(GuiGraphics graphics, Slot slot);
    }

    private static final Set<Class<?>> LEFT_ALONE = new HashSet<>();

    private static WeakReference<AbstractContainerScreen<?>> screen = new WeakReference<>(null);
    private static Recording recording = new Recording("");
    /** The {@link HudState} it was recorded in. */
    private static int state;
    private static boolean moves;
    /** The slot left out of it. */
    private static Slot hovered;
    /** In the frame under way. */
    private static boolean drawn;

    private SlotGrid() {
    }

    /** Has the slots of a screen drawn as ever, because it animates them. */
    public static void leave(Class<? extends AbstractContainerScreen<?>> screen) {
        synchronized (LEFT_ALONE) {
            LEFT_ALONE.add(screen);
        }
    }

    /** A container screen starts to draw itself. */
    public static void beginFrame() {
        drawn = false;
    }

    /** In place of drawing {@code slot}, with the mouse over {@code nowHovered}, or null. */
    public static void draw(AbstractContainerScreen<?> current, GuiGraphics graphics, Slot slot, Slot nowHovered, SlotDrawing drawing) {
        if (!RetainedLayer.enabled || !screen.refersTo(current) && !open(current) || recording.refused()) {
            drawing.draw(graphics, slot);
            return;
        }
        if (drawn) {
            if (slot == hovered) {
                drawing.draw(graphics, slot);
            }
            return;
        }
        int now = HudState.current(graphics);
        if (moves || state != now || hovered != nowHovered) {
            state = now;
            hovered = nowHovered;
            record(current, drawing);
            if (recording.refused()) {
                drawing.draw(graphics, slot);
                return;
            }
        }
        drawn = true;
        recording.draw(graphics);
        if (slot == hovered) {
            drawing.draw(graphics, slot);
        }
    }

    private static boolean open(AbstractContainerScreen<?> current) {
        close();
        synchronized (LEFT_ALONE) {
            if (LEFT_ALONE.contains(current.getClass())) {
                return false;
            }
        }
        screen = new WeakReference<>(current);
        recording = new Recording("The slots of " + current.getClass().getName());
        state = 0;
        return true;
    }

    /** Frees what is kept of a screen that is no longer open. */
    public static void close() {
        screen = new WeakReference<>(null);
        hovered = null;
        recording.close();
    }

    private static void record(AbstractContainerScreen<?> current, SlotDrawing drawing) {
        moves = false;
        var player = Minecraft.getInstance().player;
        recording.record(recorder -> {
            List<Slot> slots = current.getMenu().slots;
            for (int i = 0; i < slots.size(); i++) {
                Slot slot = slots.get(i);
                if (slot != hovered && slot.isActive()) {
                    drawing.draw(recorder, slot);
                    moves |= MovingItems.moves(player, slot.getItem());
                }
            }
        });
    }
}
