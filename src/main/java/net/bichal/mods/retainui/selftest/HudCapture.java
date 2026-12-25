package net.bichal.mods.retainui.selftest;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.bichal.mods.retainui.experimental.PausedFrame;
import net.bichal.mods.retainui.experimental.ScreenSnapshot;
import net.bichal.mods.retainui.hud.RetainedLayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.ClientHooks;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.function.Consumer;

/** Renders the GUI the way the game does, over a flat grey in place of the world. */
final class HudCapture {

    private static final float BACKGROUND = 0.35f;
    /** With the experimental mode on. What is see-through is blended twice, and rounded twice. */
    static final boolean EXPERIMENTAL = Boolean.getBoolean("retainui.selftest.experimental");
    private static final int TOLERANCE = EXPERIMENTAL ? 3 : 0;

    private HudCapture() {
    }

    /**
     * @param differing the pixels that do, numbered from the top left
     * @param unsteady  how many pixels were left out, because two pictures without the mod differ in them already
     */
    record Result(BitSet differing, int width, int maxDifference, int unsteady, int vanillaError, int retainedError) {

        boolean pass() {
            // An error that is there without the mod is another's.
            return differing.isEmpty() && (retainedError == GL11.GL_NO_ERROR || vanillaError != GL11.GL_NO_ERROR);
        }

        String describe() {
            return (pass() ? "PASS" : "FAIL") + " differingPixels=" + differing.cardinality() + " maxChannelDiff=" + maxDifference
                    + (unsteady > 0 ? " unsteadyPixels=" + unsteady : "") + " glError=" + vanillaError + "/" + retainedError;
        }
    }

    /** What is drawn to be compared, with the mod or without. */
    @FunctionalInterface
    interface Content {
        void draw(GuiGraphics graphics, boolean retained);
    }

    /** All renders happen now, one after the other, so nothing but the renderer differs between them. */
    static Result compare(Minecraft mc, Scenario scenario, Path directory, boolean sample) throws IOException {
        // What is recorded now is out of date after it.
        RetainedLayer.recordAgain();
        render(mc, true, sample);
        scenario.meanwhile().accept(mc);
        return compare(mc, scenario.name(), directory, gui(mc, sample));
    }

    static Result compare(Minecraft mc, String name, Path directory, Content content) throws IOException {
        Files.createDirectories(directory);
        Files.deleteIfExists(directory.resolve(name + "-diff.png"));
        // Lets vanilla's HUD state (heart blink, displayed health) catch up before the first image.
        draw(mc, false, content);
        drainErrors();
        draw(mc, false, content);
        int vanillaError = drainErrors();
        try (NativeImage vanilla = read(mc)) {
            // Twice in one tick: the second only repeats what the first recorded.
            draw(mc, true, content);
            draw(mc, true, content);
            int retainedError = drainErrors();
            try (NativeImage retained = read(mc)) {
                draw(mc, false, content);
                drainErrors();
                try (NativeImage again = read(mc);
                     NativeImage diff = new NativeImage(vanilla.getWidth(), vanilla.getHeight(), false)) {
                    BitSet differing = new BitSet();
                    int max = 0, unsteady = 0;
                    for (int y = 0; y < vanilla.getHeight(); y++) {
                        for (int x = 0; x < vanilla.getWidth(); x++) {
                            int before = vanilla.getPixelRGBA(x, y);
                            int difference = difference(before, retained.getPixelRGBA(x, y));
                            if (difference(before, again.getPixelRGBA(x, y)) != 0) {
                                unsteady++;
                                difference = 0;
                            }
                            if (difference <= TOLERANCE) {
                                difference = 0;
                            }
                            differing.set(y * vanilla.getWidth() + x, difference != 0);
                            max = Math.max(max, difference);
                            diff.setPixelRGBA(x, y, difference == 0 ? (before >>> 2 & 0x3F3F3F) | 0xFF000000 : 0xFFFF00FF);
                        }
                    }
                    vanilla.writeToFile(directory.resolve(name + "-vanilla.png"));
                    retained.writeToFile(directory.resolve(name + "-retained.png"));
                    if (unsteady > 0) {
                        again.writeToFile(directory.resolve(name + "-again.png"));
                    }
                    if (!differing.isEmpty()) {
                        diff.writeToFile(directory.resolve(name + "-diff.png"));
                    }
                    return new Result(differing, vanilla.getWidth(), max, unsteady, vanillaError, retainedError);
                }
            }
        } finally {
            RetainedLayer.enabled = true;
        }
    }

