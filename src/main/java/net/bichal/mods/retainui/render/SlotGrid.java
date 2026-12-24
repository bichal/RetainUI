package net.bichal.mods.retainui.render;

import net.bichal.mods.retainui.hud.MovingItems;
import net.bichal.mods.retainui.hud.RetainedLayer;
import net.bichal.mods.stasis.Stasis;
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
 * <p>The first slot that the screen draws in a frame stands for all, and the others are skipped. The highlight of the
 * one under the mouse, the item on the cursor and the tooltip are not part of it.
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
    private static int inputs;
    /** Of the recording. */
    private static int tick, reload, input;
    private static boolean moves;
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

    /** The mouse or a key did something, which may show in the slots before the next tick. */
    public static void onInput() {
        inputs++;
    }

    /** A container screen starts to draw itself. */
    public static void beginFrame() {
        drawn = false;
    }

    /** In place of drawing {@code slot}. */
    public static void draw(AbstractContainerScreen<?> current, GuiGraphics graphics, Slot slot, SlotDrawing drawing) {
        if (!RetainedLayer.enabled || !screen.refersTo(current) && !open(current) || recording.refused()) {
            drawing.draw(graphics, slot);
            return;
        }
        if (drawn) {
            return;
        }
        if (moves || tick != Stasis.ticks() || reload != Stasis.reloads() || input != inputs) {
            record(current, drawing);
            if (recording.refused()) {
                drawing.draw(graphics, slot);
                return;
            }
        }
        drawn = true;
        recording.draw(graphics);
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
        input = inputs - 1;
        return true;
    }

    /** Frees what is kept of a screen that is no longer open. */
    public static void close() {
        screen = new WeakReference<>(null);
        recording.close();
    }

    private static void record(AbstractContainerScreen<?> current, SlotDrawing drawing) {
        tick = Stasis.ticks();
        reload = Stasis.reloads();
        input = inputs;
        moves = false;
        var player = Minecraft.getInstance().player;
        recording.record(recorder -> {
            List<Slot> slots = current.getMenu().slots;
            for (int i = 0; i < slots.size(); i++) {
                Slot slot = slots.get(i);
                if (slot.isActive()) {
                    drawing.draw(recorder, slot);
                    moves |= MovingItems.moves(player, slot.getItem());
                }
            }
        });
    }
}
