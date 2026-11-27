package net.bichal.mods.retainui.cache;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.bichal.mods.retainui.config.RetainUIConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.joml.Matrix4fStack;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL33;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The {@code debugOverlay} option: shows what the caches redraw.
 * <ul>
 *   <li>each cached image flashes in its own shape on the frame it is redrawn, then fades
 *       out: an area that keeps glowing is redrawn all the time. The flash is white while
 *       the image is redrawn a few times per second, yellow from {@value #BUSY} and red
 *       from {@value #HOT} redraws per second;</li>
 *   <li>a list in the bottom-right corner (once it outgrows half the screen, scrolled with
 *       the arrow keys, or with the mouse wheel, Shift for sideways, under a screen such as
 *       the chat) gives each cache's redraws over the last second, in
 *       the same colors, under the part of the GUI it belongs to (a name {@code "HUD/F3"} is
 *       listed as {@code F3} under {@code HUD}), plus how often the paused world and the menu blur are
 *       rendered and how many icons the item atlas adds.</li>
 * </ul>
 */
public final class DebugOverlay {

    static final int BUSY = 8;
    static final int HOT = 20;
    private static final long SECOND = 1_000_000_000L;
    private static final long FLASH = 300_000_000L;
    private static final long FORGET = 3 * SECOND;
    private static final float FLASH_ALPHA = 0.45f;
    private static final int INDENT = 10;
    private static final int BAR = 3;
    private static final int SCROLL_STEP = 20;

    /** Where the list was last drawn (x1, y1, x2, y2, GUI pixels), and how far it is scrolled. */
    private static final int[] box = new int[4];
    private static int scrollX;
    private static int scrollY;
    private static int maxScrollX;
    private static int maxScrollY;

    private static final class Stat {
        final long[] times = new long[256];
        int count;
        int head;
        long last = Long.MIN_VALUE / 2;
        long seen;

        void add(long now) {
            times[head] = now;
            head = (head + 1) % times.length;
            count = Math.min(count + 1, times.length);
            last = now;
            seen = now;
        }

        int perSecond(long now) {
            int n = 0;
            for (int i = 0; i < count; i++) {
                if (now - times[(head - 1 - i + times.length) % times.length] < SECOND) {
                    n++;
                } else {
                    break;
                }
            }
            return n;
        }
    }

    private static final Map<String, Stat> STATS = new LinkedHashMap<>();

    private DebugOverlay() {
    }

    public static boolean enabled() {
        return RetainUIConfig.DEBUG_OVERLAY.get();
    }

    /** {@code name} was redrawn (or rendered, for the paused world and the blur) this frame. */
    public static void redrawn(String name) {
        if (enabled()) {
            STATS.computeIfAbsent(name, n -> new Stat()).add(Util.getNanos());
        }
    }

    /** {@code name}'s image was put on screen (or reused) this frame, redrawn or not. */
    public static void shown(String name) {
        if (!enabled()) {
            return;
        }
        STATS.computeIfAbsent(name, n -> new Stat()).seen = Util.getNanos();
    }

    /**
     * After an image is composited with the quad just drawn: draws the same quad again,
     * white (or the warning color) where the image has content, as strong as the flash.
     * The image's alpha is read as its color through a texture swizzle, so the flash
     * takes the exact shape of what the cache holds.
     */
    static void flash(String name, int texture, Runnable quad) {
        shown(name);
        Stat stat = STATS.get(name);
        long now = Util.getNanos();
        float strength = 1f - (float) (now - stat.last) / FLASH;
        if (strength <= 0f) {
            return;
        }
        float[] color = color(stat.perSecond(now));
        float a = strength * FLASH_ALPHA;
        GlStateManager._bindTexture(texture);
        GL11.glTexParameteriv(GL11.GL_TEXTURE_2D, GL33.GL_TEXTURE_SWIZZLE_RGBA,
                new int[]{GL11.GL_ALPHA, GL11.GL_ALPHA, GL11.GL_ALPHA, GL11.GL_ALPHA});
        RenderSystem.setShaderColor(color[0] * a, color[1] * a, color[2] * a, a);
        try {
            quad.run();
        } finally {
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            GlStateManager._bindTexture(texture);
            GL11.glTexParameteriv(GL11.GL_TEXTURE_2D, GL33.GL_TEXTURE_SWIZZLE_RGBA,
                    new int[]{GL11.GL_RED, GL11.GL_GREEN, GL11.GL_BLUE, GL11.GL_ALPHA});
        }
    }

    /** A part with one entry named after it ("JEI") is listed as that entry alone. */
    private static boolean isSingle(Map.Entry<String, List<Map.Entry<String, Stat>>> part) {
        return part.getValue().size() == 1 && part.getValue().get(0).getKey().equals(part.getKey());
    }

    private static String label(String name) {
        return name.substring(name.indexOf('/') + 1);
    }

    private static float[] color(int perSecond) {
        if (perSecond >= HOT) {
            return new float[]{1f, 0.25f, 0.2f};
        }
        if (perSecond >= BUSY) {
            return new float[]{1f, 0.85f, 0.2f};
        }
        return new float[]{1f, 1f, 1f};
    }

    /** True if the cursor is over the list (GUI pixels). */
    private static boolean over(double mouseX, double mouseY) {
        return mouseX >= box[0] && mouseX < box[2] && mouseY >= box[1] && mouseY < box[3];
    }

    private static boolean scrollBy(int dx, int dy) {
        if (!enabled() || maxScrollX <= 0 && maxScrollY <= 0) {
            return false;
        }
        scrollX = Math.max(0, Math.min(scrollX + dx, maxScrollX));
        scrollY = Math.max(0, Math.min(scrollY + dy, maxScrollY));
        return true;
    }

    /**
     * The mouse wheel over the list (with a screen open, the cursor being free): scrolls it
     * down and up, or sideways with Shift held, as in a browser. True if it scrolled.
     */
    public static boolean scroll(double mouseX, double mouseY, double deltaX, double deltaY) {
        if (!over(mouseX, mouseY)) {
            return false;
        }
        if (Screen.hasShiftDown()) {
            return scrollBy((int) -Math.round((deltaY + deltaX) * SCROLL_STEP), 0);
        }
        return scrollBy((int) -Math.round(deltaX * SCROLL_STEP), (int) -Math.round(deltaY * SCROLL_STEP));
    }

    /**
     * An arrow key: scrolls the list that way. In game it always does; with a screen open
     * (the chat, a menu) only while the cursor is over the list, so the screen keeps its
     * arrows otherwise. True if it scrolled.
     */
    public static boolean arrow(int key, boolean screenOpen) {
        if (screenOpen) {
            Minecraft mc = Minecraft.getInstance();
            double scale = (double) mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
            if (!over(mc.mouseHandler.xpos() * scale, mc.mouseHandler.ypos() * scale)) {
                return false;
            }
        }
        return switch (key) {
            case GLFW.GLFW_KEY_UP -> scrollBy(0, -SCROLL_STEP);
            case GLFW.GLFW_KEY_DOWN -> scrollBy(0, SCROLL_STEP);
            case GLFW.GLFW_KEY_LEFT -> scrollBy(-SCROLL_STEP, 0);
            case GLFW.GLFW_KEY_RIGHT -> scrollBy(SCROLL_STEP, 0);
            default -> false;
        };
    }

    /** End of the frame: the list of caches, bottom-right, over everything. */
    public static void drawLegend() {
        if (!enabled() || CaptureTarget.isCapturing()) {
            if (!enabled()) {
                STATS.clear();
            }
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics graphics = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
        Font font = mc.font;
        long now = Util.getNanos();
        STATS.values().removeIf(stat -> now - stat.seen > FORGET);
        // "HUD/F3" is listed as F3 under HUD, parts in the order they first showed up
        Map<String, List<Map.Entry<String, Stat>>> parts = new LinkedHashMap<>();
        for (Map.Entry<String, Stat> entry : STATS.entrySet()) {
            int slash = entry.getKey().indexOf('/');
            parts.computeIfAbsent(slash < 0 ? entry.getKey() : entry.getKey().substring(0, slash),
                    p -> new ArrayList<>()).add(entry);
        }
        int width = 0;
        int rows = 0;
        for (Map.Entry<String, List<Map.Entry<String, Stat>>> part : parts.entrySet()) {
            for (Map.Entry<String, Stat> entry : part.getValue()) {
                width = Math.max(width, INDENT + font.width(label(entry.getKey()) + "  000/s"));
                rows++;
            }
            if (!isSingle(part)) {
                width = Math.max(width, font.width(part.getKey()));
                rows++;
            }
        }
        // bottom-right, at most half the screen each way; beyond that it scrolls
        int contentW = width + 6;
        int contentH = 10 * rows + 2;
        int maxW = graphics.guiWidth() / 2 - 4;
        int maxH = graphics.guiHeight() / 2 - 4;
        boolean barY = contentH > maxH;
        boolean barX = contentW > maxW - (barY ? BAR + 1 : 0);
        barY = contentH > maxH - (barX ? BAR + 1 : 0);
        int viewW = Math.min(contentW, maxW - (barY ? BAR + 1 : 0));
        int viewH = Math.min(contentH, maxH - (barX ? BAR + 1 : 0));
        maxScrollX = contentW - viewW;
        maxScrollY = contentH - viewH;
        scrollX = Math.max(0, Math.min(scrollX, maxScrollX));
        scrollY = Math.max(0, Math.min(scrollY, maxScrollY));
        int x2 = graphics.guiWidth() - 2;
        int y2 = graphics.guiHeight() - 2;
        int x1 = x2 - viewW - (barY ? BAR + 1 : 0);
        int y1 = y2 - viewH - (barX ? BAR + 1 : 0);
        box[0] = x1;
        box[1] = y1;
        box[2] = x2;
        box[3] = y2;

        RenderSystem.disableDepthTest();
        // the GUI pass is over: put back the view it draws with (GameRenderer#render)
        Matrix4fStack view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.translation(0f, 0f, 10000f - net.neoforged.neoforge.client.ClientHooks.getGuiFarPlane());
        RenderSystem.applyModelViewMatrix();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 2000);
        graphics.fill(x1, y1, x2, y2, 0xD0000000);
        graphics.enableScissor(x1, y1, x1 + viewW, y1 + viewH);
        graphics.pose().pushPose();
        graphics.pose().translate(x1 + 3 - scrollX, y1 + 2 - scrollY, 0);
        int y = 0;
        for (Map.Entry<String, List<Map.Entry<String, Stat>>> part : parts.entrySet()) {
            int x = 0;
            if (!isSingle(part)) {
                graphics.drawString(font, part.getKey(), x, y, 0xFF88CCFF, false);
                y += 10;
                x += INDENT;
            }
            for (Map.Entry<String, Stat> entry : part.getValue()) {
                int perSecond = entry.getValue().perSecond(now);
                float[] c = color(perSecond);
                int rgb = 0xFF000000 | (int) (c[0] * 255) << 16 | (int) (c[1] * 255) << 8 | (int) (c[2] * 255);
                graphics.drawString(font, label(entry.getKey()), x, y, rgb, false);
                String rate = perSecond + "/s";
                graphics.drawString(font, rate, width - font.width(rate), y, rgb, false);
                y += 10;
            }
        }
        graphics.pose().popPose();
        graphics.disableScissor();
        if (barY) {
            int bx = x1 + viewW + 1;
            int thumb = Math.max(6, viewH * viewH / contentH);
            int at = y1 + (viewH - thumb) * scrollY / maxScrollY;
            graphics.fill(bx, y1, bx + BAR, y1 + viewH, 0x40FFFFFF);
            graphics.fill(bx, at, bx + BAR, at + thumb, 0xC0FFFFFF);
        }
        if (barX) {
            int by = y1 + viewH + 1;
            int thumb = Math.max(6, viewW * viewW / contentW);
            int at = x1 + (viewW - thumb) * scrollX / maxScrollX;
            graphics.fill(x1, by, x1 + viewW, by + BAR, 0x40FFFFFF);
            graphics.fill(at, by, at + thumb, by + BAR, 0xC0FFFFFF);
        }
        graphics.pose().popPose();
        graphics.flush();
        view.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableDepthTest();
    }
}
