package net.bichal.mods.retainui.text;

import net.bichal.mods.stasis.text.GlyphBaker;
import net.bichal.mods.stasis.text.GlyphQuad;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Bridges vanilla's own text shaping ({@code Font#drawInBatch} -- bidi, font
 * fallback, kerning, all handled by Minecraft itself) into Stasis's
 * {@link GlyphBaker} contract, by capturing what {@code drawInBatch} would
 * have drawn instead of letting it draw. {@code Font#renderChar}, the lower-
 * level per-glyph method, is package-private -- {@code drawInBatch} is the
 * real, public, stable entry point this has to go through.
 *
 * <p><b>Known simplification:</b> captured quads are assumed to all come
 * from one texture ({@link #fontTexture()}, the default font's main glyph
 * sheet). {@code drawInBatch}'s {@code MultiBufferSource} dispatches by
 * {@code RenderType}, which in practice means a different texture per font
 * provider (unicode fallback, obfuscated glyphs, ...); this baker ignores
 * that dispatch and captures every provider's quads into the same mesh
 * regardless. Plain ASCII text (chat's overwhelming common case) renders
 * correctly; a string that pulls in a fallback-font glyph will sample the
 * wrong texture for that glyph specifically. Fixing this fully means
 * capturing the {@code RenderType} per quad and binding per-provider
 * textures, deferred as follow-up work rather than guessed here.
 */
public final class MinecraftGlyphBaker implements GlyphBaker {

    public static final MinecraftGlyphBaker INSTANCE = new MinecraftGlyphBaker();

    private MinecraftGlyphBaker() {
    }

    @Override
    public List<GlyphQuad> bakeString(String text, float x, float y, int rgba) {
        Font font = Minecraft.getInstance().font;
        TextCaptureConsumer capture = new TextCaptureConsumer();
        MultiBufferSource captureSource = renderType -> capture;
        font.drawInBatch(text, x, y, rgba, false, new Matrix4f(), captureSource,
                Font.DisplayMode.NORMAL, 0, 0xF000F0);
        return capture.finishAndCollectQuads();
    }

    /** See the class doc's known simplification. */
    public static ResourceLocation fontTexture() {
        return ResourceLocation.withDefaultNamespace("textures/font/ascii.png");
    }
}
