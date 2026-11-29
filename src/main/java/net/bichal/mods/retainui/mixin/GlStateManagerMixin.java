package net.bichal.mods.retainui.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import net.bichal.mods.retainui.atlas.ItemIconAtlas;
import net.bichal.mods.retainui.cache.CaptureTarget;
import net.bichal.mods.retainui.cache.FrameProbe;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL30;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL11.GL_ONE;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA;
import static org.lwjgl.opengl.GL11.GL_ZERO;
import static org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER;
import static org.lwjgl.opengl.GL30.GL_FRAMEBUFFER;

/**
 * Keeps GUI drawing correct while it goes into a {@link CaptureTarget}:
 * <ul>
 *   <li>alpha is blended "over" ({@code ONE, ONE_MINUS_SRC_ALPHA}) instead of
 *       being overwritten, so a translucent element drawn on top of an opaque one
 *       keeps the pixel opaque; color blending is left exactly as asked;</li>
 *   <li>a draw that masks out alpha writes (meant to leave the screen's alpha alone) writes
 *       alpha anyway, since in the image alpha is what makes the pixels show up at all;</li>
 *   <li>binding the main framebuffer binds the image instead: an element that drew
 *       into a framebuffer of its own (a minimap) and switches back stays captured;</li>
 *   <li>viewports and scissor boxes, which GUI code gives in window pixels, are
 *       scaled to a smaller-than-window image while it is the one drawn to.</li>
 * </ul>
 * Item icons still queued from the atlas are drawn before the scissor changes, so they are
 * clipped by the box they were queued under (as vanilla, which draws each item at once).
 * It also tells {@link FrameProbe} which texture each upload goes into, and the image
 * bound when a vertex array is bound outside a measured batch (see {@link CaptureTarget#onBatch}).
 */
@Mixin(GlStateManager.class)
public abstract class GlStateManagerMixin {

    @Unique
    private static boolean retainui$scaling;

