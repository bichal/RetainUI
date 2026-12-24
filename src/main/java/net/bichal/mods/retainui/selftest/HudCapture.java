package net.bichal.mods.retainui.selftest;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.VertexSorting;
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
import java.util.function.Consumer;

/** Renders the HUD into an offscreen target, set up the way the game renders its GUI, over a flat grey. */
final class HudCapture {

    private static final float BACKGROUND = 0.35f;
    private static TextureTarget target;

    private HudCapture() {
    }

    record Result(int differing, int maxDifference, int vanillaError, int retainedError) {

        boolean pass() {
            return differing == 0 && vanillaError == GL11.GL_NO_ERROR && retainedError == GL11.GL_NO_ERROR;
        }

        String describe() {
            return (pass() ? "PASS" : "FAIL") + " differingPixels=" + differing + " maxChannelDiff=" + maxDifference
                    + " glError=" + vanillaError + "/" + retainedError;
        }
    }

    /** Both renders happen now, one after the other, so nothing but the renderer differs between them. */
    static Result compare(Minecraft mc, Scenario scenario, Path directory, boolean sample) throws IOException {
        String name = scenario.name();
        Files.createDirectories(directory);
        // What is recorded now is out of date after it.
        render(mc, true, sample);
        scenario.meanwhile().accept(mc);
        Files.deleteIfExists(directory.resolve(name + "-diff.png"));
        // Lets vanilla's HUD state (heart blink, displayed health) catch up before the first image.
        render(mc, false, sample);
        drainErrors();
        render(mc, false, sample);
        int vanillaError = drainErrors();
        try (NativeImage vanilla = read(mc)) {
            vanilla.writeToFile(directory.resolve(name + "-vanilla.png"));
            // Twice in one tick: the second only repeats what the first recorded.
            render(mc, true, sample);
            render(mc, true, sample);
            int retainedError = drainErrors();
            try (NativeImage retained = read(mc);
                 NativeImage diff = new NativeImage(vanilla.getWidth(), vanilla.getHeight(), false)) {
                retained.writeToFile(directory.resolve(name + "-retained.png"));
                int differing = 0, max = 0;
                for (int y = 0; y < vanilla.getHeight(); y++) {
                    for (int x = 0; x < vanilla.getWidth(); x++) {
                        int a = vanilla.getPixelRGBA(x, y), b = retained.getPixelRGBA(x, y);
                        int difference = 0;
                        for (int shift = 0; shift < 24; shift += 8) {
                            difference = Math.max(difference, Math.abs((a >>> shift & 0xFF) - (b >>> shift & 0xFF)));
                        }
                        differing += difference == 0 ? 0 : 1;
                        max = Math.max(max, difference);
                        diff.setPixelRGBA(x, y, difference == 0 ? (a >>> 2 & 0x3F3F3F) | 0xFF000000 : 0xFFFF00FF);
                    }
                }
                if (differing > 0) {
                    diff.writeToFile(directory.resolve(name + "-diff.png"));
                }
                return new Result(differing, max, vanillaError, retainedError);
            }
        } finally {
            RetainedLayer.enabled = true;
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    static void render(Minecraft mc, boolean retained, boolean sample) {
        RetainedLayer.enabled = retained;
        draw(mc, gui -> {
            mc.gui.render(gui, mc.getTimer());
            if (sample) {
                Sample.draw(gui, retained);
            }
            if (mc.screen != null) {
                // Over a slot, if it is an inventory.
                mc.screen.renderWithTooltip(gui, gui.guiWidth() / 2 + 3, gui.guiHeight() / 2 + 8, mc.getTimer().getGameTimeDeltaPartialTick(true));
            }
        });
    }

    private static void draw(Minecraft mc, Consumer<GuiGraphics> content) {
        var window = mc.getWindow();
        if (target == null || target.width != window.getWidth() || target.height != window.getHeight()) {
            if (target != null) {
                target.destroyBuffers();
            }
            target = new TextureTarget(window.getWidth(), window.getHeight(), true, Minecraft.ON_OSX);
            target.setClearColor(BACKGROUND, BACKGROUND, BACKGROUND, 1);
        }
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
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
        content.accept(gui);
        gui.flush();
        modelView.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
    }

    private static NativeImage read(Minecraft mc) {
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