    private static int difference(int a, int b) {
        int difference = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            difference = Math.max(difference, Math.abs((a >>> shift & 0xFF) - (b >>> shift & 0xFF)));
        }
        return difference;
    }

    static void render(Minecraft mc, boolean retained, boolean sample) {
        draw(mc, retained, gui(mc, sample));
    }

    /** The HUD, and the open screen over it. */
    static Content gui(Minecraft mc, boolean sample) {
        return (graphics, retained) -> {
            mc.gui.render(graphics, mc.getTimer());
            if (sample) {
                Sample.draw(graphics, retained);
            }
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            if (mc.screen != null) {
                // The mouse is over a slot, if it is an inventory.
                int x = graphics.guiWidth() / 2 + 3, y = graphics.guiHeight() / 2 + 8;
                ScreenSnapshot.draw(mc.screen, graphics, x, y, mc.getTimer().getGameTimeDeltaTicks(),
                        (to, delta) -> ClientHooks.drawScreen(mc.screen, to, x, y, delta));
            }
        };
    }

    /** Into the game's own target, which mods may bind and vanilla blurs. The next frame draws over it. */
    private static void draw(Minecraft mc, boolean retained, Content content) {
        RetainedLayer.enabled = retained;
        var window = mc.getWindow();
        RenderTarget target = mc.getMainRenderTarget();
        target.bindWrite(true);
        RenderSystem.clearColor(BACKGROUND, BACKGROUND, BACKGROUND, 1);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.backupProjectionMatrix();
        float farPlane = ClientHooks.getGuiFarPlane();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, (float) (window.getWidth() / window.getGuiScale()),
                (float) (window.getHeight() / window.getGuiScale()), 0, 1000, farPlane), VertexSorting.ORTHOGRAPHIC_Z);
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.translation(0, 0, 10000 - farPlane);
        RenderSystem.applyModelViewMatrix();
        Lighting.setupFor3DItems();
        RenderSystem.enableCull();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        // Forget the vertex array vanilla believes is bound, so every render starts the same.
        BufferUploader.reset();
        GuiGraphics gui = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
        content.draw(gui, retained);
        gui.flush();
        modelView.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
    }

    /** @return what is wrong with how the frames of a paused game are drawn again, or null */
    static String pausedFrames() {
        Minecraft mc = Minecraft.getInstance();
        int[] drawn = new int[1];
        Runnable frame = () -> {
            drawn[0]++;
            fill(mc, 1, 0);
        };
        drainErrors();
        RetainedLayer.recordAgain();
        PausedFrame.draw(frame);
        // As a mod that draws over the finished frame.
        fill(mc, 0, 1);
        PausedFrame.draw(frame);
        if (drawn[0] != 1) {
            return "it was drawn " + drawn[0] + " times";
        }
        try (NativeImage image = read(mc)) {
            int pixel = image.getPixelRGBA(image.getWidth() / 2, image.getHeight() / 2) & 0xFFFFFF;
            if (pixel != 0xFF) {
                return "it shows " + Integer.toHexString(pixel);
            }
        }
        RetainedLayer.recordAgain();
        PausedFrame.draw(frame);
        if (drawn[0] != 2) {
            return "it was not drawn after an input";
        }
        int error = drainErrors();
        return error == GL11.GL_NO_ERROR ? null : "glError=" + error;
    }

    private static void fill(Minecraft mc, float red, float green) {
        mc.getMainRenderTarget().bindWrite(true);
        RenderSystem.clearColor(red, green, 0, 1);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
    }

    private static NativeImage read(Minecraft mc) {
        RenderTarget target = mc.getMainRenderTarget();
        NativeImage image = new NativeImage(target.width, target.height, false);
        RenderSystem.bindTexture(target.getColorTextureId());
        image.downloadTexture(0, true);
        image.flipY();
        return image;
    }

    /** The first pending GL error, after clearing all of them. */
    static int drainErrors() {
        int first = GL11.glGetError();
        for (int i = 0; i < 32 && GL11.glGetError() != GL11.GL_NO_ERROR; i++) {
            // nothing
        }
        return first;
    }
}