    @Inject(method = "_blendFunc", at = @At("HEAD"), cancellable = true)
    private static void retainui$blendAlphaOver(int srcFactor, int dstFactor, CallbackInfo ci) {
        if (CaptureTarget.writesImage()) {
            GlStateManager._blendFuncSeparate(srcFactor, dstFactor, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            ci.cancel();
        }
    }

    @Inject(method = "_blendFuncSeparate", at = @At("HEAD"), cancellable = true)
    private static void retainui$blendAlphaOverSeparate(int srcFactor, int dstFactor, int srcFactorAlpha, int dstFactorAlpha, CallbackInfo ci) {
        if (CaptureTarget.writesImage() && srcFactorAlpha == GL_ONE && dstFactorAlpha == GL_ZERO) {
            GlStateManager._blendFuncSeparate(srcFactor, dstFactor, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            ci.cancel();
        }
    }

    @Inject(method = "_colorMask", at = @At("HEAD"), cancellable = true)
    private static void retainui$keepAlphaWrites(boolean red, boolean green, boolean blue, boolean alpha, CallbackInfo ci) {
        if (CaptureTarget.writesImage() && !alpha && (red || green || blue)) {
            GlStateManager._colorMask(red, green, blue, true);
            ci.cancel();
        }
    }

    @Inject(method = "_glBindFramebuffer", at = @At("HEAD"), cancellable = true)
    private static void retainui$keepCapturing(int target, int framebuffer, CallbackInfo ci) {
        if (target != GL_FRAMEBUFFER && target != GL_DRAW_FRAMEBUFFER) {
            return;
        }
        int actual = CaptureTarget.redirectFramebuffer(framebuffer);
        if (actual != framebuffer) {
            GL30.glBindFramebuffer(target, actual);
            ci.cancel();
        }
    }

    @Inject(method = "_viewport", at = @At("HEAD"), cancellable = true)
    private static void retainui$scaleViewport(int x, int y, int width, int height, CallbackInfo ci) {
        if (!retainui$scaling && CaptureTarget.isScaling()) {
            retainui$scaling = true;
            try {
                GlStateManager._viewport(CaptureTarget.scaleX(x), CaptureTarget.scaleY(y),
                        CaptureTarget.scaleX(x + width) - CaptureTarget.scaleX(x),
                        CaptureTarget.scaleY(y + height) - CaptureTarget.scaleY(y));
            } finally {
                retainui$scaling = false;
            }
            ci.cancel();
        }
    }

    @Inject(method = "_scissorBox", at = @At("HEAD"), cancellable = true)
    private static void retainui$scaleScissor(int x, int y, int width, int height, CallbackInfo ci) {
        if (!retainui$scaling) {
            ItemIconAtlas.flushQueued();
            CaptureTarget.recordScissorBox(x, y, width, height);
        }
        if (!retainui$scaling && CaptureTarget.isScaling()) {
            retainui$scaling = true;
            try {
                GlStateManager._scissorBox(CaptureTarget.scaleX(x), CaptureTarget.scaleY(y),
                        CaptureTarget.scaleX(x + width) - CaptureTarget.scaleX(x),
                        CaptureTarget.scaleY(y + height) - CaptureTarget.scaleY(y));
            } finally {
                retainui$scaling = false;
            }
            ci.cancel();
        }
    }

    @Inject(method = "_enableScissorTest", at = @At("HEAD"))
    private static void retainui$scissorOn(CallbackInfo ci) {
        ItemIconAtlas.flushQueued();
        CaptureTarget.recordScissorTest(true);
    }

    @Inject(method = "_disableScissorTest", at = @At("HEAD"))
    private static void retainui$scissorOff(CallbackInfo ci) {
        ItemIconAtlas.flushQueued();
        CaptureTarget.recordScissorTest(false);
    }

    @Inject(method = "_activeTexture", at = @At("HEAD"))
    private static void retainui$textureUnit(int texture, CallbackInfo ci) {
        FrameProbe.textureUnit(texture);
    }

    @Inject(method = "_bindTexture", at = @At("HEAD"))
    private static void retainui$textureBound(int texture, CallbackInfo ci) {
        FrameProbe.textureBound(texture);
    }

    @Inject(method = "_deleteTexture", at = @At("HEAD"))
    private static void retainui$textureDeleted(int texture, CallbackInfo ci) {
        FrameProbe.textureDeleted(texture);
    }

    @Inject(method = "_deleteTextures", at = @At("HEAD"))
    private static void retainui$texturesDeleted(int[] textures, CallbackInfo ci) {
        for (int texture : textures) {
            FrameProbe.textureDeleted(texture);
        }
    }

    @Inject(method = "_texImage2D", at = @At("HEAD"))
    private static void retainui$textureDefined(int target, int level, int internalFormat, int width, int height, int border,
                                                int format, int type, @Nullable IntBuffer pixels, CallbackInfo ci) {
        if (target == GL_TEXTURE_2D) {
            FrameProbe.textureDefined(level, width, height);
        }
    }

    @Inject(method = "_texSubImage2D", at = @At("HEAD"))
    private static void retainui$textureUploaded(int target, int level, int xOffset, int yOffset, int width, int height,
                                                 int format, int type, long pixels, CallbackInfo ci) {
        if (target == GL_TEXTURE_2D) {
            FrameProbe.textureUploaded(level, xOffset, yOffset, width, height);
        }
    }

    @Inject(method = "_upload", at = @At("HEAD"))
    private static void retainui$imageUploaded(int level, int xOffset, int yOffset, int width, int height,
                                               com.mojang.blaze3d.platform.NativeImage.Format format, IntBuffer pixels,
                                               java.util.function.Consumer<IntBuffer> output, CallbackInfo ci) {
        FrameProbe.textureUploaded(level, xOffset, yOffset, width, height);
    }

    /** A vertex array bound for drawing outside the batches: the bound image can't tell where it lands. */
    @Inject(method = "_glBindVertexArray", at = @At("HEAD"))
    private static void retainui$vertexArrayBound(int array, CallbackInfo ci) {
        if (array != 0) {
            CaptureTarget.unmeasuredDraw();
        }
    }
}
