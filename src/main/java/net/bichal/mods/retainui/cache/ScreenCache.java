package net.bichal.mods.retainui.cache;

import net.bichal.mods.retainui.compat.ModCompat;
import net.bichal.mods.retainui.config.RetainUIConfig;
import net.bichal.mods.retainui.mixin.ScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * The parts of the open screen that are drawn every frame although they
 * rarely change, each kept in an image of its own:
 * <ul>
 *   <li>a container's panel ({@code renderBackground}: the dimmed world and {@code renderBg});
 *       entity previews drawn from it are held back while it is captured and drawn after its
 *       image every frame (through {@link EntityPreviewCache}), so turning the player does not
 *       redraw the panel;</li>
 *   <li>the widgets of any screen, drawn as usual while the mouse is over one of them so hover
 *       effects and tooltips keep working;</li>
 *   <li>a container's labels.</li>
 * </ul>
 * Only the screen on display is cached: a screen drawn by another one (as its backdrop) is not.
 * Driven by {@code ScreenMixin}, {@code AbstractContainerScreenMixin} and {@code InventoryScreenMixin}.
 */
public final class ScreenCache {

    /** An entity preview called for while the panel was being captured. */
    private record Preview(Matrix4f pose, int x1, int y1, int x2, int y2, int scale, float yOffset,
                           boolean followsMouse, float angleX, float angleY, LivingEntity entity) {
    }

    private static final OverlayCache PANEL = new OverlayCache("Screen panel", RetainUIConfig.PANEL);
    private static final OverlayCache WIDGETS = new OverlayCache("Screen widgets", RetainUIConfig.WIDGETS);
    private static final OverlayCache LABELS = new OverlayCache("Screen labels", RetainUIConfig.LABELS, true);

    private static final List<Preview> previews = new ArrayList<>();
    private static boolean recording;
    private static boolean panel;
    @Nullable
    private static Screen seen;

    /** 0: widgets not started this frame; 1: drawn as usual; 2: capturing; 3: image drawn. */
    private static int widgets;

    private ScreenCache() {
    }

    private static boolean onDisplay(Screen screen) {
        if (Minecraft.getInstance().screen != screen || !ModCompat.allowed(screen)) {
            return false;
        }
        if (seen != screen) {
            release();
            seen = screen;
        }
        return true;
    }

    // ---- container panel ----

    /** Before a container's {@code renderBackground}: true if it must be skipped (its image was drawn). */
    public static boolean beginPanel(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (!onDisplay(screen)) {
            return false;
        }
        panel = true;
        if (PANEL.begin(graphics, mouseX, mouseY)) {
            return true;
        }
        // drawn again: its previews are recorded anew (or, with the cache off, drawn in place)
        previews.clear();
        recording = PANEL.isCapturing();
        return false;
    }

    /** After the panel (drawn or not): the panel's image, then its entity previews on top. */
    public static void endPanel(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!panel) {
            return;
        }
        panel = false;
        recording = false;
        PANEL.end(graphics);
        for (Preview preview : previews) {
            graphics.pose().pushPose();
            graphics.pose().last().pose().set(preview.pose);
            if (preview.followsMouse) {
                InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, preview.x1, preview.y1, preview.x2, preview.y2,
                        preview.scale, preview.yOffset, mouseX, mouseY, preview.entity);
            } else {
                InventoryScreen.renderEntityInInventoryFollowsAngle(graphics, preview.x1, preview.y1, preview.x2, preview.y2,
                        preview.scale, preview.yOffset, preview.angleX, preview.angleY, preview.entity);
            }
            graphics.pose().popPose();
        }
    }

    /**
     * An entity preview is about to be drawn: true if it must be held back, because the
     * panel is being captured (it is drawn after the panel's image instead).
     */
    public static boolean holdPreview(GuiGraphics graphics, int x1, int y1, int x2, int y2, int scale, float yOffset,
                                      boolean followsMouse, float angleX, float angleY, LivingEntity entity) {
        if (!recording) {
            return false;
        }
        previews.add(new Preview(new Matrix4f(graphics.pose().last().pose()), x1, y1, x2, y2, scale, yOffset,
                followsMouse, angleX, angleY, entity));
        return true;
    }

    // ---- widgets ----

    /** Before each of a screen's widgets is drawn: true if it must be skipped (the widgets' image was drawn). */
    public static boolean widget(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (widgets == 0) {
            if (!onDisplay(screen)) {
                return false;
            }
            if (hovered(screen, mouseX, mouseY)) {
                widgets = 1;
            } else if (WIDGETS.begin(graphics, mouseX, mouseY)) {
                widgets = 3;
            } else {
                widgets = WIDGETS.isCapturing() ? 2 : 1;
            }
        }
        return widgets == 3;
    }

    /** After a screen's widgets. */
    public static void endWidgets(Screen screen, GuiGraphics graphics) {
        if (Minecraft.getInstance().screen != screen) {
            return;
        }
        if (widgets == 2) {
            WIDGETS.end(graphics);
        }
        widgets = 0;
    }

    private static boolean hovered(Screen screen, int mouseX, int mouseY) {
        for (Renderable renderable : ((ScreenAccessor) screen).retainui$renderables()) {
            if (renderable instanceof GuiEventListener listener && listener.isMouseOver(mouseX, mouseY)) {
                return true;
            }
        }
        return false;
    }

    // ---- labels ----

    /** Before a container's {@code renderLabels}: true if it must be skipped (its image was drawn). */
    public static boolean beginLabels(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        return onDisplay(screen) && LABELS.begin(graphics, mouseX, mouseY);
    }

    public static void endLabels(GuiGraphics graphics) {
        LABELS.end(graphics);
    }

    /** Screen closed or changed: free the images. */
    public static void release() {
        PANEL.release();
        WIDGETS.release();
        LABELS.release();
        previews.clear();
        recording = false;
        panel = false;
        widgets = 0;
        seen = null;
    }
}
